package org.cneko.justarod.client.maggot;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.cneko.justarod.client.JRKeyBindings;
import org.cneko.justarod.maggot.MaggotEntity;
import org.cneko.justarod.packet.MaggotActionPayload;
import org.cneko.justarod.packet.MaggotVisualEventPayload;

import java.util.List;

/**
 * 蛆娘第一人称感官入侵客户端状态机：
 * 负责活体血条创口清创、双模式真实 360° 昆虫复眼（后视六边形副眼 / 真 360° 全景）、
 * 复眼专属腐胺气味粒子丝线、反刍黏膜、越界试吃针刺以及满身贴贴尾尖蠕动。
 */
public final class MaggotClientState {

    public static final int EYE_MODE_OFF = 0;
    public static final int EYE_MODE_REAR = 1;
    public static final int EYE_MODE_360 = 2;

    private static final DustParticleOptions ODOR_ROT_DUST = new DustParticleOptions(0x76E064, 0.72f);
    private static final DustParticleOptions ODOR_BLOOD_DUST = new DustParticleOptions(0xE85872, 0.68f);
    private static final DustParticleOptions ODOR_MEAT_DUST = new DustParticleOptions(0xFFA8CC, 0.65f);

    private static int woundTicks = 0;
    private static int woundMaxTicks = 90;
    private static int woundBiteTicks = 0;
    private static boolean woundWild = false;
    private static boolean woundNonSterile = false;
    private static float woundWeight = 0f;

    private static boolean headlessActive = false;
    private static int manualEyeMode = EYE_MODE_OFF;
    private static int headlessStaleTicks = 0;
    private static float headlessWeight = 0f;
    private static int headlessTargetType = MaggotVisualEventPayload.HEADLESS_TARGET_NONE;
    private static int headlessTargetDist = 0;
    private static int headlessThoughtSeed = 0;
    private static int odorTicker = 0;

    private static int regurgitateTicks = 0;
    private static int regurgitateMaxTicks = 70;
    private static boolean regurgitateWild = false;

    private static int tasteBiteTicks = 0;
    private static int tasteBiteMaxTicks = 28;

    private static int clingCount = 0;
    private static int clingWildCount = 0;
    private static int clingStaleTicks = 0;
    private static float clingCornerWeight = 0f;

    private MaggotClientState() {
    }

    public static void init() {
        ClientPlayNetworking.registerGlobalReceiver(MaggotVisualEventPayload.ID, (payload, context) ->
                context.client().execute(() -> accept(payload)));
        ClientTickEvents.END_CLIENT_TICK.register(MaggotClientState::tick);
    }

    private static void accept(MaggotVisualEventPayload p) {
        switch (p.eventType()) {
            case MaggotVisualEventPayload.EVENT_WOUND_DEBRIDE_PULSE -> {
                int dur = Math.max(24, p.param());
                woundMaxTicks = Math.max(woundMaxTicks, dur);
                woundTicks = Math.max(woundTicks, dur);
                int flags = p.value();
                woundWild = (flags & 1) != 0;
                if ((flags & 2) != 0) {
                    woundBiteTicks = 22;
                }
                woundNonSterile = (flags & 4) != 0;
            }
            case MaggotVisualEventPayload.EVENT_HEADLESS_VISION -> {
                int modeParam = p.param();
                if (modeParam == 2) {
                    // /maggot eye：开关模式 1（宽视野 + 左右真实后视六边形副眼）
                    manualEyeMode = (manualEyeMode == EYE_MODE_REAR) ? EYE_MODE_OFF : EYE_MODE_REAR;
                } else if (modeParam == 3) {
                    // /maggot eye 360：开关模式 2（真·360° 四向无缝苍蝇全景）
                    manualEyeMode = (manualEyeMode == EYE_MODE_360) ? EYE_MODE_OFF : EYE_MODE_360;
                } else if (modeParam == 4) {
                    manualEyeMode = EYE_MODE_OFF;
                    headlessActive = false;
                } else if (modeParam <= 0) {
                    headlessActive = false;
                } else {
                    if (!headlessActive) {
                        headlessThoughtSeed++;
                    }
                    headlessActive = true;
                    headlessStaleTicks = 0;
                    int packed = p.value();
                    headlessTargetDist = packed & 0xFF;
                    int nextType = (packed >> 8) & 0xF;
                    if (nextType != headlessTargetType) {
                        headlessTargetType = nextType;
                        headlessThoughtSeed++;
                    }
                }
            }
            case MaggotVisualEventPayload.EVENT_REGURGITATE_SPLASH -> {
                regurgitateMaxTicks = Math.max(30, p.param());
                regurgitateTicks = regurgitateMaxTicks;
                regurgitateWild = (p.value() & 1) != 0;
            }
            case MaggotVisualEventPayload.EVENT_TASTE_BITE -> {
                tasteBiteMaxTicks = Math.max(16, p.param());
                tasteBiteTicks = tasteBiteMaxTicks;
            }
            case MaggotVisualEventPayload.EVENT_SWARM_CLING_SYNC -> {
                clingCount = Math.max(0, p.param());
                clingWildCount = Math.max(0, p.value());
                clingStaleTicks = 0;
            }
            case MaggotVisualEventPayload.EVENT_OPEN_CLING_MENU -> {
                Minecraft mc = Minecraft.getInstance();
                if (mc.player != null) {
                    mc.setScreen(new MaggotClingScreen(p.entityId()));
                }
            }
        }
    }

