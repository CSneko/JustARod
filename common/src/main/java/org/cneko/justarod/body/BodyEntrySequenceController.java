package org.cneko.justarod.body;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.phys.Vec3;
import org.cneko.justarod.config.JRConfig;
import org.cneko.justarod.entity.Pregnant;
import org.cneko.justarod.packet.AscarisVisualEventPayload;
import org.cneko.justarod.scale.CuteScaleController;
import org.cneko.justarod.sound.JRSounds;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 玩家主世界 3D「慢节奏进入动画演出」总控制器（带宿主真实双臂/第一人称手部动作同步）：
 * - 被抓进去（MODE_GRAB_IN，104 tick ≈ 5.2s）：
 *   1) 伸手把缩小的小人抓起举到胸前/眼前半空中轻轻晃动；
 *   2) 微微低头、双手捧着缓缓下放对准入口交界；
 *   3) 在交界处以 3 段缓慢轻柔的顿挫节奏一点点往里塞入（每次微顿伴随湿润挤压声与镜头轻颤）；
 *   4) 完全没入后收手轻扶小腹，无缝切入粉润紧致的弹性产道并触发初始夹紧。
 * - 主动钻入（MODE_CRAWL_IN，84 tick ≈ 4.2s）：
 *   1) 俯身缩身贴近坐姿/站姿膝间交界，宿主双臂轻扶；
 *   2) 交界处缓慢 3 段轻柔挤入；
 *   3) 完全滑入弹性产道。
 */
public final class BodyEntrySequenceController {
    public static final int MODE_CRAWL_IN = 0;
    public static final int MODE_GRAB_IN = 1;

    private static final int CRAWL_TICKS = 84;
    private static final int GRAB_TICKS = 104;

    private static final DustParticleOptions WARM_PEACH = new DustParticleOptions(0xFFD2B0, 0.95f);
    private static final DustParticleOptions SAKURA_PINK = new DustParticleOptions(0xFF9AC2, 1.0f);

    /** 双端共享的 3D 进入轨迹采样点（服务端与客户端完全同源公式，杜绝抖动与偏移）。 */
    public record TrajectoryPoint(Vec3 pos, float scale, float progress) { }

