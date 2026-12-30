package dev.watercurrent;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.material.FluidState;

public final class Pusher {
    private Pusher() {}

    /**
     * Moves the entity by exactly speed/20 blocks per tick, on top of its own movement.
     * Changing position rather than velocity means water drag cannot alter the speed.
     */
    public static void push(Entity e, Current current) {
        if (!current.active() || e.isRemoved() || e.isPassenger() || e.isSpectator() || e.noPhysics) return;
        if (e instanceof Player p && p.getAbilities().flying) return;
        if (!touchesWater(e)) return;

        boolean onGround = e.onGround();
        e.move(MoverType.SELF, current.direction().scale(current.speed() * Depth.factor(e.level(), e.blockPosition()) / 20.0));
        e.setOnGround(onGround); // a flat move would otherwise clear this and break jumping
    }

    private static boolean touchesWater(Entity e) {
        // Respects dry hulls of physics structures, which still have world water behind them.
        if (!(e instanceof Boat) && !e.isInWater()) return false;

        // Boats ride on the surface, so look slightly below them.
        double y = e.getBoundingBox().minY + (e instanceof Boat ? -0.1 : 0.01);
        BlockPos pos = BlockPos.containing(e.getX(), y, e.getZ());
        FluidState fluid = e.level().getFluidState(pos);
        return fluid.is(FluidTags.WATER) && y <= pos.getY() + fluid.getHeight(e.level(), pos);
    }

    /** The player who controls this entity (itself or its rider), or null. */
    public static Player controller(Entity e) {
        if (e instanceof Player p) return p;
        return e.getControllingPassenger() instanceof Player p ? p : null;
    }
}
