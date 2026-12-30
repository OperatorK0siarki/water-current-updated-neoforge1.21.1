package dev.watercurrent;

import net.minecraft.client.Minecraft;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid = "watercurrent", value = Dist.CLIENT)
public class WaterCurrentClient {
    static {
        WaterColor.load();
    }

    /** Read by chunk-building threads, hence volatile. */
    public static volatile Current current = Current.DEFAULT;

    static void receive(SyncPayload payload) {
        current = payload.current();
        Minecraft.getInstance().levelRenderer.allChanged(); // redraw water
    }

    private static boolean openColorScreen;

    /** /watercolor works for every player and only changes what they see. */
    @SubscribeEvent
    static void onCommands(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("watercolor").executes(c -> {
            openColorScreen = true; // opened next tick, after the chat box has closed
            return 1;
        }));
    }

    private static void spawnDebris(Minecraft client) {
        if (!current.active() || client.level.random.nextFloat() > 0.6f) return;
        var random = client.level.random;
        BlockPos pos = client.player.blockPosition().offset(
                random.nextInt(25) - 12, random.nextInt(11) - 6, random.nextInt(25) - 12);
        if (!client.level.getFluidState(pos).is(FluidTags.WATER)) return;

        Block[] kinds = {Blocks.OAK_LEAVES, Blocks.BIRCH_LEAVES, Blocks.OAK_LOG, Blocks.DIRT};
        double speed = current.speed() * Depth.factor(client.level, pos) / 20.0;
        client.particleEngine.add(new Debris(client.level,
                pos.getX() + random.nextDouble(), pos.getY() + random.nextDouble(), pos.getZ() + random.nextDouble(),
                current.direction().x * speed, current.direction().z * speed,
                kinds[random.nextInt(kinds.length)].defaultBlockState()));
    }

    @SubscribeEvent
    static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        current = Current.DEFAULT;
    }

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null || client.player == null || client.isPaused()) return;
        if (openColorScreen) {
            openColorScreen = false;
            client.setScreen(new WaterColorScreen());
        }
        WaterOpacity.tick();
        spawnDebris(client);
        for (Entity e : client.level.entitiesForRendering()) {
            // Your own player or boat, plus items (predicted locally so they move smoothly).
            if (Pusher.controller(e) == client.player || e instanceof ItemEntity) {
                Pusher.push(e, current);
            }
        }
    }
}
