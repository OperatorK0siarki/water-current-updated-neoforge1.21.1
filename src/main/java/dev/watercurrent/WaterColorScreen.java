package dev.watercurrent;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Colour palette plus red, green, blue and transparency sliders. */
public class WaterColorScreen extends Screen {
    private static final int[] PALETTE = {
            0x3F76E4, 0x0B2A6F, 0x00C8FF, 0x2EE6C9, 0x3DAF4A, 0x617B64, 0x6A7039, 0x8B5A2B,
            0xE8D44D, 0xF28C28, 0xD32F2F, 0xFF69B4, 0x8E44AD, 0x111111, 0x888888, 0xFFFFFF};

    public WaterColorScreen() {
        super(Component.literal("Water colour"));
    }

    @Override
    protected void init() {
        int left = width / 2 - 100;
        int top = height / 2 - 100;

        for (int i = 0; i < PALETTE.length; i++) {
            int color = PALETTE[i];
            addRenderableWidget(new Swatch(left + (i % 8) * 25, top + 14 + (i / 8) * 22, color, () -> {
                WaterColor.custom = true;
                WaterColor.rgb = color;
                rebuildWidgets();
            }));
        }
        addRenderableWidget(new Channel(left, top + 62, "Red", 16));
        addRenderableWidget(new Channel(left, top + 84, "Green", 8));
        addRenderableWidget(new Channel(left, top + 106, "Blue", 0));
        addRenderableWidget(new Transparency(left, top + 128));

        addRenderableWidget(Button.builder(Component.literal("Reset"), b -> {
            WaterColor.custom = false;
            WaterColor.rgb = 0x3F76E4;
            WaterColor.opacity = 1f;
            rebuildWidgets();
        }).bounds(left, top + 176, 97, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose())
                .bounds(left + 103, top + 176, 97, 20).build());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        int left = width / 2 - 100;
        int top = height / 2 - 100;
        graphics.drawCenteredString(font, title, width / 2, top, 0xFFFFFF);
        graphics.fill(left, top + 152, left + 200, top + 170, 0xFF000000 | WaterColor.rgb);
    }

    @Override
    public void onClose() {
        WaterColor.save();
        minecraft.levelRenderer.allChanged(); // redraw water with the new colour
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private static class Swatch extends Button {
        private final int color;

        Swatch(int x, int y, int color, Runnable action) {
            super(x, y, 22, 18, Component.empty(), b -> action.run(), DEFAULT_NARRATION);
            this.color = color;
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            graphics.fill(getX(), getY(), getX() + width, getY() + height, isHovered() ? 0xFFFFFFFF : 0xFF000000);
            graphics.fill(getX() + 1, getY() + 1, getX() + width - 1, getY() + height - 1, 0xFF000000 | color);
        }
    }

    private static class Channel extends AbstractSliderButton {
        private final String name;
        private final int shift;

        Channel(int x, int y, String name, int shift) {
            super(x, y, 200, 20, Component.empty(), ((WaterColor.rgb >> shift) & 255) / 255.0);
            this.name = name;
            this.shift = shift;
            updateMessage();
        }

        @Override
        protected void updateMessage() {
            setMessage(Component.literal(name + ": " + Math.round(value * 255)));
        }

        @Override
        protected void applyValue() {
            WaterColor.custom = true;
            WaterColor.rgb = (WaterColor.rgb & ~(255 << shift)) | ((int) Math.round(value * 255) << shift);
        }
    }

    private static class Transparency extends AbstractSliderButton {
        Transparency(int x, int y) {
            super(x, y, 200, 20, Component.empty(), 1.0 - WaterColor.opacity);
            updateMessage();
        }

        @Override
        protected void updateMessage() {
            setMessage(Component.literal("Transparency: " + Math.round(value * 100) + "%"));
        }

        @Override
        protected void applyValue() {
            WaterColor.opacity = (float) (1.0 - value);
        }
    }
}
