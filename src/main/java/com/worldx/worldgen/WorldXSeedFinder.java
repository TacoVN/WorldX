package com.worldx.worldgen;

import com.worldx.config.WorldXSeedType;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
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
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.structure.BuiltinStructureSets;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import net.minecraft.world.level.levelgen.synth.NormalNoise;
import org.jspecify.annotations.Nullable;

/**
 * Multi-threaded Minecraft 26.3 seed finder matching exact Vanilla NoiseSpawnFinder,
 * StructurePlacement RNG, ExclusionZone, Jigsaw footprint biomes, Nether complex proximity,
 * and MCSR structure quality rules.
 */
public final class WorldXSeedFinder {
	private static final int MAX_ATTEMPTS_SINGLE = 400_000;
	private static final int TREASURE_MAP_SEARCH_RADIUS_CHUNKS = 12;
	private static final int OUTPOST_VILLAGE_EXCLUSION_CHUNKS = 10;
	private static final int RUINED_PORTAL_COMPANION_RADIUS_CHUNKS = 10;
	private static final int NETHER_BASTION_RADIUS_CHUNKS = 9;
	private static final int NETHER_BASTION_PREFILTER_MARGIN_CHUNKS = 3;
	private static final int NETHER_FORTRESS_FROM_BASTION_RADIUS_CHUNKS = 16;
	private static final int TRIAL_CHAMBER_SAMPLE_Y = -30;

	private static final List<WorldXSeedType> RUINED_PORTAL_COMPANION_TYPES = List.of(
		WorldXSeedType.VILLAGE,
		WorldXSeedType.SHIPWRECK,
		WorldXSeedType.OCEAN_RUINS,
		WorldXSeedType.BURIED_TREASURE,
		WorldXSeedType.DESERT_TEMPLE,
		WorldXSeedType.JUNGLE_TEMPLE,
		WorldXSeedType.PILLAGER_OUTPOST,
		WorldXSeedType.ABANDONED_CAMP
	);

	private WorldXSeedFinder() {
	}

	public record SearchResult(long seed, WorldXSeedType matchedType) {
		public String formatLabel() {
			return this.matchedType.displayName().getString();
		}

		public String formatWorldName() {
			return this.matchedType.shortCode() + ": " + this.seed;
		}
	}

