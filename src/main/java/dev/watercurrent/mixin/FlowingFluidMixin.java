package dev.watercurrent.mixin;

import dev.watercurrent.Current;
import dev.watercurrent.WaterCurrentClient;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Makes still water draw as flowing water, with vanilla rendering and with Sodium.
 * Chunk builders read a copy of the world (not a Level), so game logic is unaffected.
 */
@Mixin(FlowingFluid.class)
public class FlowingFluidMixin {
    @Inject(method = "getFlow", at = @At("HEAD"), cancellable = true)
    private void watercurrent$renderFlow(BlockGetter level, BlockPos pos, FluidState state,
                                         CallbackInfoReturnable<Vec3> cir) {
        Current current = WaterCurrentClient.current;
        if (!(level instanceof Level) && current.active() && state.is(FluidTags.WATER)) {
            cir.setReturnValue(current.direction());
        }
    }
}
