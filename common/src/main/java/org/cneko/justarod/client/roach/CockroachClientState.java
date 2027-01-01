package org.cneko.justarod.client.roach;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.AABB;
import org.cneko.justarod.packet.CockroachVisualEventPayload;
import org.cneko.justarod.roach.CockroachEntity;
import org.cneko.justarod.roach.CockroachPoseState;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * 蟑螂娘客户端视觉状态机：管理绯缎跳脸震屏、开箱弹盖回落曲线以及箱缝微开角度覆盖。
 */
public final class CockroachClientState {

    private static final class BurstAnim {
        int ticks;
        final int maxTicks;
        final float peakOpenness;

        BurstAnim(int maxTicks, float peakOpenness) {
            this.ticks = maxTicks;
            this.maxTicks = Math.max(1, maxTicks);
            this.peakOpenness = peakOpenness;
        }
    }

    private static int jumpscareTicks = 0;
    private static int jumpscareMaxTicks = 24;
    private static long clientTickCounter = 0L;
    public record LapPillowState(float ribbonYaw, float ribbonScale) {
    }

    public record CookieLapHostState(float hostYaw, boolean petting) {
    }

    private static float lapPillowFade = 0f;
    private static float prevLapPillowFade = 0f;
    private static boolean localWasLapPillow = false;
    private static int lapIntroLookTicks = 0;
    private static float cookieLapFade = 0f;
    private static float prevCookieLapFade = 0f;
    private static boolean localWasCookieLap = false;
    private static int cookieLapIntroLookTicks = 0;
    private static float yandereIntensity = 0f;
    private static float prevYandereIntensity = 0f;
    private static int yanderePulseTicks = 0;
    private static int yanderePulseMaxTicks = 24;
    private static int yanderePulseEntityId = -1;
    private static int yandereMeltTicks = 0;
    private static int yandereMeltMaxTicks = 28;
    private static boolean yandereLockActive = false;
    private static float yandereLockWeight = 0f;
    private static float prevYandereLockWeight = 0f;
    private static int yandereLockStruggles = 0;
    private static int yandereLockCalms = 0;
    private static final Map<BlockPos, BurstAnim> chestBursts = new HashMap<>();
    private static final Map<Integer, LapPillowState> lapPillowByPlayerId = new HashMap<>();
    private static final Map<Integer, CookieLapHostState> cookieLapHostByPlayerId = new HashMap<>();

    private CockroachClientState() {
    }

    public static void setLapPillow(int playerId, float ribbonYaw, float ribbonScale) {
        lapPillowByPlayerId.put(playerId, new LapPillowState(ribbonYaw, ribbonScale));
    }

    public static void clearLapPillow(int playerId) {
        lapPillowByPlayerId.remove(playerId);
    }

    @Nullable
    public static LapPillowState lapPillowState(int playerId) {
        return lapPillowByPlayerId.get(playerId);
    }

    public static boolean isLapPillow(int playerId) {
        return lapPillowByPlayerId.containsKey(playerId);
    }

    public static void setCookieLapHost(int playerId, float hostYaw, boolean petting) {
        cookieLapHostByPlayerId.put(playerId, new CookieLapHostState(hostYaw, petting));
    }

    public static void clearCookieLapHost(int playerId) {
        cookieLapHostByPlayerId.remove(playerId);
    }

    @Nullable
    public static CookieLapHostState cookieLapHostState(int playerId) {
        return cookieLapHostByPlayerId.get(playerId);
    }

    public static boolean isCookieLapHost(int playerId) {
        return cookieLapHostByPlayerId.containsKey(playerId);
    }

    public static void init() {
        ClientPlayNetworking.registerGlobalReceiver(CockroachVisualEventPayload.ID, (payload, context) ->
                context.client().execute(() -> accept(payload)));
        ClientTickEvents.END_CLIENT_TICK.register(CockroachClientState::tick);
    }

