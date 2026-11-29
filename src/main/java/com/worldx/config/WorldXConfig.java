package com.worldx.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;

/**
 * Thread-safe persistent configuration and WorldX seed tracking.
 */
public final class WorldXConfig {
	private static final Logger LOGGER = LogUtils.getLogger();
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path CONFIG_PATH = FabricLoader.getInstance().getConfigDir().resolve("worldx.json");
	private static final int MAX_TRACKED_SEEDS = 64;

	private static final EnumSet<WorldXSeedType> ENABLED_TYPES = EnumSet.noneOf(WorldXSeedType.class);
	private static final LinkedHashSet<Long> TRACKED_WORLD_SEEDS = new LinkedHashSet<>();
	private static final Set<String> GUARANTEED_STRUCTURE_LOOT_KEYS = new HashSet<>();
	private static boolean matchAllSelected;

	private WorldXConfig() {
	}

	public static synchronized void load() {
		ENABLED_TYPES.clear();
		TRACKED_WORLD_SEEDS.clear();
		GUARANTEED_STRUCTURE_LOOT_KEYS.clear();
		matchAllSelected = false;

		if (!Files.exists(CONFIG_PATH)) {
			return;
		}

		try (Reader reader = Files.newBufferedReader(CONFIG_PATH)) {
			Data data = GSON.fromJson(reader, Data.class);
			if (data == null) {
				return;
			}

			matchAllSelected = data.matchAllSelected;
			if (data.enabledTypes != null) {
				for (String id : data.enabledTypes) {
					WorldXSeedType type = WorldXSeedType.byId(id);
					if (type != null) {
						ENABLED_TYPES.add(type);
					}
				}
			}

			if (data.trackedWorldSeeds != null) {
				for (Long seed : data.trackedWorldSeeds) {
					if (seed != null) {
						TRACKED_WORLD_SEEDS.add(seed);
					}
				}
				trimTrackedSeeds();
			}
		} catch (Exception e) {
			LOGGER.warn("Failed to read WorldX config from {}", CONFIG_PATH, e);
		}
	}

	public static synchronized void save() {
		Data data = new Data();
		data.matchAllSelected = matchAllSelected;
		data.enabledTypes = ENABLED_TYPES.stream().map(WorldXSeedType::id).toList();
		data.trackedWorldSeeds = new ArrayList<>(TRACKED_WORLD_SEEDS);

		try {
			Files.createDirectories(CONFIG_PATH.getParent());
			try (Writer writer = Files.newBufferedWriter(CONFIG_PATH)) {
				GSON.toJson(data, writer);
			}
		} catch (IOException e) {
			LOGGER.warn("Failed to save WorldX config to {}", CONFIG_PATH, e);
		}
	}

	public static synchronized boolean isEnabled(final WorldXSeedType type) {
		return ENABLED_TYPES.contains(type);
	}

	public static synchronized void setEnabled(final WorldXSeedType type, final boolean enabled) {
		if (enabled) {
			ENABLED_TYPES.add(type);
		} else {
			ENABLED_TYPES.remove(type);
		}
	}

	public static synchronized List<WorldXSeedType> getEnabledTypes() {
		return List.copyOf(ENABLED_TYPES);
	}

	public static synchronized boolean hasActiveFilter() {
		return !ENABLED_TYPES.isEmpty();
	}

	public static synchronized boolean isMatchAllSelected() {
		return matchAllSelected;
	}

	public static synchronized void setMatchAllSelected(final boolean matchAll) {
		matchAllSelected = matchAll;
	}

	public static synchronized void recordWorldXSeed(final long seed) {
		TRACKED_WORLD_SEEDS.remove(seed);
		TRACKED_WORLD_SEEDS.add(seed);
		String prefix = seed + ":";
		GUARANTEED_STRUCTURE_LOOT_KEYS.removeIf(key -> key.startsWith(prefix));
		trimTrackedSeeds();
		save();
	}

	public static synchronized boolean isWorldXSeed(final long seed) {
		return TRACKED_WORLD_SEEDS.contains(seed);
	}

	public static synchronized boolean hasStructureLootGuarantee(final long seed, final String sequencePath) {
		return GUARANTEED_STRUCTURE_LOOT_KEYS.contains(seed + ":" + sequencePath);
	}

	public static synchronized void markStructureLootGuaranteed(final long seed, final String sequencePath) {
		GUARANTEED_STRUCTURE_LOOT_KEYS.add(seed + ":" + sequencePath);
	}

	public static synchronized Component getActiveSummary() {
		if (ENABLED_TYPES.isEmpty()) {
			return Component.translatable("worldx.status.off");
		}

		String names = ENABLED_TYPES.stream().map(t -> t.displayName().getString()).collect(Collectors.joining(", "));
		String key = matchAllSelected && ENABLED_TYPES.size() > 1 ? "worldx.status.combined" : "worldx.status.random_pool";
		return Component.translatable(key, names);
	}

	private static void trimTrackedSeeds() {
		while (TRACKED_WORLD_SEEDS.size() > MAX_TRACKED_SEEDS) {
			Long oldest = TRACKED_WORLD_SEEDS.iterator().next();
			TRACKED_WORLD_SEEDS.remove(oldest);
		}
	}

	private static final class Data {
		List<String> enabledTypes;
		boolean matchAllSelected;
		List<Long> trackedWorldSeeds;
	}
}
