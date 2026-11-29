package com.worldx.gui;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import java.io.InputStream;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import org.slf4j.Logger;

/**
 * 20x20 button placed to the right of Singleplayer on TitleScreen.
 * Composites an isometric Grass Block icon directly from Minecraft's live block textures
 * (without tooltips) and shifts right automatically if another mod occupies that slot.
 */
public final class WorldXIconButton extends Button {
	private static final Logger LOGGER = LogUtils.getLogger();
	private static final int BUTTON_SIZE = 20;
	private static final int GAP = 4;
	private static final int ICON_SIZE = 32;
	private static final int PLAINS_GRASS_TINT = 0x91BD59;

	private static final Identifier GRASS_BLOCK_ICON = Identifier.fromNamespaceAndPath("worldx", "dynamic/grass_block_icon");
	private static final Identifier VANILLA_TOP = Identifier.withDefaultNamespace("textures/block/grass_block_top.png");
	private static final Identifier VANILLA_SIDE = Identifier.withDefaultNamespace("textures/block/grass_block_side.png");
	private static final Identifier VANILLA_SIDE_OVERLAY = Identifier.withDefaultNamespace("textures/block/grass_block_side_overlay.png");

	private final TitleScreen screen;
	private final Button singleplayerButton;

	public WorldXIconButton(final TitleScreen screen, final Button singleplayerButton, final OnPress onPress) {
		super(
			singleplayerButton.getX() + singleplayerButton.getWidth() + GAP,
			singleplayerButton.getY(),
			BUTTON_SIZE,
			BUTTON_SIZE,
			Component.literal("WorldX"),
			onPress,
			DEFAULT_NARRATION
		);
		this.screen = screen;
		this.singleplayerButton = singleplayerButton;
		this.repositionBesideSingleplayer();
	}

	public void repositionBesideSingleplayer() {
		int targetX = this.singleplayerButton.getX() + this.singleplayerButton.getWidth() + GAP;
		int targetY = this.singleplayerButton.getY();

		boolean shifted;
		do {
			shifted = false;
			for (GuiEventListener child : this.screen.children()) {
				if (child instanceof AbstractWidget other && other != this && other != this.singleplayerButton && other.visible) {
					boolean overlapX = targetX < other.getX() + other.getWidth() + 2 && targetX + this.width + 2 > other.getX();
					boolean overlapY = targetY < other.getY() + other.getHeight() && targetY + this.height > other.getY();
					if (overlapX && overlapY) {
						targetX = other.getX() + other.getWidth() + GAP;
						shifted = true;
					}
				}
			}
		} while (shifted);

		this.setPosition(targetX, targetY);
	}

	@Override
	protected void extractContents(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY, final float a) {
		this.repositionBesideSingleplayer();
		this.extractDefaultSprite(graphics);
		ensureTextureRegistered();
		graphics.blit(RenderPipelines.GUI_TEXTURED, GRASS_BLOCK_ICON, this.getX() + 2, this.getY() + 2, 0.0F, 0.0F, 16, 16, 16, 16);
	}

	private static void ensureTextureRegistered() {
		Minecraft minecraft = Minecraft.getInstance();
		TextureManager textureManager = minecraft.getTextureManager();
		if (textureManager.getTexture(GRASS_BLOCK_ICON) instanceof DynamicTexture) {
			return;
		}

		ResourceManager resources = minecraft.getResourceManager();
		try (
			NativeImage top = readVanillaTexture(resources, VANILLA_TOP);
			NativeImage side = readVanillaTexture(resources, VANILLA_SIDE);
			NativeImage overlay = readVanillaTexture(resources, VANILLA_SIDE_OVERLAY)
		) {
			if (top == null || side == null || overlay == null) {
				return;
			}
			NativeImage composite = renderIsometricGrassBlock(top, side, overlay);
			textureManager.register(GRASS_BLOCK_ICON, new DynamicTexture(() -> "worldx_grass_block", composite));
		} catch (Exception e) {
			LOGGER.warn("Failed to build WorldX Grass Block icon from Minecraft textures", e);
		}
	}

	private static NativeImage readVanillaTexture(final ResourceManager resources, final Identifier id) throws Exception {
		Optional<Resource> resource = resources.getResource(id);
		if (resource.isEmpty()) {
			return null;
		}
		try (InputStream stream = resource.get().open()) {
			return NativeImage.read(stream);
		}
	}