    public static int countLocalClinging(net.minecraft.world.entity.player.Player player) {
        if (player == null || player.level() == null) return 0;
        return player.level().getEntitiesOfClass(MaggotEntity.class, player.getBoundingBox().inflate(4.5),
                m -> m.isAlive() && m.isClinging() && m.getClingHostId() == player.getId()).size();
    }

    private static void tick(Minecraft mc) {
        if (mc.player == null || mc.level == null) {
            resetAll();
            return;
        }
        // X 键：当身上贴着蛆娘（且未被拆解视角/宠物指令/蛔虫尾缠消费）时，一键温柔放下所有蛆娘
        if (mc.screen == null && countLocalClinging(mc.player) > 0) {
            while (JRKeyBindings.PET_CANCEL_KEY.consumeClick()) {
                if (ClientPlayNetworking.canSend(MaggotActionPayload.ID)) {
                    ClientPlayNetworking.send(new MaggotActionPayload(MaggotActionPayload.ACTION_DETACH_ALL, -1, 0));
                }
            }
        }
        if (woundTicks > 0) {
            woundTicks--;
            woundWeight = Math.min(1.0f, woundWeight + 0.08f);
        } else {
            woundWeight = Math.max(0f, woundWeight - 0.055f);
            if (woundWeight <= 0.001f) {
                woundMaxTicks = 90;
            }
        }
        if (woundBiteTicks > 0) woundBiteTicks--;

        boolean anyEye = headlessActive || manualEyeMode != EYE_MODE_OFF;
        if (anyEye) {
            if (headlessActive) {
                headlessStaleTicks++;
                if (headlessStaleTicks > 90) {
                    headlessActive = false;
                }
            }
            headlessWeight = Math.min(1.0f, headlessWeight + 0.12f);
            if (++odorTicker >= 5) {
                odorTicker = 0;
                spawnCompoundEyeOdorTrails(mc);
            }
        } else {
            headlessWeight = Math.max(0f, headlessWeight - 0.12f);
            odorTicker = 0;
        }

        if (regurgitateTicks > 0) regurgitateTicks--;
        if (tasteBiteTicks > 0) tasteBiteTicks--;

        if (clingCount >= 3) {
            clingStaleTicks++;
            if (clingStaleTicks > 80) {
                clingCount = 0;
                clingWildCount = 0;
            }
            clingCornerWeight = Math.min(1.0f, clingCornerWeight + 0.045f);
        } else {
            clingCornerWeight = Math.max(0f, clingCornerWeight - 0.055f);
        }
    }

