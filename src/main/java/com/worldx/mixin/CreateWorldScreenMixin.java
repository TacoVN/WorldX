package com.worldx.mixin;

import com.worldx.config.WorldXConfig;
import com.worldx.worldgen.WorldXSeedFinder;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationContext;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.LayeredRegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.server.RegistryLayer;
import net.minecraft.util.Util;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.WorldDimensions;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CreateWorldScreen.class)
public abstract class CreateWorldScreenMixin extends Screen {
	@Shadow
	@Final
	private WorldCreationUiState uiState;

	protected CreateWorldScreenMixin(final Component title) {
		super(title);
	}

	@Inject(method = "onCreate", at = @At("HEAD"))
	private void worldx$applyFilteredSeed(final CallbackInfo ci) {
		if (!WorldXConfig.hasActiveFilter() || !this.uiState.getSeed().isBlank() || !this.uiState.isGenerateStructures()) {
			return;
		}

		WorldCreationContext context = this.uiState.getSettings();
		if (!(context.selectedDimensions().overworld() instanceof NoiseBasedChunkGenerator generator)) {
			return;
		}

		WorldDimensions.Complete baked = context.selectedDimensions().bake(context.datapackDimensions());
		LayeredRegistryAccess<RegistryLayer> finalLayers = context.worldgenRegistries()
			.replaceFrom(RegistryLayer.DIMENSIONS, baked.dimensionsRegistryAccess());

		this.minecraft.setScreenAndShow(new GenericMessageScreen(Component.translatable("createWorld.preparing")));
		CompletableFuture<Optional<WorldXSeedFinder.SearchResult>> searchFuture = CompletableFuture.supplyAsync(
			() -> WorldXSeedFinder.findSeed(finalLayers.compositeAccess(), generator, WorldXConfig.getEnabledTypes()),
			Util.backgroundExecutor()
		);
		this.minecraft.managedBlock(searchFuture::isDone);

		Optional<WorldXSeedFinder.SearchResult> found = searchFuture.join();
		if (found.isPresent()) {
			WorldXSeedFinder.SearchResult result = found.get();
			String filterLabel = result.formatLabel();
			String defaultName = Component.translatable("selectWorld.newWorld").getString();
			String currentName = this.uiState.getName().trim();
			if (currentName.isEmpty() || currentName.equals(defaultName) || currentName.equalsIgnoreCase("New World")) {
				this.uiState.setName(filterLabel + ": " + result.seed());
			}

			WorldXConfig.recordWorldXSeed(result.seed(), filterLabel);
			WorldXConfig.setPendingLoadingInfo(result.seed(), filterLabel);
			this.uiState.setSeed(Long.toString(result.seed()));
		}
	}
}
