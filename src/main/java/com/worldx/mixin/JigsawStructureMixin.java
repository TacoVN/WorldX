package com.worldx.mixin;

import com.worldx.worldgen.WorldXJigsawGuarantee;
import java.util.Optional;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.structures.JigsawStructure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(JigsawStructure.class)
public abstract class JigsawStructureMixin {
	@Inject(
		method = "findGenerationPoint(Lnet/minecraft/world/level/levelgen/structure/Structure$GenerationContext;)Ljava/util/Optional;",
		at = @At("RETURN"),
		cancellable = true
	)
	private void worldx$ensureJigsawFeatures(
		final Structure.GenerationContext context,
		final CallbackInfoReturnable<Optional<Structure.GenerationStub>> cir
	) {
		Optional<Structure.GenerationStub> updated = WorldXJigsawGuarantee.ensureRequiredPieces(
			(JigsawStructure) (Object) this,
			context,
			cir.getReturnValue()
		);
		if (updated != cir.getReturnValue()) {
			cir.setReturnValue(updated);
		}
	}
}
