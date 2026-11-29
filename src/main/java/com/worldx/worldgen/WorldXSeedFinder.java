package com.worldx.worldgen;

import com.worldx.config.WorldXSeedType;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.QuartPos;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeResolver;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import net.minecraft.world.level.levelgen.synth.NormalNoise;

/**
 * Multi-threaded Minecraft 26.3 seed finder matching exact Vanilla NoiseSpawnFinder,
 * StructurePlacement RNG, BiomeResolver, and MCSR Overworld structure quality rules.
 */
public final class WorldXSeedFinder {
	private static final int MAX_ATTEMPTS_SINGLE = 80_000;
	private static final int MAX_ATTEMPTS_COMBINED = 250_000;
	private static final int SHIPWRECK_TREASURE_SEARCH_RADIUS_CHUNKS = 12;

	private WorldXSeedFinder() {
	}

	public static OptionalLong findSeed(
		final RegistryAccess registries,
		final NoiseBasedChunkGenerator chunkGenerator,
		final List<WorldXSeedType> selectedTypes,
		final boolean matchAll,
		final AtomicBoolean cancelled,
		final AtomicLong testedCounter
	) {
		if (selectedTypes.isEmpty()) {
			return OptionalLong.empty();
		}

		List<WorldXSeedType> requiredTypes;
		if (!matchAll || selectedTypes.size() == 1) {
			WorldXSeedType picked = selectedTypes.get(ThreadLocalRandom.current().nextInt(selectedTypes.size()));
			requiredTypes = List.of(picked);
		} else {
			requiredTypes = List.copyOf(selectedTypes);
		}

		HolderGetter<NormalNoise> noiseRegistry = registries.lookupOrThrow(Registries.NOISE);
		Registry<StructureSet> structureSetRegistry = registries.lookupOrThrow(Registries.STRUCTURE_SET);
		NoiseGeneratorSettings generatorSettings = chunkGenerator.generatorSettings().value();
		BiomeSource biomeSource = chunkGenerator.getBiomeSource();
		LevelHeightAccessor heightAccessor = LevelHeightAccessor.create(
			generatorSettings.noiseSettings().minY(),
			generatorSettings.noiseSettings().height()
		);

		Map<WorldXSeedType, StructureSet> structureSets = new EnumMap<>(WorldXSeedType.class);
		for (WorldXSeedType type : requiredTypes) {
			StructureSet set = structureSetRegistry.getValue(type.structureSetKey());
			if (set == null) {
				return OptionalLong.empty();
			}
			structureSets.put(type, set);
		}
		StructureSet buriedTreasureSet = structureSetRegistry.getValue(WorldXSeedType.BURIED_TREASURE.structureSetKey());
		if (buriedTreasureSet == null) {
			return OptionalLong.empty();
		}

		int maxAttempts = requiredTypes.size() > 1 ? MAX_ATTEMPTS_COMBINED : MAX_ATTEMPTS_SINGLE;
		int workerCount = Math.max(1, Math.min(Runtime.getRuntime().availableProcessors() - 1, 6));
		AtomicBoolean done = new AtomicBoolean(false);
		AtomicReference<Long> foundSeed = new AtomicReference<>();

		List<Thread> workers = new ArrayList<>(workerCount);
		for (int i = 0; i < workerCount; i++) {
			Thread worker = new Thread(() -> {
				ThreadLocalRandom rng = ThreadLocalRandom.current();
				while (!done.get() && !cancelled.get()) {
					long attempt = testedCounter.incrementAndGet();
					if (attempt > maxAttempts) {
						break;
					}

					long candidateSeed = rng.nextLong();
					if (candidateSeed == 0L) {
						continue;
					}

					if (matchesAllRequirements(
						candidateSeed,
						requiredTypes,
						structureSets,
						buriedTreasureSet,
						noiseRegistry,
						generatorSettings,
						chunkGenerator,
						biomeSource,
						heightAccessor
					)) {
						if (foundSeed.compareAndSet(null, candidateSeed)) {
							done.set(true);
						}
						break;
					}
				}
			}, "WorldX-SeedFinder-" + i);
			worker.setDaemon(true);
			workers.add(worker);
			worker.start();
		}

		for (Thread worker : workers) {
			try {
				worker.join();
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
				cancelled.set(true);
				break;
			}
		}

		Long result = foundSeed.get();
		return result != null ? OptionalLong.of(result) : OptionalLong.empty();
	}

