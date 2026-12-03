package com.worldx.mixin;

import com.worldx.config.WorldXConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.LevelLoadTracker;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.progress.ChunkLoadStatusView;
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
	@Unique
	private static final int WORLDX_CHUNK_MAP_MARGIN = 12;

	@Shadow
	private LevelLoadingScreen.Reason reason;

	protected LevelLoadingScreenMixin(final Component title) {
		super(title);
	}

	@Redirect(
		method = "extractRenderState",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/gui/screens/LevelLoadingScreen;extractChunksForRendering(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIIILnet/minecraft/server/level/progress/ChunkLoadStatusView;)V"
		)
	)
	private void worldx$pinChunkMapBottomLeft(
		final GuiGraphicsExtractor graphics,
		final int xCenter,
		final int yCenter,
		final int size,
		final int margin,
		final ChunkLoadStatusView statusView
	) {
		if (this.worldx$resolveFilterLabel() != null) {
			int diameter = statusView.radius() * 2 + 1;
			int totalWidth = diameter * (size + margin) - margin;
			int mapCenterX = WORLDX_CHUNK_MAP_MARGIN + totalWidth / 2;
			int mapCenterY = this.height - WORLDX_CHUNK_MAP_MARGIN - totalWidth / 2;
			LevelLoadingScreen.extractChunksForRendering(graphics, mapCenterX, mapCenterY, size, margin, statusView);
			return;
		}

		LevelLoadingScreen.extractChunksForRendering(graphics, xCenter, yCenter, size, margin, statusView);
	}

	@Redirect(
		method = "extractRenderState",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;centeredText(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;III)V"
		)
	)
	private void worldx$renderCenteredFilterName(
		final GuiGraphicsExtractor graphics,
		final Font font,
		final Component text,
		final int x,
		final int y,
		final int color
	) {
		String filterLabel = this.worldx$resolveFilterLabel();
		if (filterLabel != null) {
			graphics.centeredText(font, Component.literal(filterLabel), this.width / 2, (this.height - font.lineHeight) / 2, -1);
			return;
		}

		graphics.centeredText(font, text, x, y, color);
	}

	@Redirect(
		method = "extractRenderState",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/multiplayer/LevelLoadTracker;hasProgress()Z"
		)
	)
	private boolean worldx$hideProgressBar(final LevelLoadTracker loadTracker) {
		if (this.worldx$resolveFilterLabel() != null) {
			return false;
		}
		return loadTracker.hasProgress();
	}

	@Inject(method = "onClose", at = @At("TAIL"))
	private void worldx$clearPendingFilterLabel(final CallbackInfo ci) {
		WorldXConfig.clearPendingFilterLabel();
	}

	@Unique
	private @Nullable String worldx$resolveFilterLabel() {
		if (this.reason != LevelLoadingScreen.Reason.OTHER) {
			return null;
		}
		IntegratedServer server = Minecraft.getInstance().getSingleplayerServer();
		if (server != null) {
			long seed = server.getWorldGenSettings().options().seed();
			String label = WorldXConfig.getFilterLabel(seed);
			if (label != null) {
				return label;
			}
		}
		return WorldXConfig.getPendingFilterLabel();
	}
}
