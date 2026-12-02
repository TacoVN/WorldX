package com.worldx.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import com.worldx.worldgen.WorldXResetController;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardHandler.class)
public abstract class KeyboardHandlerMixin {
	@Shadow
	@Final
	private Minecraft minecraft;

	@Inject(method = "keyPress", at = @At("TAIL"))
	private void worldx$handleWorldResetKey(final long handle, final int action, final KeyEvent event, final CallbackInfo ci) {
		if (handle != 0L && handle == this.minecraft.getWindow().handle() && action == 1) {
			WorldXResetController.handleKeyPress(this.minecraft, InputConstants.getKey(event));
		}
	}
}
