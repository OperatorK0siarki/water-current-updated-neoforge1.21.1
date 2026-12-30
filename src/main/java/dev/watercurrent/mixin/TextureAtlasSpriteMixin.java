package dev.watercurrent.mixin;

import dev.watercurrent.ScaledTicker;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(TextureAtlasSprite.class)
public class TextureAtlasSpriteMixin {
    @Inject(method = "createTicker", at = @At("RETURN"), cancellable = true)
    private void watercurrent$scaleSpeed(CallbackInfoReturnable<TextureAtlasSprite.Ticker> cir) {
        TextureAtlasSprite.Ticker original = cir.getReturnValue();
        String name = ((TextureAtlasSprite) (Object) this).contents().name().toString();
        if (original != null && name.equals("minecraft:block/water_flow")) {
            cir.setReturnValue(new ScaledTicker(original));
        }
    }
}