    private static void accept(CockroachVisualEventPayload p) {
        switch (p.eventType()) {
            case CockroachVisualEventPayload.EVENT_WING_JUMPSCARE -> {
                jumpscareMaxTicks = Math.max(12, p.param());
                jumpscareTicks = jumpscareMaxTicks;
            }
            case CockroachVisualEventPayload.EVENT_CHEST_BURST -> {
                BlockPos pos = new BlockPos(p.x(), p.y(), p.z()).immutable();
                int dur = Math.max(10, p.param());
                chestBursts.put(pos, new BurstAnim(dur, 0.85f));
                Minecraft mc = Minecraft.getInstance();
                if (mc.level != null) {
                    BlockState bs = mc.level.getBlockState(pos);
                    if (bs.getBlock() instanceof ChestBlock && bs.hasProperty(ChestBlock.TYPE)
                            && bs.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
                        chestBursts.put(ChestBlock.getConnectedBlockPos(pos, bs).immutable(), new BurstAnim(dur, 0.85f));
                    }
                }
            }
            case CockroachVisualEventPayload.EVENT_CHEST_SHIVER -> {
                BlockPos pos = new BlockPos(p.x(), p.y(), p.z()).immutable();
                int dur = Math.max(6, p.param());
                chestBursts.put(pos, new BurstAnim(dur, 0.22f));
            }
            case CockroachVisualEventPayload.EVENT_YANDERE_PULSE -> {
                yanderePulseMaxTicks = Math.max(10, p.param());
                yanderePulseTicks = yanderePulseMaxTicks;
                yanderePulseEntityId = p.entityId();
            }
            case CockroachVisualEventPayload.EVENT_YANDERE_MELT -> {
                yandereMeltMaxTicks = Math.max(14, p.param());
                yandereMeltTicks = yandereMeltMaxTicks;
                yanderePulseTicks = 0;
            }
        }
    }

    private static void tick(Minecraft client) {
        clientTickCounter++;
        prevLapPillowFade = lapPillowFade;
        boolean localLap = client.player != null
                && client.player.getVehicle() instanceof CockroachEntity r
                && r.isLapPillowActive();
        if (localLap && !localWasLapPillow) {
            lapIntroLookTicks = 12;
        }
        localWasLapPillow = localLap;
        if (lapIntroLookTicks > 0) {
            lapIntroLookTicks--;
        }
        if (localLap) {
            lapPillowFade = Math.min(1.0f, lapPillowFade + 0.08f);
        } else {
            lapPillowFade = Math.max(0.0f, lapPillowFade - 0.12f);
        }
        prevCookieLapFade = cookieLapFade;
        boolean localCookieLap = client.player != null
                && client.player.getVehicle() instanceof CockroachEntity r
                && r.isRestingOnOwnerLap();
        if (localCookieLap && !localWasCookieLap) {
            cookieLapIntroLookTicks = 12;
        }
        localWasCookieLap = localCookieLap;
        if (cookieLapIntroLookTicks > 0) {
            cookieLapIntroLookTicks--;
        }
        if (localCookieLap) {
            cookieLapFade = Math.min(1.0f, cookieLapFade + 0.08f);
        } else {
            cookieLapFade = Math.max(0.0f, cookieLapFade - 0.12f);
        }
        prevYandereIntensity = yandereIntensity;
        if (yanderePulseTicks > 0) {
            yanderePulseTicks--;
            if (yanderePulseTicks == 0) {
                yanderePulseEntityId = -1;
            }
        }
        if (yandereMeltTicks > 0) {
            yandereMeltTicks--;
        }
        float targetYandere = 0f;
        boolean locking = false;
        int struggles = 0;
        int calms = 0;
        if (client.player != null && client.level != null) {
            List<CockroachEntity> nearby = client.level.getEntitiesOfClass(CockroachEntity.class,
                    client.player.getBoundingBox().inflate(14.0),
                    e -> e.isAlive() && e.isTame() && e.isOwnedBy(client.player));
            for (CockroachEntity r : nearby) {
                if (r.isYandereLocking(client.player)) {
                    locking = true;
                    struggles = r.getYandereLockStruggles();
                    calms = r.getYandereLockCalms();
                    targetYandere = 1.0f;
                    break;
                }
                if (r.isBehindStaring() || (r.isCuddlingBed() && r.isBedYandereStaring())) {
                    targetYandere = Math.max(targetYandere, 0.85f);
                }
                int skyStage = r.getYandereSkyDropStage();
                if (skyStage == CockroachEntity.SKY_DROP_ASCENDING || skyStage == CockroachEntity.SKY_DROP_DROPPED) {
                    targetYandere = Math.max(targetYandere, 0.95f);
                }
                int j = r.getJealousy();
                if (j >= 35) {
                    float d = (float) Math.sqrt(r.distanceToSqr(client.player));
                    float distW = Mth.clamp((14.0f - d) / 10.0f, 0.2f, 1.0f);
                    float jW = Mth.clamp((j - 30.0f) / 70.0f, 0.18f, 1.0f);
                    targetYandere = Math.max(targetYandere, distW * jW * 0.90f);
                }
            }
        }
        prevYandereLockWeight = yandereLockWeight;
        yandereLockActive = locking;
        yandereLockStruggles = struggles;
        yandereLockCalms = calms;
        if (locking) {
            yandereLockWeight = Math.min(1.0f, yandereLockWeight + 0.14f);
        } else {
            yandereLockWeight = Math.max(0.0f, yandereLockWeight - 0.08f);
        }
        if (targetYandere > yandereIntensity) {
            yandereIntensity = Math.min(targetYandere, yandereIntensity + 0.08f);
        } else {
            yandereIntensity = Math.max(targetYandere, yandereIntensity - 0.05f);
        }
        if (jumpscareTicks > 0) {
            jumpscareTicks--;
        }
        if (!chestBursts.isEmpty()) {
            Iterator<Map.Entry<BlockPos, BurstAnim>> it = chestBursts.entrySet().iterator();
            while (it.hasNext()) {
                BurstAnim anim = it.next().getValue();
                anim.ticks--;
                if (anim.ticks <= 0) {
                    it.remove();
                }
            }
        }
    }

