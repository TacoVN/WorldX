package com.worldx.gui;

import com.worldx.config.WorldXConfig;
import com.worldx.config.WorldXSeedType;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.layouts.HeaderAndFooterLayout;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * Vanilla-styled MCSR preset selection screen opened from the TitleScreen Grass Block button.
 */
public final class WorldXConfigScreen extends Screen {
	private static final int CONTENT_COLUMN_WIDTH = 280;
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

		LinearLayout content = this.layout.addToContents(LinearLayout.vertical().spacing(6));
		content.defaultCellSetting().alignHorizontallyLeft();

		for (WorldXSeedType type : WorldXSeedType.values()) {
			Checkbox checkbox = Checkbox.builder(type.displayName(), this.font)
				.maxWidth(CONTENT_COLUMN_WIDTH)
				.selected(WorldXConfig.isEnabled(type))
				.onValueChange((box, selected) -> {
					WorldXConfig.setEnabled(type, selected);
					WorldXConfig.save();
					this.refreshStatus();
				})
				.build();
			checkbox.setTooltip(Tooltip.create(type.tooltipText()));
			content.addChild(checkbox);
		}

		this.matchAllCheckbox = Checkbox.builder(MATCH_ALL_LABEL, this.font)
			.maxWidth(CONTENT_COLUMN_WIDTH)
			.selected(WorldXConfig.isMatchAllSelected())
			.onValueChange((box, selected) -> {
				WorldXConfig.setMatchAllSelected(selected);
				WorldXConfig.save();
				this.refreshStatus();
			})
			.build();
		this.matchAllCheckbox.setTooltip(Tooltip.create(MATCH_ALL_DESC));
		content.addChild(this.matchAllCheckbox, settings -> settings.paddingTop(6));

		this.statusWidget = content.addChild(
			new StringWidget(this.formatStatusComponent(), this.font),
			settings -> settings.alignHorizontallyCenter().paddingTop(6)
		);

		LinearLayout footer = this.layout.addToFooter(LinearLayout.horizontal().spacing(8));
		footer.addChild(
			Button.builder(Component.translatable("selectWorld.create"), button -> {
				WorldXConfig.save();
				CreateWorldScreen.openFresh(this.minecraft, () -> this.minecraft.gui.setScreen(this));
			}).width(150).build()
		);
		footer.addChild(
			Button.builder(CommonComponents.GUI_DONE, button -> this.onClose()).width(150).build()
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