	private static boolean matchesAllRequirements(
		final long seed,
		final List<WorldXSeedType> requiredTypes,
		final Map<WorldXSeedType, StructureSet> structureSets,
		final StructureSet buriedTreasureSet,
		final HolderGetter<NormalNoise> noiseRegistry,
		final NoiseGeneratorSettings generatorSettings,
		final NoiseBasedChunkGenerator chunkGenerator,
		final BiomeSource biomeSource,
		final LevelHeightAccessor heightAccessor
	) {
		// Stage 1: pure-integer placement pre-filter around origin before allocating RandomState.
		for (WorldXSeedType type : requiredTypes) {
			if (type != WorldXSeedType.BURIED_TREASURE) {
				StructurePlacement placement = structureSets.get(type).placement();
				if (placement instanceof RandomSpreadStructurePlacement spread) {
					if (!hasPlacementNearOrigin(seed, spread, type.searchRadiusChunks() + 24)) {
						return false;
					}
				}
			}
		}

		// Stage 2: exact MC 26.3 RandomState, NoiseSpawnFinder origin, BiomeResolver, and structure RNG.
		RandomState randomState = RandomState.create(noiseRegistry, seed, generatorSettings);
		ChunkPos spawnChunk = chunkGenerator.getOrigin(randomState);
		BiomeResolver biomeResolver = biomeSource.createCachingResolver(randomState);

		for (WorldXSeedType type : requiredTypes) {
			if (!hasValidStructureNear(
				seed,
				spawnChunk,
				type,
				structureSets.get(type),
				buriedTreasureSet,
				chunkGenerator,
				randomState,
				biomeResolver,
				heightAccessor
			)) {
				return false;
			}
		}

		return true;
	}

	private static boolean hasPlacementNearOrigin(
		final long seed,
		final RandomSpreadStructurePlacement placement,
		final int looseRadiusChunks
	) {
		int spacing = placement.spacing();
		int minGrid = Math.floorDiv(-looseRadiusChunks, spacing);
		int maxGrid = Math.floorDiv(looseRadiusChunks, spacing);
		for (int gx = minGrid; gx <= maxGrid; gx++) {
			for (int gz = minGrid; gz <= maxGrid; gz++) {
				ChunkPos candidate = placement.getPotentialStructureChunk(seed, gx * spacing, gz * spacing);
				if (Math.abs(candidate.x()) <= looseRadiusChunks
					&& Math.abs(candidate.z()) <= looseRadiusChunks
					&& placement.applyAdditionalChunkRestrictions(candidate.x(), candidate.z(), seed)) {
					return true;
				}
			}
		}
		return false;
	}

	private static boolean hasValidStructureNear(
		final long seed,
		final ChunkPos centerChunk,
		final WorldXSeedType type,
		final StructureSet structureSet,
		final StructureSet buriedTreasureSet,
		final NoiseBasedChunkGenerator chunkGenerator,
		final RandomState randomState,
		final BiomeResolver biomeResolver,
		final LevelHeightAccessor heightAccessor
	) {
		StructurePlacement placement = structureSet.placement();
		if (!(placement instanceof RandomSpreadStructurePlacement spread)) {
			return false;
		}

		int radius = type.searchRadiusChunks();
		int minCx = centerChunk.x() - radius;
		int maxCx = centerChunk.x() + radius;
		int minCz = centerChunk.z() - radius;
		int maxCz = centerChunk.z() + radius;

		if (spread.spacing() == 1) {
			for (int cx = minCx; cx <= maxCx; cx++) {
				for (int cz = minCz; cz <= maxCz; cz++) {
					if (isChunkValidPlacement(seed, spread, cx, cz)
						&& verifyChunkGeneratesType(seed, cx, cz, type, structureSet, buriedTreasureSet, chunkGenerator, randomState, biomeResolver, heightAccessor)) {
						return true;
					}
				}
			}
			return false;
		}

		int spacing = spread.spacing();
		int minGridX = Math.floorDiv(minCx, spacing);
		int maxGridX = Math.floorDiv(maxCx, spacing);
		int minGridZ = Math.floorDiv(minCz, spacing);
		int maxGridZ = Math.floorDiv(maxCz, spacing);

		for (int gx = minGridX; gx <= maxGridX; gx++) {
			for (int gz = minGridZ; gz <= maxGridZ; gz++) {
				ChunkPos candidate = spread.getPotentialStructureChunk(seed, gx * spacing, gz * spacing);
				int cx = candidate.x();
				int cz = candidate.z();
				if (cx >= minCx && cx <= maxCx && cz >= minCz && cz <= maxCz
					&& spread.applyAdditionalChunkRestrictions(cx, cz, seed)
					&& verifyChunkGeneratesType(seed, cx, cz, type, structureSet, buriedTreasureSet, chunkGenerator, randomState, biomeResolver, heightAccessor)) {
					return true;
				}
			}
		}

		return false;
	}