	private static NativeImage renderIsometricGrassBlock(
		final NativeImage top,
		final NativeImage side,
		final NativeImage overlay
	) {
		NativeImage out = new NativeImage(ICON_SIZE, ICON_SIZE, true);

		// Orthographic isometric cube geometry centered in 32x32.
		double cx = 15.5;
		double topY = 1.5;
		double halfW = 12.2;
		double halfH = 6.2;
		double sideH = 14.2;

		for (int py = 0; py < ICON_SIZE; py++) {
			for (int px = 0; px < ICON_SIZE; px++) {
				double x = px + 0.5;
				double y = py + 0.5;

				// 1. Top face diamond: origin=(cx, topY), eU=(-halfW, halfH), eV=(+halfW, halfH)
				double dxTop = x - cx;
				double dyTop = y - topY;
				double topU = 0.5 * (dyTop / halfH - dxTop / halfW);
				double topV = 0.5 * (dyTop / halfH + dxTop / halfW);
				if (topU >= 0.0 && topU < 1.0 && topV >= 0.0 && topV < 1.0) {
					int src = sample(top, topU, topV);
					out.setPixel(px, py, applyTintAndShade(src, PLAINS_GRASS_TINT, 1.0F));
					continue;
				}

				// 2. Left face parallelogram: origin=(cx - halfW, topY + halfH), eU=(halfW, halfH), eV=(0, sideH)
				double dxLeft = x - (cx - halfW);
				double dyLeft = y - (topY + halfH);
				double leftU = dxLeft / halfW;
				double leftV = (dyLeft - leftU * halfH) / sideH;
				if (leftU >= 0.0 && leftU < 1.0 && leftV >= 0.0 && leftV < 1.0) {
					int color = sampleGrassSide(side, overlay, leftU, leftV, 0.80F);
					out.setPixel(px, py, color);
					continue;
				}

				// 3. Right face parallelogram: origin=(cx, topY + 2 * halfH), eU=(halfW, -halfH), eV=(0, sideH)
				double dxRight = x - cx;
				double dyRight = y - (topY + 2.0 * halfH);
				double rightU = dxRight / halfW;
				double rightV = (dyRight + rightU * halfH) / sideH;
				if (rightU >= 0.0 && rightU < 1.0 && rightV >= 0.0 && rightV < 1.0) {
					int color = sampleGrassSide(side, overlay, rightU, rightV, 0.62F);
					out.setPixel(px, py, color);
				}
			}
		}

		return out;
	}

	private static int sampleGrassSide(
		final NativeImage side,
		final NativeImage overlay,
		final double u,
		final double v,
		final float shade
	) {
		int base = sample(side, u, v);
		int ov = sample(overlay, u, v);
		int ovAlpha = (ov >>> 24) & 0xFF;
		if (ovAlpha > 128) {
			return applyTintAndShade(ov, PLAINS_GRASS_TINT, shade);
		}
		return applyTintAndShade(base, 0xFFFFFF, shade);
	}

	private static int sample(final NativeImage img, final double u, final double v) {
		int sx = Math.clamp((int) Math.floor(u * img.getWidth()), 0, img.getWidth() - 1);
		int sy = Math.clamp((int) Math.floor(v * img.getHeight()), 0, img.getHeight() - 1);
		return img.getPixel(sx, sy);
	}

	private static int applyTintAndShade(final int argb, final int rgbTint, final float shade) {
		int a = (argb >>> 24) & 0xFF;
		if (a == 0) {
			return 0;
		}
		int tr = (rgbTint >>> 16) & 0xFF;
		int tg = (rgbTint >>> 8) & 0xFF;
		int tb = rgbTint & 0xFF;

		int r = Math.min(255, Math.round((((argb >>> 16) & 0xFF) * tr / 255.0F) * shade));
		int g = Math.min(255, Math.round((((argb >>> 8) & 0xFF) * tg / 255.0F) * shade));
		int b = Math.min(255, Math.round(((argb & 0xFF) * tb / 255.0F) * shade));
		return (a << 24) | (r << 16) | (g << 8) | b;
	}
}
