package com.worldx.gui;

import com.mojang.blaze3d.platform.InputConstants;
import com.worldx.config.WorldXConfig;
import com.worldx.config.WorldXLang;
import com.worldx.config.WorldXSeedType;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Options;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * Scrollable WorldX Settings screen modeled after VanillaX/ToolX Settings:
 * wide fixed-width master Enable toggle, General -> World Reset keybind,
 * and a balanced 2-column Filtered Seeds section.
 */
public final class WorldXSettingsScreen extends OptionsSubScreen {
	private static final Component TITLE = WorldXLang.text("worldx.screen.title");
	private static final Component ENABLE_LABEL = WorldXLang.text("worldx.option.enable");
	private static final Component GENERAL_HEADER = WorldXLang.text("worldx.section.general");
	private static final Component WORLD_RESET_LABEL = WorldXLang.text("worldx.option.world_reset");
	private static final Component FILTERED_SEEDS_HEADER = WorldXLang.text("worldx.section.filtered_seeds");
	private static final int MASTER_BUTTON_WIDTH = 310;
	private static final int FILTER_BUTTON_WIDTH = 150;

	private WorldXOptionsList worldXList;
	private boolean selectingResetKey;

	public WorldXSettingsScreen(final Screen lastScreen, final Options options) {
		super(lastScreen, options, TITLE);
	}

	@Override
	protected void addContents() {
		this.worldXList = this.layout.addToContents(new WorldXOptionsList(this.minecraft, this.width, this));
		this.list = this.worldXList;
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

		this.list.addHeader(GENERAL_HEADER.copy().withStyle(ChatFormatting.UNDERLINE, ChatFormatting.BOLD));
		this.worldXList.addKeyBind(
			WORLD_RESET_LABEL,
			InputConstants.UNKNOWN,
			WorldXConfig::getWorldResetKey,
			() -> this.selectingResetKey,
			() -> {
				this.selectingResetKey = true;
				this.worldXList.refreshKeyBinds();
			},
			() -> this.applyResetKey(InputConstants.UNKNOWN)
		);

		this.list.addHeader(FILTERED_SEEDS_HEADER.copy().withStyle(ChatFormatting.UNDERLINE, ChatFormatting.BOLD));
		List<AbstractWidget> filterToggles = new ArrayList<>(WorldXSeedType.values().length);
		for (WorldXSeedType type : WorldXSeedType.values()) {
			filterToggles.add(
				CycleButton.onOffBuilder(WorldXConfig.isEnabled(type))
					.create(0, 0, FILTER_BUTTON_WIDTH, 20, type.displayName(), (button, value) -> {
						WorldXConfig.setEnabled(type, value);
						WorldXConfig.save();
					})
			);
		}
		this.list.addSmall(filterToggles);

		this.worldXList.refreshKeyBinds();
	}

	private void applyResetKey(final InputConstants.Key key) {
		this.selectingResetKey = false;
		WorldXConfig.setWorldResetKey(key);
		WorldXConfig.save();
		if (this.worldXList != null) {
			this.worldXList.refreshKeyBinds();
		}
	}

	@Override
	public boolean mouseClicked(final MouseButtonEvent event, final boolean doubleClick) {
		if (this.selectingResetKey) {
			this.applyResetKey(InputConstants.Type.MOUSE.getOrCreate(event.button()));
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean keyPressed(final KeyEvent event) {
		if (this.selectingResetKey) {
			this.applyResetKey(event.isEscape() ? InputConstants.UNKNOWN : InputConstants.getKey(event));
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public void removed() {
		super.removed();
		WorldXConfig.save();
	}
}
