package com.worldx.gui;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import java.io.InputStream;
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
import org.slf4j.Logger;

/**
 * 20x20 Grass Block button placed to the right of Singleplayer on TitleScreen.
 * Registers its texture via DynamicTexture so it renders even without Fabric API.
 * Automatically shifts right if another mod occupies that slot.
 */
public final class WorldXIconButton extends Button {
	private static final Logger LOGGER = LogUtils.getLogger();
	private static final int BUTTON_SIZE = 20;
	private static final int GAP = 4;
	private static final String ICON_RESOURCE = "/assets/worldx/textures/gui/grass_block.png";
	private static final Identifier GRASS_BLOCK_ICON = Identifier.fromNamespaceAndPath("worldx", "textures/gui/grass_block.png");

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
		TextureManager textureManager = Minecraft.getInstance().getTextureManager();
		if (textureManager.getTexture(GRASS_BLOCK_ICON) instanceof DynamicTexture) {
			return;
		}
		try (InputStream stream = WorldXIconButton.class.getResourceAsStream(ICON_RESOURCE)) {
			if (stream == null) {
				LOGGER.warn("Missing WorldX icon resource: {}", ICON_RESOURCE);
				return;
			}
			NativeImage image = NativeImage.read(stream);
			textureManager.register(GRASS_BLOCK_ICON, new DynamicTexture(() -> "worldx_grass_block", image));
		} catch (Exception e) {
			LOGGER.warn("Failed to register WorldX Grass Block icon texture", e);
		}
	}
}
