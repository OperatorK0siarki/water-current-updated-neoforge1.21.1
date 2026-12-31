package dev.watercurrent.mixin;

import dev.watercurrent.BurntTorchBlock;
import dev.watercurrent.ModContent;
import dev.watercurrent.SunkenBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Stops flowing water from breaking plants and torches. */
@Mixin(FlowingFluid.class)
public class WaterSpreadMixin {
    @Inject(method = "spreadTo", at = @At("HEAD"), cancellable = true)
    private void watercurrent$keep(LevelAccessor level, BlockPos pos, BlockState state, Direction direction,
                                   FluidState fluid, CallbackInfo ci) {
        if (!fluid.is(FluidTags.WATER)) return;

        // Two-block plants simply hold the water back.
        if (state.getBlock() instanceof DoublePlantBlock) {
            ci.cancel();
            return;
        }

        BlockState replacement = null;
        var plant = ModContent.PLANTS.get(state.getBlock());
        if (plant != null) {
            replacement = plant.get().defaultBlockState();
        } else if (state.is(Blocks.TORCH) || state.is(Blocks.SOUL_TORCH)) {
            replacement = ModContent.BURNT_TORCH.get().defaultBlockState();
        } else if (state.is(Blocks.WALL_TORCH) || state.is(Blocks.SOUL_WALL_TORCH)) {
            BurntTorchBlock wall = ModContent.BURNT_WALL_TORCH.get();
            replacement = wall.defaultBlockState()
                    .setValue(WallTorchBlock.FACING, state.getValue(WallTorchBlock.FACING));
        }
        if (replacement == null) return;

        level.setBlock(pos, replacement.setValue(SunkenBlock.WATER, SunkenBlock.amountOf(fluid)),
                Block.UPDATE_ALL | Block.UPDATE_KNOWN_SHAPE);
        if (plant == null) {
            level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.5f, 1.6f);
        }
        ci.cancel();
    }
}
