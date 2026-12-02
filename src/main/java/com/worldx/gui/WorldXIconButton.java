package com.worldx.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * 20x20 button placed to the right of Singleplayer on TitleScreen.
 * Renders Minecraft's built-in 3D GUI Grass Block model centered and scaled cleanly
 * inside the button frame (without tooltips), shifting right if another mod occupies that slot.
 */
public final class WorldXIconButton extends Button {
	private static final int BUTTON_SIZE = 20;
	private static final int GAP = 4;
	private static final float ICON_SCALE = 0.8125F;
	private static final Identifier GRASS_BLOCK_MODEL = Identifier.withDefaultNamespace("grass_block");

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
		graphics.pose().pushMatrix();
		graphics.pose().translate(this.getX() + 10.0F, this.getY() + 10.0F);
		graphics.pose().scale(ICON_SCALE, ICON_SCALE);
		graphics.pose().translate(-8.0F, -8.0F);
		((WorldXItemModelDrawer) graphics).worldx$drawItemModel(GRASS_BLOCK_MODEL, 0, 0);
		graphics.pose().popMatrix();
	}
}
