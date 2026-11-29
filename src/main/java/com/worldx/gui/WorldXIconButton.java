package com.worldx.gui;

import com.worldx.config.WorldXConfig;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/**
 * 20x20 Grass Block button placed to the right of Singleplayer on TitleScreen.
 * Uses a static GUI texture so TitleScreen initialization never touches unbound item components.
 * Automatically shifts right if another mod occupies that slot.
 */
public final class WorldXIconButton extends Button {
	private static final int BUTTON_SIZE = 20;
	private static final int GAP = 4;
	private static final Identifier GRASS_BLOCK_ICON = Identifier.fromNamespaceAndPath("worldx", "textures/gui/grass_block.png");

	private final TitleScreen screen;
	private final Button singleplayerButton;
	private @Nullable String lastSummaryKey;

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
		this.refreshTooltip();
		this.repositionBesideSingleplayer();
	}

	public void refreshTooltip() {
		Component summary = WorldXConfig.getActiveSummary();
		String summaryText = summary.getString();
		if (!summaryText.equals(this.lastSummaryKey)) {
			this.lastSummaryKey = summaryText;
			this.setTooltip(Tooltip.create(Component.translatable("worldx.button.tooltip", summary)));
		}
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
		this.refreshTooltip();
		this.repositionBesideSingleplayer();
		this.extractDefaultSprite(graphics);
		graphics.blit(RenderPipelines.GUI_TEXTURED, GRASS_BLOCK_ICON, this.getX() + 2, this.getY() + 2, 0.0F, 0.0F, 16, 16, 16, 16);
	}
}
