package com.worldx.worldgen;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.logging.LogUtils;
import com.worldx.config.WorldXConfig;
import com.worldx.config.WorldXSeedType;
import com.worldx.mixin.MinecraftServerAccessor;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.FileUtil;
import net.minecraft.util.Util;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.WorldDimensions;
import net.minecraft.world.level.levelgen.WorldGenSettings;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPreset;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.storage.LevelStorageSource;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

/**
 * Handles the optional World Reset hotkey while playing Singleplayer: permanently deletes
 * the active world folder after shutting down the integrated server and regenerates a fresh
 * random seed world (honoring active WorldX filter weights or pure Vanilla RNG when disabled).
 */
public final class WorldXResetController {
	private static final Logger LOGGER = LogUtils.getLogger();
	private static final AtomicBoolean RESETTING = new AtomicBoolean(false);

	private WorldXResetController() {
	}

	public static boolean isResetting() {
		return RESETTING.get();
	}

	public static boolean handleKeyPress(final @Nullable Minecraft minecraft, final InputConstants.Key pressedKey) {
		if (minecraft == null
			|| minecraft.level == null
			|| minecraft.player == null
			|| !minecraft.hasSingleplayerServer()
			|| minecraft.getSingleplayerServer() == null
			|| minecraft.gui == null
			|| minecraft.gui.overlay() != null
			|| minecraft.options.keyDebugModifier.isDown()) {
			return false;
		}

		Screen screen = minecraft.gui.screen();
		if (screen != null && !(screen instanceof PauseScreen)) {
			return false;
		}

		InputConstants.Key bound = WorldXConfig.getWorldResetKey();
		if (bound.equals(InputConstants.UNKNOWN) || !bound.equals(pressedKey)) {
			return false;
		}

		if (!RESETTING.compareAndSet(false, true)) {
			return true;
		}

		minecraft.execute(() -> executeReset(minecraft));
		return true;
	}

