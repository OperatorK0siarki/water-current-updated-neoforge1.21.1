package dev.watercurrent;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.Tags;

import java.util.List;

/**
 * Slow changes to blocks near players. Each tick checks random positions,
 * so any given block is looked at about once every 7 seconds.
 */
final class WorldEffects {
    private static final int CHECKS_PER_TICK = 400;
    private static final double GLASS_BREAK_SPEED = 6.0;
    private static final double DOOR_SPEED = 1.0;
    private static final double TREE_FALL_SPEED = 9.0;
    private static final double PLANT_SNAP_SPEED = 5.0;
    private static final double BAMBOO_SNAP_SPEED = 6.0;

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
                snap(level, pos, state, speed, random);
                uproot(level, pos, state, speed, current, random);
                if (speed >= GLASS_BREAK_SPEED && isGlass(state)) {
                    // destroyBlock plays the glass breaking sound and particles
                    if (random.nextFloat() < (speed - GLASS_BREAK_SPEED + 1) / 10) level.destroyBlock(pos, false);
                } else if (speed >= DOOR_SPEED) {
                    open(level, pos, state, current);
                }
            }
        }
    }

    /** Strong currents tear off submerged plants (5 blocks/s) and bamboo (6 blocks/s). */
    private static void snap(ServerLevel level, BlockPos pos, BlockState state, double speed, RandomSource random) {
        if (state.getBlock() instanceof SunkenPlantBlock plant) {
            if (speed >= PLANT_SNAP_SPEED && random.nextFloat() < (speed - PLANT_SNAP_SPEED + 1) / 12) {
                float_(level, pos, new ItemStack(plant.original()));
                level.setBlockAndUpdate(pos, state.getFluidState().createLegacyBlock());
                level.playSound(null, pos, SoundEvents.GRASS_BREAK, SoundSource.BLOCKS, 1f, 1f);
            }
        } else if (state.is(Blocks.BAMBOO) && speed >= BAMBOO_SNAP_SPEED
                && random.nextFloat() < (speed - BAMBOO_SNAP_SPEED + 1) / 12) {
            BlockPos top = pos;
            while (level.getBlockState(top.above()).is(Blocks.BAMBOO)) top = top.above();
            // From the top down, so nothing above is left without support.
            for (BlockPos at = top; at.getY() >= pos.getY(); at = at.below()) {
                float_(level, at, new ItemStack(Blocks.BAMBOO));
                level.setBlockAndUpdate(at, Blocks.AIR.defaultBlockState());
            }
            level.playSound(null, pos, SoundEvents.BAMBOO_BREAK, SoundSource.BLOCKS, 1f, 1f);
        }
    }

    /** At 9 blocks/s or more, trees standing in water can be torn out. */
    private static void uproot(ServerLevel level, BlockPos pos, BlockState state, double speed,
                               Current current, RandomSource random) {
        if (speed < TREE_FALL_SPEED || !state.is(BlockTags.LOGS)) return;
        if (random.nextFloat() >= (speed - TREE_FALL_SPEED + 1) / 20) return;
        fell(level, pos, current, true);
    }

    private static boolean fell(ServerLevel level, BlockPos pos, Current current, boolean needsWater) {
        BlockPos base = pos;
        while (level.getBlockState(base.below()).is(BlockTags.LOGS)) base = base.below();
        if (needsWater && !TreeShape.inWater(level, base)) return false;
        List<BlockPos> parts = TreeShape.find(level, base);
        if (parts.isEmpty()) return false;
        FallingTree tree = ModContent.FALLING_TREE.get().create(level);
        if (tree == null) return false;

        int[] offsets = new int[parts.size() * 3];
        int[] states = new int[parts.size()];
        for (int i = 0; i < parts.size(); i++) {
            BlockPos part = parts.get(i);
            offsets[i * 3] = part.getX() - base.getX();
            offsets[i * 3 + 1] = part.getY() - base.getY();
            offsets[i * 3 + 2] = part.getZ() - base.getZ();
            states[i] = Block.getId(level.getBlockState(part));
        }
        for (int i = parts.size() - 1; i >= 0; i--) {
            level.setBlockAndUpdate(parts.get(i), level.getFluidState(parts.get(i)).createLegacyBlock());
        }
        tree.setTree(offsets, states, current.heading());
        tree.setPos(base.getX() + 0.5, base.getY(), base.getZ() + 0.5);
        level.addFreshEntity(tree);
        level.playSound(null, base, SoundEvents.WOOD_BREAK, SoundSource.BLOCKS, 2f, 0.6f);
        return true;
    }

    private static void float_(ServerLevel level, BlockPos pos, ItemStack stack) {
        FloatingPlant piece = ModContent.FLOATING_PLANT.get().create(level);
        if (piece == null) return;
        piece.setItem(stack);
        piece.setPos(pos.getX() + 0.5, pos.getY() + 0.3, pos.getZ() + 0.5);
        level.addFreshEntity(piece);
    }

    /** What a passing wave does to one block. budget = trees and floating pieces still allowed. */
    static void waveHit(ServerLevel level, BlockPos pos, Current current, int[] budget) {
        BlockState state = level.getBlockState(pos);
        if (state.isAir()) return;
        RandomSource random = level.random;

        if (isGlass(state)) {
            level.destroyBlock(pos, false);
        } else if (state.is(BlockTags.LOGS)) {
            if (budget[0] > 0 && fell(level, pos, current, false)) budget[0]--;
        } else if (state.is(Blocks.TORCH) || state.is(Blocks.WALL_TORCH)
                || state.is(Blocks.SOUL_TORCH) || state.is(Blocks.SOUL_WALL_TORCH)) {
            level.destroyBlock(pos, true);
        } else if (state.is(Blocks.BAMBOO) || state.getBlock() instanceof SunkenPlantBlock
                || ModContent.PLANTS.containsKey(state.getBlock())) {
            // Some are torn off; the rest stay and swing.
            if (budget[1] > 0 && random.nextFloat() < 0.3f) {
                budget[1]--;
                Item piece = state.getBlock() instanceof SunkenPlantBlock plant
                        ? plant.original().asItem() : state.getBlock().asItem();
                float_(level, pos, new ItemStack(piece));
                level.setBlockAndUpdate(pos, state.getFluidState().createLegacyBlock());
            }
        } else if (state.is(Blocks.STONE_BRICKS)) {
            if (random.nextFloat() < 0.3f) {
                level.setBlockAndUpdate(pos, Blocks.CRACKED_STONE_BRICKS.defaultBlockState());
            }
        } else {
            open(level, pos, state, current);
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
