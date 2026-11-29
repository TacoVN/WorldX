package com.worldx.mixin;

import com.worldx.gui.WorldXItemModelDrawer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.item.TrackingItemStackRenderState;
import net.minecraft.client.renderer.state.gui.GuiItemRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(GuiGraphicsExtractor.class)
public abstract class GuiGraphicsExtractorMixin implements WorldXItemModelDrawer {
	@Shadow
	@Final
	private Minecraft minecraft;

	@Shadow
	@Final
	private Matrix3x2fStack pose;

	@Shadow
	@Final
	private GuiRenderState guiRenderState;

	@Override
	public void worldx$drawItemModel(final Identifier modelId, final int x, final int y) {
		TrackingItemStackRenderState renderState = new TrackingItemStackRenderState();
		((ItemStackRenderStateAccessor) renderState).worldx$setDisplayContext(ItemDisplayContext.GUI);
		ModelManager modelManager = this.minecraft.getModelManager();
		renderState.setOversizedInGui(modelManager.getItemProperties(modelId).oversizedInGui());
		modelManager.getItemModel(modelId).update(
			renderState,
			ItemStack.EMPTY,
			this.minecraft.getItemModelResolver(),
			ItemDisplayContext.GUI,
			null,
			null,
			0
		);
		this.guiRenderState.addItem(new GuiItemRenderState(new Matrix3x2f(this.pose), renderState, x, y, null));
	}
}
