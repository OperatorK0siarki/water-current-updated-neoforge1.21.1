package dev.watercurrent;

import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.function.UnaryOperator;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

@Mod("watercurrent")
public class WaterCurrent {
    public WaterCurrent(IEventBus modBus) {
        ModContent.register(modBus);
        Waves.register();
        if (ModList.get().isLoaded("sable")) {
            SableCompat.register();
            Hinges.register(modBus);
        }

        modBus.addListener((RegisterPayloadHandlersEvent event) ->
                event.registrar("1").playToClient(WavePayload.TYPE, WavePayload.CODEC,
                        (payload, context) -> ClientWaves.receive(payload)));

        modBus.addListener((RegisterPayloadHandlersEvent event) ->
                event.registrar("1").playToClient(SyncPayload.TYPE, SyncPayload.CODEC,
                        (payload, context) -> WaterCurrentClient.receive(payload)));

        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                PacketDistributor.sendToPlayer(player,
                        SyncPayload.of(CurrentData.get(player.getServer()).current()));
            }
        });

        // Mobs, items, empty boats etc. Player-controlled things are moved by that player's client.
        NeoForge.EVENT_BUS.addListener((LevelTickEvent.Post event) -> {
            if (!(event.getLevel() instanceof ServerLevel level)) return;
            Current current = CurrentData.get(level.getServer()).current();
            WorldEffects.tick(level, current);
            if (!current.active()) return;
            for (Entity e : level.getAllEntities()) {
                if (Pusher.controller(e) == null) Pusher.push(e, current);
            }
        });

        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent event) ->
                event.getDispatcher().register(command()));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> command() {
        var direction = literal("direction")
                .then(literal("north").executes(c -> heading(c, 0)))
                .then(literal("east").executes(c -> heading(c, 90)))
                .then(literal("south").executes(c -> heading(c, 180)))
                .then(literal("west").executes(c -> heading(c, 270)))
                // "here" = the way you are looking
                .then(literal("here").executes(c -> heading(c,
                        c.getSource().getPlayerOrException().getYRot() + 180)))
                .then(argument("degrees", FloatArgumentType.floatArg(0, 360))
                        .executes(c -> heading(c, FloatArgumentType.getFloat(c, "degrees"))));

        return literal("current")
                .requires(source -> source.hasPermission(2))
                .executes(c -> report(c, CurrentData.get(c.getSource().getServer()).current()))
                .then(literal("on").executes(c ->
                        update(c, old -> new Current(true, old.speed(), old.heading()))))
                .then(literal("off").executes(c ->
                        update(c, old -> new Current(false, old.speed(), old.heading()))))
                .then(literal("speed")
                        .then(argument("blocksPerSecond", FloatArgumentType.floatArg(0, 20))
                                .executes(c -> {
                                    float speed = FloatArgumentType.getFloat(c, "blocksPerSecond");
                                    return update(c, old -> new Current(old.enabled(), speed, old.heading()));
                                })))
                .then(literal("float")
                        .then(literal("on").executes(c -> floating(c, true)))
                        .then(literal("off").executes(c -> floating(c, false))))
                .then(direction);
    }

    private static int floating(CommandContext<CommandSourceStack> c, boolean value) {
        CurrentData.get(c.getSource().getServer()).setFloating(value);
        c.getSource().sendSuccess(() -> Component.literal("Floating structures: " + (value ? "ON" : "OFF")), false);
        return 1;
    }

    private static int heading(CommandContext<CommandSourceStack> c, float degrees) {
        float wrapped = ((degrees % 360) + 360) % 360;
        return update(c, old -> new Current(old.enabled(), old.speed(), wrapped));
    }

    private static int update(CommandContext<CommandSourceStack> c, UnaryOperator<Current> change) {
        MinecraftServer server = c.getSource().getServer();
        CurrentData data = CurrentData.get(server);
        data.set(change.apply(data.current()));
        PacketDistributor.sendToAllPlayers(SyncPayload.of(data.current()));
        return report(c, data.current());
    }

    private static int report(CommandContext<CommandSourceStack> c, Current current) {
        String text = String.format("Water current: %s, %.1f blocks/s, direction %.0f degrees",
                current.enabled() ? "ON" : "OFF", current.speed(), current.heading());
        c.getSource().sendSuccess(() -> Component.literal(text), false);
        return 1;
    }
}
