package com.worldx.mixin;

import com.worldx.config.WorldXConfig;
import com.worldx.gui.WorldXSearchScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationContext;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.LayeredRegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.server.RegistryLayer;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.WorldDimensions;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CreateWorldScreen.class)
public abstract class CreateWorldScreenMixin extends Screen {
	@Shadow
	@Final
	private WorldCreationUiState uiState;

	@Shadow
	protected abstract void onCreate();

	@Unique
	private boolean worldx$bypassIntercept;

	protected CreateWorldScreenMixin(final Component title) {
		super(title);
	}

	@Inject(method = "onCreate", at = @At("HEAD"), cancellable = true)
	private void worldx$interceptWorldCreation(final CallbackInfo ci) {
		if (this.worldx$bypassIntercept || !WorldXConfig.hasActiveFilter()) {
			return;
		}

		if (!this.uiState.getSeed().isBlank() || !this.uiState.isGenerateStructures()) {
			return;
		}

		WorldCreationContext context = this.uiState.getSettings();
		if (!(context.selectedDimensions().overworld() instanceof NoiseBasedChunkGenerator generator)) {
			return;
		}

		WorldDimensions.Complete baked = context.selectedDimensions().bake(context.datapackDimensions());
		LayeredRegistryAccess<RegistryLayer> finalLayers = context.worldgenRegistries()
			.replaceFrom(RegistryLayer.DIMENSIONS, baked.dimensionsRegistryAccess());

		ci.cancel();
		CreateWorldScreen self = (CreateWorldScreen) (Object) this;
		this.minecraft.gui.setScreen(
			new WorldXSearchScreen(
				self,
				finalLayers.compositeAccess(),
				generator,
				WorldXConfig.getEnabledTypes(),
				result -> {
					String filterLabel = result.formatLabel();
					String defaultName = Component.translatable("selectWorld.newWorld").getString();
					String currentName = this.uiState.getName().trim();
					if (currentName.isEmpty() || currentName.equals(defaultName) || currentName.equalsIgnoreCase("New World")) {
						this.uiState.setName(filterLabel + ": " + result.seed());
					}

					WorldXConfig.recordWorldXSeed(result.seed(), filterLabel);
					WorldXConfig.setPendingLoadingInfo(result.seed(), filterLabel);
					this.uiState.setSeed(Long.toString(result.seed()));
					this.worldx$bypassIntercept = true;
					try {
						this.onCreate();
					} finally {
						this.worldx$bypassIntercept = false;
					}
				}
			)
		);
	}
}
