package dev.watercurrent;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;

/**
 * A block that has water inside it. WATER: 0 = dry, 1-8 = flowing amount, 9 = source.
 * It keeps the amount that flowed in, so it never creates new water sources.
 */
public abstract class SunkenBlock extends Block {
    public static final IntegerProperty WATER = IntegerProperty.create("water", 0, 9);

    protected SunkenBlock(Properties properties) {
        super(properties);
    }

    public static int amountOf(FluidState fluid) {
        return fluid.isSource() ? 9 : Math.max(1, Math.min(8, fluid.getAmount()));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(WATER);
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        int water = state.getValue(WATER);
        if (water == 0) return Fluids.EMPTY.defaultFluidState();
        if (water == 9) return Fluids.WATER.getSource(false);
        return Fluids.FLOWING_WATER.getFlowing(water, water == 8);
    }

    /** True if real water is still above or beside this block. */
    protected static boolean stillWet(LevelReader level, BlockPos pos) {
        for (Direction side : Direction.values()) {
            if (side == Direction.DOWN) continue;
            BlockState neighbor = level.getBlockState(pos.relative(side));
            if (!(neighbor.getBlock() instanceof SunkenBlock) && neighbor.getFluidState().is(FluidTags.WATER)) {
                return true;
            }
        }
        return false;
    }
}
