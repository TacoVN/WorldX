package com.worldx.gui;

import com.worldx.config.WorldXConfig;
import com.worldx.config.WorldXLang;
import com.worldx.config.WorldXSeedType;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Options;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.network.chat.Component;

/**
 * Scrollable WorldX Settings screen modeled after VanillaX/ToolX Settings:
 * wide fixed-width master Enable toggle at the top followed by each seed filter section.
 */
public final class WorldXSettingsScreen extends OptionsSubScreen {
	private static final Component TITLE = WorldXLang.text("worldx.screen.title");
	private static final Component ENABLE_LABEL = WorldXLang.text("worldx.option.enable");
	private static final int MASTER_BUTTON_WIDTH = 310;
	private static final int FILTER_BUTTON_WIDTH = 150;

	public WorldXSettingsScreen(final Screen lastScreen, final Options options) {
		super(lastScreen, options, TITLE);
	}

	@Override
	protected void addContents() {
		this.list = this.layout.addToContents(new WorldXOptionsList(this.minecraft, this.width, this));
		this.addOptions();
	}

	@Override
	protected void addOptions() {
		CycleButton<Boolean> masterToggle = CycleButton.onOffBuilder(WorldXConfig.isEnabledGlobal())
			.create(0, 0, MASTER_BUTTON_WIDTH, 20, ENABLE_LABEL, (button, value) -> {
				WorldXConfig.setEnabledGlobal(value);
				WorldXConfig.save();
			});
		this.list.addBig(masterToggle);

		for (WorldXSeedType type : WorldXSeedType.values()) {
			this.list.addHeader(type.displayName().copy().withStyle(ChatFormatting.UNDERLINE, ChatFormatting.BOLD));
			CycleButton<Boolean> filterToggle = CycleButton.onOffBuilder(WorldXConfig.isEnabled(type))
				.create(0, 0, FILTER_BUTTON_WIDTH, 20, ENABLE_LABEL, (button, value) -> {
					WorldXConfig.setEnabled(type, value);
					WorldXConfig.save();
				});
			this.list.addSmall(filterToggle, null);
		}
	}

	@Override
	public void removed() {
		super.removed();
		WorldXConfig.save();
	}
}
