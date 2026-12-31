package dev.watercurrent;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;

/** A snapped-off plant lying on the water for 35 seconds. The current moves it (see Pusher). */
public class FloatingPlant extends Entity {
    private static final int LIFETIME = 35 * 20;
    private static final EntityDataAccessor<ItemStack> ITEM =
            SynchedEntityData.defineId(FloatingPlant.class, EntityDataSerializers.ITEM_STACK);
    private int life;

    public FloatingPlant(EntityType<? extends FloatingPlant> type, Level level) {
        super(type, level);
    }

    public ItemStack item() {
        return entityData.get(ITEM);
    }

    public void setItem(ItemStack stack) {
        entityData.set(ITEM, stack);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) return;
        if (++life > LIFETIME) {
            discard();
            return;
        }
        BlockPos pos = blockPosition();
        FluidState fluid = level().getFluidState(pos);
        double rise = -0.04;
        if (fluid.is(FluidTags.WATER)) {
            double surface = level().getFluidState(pos.above()).is(FluidTags.WATER)
                    ? pos.getY() + 1.1
                    : pos.getY() + fluid.getHeight(level(), pos) - 0.04;
            rise = Mth.clamp(surface - getY(), -0.04, 0.05);
        }
        move(MoverType.SELF, new Vec3(0, rise, 0));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(ITEM, ItemStack.EMPTY);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        life = tag.getInt("life");
        setItem(ItemStack.parseOptional(registryAccess(), tag.getCompound("item")));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("life", life);
        if (!item().isEmpty()) tag.put("item", item().save(registryAccess()));
    }
}
