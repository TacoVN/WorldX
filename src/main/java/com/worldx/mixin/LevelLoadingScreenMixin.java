package com.worldx.mixin;

import com.worldx.config.WorldXConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelLoadingScreen.class)
public abstract class LevelLoadingScreenMixin extends Screen {
	@Shadow
	private LevelLoadingScreen.Reason reason;

	protected LevelLoadingScreenMixin(final Component title) {
		super(title);
	}

	@Inject(method = "extractBackground", at = @At("HEAD"), cancellable = true)
	private void worldx$showWorldPreviewBackground(
		final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY, final float a, final CallbackInfo ci
	) {
		if (this.reason == LevelLoadingScreen.Reason.OTHER
			&& this.minecraft.level != null
			&& worldx$resolveLoadingInfo() != null) {
			graphics.fill(0, 0, this.width, this.height, 0x33000000);
			ci.cancel();
		}
	}

	@Redirect(
		method = "extractRenderState",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;centeredText(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;III)V"
		)
	)
	private void worldx$renderFilterAndSeed(
		final GuiGraphicsExtractor graphics,
		final Font font,
		final Component text,
		final int x,
		final int y,
		final int color
	) {
		WorldXConfig.LoadingInfo info = this.reason == LevelLoadingScreen.Reason.OTHER ? worldx$resolveLoadingInfo() : null;
		if (info != null) {
			graphics.centeredText(font, Component.literal(info.filterLabel()), x, 20, -1);
			graphics.centeredText(font, Component.literal(Long.toString(info.seed())), x, y, color);
			return;
		}

		graphics.centeredText(font, text, x, y, color);
	}

	@Inject(method = "onClose", at = @At("TAIL"))
	private void worldx$clearPendingInfo(final CallbackInfo ci) {
		WorldXConfig.clearPendingLoadingInfo();
	}

	@Unique
	private static WorldXConfig.@Nullable LoadingInfo worldx$resolveLoadingInfo() {
		IntegratedServer server = Minecraft.getInstance().getSingleplayerServer();
		if (server != null) {
			long seed = server.getWorldGenSettings().options().seed();
			String label = WorldXConfig.getFilterLabel(seed);
			if (label != null) {
				return new WorldXConfig.LoadingInfo(seed, label);
			}
		}
		return WorldXConfig.getPendingLoadingInfo();
	}
}
