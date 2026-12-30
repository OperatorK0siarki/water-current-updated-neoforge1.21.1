package dev.watercurrent;

import com.mojang.blaze3d.platform.NativeImage;
import dev.watercurrent.mixin.SpriteContentsAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Changes transparency by editing the alpha of the animated water textures.
 * The next animation frame uploads the change, whichever renderer is used.
 */
final class WaterOpacity {
    private static final Map<SpriteContents, int[][]> ORIGINAL = new WeakHashMap<>();
    private static final Map<SpriteContents, Float> APPLIED = new WeakHashMap<>();

    static void tick() {
        apply("block/water_still");
        apply("block/water_flow");
    }

    private static void apply(String name) {
        SpriteContents sprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
                .apply(ResourceLocation.withDefaultNamespace(name)).contents();
        float wanted = WaterColor.opacity;
        if (APPLIED.getOrDefault(sprite, 1f) == wanted) return;

        NativeImage[] images = ((SpriteContentsAccessor) sprite).watercurrent$images();
        int[][] original = ORIGINAL.computeIfAbsent(sprite, s -> copyAlpha(images));
        for (int level = 0; level < images.length; level++) {
            NativeImage image = images[level];
            for (int y = 0; y < image.getHeight(); y++) {
                for (int x = 0; x < image.getWidth(); x++) {
                    int alpha = Math.round(original[level][y * image.getWidth() + x] * wanted);
                    image.setPixelRGBA(x, y, (image.getPixelRGBA(x, y) & 0x00FFFFFF) | (alpha << 24));
                }
            }
        }
        APPLIED.put(sprite, wanted);
    }

    private static int[][] copyAlpha(NativeImage[] images) {
        int[][] result = new int[images.length][];
        for (int level = 0; level < images.length; level++) {
            NativeImage image = images[level];
            result[level] = new int[image.getWidth() * image.getHeight()];
            for (int y = 0; y < image.getHeight(); y++) {
                for (int x = 0; x < image.getWidth(); x++) {
                    result[level][y * image.getWidth() + x] = image.getPixelRGBA(x, y) >>> 24;
                }
            }
        }
        return result;
    }
}