    /** 仅对复眼玩家可见的客户端腐胺/血腥气味丝线：让亡灵、残血生物与腐肉在空气里飘出淡淡气味轨迹 */
    private static void spawnCompoundEyeOdorTrails(Minecraft mc) {
        if (mc.level == null || mc.player == null) return;
        Vec3 eyePos = mc.player.getEyePosition();
        List<Entity> nearby = mc.level.getEntities(mc.player, mc.player.getBoundingBox().inflate(18.0),
                e -> e.isAlive() && !(e instanceof MaggotEntity));
        int budget = 0;
        for (Entity e : nearby) {
            if (budget >= 8) break;
            DustParticleOptions dust = null;
            if (e instanceof LivingEntity living) {
                if (living.is(EntityTypeTags.UNDEAD)) {
                    dust = ODOR_ROT_DUST;
                } else if (living.getHealth() <= living.getMaxHealth() * 0.55f) {
                    dust = ODOR_BLOOD_DUST;
                }
            } else if (e instanceof ItemEntity item
                    && (item.getItem().is(Items.ROTTEN_FLESH) || MaggotEntity.isGarbageFood(item.getItem()))) {
                dust = ODOR_MEAT_DUST;
            }
            if (dust == null) continue;
            budget++;
            Vec3 base = e.position().add(0, e.getBbHeight() * 0.72, 0);
            Vec3 towardPlayer = eyePos.subtract(base);
            double dist = Math.max(1.0, towardPlayer.length());
            Vec3 drift = towardPlayer.scale(0.035 / dist);
            var rnd = mc.level.getRandom();
            mc.level.addParticle(dust,
                    base.x + (rnd.nextDouble() - 0.5) * 0.45,
                    base.y + rnd.nextDouble() * 0.35,
                    base.z + (rnd.nextDouble() - 0.5) * 0.45,
                    drift.x, 0.035 + rnd.nextDouble() * 0.02, drift.z);
        }
    }

    public static void resetAll() {
        woundTicks = 0;
        woundBiteTicks = 0;
        woundWeight = 0f;
        headlessActive = false;
        manualEyeMode = EYE_MODE_OFF;
        headlessStaleTicks = 0;
        headlessWeight = 0f;
        headlessTargetType = MaggotVisualEventPayload.HEADLESS_TARGET_NONE;
        headlessTargetDist = 0;
        odorTicker = 0;
        regurgitateTicks = 0;
        tasteBiteTicks = 0;
        clingCount = 0;
        clingWildCount = 0;
        clingStaleTicks = 0;
        clingCornerWeight = 0f;
        MaggotCompoundEyeRenderer.destroyTargets();
    }

    public static boolean hasWoundVisual() { return woundWeight > 0.005f; }
    public static float woundWeight() { return woundWeight; }
    public static float woundBiteProgress() { return woundBiteTicks <= 0 ? 0f : 1.0f - (woundBiteTicks / 22.0f); }
    public static boolean isWoundBiting() { return woundBiteTicks > 0; }
    public static boolean isWoundWild() { return woundWild; }
    public static boolean isWoundNonSterile() { return woundNonSterile; }

    public static boolean hasHeadlessVision() { return headlessWeight > 0.01f; }
    public static float headlessWeight() { return headlessWeight; }
    public static int activeEyeMode() {
        if (manualEyeMode != EYE_MODE_OFF) return manualEyeMode;
        return headlessActive ? EYE_MODE_REAR : EYE_MODE_OFF;
    }
    public static boolean isPanorama360() { return activeEyeMode() == EYE_MODE_360; }
    public static int headlessTargetType() { return headlessTargetType; }
    public static int headlessTargetDist() { return headlessTargetDist; }
    public static int headlessThoughtSeed() { return headlessThoughtSeed; }

    public static float regurgitateIntensity() {
        return regurgitateTicks <= 0 ? 0f : Mth.clamp(regurgitateTicks / (float) Math.max(1, regurgitateMaxTicks), 0f, 1f);
    }
    public static boolean isRegurgitateWild() { return regurgitateWild; }

    public static float tasteBiteIntensity() {
        return tasteBiteTicks <= 0 ? 0f : Mth.clamp(tasteBiteTicks / (float) Math.max(1, tasteBiteMaxTicks), 0f, 1f);
    }

    public static boolean hasClingCornerVisual() { return clingCornerWeight > 0.005f; }
    public static float clingCornerWeight() { return clingCornerWeight; }
    public static int clingCount() { return clingCount; }
    public static int clingWildCount() { return clingWildCount; }

    /** 供 SlimeDigestionBlurMixin 合并调用：温热反刍或创口寄居时的轻微失焦粘膜感 */
    public static float blur() {
        float b = 0f;
        float reg = regurgitateIntensity();
        if (reg > 0.01f) {
            b = Math.max(b, reg * 0.28f);
        }
        if (woundWeight > 0.01f) {
            b = Math.max(b, woundWeight * (woundNonSterile ? 0.16f : 0.09f));
        }
        return b;
    }
}
