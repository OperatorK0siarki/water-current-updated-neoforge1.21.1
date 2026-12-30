package dev.watercurrent;

import net.minecraft.world.phys.Vec3;

/** speed is in blocks per second. heading is a compass angle: 0 = north, 90 = east. */
public record Current(boolean enabled, float speed, float heading) {
    public static final Current DEFAULT = new Current(false, 2.0f, 90.0f);

    public boolean active() {
        return enabled && speed > 0;
    }

    public Vec3 direction() {
        double r = Math.toRadians(heading);
        return new Vec3(Math.sin(r), 0, -Math.cos(r));
    }
}