	private static void executeReset(final Minecraft minecraft) {
		try {
			IntegratedServer server = minecraft.getSingleplayerServer();
			if (server == null || minecraft.level == null) {
				return;
			}

			String oldLevelId = ((MinecraftServerAccessor) server).worldx$getStorageSource().getLevelId();
			LevelSettings oldSettings = server.getWorldData().getLevelSettings().copy();
			WorldGenSettings oldGenSettings = server.getWorldGenSettings();
			WorldOptions oldOptions = oldGenSettings.options();
			WorldDimensions oldDimensions = oldGenSettings.dimensions();
			Optional<ResourceKey<WorldPreset>> presetKey = WorldPresets.fromSettings(oldDimensions);
			RegistryAccess.Frozen registries = server.registryAccess();
			NoiseBasedChunkGenerator overworldGenerator = oldDimensions.overworld() instanceof NoiseBasedChunkGenerator ng ? ng : null;
			long oldSeed = oldOptions.seed();
			String oldFilterLabel = WorldXConfig.getFilterLabel(oldSeed);
			boolean useWorldX = WorldXConfig.hasActiveFilter() && oldOptions.generateStructures() && overworldGenerator != null;

			minecraft.level.disconnect(ClientLevel.DEFAULT_QUIT_MESSAGE);
			minecraft.disconnectWithSavingScreen();

			try (LevelStorageSource.LevelStorageAccess oldAccess = minecraft.getLevelSource().validateAndCreateAccess(oldLevelId)) {
				oldAccess.deleteLevel();
			} catch (Exception e) {
				LOGGER.warn("Failed to delete world {} before reset", oldLevelId, e);
				minecraft.gui.setScreen(new TitleScreen());
				return;
			}
			WorldXConfig.untrackWorldXSeed(oldSeed);

			long newSeed;
			@Nullable String newAutoWorldName = null;
			if (useWorldX) {
				minecraft.setScreenAndShow(new GenericMessageScreen(Component.translatable("createWorld.preparing")));
				CompletableFuture<Optional<WorldXSeedFinder.SearchResult>> searchFuture = CompletableFuture.supplyAsync(
					() -> WorldXSeedFinder.findSeed(registries, overworldGenerator, WorldXConfig.getEnabledTypes()),
					Util.backgroundExecutor()
				);
				minecraft.managedBlock(searchFuture::isDone);

				Optional<WorldXSeedFinder.SearchResult> found = searchFuture.join();
				if (found.isPresent()) {
					WorldXSeedFinder.SearchResult result = found.get();
					newSeed = result.seed();
					newAutoWorldName = result.formatWorldName();
					String filterLabel = result.formatLabel();
					WorldXConfig.recordWorldXSeed(newSeed, filterLabel);
					WorldXConfig.setPendingLoadingInfo(newSeed, filterLabel);
				} else {
					newSeed = WorldOptions.randomSeed();
					WorldXConfig.clearPendingLoadingInfo();
					if (oldFilterLabel != null) {
						WorldXConfig.save();
					}
				}
			} else {
				newSeed = WorldOptions.randomSeed();
				WorldXConfig.clearPendingLoadingInfo();
				if (oldFilterLabel != null) {
					WorldXConfig.save();
				}
			}

			String newLevelName = resolveResetLevelName(oldSettings.levelName(), oldSeed, oldFilterLabel, newAutoWorldName);
			String newLevelId = resolveResetLevelId(minecraft, newLevelName, oldLevelId);
			LevelSettings newSettings = new LevelSettings(
				newLevelName,
				oldSettings.gameType(),
				oldSettings.difficultySettings(),
				oldSettings.allowCommands(),
				oldSettings.dataConfiguration()
			);
			WorldOptions newOptions = new WorldOptions(newSeed, oldOptions.generateStructures(), oldOptions.generateBonusChest());

			minecraft.createWorldOpenFlows().createFreshLevel(
				newLevelId,
				newSettings,
				newOptions,
				provider -> presetKey
					.flatMap(key -> provider.lookupOrThrow(Registries.WORLD_PRESET).get(key))
					.map(holder -> holder.value().createWorldDimensions())
					.orElseGet(() -> WorldPresets.createNormalWorldDimensions(provider)),
				new TitleScreen()
			);
		} finally {
			RESETTING.set(false);
		}
	}

	private static String resolveResetLevelName(
		final String currentName,
		final long oldSeed,
		final @Nullable String oldFilterLabel,
		final @Nullable String newAutoWorldName
	) {
		String trimmed = currentName.trim();
		String defaultName = Component.translatable("selectWorld.newWorld").getString();
		boolean wasOldWorldXAuto = isWorldXAutoName(trimmed, oldSeed, oldFilterLabel);
		boolean wasDefaultName = trimmed.isEmpty() || trimmed.equals(defaultName) || trimmed.equalsIgnoreCase("New World");
		if (newAutoWorldName != null && (wasOldWorldXAuto || wasDefaultName)) {
			return newAutoWorldName;
		}
		if (wasOldWorldXAuto) {
			return defaultName;
		}
		return currentName;
	}

	private static boolean isWorldXAutoName(final String trimmedName, final long oldSeed, final @Nullable String oldFilterLabel) {
		String seedSuffix = ": " + oldSeed;
		if (!trimmedName.endsWith(seedSuffix)) {
			return false;
		}
		if (oldFilterLabel != null && trimmedName.equals(oldFilterLabel + seedSuffix)) {
			return true;
		}
		for (WorldXSeedType type : WorldXSeedType.values()) {
			if (trimmedName.equals(type.shortCode() + seedSuffix)) {
				return true;
			}
		}
		return false;
	}

	private static String resolveResetLevelId(final Minecraft minecraft, final String levelName, final String fallbackId) {
		try {
			return FileUtil.findAvailableName(minecraft.getLevelSource().getBaseDir(), levelName, "");
		} catch (Exception ignored) {
			return fallbackId;
		}
	}
}
