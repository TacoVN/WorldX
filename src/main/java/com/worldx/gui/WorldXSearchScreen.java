package com.worldx.gui;

import com.worldx.config.WorldXConfig;
import com.worldx.config.WorldXSeedType;
import com.worldx.worldgen.WorldXSeedFinder;
import java.util.List;
import java.util.OptionalLong;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.LongConsumer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.layouts.HeaderAndFooterLayout;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import org.jspecify.annotations.Nullable;

/**
 * Asynchronous seed-search progress screen shown when Create New World uses an active WorldX preset.
 */
public final class WorldXSearchScreen extends Screen {
	private static final Component TITLE = Component.translatable("worldx.search.title");

	private final Screen parent;
	private final RegistryAccess registries;
	private final NoiseBasedChunkGenerator chunkGenerator;
	private final List<WorldXSeedType> targetTypes;
	private final boolean matchAll;
	private final LongConsumer onSeedFound;

	private final HeaderAndFooterLayout layout = new HeaderAndFooterLayout(this, 48, 36);
	private final AtomicBoolean cancelled = new AtomicBoolean(false);
	private final AtomicLong testedCounter = new AtomicLong(0L);
	private final long startMillis = Util.getMillis();

	private @Nullable CompletableFuture<OptionalLong> searchFuture;
	private @Nullable StringWidget progressWidget;
	private boolean handledResult;

	public WorldXSearchScreen(
		final Screen parent,
		final RegistryAccess registries,
		final NoiseBasedChunkGenerator chunkGenerator,
		final List<WorldXSeedType> targetTypes,
		final boolean matchAll,
		final LongConsumer onSeedFound
	) {
		super(TITLE);
		this.parent = parent;
		this.registries = registries;
		this.chunkGenerator = chunkGenerator;
		this.targetTypes = targetTypes;
		this.matchAll = matchAll;
		this.onSeedFound = onSeedFound;
	}

	@Override
	protected void init() {
		LinearLayout header = this.layout.addToHeader(LinearLayout.vertical().spacing(4));
		header.defaultCellSetting().alignHorizontallyCenter();
		header.addChild(new StringWidget(TITLE, this.font));

		LinearLayout content = this.layout.addToContents(LinearLayout.vertical().spacing(8));
		content.defaultCellSetting().alignHorizontallyCenter();
		content.addChild(new StringWidget(Component.translatable("worldx.search.target", WorldXConfig.getActiveSummary()).withStyle(ChatFormatting.YELLOW), this.font));
		this.progressWidget = content.addChild(new StringWidget(this.formatProgressText(), this.font));

		LinearLayout footer = this.layout.addToFooter(LinearLayout.horizontal().spacing(8));
		footer.addChild(Button.builder(CommonComponents.GUI_CANCEL, button -> this.onClose()).width(150).build());

		this.layout.visitWidgets(this::addRenderableWidget);
		this.repositionElements();

		if (this.searchFuture == null) {
			this.searchFuture = CompletableFuture.supplyAsync(
				() -> WorldXSeedFinder.findSeed(
					this.registries,
					this.chunkGenerator,
					this.targetTypes,
					this.matchAll,
					this.cancelled,
					this.testedCounter
				),
				Util.backgroundExecutor()
			);
		}
	}

	@Override
	protected void repositionElements() {
		this.layout.arrangeElements();
	}

	@Override
	public void tick() {
		if (this.progressWidget != null) {
			this.progressWidget.setMessage(this.formatProgressText());
		}

		if (this.handledResult || this.searchFuture == null || !this.searchFuture.isDone()) {
			return;
		}

		this.handledResult = true;
		OptionalLong result = this.searchFuture.join();
		if (result.isPresent() && !this.cancelled.get()) {
			long seed = result.getAsLong();
			this.minecraft.gui.setScreen(this.parent);
			this.onSeedFound.accept(seed);
			return;
		}

		if (!this.cancelled.get()) {
			SystemToast.add(
				this.minecraft.gui.toastManager(),
				SystemToast.SystemToastId.WORLD_ACCESS_FAILURE,
				Component.translatable("worldx.search.failed.title"),
				Component.translatable("worldx.search.failed.desc")
			);
		}
		this.minecraft.gui.setScreen(this.parent);
	}

	private Component formatProgressText() {
		long elapsedSeconds = Math.max(0L, (Util.getMillis() - this.startMillis) / 1000L);
		return Component.translatable("worldx.search.progress", this.testedCounter.get(), elapsedSeconds).withStyle(ChatFormatting.GRAY);
	}

	@Override
	public void onClose() {
		this.cancelled.set(true);
		this.handledResult = true;
		this.minecraft.gui.setScreen(this.parent);
	}
}
