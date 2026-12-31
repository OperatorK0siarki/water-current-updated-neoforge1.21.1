package dev.watercurrent;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.IEntityWithComplexSpawn;

/** An uprooted tree. It tips over, drifts for a minute, then leaves its logs as items. */
public class FallingTree extends Entity implements IEntityWithComplexSpawn {
    private static final int LIFETIME = 60 * 20;
    /** Block positions relative to the base (x, y, z triples) and their block state ids. */
    private int[] offsets = new int[0];
    private int[] states = new int[0];
    private float heading;
    private int life;

    public FallingTree(EntityType<? extends FallingTree> type, Level level) {
        super(type, level);
        noCulling = true;
    }

    public void setTree(int[] offsets, int[] states, float heading) {
        this.offsets = offsets;
        this.states = states;
        this.heading = heading;
    }

    public int[] offsets() { return offsets; }
    public int[] states() { return states; }
    public float heading() { return heading; }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) return;
        if (++life > LIFETIME) {
            for (int id : states) {
                if (Block.stateById(id).is(BlockTags.LOGS)) {
                    Block.popResource(level(), blockPosition(), new ItemStack(Block.stateById(id).getBlock()));
                }
            }
            discard();
            return;
        }
        BlockPos pos = blockPosition();
        FluidState fluid = level().getFluidState(pos);
        double rise = -0.04;
        if (fluid.is(FluidTags.WATER)) {
            double surface = level().getFluidState(pos.above()).is(FluidTags.WATER)
                    ? pos.getY() + 1.1
                    : pos.getY() + fluid.getHeight(level(), pos) - 0.3;
            rise = Mth.clamp(surface - getY(), -0.04, 0.05);
        }
        move(MoverType.SELF, new Vec3(0, rise, 0));
    }

    @Override
    public void writeSpawnData(RegistryFriendlyByteBuf buffer) {
        buffer.writeVarIntArray(offsets);
        buffer.writeVarIntArray(states);
        buffer.writeFloat(heading);
    }

    @Override
    public void readSpawnData(RegistryFriendlyByteBuf buffer) {
        offsets = buffer.readVarIntArray();
        states = buffer.readVarIntArray();
        heading = buffer.readFloat();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {}

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        setTree(tag.getIntArray("offsets"), tag.getIntArray("states"), tag.getFloat("heading"));
        life = tag.getInt("life");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putIntArray("offsets", offsets);
        tag.putIntArray("states", states);
        tag.putFloat("heading", heading);
        tag.putInt("life", life);
    }
}
