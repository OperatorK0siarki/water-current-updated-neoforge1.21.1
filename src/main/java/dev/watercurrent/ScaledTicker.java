package dev.watercurrent;

import net.minecraft.client.renderer.texture.TextureAtlasSprite;

/** Plays the flowing water animation faster or slower. */
public class ScaledTicker implements TextureAtlasSprite.Ticker {
    private final TextureAtlasSprite.Ticker original;
    private float pending;

    public ScaledTicker(TextureAtlasSprite.Ticker original) {
        this.original = original;
    }

    @Override
    public void tickAndUpload() {
        Current current = WaterCurrentClient.current;
        // Vanilla scrolls about 1.25 blocks/s. Capped at 8x so it doesn't look backwards.
        pending += current.active() ? Math.min(current.speed() / 1.25f, 8f) : 1f;
        for (; pending >= 1; pending--) original.tickAndUpload();
    }

    @Override
    public void close() {
        original.close();
    }
}