    public static float jumpscareIntensity(float partialTick) {
        if (jumpscareTicks <= 0) {
            return 0f;
        }
        float remaining = Math.max(0f, jumpscareTicks - partialTick);
        return Mth.clamp(remaining / Math.max(1f, jumpscareMaxTicks), 0f, 1f);
    }

    public static float lapPillowFade(float partialTick) {
        return Mth.lerp(partialTick, prevLapPillowFade, lapPillowFade);
    }

    public static boolean isLapIntroActive() {
        return lapIntroLookTicks > 0;
    }

    public static float cookieLapFade(float partialTick) {
        return Mth.lerp(partialTick, prevCookieLapFade, cookieLapFade);
    }

    public static boolean isCookieLapIntroActive() {
        return cookieLapIntroLookTicks > 0;
    }

    public static float yandereIntensity(float partialTick) {
        return Mth.lerp(partialTick, prevYandereIntensity, yandereIntensity);
    }

    public static float yanderePulse(float partialTick) {
        if (yanderePulseTicks <= 0) {
            return 0f;
        }
        return Mth.clamp(Math.max(0f, yanderePulseTicks - partialTick) / Math.max(1f, yanderePulseMaxTicks), 0f, 1f);
    }

    public static float yandereMelt(float partialTick) {
        if (yandereMeltTicks <= 0) {
            return 0f;
        }
        return Mth.clamp(Math.max(0f, yandereMeltTicks - partialTick) / Math.max(1f, yandereMeltMaxTicks), 0f, 1f);
    }

    public static boolean isYandereLockActive() {
        return yandereLockActive;
    }

    public static int yanderePulseEntityId() {
        return yanderePulseEntityId;
    }

    public static float yandereLockWeight(float partialTick) {
        return Mth.lerp(partialTick, prevYandereLockWeight, yandereLockWeight);
    }

    public static int yandereLockStruggles() {
        return yandereLockStruggles;
    }

    public static int yandereLockCalms() {
        return yandereLockCalms;
    }

    /**
     * 计算指定箱子此帧的盖子微开覆盖值；返回 {@code <= 0f} 表示不覆盖原版开合。
     */
    public static float getChestLidOpennessOverride(@Nullable Level level, BlockPos pos, float partialTick) {
        if (level == null) {
            return 0f;
        }
        float openness = 0f;
        BurstAnim burst = chestBursts.get(pos);
        if (burst != null) {
            float progress = 1.0f - Mth.clamp((burst.ticks - partialTick) / burst.maxTicks, 0f, 1f);
            // 前 18% 快速弹起，之后平滑带弹性回落
            float curve;
            if (progress < 0.18f) {
                curve = progress / 0.18f;
            } else {
                float decay = 1.0f - (progress - 0.18f) / 0.82f;
                curve = decay * decay;
            }
            openness = Math.max(openness, burst.peakOpenness * curve);
        }

        // 查询本箱子格是否藏有蟑螂娘
        List<CockroachEntity> residents = level.getEntitiesOfClass(CockroachEntity.class,
                new AABB(pos).inflate(0.6),
                e -> e.isAlive() && e.isInChest() && pos.equals(e.getChestPos()));
        if (!residents.isEmpty()) {
            boolean peeking = residents.stream().anyMatch(e -> e.getPoseState() == CockroachPoseState.CHEST_PEEK || e.getPeekTicks() > 0);
            if (peeking) {
                openness = Math.max(openness, 0.36f);
            } else {
                float t = clientTickCounter + partialTick;
                // 缝隙刚好露触角，带极轻呼吸/啃食抖动
                float jitter = Math.max(0f, Mth.sin(t * 0.21f + pos.hashCode() * 0.37f)) * 0.018f;
                openness = Math.max(openness, 0.085f + jitter);
            }
        }
        return openness;
    }
}
