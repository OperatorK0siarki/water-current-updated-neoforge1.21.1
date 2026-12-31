package dev.watercurrent;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Finds natural trees. Logs without naturally grown leaves (buildings) are never counted. */
public final class TreeShape {
    private TreeShape() {}

    private static final int MAX_LOGS = 64;
    private static final int MAX_BLOCKS = 400;

    public static boolean isBase(BlockGetter level, BlockPos pos) {
        return level.getBlockState(pos).is(BlockTags.LOGS) && !level.getBlockState(pos.below()).is(BlockTags.LOGS);
    }

    public static boolean inWater(BlockGetter level, BlockPos pos) {
        if (level.getFluidState(pos).is(FluidTags.WATER)) return true;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (level.getFluidState(pos.relative(side)).is(FluidTags.WATER)) return true;
        }
        return false;
    }

    /** Logs and leaves of the tree standing on this base, or an empty list if it is not a tree. */
    public static List<BlockPos> find(BlockGetter level, BlockPos base) {
        List<BlockPos> logs = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        logs.add(base.immutable());
        seen.add(base.immutable());
        for (int i = 0; i < logs.size() && logs.size() < MAX_LOGS; i++) {
            BlockPos from = logs.get(i);
            for (BlockPos next : BlockPos.betweenClosed(from.offset(-1, 0, -1), from.offset(1, 1, 1))) {
                if (!seen.contains(next) && level.getBlockState(next).is(BlockTags.LOGS)) {
                    BlockPos found = next.immutable();
                    seen.add(found);
                    logs.add(found);
                }
            }
        }

        List<BlockPos> all = new ArrayList<>(logs);
        List<BlockPos> edge = logs;
        for (int step = 0; step < 4; step++) {
            List<BlockPos> grown = new ArrayList<>();
            for (BlockPos from : edge) {
                for (Direction side : Direction.values()) {
                    BlockPos next = from.relative(side);
                    if (next.getY() <= base.getY() || all.size() >= MAX_BLOCKS || !seen.add(next)) continue;
                    BlockState state = level.getBlockState(next);
                    if (state.getBlock() instanceof LeavesBlock && !state.getValue(LeavesBlock.PERSISTENT)) {
                        grown.add(next);
                        all.add(next);
                    }
                }
            }
            edge = grown;
        }
        return all.size() - logs.size() >= 8 ? all : List.of();
    }
}
