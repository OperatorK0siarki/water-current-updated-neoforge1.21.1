package dev.watercurrent;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Sable does not save joints, so they are remembered here and rebuilt after loading. */
public class HingeData extends SavedData {
    /**
     * One end of a joint. structure is null for an ordinary world block. For structures, block and
     * point are relative to the plot's centre block. axis is in the structure's own frame.
     */
    public record End(UUID structure, BlockPos block, Vec3 point, Vec3 axis) {}

    public record Hinge(End a, End b, boolean ball) {}

    public final List<Hinge> hinges = new ArrayList<>();

    public static HingeData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(HingeData::new, HingeData::load), "watercurrent_hinges");
    }

    private static HingeData load(CompoundTag tag, HolderLookup.Provider registries) {
        HingeData data = new HingeData();
        for (Tag entry : tag.getList("hinges", Tag.TAG_COMPOUND)) {
            CompoundTag hinge = (CompoundTag) entry;
            data.hinges.add(new Hinge(read(hinge.getCompound("a")), read(hinge.getCompound("b")),
                    hinge.getBoolean("ball")));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Hinge hinge : hinges) {
            CompoundTag entry = new CompoundTag();
            entry.put("a", write(hinge.a()));
            entry.put("b", write(hinge.b()));
            entry.putBoolean("ball", hinge.ball());
            list.add(entry);
        }
        tag.put("hinges", list);
        return tag;
    }

    private static CompoundTag write(End end) {
        CompoundTag tag = new CompoundTag();
        if (end.structure() != null) tag.putUUID("structure", end.structure());
        tag.putLong("block", end.block().asLong());
        writeVec(tag, "point", end.point());
        writeVec(tag, "axis", end.axis());
        return tag;
    }

    private static End read(CompoundTag tag) {
        return new End(tag.hasUUID("structure") ? tag.getUUID("structure") : null,
                BlockPos.of(tag.getLong("block")), readVec(tag, "point"), readVec(tag, "axis"));
    }

    private static void writeVec(CompoundTag tag, String key, Vec3 v) {
        tag.putDouble(key + "x", v.x);
        tag.putDouble(key + "y", v.y);
        tag.putDouble(key + "z", v.z);
    }

    private static Vec3 readVec(CompoundTag tag, String key) {
        return new Vec3(tag.getDouble(key + "x"), tag.getDouble(key + "y"), tag.getDouble(key + "z"));
    }
}
