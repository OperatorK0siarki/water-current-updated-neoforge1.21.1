package dev.watercurrent;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SyncPayload(boolean enabled, float speed, float heading) implements CustomPacketPayload {
    public static final Type<SyncPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath("watercurrent", "sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SyncPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, SyncPayload::enabled,
            ByteBufCodecs.FLOAT, SyncPayload::speed,
            ByteBufCodecs.FLOAT, SyncPayload::heading,
            SyncPayload::new);

    public static SyncPayload of(Current c) {
        return new SyncPayload(c.enabled(), c.speed(), c.heading());
    }

    public Current current() {
        return new Current(enabled, speed, heading);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
