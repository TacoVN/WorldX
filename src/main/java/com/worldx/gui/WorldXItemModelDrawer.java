package com.worldx.gui;

import net.minecraft.resources.Identifier;

/**
 * Duck interface implemented on GuiGraphicsExtractor to render an item model directly by ID
 * without instantiating a Component-backed ItemStack on TitleScreen.
 */
public interface WorldXItemModelDrawer {
	void worldx$drawItemModel(Identifier modelId, int x, int y);
}
