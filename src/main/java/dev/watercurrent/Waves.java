package dev.watercurrent;

import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/** Server side of /wave: moving things and breaking blocks. */
final class Waves {
    static final class Active {
        final ServerLevel level;
        final Wave wave;
        /** How far the blocks have been processed. */
        double done;
        /** Physics structures already thrown by this wave. */
        final Set<UUID> thrown = new HashSet<>();

        Active(ServerLevel level, Wave wave) {
            this.level = level;
            this.wave = wave;
        }
    }

    static final List<Active> ACTIVE = new ArrayList<>();

    static void register() {
        NeoForge.EVENT_BUS.addListener((LevelTickEvent.Post event) -> {
            if (event.getLevel() instanceof ServerLevel level) tick(level);
        });
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> ACTIVE.clear());
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent event) -> event.getDispatcher().register(
                literal("wave")
                        .requires(source -> source.hasPermission(2))
                        .then(literal("stop").executes(c -> {
                            ACTIVE.clear();
                            PacketDistributor.sendToAllPlayers(new WavePayload(
                                    new Wave(Vec3.ZERO, 0, 0, 0, 0, 0)));
                            return 1;
                        }))
                        .then(argument("height", FloatArgumentType.floatArg(2, 40))
                                .then(argument("speed", FloatArgumentType.floatArg(1, 40))
                                        .executes(c -> summon(c, 80))
                                        .then(argument("width", FloatArgumentType.floatArg(10, 200))
                                                .executes(c -> summon(c,
                                                        FloatArgumentType.getFloat(c, "width"))))))));
    }

    /** The wave starts 250 blocks away where you look and comes back to you. */
    private static int summon(CommandContext<CommandSourceStack> c, float width) throws CommandSyntaxException {
        ServerPlayer player = c.getSource().getPlayerOrException();
        ServerLevel level = player.serverLevel();
        float look = ((player.getYRot() + 180) % 360 + 360) % 360; // compass angle
        double r = Math.toRadians(look);
        Vec3 origin = player.position().add(new Vec3(Math.sin(r), 0, -Math.cos(r)).scale(Wave.APPROACH));
        Wave wave = new Wave(origin, (look + 180) % 360,
                FloatArgumentType.getFloat(c, "height"), FloatArgumentType.getFloat(c, "speed"),
                width, level.getGameTime());

        ACTIVE.add(new Active(level, wave));
        PacketDistributor.sendToPlayersInDimension(level, new WavePayload(wave));
        c.getSource().sendSuccess(() -> Component.literal("A wave is coming!"), false);
        return 1;
    }

    private static void tick(ServerLevel level) {
        long now = level.getGameTime();
        ACTIVE.removeIf(active -> active.level == level && active.wave.finished(now));
        for (Active active : ACTIVE) {
            if (active.level != level) continue;
            pushEntities(level, active.wave, now);
            double front = active.wave.travelled(now);
            breakBlocks(level, active.wave, active.done, front);
            active.done = front;
        }
    }

    private static void pushEntities(ServerLevel level, Wave wave, long now) {
        Vec3 push = wave.direction().scale(wave.speed() / 20.0);
        List<Entity> hit = new ArrayList<>();
        for (Entity e : level.getAllEntities()) {
            // Players and what they steer are moved by their own game.
            if (!(e instanceof Player) && Pusher.controller(e) == null && wave.hits(e.position(), now)) hit.add(e);
        }
        for (Entity e : hit) {
            // These two only float by themselves, so move them directly.
            if (e instanceof FallingTree || e instanceof FloatingPlant) {
                e.move(MoverType.SELF, push.add(0, 0.15, 0));
                continue;
            }
            e.setDeltaMovement(push.x, Math.max(e.getDeltaMovement().y, 0.35), push.z);
            e.hasImpulse = true;
        }
    }

    /** Works through the strip of blocks the front has just crossed. */
    private static void breakBlocks(ServerLevel level, Wave wave, double from, double to) {
        if (to <= from) return;
        int top = (int) Math.ceil(wave.heightAt(to));
        Set<BlockPos> visited = new HashSet<>();
        Current current = new Current(true, wave.speed(), wave.heading());
        int[] budget = {4, 24}; // trees and floating pieces per tick, to limit lag

        for (double along = from; along < to; along += 0.7) {
            for (double side = -wave.width() / 2; side <= wave.width() / 2; side += 0.7) {
                for (int y = -2; y <= top; y++) {
                    BlockPos pos = wave.blockAt(along, side, y);
                    if (level.isLoaded(pos) && visited.add(pos)) {
                        WorldEffects.waveHit(level, pos, current, budget);
                    }
                }
            }
        }
    }
}
