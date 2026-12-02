package com.worldx.worldgen;

import com.worldx.config.WorldXConfig;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

/**
 * Ensures WorldX-generated seeds do not suffer unlucky zero-iron dud chests near spawn
 * (counting iron ingots, nuggets, blocks, buckets, or treasure maps) while preserving
 * pure Vanilla loot tables. Sampling happens purely in memory with map-search disabled
 * so the real Container and ExplorationMapFunction only execute once on the final chosen seed.
 */
public final class WorldXIronGuarantee {
	private static final Identifier BURIED_TREASURE_LOOT = Identifier.withDefaultNamespace("chests/buried_treasure");
	private static final Identifier SHIPWRECK_TREASURE_LOOT = Identifier.withDefaultNamespace("chests/shipwreck_treasure");
	private static final Identifier UNDERWATER_RUIN_SMALL_LOOT = Identifier.withDefaultNamespace("chests/underwater_ruin_small");
	private static final Identifier UNDERWATER_RUIN_BIG_LOOT = Identifier.withDefaultNamespace("chests/underwater_ruin_big");
	private static final Identifier RUINED_PORTAL_LOOT = Identifier.withDefaultNamespace("chests/ruined_portal");
	private static final Identifier DESERT_PYRAMID_LOOT = Identifier.withDefaultNamespace("chests/desert_pyramid");
	private static final Identifier JUNGLE_TEMPLE_LOOT = Identifier.withDefaultNamespace("chests/jungle_temple");
	private static final Identifier ABANDONED_CAMP_COMMON_LOOT = Identifier.withDefaultNamespace("chests/abandoned_camp_common_chest");
	private static final Identifier ABANDONED_CAMP_SECRET_LOOT = Identifier.withDefaultNamespace("chests/abandoned_camp_secret_chest");
	private static final Identifier TRIAL_CHAMBER_INTERSECTION_LOOT = Identifier.withDefaultNamespace("chests/trial_chambers/intersection");
	private static final Identifier TRIAL_CHAMBER_BARREL_LOOT = Identifier.withDefaultNamespace("chests/trial_chambers/intersection_barrel");

	private static final int SPAWN_RADIUS_BLOCKS_SQ = 260 * 260;
	private static final int MAX_REROLL_ATTEMPTS = 64;
	private static final long GOLDEN_RATIO_STEP = 0x9E3779B97F4A7C15L;
	private static final ThreadLocal<Boolean> REROLLING = ThreadLocal.withInitial(() -> Boolean.FALSE);
	private static final ThreadLocal<Boolean> DRY_RUN_SAMPLING = ThreadLocal.withInitial(() -> Boolean.FALSE);

	private WorldXIronGuarantee() {
	}

	public static boolean isDryRunSampling() {
		return DRY_RUN_SAMPLING.get();
	}

	public static boolean handleFillBeforeVanilla(
		final LootTable lootTable,
		final Optional<Identifier> randomSequence,
		final Container container,
		final LootParams params,
		final long originalSeed
	) {
		if (REROLLING.get() || randomSequence.isEmpty()) {
			return false;
		}

		Identifier sequence = randomSequence.get();
		if (!isTrackedLootTable(sequence)) {
			return false;
		}

		ServerLevel level = params.getLevel();
		if (level.dimension() != Level.OVERWORLD) {
			return false;
		}

		long worldSeed = level.getSeed();
		if (!WorldXConfig.isWorldXSeed(worldSeed)) {
			return false;
		}

		Vec3 origin = params.contextMap().get(LootContextParams.ORIGIN);
		if (origin == null) {
			return false;
		}

		BlockPos spawnPos = level.getRespawnData().pos();
		double dx = origin.x - spawnPos.getX();
		double dz = origin.z - spawnPos.getZ();
		if (dx * dx + dz * dz > SPAWN_RADIUS_BLOCKS_SQ) {
			return false;
		}

		boolean singleChestPerSeed = isSingleGuaranteePerSeed(sequence);
		String sequencePath = sequence.getPath();
		if (singleChestPerSeed && WorldXConfig.hasStructureLootGuarantee(worldSeed, sequencePath)) {
			return false;
		}

		long chosenSeed = originalSeed;
		boolean matched = false;

		DRY_RUN_SAMPLING.set(Boolean.TRUE);
		try {
			List<ItemStack> initialItems = lootTable.getRandomItems(params, originalSeed);
			if (meetsVanillaIronCriteria(sequence, initialItems)) {
				if (singleChestPerSeed) {
					WorldXConfig.markStructureLootGuaranteed(worldSeed, sequencePath);
				}
				return false;
			}

			int bestScore = scoreChest(sequence, initialItems);
			for (int attempt = 1; attempt <= MAX_REROLL_ATTEMPTS; attempt++) {
				long candidateSeed = originalSeed + attempt * GOLDEN_RATIO_STEP;
				List<ItemStack> candidateItems = lootTable.getRandomItems(params, candidateSeed);
				if (meetsVanillaIronCriteria(sequence, candidateItems)) {
					chosenSeed = candidateSeed;
					matched = true;
					break;
				}

				int score = scoreChest(sequence, candidateItems);
				if (score > bestScore) {
					bestScore = score;
					chosenSeed = candidateSeed;
				}
			}
		} finally {
			DRY_RUN_SAMPLING.set(Boolean.FALSE);
		}

		if (matched && singleChestPerSeed) {
			WorldXConfig.markStructureLootGuaranteed(worldSeed, sequencePath);
		}

		if (chosenSeed == originalSeed) {
			return false;
		}

		REROLLING.set(Boolean.TRUE);
		try {
			lootTable.fill(container, params, chosenSeed);
		} finally {
			REROLLING.set(Boolean.FALSE);
		}
		return true;
	}

