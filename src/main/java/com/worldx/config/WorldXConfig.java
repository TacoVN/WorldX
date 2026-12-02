package com.worldx.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import org.jspecify.annotations.Nullable;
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
	private static final LinkedHashMap<Long, String> TRACKED_WORLD_LABELS = new LinkedHashMap<>();
	private static final Set<String> GUARANTEED_STRUCTURE_LOOT_KEYS = new HashSet<>();
	private static boolean enabledGlobal = false;
	private static InputConstants.Key worldResetKey = InputConstants.UNKNOWN;
	private static volatile @Nullable LoadingInfo pendingLoadingInfo;

	private WorldXConfig() {
	}

	public static synchronized void load() {
		ENABLED_TYPES.clear();
		TRACKED_WORLD_LABELS.clear();
		GUARANTEED_STRUCTURE_LOOT_KEYS.clear();
		enabledGlobal = false;
		worldResetKey = InputConstants.UNKNOWN;

		if (!Files.exists(CONFIG_PATH)) {
			return;
		}

		try (Reader reader = Files.newBufferedReader(CONFIG_PATH)) {
			Data data = GSON.fromJson(reader, Data.class);
			if (data == null) {
				return;
			}

			enabledGlobal = Boolean.TRUE.equals(data.enabled);
			if (data.worldResetKey != null && !data.worldResetKey.isBlank()) {
				try {
					worldResetKey = InputConstants.getKey(data.worldResetKey);
				} catch (IllegalArgumentException ignored) {
					worldResetKey = InputConstants.UNKNOWN;
				}
			}

			if (data.enabledTypes != null) {
				for (String id : data.enabledTypes) {
					WorldXSeedType type = WorldXSeedType.byId(id);
					if (type != null) {
						ENABLED_TYPES.add(type);
					}
				}
			}

			if (data.trackedWorldLabels != null) {
				for (Map.Entry<String, String> entry : data.trackedWorldLabels.entrySet()) {
					try {
						long seed = Long.parseLong(entry.getKey());
						String label = entry.getValue();
						if (label != null && !label.isBlank()) {
							TRACKED_WORLD_LABELS.put(seed, label);
						}
					} catch (NumberFormatException ignored) {
					}
				}
			}

			trimTrackedSeeds();
		} catch (Exception e) {
			LOGGER.warn("Failed to read WorldX config from {}", CONFIG_PATH, e);
		}
	}

	public static synchronized void save() {
		Data data = new Data();
		data.enabled = enabledGlobal;
		data.worldResetKey = worldResetKey.getName();
		data.enabledTypes = ENABLED_TYPES.stream().map(WorldXSeedType::id).toList();
		data.trackedWorldLabels = new LinkedHashMap<>();
		for (Map.Entry<Long, String> entry : TRACKED_WORLD_LABELS.entrySet()) {
			data.trackedWorldLabels.put(Long.toString(entry.getKey()), entry.getValue());
		}

		try {
			Files.createDirectories(CONFIG_PATH.getParent());
			try (Writer writer = Files.newBufferedWriter(CONFIG_PATH)) {
				GSON.toJson(data, writer);
			}
		} catch (IOException e) {
			LOGGER.warn("Failed to save WorldX config to {}", CONFIG_PATH, e);
		}
	}

	public static synchronized boolean isEnabledGlobal() {
		return enabledGlobal;
	}

	public static synchronized void setEnabledGlobal(final boolean enabled) {
		enabledGlobal = enabled;
	}

	public static synchronized InputConstants.Key getWorldResetKey() {
		return worldResetKey;
	}

	public static synchronized void setWorldResetKey(final InputConstants.@Nullable Key key) {
		worldResetKey = key != null ? key : InputConstants.UNKNOWN;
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
		return enabledGlobal && !ENABLED_TYPES.isEmpty();
	}

	public static synchronized void recordWorldXSeed(final long seed, final String filterLabel) {
		TRACKED_WORLD_LABELS.remove(seed);
		TRACKED_WORLD_LABELS.put(seed, filterLabel);
		String prefix = seed + ":";
		GUARANTEED_STRUCTURE_LOOT_KEYS.removeIf(key -> key.startsWith(prefix));
		trimTrackedSeeds();
		save();
	}

	public static synchronized void untrackWorldXSeed(final long seed) {
		TRACKED_WORLD_LABELS.remove(seed);
		String prefix = seed + ":";
		GUARANTEED_STRUCTURE_LOOT_KEYS.removeIf(key -> key.startsWith(prefix));
	}

	public static synchronized boolean isWorldXSeed(final long seed) {
		return TRACKED_WORLD_LABELS.containsKey(seed);
	}

	public static synchronized @Nullable String getFilterLabel(final long seed) {
		return TRACKED_WORLD_LABELS.get(seed);
	}

	public static synchronized boolean hasStructureLootGuarantee(final long seed, final String sequencePath) {
		return GUARANTEED_STRUCTURE_LOOT_KEYS.contains(seed + ":" + sequencePath);
	}

	public static synchronized void markStructureLootGuaranteed(final long seed, final String sequencePath) {
		GUARANTEED_STRUCTURE_LOOT_KEYS.add(seed + ":" + sequencePath);
	}

	public static void setPendingLoadingInfo(final long seed, final String filterLabel) {
		pendingLoadingInfo = new LoadingInfo(seed, filterLabel);
	}

	public static @Nullable LoadingInfo getPendingLoadingInfo() {
		return pendingLoadingInfo;
	}

	public static void clearPendingLoadingInfo() {
		pendingLoadingInfo = null;
	}

	private static void trimTrackedSeeds() {
		while (TRACKED_WORLD_LABELS.size() > MAX_TRACKED_SEEDS) {
			Long oldest = TRACKED_WORLD_LABELS.keySet().iterator().next();
			TRACKED_WORLD_LABELS.remove(oldest);
		}
	}

	public record LoadingInfo(long seed, String filterLabel) {
	}

	private static final class Data {
		Boolean enabled;
		String worldResetKey;
		List<String> enabledTypes;
		Map<String, String> trackedWorldLabels;
	}
}
