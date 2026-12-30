package dev.watercurrent;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.Tags;

/**
 * Slow changes to blocks near players. Each tick checks random positions,
 * so any given block is looked at about once every 7 seconds.
 */
final class WorldEffects {
    private static final int CHECKS_PER_TICK = 400;
    private static final double GLASS_BREAK_SPEED = 6.0;
    private static final double DOOR_SPEED = 1.0;

    static void tick(ServerLevel level, Current current) {
        RandomSource random = level.random;
        for (ServerPlayer player : level.players()) {
            for (int i = 0; i < CHECKS_PER_TICK; i++) {
                BlockPos pos = player.blockPosition().offset(
                        random.nextInt(49) - 24, random.nextInt(25) - 12, random.nextInt(49) - 24);
                if (!level.isLoaded(pos)) continue;
                BlockState state = level.getBlockState(pos);
                if (state.isAir() || !touchesWater(level, pos)) continue;

                double speed = current.active() ? current.speed() * Depth.factor(level, pos) : 0;
                age(level, pos, state, speed, random);
                if (speed >= GLASS_BREAK_SPEED && isGlass(state)) {
                    // destroyBlock plays the glass breaking sound and particles
                    if (random.nextFloat() < (speed - GLASS_BREAK_SPEED + 1) / 10) level.destroyBlock(pos, false);
                } else if (speed >= DOOR_SPEED) {
                    open(level, pos, state, current);
                }
            }
        }
    }

    private static boolean touchesWater(ServerLevel level, BlockPos pos) {
        if (level.getFluidState(pos).is(FluidTags.WATER)) return true;
        for (Direction side : Direction.values()) {
            if (side != Direction.DOWN && level.getFluidState(pos.relative(side)).is(FluidTags.WATER)) return true;
        }
        return false;
    }

    private static boolean isGlass(BlockState state) {
        return state.is(Tags.Blocks.GLASS_BLOCKS) || state.is(Tags.Blocks.GLASS_PANES);
    }

    /** Stone bricks slowly become mossy (mostly near grass) or cracked. */
    private static void age(ServerLevel level, BlockPos pos, BlockState state, double speed, RandomSource random) {
        if (!state.is(Blocks.STONE_BRICKS)) return;
        // About 10 minutes on average in still water, faster with current.
        if (random.nextFloat() >= (1 + speed) / 80) return;

        boolean nearGrass = false;
        for (BlockPos other : BlockPos.betweenClosed(pos.offset(-3, -2, -3), pos.offset(3, 2, 3))) {
            if (level.getBlockState(other).is(Blocks.GRASS_BLOCK)) {
                nearGrass = true;
                break;
            }
        }
        boolean mossy = random.nextFloat() < (nearGrass ? 0.9f : 0.25f);
        Block result = mossy ? Blocks.MOSSY_STONE_BRICKS : Blocks.CRACKED_STONE_BRICKS;
        level.setBlockAndUpdate(pos, result.defaultBlockState());
    }

    /** Opens doors, trapdoors and gates that face the same way the water flows. */
    private static void open(ServerLevel level, BlockPos pos, BlockState state, Current current) {
        Direction flow = Direction.getNearest(current.direction().x, 0, current.direction().z);

        if (state.getBlock() instanceof DoorBlock door) {
            if (door.type().canOpenByHand() && state.getValue(DoorBlock.FACING) == flow
                    && !state.getValue(DoorBlock.OPEN) && !state.getValue(DoorBlock.POWERED)) {
                door.setOpen(null, level, state, pos, true);
            }
        } else if (state.getBlock() instanceof TrapDoorBlock) {
            if (!state.is(Blocks.IRON_TRAPDOOR) && state.getValue(TrapDoorBlock.FACING) == flow
                    && !state.getValue(TrapDoorBlock.OPEN) && !state.getValue(TrapDoorBlock.POWERED)) {
                level.setBlockAndUpdate(pos, state.setValue(TrapDoorBlock.OPEN, true));
                level.playSound(null, pos, SoundEvents.WOODEN_TRAPDOOR_OPEN, SoundSource.BLOCKS, 1f, 1f);
            }
        } else if (state.getBlock() instanceof FenceGateBlock) {
            if (state.getValue(FenceGateBlock.FACING) == flow
                    && !state.getValue(FenceGateBlock.OPEN) && !state.getValue(FenceGateBlock.POWERED)) {
                level.setBlockAndUpdate(pos, state.setValue(FenceGateBlock.OPEN, true));
                level.playSound(null, pos, SoundEvents.FENCE_GATE_OPEN, SoundSource.BLOCKS, 1f, 1f);
            }
        }
    }
}
