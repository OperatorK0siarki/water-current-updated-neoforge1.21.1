package dev.watercurrent.mixin;

import dev.watercurrent.WaterColor;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Biome.class)
public class BiomeMixin {
    @Inject(method = "getWaterColor", at = @At("HEAD"), cancellable = true)
    private void watercurrent$color(CallbackInfoReturnable<Integer> cir) {
        if (WaterColor.custom) cir.setReturnValue(WaterColor.rgb);
    }
}
