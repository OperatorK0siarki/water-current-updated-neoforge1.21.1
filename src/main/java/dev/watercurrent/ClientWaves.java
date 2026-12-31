package dev.watercurrent;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.util.ArrayList;
import java.util.List;

/** Draws waves, sprays foam and throws the local player. */
@EventBusSubscriber(modid = "watercurrent", value = Dist.CLIENT)
public class ClientWaves {
    private static final List<Wave> WAVES = new ArrayList<>();
    /** Cross-section: blocks ahead of the front, and share of the full height. */
    private static final double[][] PROFILE = {
            {2, 0}, {3, 0.45}, {2.5, 0.8}, {0, 1}, {-4, 0.9}, {-10, 0.6}, {-18, 0.25}, {-26, 0}};

    static void receive(WavePayload payload) {
        if (payload.wave().height() <= 0) WAVES.clear();
        else WAVES.add(payload.wave());
    }

    static boolean any() {
        return !WAVES.isEmpty();
    }

    /** The wave whose surroundings include this point, or null. Used to make plants swing. */
    static Wave near(Vec3 point, long now) {
        for (Wave wave : WAVES) {
            double front = wave.travelled(now);
            double ahead = wave.along(point) - front;
            if (ahead < 12 && ahead > -30 && Math.abs(wave.side(point)) < wave.width() / 2
                    && wave.heightAt(front) > 0.5 && Math.abs(point.y - wave.origin().y) < wave.height() + 8) {
                return wave;
            }
        }
        return null;
    }

    @SubscribeEvent
    static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        WAVES.clear();
    }

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        Minecraft client = Minecraft.getInstance();
        ClientLevel level = client.level;
        if (level == null || client.player == null || client.isPaused()) return;
        long now = level.getGameTime();
        WAVES.removeIf(wave -> wave.finished(now));

        for (Wave wave : WAVES) {
            Entity mover = client.player.getVehicle() != null ? client.player.getVehicle() : client.player;
            if (wave.hits(mover.position(), now) && !client.player.getAbilities().flying
                    && !client.player.isSpectator()) {
                Vec3 push = wave.direction().scale(wave.speed() / 20.0);
                mover.setDeltaMovement(push.x, Math.max(mover.getDeltaMovement().y, 0.35), push.z);
            }

            double front = wave.travelled(now);
            double height = wave.heightAt(front);
            double mySide = wave.side(client.player.position());
            for (int i = 0; i < 40; i++) {
                double side = Math.max(-wave.width() / 2, Math.min(wave.width() / 2,
                        mySide + (level.random.nextDouble() - 0.5) * 50));
                Vec3 at = wave.origin().add(wave.direction().scale(front + 2))
                        .add(wave.sideways().scale(side)).add(0, height * (0.6 + level.random.nextDouble() * 0.4), 0);
                level.addParticle(i % 3 == 0 ? ParticleTypes.CLOUD : ParticleTypes.SPLASH, true,
                        at.x, at.y, at.z, 0, 0.05, 0);
            }
            if (now % 8 == 0 && height > 0.5) {
                Vec3 at = wave.origin().add(wave.direction().scale(front)).add(wave.sideways()
                        .scale(Math.max(-wave.width() / 2, Math.min(wave.width() / 2, mySide))));
                level.playLocalSound(at.x, at.y, at.z, SoundEvents.GENERIC_SPLASH, SoundSource.AMBIENT,
                        6f, 0.5f, false);
            }
        }
    }

    @SubscribeEvent
    static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || WAVES.isEmpty()) return;
        Minecraft client = Minecraft.getInstance();
        if (client.level == null) return;

        TextureAtlasSprite sprite = client.getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
                .apply(ResourceLocation.withDefaultNamespace("block/water_flow"));
        MultiBufferSource.BufferSource buffers = client.renderBuffers().bufferSource();
        RenderType type = RenderType.entityTranslucent(InventoryMenu.BLOCK_ATLAS);
        VertexConsumer out = buffers.getBuffer(type);
        Vec3 camera = event.getCamera().getPosition();
        double time = client.level.getGameTime() + event.getPartialTick().getGameTimeDeltaPartialTick(false);
        PoseStack pose = event.getPoseStack();

        for (Wave wave : WAVES) {
            double front = wave.travelled(time);
            double height = wave.heightAt(front);
            if (height <= 0.1) continue;
            double stretch = Math.max(1, wave.height() / 8.0);
            for (double side = -wave.width() / 2; side < wave.width() / 2; side += 4) {
                double next = Math.min(side + 4, wave.width() / 2);
                for (int i = 0; i + 1 < PROFILE.length; i++) {
                    // The crest is drawn pale, like foam.
                    boolean foam = i == 2 || i == 1;
                    int color = foam ? 0xDDEEFF : WaterColor.custom ? WaterColor.rgb : 0x3F76E4;
                    int alpha = (int) ((foam ? 235 : 195) * WaterColor.opacity);
                    vertex(out, pose, wave, front, height, stretch, PROFILE[i], side, time, camera,
                            sprite.getU0(), sprite.getV0(), color, alpha);
                    vertex(out, pose, wave, front, height, stretch, PROFILE[i], next, time, camera,
                            sprite.getU1(), sprite.getV0(), color, alpha);
                    vertex(out, pose, wave, front, height, stretch, PROFILE[i + 1], next, time, camera,
                            sprite.getU1(), sprite.getV1(), color, alpha);
                    vertex(out, pose, wave, front, height, stretch, PROFILE[i + 1], side, time, camera,
                            sprite.getU0(), sprite.getV1(), color, alpha);
                }
            }
        }
        buffers.endBatch(type);
    }

    private static void vertex(VertexConsumer out, PoseStack pose, Wave wave, double front, double height,
                               double stretch, double[] point, double side, double time, Vec3 camera,
                               float u, float v, int color, int alpha) {
        double ripple = 1 + 0.08 * Math.sin(side * 0.23 + time * 0.2);
        Vec3 p = wave.origin().add(wave.direction().scale(front + point[0] * stretch))
                .add(wave.sideways().scale(side)).add(0, point[1] * height * ripple, 0)
                .subtract(camera);
        out.addVertex(pose.last(), (float) p.x, (float) p.y, (float) p.z)
                .setColor((color >> 16) & 255, (color >> 8) & 255, color & 255, alpha)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.pack(0, 15))
                .setNormal(pose.last(), 0, 1, 0);
    }
}