	public static Optional<SearchResult> findSeed(
		final RegistryAccess registries,
		final NoiseBasedChunkGenerator chunkGenerator,
		final List<WorldXSeedType> selectedTypes
	) {
		if (selectedTypes.isEmpty()) {
			return Optional.empty();
		}

		// Pick one target type uniformly at random (100% / N equal split).
		WorldXSeedType targetType = selectedTypes.get(ThreadLocalRandom.current().nextInt(selectedTypes.size()));

		HolderGetter<NormalNoise> noiseRegistry = registries.lookupOrThrow(Registries.NOISE);
		Registry<StructureSet> structureSetRegistry = registries.lookupOrThrow(Registries.STRUCTURE_SET);
		NoiseGeneratorSettings generatorSettings = chunkGenerator.generatorSettings().value();
		BiomeSource biomeSource = chunkGenerator.getBiomeSource();
		LevelHeightAccessor heightAccessor = LevelHeightAccessor.create(
			generatorSettings.noiseSettings().minY(),
			generatorSettings.noiseSettings().height()
		);

		Map<WorldXSeedType, StructureSet> structureSets = new EnumMap<>(WorldXSeedType.class);
		for (WorldXSeedType type : WorldXSeedType.values()) {
			StructureSet set = structureSetRegistry.getValue(type.structureSetKey());
			if (set == null) {
				if (type == targetType) {
					return Optional.empty();
				}
				continue;
			}
			structureSets.put(type, set);
		}

		StructureSet netherComplexSet = structureSetRegistry.getValue(BuiltinStructureSets.NETHER_COMPLEXES);
		RandomSpreadStructurePlacement netherSpread = (netherComplexSet != null
			&& netherComplexSet.placement() instanceof RandomSpreadStructurePlacement spread)
			? spread
			: null;
		LevelStem netherStem = registries.lookupOrThrow(Registries.LEVEL_STEM).getValue(LevelStem.NETHER);
		NoiseBasedChunkGenerator netherGenerator = (netherStem != null && netherStem.generator() instanceof NoiseBasedChunkGenerator ng)
			? ng
			: null;
		Structure bastionStructure = netherComplexSet != null ? findStructureByKey(netherComplexSet, BuiltinStructures.BASTION_REMNANT) : null;

		int workerCount = Math.max(1, Math.min(Runtime.getRuntime().availableProcessors() - 1, 6));
		AtomicLong testedCounter = new AtomicLong();
		AtomicBoolean done = new AtomicBoolean(false);
		AtomicReference<Long> foundSeed = new AtomicReference<>();

		List<Thread> workers = new ArrayList<>(workerCount);
		for (int i = 0; i < workerCount; i++) {
			Thread worker = new Thread(() -> {
				ThreadLocalRandom rng = ThreadLocalRandom.current();
				while (!done.get()) {
					long attempt = testedCounter.incrementAndGet();
					if (attempt > MAX_ATTEMPTS_SINGLE) {
						break;
					}

					long candidateSeed = rng.nextLong();
					if (candidateSeed == 0L) {
						continue;
					}

					if (matchesRequirement(
						candidateSeed,
						targetType,
						structureSets,
						netherComplexSet,
						netherSpread,
						netherGenerator,
						bastionStructure,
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
				done.set(true);
				break;
			}
		}

		Long result = foundSeed.get();
		return result != null ? Optional.of(new SearchResult(result, targetType)) : Optional.empty();
	}

	private static boolean matchesRequirement(
		final long seed,
		final WorldXSeedType targetType,
		final Map<WorldXSeedType, StructureSet> structureSets,
		final @Nullable StructureSet netherComplexSet,
		final @Nullable RandomSpreadStructurePlacement netherSpread,
		final @Nullable NoiseBasedChunkGenerator netherGenerator,
		final @Nullable Structure bastionStructure,
		final HolderGetter<NormalNoise> noiseRegistry,
		final NoiseGeneratorSettings generatorSettings,
		final NoiseBasedChunkGenerator chunkGenerator,
		final BiomeSource biomeSource,
		final LevelHeightAccessor heightAccessor
	) {
		// Stage 1: pure-integer placement pre-filters around origin before allocating RandomState.
		if (targetType != WorldXSeedType.BURIED_TREASURE) {
			StructurePlacement placement = structureSets.get(targetType).placement();
			if (placement instanceof RandomSpreadStructurePlacement spread) {
				if (!hasPlacementNear(seed, spread, 0, 0, targetType.searchRadiusChunks() + 24)) {
					return false;
				}
			}
		}

		if (netherComplexSet != null && netherSpread != null
			&& !scanBastionChunks(seed, netherComplexSet, netherSpread, 0, 0, NETHER_BASTION_RADIUS_CHUNKS + NETHER_BASTION_PREFILTER_MARGIN_CHUNKS, false, null)) {
			return false;
		}

		// Stage 2: exact MC 26.3 RandomState, NoiseSpawnFinder origin, Pie-Chart Bastion check, and Overworld structure check.
		RandomState randomState = RandomState.create(noiseRegistry, seed, generatorSettings);
		ChunkPos spawnChunk = chunkGenerator.getOrigin(randomState);

		List<ChunkPos> bastionCandidates = null;
		if (netherComplexSet != null && netherSpread != null) {
			bastionCandidates = new ArrayList<>(2);
			if (!scanBastionChunks(
				seed,
				netherComplexSet,
				netherSpread,
				spawnChunk.x() >> 3,
				spawnChunk.z() >> 3,
				NETHER_BASTION_RADIUS_CHUNKS,
				true,
				bastionCandidates
			)) {
				return false;
			}
		}

		BiomeResolver biomeResolver = biomeSource.createCachingResolver(randomState);
		if (!hasValidStructureNear(
			seed,
			spawnChunk,
			targetType,
			targetType.searchRadiusChunks(),
			structureSets,
			chunkGenerator,
			randomState,
			biomeResolver,
			heightAccessor,
			true
		)) {
			return false;
		}

		// Stage 3: verify a Bastion near Nether entry has valid biome (not Basalt Deltas) AND a Fortress within 16 chunks.
		if (bastionCandidates != null && netherComplexSet != null && netherSpread != null
			&& netherGenerator != null && bastionStructure != null) {
			return hasValidBastionAndFortress(
				seed,
				bastionCandidates,
				netherComplexSet,
				netherSpread,
				bastionStructure,
				netherGenerator,
				noiseRegistry
			);
		}

		return true;
	}

	private static boolean scanBastionChunks(
		final long seed,
		final StructureSet netherComplexSet,
		final RandomSpreadStructurePlacement placement,
		final int centerX,
		final int centerZ,
		final int radiusChunks,
		final boolean euclidean,
		final @Nullable List<ChunkPos> out
	) {
		int minCx = centerX - radiusChunks;
		int maxCx = centerX + radiusChunks;
		int minCz = centerZ - radiusChunks;
		int maxCz = centerZ + radiusChunks;
		int radiusSq = radiusChunks * radiusChunks;
		int spacing = placement.spacing();
		int minGridX = Math.floorDiv(minCx, spacing);
		int maxGridX = Math.floorDiv(maxCx, spacing);
		int minGridZ = Math.floorDiv(minCz, spacing);
		int maxGridZ = Math.floorDiv(maxCz, spacing);

		List<StructureSet.StructureSelectionEntry> entries = netherComplexSet.structures();
		int totalWeight = sumStructureWeights(entries);

		WorldgenRandom random = new WorldgenRandom(new LegacyRandomSource(0L));
		for (int gx = minGridX; gx <= maxGridX; gx++) {
			for (int gz = minGridZ; gz <= maxGridZ; gz++) {
				ChunkPos candidate = placement.getPotentialStructureChunk(seed, gx * spacing, gz * spacing);
				int cx = candidate.x();
				int cz = candidate.z();
				if (cx < minCx || cx > maxCx || cz < minCz || cz > maxCz) {
					continue;
				}
				if (euclidean && !isWithinRadiusSq(cx, cz, centerX, centerZ, radiusSq)) {
					continue;
				}
				if (!placement.applyAdditionalChunkRestrictions(cx, cz, seed)) {
					continue;
				}

				ResourceKey<Structure> picked = pickFirstNetherStructure(random, seed, cx, cz, entries, totalWeight);
				if (BuiltinStructures.BASTION_REMNANT.equals(picked)) {
					if (out == null) {
						return true;
					}
					out.add(candidate);
				}
			}
		}

		return out != null && !out.isEmpty();
	}

	private static boolean hasValidBastionAndFortress(
		final long seed,
		final List<ChunkPos> bastionCandidates,
		final StructureSet netherComplexSet,
		final RandomSpreadStructurePlacement netherSpread,
		final Structure bastionStructure,
		final NoiseBasedChunkGenerator netherGenerator,
		final HolderGetter<NormalNoise> noiseRegistry
	) {
		RandomState netherRandomState = RandomState.create(noiseRegistry, seed, netherGenerator.generatorSettings().value());
		BiomeResolver netherBiomeResolver = netherGenerator.getBiomeSource().createCachingResolver(netherRandomState);
		for (ChunkPos bastionChunk : bastionCandidates) {
			if (!isValidBastionBiome(bastionChunk, bastionStructure, netherBiomeResolver)) {
				continue;
			}
			if (hasValidFortressNearBastion(
				seed,
				netherComplexSet,
				netherSpread,
				bastionChunk,
				NETHER_FORTRESS_FROM_BASTION_RADIUS_CHUNKS,
				bastionStructure,
				netherBiomeResolver
			)) {
				return true;
			}
		}
		return false;
	}

	private static boolean hasValidFortressNearBastion(
		final long seed,
		final StructureSet netherComplexSet,
		final RandomSpreadStructurePlacement placement,
		final ChunkPos bastionChunk,
		final int radiusChunks,
		final Structure bastionStructure,
		final BiomeResolver netherBiomeResolver
	) {
		int centerX = bastionChunk.x();
		int centerZ = bastionChunk.z();
		int minCx = centerX - radiusChunks;
		int maxCx = centerX + radiusChunks;
		int minCz = centerZ - radiusChunks;
		int maxCz = centerZ + radiusChunks;
		int radiusSq = radiusChunks * radiusChunks;
		int spacing = placement.spacing();
		int minGridX = Math.floorDiv(minCx, spacing);
		int maxGridX = Math.floorDiv(maxCx, spacing);
		int minGridZ = Math.floorDiv(minCz, spacing);
		int maxGridZ = Math.floorDiv(maxCz, spacing);

		List<StructureSet.StructureSelectionEntry> entries = netherComplexSet.structures();
		int totalWeight = sumStructureWeights(entries);

		WorldgenRandom random = new WorldgenRandom(new LegacyRandomSource(0L));
		for (int gx = minGridX; gx <= maxGridX; gx++) {
			for (int gz = minGridZ; gz <= maxGridZ; gz++) {
				ChunkPos candidate = placement.getPotentialStructureChunk(seed, gx * spacing, gz * spacing);
				int cx = candidate.x();
				int cz = candidate.z();
				if (cx < minCx || cx > maxCx || cz < minCz || cz > maxCz) {
					continue;
				}
				if ((cx == centerX && cz == centerZ) || !isWithinRadiusSq(cx, cz, centerX, centerZ, radiusSq)) {
					continue;
				}
				if (!placement.applyAdditionalChunkRestrictions(cx, cz, seed)) {
					continue;
				}

				ResourceKey<Structure> picked = pickFirstNetherStructure(random, seed, cx, cz, entries, totalWeight);
				if (BuiltinStructures.FORTRESS.equals(picked)) {
					return true;
				}
				// In Basalt Deltas, a BASTION_REMNANT pick falls back to FORTRESS in Vanilla ChunkGenerator.
				if (BuiltinStructures.BASTION_REMNANT.equals(picked)
					&& !isValidBastionBiome(candidate, bastionStructure, netherBiomeResolver)) {
					return true;
				}
			}
		}
		return false;
	}

	private static boolean isValidBastionBiome(
		final ChunkPos chunk,
		final Structure bastionStructure,
		final BiomeResolver netherBiomeResolver
	) {
		Holder<Biome> biome = netherBiomeResolver.getNoiseBiome(
			QuartPos.fromBlock((chunk.x() << 4) + 8),
			QuartPos.fromBlock(33),
			QuartPos.fromBlock((chunk.z() << 4) + 8)
		);
		return bastionStructure.biomes().contains(biome);
	}

	private static boolean isWithinRadiusSq(final int cx, final int cz, final int centerX, final int centerZ, final int radiusSq) {
		int dx = cx - centerX;
		int dz = cz - centerZ;
		return dx * dx + dz * dz <= radiusSq;
	}

	private static int sumStructureWeights(final List<StructureSet.StructureSelectionEntry> entries) {
		int totalWeight = 0;
		for (StructureSet.StructureSelectionEntry entry : entries) {
			totalWeight += entry.weight();
		}
		return totalWeight;
	}

	private static @Nullable ResourceKey<Structure> pickFirstNetherStructure(
		final WorldgenRandom random,
		final long seed,
		final int cx,
		final int cz,
		final List<StructureSet.StructureSelectionEntry> entries,
		final int totalWeight
	) {
		random.setLargeFeatureSeed(seed, cx, cz);
		int choice = random.nextInt(totalWeight);
		for (StructureSet.StructureSelectionEntry entry : entries) {
			choice -= entry.weight();
			if (choice < 0) {
				return entry.structure().unwrapKey().orElse(null);
			}
		}
		return null;
	}

	private static @Nullable Structure findStructureByKey(final StructureSet set, final ResourceKey<Structure> targetKey) {
		for (StructureSet.StructureSelectionEntry entry : set.structures()) {
			if (entry.structure().unwrapKey().filter(targetKey::equals).isPresent()) {
				return entry.structure().value();
			}
		}
		return null;
	}

	private static boolean hasPlacementNear(
		final long seed,
		final RandomSpreadStructurePlacement placement,
		final int centerX,
		final int centerZ,
		final int radiusChunks
	) {
		int minCx = centerX - radiusChunks;
		int maxCx = centerX + radiusChunks;
		int minCz = centerZ - radiusChunks;
		int maxCz = centerZ + radiusChunks;
		int spacing = placement.spacing();
		int minGridX = Math.floorDiv(minCx, spacing);
		int maxGridX = Math.floorDiv(maxCx, spacing);
		int minGridZ = Math.floorDiv(minCz, spacing);
		int maxGridZ = Math.floorDiv(maxCz, spacing);

		for (int gx = minGridX; gx <= maxGridX; gx++) {
			for (int gz = minGridZ; gz <= maxGridZ; gz++) {
				ChunkPos candidate = placement.getPotentialStructureChunk(seed, gx * spacing, gz * spacing);
				int cx = candidate.x();
				int cz = candidate.z();
				if (cx >= minCx && cx <= maxCx && cz >= minCz && cz <= maxCz
					&& placement.applyAdditionalChunkRestrictions(cx, cz, seed)) {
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
		final int radius,
		final Map<WorldXSeedType, StructureSet> structureSets,
		final NoiseBasedChunkGenerator chunkGenerator,
		final RandomState randomState,
		final BiomeResolver biomeResolver,
		final LevelHeightAccessor heightAccessor,
		final boolean checkCompanionForPortal
	) {
		StructureSet structureSet = structureSets.get(type);
		if (structureSet == null || !(structureSet.placement() instanceof RandomSpreadStructurePlacement spread)) {
			return false;
		}

		int minCx = centerChunk.x() - radius;
		int maxCx = centerChunk.x() + radius;
		int minCz = centerChunk.z() - radius;
		int maxCz = centerChunk.z() + radius;

		if (spread.spacing() == 1) {
			for (int cx = minCx; cx <= maxCx; cx++) {
				for (int cz = minCz; cz <= maxCz; cz++) {
					if (isChunkValidPlacement(seed, spread, cx, cz)
						&& verifyChunkGeneratesType(
							seed, cx, cz, type, centerChunk, structureSet, structureSets,
							chunkGenerator, randomState, biomeResolver, heightAccessor, checkCompanionForPortal
						)) {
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
					&& verifyChunkGeneratesType(
						seed, cx, cz, type, centerChunk, structureSet, structureSets,
						chunkGenerator, randomState, biomeResolver, heightAccessor, checkCompanionForPortal
					)) {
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
		final ChunkPos spawnChunk,
		final StructureSet structureSet,
		final Map<WorldXSeedType, StructureSet> structureSets,
		final NoiseBasedChunkGenerator chunkGenerator,
		final RandomState randomState,
		final BiomeResolver biomeResolver,
		final LevelHeightAccessor heightAccessor,
		final boolean checkCompanionForPortal
	) {
		if (type == WorldXSeedType.PILLAGER_OUTPOST) {
			StructureSet villageSet = structureSets.get(WorldXSeedType.VILLAGE);
			if (villageSet != null && villageSet.placement() instanceof RandomSpreadStructurePlacement villageSpread) {
				if (hasPlacementNear(seed, villageSpread, cx, cz, OUTPOST_VILLAGE_EXCLUSION_CHUNKS)) {
					return false;
				}
			}
		}

		Structure selected = resolveSelectedStructure(seed, cx, cz, structureSet, chunkGenerator, randomState, biomeResolver, heightAccessor);
		if (selected == null) {
			return false;
		}

		if (type == WorldXSeedType.PILLAGER_OUTPOST && !matchesOutpostFootprint(selected, cx, cz, chunkGenerator, randomState, biomeResolver, heightAccessor)) {
			return false;
		}

		ResourceKey<Structure> key = findStructureKey(structureSet, selected);
		return switch (type) {
			case BURIED_TREASURE, DESERT_TEMPLE, VILLAGE, PILLAGER_OUTPOST, TRIAL_CHAMBER, ABANDONED_CAMP, JUNGLE_TEMPLE -> true;
			case OCEAN_RUINS -> hasBuriedTreasureNear(
				seed, new ChunkPos(cx, cz), TREASURE_MAP_SEARCH_RADIUS_CHUNKS,
				structureSets.get(WorldXSeedType.BURIED_TREASURE), chunkGenerator, randomState, biomeResolver, heightAccessor
			);
			case SHIPWRECK -> isValidMcsrShipwreck(
				seed, cx, cz, BuiltinStructures.SHIPWRECK_BEACHED.equals(key),
				structureSets.get(WorldXSeedType.BURIED_TREASURE), chunkGenerator, randomState, biomeResolver, heightAccessor
			);
			case RUINED_PORTAL -> isValidSurfaceRuinedPortal(seed, cx, cz, key)
				&& (!checkCompanionForPortal || hasCompanionIronStructure(
					seed, spawnChunk, new ChunkPos(cx, cz), structureSets, chunkGenerator, randomState, biomeResolver, heightAccessor
				));
		};
	}

	private static boolean matchesOutpostFootprint(
		final Structure structure,
		final int cx,
		final int cz,
		final NoiseBasedChunkGenerator chunkGenerator,
		final RandomState randomState,
		final BiomeResolver biomeResolver,
		final LevelHeightAccessor heightAccessor
	) {
		int baseX = cx << 4;
		int baseZ = cz << 4;
		int[][] offsets = {{0, 0}, {16, 0}, {-16, 0}, {0, 16}, {0, -16}};
		for (int[] offset : offsets) {
			int x = baseX + offset[0];
			int z = baseZ + offset[1];
			int y = chunkGenerator.getFirstOccupiedHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, heightAccessor, randomState);
			Holder<Biome> biome = biomeResolver.getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(y), QuartPos.fromBlock(z));
			if (!structure.biomes().contains(biome)) {
				return false;
			}
		}
		return true;
	}

	private static boolean hasCompanionIronStructure(
		final long seed,
		final ChunkPos spawnChunk,
		final ChunkPos portalChunk,
		final Map<WorldXSeedType, StructureSet> structureSets,
		final NoiseBasedChunkGenerator chunkGenerator,
		final RandomState randomState,
		final BiomeResolver biomeResolver,
		final LevelHeightAccessor heightAccessor
	) {
		for (WorldXSeedType companion : RUINED_PORTAL_COMPANION_TYPES) {
			if (hasValidStructureNear(
				seed, spawnChunk, companion, RUINED_PORTAL_COMPANION_RADIUS_CHUNKS,
				structureSets, chunkGenerator, randomState, biomeResolver, heightAccessor, false
			) || hasValidStructureNear(
				seed, portalChunk, companion, RUINED_PORTAL_COMPANION_RADIUS_CHUNKS,
				structureSets, chunkGenerator, randomState, biomeResolver, heightAccessor, false
			)) {
				return true;
			}
		}
		return false;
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
		if (BuiltinStructures.TRIAL_CHAMBERS.equals(key)) {
			int sampleX = (cx << 4) + 8;
			int sampleZ = (cz << 4) + 8;
			Holder<Biome> undergroundBiome = biomeResolver.getNoiseBiome(
				QuartPos.fromBlock(sampleX),
				QuartPos.fromBlock(TRIAL_CHAMBER_SAMPLE_Y),
				QuartPos.fromBlock(sampleZ)
			);
			return structure.biomes().contains(undergroundBiome);
		}

		boolean isBuriedTreasure = BuiltinStructures.BURIED_TREASURE.equals(key);
		boolean isUnderwaterOceanFloor = BuiltinStructures.SHIPWRECK.equals(key)
			|| BuiltinStructures.OCEAN_RUIN_COLD.equals(key)
			|| BuiltinStructures.OCEAN_RUIN_WARM.equals(key);
		int sampleX = isBuriedTreasure ? (cx << 4) + 9 : (cx << 4) + 8;
		int sampleZ = isBuriedTreasure ? (cz << 4) + 9 : (cz << 4) + 8;

		Heightmap.Types heightmap = (isBuriedTreasure || isUnderwaterOceanFloor)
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
		if (buriedTreasureSet == null) {
			return false;
		}

		WorldgenRandom random = new WorldgenRandom(new LegacyRandomSource(0L));
		random.setLargeFeatureSeed(seed, cx, cz);
		Rotation.getRandom(random);
		int templateCount = isBeached ? 11 : 20;
		int templateIdx = random.nextInt(templateCount);

		// Allow upsidedown_fronthalf* (ocean indices 2, 12) because they include map_chest.
		// Reject rightsideup_fronthalf* and sideways_fronthalf* which lack both treasure_chest and map_chest.
		boolean lacksMapAndTreasure = isBeached
			? (templateIdx == 2 || templateIdx == 5 || templateIdx == 9)
			: (templateIdx == 5 || templateIdx == 8 || templateIdx == 15 || templateIdx == 18);
		if (lacksMapAndTreasure) {
			return false;
		}

		return hasBuriedTreasureNear(
			seed,
			new ChunkPos(cx, cz),
			TREASURE_MAP_SEARCH_RADIUS_CHUNKS,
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
		if (buriedTreasureSet == null || !(buriedTreasureSet.placement() instanceof RandomSpreadStructurePlacement spread)) {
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