	private static boolean isTrackedLootTable(final Identifier sequence) {
		return sequence.equals(BURIED_TREASURE_LOOT)
			|| sequence.equals(SHIPWRECK_TREASURE_LOOT)
			|| sequence.equals(UNDERWATER_RUIN_SMALL_LOOT)
			|| sequence.equals(UNDERWATER_RUIN_BIG_LOOT)
			|| sequence.equals(RUINED_PORTAL_LOOT)
			|| sequence.equals(DESERT_PYRAMID_LOOT)
			|| sequence.equals(JUNGLE_TEMPLE_LOOT)
			|| sequence.equals(ABANDONED_CAMP_COMMON_LOOT)
			|| sequence.equals(ABANDONED_CAMP_SECRET_LOOT)
			|| sequence.equals(TRIAL_CHAMBER_INTERSECTION_LOOT)
			|| sequence.equals(TRIAL_CHAMBER_BARREL_LOOT);
	}

	private static boolean isSingleGuaranteePerSeed(final Identifier sequence) {
		return sequence.equals(UNDERWATER_RUIN_SMALL_LOOT)
			|| sequence.equals(UNDERWATER_RUIN_BIG_LOOT)
			|| sequence.equals(DESERT_PYRAMID_LOOT)
			|| sequence.equals(JUNGLE_TEMPLE_LOOT)
			|| sequence.equals(ABANDONED_CAMP_COMMON_LOOT)
			|| sequence.equals(ABANDONED_CAMP_SECRET_LOOT)
			|| sequence.equals(TRIAL_CHAMBER_INTERSECTION_LOOT)
			|| sequence.equals(TRIAL_CHAMBER_BARREL_LOOT);
	}

	private static boolean meetsVanillaIronCriteria(final Identifier sequence, final List<ItemStack> items) {
		int ironUnits = countIronNuggetUnits(items); // 27 units = 3 iron ingots (including iron nuggets)
		if (sequence.equals(BURIED_TREASURE_LOOT) || sequence.equals(SHIPWRECK_TREASURE_LOOT)) {
			return ironUnits >= 36; // >= 4 iron ingots
		}
		if (sequence.equals(UNDERWATER_RUIN_SMALL_LOOT) || sequence.equals(UNDERWATER_RUIN_BIG_LOOT)) {
			return hasTreasureMap(items) || ironUnits >= 27;
		}
		if (sequence.equals(ABANDONED_CAMP_COMMON_LOOT) || sequence.equals(TRIAL_CHAMBER_BARREL_LOOT)) {
			return hasBucket(items) || ironUnits >= 27;
		}
		if (sequence.equals(RUINED_PORTAL_LOOT)) {
			return ironUnits >= 27 && hasIgnitionItem(items);
		}
		return ironUnits >= 27;
	}

	private static int scoreChest(final Identifier sequence, final List<ItemStack> items) {
		int score = countIronNuggetUnits(items);
		if ((sequence.equals(UNDERWATER_RUIN_SMALL_LOOT) || sequence.equals(UNDERWATER_RUIN_BIG_LOOT)) && hasTreasureMap(items)) {
			score += 36;
		} else if ((sequence.equals(ABANDONED_CAMP_COMMON_LOOT) || sequence.equals(TRIAL_CHAMBER_BARREL_LOOT)) && hasBucket(items)) {
			score += 27;
		} else if (sequence.equals(RUINED_PORTAL_LOOT) && hasIgnitionItem(items)) {
			score += 27;
		}
		return score;
	}

	private static int countIronNuggetUnits(final List<ItemStack> items) {
		int units = 0;
		for (ItemStack stack : items) {
			if (stack.isEmpty()) {
				continue;
			}
			if (stack.is(Items.IRON_NUGGET)) {
				units += stack.getCount();
			} else if (stack.is(Items.IRON_INGOT)) {
				units += stack.getCount() * 9;
			} else if (stack.is(Items.IRON_BLOCK)) {
				units += stack.getCount() * 81;
			}
		}
		return units;
	}

	private static boolean hasTreasureMap(final List<ItemStack> items) {
		for (ItemStack stack : items) {
			if (stack.is(Items.BURIED_TREASURE_MAP) || stack.is(Items.FILLED_MAP)) {
				return true;
			}
		}
		return false;
	}

	private static boolean hasBucket(final List<ItemStack> items) {
		for (ItemStack stack : items) {
			if (stack.is(Items.BUCKET)) {
				return true;
			}
		}
		return false;
	}

	private static boolean hasIgnitionItem(final List<ItemStack> items) {
		for (ItemStack stack : items) {
			if (stack.is(Items.FLINT_AND_STEEL) || stack.is(Items.FIRE_CHARGE)) {
				return true;
			}
		}
		return false;
	}
}
