package com.worldx.mixin;

import com.worldx.config.WorldXConfig;
import com.worldx.gui.WorldXIconButton;
import com.worldx.gui.WorldXSettingsScreen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = TitleScreen.class, priority = 2000)
public abstract class TitleScreenMixin extends Screen {
	@Unique
	private static final Component WORLDX_SINGLEPLAYER_LABEL = Component.translatable("menu.singleplayer");

	protected TitleScreenMixin(final Component title) {
		super(title);
	}

	@Inject(method = "init", at = @At("TAIL"))
	private void worldx$addPresetButton(final CallbackInfo ci) {
		WorldXConfig.clearPendingLoadingInfo();

		Button singleplayerButton = null;
		for (GuiEventListener child : this.children()) {
			if (child instanceof Button button && WORLDX_SINGLEPLAYER_LABEL.equals(button.getMessage())) {
				singleplayerButton = button;
				break;
			}
		}

		if (singleplayerButton == null) {
			return;
		}

		TitleScreen self = (TitleScreen) (Object) this;
		this.addRenderableWidget(
			new WorldXIconButton(self, singleplayerButton, button -> this.minecraft.gui.setScreen(new WorldXSettingsScreen(self, this.minecraft.options)))
		);
	}
}
