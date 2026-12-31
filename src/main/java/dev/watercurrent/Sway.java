package dev.watercurrent;

import com.mojang.blaze3d.vertex.PoseStack;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.RenderTypeHelper;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Draws plants, bamboo, leaves, lanterns and trees near the player as moving.
 * This is visual only: the real blocks and their hitboxes stay where they are.
 */
@EventBusSubscriber(modid = "watercurrent", value = Dist.CLIENT)
public class Sway {
    private static final int LIMIT = 2500;

    private enum Kind { PLANT, COLUMN, LEAVES, LANTERN, TREE }

    /** baseY and height describe the whole column or tree this block belongs to. */
    private record Part(Kind kind, int baseY, int height, double speed, Vec3 flow) {}

    private static Map<BlockPos, Part> parts = Map.of();
    /** Read by chunk-building threads; replaced, never edited. */
    private static volatile LongOpenHashSet moving = new LongOpenHashSet();
    private static int timer;

    static boolean isMoving(BlockPos pos) {
        return moving.contains(pos.asLong());
    }

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null || client.player == null) {
            parts = Map.of();
            moving = new LongOpenHashSet();
            return;
        }
        if (++timer % 10 != 0) return;

        Map<BlockPos, Part> found = new LinkedHashMap<>();
        if (WaterCurrentClient.current.active() || ClientWaves.any()) {
            scan(client.level, client.player.blockPosition(), found);
        }

        LongOpenHashSet now = new LongOpenHashSet();
        for (BlockPos pos : found.keySet()) now.add(pos.asLong());
        LongOpenHashSet before = moving;
        parts = found;
        moving = now;
        for (long pos : now) if (!before.contains(pos)) redraw(client, pos);
        for (long pos : before) if (!now.contains(pos)) redraw(client, pos);
    }

    private static void redraw(Minecraft client, long packed) {
        BlockPos pos = BlockPos.of(packed);
        client.levelRenderer.setSectionDirty(SectionPos.blockToSectionCoord(pos.getX()),
                SectionPos.blockToSectionCoord(pos.getY()), SectionPos.blockToSectionCoord(pos.getZ()));
    }

    private static void scan(ClientLevel level, BlockPos center, Map<BlockPos, Part> found) {
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-20, -10, -20), center.offset(20, 12, 20))) {
            if (found.size() >= LIMIT) return;
            BlockState state = level.getBlockState(pos);
            if (state.isAir()) continue;
            boolean column = state.is(Blocks.BAMBOO) || state.is(Blocks.KELP) || state.is(Blocks.KELP_PLANT);

            if (TreeShape.isBase(level, pos) && disturbed(level, pos)) {
                List<BlockPos> tree = TreeShape.find(level, pos);
                int height = 1;
                for (BlockPos part : tree) height = Math.max(height, part.getY() - pos.getY() + 1);
                double speed = speed(level, pos);
                for (BlockPos part : tree) found.put(part, new Part(Kind.TREE, pos.getY(), height, speed, flow(level, pos)));
            } else if (column) {
                BlockPos base = pos.immutable();
                while (level.getBlockState(base.below()).is(state.getBlock())
                        || level.getBlockState(base.below()).is(Blocks.KELP_PLANT)) base = base.below();
                if (!disturbed(level, base)) continue;
                BlockPos top = pos.immutable();
                while (level.getBlockState(top.above()).is(state.getBlock())
                        || level.getBlockState(top.above()).is(Blocks.KELP)) top = top.above();
                found.put(pos.immutable(), new Part(Kind.COLUMN, base.getY(),
                        top.getY() - base.getY() + 1, speed(level, base), flow(level, base)));
            } else if (state.getBlock() instanceof BushBlock || state.getBlock() instanceof SunkenPlantBlock) {
                boolean upper = state.getBlock() instanceof DoublePlantBlock
                        && state.getValue(DoublePlantBlock.HALF) == DoubleBlockHalf.UPPER;
                BlockPos base = upper ? pos.below() : pos.immutable();
                if (!disturbed(level, base)) continue;
                int height = state.getBlock() instanceof DoublePlantBlock ? 2 : 1;
                found.put(pos.immutable(), new Part(Kind.PLANT, base.getY(), height, speed(level, base), flow(level, base)));
            } else if (state.getBlock() instanceof LeavesBlock && disturbed(level, pos)) {
                found.putIfAbsent(pos.immutable(), new Part(Kind.LEAVES, pos.getY(), 1, speed(level, pos), flow(level, pos)));
            } else if (state.getBlock() instanceof LanternBlock && state.getValue(LanternBlock.HANGING)
                    && disturbed(level, pos)) {
                found.put(pos.immutable(), new Part(Kind.LANTERN, pos.getY(), 1, speed(level, pos), flow(level, pos)));
            }
        }
    }

    /** Moving if a wave is close, or if it stands in water that has a current. */
    private static boolean disturbed(ClientLevel level, BlockPos pos) {
        if (ClientWaves.near(Vec3.atCenterOf(pos), level.getGameTime()) != null) return true;
        return WaterCurrentClient.current.active() && TreeShape.inWater(level, pos);
    }

    private static double speed(ClientLevel level, BlockPos pos) {
        Wave wave = ClientWaves.near(Vec3.atCenterOf(pos), level.getGameTime());
        if (wave != null) return Math.max(12, wave.speed());
        return WaterCurrentClient.current.speed() * Depth.factor(level, pos);
    }

    private static Vec3 flow(ClientLevel level, BlockPos pos) {
        Wave wave = ClientWaves.near(Vec3.atCenterOf(pos), level.getGameTime());
        return wave != null ? wave.direction() : WaterCurrentClient.current.direction();
    }

    @SubscribeEvent
    static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || parts.isEmpty()) return;
        Minecraft client = Minecraft.getInstance();
        ClientLevel level = client.level;
        if (level == null) return;

        BlockRenderDispatcher blocks = client.getBlockRenderer();
        MultiBufferSource.BufferSource buffers = client.renderBuffers().bufferSource();
        Vec3 camera = event.getCamera().getPosition();
        double time = level.getGameTime() % 24000 + event.getPartialTick().getGameTimeDeltaPartialTick(false);
        RandomSource random = RandomSource.create();
        PoseStack pose = event.getPoseStack();

        for (Map.Entry<BlockPos, Part> entry : parts.entrySet()) {
            BlockPos pos = entry.getKey();
            Part part = entry.getValue();
            BlockState state = level.getBlockState(pos);
            if (state.isAir()) continue;

            pose.pushPose();
            pose.translate(pos.getX() - camera.x, pos.getY() - camera.y, pos.getZ() - camera.z);
            transform(pose, pos, part, part.flow(), time);
            var model = blocks.getBlockModel(state);
            random.setSeed(state.getSeed(pos));
            for (RenderType type : model.getRenderTypes(state, random, ModelData.EMPTY)) {
                blocks.renderBatched(state, pos, level, pose,
                        buffers.getBuffer(RenderTypeHelper.getMovingBlockRenderType(type)),
                        false, random, ModelData.EMPTY, type);
            }
            pose.popPose();
        }
        buffers.endBatch();
    }

    /** Faster and stronger current means bigger and quicker movement. */
    private static void transform(PoseStack pose, BlockPos pos, Part part, Vec3 flow, double time) {
        double speed = part.speed();
        // One phase per column or tree, so its pieces stay joined.
        double phase = part.kind() == Kind.TREE ? part.baseY() : (pos.getX() * 0.7 + pos.getZ() * 1.3);
        double wave = Math.sin(time * (0.08 + Math.min(speed, 12) * 0.015) + phase);
        int low = pos.getY() - part.baseY();

        switch (part.kind()) {
            case PLANT -> {
                double top = Math.min(speed * 0.07, 0.6) * (1 + 0.25 * wave);
                shear(pose, flow, top * low / part.height(), top * (low + 1) / part.height());
            }
            case COLUMN, TREE -> {
                double limit = part.kind() == Kind.TREE ? 0.15 : 0.25;
                double top = Math.min(speed * limit, part.height() * 0.4) * (1 + 0.12 * wave);
                double a = (double) low / part.height();
                double b = (double) (low + 1) / part.height();
                shear(pose, flow, top * a * a, top * b * b);
            }
            case LEAVES -> {
                double push = Math.min(speed * 0.012, 0.12) * (1 + wave);
                pose.translate(flow.x * push, 0.02 * wave, flow.z * push);
            }
            case LANTERN -> {
                double angle = Math.toRadians(Math.min(speed * 6, 55) * (1 + 0.2 * wave));
                pose.translate(0.5, 1, 0.5);
                // Swings downstream around the point it hangs from.
                pose.mulPose(new Quaternionf().rotationAxis((float) angle, (float) -flow.z, 0, (float) flow.x));
                pose.translate(-0.5, -1, -0.5);
            }
        }
    }

    /** Slides the bottom of the block by "bottom" and its top by "top" along the flow. */
    private static void shear(PoseStack pose, Vec3 flow, double bottom, double top) {
        pose.translate(flow.x * bottom, 0, flow.z * bottom);
        pose.last().pose().mul(new Matrix4f(
                1, 0, 0, 0,
                (float) (flow.x * (top - bottom)), 1, (float) (flow.z * (top - bottom)), 0,
                0, 0, 1, 0,
                0, 0, 0, 1));
    }
}
