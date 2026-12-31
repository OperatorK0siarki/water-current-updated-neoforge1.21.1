package dev.watercurrent;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;

import java.util.List;

/** Leaves a block out of the still chunk picture while Sway draws it moving. */
public class SwayModel extends BakedModelWrapper<BakedModel> {
    private static final ModelProperty<Boolean> HIDDEN = new ModelProperty<>();

    public SwayModel(BakedModel original) {
        super(original);
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        ModelData original = super.getModelData(level, pos, state, data);
        return Sway.isMoving(pos) ? original.derive().with(HIDDEN, true).build() : original;
    }

    @Override
    public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random,
                                    ModelData data, RenderType type) {
        if (Boolean.TRUE.equals(data.get(HIDDEN))) return List.of();
        return super.getQuads(state, side, random, data, type);
    }
}
