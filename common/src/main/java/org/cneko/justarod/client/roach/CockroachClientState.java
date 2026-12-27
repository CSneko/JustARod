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
    private static final Map<BlockPos, BurstAnim> chestBursts = new HashMap<>();

    private CockroachClientState() {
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
        }
    }

    private static void tick(Minecraft client) {
        clientTickCounter++;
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
