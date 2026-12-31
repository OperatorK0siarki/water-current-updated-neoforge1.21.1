package dev.watercurrent;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemDisplayContext;

/** Draws the plant's flat item picture lying on the water. */
public class FloatingPlantRenderer extends EntityRenderer<FloatingPlant> {
    private final ItemRenderer items;

    public FloatingPlantRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.items = context.getItemRenderer();
    }

    @Override
    public void render(FloatingPlant plant, float yaw, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.translate(0, 0.08, 0);
        pose.mulPose(Axis.YP.rotationDegrees(plant.getId() * 47 % 360));
        pose.mulPose(Axis.XP.rotationDegrees(90));
        pose.scale(1.3f, 1.3f, 1.3f);
        items.renderStatic(plant.item(), ItemDisplayContext.GROUND, light, OverlayTexture.NO_OVERLAY,
                pose, buffers, plant.level(), plant.getId());
        pose.popPose();
        super.render(plant, yaw, partialTick, pose, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(FloatingPlant plant) {
        return InventoryMenu.BLOCK_ATLAS;
    }
}
