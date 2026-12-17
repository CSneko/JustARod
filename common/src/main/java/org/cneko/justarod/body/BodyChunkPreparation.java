package org.cneko.justarod.body;

import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class BodyChunkPreparation {
    private static final int CHUNKS_PER_TICK = 4;
    private static final int TIMEOUT_TICKS = 300;
    private static final TicketType TICKET = new TicketType(600, TicketType.FLAG_LOADING);
    private static final Map<MinecraftServer, ArrayDeque<Request>> PENDING = new HashMap<>();

    private BodyChunkPreparation() { }

    static void init() {
        ServerTickEvents.END_SERVER_TICK.register(BodyChunkPreparation::tick);
        ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register(
                (player, origin, destination) -> cancelWorldChange(origin.getServer(), player));
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            var queue = PENDING.remove(server);
            if (queue != null) queue.forEach(Request::release);
        });
    }

    static boolean isQueued(ServerPlayer player) {
        var queue = PENDING.get(((ServerLevel) player.level()).getServer());
        return queue != null && queue.stream().anyMatch(request -> request.player == player);
    }

    static void addArea(Set<ChunkPos> chunks, long slot, int minX, int minZ, int maxX, int maxZ) {
        int cx = BodyRegionData.centerX(slot);
        int cz = BodyRegionData.centerZ(slot);
        for (int x = (cx + minX) >> 4; x <= (cx + maxX) >> 4; x++) {
            for (int z = (cz + minZ) >> 4; z <= (cz + maxZ) >> 4; z++) {
                chunks.add(new ChunkPos(x, z));
            }
        }
    }

    static boolean defer(ServerLevel target, Set<ChunkPos> chunks, ServerPlayer player,
                         Runnable resume, Runnable failed) {
        ServerChunkCache cache = target.getChunkSource();
        if (chunks.stream().allMatch(chunk -> ready(cache, chunk))) return false;

        Request request = new Request(cache, player, List.copyOf(chunks), resume, failed);
        PENDING.computeIfAbsent(target.getServer(), server -> new ArrayDeque<>()).add(request);
        player.sendOverlayMessage(Component.literal("正在准备区域，完成后会自动进入。"));
        return true;
    }

    private static boolean ready(ServerChunkCache cache, ChunkPos chunk) {
        return cache.getChunkNow(chunk.x(), chunk.z()) != null;
    }

    private static void tick(MinecraftServer server) {
        var queue = PENDING.get(server);
        if (queue == null) return;

        // Expire the entire queue from submission, including requests still waiting behind its head.
        var failed = new ArrayList<Request>();
        for (var it = queue.iterator(); it.hasNext();) {
            Request request = it.next();
            boolean unavailable = request.player.hasDisconnected() || !request.player.isAlive();
            boolean timedOut = ++request.elapsedTicks > TIMEOUT_TICKS;
            if (unavailable || request.player.level() != request.origin || timedOut) {
                it.remove();
                request.release();
                if (!unavailable) {
                    if (timedOut) request.player.sendSystemMessage(Component.literal("区域准备超时，请重试。"));
                    failed.add(request);
                }
            }
        }
        if (queue.isEmpty()) PENDING.remove(server);
        failed.forEach(request -> request.failed.run());
        queue = PENDING.get(server);
        if (queue == null) return;
        Request request = queue.getFirst();

        // A ticket schedules loading through the chunk system without waiting on the tick thread.
        int limit = Math.min(request.chunks.size(), request.issued + CHUNKS_PER_TICK);
        while (request.issued < limit) {
            request.cache.addTicketWithRadius(TICKET, request.chunks.get(request.issued), 0);
            request.issued++;
        }
        if (request.issued < request.chunks.size()
                || !request.chunks.stream().allMatch(chunk -> ready(request.cache, chunk))) return;

        remove(server, queue);
        try {
            request.resume.run();
        } finally {
            request.release();
        }
    }

    private static void cancelWorldChange(MinecraftServer server, ServerPlayer player) {
        var queue = PENDING.get(server);
        if (queue == null) return;

        // The transition can occur between server ticks; comparing the dimension later
        // would miss a player who already moved back before their request reached the head.
        for (var it = queue.iterator(); it.hasNext();) {
            Request request = it.next();
            if (request.player != player) continue;
            it.remove();
            if (queue.isEmpty()) PENDING.remove(server);
            request.release();
            if (!player.hasDisconnected() && player.isAlive()) request.failed.run();
            return;
        }
    }

    private static void remove(MinecraftServer server, ArrayDeque<Request> queue) {
        queue.removeFirst();
        if (queue.isEmpty()) PENDING.remove(server);
    }

    private static final class Request {
        final ServerChunkCache cache;
        final ServerPlayer player;
        final Level origin;
        final List<ChunkPos> chunks;
        final Runnable resume;
        final Runnable failed;
        int elapsedTicks;
        int issued;

        Request(ServerChunkCache cache, ServerPlayer player, List<ChunkPos> chunks, Runnable resume, Runnable failed) {
            this.cache = cache;
            this.player = player;
            this.origin = player.level();
            this.chunks = chunks;
            this.resume = resume;
            this.failed = failed;
        }

        void release() {
            for (int i = 0; i < issued; i++) cache.removeTicketWithRadius(TICKET, chunks.get(i), 0);
        }
    }
}
