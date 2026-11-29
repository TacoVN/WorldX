package com.worldx.gui;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.FocusableTextWidget;
import net.minecraft.client.gui.components.OptionsList;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.network.chat.Component;

/**
 * Scrollable options list matching VanillaX/ToolX styling with compact underlined section headers.
 */
public final class WorldXOptionsList extends OptionsList {
	private static final int HEADER_HEIGHT = 18;
	private static final int HEADER_TEXT_OFFSET = 1;
	private final OptionsSubScreen screen;

	public WorldXOptionsList(final Minecraft minecraft, final int width, final OptionsSubScreen screen) {
		super(minecraft, width, screen);
		this.screen = screen;
	}

	@Override
	public void addHeader(final Component text) {
		this.addEntry(new CompactHeaderEntry(text), HEADER_HEIGHT);
	}

	private final class CompactHeaderEntry extends OptionsList.AbstractEntry {
		private final FocusableTextWidget widget;

		private CompactHeaderEntry(final Component text) {
			this.widget = FocusableTextWidget.builder(text, WorldXOptionsList.this.screen.getFont())
				.alwaysShowBorder(false)
				.backgroundFill(FocusableTextWidget.BackgroundFill.ON_FOCUS)
				.build();
		}

		@Override
		public void extractContent(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY, final boolean hovered, final float a) {
			this.widget.setPosition(WorldXOptionsList.this.screen.width / 2 - this.widget.getWidth() / 2, this.getContentY() + HEADER_TEXT_OFFSET);
			this.widget.extractRenderState(graphics, mouseX, mouseY, a);
		}

		@Override
		public List<? extends GuiEventListener> children() {
			return List.of(this.widget);
		}

		@Override
		public List<? extends NarratableEntry> narratables() {
			return List.of(this.widget);
		}
	}
}
