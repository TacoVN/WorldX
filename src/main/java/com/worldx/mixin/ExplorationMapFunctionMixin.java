package com.worldx.mixin;

import com.worldx.worldgen.WorldXIronGuarantee;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.functions.ExplorationMapFunction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ExplorationMapFunction.class)
public abstract class ExplorationMapFunctionMixin {
	private static final MapId DRY_RUN_MAP_ID = new MapId(-1);

	@Inject(
		method = "run(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/storage/loot/LootContext;)Lnet/minecraft/world/item/ItemStack;",
		at = @At("HEAD"),
		cancellable = true
	)
	private void worldx$skipMapSearchDuringDryRun(
		final ItemStack itemStack,
		final LootContext context,
		final CallbackInfoReturnable<ItemStack> cir
	) {
		if (!WorldXIronGuarantee.isDryRunSampling()) {
			return;
		}

		if (!itemStack.isEmpty()) {
			itemStack.set(DataComponents.MAP_ID, DRY_RUN_MAP_ID);
		}
		cir.setReturnValue(itemStack);
	}
}
