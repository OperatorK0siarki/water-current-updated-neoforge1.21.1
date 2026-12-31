package dev.watercurrent;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/** The shape and timing of one wave. Server and client work it out the same way. */
public record Wave(Vec3 origin, float heading, float height, float speed, float width, long start) {
    public static final double APPROACH = 250;
    public static final double FADE = 100;

    public Vec3 direction() {
        double r = Math.toRadians(heading);
        return new Vec3(Math.sin(r), 0, -Math.cos(r));
    }

    public Vec3 sideways() {
        Vec3 d = direction();
        return new Vec3(-d.z, 0, d.x);
    }

    /** Blocks travelled by the front. */
    public double travelled(double gameTime) {
        return Math.max(0, gameTime - start) * speed / 20.0;
    }

    /** Full height until it reaches the summoner, then shrinks to nothing over 100 blocks. */
    public double heightAt(double travelled) {
        double rise = Math.min(1, 0.3 + travelled / 30);
        double fade = travelled <= APPROACH ? 1 : Math.max(0, 1 - (travelled - APPROACH) / FADE);
        return height * rise * fade;
    }

    public boolean finished(double gameTime) {
        return travelled(gameTime) >= APPROACH + FADE;
    }

    public double along(Vec3 point) {
        return point.subtract(origin).dot(direction());
    }

    public double side(Vec3 point) {
        return point.subtract(origin).dot(sideways());
    }

    /** True if the point is inside the moving front. */
    public boolean hits(Vec3 point, double gameTime) {
        double front = travelled(gameTime);
        double behind = along(point) - front;
        return behind <= 2 && behind >= -Math.max(8, speed / 5.0) && Math.abs(side(point)) <= width / 2
                && point.y >= origin.y - 5 && point.y <= origin.y + heightAt(front) + 1;
    }

    public BlockPos blockAt(double along, double side, int y) {
        Vec3 p = origin.add(direction().scale(along)).add(sideways().scale(side));
        return BlockPos.containing(p.x, origin.y + y, p.z);
    }
}
