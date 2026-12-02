package com.worldx.gui;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.FocusableTextWidget;
import net.minecraft.client.gui.components.OptionsList;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.network.chat.Component;

/**
 * Scrollable options list matching VanillaX/ToolX spacing, compact underlined section headers,
 * and keybind entries.
 */
public final class WorldXOptionsList extends OptionsList {
	private static final int HEADER_HEIGHT = 14;
	private static final int HEADER_TEXT_OFFSET = -4;
	private final OptionsSubScreen screen;

	public WorldXOptionsList(final Minecraft minecraft, final int width, final OptionsSubScreen screen) {
		super(minecraft, width, screen);
		this.screen = screen;
	}

	@Override
	public void addHeader(final Component text) {
		this.addEntry(new CompactHeaderEntry(text), HEADER_HEIGHT);
	}

	public void addKeyBind(
		final Component label,
		final InputConstants.Key defaultKey,
		final Supplier<InputConstants.Key> getter,
		final BooleanSupplier isSelected,
		final Runnable onSelect,
		final Runnable onReset
	) {
		this.addEntry(new KeyBindEntry(label, defaultKey, getter, isSelected, onSelect, onReset));
	}

	public void refreshKeyBinds() {
		for (OptionsList.AbstractEntry child : this.children()) {
			if (child instanceof KeyBindEntry entry) {
				entry.refreshEntry();
			}
		}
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

	public final class KeyBindEntry extends OptionsList.AbstractEntry {
		private static final Component RESET_BUTTON_TITLE = Component.translatable("controls.reset");
		private final Component label;
		private final InputConstants.Key defaultKey;
		private final Supplier<InputConstants.Key> getter;
		private final BooleanSupplier isSelected;
		private final Button changeButton;
		private final Button resetButton;
		private boolean hasCollision;

		private KeyBindEntry(
			final Component label,
			final InputConstants.Key defaultKey,
			final Supplier<InputConstants.Key> getter,
			final BooleanSupplier isSelected,
			final Runnable onSelect,
			final Runnable onReset
		) {
			this.label = label;
			this.defaultKey = defaultKey;
			this.getter = getter;
			this.isSelected = isSelected;
			this.changeButton = Button.builder(label, button -> onSelect.run())
				.bounds(0, 0, 75, 20)
				.createNarration(defaultNarrationSupplier -> {
					InputConstants.Key current = getter.get();
					return current.equals(InputConstants.UNKNOWN)
						? Component.translatable("narrator.controls.unbound", label)
						: Component.translatable("narrator.controls.bound", label, defaultNarrationSupplier.get());
				})
				.build();
			this.resetButton = Button.builder(RESET_BUTTON_TITLE, button -> onReset.run())
				.bounds(0, 0, 50, 20)
				.createNarration(defaultNarrationSupplier -> Component.translatable("narrator.controls.reset", label))
				.build();
			this.refreshEntry();
		}

		@Override
		public void extractContent(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY, final boolean hovered, final float a) {
			int rowLeft = WorldXOptionsList.this.screen.width / 2 - 155;
			int rowRight = rowLeft + 310;
			int buttonY = this.getContentY();

			int resetButtonX = rowRight - this.resetButton.getWidth();
			this.resetButton.setPosition(resetButtonX, buttonY);
			this.resetButton.extractRenderState(graphics, mouseX, mouseY, a);

			int changeButtonX = resetButtonX - 5 - this.changeButton.getWidth();
			this.changeButton.setPosition(changeButtonX, buttonY);
			this.changeButton.extractRenderState(graphics, mouseX, mouseY, a);

			graphics.text(WorldXOptionsList.this.minecraft.font, this.label, rowLeft, buttonY + (20 - 9) / 2, -1);

			if (this.hasCollision) {
				int stripeLeft = this.changeButton.getX() - 6;
				graphics.fill(stripeLeft, buttonY, stripeLeft + 3, buttonY + 20, -256);
			}
		}

		@Override
		public List<? extends GuiEventListener> children() {
			return List.of(this.changeButton, this.resetButton);
		}

		@Override
		public List<? extends NarratableEntry> narratables() {
			return List.of(this.changeButton, this.resetButton);
		}

		public void refreshEntry() {
			InputConstants.Key current = this.getter.get();
			this.resetButton.active = !current.equals(this.defaultKey);
			this.hasCollision = false;

			if (!current.equals(InputConstants.UNKNOWN)) {
				for (KeyMapping otherKey : WorldXOptionsList.this.minecraft.options.keyMappings) {
					if (otherKey.saveString().equals(current.getName())) {
						this.hasCollision = true;
						break;
					}
				}
			}

			this.updateChangeButtonMessage();
		}

		private void updateChangeButtonMessage() {
			Component message = this.getter.get().getDisplayName();
			if (this.hasCollision) {
				message = Component.literal("[ ").append(message.copy().withStyle(ChatFormatting.WHITE)).append(" ]").withStyle(ChatFormatting.YELLOW);
			}

			if (this.isSelected.getAsBoolean()) {
				message = Component.literal("> ")
					.append(message.copy().withStyle(ChatFormatting.WHITE, ChatFormatting.UNDERLINE))
					.append(" <")
					.withStyle(ChatFormatting.YELLOW);
			}

			this.changeButton.setMessage(message);
		}
	}
}
