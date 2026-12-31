package dev.watercurrent;

import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import dev.ryanhcode.sable.platform.SableEventPlatform;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3dc;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Makes the current act on Sable physics structures. Only loaded when Sable is installed.
 *
 * Sable slows everything in water with force = -velocity * 1.7 * submergedVolume.
 * Adding +current * 1.7 * submergedVolume turns that into drag relative to moving water,
 * so a free floating structure settles at exactly the speed of the current.
 */
final class SableCompat {
    private static final double SABLE_WATER_DRAG = 1.7;
    private static final double SABLE_BUOYANCY = 10.5;
    private static final double GRAVITY = 11.0;

    /** center is in the structure's own block coordinates. */
    private record Sample(long tick, Vec3 center, double volume, double fraction, double depth) {}

    private static final Map<ServerSubLevel, Sample> CACHE = new WeakHashMap<>();

    static void register() {
        SableEventPlatform.INSTANCE.onPhysicsTick(SableCompat::physicsTick);
    }

    private static void physicsTick(SubLevelPhysicsSystem physics, double timeStep) {
        ServerLevel level = physics.getLevel();
        CurrentData data = CurrentData.get(level.getServer());
        Current current = data.current();
        ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container == null) return;
        throwByWaves(physics, level, container);
        if (!current.active() && !data.floating()) return;

        for (SubLevel each : container.getAllSubLevels()) {
            if (!(each instanceof ServerSubLevel structure) || structure.isRemoved()) continue;

            Sample sample = CACHE.get(structure);
            if (sample == null || sample.tick() != level.getGameTime()) {
                sample = measure(level, structure);
                CACHE.put(structure, sample);
            }
            if (sample.volume() <= 0) continue;

            RigidBodyHandle handle = physics.getPhysicsHandle(structure);
            if (current.active()) {
                push(handle, structure, sample.center(), current.direction().scale(
                        current.speed() * sample.depth() * SABLE_WATER_DRAG * sample.volume() * timeStep));
            }
            if (data.floating()) {
                // Top Sable's own buoyancy (10.5 per block) up to 1.2 times the weight under full water.
                double wanted = 1.2 * GRAVITY * structure.getMassTracker().getMass() * sample.fraction();
                double extra = wanted - SABLE_BUOYANCY * sample.volume();
                if (extra > 0) push(handle, structure, sample.center(), new Vec3(0, extra * timeStep, 0));
            }
        }
    }

    /** One hard shove forward and upward as a wave front reaches a structure. */
    private static void throwByWaves(SubLevelPhysicsSystem physics, ServerLevel level,
                                     ServerSubLevelContainer container) {
        for (Waves.Active active : Waves.ACTIVE) {
            if (active.level != level) continue;
            for (SubLevel each : container.getAllSubLevels()) {
                if (!(each instanceof ServerSubLevel structure) || structure.isRemoved()) continue;
                Vector3dc com = structure.getMassTracker().getCenterOfMass();
                if (com == null) continue;
                Vec3 centre = new Vec3(com.x(), com.y(), com.z());
                Vec3 world = structure.logicalPose().transformPosition(centre);
                if (!active.wave.hits(world, level.getGameTime())
                        || !active.thrown.add(structure.getUniqueId())) continue;

                double mass = structure.getMassTracker().getMass();
                Vec3 shove = active.wave.direction().scale(active.wave.speed() * 0.9)
                        .add(0, Math.min(active.wave.height(), 16) * 0.8, 0)
                        .scale(mass);
                // Slightly above the centre of mass, so it tumbles.
                push(physics.getPhysicsHandle(structure), structure, centre.add(0, 0.5, 0), shove);
            }
        }
    }

    private static void push(RigidBodyHandle handle, ServerSubLevel structure, Vec3 at, Vec3 worldImpulse) {
        // Sable expects the impulse in the structure's own (rotated) frame.
        handle.applyImpulseAtPoint(at, structure.logicalPose().transformNormalInverse(worldImpulse));
    }

    /** How much of the structure is under water, and where the middle of that part is. */
    private static Sample measure(ServerLevel level, ServerSubLevel structure) {
        BoundingBox3ic box = structure.getPlot().getBoundingBox();
        double volume = 0, x = 0, y = 0, z = 0;
        int blocks = 0;

        for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(),
                box.maxX(), box.maxY(), box.maxZ())) {
            if (level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) continue;
            blocks++;

            // Eight points per block, so a half-submerged block counts as half.
            for (int i = 0; i < 8; i++) {
                Vec3 local = new Vec3(
                        pos.getX() + ((i & 1) == 0 ? 0.25 : 0.75),
                        pos.getY() + ((i & 2) == 0 ? 0.25 : 0.75),
                        pos.getZ() + ((i & 4) == 0 ? 0.25 : 0.75));
                Vec3 world = structure.logicalPose().transformPosition(local);
                BlockPos at = BlockPos.containing(world);
                FluidState fluid = level.getFluidState(at);
                if (fluid.is(FluidTags.WATER) && world.y <= at.getY() + fluid.getHeight(level, at)) {
                    volume += 0.125;
                    x += local.x * 0.125;
                    y += local.y * 0.125;
                    z += local.z * 0.125;
                }
            }
        }
        Vec3 center = volume > 0 ? new Vec3(x / volume, y / volume, z / volume) : Vec3.ZERO;
        double depth = volume > 0
                ? Depth.factor(level, BlockPos.containing(structure.logicalPose().transformPosition(center)))
                : 1;
        return new Sample(level.getGameTime(), center, volume, blocks > 0 ? volume / blocks : 0, depth);
    }
}
