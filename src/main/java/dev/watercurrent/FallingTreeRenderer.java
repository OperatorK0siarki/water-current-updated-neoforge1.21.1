package dev.watercurrent;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.Block;
import org.joml.Quaternionf;

public class FallingTreeRenderer extends EntityRenderer<FallingTree> {
    private final BlockRenderDispatcher blocks;

    public FallingTreeRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.blocks = context.getBlockRenderDispatcher();
    }

    @Override
    public void render(FallingTree tree, float yaw, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int light) {
        float t = Math.min(1f, (tree.tickCount + partialTick) / 50f);
        float angle = (float) (Math.PI / 2) * t * t; // tips faster as it goes
        double heading = Math.toRadians(tree.heading());
        float dx = (float) Math.sin(heading), dz = (float) -Math.cos(heading);

        pose.pushPose();
        pose.mulPose(new Quaternionf().rotationAxis(angle, dz, 0, -dx));
        int[] offsets = tree.offsets();
        for (int i = 0; i < tree.states().length; i++) {
            pose.pushPose();
            pose.translate(offsets[i * 3] - 0.5, offsets[i * 3 + 1], offsets[i * 3 + 2] - 0.5);
            blocks.renderSingleBlock(Block.stateById(tree.states()[i]), pose, buffers, light, OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
        pose.popPose();
        super.render(tree, yaw, partialTick, pose, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(FallingTree tree) {
        return InventoryMenu.BLOCK_ATLAS;
    }
}