    /**
     * 计算进入动画中访客的精确脚部位置与体型缩放：
     * - 全程保持正常站立姿态（不再强切 Pose.SWIMMING 导致眼高狂降与双端抢姿态）；
     * - 按宿主实际眼高（hostEyeHeight）将访客的躯干中心对齐到「高举掌心」与「骨盆交界」；
     * - 被抓到空中时访客双眼刚好与宿主平视/略高于掌心，绝不再偏低卡在下面。
     */
    public static TrajectoryPoint computeTrajectory(Vec3 hostPos, float hostEyeHeight, float hostYaw,
                                                    boolean hostSeated, boolean hostPassenger,
                                                    Vec3 startPos, int mode, float progress) {
        progress = Mth.clamp(progress, 0f, 1f);
        float eyeH = Math.max(0.6f, hostEyeHeight);
        float scaleFactor = Mth.clamp(eyeH / 1.62f, 0.45f, 2.5f);
        Vec3 hostForward = Vec3.directionFromRotation(0f, hostYaw).normalize();

        // 目标躯干中心高度（相对于 hostPos.y）
        double airTorsoY = hostSeated
                ? (hostPassenger ? eyeH * 0.84 : eyeH * 0.92)
                : eyeH * 0.90;
        double entryTorsoY = hostSeated
                ? (hostPassenger ? eyeH * 0.46 : eyeH * 0.52)
                : eyeH * 0.50;

        float scale;
        Vec3 targetTorsoPos;
        double startTorsoY = startPos.y + 0.92;
        Vec3 startTorso = new Vec3(startPos.x, startTorsoY, startPos.z);
        Vec3 airHold = hostPos.add(hostForward.scale(0.60 * scaleFactor)).add(0, airTorsoY, 0);
        Vec3 thresholdPos = hostPos.add(hostForward.scale(0.44 * scaleFactor)).add(0, entryTorsoY + 0.03 * scaleFactor, 0);
        Vec3 halfInsidePos = hostPos.add(hostForward.scale(0.16 * scaleFactor)).add(0, entryTorsoY, 0);
        Vec3 coreTarget = hostPos.add(hostForward.scale(0.02 * scaleFactor)).add(0, entryTorsoY, 0);

        if (mode == MODE_GRAB_IN) {
            if (progress < 0.22f) {
                // 阶段 1：缩小并被双手稳稳举到半空掌心间
                float t = smooth(progress / 0.22f);
                targetTorsoPos = startTorso.lerp(airHold, t).add(0, Math.sin(t * Math.PI) * 0.12 * scaleFactor, 0);
                scale = Mth.lerp(t, 1.0f, 0.38f);
            } else if (progress < 0.43f) {
                // 阶段 2：在半空轻柔停留片刻，再随宿主双手缓缓降到入口交界处
                float t = smooth((progress - 0.22f) / 0.21f);
                double hover = Math.sin(t * Math.PI) * 0.04 * scaleFactor;
                targetTorsoPos = airHold.lerp(thresholdPos, t).add(0, hover, 0);
                scale = 0.38f;
            } else if (progress < 0.85f) {
                // 阶段 3：交界处缓慢 3 次顿挫式往里塞入（慢而有紧致阻力感）
                float rawT = (progress - 0.43f) / 0.42f;
                float tuckT = Mth.clamp(rawT - 0.055f * (float) Math.sin(rawT * Math.PI * 6.0), 0f, 1f);
                targetTorsoPos = thresholdPos.lerp(halfInsidePos, tuckT);
                scale = Mth.lerp(tuckT, 0.38f, 0.31f);
            } else {
                // 阶段 4：完全没入中心，双手轻柔贴腹
                float t = smooth((progress - 0.85f) / 0.15f);
                targetTorsoPos = halfInsidePos.lerp(coreTarget, t);
                scale = Mth.lerp(t, 0.31f, 0.29f);
            }
        } else {
            // 主动钻入：阶段 1 缩身到交界 -> 阶段 2 交界处缓慢 3 段挤入 -> 阶段 3 完全没入
            if (progress < 0.28f) {
                float t = smooth(progress / 0.28f);
                targetTorsoPos = startTorso.lerp(thresholdPos, t);
                scale = Mth.lerp(t, 1.0f, 0.38f);
            } else if (progress < 0.86f) {
                float rawT = (progress - 0.28f) / 0.58f;
                float tuckT = Mth.clamp(rawT - 0.055f * (float) Math.sin(rawT * Math.PI * 6.0), 0f, 1f);
                targetTorsoPos = thresholdPos.lerp(halfInsidePos, tuckT);
                scale = Mth.lerp(tuckT, 0.38f, 0.32f);
            } else {
                float t = smooth((progress - 0.86f) / 0.14f);
                targetTorsoPos = halfInsidePos.lerp(coreTarget, t);
                scale = Mth.lerp(t, 0.32f, 0.30f);
            }
        }

        // 由躯干中心换算回访客脚部坐标（站姿躯干中心约在脚底上方 0.92 * scale）
        double visitorMidH = 0.92 * scale;
        Vec3 feetPos = new Vec3(targetTorsoPos.x, targetTorsoPos.y - visitorMidH, targetTorsoPos.z);
        return new TrajectoryPoint(feetPos, scale, progress);
    }

    private static final Map<UUID, Sequence> ACTIVE = new ConcurrentHashMap<>();

    private static final class Sequence {
        final UUID visitorUuid;
        final int visitorEntityId;
        final UUID hostUuid;
        final int hostEntityId;
        final int mode;
        final int duration;
        final boolean hostSeated;
        final Vec3 startPos;
        int tick;