	private static boolean isChunkValidPlacement(
		final long seed,
		final RandomSpreadStructurePlacement spread,
		final int cx,
		final int cz
	) {
		ChunkPos potential = spread.getPotentialStructureChunk(seed, cx, cz);
		return potential.x() == cx && potential.z() == cz && spread.applyAdditionalChunkRestrictions(cx, cz, seed);
	}

	private static boolean verifyChunkGeneratesType(
		final long seed,
		final int cx,
		final int cz,
		final WorldXSeedType type,
		final StructureSet structureSet,
		final StructureSet buriedTreasureSet,
		final NoiseBasedChunkGenerator chunkGenerator,
		final RandomState randomState,
		final BiomeResolver biomeResolver,
		final LevelHeightAccessor heightAccessor
	) {
		Structure selected = resolveSelectedStructure(seed, cx, cz, structureSet, chunkGenerator, randomState, biomeResolver, heightAccessor);
		if (selected == null) {
			return false;
		}

		ResourceKey<Structure> key = findStructureKey(structureSet, selected);
		return switch (type) {
			case BURIED_TREASURE -> true;
			case DESERT_TEMPLE, VILLAGE -> true;
			case SHIPWRECK -> isValidMcsrShipwreck(
				seed, cx, cz, BuiltinStructures.SHIPWRECK_BEACHED.equals(key),
				buriedTreasureSet, chunkGenerator, randomState, biomeResolver, heightAccessor
			);
			case RUINED_PORTAL -> isValidSurfaceRuinedPortal(seed, cx, cz, key);
		};
	}

	/**
	 * Replicates ChunkGenerator.createStructures weighted selection & biome check for a chunk.
	 */
	private static Structure resolveSelectedStructure(
		final long seed,
		final int cx,
		final int cz,
		final StructureSet structureSet,
		final NoiseBasedChunkGenerator chunkGenerator,
		final RandomState randomState,
		final BiomeResolver biomeResolver,
		final LevelHeightAccessor heightAccessor
	) {
		List<StructureSet.StructureSelectionEntry> entries = structureSet.structures();
		if (entries.size() == 1) {
			Structure single = entries.get(0).structure().value();
			return matchesStructureBiome(single, entries.get(0).structure().unwrapKey().orElse(null), cx, cz, chunkGenerator, randomState, biomeResolver, heightAccessor)
				? single
				: null;
		}

		ArrayList<StructureSet.StructureSelectionEntry> options = new ArrayList<>(entries);
		WorldgenRandom random = new WorldgenRandom(new LegacyRandomSource(0L));
		random.setLargeFeatureSeed(seed, cx, cz);
		int totalWeight = 0;
		for (StructureSet.StructureSelectionEntry option : options) {
			totalWeight += option.weight();
		}

		while (!options.isEmpty()) {
			int choice = random.nextInt(totalWeight);
			int index = 0;
			for (StructureSet.StructureSelectionEntry option : options) {
				choice -= option.weight();
				if (choice < 0) {
					break;
				}
				index++;
			}

			StructureSet.StructureSelectionEntry picked = options.get(index);
			Structure structure = picked.structure().value();
			ResourceKey<Structure> key = picked.structure().unwrapKey().orElse(null);
			if (matchesStructureBiome(structure, key, cx, cz, chunkGenerator, randomState, biomeResolver, heightAccessor)) {
				return structure;
			}

			options.remove(index);
			totalWeight -= picked.weight();
		}

		return null;
	}

	private static boolean matchesStructureBiome(
		final Structure structure,
		final ResourceKey<Structure> key,
		final int cx,
		final int cz,
		final NoiseBasedChunkGenerator chunkGenerator,
		final RandomState randomState,
		final BiomeResolver biomeResolver,
		final LevelHeightAccessor heightAccessor
	) {
		boolean isBuriedTreasure = BuiltinStructures.BURIED_TREASURE.equals(key);
		boolean isOceanShipwreck = BuiltinStructures.SHIPWRECK.equals(key);
		int sampleX = isBuriedTreasure ? (cx << 4) + 9 : (cx << 4) + 8;
		int sampleZ = isBuriedTreasure ? (cz << 4) + 9 : (cz << 4) + 8;

		Heightmap.Types heightmap = (isBuriedTreasure || isOceanShipwreck)
			? Heightmap.Types.OCEAN_FLOOR_WG
			: Heightmap.Types.WORLD_SURFACE_WG;

		int surfaceY = chunkGenerator.getFirstOccupiedHeight(sampleX, sampleZ, heightmap, heightAccessor, randomState);
		Holder<Biome> surfaceBiome = biomeResolver.getNoiseBiome(
			QuartPos.fromBlock(sampleX),
			QuartPos.fromBlock(surfaceY),
			QuartPos.fromBlock(sampleZ)
		);
		return structure.biomes().contains(surfaceBiome);
	}

