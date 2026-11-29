package com.worldx.mixin;

import com.worldx.worldgen.WorldXIronGuarantee;
import java.util.Optional;
import net.minecraft.resources.Identifier;
import net.minecraft.world.Container;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LootTable.class)
public abstract class LootTableMixin {
	@Shadow
	@Final
	private Optional<Identifier> randomSequence;

	@Inject(
		method = "fill(Lnet/minecraft/world/Container;Lnet/minecraft/world/level/storage/loot/LootParams;J)V",
		at = @At("HEAD"),
		cancellable = true
	)
	private void worldx$ensureMinimumIron(
		final Container container, final LootParams params, final long optionalRandomSeed, final CallbackInfo ci
	) {
		if (WorldXIronGuarantee.handleFillBeforeVanilla((LootTable) (Object) this, this.randomSequence, container, params, optionalRandomSeed)) {
			ci.cancel();
		}
	}
}
