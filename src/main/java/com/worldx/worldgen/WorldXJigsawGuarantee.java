package com.worldx.worldgen;

import com.mojang.datafixers.util.Either;
import com.worldx.config.WorldXConfig;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.data.worldgen.PillagerOutpostPools;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.structures.JigsawStructure;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

/**
 * Ensures WorldX-tracked seeds generate Iron Golem cages in Pillager Outposts
 * and chest-bearing campsites in Abandoned Camps using deterministic vanilla Jigsaw rerolls,
 * while always verifying context.isValidBiome(stub) so structures are never discarded.
 */
public final class WorldXJigsawGuarantee {
	private static final int MAX_REROLL_ATTEMPTS = 32;
	private static final long GOLDEN_RATIO_STEP = 0x9E3779B97F4A7C15L;
	private static final String OUTPOST_GOLEM_CAGE_PATH = "pillager_outpost/feature_cage1";
	private static final ThreadLocal<Boolean> REROLLING = ThreadLocal.withInitial(() -> Boolean.FALSE);

	private WorldXJigsawGuarantee() {
	}

	public static Optional<Structure.GenerationStub> ensureRequiredPieces(
		final JigsawStructure structure,
		final Structure.GenerationContext context,
		final Optional<Structure.GenerationStub> originalStub
	) {
		if (REROLLING.get() || originalStub.isEmpty() || !WorldXConfig.isWorldXSeed(context.seed())) {
			return originalStub;
		}

		TargetKind targetKind = classifyStructure(structure.getStartPool());
		if (targetKind == TargetKind.NONE) {
			return originalStub;
		}

		if (!context.isValidBiome(originalStub.get())) {
			return originalStub;
		}

		StructurePiecesBuilder originalBuilder = originalStub.get().getPiecesBuilder();
		if (matchesTargetPieces(originalBuilder, context.structureTemplateManager(), targetKind)) {
			return Optional.of(new Structure.GenerationStub(originalStub.get().position(), Either.right(originalBuilder)));
		}

		ChunkPos chunkPos = context.chunkPos();
		REROLLING.set(Boolean.TRUE);
		try {
			for (int attempt = 1; attempt <= MAX_REROLL_ATTEMPTS; attempt++) {
				WorldgenRandom shiftedRandom = new WorldgenRandom(new LegacyRandomSource(0L));
				shiftedRandom.setLargeFeatureSeed(context.seed() + attempt * GOLDEN_RATIO_STEP, chunkPos.x(), chunkPos.z());

				Structure.GenerationContext shiftedContext = new Structure.GenerationContext(
					context.registryAccess(),
					context.chunkGenerator(),
					context.biomeSource(),
					context.climateSampler(),
					context.biomeResolver(),
					context.randomState(),
					context.structureTemplateManager(),
					shiftedRandom,
					context.seed(),
					chunkPos,
					context.heightAccessor(),
					context.validBiome()
				);

				Optional<Structure.GenerationStub> candidate = structure.findGenerationPoint(shiftedContext);
				if (candidate.isEmpty() || !context.isValidBiome(candidate.get())) {
					continue;
				}

				StructurePiecesBuilder candidateBuilder = candidate.get().getPiecesBuilder();
				if (matchesTargetPieces(candidateBuilder, context.structureTemplateManager(), targetKind)) {
					return Optional.of(new Structure.GenerationStub(candidate.get().position(), Either.right(candidateBuilder)));
				}
			}
		} finally {
			REROLLING.set(Boolean.FALSE);
		}

		return Optional.of(new Structure.GenerationStub(originalStub.get().position(), Either.right(originalBuilder)));
	}

	private static TargetKind classifyStructure(final Holder<StructureTemplatePool> startPool) {
		if (startPool.is(PillagerOutpostPools.START)) {
			return TargetKind.PILLAGER_OUTPOST;
		}
		Identifier id = startPool.unwrapKey().map(key -> key.identifier()).orElse(null);
		if (id != null && id.getPath().startsWith("abandoned_camp/")) {
			return TargetKind.ABANDONED_CAMP;
		}
		return TargetKind.NONE;
	}

	private static boolean matchesTargetPieces(
		final StructurePiecesBuilder builder,
		final StructureTemplateManager templateManager,
		final TargetKind kind
	) {
		for (StructurePiece piece : builder.build().pieces()) {
			if (!(piece instanceof PoolElementStructurePiece poolPiece) || !(poolPiece.getElement() instanceof SinglePoolElement single)) {
				continue;
			}

			Identifier templateId = single.getTemplateLocation();
			if (kind == TargetKind.PILLAGER_OUTPOST) {
				if (OUTPOST_GOLEM_CAGE_PATH.equals(templateId.getPath())) {
					return true;
				}
			} else if (kind == TargetKind.ABANDONED_CAMP) {
				StructureTemplate template = templateManager.getOrCreate(templateId);
				if (!template.filterBlocks(BlockPos.ZERO, new StructurePlaceSettings(), Blocks.CHEST, false).isEmpty()) {
					return true;
				}
			}
		}
		return false;
	}

	private enum TargetKind {
		NONE,
		PILLAGER_OUTPOST,
		ABANDONED_CAMP
	}
}