        Sequence(UUID visitorUuid, int visitorEntityId, UUID hostUuid, int hostEntityId, int mode, int duration, boolean hostSeated, Vec3 startPos) {
            this.visitorUuid = visitorUuid;
            this.visitorEntityId = visitorEntityId;
            this.hostUuid = hostUuid;
            this.hostEntityId = hostEntityId;
            this.mode = mode;
            this.duration = duration;
            this.hostSeated = hostSeated;
            this.startPos = startPos;
        }
    }

    private BodyEntrySequenceController() { }

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(BodyEntrySequenceController::tick);
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                cancelForPlayer(server, handler.player.getUUID()));
    }

    public static boolean isInSequence(UUID playerUuid) {
        if (ACTIVE.containsKey(playerUuid)) return true;
        for (Sequence s : ACTIVE.values()) {
            if (s.hostUuid.equals(playerUuid)) return true;
        }
        return false;
    }

    public static boolean isHostSeated(ServerPlayer host) {
        return host.isPassenger() || host.isShiftKeyDown() || host.getPose() == Pose.CROUCHING;
    }

    /** 访客主动触发「慢节奏钻入」3D 动画（支持坐姿与站姿）。 */
    public static boolean startCrawlIn(ServerPlayer visitor, ServerPlayer host) {
        return startSequence(visitor, host, MODE_CRAWL_IN);
    }

    /** 宿主主动触发「抓到半空 → 交界慢慢塞入」3D 手部演出动画。 */
    public static boolean startGrabIn(ServerPlayer host, ServerPlayer target) {
        return startSequence(target, host, MODE_GRAB_IN);
    }

    private static boolean startSequence(ServerPlayer visitor, ServerPlayer host, int mode) {
        if (!JRConfig.isInsideBodyEnabled()) {
            visitor.sendSystemMessage(Component.translatable("body.disabled"));
            return false;
        }
        if (host == null || visitor == null || host == visitor || !host.isAlive() || !visitor.isAlive()
                || visitor.level() != host.level() || visitor.level().dimension().equals(BodyWorld.DIMENSION)
                || visitor.distanceToSqr(host) > 25) {
            (mode == MODE_GRAB_IN ? host : visitor).sendSystemMessage(Component.translatable("body.unavailable"));
            return false;
        }
        if (isInSequence(visitor.getUUID()) || isInSequence(host.getUUID())) {
            return false;
        }
        MinecraftServer server = ((ServerLevel) visitor.level()).getServer();
        BodyRegionData data = BodyRegionData.get(server);
        if (data.visit(visitor.getUUID()) != null) {
            (mode == MODE_GRAB_IN ? host : visitor).sendSystemMessage(Component.translatable("body.unavailable"));
            return false;
        }

        Pregnant hostP = (Pregnant) (Object) host;
        if (!hostP.isFemale()) {
            (mode == MODE_GRAB_IN ? host : visitor).sendSystemMessage(Component.translatable("body.unavailable"));
            return false;
        }
        if (hostP.isImperforateHymen()) {
            (mode == MODE_GRAB_IN ? host : visitor).sendSystemMessage(Component.translatable("body.player.imperforate_hymen"));
            return false;
        }

        if (visitor.isPassenger()) {
            visitor.stopRiding();
        }
        boolean seated = isHostSeated(host);
        int dur = (mode == MODE_GRAB_IN) ? GRAB_TICKS : CRAWL_TICKS;
        ACTIVE.put(visitor.getUUID(), new Sequence(visitor.getUUID(), visitor.getId(), host.getUUID(), host.getId(), mode, dur, seated, visitor.position()));
        visitor.setNoGravity(true);

        ServerLevel level = (ServerLevel) visitor.level();
        broadcastArmSync(level, host.getId(), mode, dur, seated);
        sendVisitorSync(visitor, visitor.getId(), host.getId(), mode, dur, seated);
        ServerPlayNetworking.send(visitor, new AscarisVisualEventPayload(
                AscarisVisualEventPayload.EVENT_BODY_WARMTH, visitor.getId(), 1, 20));

        if (mode == MODE_GRAB_IN) {
            level.playSound(null, host.blockPosition(), JRSounds.BODY_WOMB_HEARTBEAT, SoundSource.PLAYERS, 0.72f, 1.05f);
            level.sendParticles(SAKURA_PINK, visitor.getX(), visitor.getY() + 0.9, visitor.getZ(),
                    16, 0.4, 0.4, 0.4, 0.04);
            visitor.sendSystemMessage(Component.literal(seated
                    ? "§d§l[被抓起来啦♡] §f坐着的 " + host.getName().getString() + " 伸出双手把缩小的你轻轻捧到了半空中……"
                    : "§d§l[被抓起来啦♡] §f" + host.getName().getString() + " 伸出双手把缩小的你轻轻抓到了半空中……"));
            host.sendSystemMessage(Component.literal(
                    "§d§l[捧起小人♡] §f你伸手把缩小的 §f" + visitor.getName().getString() + " §f轻轻抓到半空，准备慢慢收进体内……"));
        } else {
            level.playSound(null, host.blockPosition(), JRSounds.BODY_CERVIX_DILATE, SoundSource.PLAYERS, 0.60f, 1.02f);
            level.sendParticles(WARM_PEACH, visitor.getX(), visitor.getY() + 0.7, visitor.getZ(),
                    12, 0.35, 0.3, 0.35, 0.03);
            visitor.sendOverlayMessage(Component.literal(seated
                    ? "§d你俯下身缩成小小一团，贴近坐着的 §f" + host.getName().getString() + " §d暖呼呼的膝间交界……♡"
                    : "§d你轻轻缩身贴近 §f" + host.getName().getString() + " §d，慢慢抵在温热的入口交界处……♡"));
            host.sendOverlayMessage(Component.literal(
                    "§d你低头扶住正一点点缩身贴上来的 §f" + visitor.getName().getString() + " §d……♡"));
        }
        return true;
    }

    public static void cancelForPlayer(MinecraftServer server, UUID playerUuid) {
        for (var entry : Map.copyOf(ACTIVE).entrySet()) {
            Sequence s = entry.getValue();
            if (s.visitorUuid.equals(playerUuid) || s.hostUuid.equals(playerUuid)) {
                ACTIVE.remove(entry.getKey());
                ServerPlayer v = server.getPlayerList().getPlayer(s.visitorUuid);
                if (v != null) {
                    cleanupVisitorVisuals(v, true);
                    sendVisitorSync(v, s.visitorEntityId, -1, 0, 0, false);
                    if (v.level() instanceof ServerLevel sl) {
                        broadcastArmSync(sl, s.hostEntityId, -1, 0, false);
                    }
                }
                ServerPlayer h = server.getPlayerList().getPlayer(s.hostUuid);
                if (h != null && h.level() instanceof ServerLevel hl) {
                    broadcastArmSync(hl, s.hostEntityId, -1, 0, false);
                }
            }
        }
    }

    private static void broadcastArmSync(ServerLevel level, int hostEntityId, int mode, int duration, boolean seated) {
        int packed = (duration & 0xFFF) | ((seated ? 1 : 0) << 12);
        AscarisVisualEventPayload pkt = new AscarisVisualEventPayload(
                AscarisVisualEventPayload.EVENT_ENTRY_ANIM_SYNC, hostEntityId, mode, packed);
        for (ServerPlayer viewer : level.players()) {
            ServerPlayNetworking.send(viewer, pkt);
        }
    }

    private static void sendVisitorSync(ServerPlayer visitor, int visitorEntityId, int hostEntityId,
                                        int mode, int duration, boolean seated) {
        int packed = (duration & 0xFFF) | ((mode & 0x3) << 12) | ((seated ? 1 : 0) << 14);
        ServerPlayNetworking.send(visitor, new AscarisVisualEventPayload(
                AscarisVisualEventPayload.EVENT_ENTRY_VISITOR_SYNC, visitorEntityId, hostEntityId, packed));
    }

    private static void cleanupVisitorVisuals(ServerPlayer visitor, boolean clearWarmth) {
        visitor.setNoGravity(false);
        visitor.setDeltaMovement(Vec3.ZERO);
        visitor.fallDistance = 0f;
        CuteScaleController.clearSequenceScale(visitor);
        if (clearWarmth) {
            ServerPlayNetworking.send(visitor, new AscarisVisualEventPayload(
                    AscarisVisualEventPayload.EVENT_BODY_WARMTH, visitor.getId(), 0, 0));
        }
    }

    private static void tick(MinecraftServer server) {
        if (ACTIVE.isEmpty()) return;
        for (var entry : Map.copyOf(ACTIVE).entrySet()) {
            Sequence s = entry.getValue();
            ServerPlayer visitor = server.getPlayerList().getPlayer(s.visitorUuid);
            ServerPlayer host = server.getPlayerList().getPlayer(s.hostUuid);
            if (visitor == null || host == null || !visitor.isAlive() || !host.isAlive()
                    || visitor.level() != host.level()
                    || visitor.level().dimension().equals(BodyWorld.DIMENSION)
                    || visitor.distanceToSqr(host) > 100) {
                ACTIVE.remove(entry.getKey());
                if (visitor != null) {
                    cleanupVisitorVisuals(visitor, true);
                    sendVisitorSync(visitor, s.visitorEntityId, -1, 0, 0, false);
                }
                if (host != null && host.level() instanceof ServerLevel hl) {
                    broadcastArmSync(hl, s.hostEntityId, -1, 0, false);
                }
                continue;
            }

            ServerLevel level = (ServerLevel) host.level();
            s.tick++;
            float progress = Mth.clamp((float) s.tick / s.duration, 0f, 1f);

            TrajectoryPoint point = computeTrajectory(
                    host.position(), host.getEyeHeight(), host.getYRot(),
                    s.hostSeated, host.isPassenger(), s.startPos, s.mode, progress);
            Vec3 targetPos = point.pos();
            Vec3 coreTarget = host.position().add(0, host.getEyeHeight() * (s.hostSeated ? 0.48 : 0.50), 0);

            CuteScaleController.setSequenceScale(visitor, point.scale());
            visitor.setDeltaMovement(Vec3.ZERO);
            visitor.fallDistance = 0f;
            // 客户端已按完全同源公式每帧丝滑插值，服务端不再每 tick 发 teleportTo 强行拉扯镜头！
            // 仅在极端延迟漂移超过 1.35 格时才发一次保留玩家视角的纠偏同步。
            if (visitor.position().distanceToSqr(targetPos) > 1.35 * 1.35) {
                visitor.teleportTo(level, targetPos.x, targetPos.y, targetPos.z, Relative.ROTATION, 0f, 0f, false);
            } else {
                visitor.setPos(targetPos.x, targetPos.y, targetPos.z);
            }

            // 分阶段音画与交界顿挫反馈
            if (s.tick % 4 == 0) {
                level.sendParticles(SAKURA_PINK, targetPos.x, targetPos.y + 0.32 * point.scale(), targetPos.z,
                        6, 0.22, 0.16, 0.22, 0.02);
                if (progress >= 0.40f) {
                    level.sendParticles(WARM_PEACH, coreTarget.x, coreTarget.y, coreTarget.z,
                            5, 0.20, 0.16, 0.20, 0.015);
                }
            }

            if (s.mode == MODE_GRAB_IN) {
                if (s.tick == 24) {
                    visitor.sendOverlayMessage(Component.literal(
                            "§d被捧在半空微微晃了一下……" + host.getName().getString() + " 低头笑着把你缓缓往下放去♡"));
                } else if (s.tick == 46) {
                    playThresholdPulse(level, visitor, host, 0.90f, 1, 45);
                    visitor.sendOverlayMessage(Component.literal(
                            "§d抵在温热紧致的交界处了……双手正轻轻按着你一点点往里塞……♡"));
                    host.sendOverlayMessage(Component.literal(
                            "§d你轻轻按着交界处的 §f" + visitor.getName().getString() + " §d，一点一点慢慢往里塞进去……♡"));
                } else if (s.tick == 64 || s.tick == 80) {
                    playThresholdPulse(level, visitor, host, s.tick == 64 ? 0.96f : 1.04f, 2, s.tick == 64 ? 65 : 85);
                    if (s.tick == 80) {
                        visitor.sendOverlayMessage(Component.literal(
                                "§d柔软的入口被缓缓撑开，大半个身子都温热地没进去了……♡"));
                    }
                }
            } else {
                if (s.tick == 26 || s.tick == 46 || s.tick == 64) {
                    int warmthVal = s.tick == 26 ? 40 : (s.tick == 46 ? 65 : 85);
                    playThresholdPulse(level, visitor, host, 0.92f + (s.tick - 26) * 0.003f, s.tick >= 46 ? 2 : 1, warmthVal);
                    if (s.tick == 26) {
                        visitor.sendOverlayMessage(Component.literal("§d在温热紧致的交界处轻轻发力，一点点往里挤进去……♡"));
                    } else if (s.tick == 64) {
                        visitor.sendOverlayMessage(Component.literal("§d紧致的入口顺从地张开，马上就彻底钻进去了……♡"));
                    }
                }
            }

            if (s.tick >= s.duration) {
                ACTIVE.remove(entry.getKey());
                broadcastArmSync(level, s.hostEntityId, -1, 0, false);
                sendVisitorSync(visitor, s.visitorEntityId, -1, 0, 0, false);
                cleanupVisitorVisuals(visitor, false);
                BodyWorld.requestEnter(visitor, host, BodyWorld.VAGINA, entered -> {
                    if (entered && s.mode == MODE_GRAB_IN) {
                        Long slot = BodyRegionData.get(server).currentRegion(host.getUUID());
                        if (slot != null) {
                            PlayerBodyUterusTick.applyInitialGrabClench(slot, host);
                        }
                        visitor.sendOverlayMessage(Component.literal(
                                "§d被 " + host.getName().getString() + " 慢慢塞进了体内，四周粉润的软壁立刻温柔地夹紧了你~♡"));
                    } else if (!entered) {
                        ServerPlayNetworking.send(visitor, new AscarisVisualEventPayload(
                                AscarisVisualEventPayload.EVENT_BODY_WARMTH, visitor.getId(), 0, 0));
                    }
                });
            }
        }
    }

    private static void playThresholdPulse(ServerLevel level, ServerPlayer visitor, ServerPlayer host,
                                           float pitch, int warmthMode, int warmthVal) {
        level.playSound(null, host.blockPosition(), JRSounds.BODY_CERVIX_DILATE, SoundSource.PLAYERS, 0.72f, pitch);
        level.playSound(null, host.blockPosition(), JRSounds.BODY_WOMB_HEARTBEAT, SoundSource.PLAYERS, 0.45f, 0.95f);
        level.sendParticles(ParticleTypes.HEART, host.getX(), host.getY() + 0.9, host.getZ(),
                5, 0.32, 0.25, 0.32, 0.02);
        ServerPlayNetworking.send(visitor, new AscarisVisualEventPayload(
                AscarisVisualEventPayload.EVENT_BODY_WARMTH, visitor.getId(), warmthMode, warmthVal));
    }

    private static float smooth(float t) {
        t = Mth.clamp(t, 0f, 1f);
        return t * t * (3f - 2f * t);
    }
}