	private static boolean isValidMcsrShipwreck(
		final long seed,
		final int cx,
		final int cz,
		final boolean isBeached,
		final StructureSet buriedTreasureSet,
		final NoiseBasedChunkGenerator chunkGenerator,
		final RandomState randomState,
		final BiomeResolver biomeResolver,
		final LevelHeightAccessor heightAccessor
	) {
		// Replicate ShipwreckStructure.generatePieces template selection.
		WorldgenRandom random = new WorldgenRandom(new LegacyRandomSource(0L));
		random.setLargeFeatureSeed(seed, cx, cz);
		Rotation.getRandom(random);
		int templateCount = isBeached ? 11 : 20;
		int templateIdx = random.nextInt(templateCount);

		// Reject all *_fronthalf* templates because they lack treasure_chest (and often map_chest).
		boolean isFrontHalf = isBeached
			? (templateIdx == 2 || templateIdx == 5 || templateIdx == 9)
			: (templateIdx == 2 || templateIdx == 5 || templateIdx == 8 || templateIdx == 12 || templateIdx == 15 || templateIdx == 18);
		if (isFrontHalf) {
			return false;
		}

		// Guarantee at least one valid Buried Treasure exists nearby so treasure maps resolve close to spawn.
		return hasBuriedTreasureNear(
			seed,
			new ChunkPos(cx, cz),
			SHIPWRECK_TREASURE_SEARCH_RADIUS_CHUNKS,
			buriedTreasureSet,
			chunkGenerator,
			randomState,
			biomeResolver,
			heightAccessor
		);
	}

	private static boolean hasBuriedTreasureNear(
		final long seed,
		final ChunkPos centerChunk,
		final int radiusChunks,
		final StructureSet buriedTreasureSet,
		final NoiseBasedChunkGenerator chunkGenerator,
		final RandomState randomState,
		final BiomeResolver biomeResolver,
		final LevelHeightAccessor heightAccessor
	) {
		if (!(buriedTreasureSet.placement() instanceof RandomSpreadStructurePlacement spread)) {
			return false;
		}

		Structure treasureStructure = buriedTreasureSet.structures().get(0).structure().value();
		for (int cx = centerChunk.x() - radiusChunks; cx <= centerChunk.x() + radiusChunks; cx++) {
			for (int cz = centerChunk.z() - radiusChunks; cz <= centerChunk.z() + radiusChunks; cz++) {
				if (isChunkValidPlacement(seed, spread, cx, cz)
					&& matchesStructureBiome(
						treasureStructure,
						BuiltinStructures.BURIED_TREASURE,
						cx,
						cz,
						chunkGenerator,
						randomState,
						biomeResolver,
						heightAccessor
					)) {
					return true;
				}
			}
		}

		return false;
	}

	private static boolean isValidSurfaceRuinedPortal(final long seed, final int cx, final int cz, final ResourceKey<Structure> key) {
		if (key == null || BuiltinStructures.RUINED_PORTAL_OCEAN.equals(key) || BuiltinStructures.RUINED_PORTAL_NETHER.equals(key)) {
			return false;
		}

		if (BuiltinStructures.RUINED_PORTAL_STANDARD.equals(key) || BuiltinStructures.RUINED_PORTAL_MOUNTAIN.equals(key)) {
			// Setup 0 (weight 0.5) is underground / in-mountain; setup 1 (weight 0.5) is ON_LAND_SURFACE.
			WorldgenRandom random = new WorldgenRandom(new LegacyRandomSource(0L));
			random.setLargeFeatureSeed(seed, cx, cz);
			return random.nextFloat() >= 0.5F;
		}

		return true;
	}

	private static ResourceKey<Structure> findStructureKey(final StructureSet set, final Structure structure) {
		for (StructureSet.StructureSelectionEntry entry : set.structures()) {
			if (entry.structure().value() == structure) {
				return entry.structure().unwrapKey().orElse(null);
			}
		}
		return null;
	}
}
