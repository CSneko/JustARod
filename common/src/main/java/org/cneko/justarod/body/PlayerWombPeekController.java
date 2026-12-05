package org.cneko.justarod.body;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.GameType;
import org.cneko.justarod.packet.AscarisVisualEventPayload;
import org.cneko.justarod.sound.JRSounds;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 「胎内视窗」：在玩家宿主的子宫内进入深度回胎后，隔着肚皮借宿主的眼睛实时观察外界！
 * 原理与 AscarisNeuralLinkController 一致：保存体内坐标与原游戏模式，以旁观相机附着宿主实体，
 * 期间保留 BodyRegionData.Visit；按 Shift 脱离相机、宿主离线/死亡或执行 /body peek 时无缝返回原宫腔位置。
 */
public final class PlayerWombPeekController {
    private static final Map<UUID, PeekSession> SESSIONS = new ConcurrentHashMap<>();

    private record PeekSession(UUID hostUuid, long slot, double bodyX, double bodyY, double bodyZ,
                               float bodyYaw, float bodyPitch, GameType previousMode, long startTick) { }

    private PlayerWombPeekController() { }

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(PlayerWombPeekController::tick);
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                endPeek(handler.player, false));
    }

    public static boolean isPeeking(UUID visitorUuid) {
        return SESSIONS.containsKey(visitorUuid);
    }

    public static boolean togglePeek(ServerPlayer visitor) {
        if (isPeeking(visitor.getUUID())) {
            endPeek(visitor, true);
            return true;
        }
        return startPeek(visitor);
    }

    public static boolean startPeek(ServerPlayer visitor) {
        if (visitor == null || !visitor.isAlive() || !visitor.level().dimension().equals(BodyWorld.DIMENSION)) {
            return false;
        }
        if (SESSIONS.containsKey(visitor.getUUID()) || AscarisNeuralLinkController.isLinked(visitor.getUUID())) {
            return false;
        }
        MinecraftServer server = ((ServerLevel) visitor.level()).getServer();
        BodyRegionData data = BodyRegionData.get(server);
        BodyRegionData.Visit visit = data.visit(visitor.getUUID());
        if (visit == null || visit.isAscaris() || !data.hasPlayerReproductive(visit.slot())
                || !PlayerBodyReproductive.isInReproductiveRegion(visit.slot(), visitor.getX(), visitor.getZ())) {
            visitor.sendOverlayMessage(Component.literal("§7需要在子宫内停留才能开启「胎内视窗」~"));
            return false;
        }
        ServerPlayer host = server.getPlayerList().getPlayer(visit.host());
        if (host == null || !host.isAlive() || !(host.level() instanceof ServerLevel hostLevel)
                || hostLevel.dimension().equals(BodyWorld.DIMENSION)) {
            visitor.sendOverlayMessage(Component.literal("§7宿主目前不在外界维度，无法连接胎内视窗。"));
            return false;
        }

        PeekSession session = new PeekSession(host.getUUID(), visit.slot(),
                visitor.getX(), visitor.getY(), visitor.getZ(),
                visitor.getYRot(), visitor.getXRot(),
                visitor.gameMode(), hostLevel.getGameTime());
        SESSIONS.put(visitor.getUUID(), session);

        ServerPlayNetworking.send(visitor, new AscarisVisualEventPayload(
                AscarisVisualEventPayload.EVENT_BODY_WARMTH, visitor.getId(), 1, 20));
        visitor.setGameMode(GameType.SPECTATOR);
        visitor.teleportTo(hostLevel, host.getX(), host.getY(), host.getZ(),
                Set.of(), host.getYRot(), host.getXRot(), false);
        visitor.setCamera(host);

        visitor.sendOverlayMessage(Component.literal(
                "§d§l[胎内视窗♡] §f正透过 " + host.getName().getString() + " 的双眼偷看外界！按 [Shift] 或输入 /body peek 返回子宫~"));
        host.sendOverlayMessage(Component.literal(
                "§d你隐约觉得肚子里有一道好奇的视线正隔着你打量外面呢♡"));
        return true;
    }

    public static void endPeek(ServerPlayer visitor, boolean notify) {
        if (visitor == null) return;
        PeekSession session = SESSIONS.remove(visitor.getUUID());
        if (session == null) return;

        MinecraftServer server = ((ServerLevel) visitor.level()).getServer();
        ServerLevel body = server.getLevel(BodyWorld.DIMENSION);
        visitor.setCamera(visitor);
        visitor.setGameMode(session.previousMode());

        if (body != null && visitor.isAlive()) {
            visitor.teleportTo(body, session.bodyX(), session.bodyY(), session.bodyZ(),
                    Set.of(), session.bodyYaw(), session.bodyPitch(), false);
            body.playSound(null, visitor.blockPosition(), JRSounds.BODY_WOMB_HEARTBEAT, SoundSource.AMBIENT, 0.55f, 0.95f);
            ServerPlayNetworking.send(visitor, new AscarisVisualEventPayload(
                    AscarisVisualEventPayload.EVENT_BODY_WARMTH, visitor.getId(), 2, 40));
            if (notify) {
                visitor.sendOverlayMessage(Component.literal("§d视线柔和地收了回来，重新蜷回温暖的子宫腔里~♡"));
            }
        }
    }

    public static void onPlayerDeath(ServerPlayer player) {
        if (player == null) return;
        endPeek(player, false);
        // 若宿主死亡，结束所有正在偷看该宿主的访客
        if (player.level() instanceof ServerLevel sl) {
            MinecraftServer server = sl.getServer();
            for (var entry : Map.copyOf(SESSIONS).entrySet()) {
                if (entry.getValue().hostUuid().equals(player.getUUID())) {
                    ServerPlayer visitor = server.getPlayerList().getPlayer(entry.getKey());
                    if (visitor != null) endPeek(visitor, false);
                }
            }
        }
    }

    private static void tick(MinecraftServer server) {
        if (SESSIONS.isEmpty()) return;
        for (var entry : Map.copyOf(SESSIONS).entrySet()) {
            UUID visitorUuid = entry.getKey();
            PeekSession s = entry.getValue();
            ServerPlayer visitor = server.getPlayerList().getPlayer(visitorUuid);
            if (visitor == null || !visitor.isAlive()) {
                SESSIONS.remove(visitorUuid);
                continue;
            }
            ServerPlayer host = server.getPlayerList().getPlayer(s.hostUuid());
            if (host == null || !host.isAlive() || host.level().dimension().equals(BodyWorld.DIMENSION)) {
                endPeek(visitor, true);
                continue;
            }
            // 玩家按 Shift 脱离旁观相机 -> 自动无缝回到子宫！
            if (visitor.level().getGameTime() - s.startTick() > 8 && visitor.getCamera() == visitor) {
                endPeek(visitor, true);
                continue;
            }
            // 若宿主跨维度，自动跟过去保持连接
            if (visitor.level() != host.level() && host.level() instanceof ServerLevel hostLevel) {
                visitor.teleportTo(hostLevel, host.getX(), host.getY(), host.getZ(),
                        Set.of(), host.getYRot(), host.getXRot(), false);
                visitor.setCamera(host);
            }
            if (visitor.tickCount % 40 == 0) {
                visitor.sendOverlayMessage(Component.literal(
                        "§d[胎内视窗 · " + host.getName().getString() + "] §f生命 "
                                + Math.round(host.getHealth()) + "/" + Math.round(host.getMaxHealth())
                                + " §7| 按 [Shift] 返回子宫"));
            }
        }
    }
}
