package dev.watercurrent;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** Stores the setting in the world save. */
public class CurrentData extends SavedData {
    private Current current = Current.DEFAULT;
    private boolean floating = true;

    private static CurrentData load(CompoundTag tag, HolderLookup.Provider registries) {
        CurrentData data = new CurrentData();
        data.current = new Current(tag.getBoolean("enabled"), tag.getFloat("speed"), tag.getFloat("heading"));
        data.floating = !tag.contains("floating") || tag.getBoolean("floating");
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putBoolean("enabled", current.enabled());
        tag.putFloat("speed", current.speed());
        tag.putFloat("heading", current.heading());
        tag.putBoolean("floating", floating);
        return tag;
    }

    public static CurrentData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(CurrentData::new, CurrentData::load), "watercurrent");
    }

    /** Whether physics structures are made buoyant. */
    public boolean floating() {
        return floating;
    }

    public void setFloating(boolean floating) {
        this.floating = floating;
        setDirty();
    }

    public Current current() {
        return current;
    }

    public void set(Current current) {
        this.current = current;
        setDirty();
    }
}
