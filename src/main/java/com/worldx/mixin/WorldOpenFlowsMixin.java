package com.worldx.mixin;

import com.worldx.worldgen.WorldXResetController;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.WorldOpenFlows;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(WorldOpenFlows.class)
public abstract class WorldOpenFlowsMixin {
	@Redirect(
		method = "createFreshLevel",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/Minecraft;setScreenAndShow(Lnet/minecraft/client/gui/screens/Screen;)V"
		)
	)
	private void worldx$skipReadingWorldDataOnReset(final Minecraft minecraft, final Screen screen) {
		if (!WorldXResetController.isResetting()) {
			minecraft.setScreenAndShow(screen);
		}
	}
}
