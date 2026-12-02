package com.worldx.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import com.worldx.worldgen.WorldXResetController;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {
	@Shadow
	@Final
	private Minecraft minecraft;

	@Inject(method = "onButton", at = @At("TAIL"))
	private void worldx$handleWorldResetMouse(final long handle, final MouseButtonInfo rawButtonInfo, final int action, final CallbackInfo ci) {
		if (handle != 0L && handle == this.minecraft.getWindow().handle() && action == 1) {
			WorldXResetController.handleKeyPress(this.minecraft, InputConstants.Type.MOUSE.getOrCreate(rawButtonInfo.button()));
		}
	}
}
