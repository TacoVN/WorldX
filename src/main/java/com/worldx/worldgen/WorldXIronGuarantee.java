package com.worldx.worldgen;

import com.worldx.config.WorldXConfig;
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
 * pure Vanilla loot tables through deterministic re-rolling.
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

	private WorldXIronGuarantee() {
	}

	public static void ensureMinimumIron(
		final LootTable lootTable,
		final Optional<Identifier> randomSequence,
		final Container container,
		final LootParams params,
		final long originalSeed
	) {
		if (REROLLING.get() || randomSequence.isEmpty()) {
			return;
		}

		Identifier sequence = randomSequence.get();
		if (!isTrackedLootTable(sequence)) {
			return;
		}

		ServerLevel level = params.getLevel();
		if (level.dimension() != Level.OVERWORLD) {
			return;
		}

		long worldSeed = level.getSeed();
		if (!WorldXConfig.isWorldXSeed(worldSeed)) {
			return;
		}

		Vec3 origin = params.contextMap().get(LootContextParams.ORIGIN);
		if (origin == null) {
			return;
		}

		BlockPos spawnPos = level.getRespawnData().pos();
		double dx = origin.x - spawnPos.getX();
		double dz = origin.z - spawnPos.getZ();
		if (dx * dx + dz * dz > SPAWN_RADIUS_BLOCKS_SQ) {
			return;
		}

		boolean singleChestPerSeed = isSingleGuaranteePerSeed(sequence);
		String sequencePath = sequence.getPath();
		if (singleChestPerSeed && WorldXConfig.hasStructureLootGuarantee(worldSeed, sequencePath)) {
			return;
		}

		if (meetsVanillaIronCriteria(sequence, container)) {
			if (singleChestPerSeed) {
				WorldXConfig.markStructureLootGuaranteed(worldSeed, sequencePath);
			}
			return;
		}

		REROLLING.set(Boolean.TRUE);
		try {
			int bestScore = scoreChest(sequence, container);
			long bestSeed = originalSeed;

			for (int attempt = 1; attempt <= MAX_REROLL_ATTEMPTS; attempt++) {
				long candidateSeed = originalSeed + attempt * GOLDEN_RATIO_STEP;
				container.clearContent();
				lootTable.fill(container, params, candidateSeed);

				if (meetsVanillaIronCriteria(sequence, container)) {
					if (singleChestPerSeed) {
						WorldXConfig.markStructureLootGuaranteed(worldSeed, sequencePath);
					}
					return;
				}

				int score = scoreChest(sequence, container);
				if (score > bestScore) {
					bestScore = score;
					bestSeed = candidateSeed;
				}
			}

			if (bestSeed != originalSeed + MAX_REROLL_ATTEMPTS * GOLDEN_RATIO_STEP) {
				container.clearContent();
				lootTable.fill(container, params, bestSeed);
			}
		} finally {
			REROLLING.set(Boolean.FALSE);
		}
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

	private static boolean meetsVanillaIronCriteria(final Identifier sequence, final Container container) {
		int ironUnits = countIronNuggetUnits(container); // 27 units = 3 iron ingots (including iron nuggets)
		if (sequence.equals(BURIED_TREASURE_LOOT) || sequence.equals(SHIPWRECK_TREASURE_LOOT)) {
			return ironUnits >= 36; // >= 4 iron ingots
		}
		if (sequence.equals(UNDERWATER_RUIN_SMALL_LOOT) || sequence.equals(UNDERWATER_RUIN_BIG_LOOT)) {
			return hasTreasureMap(container) || ironUnits >= 27;
		}
		if (sequence.equals(ABANDONED_CAMP_COMMON_LOOT) || sequence.equals(TRIAL_CHAMBER_BARREL_LOOT)) {
			return hasBucket(container) || ironUnits >= 27;
		}
		return ironUnits >= 27;
	}

	private static int scoreChest(final Identifier sequence, final Container container) {
		int score = countIronNuggetUnits(container);
		if ((sequence.equals(UNDERWATER_RUIN_SMALL_LOOT) || sequence.equals(UNDERWATER_RUIN_BIG_LOOT)) && hasTreasureMap(container)) {
			score += 36;
		} else if ((sequence.equals(ABANDONED_CAMP_COMMON_LOOT) || sequence.equals(TRIAL_CHAMBER_BARREL_LOOT)) && hasBucket(container)) {
			score += 27;
		} else if (sequence.equals(RUINED_PORTAL_LOOT) && hasIgnitionItem(container)) {
			score += 9;
		}
		return score;
	}

	private static int countIronNuggetUnits(final Container container) {
		int units = 0;
		int size = container.getContainerSize();
		for (int i = 0; i < size; i++) {
			ItemStack stack = container.getItem(i);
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

	private static boolean hasTreasureMap(final Container container) {
		int size = container.getContainerSize();
		for (int i = 0; i < size; i++) {
			ItemStack stack = container.getItem(i);
			if (stack.is(Items.BURIED_TREASURE_MAP) || stack.is(Items.FILLED_MAP)) {
				return true;
			}
		}
		return false;
	}

	private static boolean hasBucket(final Container container) {
		int size = container.getContainerSize();
		for (int i = 0; i < size; i++) {
			if (container.getItem(i).is(Items.BUCKET)) {
				return true;
			}
		}
		return false;
	}

	private static boolean hasIgnitionItem(final Container container) {
		int size = container.getContainerSize();
		for (int i = 0; i < size; i++) {
			ItemStack stack = container.getItem(i);
			if (stack.is(Items.FLINT_AND_STEEL) || stack.is(Items.FIRE_CHARGE)) {
				return true;
			}
		}
		return false;
	}
}
