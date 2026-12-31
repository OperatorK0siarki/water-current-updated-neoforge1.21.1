package dev.watercurrent;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

/** An underwater copy of a vanilla plant. Turns back into the normal plant when the water leaves. */
public class SunkenPlantBlock extends SunkenBlock {
    private final Block original;

    public SunkenPlantBlock(Block original, Properties properties) {
        super(properties);
        this.original = original;
        registerDefaultState(defaultBlockState().setValue(WATER, 9));
    }

    public Block original() {
        return original;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Block.box(2, 0, 2, 14, 13, 14);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighborState,
                                     LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (direction == Direction.DOWN && !neighborState.isFaceSturdy(level, neighborPos, Direction.UP)
                && !neighborState.is(net.minecraft.world.level.block.Blocks.FARMLAND)) {
            return getFluidState(state).createLegacyBlock();
        }
        return stillWet(level, pos) ? state : original.defaultBlockState();
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return List.of(new ItemStack(original));
    }
}
