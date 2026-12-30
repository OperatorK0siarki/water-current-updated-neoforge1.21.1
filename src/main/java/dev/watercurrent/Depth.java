package dev.watercurrent;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;

/** Deeper water flows faster: +5% per block of water above, up to 2.5 times. */
public final class Depth {
    private Depth() {}

    public static double factor(Level level, BlockPos pos) {
        BlockPos.MutableBlockPos above = pos.mutable();
        int depth = 0;
        while (depth < 30 && level.getFluidState(above.move(0, 1, 0)).is(FluidTags.WATER)) depth++;
        return 1.0 + depth * 0.05;
    }
}
