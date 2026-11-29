package com.worldx.gui;

import com.worldx.config.WorldXConfig;
import com.worldx.config.WorldXLang;
import com.worldx.config.WorldXSeedType;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.MultiLineTextWidget;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.layouts.GridLayout;
import net.minecraft.client.gui.layouts.HeaderAndFooterLayout;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * Simplified vanilla-styled preset selection screen: Enable ON/OFF, symmetric 2-column checkboxes,
 * wrapped #1FFF1F active summary, and Done button (zero tooltips).
 */
public final class WorldXConfigScreen extends Screen {
	private static final int ACTIVE_GREEN_COLOR = 0x1FFF1F;
	private static final int CHECKBOX_MAX_WIDTH = 160;
	private static final Component TITLE = WorldXLang.text("worldx.screen.title");
	private static final Component ENABLE_LABEL = WorldXLang.text("worldx.option.enable");

	private final Screen parent;
	private final HeaderAndFooterLayout layout = new HeaderAndFooterLayout(this, 33, 36);
	private @Nullable MultiLineTextWidget statusWidget;

	public WorldXConfigScreen(final Screen parent) {
		super(TITLE);
		this.parent = parent;
	}

	@Override
	protected void init() {
		this.layout.addToHeader(new StringWidget(TITLE, this.font));

		LinearLayout content = this.layout.addToContents(LinearLayout.vertical().spacing(10));
		content.defaultCellSetting().alignHorizontallyCenter();

		content.addChild(
			CycleButton.onOffBuilder(WorldXConfig.isEnabledGlobal())
				.create(0, 0, 200, 20, ENABLE_LABEL, (button, value) -> {
					WorldXConfig.setEnabledGlobal(value);
					WorldXConfig.save();
					this.refreshStatus();
				})
		);

		GridLayout grid = content.addChild(new GridLayout().columnSpacing(42).rowSpacing(8));
		GridLayout.RowHelper rows = grid.createRowHelper(2);
		for (WorldXSeedType type : WorldXSeedType.values()) {
			Checkbox checkbox = Checkbox.builder(type.displayName(), this.font)
				.maxWidth(CHECKBOX_MAX_WIDTH)
				.selected(WorldXConfig.isEnabled(type))
				.onValueChange((box, selected) -> {
					WorldXConfig.setEnabled(type, selected);
					WorldXConfig.save();
					this.refreshStatus();
				})
				.build();
			rows.addChild(checkbox);
		}

		this.statusWidget = content.addChild(
			new MultiLineTextWidget(this.formatStatusComponent(), this.font)
				.setCentered(true)
				.setMaxWidth(this.getStatusMaxWidth()),
			settings -> settings.alignHorizontallyCenter().paddingTop(6)
		);

		this.layout.addToFooter(
			Button.builder(CommonComponents.GUI_DONE, button -> this.onClose()).width(200).build()
		);

		this.layout.visitWidgets(this::addRenderableWidget);
		this.repositionElements();
	}

	@Override
	protected void repositionElements() {
		if (this.statusWidget != null) {
			this.statusWidget.setMaxWidth(this.getStatusMaxWidth());
		}
		this.layout.arrangeElements();
	}

	private int getStatusMaxWidth() {
		return Math.max(200, Math.min(360, this.width - 40));
	}

	private void refreshStatus() {
		if (this.statusWidget != null) {
			this.statusWidget.setMessage(this.formatStatusComponent());
			this.statusWidget.setMaxWidth(this.getStatusMaxWidth());
			this.layout.arrangeElements();
		}
	}

	private Component formatStatusComponent() {
		if (WorldXConfig.hasActiveFilter()) {
			return WorldXConfig.getActiveSummary().withColor(ACTIVE_GREEN_COLOR);
		}
		return WorldXConfig.getActiveSummary().withStyle(ChatFormatting.GRAY);
	}

	@Override
	public void onClose() {
		WorldXConfig.save();
		this.minecraft.gui.setScreen(this.parent);
	}
}
