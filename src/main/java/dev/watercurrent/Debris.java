package dev.watercurrent;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.TerrainParticle;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.state.BlockState;

/** A small leaf or twig that drifts with the water. */
public class Debris extends TerrainParticle {
    Debris(ClientLevel level, double x, double y, double z, double vx, double vz, BlockState state) {
        super(level, x, y, z, 0, 0, 0, state);
        this.xd = vx;
        this.yd = 0;
        this.zd = vz;
        this.gravity = 0;
        this.friction = 1;
        this.lifetime = 60 + this.random.nextInt(60);
    }

    @Override
    public void tick() {
        super.tick();
        this.yd = Math.sin((this.age + this.lifetime) * 0.15) * 0.004; // gentle bobbing
        if (!this.level.getFluidState(BlockPos.containing(this.x, this.y, this.z)).is(FluidTags.WATER)) {
            remove();
        }
    }
}
