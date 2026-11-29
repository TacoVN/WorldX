package com.worldx.gui;

import com.worldx.config.WorldXConfig;
import com.worldx.config.WorldXSeedType;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.layouts.GridLayout;
import net.minecraft.client.gui.layouts.HeaderAndFooterLayout;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * Simplified vanilla-styled MCSR preset selection screen (checkboxes + Done).
 */
public final class WorldXConfigScreen extends Screen {
	private static final int CHECKBOX_MAX_WIDTH = 175;
	private static final int FULL_WIDTH = 364;
	private static final Component TITLE = Component.translatable("worldx.screen.title");
	private static final Component SUBTITLE = Component.translatable("worldx.screen.subtitle").withStyle(ChatFormatting.GRAY);
	private static final Component MATCH_ALL_LABEL = Component.translatable("worldx.option.match_all");
	private static final Component MATCH_ALL_DESC = Component.translatable("worldx.option.match_all.desc");

	private final Screen parent;
	private final HeaderAndFooterLayout layout = new HeaderAndFooterLayout(this, 48, 36);
	private @Nullable Checkbox matchAllCheckbox;
	private @Nullable StringWidget statusWidget;

	public WorldXConfigScreen(final Screen parent) {
		super(TITLE);
		this.parent = parent;
	}

	@Override
	protected void init() {
		LinearLayout header = this.layout.addToHeader(LinearLayout.vertical().spacing(4));
		header.defaultCellSetting().alignHorizontallyCenter();
		header.addChild(new StringWidget(TITLE, this.font));
		header.addChild(new StringWidget(SUBTITLE, this.font));

		LinearLayout content = this.layout.addToContents(LinearLayout.vertical().spacing(8));
		content.defaultCellSetting().alignHorizontallyCenter();

		GridLayout grid = content.addChild(new GridLayout().columnSpacing(14).rowSpacing(6));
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
			checkbox.setTooltip(Tooltip.create(type.tooltipText()));
			rows.addChild(checkbox);
		}

		this.matchAllCheckbox = Checkbox.builder(MATCH_ALL_LABEL, this.font)
			.maxWidth(FULL_WIDTH)
			.selected(WorldXConfig.isMatchAllSelected())
			.onValueChange((box, selected) -> {
				WorldXConfig.setMatchAllSelected(selected);
				WorldXConfig.save();
				this.refreshStatus();
			})
			.build();
		this.matchAllCheckbox.setTooltip(Tooltip.create(MATCH_ALL_DESC));
		content.addChild(this.matchAllCheckbox, settings -> settings.paddingTop(4));

		this.statusWidget = content.addChild(
			new StringWidget(this.formatStatusComponent(), this.font),
			settings -> settings.alignHorizontallyCenter().paddingTop(2)
		);

		this.layout.addToFooter(
			Button.builder(CommonComponents.GUI_DONE, button -> this.onClose()).width(200).build()
		);

		this.layout.visitWidgets(this::addRenderableWidget);
		this.repositionElements();
		this.refreshStatus();
	}

	@Override
	protected void repositionElements() {
		this.layout.arrangeElements();
	}

	private void refreshStatus() {
		if (this.matchAllCheckbox != null) {
			this.matchAllCheckbox.active = WorldXConfig.getEnabledTypes().size() > 1;
		}
		if (this.statusWidget != null) {
			this.statusWidget.setMessage(this.formatStatusComponent());
		}
	}

	private Component formatStatusComponent() {
		ChatFormatting color = WorldXConfig.hasActiveFilter() ? ChatFormatting.GREEN : ChatFormatting.DARK_GRAY;
		return WorldXConfig.getActiveSummary().copy().withStyle(color);
	}

	@Override
	public void onClose() {
		WorldXConfig.save();
		this.minecraft.gui.setScreen(this.parent);
	}
}
