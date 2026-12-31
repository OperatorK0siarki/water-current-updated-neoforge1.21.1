package dev.watercurrent;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** A new wave, or with height 0 an order to remove all waves. */
public record WavePayload(Wave wave) implements CustomPacketPayload {
    public static final Type<WavePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath("watercurrent", "wave"));

    public static final StreamCodec<RegistryFriendlyByteBuf, WavePayload> CODEC = StreamCodec.of(
            (buffer, payload) -> {
                Wave w = payload.wave();
                buffer.writeDouble(w.origin().x);
                buffer.writeDouble(w.origin().y);
                buffer.writeDouble(w.origin().z);
                buffer.writeFloat(w.heading());
                buffer.writeFloat(w.height());
                buffer.writeFloat(w.speed());
                buffer.writeFloat(w.width());
                buffer.writeLong(w.start());
            },
            buffer -> new WavePayload(new Wave(
                    new Vec3(buffer.readDouble(), buffer.readDouble(), buffer.readDouble()),
                    buffer.readFloat(), buffer.readFloat(), buffer.readFloat(), buffer.readFloat(),
                    buffer.readLong())));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
