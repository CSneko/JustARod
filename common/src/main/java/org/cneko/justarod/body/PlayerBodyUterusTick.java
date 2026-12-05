package org.cneko.justarod.body;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import org.cneko.justarod.block.JRBlocks;
import org.cneko.justarod.block.body.CervixBlock;
import org.cneko.justarod.block.body.DigestiveFluid;
import org.cneko.justarod.effect.JREffects;
import org.cneko.justarod.entity.Pregnant;
import org.cneko.justarod.entity.Sexual;
import org.cneko.justarod.packet.AscarisVisualEventPayload;
import org.cneko.justarod.scale.CuteScaleController;
import org.cneko.justarod.sound.JRSounds;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 玩家体内生殖道与子宫的实时生理反应、动态体液分泌、敏感区交互、ASMR 声景与 Unbirth 互动引擎：
 * - 实时追踪敏感兴奋度 (0..100%)、湿润分泌度 (0..100%)、腺口喷涌态、巅峰律动浪潮与余韵期
 * - G 点海绵体、A 点前穹窿、前庭大腺/尿道旁腺、阴道皱襞、子宫颈、子宫内膜、卵巢视窗全员可互动
 * - 阴道地面液体随湿润度实时涨落（干燥 → 湿润 → 全程润泽 → 潮涌滑行），并双向联动宿主 Orgasm / Lubricating / Estrus 状态
 * - 规律宫缩「再分娩」护送退出、孕期多胎羊水光球与母体+胎心双重心跳、输卵管排卵微粒流与纤毛推力
 */
public final class PlayerBodyUterusTick {
    private static final DustParticleOptions WARM_PEACH = new DustParticleOptions(0xFFD2B0, 0.95f);
    private static final DustParticleOptions ROSE_PINK = new DustParticleOptions(0xFF8FB8, 0.9f);
    private static final DustParticleOptions FLUSH_MAGENTA = new DustParticleOptions(0xFF4D94, 1.05f);
    private static final DustParticleOptions CRIMSON_MENSES = new DustParticleOptions(0xB81D3A, 0.95f);
    private static final DustParticleOptions OVARY_GOLD = new DustParticleOptions(0xFFE69A, 0.95f);
    private static final DustParticleOptions PCOS_PEARL = new DustParticleOptions(0xF2E8FF, 0.85f);

    private static final int CERVIX_OPEN_TICKS = 160;
    private static final int CONTRACTION_DURATION_TICKS = 80;
    private static final int SURGE_DURATION_TICKS = 120;
    private static final int AFTERGLOW_DURATION_TICKS = 200;

    private static final Map<Long, CervixState> CERVIX_STATES = new ConcurrentHashMap<>();
    private static final Map<Long, ReproductiveState> REPRO_STATES = new ConcurrentHashMap<>();
    private static final Map<UUID, UnbirthVisitorState> UNBIRTH_STATES = new ConcurrentHashMap<>();
    private static final Map<UUID, RebirthState> REBIRTH_STATES = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> MASSAGE_COOLDOWNS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> SNUGGLE_COOLDOWNS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> BLESS_COOLDOWNS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> SPOT_COOLDOWNS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> WALL_COOLDOWNS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> OVARY_COOLDOWNS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> KICK_COOLDOWNS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> DRY_HINT_COOLDOWNS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> SUBMERGE_BREATH_COOLDOWNS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> VAGINITIS_WARN_COOLDOWNS = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> LAST_WARMTH_MODE = new ConcurrentHashMap<>();

    private static final class CervixState {
        int dilationTouches;
        long openUntilTick;
    }

    static final class ReproductiveState {
        float arousal = 10f;
        float moisture = 28f;
        int surgeTicks;
        int afterglowTicks;
        int glandSprayTicks;
        int ovumTravelTicks;
        int ovumSide = 1;
        int aSpotTouches;
        boolean holdMode;
        boolean initialized;
        int clenchTicks;
        float clenchStrength;
        long nextReflexClenchTick;
        final float[] sliceStretch = new float[PlayerBodyReproductive.ELASTIC_SLICE_COUNT];
    }

    static final class UnbirthVisitorState {
        float regression;
        int announcedStage;
        int holdStruggleCount;
        float lastHostHealth = -1f;
        double lastHostX = Double.NaN;
        double lastHostY = Double.NaN;
        double lastHostZ = Double.NaN;

        int stage() {
            if (regression >= 80f) return 2;
            if (regression >= 35f) return 1;
            return 0;
        }

        String stageLabel() {
            return switch (stage()) {
                case 2 -> "深度回胎";
                case 1 -> "羊膜包裹";
                default -> "初入探索";
            };
        }
    }

    private static final class RebirthState {
        final long slot;
        final UUID hostUuid;
        final boolean fromNaturalBirth;
        int elapsedTicks;
        final List<BlockPos> squeezedWallBlocks = new ArrayList<>();

        RebirthState(long slot, UUID hostUuid, boolean fromNaturalBirth) {
            this.slot = slot;
            this.hostUuid = hostUuid;
            this.fromNaturalBirth = fromNaturalBirth;
        }
    }

    private PlayerBodyUterusTick() { }

    public static void clearSlot(long slot) {
        CERVIX_STATES.remove(slot);
        REPRO_STATES.remove(slot);
    }

    public static void clearVisitor(UUID visitorUuid) {
        clearVisitor(visitorUuid, null);
    }

    public static void clearVisitor(UUID visitorUuid, ServerLevel bodyLevel) {
        RebirthState rb = REBIRTH_STATES.remove(visitorUuid);
        if (rb != null && bodyLevel != null) {
            restoreSqueezedWalls(bodyLevel, rb);
        }
        UNBIRTH_STATES.remove(visitorUuid);
        MASSAGE_COOLDOWNS.remove(visitorUuid);
        SNUGGLE_COOLDOWNS.remove(visitorUuid);
        BLESS_COOLDOWNS.remove(visitorUuid);
        SPOT_COOLDOWNS.remove(visitorUuid);
        WALL_COOLDOWNS.remove(visitorUuid);
        OVARY_COOLDOWNS.remove(visitorUuid);
        KICK_COOLDOWNS.remove(visitorUuid);
        DRY_HINT_COOLDOWNS.remove(visitorUuid);
        SUBMERGE_BREATH_COOLDOWNS.remove(visitorUuid);
        VAGINITIS_WARN_COOLDOWNS.remove(visitorUuid);
        LAST_WARMTH_MODE.remove(visitorUuid);
    }

    public static int getRegressionPercent(UUID visitorUuid) {
        UnbirthVisitorState u = UNBIRTH_STATES.get(visitorUuid);
        return u == null ? 0 : Math.round(u.regression);
    }

    public static int getRegressionStage(UUID visitorUuid) {
        UnbirthVisitorState u = UNBIRTH_STATES.get(visitorUuid);
        return u == null ? 0 : u.stage();
    }

    public static void addRegression(UUID visitorUuid, float delta) {
        UnbirthVisitorState u = UNBIRTH_STATES.computeIfAbsent(visitorUuid, k -> new UnbirthVisitorState());
        u.regression = Mth.clamp(u.regression + delta, 0f, 100f);
    }

    public static boolean isHoldMode(long slot) {
        ReproductiveState st = REPRO_STATES.get(slot);
        return st != null && st.holdMode;
    }

    /** 挽留模式是否当前处于有效锁定态（在巅峰律动浪潮或余韵期内会临时酥软松开！）。 */
    public static boolean isHoldActivelyLocked(long slot) {
        ReproductiveState st = REPRO_STATES.get(slot);
        return st != null && st.holdMode && st.surgeTicks <= 0 && st.afterglowTicks <= 0;
    }

    /** 宿主切换「温柔挽留模式」(/body hold)。 */
    public static boolean toggleHoldMode(ServerLevel bodyLevel, long slot, ServerPlayer host) {
        ReproductiveState st = stateFor(slot, host);
        st.holdMode = !st.holdMode;
        if (st.holdMode && bodyLevel != null) {
            setCervixOpen(bodyLevel, slot, false);
        }
        return st.holdMode;
    }

    /** 被宿主抓进体内落地时赋予一阵 3 秒的温柔初始夹紧与基础润泽。 */
    public static void applyInitialGrabClench(long slot, ServerPlayer host) {
        ReproductiveState st = stateFor(slot, host);
        st.clenchTicks = 64;
        st.clenchStrength = 1.05f;
        st.moisture = Math.max(st.moisture, 45f);
        st.arousal = Math.max(st.arousal, 25f);
    }

    /** 是否正处于宿主本能/主动夹紧期（自然反射夹紧、宿主潜行夹紧或挽留模式）。 */
    public static boolean isClenching(long slot) {
        ReproductiveState st = REPRO_STATES.get(slot);
        return st != null && (st.clenchTicks > 0 || isHoldActivelyLocked(slot));
    }

    /**
     * 出口括约肌渐进挤出检查：不再一按右键就瞬移出去！
     * 依当前湿润度、扩张度、自然夹紧与挽留模式动态决定需要轻顶挤出的次数（2~5 次），
     * 每次轻顶都会把前庭软壁略微撑开一点，同时触发宿主本能回夹反馈（旁观模式直接通过）。
     */
    public static boolean tryStruggleVaginalExit(ServerPlayer visitor, ServerPlayer host, long slot) {
        if (visitor.isSpectator()) {
            return true;
        }
        ReproductiveState st = stateFor(slot, host);
        UnbirthVisitorState u = UNBIRTH_STATES.computeIfAbsent(visitor.getUUID(), k -> new UnbirthVisitorState());
        boolean hostTight = isHoldActivelyLocked(slot) || (host != null && host.isShiftKeyDown()) || st.clenchTicks > 0;
        boolean relaxed = st.surgeTicks > 0 || st.afterglowTicks > 0
                || (st.moisture >= 75f && getLocalStretchPercent(slot, visitor.getZ()) >= 50);

        int requiredPushes = hostTight ? 5 : (relaxed ? 2 : (st.moisture < 35f ? 4 : 3));
        u.holdStruggleCount++;

        // 每次顶开出口都会真实撑开前庭入口几格软壁
        for (int i = 0; i <= 3 && i < st.sliceStretch.length; i++) {
            st.sliceStretch[i] = Mth.clamp(st.sliceStretch[i] + 0.24f, 0f, 1.0f);
        }
        st.arousal = Mth.clamp(st.arousal + 5f, 0f, 100f);

        if (u.holdStruggleCount >= requiredPushes) {
            u.holdStruggleCount = 0;
            visitor.sendOverlayMessage(Component.literal("§d你一点点顶开紧致柔软的出口括约肌，顺滑地钻了出去~♡"));
            return true;
        }

        int remain = requiredPushes - u.holdStruggleCount;
        // 本能回夹：把访客轻轻往里回弹半步并触发短促夹紧
        st.clenchTicks = Math.max(st.clenchTicks, 28);
        st.clenchStrength = Math.max(st.clenchStrength, hostTight ? 1.1f : 0.75f);
        visitor.push(0.0, 0.03, hostTight ? 0.26 : 0.16);
        visitor.hurtMarked = true;
        if (visitor.level() instanceof ServerLevel sl) {
            sl.playSound(null, visitor.blockPosition(), JRSounds.BODY_CERVIX_DILATE, SoundSource.AMBIENT, 0.65f, 0.86f);
            ServerPlayNetworking.send(visitor, new AscarisVisualEventPayload(
                    AscarisVisualEventPayload.EVENT_BELLY_RUMBLE, visitor.getId(), 1, 0));
        }
        if (host != null) {
            host.sendOverlayMessage(Component.literal(
                    "§d感觉出口处正被 §f" + visitor.getName().getString() + " §d一点点往外轻顶着，忍不住微微夹紧了一点……♡"));
        }
        String hint = hostTight
                ? "§d§o「唔……被夹得好紧♡」§7（宿主正夹紧挽留：再用力顶开 §e" + remain + " §7次，或冲上巅峰趁机滑出！）"
                : "§d出口括约肌本能地回夹了一下，通道微微撑开了一点（再轻顶 §e" + remain + " §d次就能滑出~）";
        visitor.sendOverlayMessage(Component.literal(hint));
        return false;
    }

    /** 访客从子宫内完成再分娩回到外界时，按回胎阶段赋予「新生蜕变」临时迷你体型与新生祝福！ */
    public static void applyNewbornRebirthRewards(ServerPlayer visitor, ServerLevel destLevel, int regressionStage) {
        if (regressionStage >= 2) {
            CuteScaleController.applyNewbornScale(visitor, 0.55f, 3600);
            visitor.setHealth(visitor.getMaxHealth());
            clearNegativeEffects(visitor);
            visitor.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 400, 1, false, true, true));
            visitor.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 1200, 0, false, true, true));
            destLevel.sendParticles(OVARY_GOLD, visitor.getX(), visitor.getY() + 0.7, visitor.getZ(),
                    24, 0.5, 0.45, 0.5, 0.04);
            visitor.sendSystemMessage(Component.literal(
                    "§d§l[新生蜕变♡] §f经历深度回胎后重新诞生！你暂时缩成了可爱的迷你新生体型（输入 §e/body grow §f可随时恢复身高），并获得了「新生祝福」~♡"));
        } else if (regressionStage == 1) {
            CuteScaleController.applyNewbornScale(visitor, 0.72f, 2400);
            clearNegativeEffects(visitor);
            visitor.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 300, 0, false, true, true));
            visitor.sendSystemMessage(Component.literal(
                    "§d§l[羊膜新生♡] §f带着羊膜包裹的余韵诞生到外界！你暂时略微缩小了身形（输入 §e/body grow §f可恢复）~♡"));
        }
    }

    /** 宿主使用 /body pat 隔肚抚摸：向子宫内访客降下暖光安抚雨，回复生命并推进回胎！ */
    public static int patHostBelly(ServerLevel bodyLevel, long slot, ServerPlayer host, List<ServerPlayer> visitors) {
        if (visitors.isEmpty()) return 0;
        if (host.level() instanceof ServerLevel hostLevel) {
            hostLevel.sendParticles(WARM_PEACH, host.getX(), host.getY() + 0.9, host.getZ(),
                    16, 0.35, 0.25, 0.35, 0.02);
            hostLevel.sendParticles(ParticleTypes.HEART, host.getX(), host.getY() + 1.0, host.getZ(),
                    5, 0.3, 0.2, 0.3, 0.02);
        }
        StringBuilder names = new StringBuilder();
        for (ServerPlayer v : visitors) {
            UnbirthVisitorState u = UNBIRTH_STATES.computeIfAbsent(v.getUUID(), k -> new UnbirthVisitorState());
            u.regression = Mth.clamp(u.regression + 15f, 0f, 100f);
            v.heal(2.5f);
            v.getFoodData().eat(2, 0.3f);
            bodyLevel.playSound(null, v.blockPosition(), JRSounds.BODY_WOMB_HEARTBEAT, SoundSource.AMBIENT, 0.72f, 0.94f);
            bodyLevel.sendParticles(WARM_PEACH, v.getX(), v.getY() + 1.8, v.getZ(), 18, 0.7, 0.5, 0.7, 0.02);
            bodyLevel.sendParticles(ParticleTypes.HEART, v.getX(), v.getY() + 1.2, v.getZ(), 5, 0.4, 0.3, 0.4, 0.02);
            ServerPlayNetworking.send(v, new AscarisVisualEventPayload(
                    AscarisVisualEventPayload.EVENT_BELLY_RUMBLE, v.getId(), 1, 0));
            v.sendOverlayMessage(Component.literal(
                    "§d§l[隔肚轻抚♡] §f" + host.getName().getString()
                            + " 从外面温柔地摸了摸小腹，暖光透过穹顶洒在你身上（回胎 §d" + Math.round(u.regression) + "%§f）~♡"));
            if (!names.isEmpty()) names.append("、");
            names.append(v.getName().getString()).append("(").append(u.stageLabel()).append(" ").append(Math.round(u.regression)).append("%)");
        }
        host.sendSystemMessage(Component.literal(
                "§d你温柔地抚摸着暖呼呼的小腹，里面的 §f" + names + " §d舒舒服服地蹭了蹭~♡"));
        return visitors.size();
    }

    /** 访客在子宫内使用 /body bless：把体内温暖生命力反向传给外界宿主（回血 + 吸收护盾 + 驱宫寒）。 */
    public static boolean blessHostFromWomb(ServerPlayer visitor, ServerPlayer host, long slot) {
        if (!(visitor.level() instanceof ServerLevel bodyLevel)) return false;
        if (!PlayerBodyReproductive.isInReproductiveRegion(slot, visitor.getX(), visitor.getZ())) {
            visitor.sendOverlayMessage(Component.literal("§7需要在子宫内才能发动「腹中守护」~"));
            return false;
        }
        long now = bodyLevel.getGameTime();
        if (now < BLESS_COOLDOWNS.getOrDefault(visitor.getUUID(), 0L)) {
            visitor.sendOverlayMessage(Component.literal("§7腹中守护共鸣冷却中，稍等片刻再传力吧~"));
            return false;
        }
        if (!visitor.isCreative() && visitor.getFoodData().getFoodLevel() < 4) {
            visitor.sendOverlayMessage(Component.literal("§7你现在有点饿，先依偎恢复一点饱食再传输守护力量吧~"));
            return false;
        }
        BLESS_COOLDOWNS.put(visitor.getUUID(), now + 100L);
        if (!visitor.isCreative()) {
            visitor.getFoodData().setFoodLevel(Math.max(0, visitor.getFoodData().getFoodLevel() - 2));
        }

        host.heal(4.0f);
        host.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 400, 0, false, true, true));
        host.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 120, 0, false, true, true));
        Pregnant p = (Pregnant) (Object) host;
        if (p.getUterineCold() > 0) p.setUterineCold(Math.max(0, p.getUterineCold() - 800));

        bodyLevel.playSound(null, visitor.blockPosition(), JRSounds.BODY_WOMB_HEARTBEAT, SoundSource.AMBIENT, 0.7f, 1.12f);
        bodyLevel.sendParticles(OVARY_GOLD, visitor.getX(), visitor.getY() + 1.0, visitor.getZ(),
                18, 0.5, 0.4, 0.5, 0.03);
        if (host.level() instanceof ServerLevel hostLevel) {
            hostLevel.sendParticles(OVARY_GOLD, host.getX(), host.getY() + 0.9, host.getZ(),
                    18, 0.45, 0.35, 0.45, 0.03);
            hostLevel.sendParticles(ParticleTypes.HEART, host.getX(), host.getY() + 1.2, host.getZ(),
                    6, 0.35, 0.3, 0.35, 0.02);
        }
        visitor.sendOverlayMessage(Component.literal(
                "§6§l[腹中守护♡] §f你把暖流源源不断地传给了外界的 " + host.getName().getString() + "（回血 + 金心护盾）！"));
        host.sendOverlayMessage(Component.literal(
                "§6§l[腹中守护♡] §f子宫里的 §f" + visitor.getName().getString() + " §f为你传来了一股温暖的护佑力量！"));
        return true;
    }

    /** 宿主在外界享用食物时，子宫里的访客同步收到香甜的营养暖流滋养！ */
    public static void onHostAteFood(ServerLevel bodyLevel, long slot, ServerPlayer host, List<ServerPlayer> visitors) {
        for (ServerPlayer v : visitors) {
            v.getFoodData().eat(3, 0.35f);
            v.heal(2.0f);
            addRegression(v.getUUID(), 6f);
            bodyLevel.sendParticles(OVARY_GOLD, v.getX(), v.getY() + 1.1, v.getZ(),
                    12, 0.5, 0.4, 0.5, 0.02);
            bodyLevel.playSound(null, v.blockPosition(), SoundEvents.HONEY_DRINK.value(), SoundSource.AMBIENT, 0.45f, 1.15f);
            v.sendOverlayMessage(Component.literal(
                    "§d外面的 " + host.getName().getString() + " 享用了美食，香甜的营养暖流顺着宫壁涌了进来~♡"));
        }
    }

    static ReproductiveState stateFor(long slot, ServerPlayer host) {
        ReproductiveState st = REPRO_STATES.computeIfAbsent(slot, k -> new ReproductiveState());
        if (!st.initialized && host != null) {
            st.initialized = true;
            Pregnant p = (Pregnant) (Object) host;
            if (host.hasEffect(JREffects.Companion.getLUBRICATING_EFFECT())) {
                st.moisture = 68f;
            } else if (p.hasUterus() && p.getCurrentCycle() == Pregnant.MenstruationCycle.OVULATION) {
                st.moisture = 48f;
            } else if (p.getVaginalAtrophy() > 0) {
                st.moisture = 8f;
            }
            if (host.hasEffect(JREffects.Companion.getESTRUS_EFFECT())) {
                st.arousal = 45f;
                st.moisture = Math.max(st.moisture, 55f);
            }
        }
        return st;
    }

    public static int getArousal(long slot) {
        ReproductiveState st = REPRO_STATES.get(slot);
        return st == null ? 0 : Math.round(st.arousal);
    }

    public static int getMoisture(long slot) {
        ReproductiveState st = REPRO_STATES.get(slot);
        return st == null ? 0 : Math.round(st.moisture);
    }

    public static int getLocalStretchPercent(long slot, double worldZ) {
        ReproductiveState st = REPRO_STATES.get(slot);
        if (st == null) return 0;
        int idx = Mth.clamp((int) Math.floor(worldZ) - BodyRegionData.centerZ(slot) - PlayerBodyReproductive.ELASTIC_MIN_Z,
                0, st.sliceStretch.length - 1);
        return Math.round(st.sliceStretch[idx] * 100f);
    }

    /** 手动撑开/轻抚弹性软壁（空手或末地烛）：直接把周围数格的紧致软壁肉眼可见地撑开扩张！ */
    public static boolean interactElasticWall(ServerPlayer visitor, ServerPlayer host, long slot,
                                              BlockPos pos, ItemStack tool) {
        if (!(visitor.level() instanceof ServerLevel level)) return false;
        if (!PlayerBodyReproductive.isInReproductiveRegion(slot, visitor.getX(), visitor.getZ())) return false;
        if (pos.distToCenterSqr(visitor.position()) > 25) return false;

        long now = level.getGameTime();
        if (now < WALL_COOLDOWNS.getOrDefault(visitor.getUUID(), 0L)) return true;
        WALL_COOLDOWNS.put(visitor.getUUID(), now + 14L);

        ReproductiveState st = stateFor(slot, host);
        boolean boosted = isStimulationTool(tool);
        int localZ = pos.getZ() - BodyRegionData.centerZ(slot);
        float delta = boosted ? 0.65f : 0.38f;
        for (int dz = -2; dz <= 2; dz++) {
            int idx = (localZ + dz) - PlayerBodyReproductive.ELASTIC_MIN_Z;
            if (idx >= 0 && idx < st.sliceStretch.length) {
                float falloff = 1.0f - Math.abs(dz) * 0.25f;
                st.sliceStretch[idx] = Mth.clamp(st.sliceStretch[idx] + delta * falloff, 0f, 1.0f);
            }
        }
        st.arousal = Mth.clamp(st.arousal + (boosted ? 12f : 7f), 0f, 100f);
        st.moisture = Mth.clamp(st.moisture + (boosted ? 14f : 9f), 0f, 100f);
        st.glandSprayTicks = Math.max(st.glandSprayTicks, 70);
        boostHostDesireAndLubrication(host, boosted ? 5 : 3, 220, 0);

        // 立刻刷新弹性壁面，肉眼当场看到软壁向两侧撑开变宽！
        Pregnant p = (Pregnant) (Object) host;
        PlayerBodyReproductive.updateElasticDeformation(level, slot,
                visitor.getX(), visitor.getY(), visitor.getZ(),
                st.sliceStretch, st.moisture, st.arousal, p.isPregnant(), isHoldActivelyLocked(slot),
                st.clenchTicks > 0 ? st.clenchStrength : 0f,
                Double.NaN, 0f, now);
        PlayerBodyReproductive.syncLiveSecretionAndSpots(level, slot, Math.round(st.arousal),
                Math.round(st.moisture), true);

        level.playSound(null, pos, JRSounds.BODY_CERVIX_DILATE, SoundSource.AMBIENT, 0.72f,
                boosted ? 0.88f : 1.02f);
        level.sendParticles(ROSE_PINK, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                10, 0.35, 0.35, 0.35, 0.02);

        int pct = getLocalStretchPercent(slot, pos.getZ());
        visitor.sendOverlayMessage(Component.literal(boosted
                ? "§d[末地烛撑开] §f紧致的软壁被缓缓顶开贴向四周，通道明显变宽了（当前扩张 §e" + pct + "%§f）~♡"
                : "§d你轻轻向两侧撑开柔软紧致的皱襞，通道顺从地舒展开来（当前扩张 §e" + pct + "%§f）~"));
        host.sendOverlayMessage(Component.literal("§d你感觉里面正被一点点温柔撑开，又胀又软……♡"));

        if (st.arousal >= 100f && st.surgeTicks <= 0) {
            triggerClimaxSurge(level, slot, visitor, host, st);
        }
        return true;
    }

    public static boolean isSurging(long slot) {
        ReproductiveState st = REPRO_STATES.get(slot);
        return st != null && st.surgeTicks > 0;
    }

    public static boolean isCervixOpen(ServerLevel level, long slot) {
        BlockPos center = PlayerBodyReproductive.cervixCenter(slot);
        var state = level.getBlockState(center);
        return state.is(JRBlocks.BODY_CERVIX) && state.getValue(CervixBlock.OPEN);
    }

    private static boolean isStimulationTool(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        if (stack.is(Items.END_ROD) || stack.is(Items.FEATHER)) return true;
        String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        return path.contains("rod") || path.contains("lubricat") || path.contains("feather");
    }

    /** 访客触碰敏感区（G 点海绵体隆起 / 前穹窿 A 点 / 子宫底神经丛）。 */
    public static boolean interactSensitiveSpot(ServerPlayer visitor, ServerPlayer host, long slot,
                                                BlockPos pos, ItemStack tool) {
        if (!(visitor.level() instanceof ServerLevel level)) return false;
        if (!PlayerBodyReproductive.isInReproductiveRegion(slot, visitor.getX(), visitor.getZ())) return false;
        if (pos.distToCenterSqr(visitor.position()) > 30) return false;

        long now = level.getGameTime();
        if (now < SPOT_COOLDOWNS.getOrDefault(visitor.getUUID(), 0L)) return true;
        SPOT_COOLDOWNS.put(visitor.getUUID(), now + 18L);

        ReproductiveState st = stateFor(slot, host);
        PlayerBodyReproductive.SensitiveKind kind = PlayerBodyReproductive.classifySensitiveSpot(slot, pos);
        boolean boosted = isStimulationTool(tool);
        float mult = boosted ? 1.45f : 1.0f;

        if (kind == PlayerBodyReproductive.SensitiveKind.G_SPOT) {
            st.arousal = Mth.clamp(st.arousal + 18f * mult, 0f, 100f);
            st.moisture = Mth.clamp(st.moisture + 16f * mult, 0f, 100f);
            st.glandSprayTicks = Math.max(st.glandSprayTicks, 95);
            boostHostDesireAndLubrication(host, 8, 300, 0);

            level.playSound(null, pos, JRSounds.BODY_CERVIX_DILATE, SoundSource.AMBIENT, 0.8f,
                    0.95f + (st.arousal / 100f) * 0.25f);
            level.sendParticles(FLUSH_MAGENTA, pos.getX() + 0.5, pos.getY() - 0.1, pos.getZ() + 0.5,
                    14, 0.45, 0.25, 0.45, 0.03);
            level.sendParticles(ParticleTypes.SPLASH, pos.getX() + 0.5, pos.getY() - 0.3, pos.getZ() + 0.5,
                    12, 0.6, 0.2, 0.6, 0.04);
            level.sendParticles(ParticleTypes.HEART, pos.getX() + 0.5, pos.getY() - 0.2, pos.getZ() + 0.5,
                    boosted ? 6 : 3, 0.35, 0.25, 0.35, 0.02);
            ServerPlayNetworking.send(visitor, new AscarisVisualEventPayload(
                    AscarisVisualEventPayload.EVENT_BELLY_RUMBLE, visitor.getId(), 1, 0));

            String tip = boosted ? "§d[末地烛轻点 G 点] §f" : "§d[G 点海绵体] §f";
            if (st.arousal >= 80f) {
                visitor.sendOverlayMessage(Component.literal(tip + "前壁海绵体剧烈充血搏动，尿道旁腺正不断涌出温热体液，快到巅峰了♡"));
                host.sendOverlayMessage(Component.literal("§d小腹深处传来一阵阵酥麻颤栗，感觉整个人都要融化了……♡"));
            } else if (st.arousal >= 40f) {
                visitor.sendOverlayMessage(Component.literal(tip + "隆起愈发柔软温热，周围皱襞随之收紧并渗出更多润泽体液~♡"));
                host.sendOverlayMessage(Component.literal("§d体内某处敏感点被轻轻按住了，心跳忍不住加快起来……♡"));
            } else {
                visitor.sendOverlayMessage(Component.literal(tip + "海绵体微微充血亮起，激起了一阵细密的湿润反应~"));
            }
        } else if (kind == PlayerBodyReproductive.SensitiveKind.A_SPOT) {
            st.arousal = Mth.clamp(st.arousal + 15f * mult, 0f, 100f);
            st.moisture = Mth.clamp(st.moisture + 26f * mult, 0f, 100f);
            st.glandSprayTicks = Math.max(st.glandSprayTicks, 120);
            st.aSpotTouches++;
            boostHostDesireAndLubrication(host, 7, 400, 1);

            level.playSound(null, pos, JRSounds.BODY_CERVIX_DILATE, SoundSource.AMBIENT, 0.85f, 0.90f);
            level.sendParticles(ParticleTypes.SPLASH, pos.getX() + 0.5, pos.getY() - 0.3, pos.getZ() + 0.5,
                    18, 0.7, 0.3, 0.7, 0.05);
            level.sendParticles(FLUSH_MAGENTA, pos.getX() + 0.5, pos.getY() - 0.1, pos.getZ() + 0.5,
                    12, 0.45, 0.25, 0.45, 0.02);

            // 刺激前穹窿 A 点会直接柔和舒张宫颈口！
            boolean openedCervix = false;
            if (!isCervixOpen(level, slot) && (st.arousal >= 35f || st.aSpotTouches >= 2)) {
                CervixState cs = CERVIX_STATES.computeIfAbsent(slot, k -> new CervixState());
                cs.dilationTouches = 0;
                cs.openUntilTick = now + CERVIX_OPEN_TICKS + 40;
                setCervixOpen(level, slot, true);
                openedCervix = true;
            }
            visitor.sendOverlayMessage(Component.literal(openedCervix
                    ? "§d[前穹窿 A 点] §f深层润泽瞬间涌出，紧邻的子宫颈也随之彻底放松敞开了~♡"
                    : "§d[前穹窿 A 点] §f深处穹窿传来温润绵长的脉动，大量分泌液顺着通道流淌开来~♡"));
            host.sendOverlayMessage(Component.literal("§d最深处的穹窿被温柔顶到了，一阵暖流立刻扩散开来……♡"));
        } else {
            // 子宫底神经丛：潜行右键开启「胎内视窗」偷看外界；普通右键引发深层暖流共鸣
            if (visitor.isShiftKeyDown()) {
                return PlayerWombPeekController.startPeek(visitor);
            }
            st.arousal = Mth.clamp(st.arousal + 14f * mult, 0f, 100f);
            st.moisture = Mth.clamp(st.moisture + 12f * mult, 0f, 100f);
            addRegression(visitor.getUUID(), 12f);
            Pregnant p = (Pregnant) (Object) host;
            p.setMenstruationComfort(p.getMenstruationComfort() + 450);
            visitor.heal(1.5f);
            boostHostDesireAndLubrication(host, 6, 260, 0);

            level.playSound(null, pos, JRSounds.BODY_WOMB_HEARTBEAT, SoundSource.AMBIENT, 0.78f, 1.04f);
            level.sendParticles(WARM_PEACH, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5,
                    16, 0.6, 0.5, 0.6, 0.03);
            level.sendParticles(ParticleTypes.HEART, pos.getX() + 0.5, pos.getY() + 0.2, pos.getZ() + 0.5,
                    5, 0.4, 0.3, 0.4, 0.02);
            visitor.sendOverlayMessage(Component.literal(
                    "§d[子宫底神经丛] §f整座子宫腔随你的触碰轻轻一颤，暖流伴着沉稳心跳包裹了全身~（潜行右键可开启「胎内视窗」偷看外界♡）"));
            host.sendOverlayMessage(Component.literal(
                    "§d子宫最深处传来一阵酥暖的共鸣，小腹又热又软……♡"));
        }

        // 实时刷新地面液体与发光充血状态
        PlayerBodyReproductive.syncLiveSecretionAndSpots(level, slot, Math.round(st.arousal),
                Math.round(st.moisture), st.glandSprayTicks > 0 || st.moisture >= 50f);

        if (st.arousal >= 100f && st.surgeTicks <= 0) {
            triggerClimaxSurge(level, slot, visitor, host, st);
        }
        return true;
    }

    /** 访客轻触前庭大腺 / 尿道旁腺：立即激发大量温润分泌液涌满通道。 */
    public static boolean interactSecretionGland(ServerPlayer visitor, ServerPlayer host, long slot,
                                                 BlockPos pos, ItemStack tool) {
        if (!(visitor.level() instanceof ServerLevel level)) return false;
        if (!PlayerBodyReproductive.isInReproductiveRegion(slot, visitor.getX(), visitor.getZ())) return false;
        if (pos.distToCenterSqr(visitor.position()) > 30) return false;

        long now = level.getGameTime();
        if (now < SPOT_COOLDOWNS.getOrDefault(visitor.getUUID(), 0L)) return true;
        SPOT_COOLDOWNS.put(visitor.getUUID(), now + 20L);

        ReproductiveState st = stateFor(slot, host);
        boolean boosted = isStimulationTool(tool);
        st.moisture = Mth.clamp(st.moisture + (boosted ? 38f : 28f), 0f, 100f);
        st.arousal = Mth.clamp(st.arousal + (boosted ? 12f : 8f), 0f, 100f);
        st.glandSprayTicks = 130;
        boostHostDesireAndLubrication(host, 5, 400, 1);

        level.playSound(null, pos, JRSounds.BODY_CERVIX_DILATE, SoundSource.AMBIENT, 0.78f, 1.12f);
        level.playSound(null, pos, SoundEvents.WATER_AMBIENT, SoundSource.AMBIENT, 0.45f, 1.35f);
        level.sendParticles(ParticleTypes.SPLASH, pos.getX() + 0.5, pos.getY() + 0.2, pos.getZ() + 0.5,
                20, 0.5, 0.35, 0.5, 0.06);
        level.sendParticles(ROSE_PINK, pos.getX() + 0.5, pos.getY() + 0.2, pos.getZ() + 0.5,
                10, 0.4, 0.3, 0.4, 0.02);

        PlayerBodyReproductive.syncLiveSecretionAndSpots(level, slot, Math.round(st.arousal),
                Math.round(st.moisture), true);

        boolean isBartholin = (pos.getZ() - BodyRegionData.centerZ(slot)) <= PlayerBodyReproductive.BARTHOLIN_Z + 1;
        String glandName = isBartholin ? "前庭大腺" : "尿道旁腺";
        visitor.sendOverlayMessage(Component.literal(
                "§d[" + glandName + "] §f腺口温润舒张，清澈滑腻的分泌液立刻涌满了通道地面（当前湿润度 §b"
                        + Math.round(st.moisture) + "%§f）~♡"));
        host.sendOverlayMessage(Component.literal("§d你感觉通道内侧一阵温热涌出，变得滑溜溜的……♡"));

        if (st.arousal >= 100f && st.surgeTicks <= 0) {
            triggerClimaxSurge(level, slot, visitor, host, st);
        }
        return true;
    }

    /** 访客轻抚任意阴道皱襞黏膜：带来细腻触觉反馈与温和升温增湿。 */
    public static boolean interactVaginalWall(ServerPlayer visitor, ServerPlayer host, long slot,
                                              BlockPos pos, ItemStack tool) {
        if (!(visitor.level() instanceof ServerLevel level)) return false;
        if (!PlayerBodyReproductive.isInReproductiveRegion(slot, visitor.getX(), visitor.getZ())) return false;
        if (pos.distToCenterSqr(visitor.position()) > 25) return false;

        long now = level.getGameTime();
        if (now < WALL_COOLDOWNS.getOrDefault(visitor.getUUID(), 0L)) return true;
        WALL_COOLDOWNS.put(visitor.getUUID(), now + 26L);

        ReproductiveState st = stateFor(slot, host);
        boolean boosted = isStimulationTool(tool);
        st.arousal = Mth.clamp(st.arousal + (boosted ? 10f : 6f), 0f, 100f);
        st.moisture = Mth.clamp(st.moisture + (boosted ? 11f : 7f), 0f, 100f);
        st.glandSprayTicks = Math.max(st.glandSprayTicks, 50);
        boostHostDesireAndLubrication(host, 2, 160, 0);

        level.playSound(null, pos, JRSounds.BODY_CERVIX_DILATE, SoundSource.AMBIENT, 0.42f, 1.08f);
        level.sendParticles(ROSE_PINK, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                6, 0.35, 0.35, 0.35, 0.01);
        PlayerBodyReproductive.syncLiveSecretionAndSpots(level, slot, Math.round(st.arousal),
                Math.round(st.moisture), st.glandSprayTicks > 0 || st.moisture >= 50f);

        visitor.sendOverlayMessage(Component.literal(
                "§d柔软的阴道皱襞随你的轻抚微微收紧并泛起温热湿意（敏感 §d"
                        + Math.round(st.arousal) + "% §7| §b湿润 " + Math.round(st.moisture) + "%§d）~"));
        if (st.arousal >= 100f && st.surgeTicks <= 0) {
            triggerClimaxSurge(level, slot, visitor, host, st);
        }
        return true;
    }

    /** 访客在卵巢视窗右键互动：探查卵泡/多囊/孕期黄体，并在排卵期释放发光卵泡沿输卵管向子宫飘动！ */
    public static boolean interactOvary(ServerPlayer visitor, ServerPlayer host, long slot, BlockPos pos) {
        if (!(visitor.level() instanceof ServerLevel level)) return false;
        if (!PlayerBodyReproductive.isInReproductiveRegion(slot, visitor.getX(), visitor.getZ())) return false;
        if (pos.distToCenterSqr(visitor.position()) > 30) return false;

        long now = level.getGameTime();
        if (now < OVARY_COOLDOWNS.getOrDefault(visitor.getUUID(), 0L)) return true;
        OVARY_COOLDOWNS.put(visitor.getUUID(), now + 60L);

        Pregnant p = (Pregnant) (Object) host;
        ReproductiveState st = stateFor(slot, host);
        int side = pos.getX() >= BodyRegionData.centerX(slot) ? 1 : -1;

        level.playSound(null, pos, JRSounds.BODY_WOMB_HEARTBEAT, SoundSource.AMBIENT, 0.55f, 1.18f);
        if (p.isPCOS()) {
            level.sendParticles(PCOS_PEARL, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                    14, 0.6, 0.6, 0.6, 0.02);
            visitor.sendSystemMessage(Component.literal(
                    "§e[卵巢探查] §f皮质表面密集排列着多枚未成熟珍珠样小囊泡（多囊卵巢 PCOS），排卵受到抑制。"));
        } else if (p.isPregnant()) {
            level.sendParticles(OVARY_GOLD, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                    14, 0.5, 0.5, 0.5, 0.02);
            visitor.sendSystemMessage(Component.literal(
                    "§6[卵巢探查] §f妊娠黄体正持续分泌孕激素维持子宫内膜稳定，暂不排卵。"));
        } else if (p.getCurrentCycle() == Pregnant.MenstruationCycle.OVULATION) {
            st.ovumTravelTicks = 120;
            st.ovumSide = side;
            level.sendParticles(OVARY_GOLD, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                    22, 0.6, 0.6, 0.6, 0.04);
            visitor.sendSystemMessage(Component.literal(
                    "§6§l[排卵释放] §f成熟的卵泡在你的轻触下破膜而出！一枚发光的卵细胞正顺着输卵管纤毛流缓缓向子宫腔飘去~♡"));
            host.sendOverlayMessage(Component.literal("§d一侧下腹微微一暖，好像顺利排卵了呢~"));
        } else {
            level.sendParticles(WARM_PEACH, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                    10, 0.5, 0.5, 0.5, 0.02);
            visitor.sendOverlayMessage(Component.literal(
                    "§d[卵巢探查] §f当前处于「" + p.getCurrentCycle().text + "」，卵泡正随激素周期安静发育中~"));
        }
        return true;
    }

    /** 访客右键子宫颈：扩张宫颈口，或在宫腔侧潜行触发规律宫缩「再分娩」。 */
    public static boolean interactCervix(ServerPlayer visitor, ServerPlayer host, long slot, BlockPos pos, ItemStack tool) {
        if (!(visitor.level() instanceof ServerLevel level)) return false;
        if (!PlayerBodyReproductive.isCervixOpening(slot, pos) || pos.distToCenterSqr(visitor.position()) > 25) {
            return false;
        }
        int cz = BodyRegionData.centerZ(slot);
        boolean onUterineSide = visitor.getZ() > cz + PlayerBodyReproductive.CERVIX_Z + 0.4;
        if (onUterineSide && visitor.isShiftKeyDown()) {
            startRebirthContraction(level, slot, visitor, host, false);
            return true;
        }

        ReproductiveState st = stateFor(slot, host);
        CervixState cs = CERVIX_STATES.computeIfAbsent(slot, k -> new CervixState());
        long now = level.getGameTime();
        boolean boosted = isStimulationTool(tool);

        st.arousal = Mth.clamp(st.arousal + (boosted ? 12f : 8f), 0f, 100f);
        st.moisture = Mth.clamp(st.moisture + (boosted ? 12f : 8f), 0f, 100f);
        st.glandSprayTicks = Math.max(st.glandSprayTicks, 60);

        if (isCervixOpen(level, slot)) {
            cs.openUntilTick = now + CERVIX_OPEN_TICKS;
            visitor.sendOverlayMessage(Component.literal("§d宫颈口正温柔地敞开着，可以顺滑通过~"));
            return true;
        }

        Pregnant p = (Pregnant) (Object) host;
        int requiredTouches = requiredCervixTouches(p, st);
        cs.dilationTouches += boosted ? 2 : 1;
        level.playSound(null, pos, JRSounds.BODY_CERVIX_DILATE, SoundSource.AMBIENT, 0.72f,
                0.92f + cs.dilationTouches * 0.06f);
        level.sendParticles(ROSE_PINK, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                12, 0.45, 0.45, 0.25, 0.02);

        if (cs.dilationTouches >= requiredTouches) {
            cs.dilationTouches = 0;
            cs.openUntilTick = now + CERVIX_OPEN_TICKS;
            setCervixOpen(level, slot, true);
            String note = st.arousal >= 60f
                    ? "§d在充分温润与兴奋下，宫颈口柔软地大敞开来了~（约 8 秒后柔和闭合）"
                    : (p.getCurrentCycle() == Pregnant.MenstruationCycle.OVULATION && !p.isPregnant())
                    ? "§d排卵期的宫颈黏液清澈顺滑，轻轻一碰宫颈口便舒张开了~"
                    : "§d宫颈口在温柔按压下缓缓舒张开了，快穿过进入吧~（约 8 秒后柔和闭合）";
            visitor.sendSystemMessage(Component.literal(note));
            host.sendOverlayMessage(Component.literal("§d你感觉深处的宫颈微微一松，轻轻舒张开了……♡"));
        } else {
            int remain = Math.max(1, requiredTouches - cs.dilationTouches);
            String stateText = p.isPregnant() ? "孕期宫颈黏液栓较致密"
                    : (p.getCurrentCycle() == Pregnant.MenstruationCycle.LUTEINIZATION ? "黄体期宫颈略紧闭" : "宫颈正在放松");
            visitor.sendOverlayMessage(Component.literal(
                    "§d[" + stateText + "] §f再轻柔按压 §e" + remain + " §f次即可舒张（或先轻触上方 A 点快速软化~）"));
        }
        if (st.arousal >= 100f && st.surgeTicks <= 0) {
            triggerClimaxSurge(level, slot, visitor, host, st);
        }
        return true;
    }

    /** 访客右键子宫内膜：普通右键温柔按摩（帮宿主驱宫寒/增舒适并提升暖意），潜行右键回胎依偎回血。 */
    public static boolean interactEndometrium(ServerPlayer visitor, ServerPlayer host, long slot,
                                              BlockPos pos, ItemStack tool) {
        if (!(visitor.level() instanceof ServerLevel level)) return false;
        if (!PlayerBodyReproductive.isInReproductiveRegion(slot, visitor.getX(), visitor.getZ())) return false;
        if (pos.distToCenterSqr(visitor.position()) > 25) return false;

        long now = level.getGameTime();
        Pregnant p = (Pregnant) (Object) host;
        ReproductiveState st = stateFor(slot, host);

        if (visitor.isShiftKeyDown()) {
            long cd = SNUGGLE_COOLDOWNS.getOrDefault(visitor.getUUID(), 0L);
            if (now < cd) {
                visitor.sendOverlayMessage(Component.literal("§d你正暖融融地依偎在柔软的子宫内膜里~♡"));
                return true;
            }
            SNUGGLE_COOLDOWNS.put(visitor.getUUID(), now + 100L);
            addRegression(visitor.getUUID(), 18f);
            visitor.heal(3.0f);
            visitor.getFoodData().eat(3, 0.4f);
            visitor.addEffect(new MobEffectInstance(
                    JREffects.Companion.getWARM_BELLY_EFFECT(), 3600, 0, false, true, true));

            // 深度回胎 + 夜晚/雨天：安心胎内安眠，直接跳过主世界黑夜与风雨并双人满状态回复！
            ServerLevel overworld = level.getServer().overworld();
            long tod = overworld.getOverworldClockTime() % 24000L;
            boolean isNightOrStorm = tod >= 12541L || overworld.isRaining() || overworld.isThundering();
            if (isNightOrStorm && getRegressionStage(visitor.getUUID()) >= 2) {
                overworld.dimensionType().defaultClock().ifPresent(clock ->
                        overworld.clockManager().moveToTimeMarker(clock, net.minecraft.world.clock.ClockTimeMarkers.WAKE_UP_FROM_SLEEP));
                overworld.resetWeatherCycle();
                visitor.setHealth(visitor.getMaxHealth());
                visitor.getFoodData().eat(20, 1.0f);
                clearNegativeEffects(visitor);
                host.setHealth(host.getMaxHealth());
                host.getFoodData().eat(10, 0.6f);
                p.setUterineCold(0);
                p.setFatigue(0);
                visitor.sendSystemMessage(Component.literal(
                        "§d§l[胎内安眠♡] §f你在 " + host.getName().getString() + " 暖烘烘的子宫摇篮里沉沉睡去，一觉睡到天明，两人都恢复了满满元气~♡"));
                host.sendSystemMessage(Component.literal(
                        "§d§l[胎内安眠♡] §f怀着温暖的 §f" + visitor.getName().getString() + " §f安稳睡到了天亮，宫寒与疲惫全都一扫而空~♡"));
            }

            level.playSound(null, visitor.blockPosition(), JRSounds.BODY_WOMB_HEARTBEAT, SoundSource.AMBIENT, 0.72f, 0.96f);
            level.sendParticles(ParticleTypes.HEART, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5,
                    6, 0.4, 0.3, 0.4, 0.02);
            level.sendParticles(WARM_PEACH, visitor.getX(), visitor.getY() + 0.8, visitor.getZ(),
                    12, 0.45, 0.35, 0.45, 0.02);
            visitor.sendOverlayMessage(Component.literal(
                    "§d你蜷进温润的子宫内膜里安心依偎（回胎 §d" + getRegressionPercent(visitor.getUUID()) + "%§d），伴着 "
                            + host.getName().getString() + " 的心跳恢复了元气~♡"));
            host.sendOverlayMessage(Component.literal(
                    "§d小腹里暖烘烘的，§f" + visitor.getName().getString() + " §d正安心蜷在你的子宫里依偎着呢~♡"));
            if (host.level() instanceof ServerLevel hostLevel) {
                hostLevel.sendParticles(ParticleTypes.HEART, host.getX(), host.getY() + 0.9, host.getZ(),
                        4, 0.3, 0.2, 0.3, 0.02);
            }
            return true;
        }

        long cd = MASSAGE_COOLDOWNS.getOrDefault(visitor.getUUID(), 0L);
        if (now < cd) return true;
        MASSAGE_COOLDOWNS.put(visitor.getUUID(), now + 50L);

        boolean warmedCold = false;
        if (p.getUterineCold() > 0) {
            p.setUterineCold(Math.max(0, p.getUterineCold() - 600));
            warmedCold = true;
        }
        p.setMenstruationComfort(p.getMenstruationComfort() + 600);
        if (p.getFatigue() > 0) {
            p.setFatigue(Math.max(0, p.getFatigue() - 300));
        }
        st.arousal = Mth.clamp(st.arousal + (isStimulationTool(tool) ? 10f : 6f), 0f, 100f);
        st.moisture = Mth.clamp(st.moisture + 8f, 0f, 100f);
        visitor.heal(1.0f);

        level.playSound(null, pos, JRSounds.BODY_WOMB_HEARTBEAT, SoundSource.AMBIENT, 0.55f, 1.02f);
        level.sendParticles(WARM_PEACH, pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5,
                10, 0.45, 0.35, 0.45, 0.02);
        level.sendParticles(ParticleTypes.HEART, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5,
                3, 0.3, 0.2, 0.3, 0.01);
        if (host.level() instanceof ServerLevel hostLevel) {
            hostLevel.sendParticles(WARM_PEACH, host.getX(), host.getY() + 0.85, host.getZ(),
                    8, 0.3, 0.25, 0.3, 0.02);
        }

        String vMsg = warmedCold
                ? "§d你轻抚着温暖的子宫壁，帮 " + host.getName().getString() + " 驱散了不少宫寒寒气~♡"
                : "§d你温柔地轻抚子宫内膜，暖意顺着血管传遍了宿主全身~（潜行右键可依偎回血）";
        String hMsg = warmedCold
                ? "§d小腹涌起一阵融融暖意，§f" + visitor.getName().getString() + " §d从里面帮你驱散了宫寒~♡"
                : "§d你感觉小腹里传来一阵温柔的轻抚，身心都放松了不少~♡";
        visitor.sendOverlayMessage(Component.literal(vMsg));
        host.sendOverlayMessage(Component.literal(hMsg));

        if (st.arousal >= 100f && st.surgeTicks <= 0) {
            triggerClimaxSurge(level, slot, visitor, host, st);
        }
        return true;
    }

    /** 触发巅峰律动浪潮（Climax Surge）：同步宿主 OrgasmEffect + 腺口潮涌分泌 + 高频肌壁包裹收缩！ */
    private static void triggerClimaxSurge(ServerLevel level, long slot, ServerPlayer visitor,
                                           ServerPlayer host, ReproductiveState st) {
        st.arousal = 100f;
        st.moisture = 100f;
        st.surgeTicks = SURGE_DURATION_TICKS;
        st.glandSprayTicks = SURGE_DURATION_TICKS + 40;

        // 宫颈在巅峰浪潮中顺势大开
        CervixState cs = CERVIX_STATES.computeIfAbsent(slot, k -> new CervixState());
        cs.dilationTouches = 0;
        cs.openUntilTick = level.getGameTime() + SURGE_DURATION_TICKS + 60;
        setCervixOpen(level, slot, true);

        // 实时涨满地面分泌液并让所有敏感区亮至最高充血等级
        PlayerBodyReproductive.syncLiveSecretionAndSpots(level, slot, 100, 100, true);

        // 联动宿主原生高潮与润滑状态
        if (!host.hasEffect(JREffects.Companion.getORGASM_EFFECT())) {
            host.addEffect(new MobEffectInstance(JREffects.Companion.getORGASM_EFFECT(), 120, 0, false, true, true));
        }
        host.addEffect(new MobEffectInstance(JREffects.Companion.getLUBRICATING_EFFECT(), 400, 1, false, true, true));

        level.playSound(null, visitor.blockPosition(), JRSounds.BODY_WOMB_CONTRACTION, SoundSource.AMBIENT, 0.95f, 1.08f);
        ServerPlayNetworking.send(visitor, new AscarisVisualEventPayload(
                AscarisVisualEventPayload.EVENT_BELLY_RUMBLE, visitor.getId(), 3, 0));

        visitor.sendSystemMessage(Component.literal(
                "§d§l[巅峰律动浪潮♡] §f" + host.getName().getString()
                        + " 抵达了敏感巅峰！整条产道与子宫肌壁剧烈节律收缩，温热分泌液瞬间涌满通道，宫颈也完全舒张开了♡"));
        host.sendSystemMessage(Component.literal(
                "§d§l[体内共鸣♡] §f被 §f" + visitor.getName().getString()
                        + " §f从里面彻底攻陷敏感点了……整个人都酥软颤抖起来♡"));
    }

    /** 发起规律宫缩「再分娩」护送流程。 */
    public static boolean startRebirthContraction(ServerLevel bodyLevel, long slot, ServerPlayer visitor,
                                                  ServerPlayer host, boolean fromNaturalBirth) {
        if (REBIRTH_STATES.containsKey(visitor.getUUID())) return false;
        CervixState cs = CERVIX_STATES.computeIfAbsent(slot, k -> new CervixState());
        cs.dilationTouches = 0;
        cs.openUntilTick = bodyLevel.getGameTime() + CONTRACTION_DURATION_TICKS + 80;
        setCervixOpen(bodyLevel, slot, true);

        REBIRTH_STATES.put(visitor.getUUID(), new RebirthState(slot, host.getUUID(), fromNaturalBirth));
        bodyLevel.playSound(null, visitor.blockPosition(), JRSounds.BODY_WOMB_CONTRACTION, SoundSource.AMBIENT, 0.85f, 1.0f);
        ServerPlayNetworking.send(visitor, new AscarisVisualEventPayload(
                AscarisVisualEventPayload.EVENT_BELLY_RUMBLE, visitor.getId(), 2, 0));

        if (fromNaturalBirth) {
            visitor.sendSystemMessage(Component.literal(
                    "§d§l[临产宫缩] §f" + host.getName().getString() + " 开始分娩了！温暖而有力的宫缩波裹着你一起顺着产道滑向外界……♡"));
        } else {
            visitor.sendSystemMessage(Component.literal(
                    "§d§l[再分娩宫缩] §f子宫壁开始有节奏地温柔收缩，宫颈完全舒张开，一阵阵暖浪正将你轻柔地推向产道出口……♡"));
            host.sendSystemMessage(Component.literal(
                    "§d§l[律动宫缩] §f子宫轻轻收缩起来，正顺着产道把 §f" + visitor.getName().getString() + " §f温柔地重新生出来……♡"));
        }
        return true;
    }

    /** 每 tick 驱动生殖道内访客的动态分泌、敏感区反馈、ASMR 氛围、物理效应、周期同步与宫缩护送。 */
    public static void tickVisitor(ServerLevel level, ServerPlayer visitor, ServerPlayer host, long slot) {
        boolean inRepro = PlayerBodyReproductive.isInReproductiveRegion(slot, visitor.getX(), visitor.getZ());
        if (!inRepro) {
            if (LAST_WARMTH_MODE.remove(visitor.getUUID()) != null) {
                ServerPlayNetworking.send(visitor, new AscarisVisualEventPayload(
                        AscarisVisualEventPayload.EVENT_BODY_WARMTH, visitor.getId(), 0, 0));
            }
            return;
        }

        Pregnant p = (Pregnant) (Object) host;
        ReproductiveState st = stateFor(slot, host);
        long gameTime = level.getGameTime();
        int ticks = visitor.tickCount;
        PlayerBodyReproductive.Zone zone = PlayerBodyReproductive.zoneAt(slot, visitor.getX(), visitor.getZ());

        // 0. 兼容已有生殖道存档：自动原地翻新为新版「紧致弹性软壁产道 + 呼吸子宫腔」
        if (ticks % 40 == 1) {
            PlayerBodyReproductive.ensureElasticAnatomyUpgraded(level, slot, p);
        }

        // 1. 定期同步动态解剖结构（孕期/回胎羊水海涨落、输卵管结扎环）
        if (gameTime % 20 == 0) {
            PlayerBodyReproductive.syncDynamicAnatomy(level, slot, p, getRegressionStage(visitor.getUUID()));
        }

        // 2. 定期检查宫颈自动柔和闭合
        if (gameTime % 4 == 0) {
            syncCervixAutoClose(level, slot, gameTime);
        }

        // 3. 同步暖桃/玫红体温呼吸边缘微晕（巅峰浪潮/高兴奋时更强烈！）
        int desiredWarmth = (st.surgeTicks > 0 || st.arousal >= 80f) ? 3
                : (zone == PlayerBodyReproductive.Zone.UTERUS || st.arousal >= 45f) ? 2 : 1;
        int warmthParam = Math.round(st.arousal);
        Integer prevWarmth = LAST_WARMTH_MODE.get(visitor.getUUID());
        if (prevWarmth == null || prevWarmth != desiredWarmth || ticks % 40 == 0) {
            LAST_WARMTH_MODE.put(visitor.getUUID(), desiredWarmth);
            ServerPlayNetworking.send(visitor, new AscarisVisualEventPayload(
                    AscarisVisualEventPayload.EVENT_BODY_WARMTH, visitor.getId(), desiredWarmth, warmthParam));
        }

        // 4. 活跃中的「再分娩」律动宫缩波
        RebirthState rebirth = REBIRTH_STATES.get(visitor.getUUID());
        if (rebirth != null) {
            tickRebirthContraction(level, visitor, host, rebirth, st, p);
            return;
        }

        // 4.5 实时弹性软壁物理形变引擎（每 2 tick 更新：贴身挤开、身后回弹合拢、呼吸起伏、宿主自然夹紧、3D 滚动收缩波）
        if (ticks % 2 == 0) {
            tickElasticWalls(level, slot, visitor, host, st, p, zone, ticks);
        }

        // 5. 反向联动：外界宿主的发情 / 润滑 / 高潮状态实时传入体内！
        if (ticks % 20 == 0) {
            if (host.hasEffect(JREffects.Companion.getORGASM_EFFECT()) && st.surgeTicks <= 0 && st.afterglowTicks <= 0) {
                triggerClimaxSurge(level, slot, visitor, host, st);
            }
            if (host.hasEffect(JREffects.Companion.getESTRUS_EFFECT())) {
                st.arousal = Mth.clamp(st.arousal + 2.5f, 0f, 95f);
                st.moisture = Mth.clamp(st.moisture + 3.0f, 0f, 100f);
                st.glandSprayTicks = Math.max(st.glandSprayTicks, 30);
            }
            if (host.hasEffect(JREffects.Companion.getLUBRICATING_EFFECT())) {
                st.moisture = Mth.clamp(st.moisture + 3.5f, 0f, 100f);
                st.glandSprayTicks = Math.max(st.glandSprayTicks, 30);
            }
            // 访客在通道内走动摩擦也会引起自然的轻度升温与润泽
            if (visitor.getDeltaMovement().horizontalDistanceSqr() > 0.008) {
                st.arousal = Mth.clamp(st.arousal + 1.2f, 0f, 96f);
                st.moisture = Mth.clamp(st.moisture + 1.0f, 0f, 100f);
            } else if (st.surgeTicks <= 0) {
                // 静置时缓慢回落（余韵期保持较高湿润度）
                st.arousal = Math.max(0f, st.arousal - 0.65f);
                float baselineMoisture = (p.hasUterus() && p.getCurrentCycle() == Pregnant.MenstruationCycle.OVULATION) ? 42f
                        : (st.afterglowTicks > 0 ? 55f : 18f);
                if (st.moisture > baselineMoisture) {
                    float drainRate = st.moisture >= 65f ? 0.95f : 0.45f;
                    st.moisture = Math.max(baselineMoisture, st.moisture - drainRate);
                }
            }
        }

        // 6. 实时更新多层地面液体涨落 & 敏感区发光充血 & 腺口分泌粒子 & 向外奔涌与外界溢出
        if (st.glandSprayTicks > 0) st.glandSprayTicks--;
        if (st.afterglowTicks > 0) {
            st.afterglowTicks--;
            if (ticks % 40 == 0 && visitor.getHealth() < visitor.getMaxHealth()) {
                visitor.heal(0.5f);
            }
        }
        if (ticks % 10 == 0) {
            PlayerBodyReproductive.syncLiveSecretionAndSpots(level, slot, Math.round(st.arousal),
                    Math.round(st.moisture), st.glandSprayTicks > 0 || st.moisture >= 50f);
        }
        if ((st.glandSprayTicks > 0 || st.moisture >= 60f) && ticks % 12 == 0) {
            emitGlandSecretionParticles(level, slot, st.surgeTicks > 0 || st.moisture >= 85f);
        }
        if (tickFluidFloodAndOverflow(level, slot, visitor, host, st, zone, ticks)) {
            return;
        }

        // 7. 巅峰律动浪潮（Climax Surge）节律收缩波
        if (st.surgeTicks > 0) {
            tickClimaxSurge(level, slot, visitor, st);
        } else if (st.arousal >= 55f && ticks % 65 == 0 && !visitor.isShiftKeyDown()) {
            // 中高兴奋度时的柔和节律紧致脉动
            double pulseZ = (zone == PlayerBodyReproductive.Zone.UTERUS) ? -0.08 : 0.10;
            visitor.push(0.0, 0.01, pulseZ);
            visitor.hurtMarked = true;
            level.playSound(null, visitor.blockPosition(), JRSounds.BODY_CERVIX_DILATE, SoundSource.AMBIENT, 0.42f, 1.04f);
            ServerPlayNetworking.send(visitor, new AscarisVisualEventPayload(
                    AscarisVisualEventPayload.EVENT_BELLY_RUMBLE, visitor.getId(), 1, 0));
        }

        // 8. 排卵期发光卵细胞沿输卵管纤毛流向子宫飘动动画
        if (st.ovumTravelTicks > 0) {
            tickOvumTransport(level, slot, st);
        }

        // 8.5 Unbirth 核心循环：三段式回胎演化 + 羊膜光茧 + 外界宿主移动/受伤实时体感 + 挽留向内吸吮
        tickUnbirthLoop(level, slot, visitor, host, st, zone, ticks);

        // 9. 体内 ASMR 声景（随兴奋度动态加快心跳频率 + 孕期母体/胎心双重心跳）
        int ambiencePeriod = st.arousal >= 60f ? 135 : 175;
        if (ticks % ambiencePeriod == 20) {
            float vol = (zone == PlayerBodyReproductive.Zone.UTERUS) ? 0.54f : 0.38f;
            float pitch = p.isUterineCold() ? 0.90f : (0.98f + (st.arousal / 100f) * 0.14f);
            level.playSound(null, visitor.blockPosition(), JRSounds.BODY_WOMB_AMBIENCE, SoundSource.AMBIENT, vol, pitch);
        }
        int hbPeriod = st.surgeTicks > 0 ? 45 : st.arousal >= 65f ? 75 : 115;
        if (ticks % hbPeriod == 10 && (zone == PlayerBodyReproductive.Zone.UTERUS || st.arousal >= 45f)) {
            level.playSound(null, visitor.blockPosition(), JRSounds.BODY_WOMB_HEARTBEAT, SoundSource.AMBIENT,
                    0.52f, (p.isPregnant() ? 0.96f : 0.92f) + (st.arousal / 100f) * 0.18f);
        }
        if (zone == PlayerBodyReproductive.Zone.UTERUS && p.isPregnant() && ticks % 115 == 65) {
            // 孕期双重心跳：更快更轻柔的胎心音（约 140 bpm 感）
            level.playSound(null, visitor.blockPosition(), JRSounds.BODY_WOMB_HEARTBEAT, SoundSource.AMBIENT, 0.32f, 1.38f);
        }

        // 10. 液体物理效果：羊水海没顶浮游与胎内呼吸 / 动态深水淹没与窒息感气泡 / 干燥提醒
        BlockPos feet = visitor.blockPosition();
        BlockPos eyePos = BlockPos.containing(visitor.getX(), visitor.getEyeY(), visitor.getZ());
        boolean eyesInAmniotic = level.getFluidState(eyePos).is(DigestiveFluid.AMNIOTIC_FLUID);
        boolean eyesInVaginal = level.getFluidState(eyePos).is(DigestiveFluid.VAGINAL_FLUID);

        if (eyesInAmniotic || isWading(level, visitor, feet, DigestiveFluid.AMNIOTIC_FLUID)) {
            visitor.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 35, 0, true, false, false));
            if (eyesInAmniotic) {
                // 温暖羊水海内彻底淹没时给予胎内呼吸共鸣（绝不溺水，尽情失重浮游！）
                visitor.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 45, 0, true, false, false));
            }
            if (ticks % 80 == 0 && visitor.getHealth() < visitor.getMaxHealth()) {
                visitor.heal(1.0f);
            }
            if (ticks % 12 == 0) {
                level.sendParticles(WARM_PEACH, visitor.getX(), visitor.getY() + 0.9, visitor.getZ(),
                        4, 0.45, 0.45, 0.45, 0.01);
                if (eyesInAmniotic) {
                    level.sendParticles(ParticleTypes.BUBBLE, visitor.getX(), visitor.getEyeY(), visitor.getZ(),
                            3, 0.3, 0.2, 0.3, 0.02);
                }
            }
        } else if (eyesInVaginal || isWading(level, visitor, feet, DigestiveFluid.VAGINAL_FLUID)) {
            int speedAmp = st.moisture >= 80f ? 1 : 0;
            visitor.addEffect(new MobEffectInstance(MobEffects.SPEED, 30, speedAmp, true, false, false));
            if (eyesInVaginal) {
                // 真正没顶淹没在温热潮水中：冒出气泡 + 柔和闭气紧张感（永不致死，快憋不住时顺流轻推！）
                if (ticks % 8 == 0) {
                    level.sendParticles(ParticleTypes.BUBBLE, visitor.getX(), visitor.getEyeY(), visitor.getZ(),
                            4, 0.25, 0.2, 0.25, 0.03);
                }
                if (visitor.getAirSupply() < 45) {
                    visitor.setAirSupply(115);
                    if (!visitor.isShiftKeyDown()) {
                        visitor.push(0.0, 0.08, -0.14);
                        visitor.hurtMarked = true;
                    }
                    if (gameTime >= SUBMERGE_BREATH_COOLDOWNS.getOrDefault(visitor.getUUID(), 0L)) {
                        SUBMERGE_BREATH_COOLDOWNS.put(visitor.getUUID(), gameTime + 100L);
                        visitor.sendOverlayMessage(Component.literal(
                                "§b被温热的潮水彻底淹没得快喘不过气啦……顺着水流游出来或潜入子宫呼吸吧♡"));
                    }
                }
            }
            if (st.moisture >= 80f && ticks % 10 == 0) {
                level.sendParticles(ParticleTypes.SPLASH, visitor.getX(), visitor.getY() + 0.35, visitor.getZ(),
                        5, 0.35, 0.2, 0.35, 0.03);
            }
            if (host.hasEffect(JREffects.Companion.getVAGINITIS_EFFECT())
                    && gameTime >= VAGINITIS_WARN_COOLDOWNS.getOrDefault(visitor.getUUID(), 0L)) {
                VAGINITIS_WARN_COOLDOWNS.put(visitor.getUUID(), gameTime + 240L);
                visitor.sendOverlayMessage(Component.literal("§e检测到宿主正患有阴道炎，分泌物略显浑浊发涩……"));
            }
        } else if ((zone == PlayerBodyReproductive.Zone.VAGINA || zone == PlayerBodyReproductive.Zone.FORNIX)
                && st.moisture < 15f
                && gameTime >= DRY_HINT_COOLDOWNS.getOrDefault(visitor.getUUID(), 0L)) {
            DRY_HINT_COOLDOWNS.put(visitor.getUUID(), gameTime + 200L);
            visitor.sendOverlayMessage(Component.literal(
                    "§7通道现在偏干涩……去轻触入口两侧的§d前庭大腺§7或顶壁的§dG 点隆起§7唤起湿润涨潮吧~"));
        }

        // 11. 输卵管纤毛定向推力（潜行可抵抗）
        if (zone == PlayerBodyReproductive.Zone.LEFT_TUBE || zone == PlayerBodyReproductive.Zone.RIGHT_TUBE) {
            if (!visitor.isShiftKeyDown() && ticks % 4 == 0) {
                int cx = BodyRegionData.centerX(slot);
                double dirX = visitor.getX() > cx ? -0.036 : 0.036;
                visitor.push(dirX, 0.0, 0.0);
                visitor.hurtMarked = true;
            }
            if (ticks % 18 == 0) {
                level.sendParticles(ROSE_PINK, visitor.getX(), visitor.getY() + 0.7, visitor.getZ(),
                        2, 0.4, 0.25, 0.4, 0.01);
            }
        }

        // 12. 解剖与病理氛围粒子（含孕期按胎数展示暖光胎动球）
        if (ticks % 20 == 0) {
            spawnAnatomyParticles(level, slot, visitor, p, zone);
        }

        // 13. 子宫腔内温馨回复、行经宫缩与「胎动式」趣味反馈
        if (zone == PlayerBodyReproductive.Zone.UTERUS) {
            if (ticks % 120 == 0 && visitor.getHealth() < visitor.getMaxHealth()) {
                visitor.heal(0.5f);
            }
            if (p.hasUterus() && !p.isPregnant()
                    && p.getCurrentCycle() == Pregnant.MenstruationCycle.MENSTRUATION
                    && ticks % 100 == 0) {
                if (!visitor.isShiftKeyDown()) {
                    visitor.push(0.0, 0.02, -0.14);
                    visitor.hurtMarked = true;
                }
                level.sendParticles(CRIMSON_MENSES, visitor.getX(), visitor.getY() + 0.8, visitor.getZ(),
                        8, 0.6, 0.4, 0.6, 0.02);
            }
            if (visitor.getDeltaMovement().y > 0.28
                    && gameTime >= KICK_COOLDOWNS.getOrDefault(visitor.getUUID(), 0L)) {
                KICK_COOLDOWNS.put(visitor.getUUID(), gameTime + 120L);
                host.sendOverlayMessage(Component.literal(
                        "§d你感觉小腹里轻轻动了一下……好像是 §f" + visitor.getName().getString() + " §d在里面伸懒腰呢♡"));
                if (host.level() instanceof ServerLevel hostLevel) {
                    hostLevel.sendParticles(ParticleTypes.HEART, host.getX(), host.getY() + 0.85, host.getZ(),
                            3, 0.25, 0.2, 0.25, 0.02);
                }
            }
        }
    }

    private static void tickClimaxSurge(ServerLevel level, long slot, ServerPlayer visitor, ReproductiveState st) {
        st.surgeTicks--;
        int elapsed = SURGE_DURATION_TICKS - st.surgeTicks;
        if (elapsed % 16 == 0) {
            level.playSound(null, visitor.blockPosition(), JRSounds.BODY_WOMB_CONTRACTION,
                    SoundSource.AMBIENT, 0.78f, 1.02f + (elapsed / 16) * 0.04f);
            ServerPlayNetworking.send(visitor, new AscarisVisualEventPayload(
                    AscarisVisualEventPayload.EVENT_BELLY_RUMBLE, visitor.getId(), 3, 0));
            level.sendParticles(ParticleTypes.HEART, visitor.getX(), visitor.getY() + 1.0, visitor.getZ(),
                    8, 0.65, 0.45, 0.65, 0.03);
            level.sendParticles(ParticleTypes.SPLASH, visitor.getX(), visitor.getY() + 0.4, visitor.getZ(),
                    14, 0.75, 0.25, 0.75, 0.05);
            if (!visitor.isShiftKeyDown()) {
                // 交替紧致包裹吸吮与温热推涌
                double waveZ = ((elapsed / 16) % 2 == 0) ? 0.18 : -0.14;
                visitor.push(0.0, 0.03, waveZ);
                visitor.hurtMarked = true;
            }
        }
        if (st.surgeTicks <= 0) {
            st.afterglowTicks = AFTERGLOW_DURATION_TICKS;
            st.arousal = 32f;
            visitor.heal(3.0f);
            visitor.sendOverlayMessage(Component.literal(
                    "§d巅峰收缩渐渐平息，整片通道浸在暖融融的余韵与温润体液里~♡"));
        }
    }

    /**
     * 高水位时的真实向外奔涌水流、主世界宿主身下体液溢出特效，以及「顺着洪流直接把访客冲到体外」！
     * @return true 若本 tick 访客已被洪流直接冲出体外
     */
    private static boolean tickFluidFloodAndOverflow(ServerLevel level, long slot, ServerPlayer visitor,
                                                     ServerPlayer host, ReproductiveState st,
                                                     PlayerBodyReproductive.Zone zone, int ticks) {
        boolean surging = st.surgeTicks > 0;
        if (st.moisture < 65f && !surging) return false;

        // 1. 主世界宿主身下可见的液体流出特效（高湿润 / 巅峰浪潮时顺着腿边滴落水花！）
        int leakPeriod = surging ? 4 : 9;
        if (ticks % leakPeriod == 0 && host.level() instanceof ServerLevel hostLevel
                && !hostLevel.dimension().equals(BodyWorld.DIMENSION)) {
            hostLevel.sendParticles(ParticleTypes.FALLING_WATER,
                    host.getX(), host.getY() + 0.65, host.getZ(),
                    surging ? 8 : 3, 0.22, 0.18, 0.22, 0.02);
            hostLevel.sendParticles(ParticleTypes.SPLASH,
                    host.getX(), host.getY() + 0.08, host.getZ(),
                    surging ? 10 : 4, 0.35, 0.05, 0.35, 0.04);
            if (surging) {
                hostLevel.sendParticles(ROSE_PINK, host.getX(), host.getY() + 0.55, host.getZ(),
                        4, 0.25, 0.2, 0.25, 0.02);
            }
        }

        // 2. 通道内朝向出口 (-Z) 的真实奔涌水流推力（按住 Shift 抓紧软壁可稳住不被冲走！）
        boolean inCanal = zone == PlayerBodyReproductive.Zone.VESTIBULE
                || zone == PlayerBodyReproductive.Zone.VAGINA
                || zone == PlayerBodyReproductive.Zone.FORNIX;
        if (!inCanal) return false;

        if (ticks % 4 == 0) {
            level.sendParticles(ParticleTypes.SPLASH,
                    visitor.getX(), visitor.getY() + 0.5, visitor.getZ() + 0.8,
                    surging ? 8 : 3, 0.35, 0.3, 0.35, 0.04);
        }

        if (!visitor.isShiftKeyDown() && ticks % 3 == 0) {
            double currentPush = surging ? -0.115 : (st.moisture >= 85f ? -0.085 : -0.045);
            visitor.push(0.0, 0.0, currentPush);
            visitor.hurtMarked = true;
        }

        // 3. 洪峰直冲前庭出口 -> 仅在极高洪峰 (>=95% 或巅峰浪潮) 且未被宿主夹紧时才会哗啦一声把访客冲出去！
        int cz = BodyRegionData.centerZ(slot);
        if ((surging || st.moisture >= 95f) && !visitor.isShiftKeyDown() && !isClenching(slot)
                && visitor.getZ() <= cz + PlayerBodyReproductive.VALVE_Z + 0.8) {
            return BodyWorld.completeFluidFlushExit(visitor, host);
        }
        return false;
    }

    private static void emitGlandSecretionParticles(ServerLevel level, long slot, boolean intense) {
        for (BlockPos p : PlayerBodyReproductive.secretionGlandPositions(slot)) {
            if (!level.hasChunkAt(p)) continue;
            level.sendParticles(ParticleTypes.FALLING_WATER,
                    p.getX() + 0.5, p.getY() - 0.1, p.getZ() + 0.5,
                    intense ? 5 : 2, 0.25, 0.15, 0.25, 0.02);
            if (intense) {
                level.sendParticles(ROSE_PINK, p.getX() + 0.5, p.getY() - 0.15, p.getZ() + 0.5,
                        3, 0.3, 0.2, 0.3, 0.02);
            }
        }
    }

    private static void tickOvumTransport(ServerLevel level, long slot, ReproductiveState st) {
        st.ovumTravelTicks--;
        double progress = 1.0 - (st.ovumTravelTicks / 120.0);
        int cx = BodyRegionData.centerX(slot);
        int cz = BodyRegionData.centerZ(slot);
        double x = cx + st.ovumSide * Mth.lerp(progress, 26.0, 7.0) + 0.5;
        double z = cz + Mth.lerp(progress, 78.0, 74.0) + Math.sin(progress * Math.PI) * 4.5 + 0.5;
        double y = PlayerBodyReproductive.TUBE_CORNUA_Y + 1.8 + Math.sin(progress * Math.PI * 4) * 0.25;
        if (st.ovumTravelTicks % 2 == 0) {
            level.sendParticles(OVARY_GOLD, x, y, z, 6, 0.22, 0.22, 0.22, 0.01);
            level.sendParticles(ParticleTypes.END_ROD, x, y, z, 1, 0.1, 0.1, 0.1, 0.005);
        }
    }

    private static void tickRebirthContraction(ServerLevel level, ServerPlayer visitor, ServerPlayer host,
                                               RebirthState rebirth, ReproductiveState st, Pregnant p) {
        int cx = BodyRegionData.centerX(rebirth.slot);
        int cz = BodyRegionData.centerZ(rebirth.slot);
        int t = rebirth.elapsedTicks++;

        if (t % 10 == 0) {
            setCervixOpen(level, rebirth.slot, true);
        }

        // 真实 3D 弹性软壁宫缩波：波峰紧跟在访客身后 2.5 格处一圈圈向内合拢至 THICKNESS=4，把访客推着往前滑！
        if (t % 2 == 0) {
            double waveZ = Math.min(cz + PlayerBodyReproductive.UTERUS_END_Z - 1, visitor.getZ() + 2.4);
            PlayerBodyReproductive.updateElasticDeformation(level, rebirth.slot,
                    visitor.getX(), visitor.getY(), visitor.getZ(),
                    st.sliceStretch, 100f, 90f, p.isPregnant(), false, 0f,
                    waveZ, 1.0f, level.getGameTime());
        }

        if (t % 20 == 0) {
            level.playSound(null, visitor.blockPosition(), JRSounds.BODY_WOMB_CONTRACTION,
                    SoundSource.AMBIENT, 0.78f, 0.96f + (t / 20) * 0.05f);
            ServerPlayNetworking.send(visitor, new AscarisVisualEventPayload(
                    AscarisVisualEventPayload.EVENT_BELLY_RUMBLE, visitor.getId(), 2, 0));
            level.sendParticles(WARM_PEACH, visitor.getX(), visitor.getY() + 0.8, visitor.getZ(),
                    14, 0.5, 0.4, 0.5, 0.03);
            level.sendParticles(ParticleTypes.HEART, visitor.getX(), visitor.getY() + 1.1, visitor.getZ(),
                    4, 0.4, 0.3, 0.4, 0.02);
        }

        double dxToCenter = (cx + 0.5) - visitor.getX();
        double pushX = Math.max(-0.22, Math.min(0.22, dxToCenter * 0.14));
        double pushZ = -0.26;
        double pushY = (visitor.getZ() > cz + PlayerBodyReproductive.CERVIX_Z - 1
                && visitor.getY() < PlayerBodyReproductive.CERVIX_FLOOR_Y + 1.2) ? 0.12 : 0.02;
        visitor.setDeltaMovement(pushX, pushY, pushZ);
        visitor.hurtMarked = true;

        if (visitor.getZ() <= cz + PlayerBodyReproductive.VALVE_Z + 2.5 || t >= CONTRACTION_DURATION_TICKS) {
            REBIRTH_STATES.remove(visitor.getUUID());
            restoreSqueezedWalls(level, rebirth);
            BodyWorld.completeRebirthExit(visitor, host, rebirth.fromNaturalBirth);
        }
    }

    /**
     * 每 2 tick 更新弹性产道与呼吸子宫腔的扩张记忆、贴身挤开、身后回弹闭合、宿主自然本能夹紧与 3D 滚动收缩波。
     */
    private static void tickElasticWalls(ServerLevel level, long slot, ServerPlayer visitor, ServerPlayer host,
                                         ReproductiveState st, Pregnant p,
                                         PlayerBodyReproductive.Zone zone, int ticks) {
        int cz = BodyRegionData.centerZ(slot);
        int vLocalZ = (int) Math.floor(visitor.getZ()) - cz;
        boolean moving = visitor.getDeltaMovement().horizontalDistanceSqr() > 0.002;
        boolean holdLocked = isHoldActivelyLocked(slot);
        long now = level.getGameTime();

        // 0. 宿主自然/主动夹紧反射：
        // - 外界宿主按住 Shift 蹲下 -> 实时主动夹紧里面的访客！
        // - 访客靠近出口 (z <= 41) 或中高兴奋度时，宿主身体会自然阵发性本能一夹并轻轻把人往回裹！
        if (host.isShiftKeyDown()) {
            boolean newlyClenched = st.clenchTicks <= 2;
            st.clenchTicks = 18;
            st.clenchStrength = 1.25f;
            if (newlyClenched) {
                visitor.sendOverlayMessage(Component.literal(
                        "§d外面的 " + host.getName().getString() + " 正轻轻夹紧着身体，四周软壁立刻紧紧箍住了你♡"));
            }
        } else if (st.clenchTicks > 0) {
            st.clenchTicks = Math.max(0, st.clenchTicks - 2);
            if (st.clenchTicks == 0) st.clenchStrength = 0f;
        } else if (st.surgeTicks <= 0 && st.afterglowTicks <= 0 && now >= st.nextReflexClenchTick) {
            boolean nearExit = vLocalZ <= PlayerBodyReproductive.BARTHOLIN_Z + 3;
            boolean aroused = st.arousal >= 45f;
            if (nearExit || aroused) {
                st.clenchTicks = nearExit ? 52 : 36;
                st.clenchStrength = nearExit ? 0.95f : 0.72f;
                st.nextReflexClenchTick = now + (nearExit ? 130L : 170L);
                level.playSound(null, visitor.blockPosition(), JRSounds.BODY_CERVIX_DILATE,
                        SoundSource.AMBIENT, 0.52f, 0.84f);
                ServerPlayNetworking.send(visitor, new AscarisVisualEventPayload(
                        AscarisVisualEventPayload.EVENT_BELLY_RUMBLE, visitor.getId(), 1, 0));
                if (!visitor.isShiftKeyDown() && nearExit) {
                    visitor.push(0.0, 0.01, 0.16);
                    visitor.hurtMarked = true;
                    visitor.sendOverlayMessage(Component.literal(
                            "§d刚靠近出口，通道便本能地轻轻一夹，柔软地把你往回裹了半步~♡"));
                }
            }
        }

        boolean clenching = st.clenchTicks > 0;
        // 1. 访客身体所在切片被实时挤开扩张，其它切片缓慢弹性回缩闭合（夹紧时回弹收紧更快！）
        float rebound = (holdLocked || clenching) ? 0.026f : (st.moisture >= 65f || st.afterglowTicks > 0 ? 0.006f : 0.012f);
        for (int i = 0; i < st.sliceStretch.length; i++) {
            int lz = PlayerBodyReproductive.ELASTIC_MIN_Z + i;
            int dist = Math.abs(lz - vLocalZ);
            if (dist <= 1) {
                float gain = moving ? (clenching ? 0.020f : (st.moisture >= 50f ? 0.072f : 0.042f)) : 0.015f;
                st.sliceStretch[i] = Mth.clamp(st.sliceStretch[i] + gain, 0f, 1.0f);
            } else if (st.sliceStretch[i] > 0f) {
                st.sliceStretch[i] = Math.max(0f, st.sliceStretch[i] - rebound);
            }
        }

        // 2. 紧致阴道腔移动阻滞 & 夹紧时的温柔回吸阻力
        if (clenching && !visitor.isShiftKeyDown() && ticks % 6 == 0
                && (zone == PlayerBodyReproductive.Zone.VESTIBULE || zone == PlayerBodyReproductive.Zone.VAGINA)) {
            visitor.push(0.0, 0.0, 0.055 * st.clenchStrength);
            visitor.hurtMarked = true;
        }
        if (zone == PlayerBodyReproductive.Zone.VAGINA && moving) {
            int curIdx = Mth.clamp(vLocalZ - PlayerBodyReproductive.ELASTIC_MIN_Z, 0, st.sliceStretch.length - 1);
            float localStretch = st.sliceStretch[curIdx];
            if (clenching || (localStretch < 0.45f && st.moisture < 45f)) {
                visitor.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 16, clenching ? 1 : 0, true, false, false));
            }
            if (ticks % 22 == 0) {
                float pitch = 0.85f + localStretch * 0.25f + (st.moisture / 100f) * 0.15f;
                level.playSound(null, visitor.blockPosition(), JRSounds.BODY_CERVIX_DILATE,
                        SoundSource.AMBIENT, 0.36f, pitch);
            }
        }

        // 3. 计算 3D 滚动收缩波位置（巅峰浪潮高频波 / 挽留或夹紧向内吞纳波 / 平时轻柔呼吸）
        double waveZ = Double.NaN;
        float waveIntensity = 0f;
        if (st.surgeTicks > 0) {
            double cycle = ((now % 28) / 28.0);
            waveZ = cz + Mth.lerp(cycle, PlayerBodyReproductive.UTERUS_END_Z - 1, PlayerBodyReproductive.ENTRY_Z);
            waveIntensity = 1.0f;
        } else if (holdLocked || clenching) {
            double cycle = ((now % 40) / 40.0);
            waveZ = cz + Mth.lerp(cycle, PlayerBodyReproductive.ENTRY_Z, PlayerBodyReproductive.CERVIX_Z);
            waveIntensity = clenching ? 0.85f : 0.72f;
        }

        PlayerBodyReproductive.updateElasticDeformation(level, slot,
                visitor.getX(), visitor.getY(), visitor.getZ(),
                st.sliceStretch, st.moisture, st.arousal, p.isPregnant(), holdLocked,
                clenching ? st.clenchStrength : 0f,
                waveZ, waveIntensity, now);
    }

    /** 宫缩波经过时在访客后方/两侧形成真实向内收缩的活体肌壁环，波过后精确还原为空气，绝不卡人。 */
    private static void updateSqueezedWalls(ServerLevel level, ServerPlayer visitor, RebirthState rebirth) {
        restoreSqueezedWalls(level, rebirth);
        int cx = BodyRegionData.centerX(rebirth.slot);
        int cz = BodyRegionData.centerZ(rebirth.slot);
        int waveZ = Math.min(cz + PlayerBodyReproductive.UTERUS_CENTER_Z,
                Math.max(cz + PlayerBodyReproductive.ENTRY_Z + 2, (int) Math.floor(visitor.getZ()) + 2));
        Block wallBlock = (waveZ > cz + PlayerBodyReproductive.CERVIX_Z)
                ? JRBlocks.BODY_MYOMETRIUM : JRBlocks.BODY_VAGINAL_MUCOSA;
        AABB safeVisitorBox = visitor.getBoundingBox().inflate(0.6);

        for (int sideX : new int[]{-2, 2}) {
            for (int dy = 1; dy <= 3; dy++) {
                BlockPos pos = new BlockPos(cx + sideX, BodyWorld.FLOOR_Y + dy, waveZ);
                if (!level.hasChunkAt(pos) || !level.getBlockState(pos).isAir()) continue;
                if (safeVisitorBox.intersects(new AABB(pos))) continue;
                level.setBlock(pos, wallBlock.defaultBlockState(), Block.UPDATE_CLIENTS);
                rebirth.squeezedWallBlocks.add(pos);
            }
        }
    }

    private static void restoreSqueezedWalls(ServerLevel level, RebirthState rebirth) {
        for (BlockPos pos : rebirth.squeezedWallBlocks) {
            if (!level.hasChunkAt(pos)) continue;
            var cur = level.getBlockState(pos);
            if (cur.is(JRBlocks.BODY_VAGINAL_MUCOSA) || cur.is(JRBlocks.BODY_MYOMETRIUM)) {
                level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        rebirth.squeezedWallBlocks.clear();
    }

    /** Unbirth 核心循环：三段式回胎演化 + 羊膜光茧粒子 + 外界宿主移动/受伤实时同步 + 挽留向内吸吮。 */
    private static void tickUnbirthLoop(ServerLevel level, long slot, ServerPlayer visitor, ServerPlayer host,
                                        ReproductiveState st, PlayerBodyReproductive.Zone zone, int ticks) {
        UnbirthVisitorState u = UNBIRTH_STATES.computeIfAbsent(visitor.getUUID(), k -> new UnbirthVisitorState());

        // 1. 子宫腔内回胎演化（静静蜷缩潜行时速度加倍）
        if (zone == PlayerBodyReproductive.Zone.UTERUS && ticks % 20 == 0) {
            float gain = visitor.isShiftKeyDown() ? 3.5f : 1.4f;
            if (st.afterglowTicks > 0) gain += 1.2f;
            u.regression = Mth.clamp(u.regression + gain, 0f, 100f);

            int curStage = u.stage();
            if (curStage > u.announcedStage) {
                u.announcedStage = curStage;
                level.playSound(null, visitor.blockPosition(), JRSounds.BODY_WOMB_HEARTBEAT, SoundSource.AMBIENT, 0.8f, 0.90f);
                if (curStage == 1) {
                    visitor.sendSystemMessage(Component.literal(
                            "§d§l[羊膜包裹♡] §f一层暖光流转的半透明羊膜光茧将你温柔包覆起来，失重漂浮在沉缓心跳中~（此时经再分娩诞生将获得临时新生缩小姿态）"));
                    host.sendOverlayMessage(Component.literal(
                            "§d你感觉小腹暖意更浓了，§f" + visitor.getName().getString() + " §d正安静裹在羊膜里呢♡"));
                } else if (curStage == 2) {
                    visitor.sendSystemMessage(Component.literal(
                            "§d§l[深度回胎♡] §f你完全蜷进温暖的胎内摇篮啦！可用 §e/body peek§f（或潜行右键子宫底神经丛）偷看外界、§e/body bless§f 守护宿主、潜行右键内膜「胎内安眠」，再分娩后将触发「迷你新生蜕变」~♡"));
                    host.sendSystemMessage(Component.literal(
                            "§d§l[深度怀胎共鸣♡] §f§f" + visitor.getName().getString() + " §f已深深蜷进你的子宫摇篮里！试试 §e/body pat §f摸摸小腹，或 §e/body birth §f把 TA 重新生出来吧♡"));
                }
            }
        }

        // 2. 羊膜包裹 / 深度回胎视觉光茧 + 失重摇篮 + 负面效果净化
        int stage = u.stage();
        if (stage >= 1 && zone == PlayerBodyReproductive.Zone.UTERUS) {
            if (ticks % 20 == 0) {
                visitor.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 35, 0, true, false, false));
            }
            if (ticks % 60 == 0) {
                clearNegativeEffects(visitor);
                if (visitor.getHealth() < visitor.getMaxHealth()) visitor.heal(stage >= 2 ? 1.5f : 0.75f);
            }
            if (ticks % 6 == 0) {
                double baseAngle = ticks * 0.22;
                int ringPoints = stage >= 2 ? 4 : 2;
                for (int i = 0; i < ringPoints; i++) {
                    double a = baseAngle + i * (Math.PI * 2.0 / ringPoints);
                    double rx = visitor.getX() + Math.cos(a) * 0.85;
                    double rz = visitor.getZ() + Math.sin(a) * 0.85;
                    double ry = visitor.getY() + 0.9 + Math.sin(baseAngle * 0.7 + i) * 0.55;
                    level.sendParticles(stage >= 2 ? OVARY_GOLD : WARM_PEACH, rx, ry, rz, 1, 0, 0, 0, 0);
                }
            }
        }

        // 3. 外界宿主移动/跳跃/受伤实时传导入子宫内！
        if (ticks % 10 == 0) {
            float curHostHp = host.getHealth();
            if (u.lastHostHealth > 0f && curHostHp < u.lastHostHealth - 0.5f) {
                // 宿主受伤 -> 子宫瞬间保护性紧缩 + 警报提示
                ServerPlayNetworking.send(visitor, new AscarisVisualEventPayload(
                        AscarisVisualEventPayload.EVENT_BELLY_RUMBLE, visitor.getId(), 3, 0));
                level.playSound(null, visitor.blockPosition(), JRSounds.BODY_WOMB_CONTRACTION, SoundSource.AMBIENT, 0.72f, 1.15f);
                visitor.sendOverlayMessage(Component.literal(
                        "§c外面的 " + host.getName().getString() + " 受伤了！子宫壁本能收紧护着你（输入 §e/body bless §c可传守护护盾）！"));
            }
            u.lastHostHealth = curHostHp;

            if (!Double.isNaN(u.lastHostX)) {
                double dx = host.getX() - u.lastHostX;
                double dy = host.getY() - u.lastHostY;
                double dz = host.getZ() - u.lastHostZ;
                double horizDistSq = dx * dx + dz * dz;
                if ((horizDistSq > 1.8 || Math.abs(dy) > 0.75) && ticks % 30 == 0) {
                    // 宿主疾跑/跳跃 -> 子宫内柔和晃动
                    ServerPlayNetworking.send(visitor, new AscarisVisualEventPayload(
                            AscarisVisualEventPayload.EVENT_BELLY_RUMBLE, visitor.getId(), 1, 0));
                    if (!visitor.isShiftKeyDown()) {
                        visitor.push(0.0, dy > 0.5 ? 0.08 : 0.0, 0.0);
                        visitor.hurtMarked = true;
                    }
                }
            }
            u.lastHostX = host.getX();
            u.lastHostY = host.getY();
            u.lastHostZ = host.getZ();
        }

        // 4. 挽留模式下的温柔向内吸吮力（将试图走出阴道腔的访客轻轻卷回深处，潜行可抓紧抵抗）
        if (isHoldActivelyLocked(slot) && !visitor.isShiftKeyDown() && ticks % 6 == 0
                && (zone == PlayerBodyReproductive.Zone.VESTIBULE
                || zone == PlayerBodyReproductive.Zone.VAGINA
                || zone == PlayerBodyReproductive.Zone.FORNIX)) {
            visitor.push(0.0, 0.0, 0.075);
            visitor.hurtMarked = true;
        }
    }

    private static void clearNegativeEffects(ServerPlayer player) {
        player.removeEffect(MobEffects.POISON);
        player.removeEffect(MobEffects.WITHER);
        player.removeEffect(MobEffects.SLOWNESS);
        player.removeEffect(MobEffects.WEAKNESS);
        player.removeEffect(MobEffects.MINING_FATIGUE);
        player.removeEffect(MobEffects.HUNGER);
        player.removeEffect(MobEffects.NAUSEA);
    }

    private static void spawnAnatomyParticles(ServerLevel level, long slot, ServerPlayer visitor,
                                              Pregnant p, PlayerBodyReproductive.Zone zone) {
        int cx = BodyRegionData.centerX(slot);
        int cz = BodyRegionData.centerZ(slot);
        level.sendParticles(WARM_PEACH,
                visitor.getX() + (visitor.getRandom().nextDouble() - 0.5) * 4.5,
                visitor.getY() + 0.6 + visitor.getRandom().nextDouble() * 2.2,
                visitor.getZ() + (visitor.getRandom().nextDouble() - 0.5) * 4.5,
                2, 0.25, 0.2, 0.25, 0.01);

        // 孕期多胎暖光胎动光球（按宿主胎数在羊水上方柔和律动）
        if (p.isPregnant() && zone == PlayerBodyReproductive.Zone.UTERUS) {
            int babies = Mth.clamp(p.getBabyCount(), 1, 4);
            double phase = level.getGameTime() * 0.06;
            for (int i = 0; i < babies; i++) {
                double angle = phase + (i * Math.PI * 2.0 / babies);
                double radius = babies == 1 ? 0.5 : 2.1;
                double fx = cx + 0.5 + Math.cos(angle) * radius;
                double fz = cz + PlayerBodyReproductive.UTERUS_CENTER_Z + 0.5 + Math.sin(angle) * radius;
                double fy = BodyWorld.FLOOR_Y + 1.5 + Math.sin(phase * 1.5 + i) * 0.35;
                level.sendParticles(OVARY_GOLD, fx, fy, fz, 5, 0.35, 0.35, 0.35, 0.01);
                level.sendParticles(ParticleTypes.HEART, fx, fy + 0.35, fz, 1, 0.15, 0.15, 0.15, 0.01);
            }
        }

        // 排卵期：双侧卵巢视窗金粉发光卵泡微粒
        if (p.hasUterus() && !p.isPregnant() && p.getCurrentCycle() == Pregnant.MenstruationCycle.OVULATION) {
            for (int sign : new int[]{-1, 1}) {
                double ox = cx + sign * PlayerBodyReproductive.OVARY_ABS_X + 0.5;
                double oz = cz + PlayerBodyReproductive.OVARY_Z + 0.5;
                if (visitor.distanceToSqr(ox, PlayerBodyReproductive.TUBE_CORNUA_Y + 2, oz) < 28 * 28) {
                    level.sendParticles(OVARY_GOLD, ox, PlayerBodyReproductive.TUBE_CORNUA_Y + 2.0, oz,
                            5, 0.9, 0.8, 0.9, 0.02);
                }
            }
        }

        // 多囊卵巢：珍珠样小囊泡粒子
        if (p.isPCOS() && (zone == PlayerBodyReproductive.Zone.LEFT_OVARY || zone == PlayerBodyReproductive.Zone.RIGHT_OVARY)) {
            level.sendParticles(PCOS_PEARL, visitor.getX(), visitor.getY() + 1.0, visitor.getZ(),
                    8, 1.1, 0.8, 1.1, 0.01);
        }

        // 宫外孕：右侧输卵管壶腹部异常警示脉动
        if (p.isEctopicPregnancy()) {
            double ex = cx + PlayerBodyReproductive.ECTOPIC_X + 0.5;
            double ez = cz + PlayerBodyReproductive.ECTOPIC_Z + 0.5;
            if (visitor.distanceToSqr(ex, PlayerBodyReproductive.TUBE_CORNUA_Y + 2, ez) < 24 * 24) {
                level.sendParticles(CRIMSON_MENSES, ex, PlayerBodyReproductive.TUBE_CORNUA_Y + 1.8, ez,
                        8, 0.6, 0.5, 0.6, 0.03);
            }
        }
    }

    private static void boostHostDesireAndLubrication(ServerPlayer host, int desireDelta, int lubTicks, int lubAmp) {
        if ((Object) host instanceof Sexual sexual) {
            sexual.increaseSexualDesire(desireDelta);
        }
        host.addEffect(new MobEffectInstance(JREffects.Companion.getLUBRICATING_EFFECT(), lubTicks, lubAmp, true, false, true));
    }

    private static void syncCervixAutoClose(ServerLevel level, long slot, long gameTime) {
        CervixState cs = CERVIX_STATES.get(slot);
        if (cs == null || cs.openUntilTick == 0 || gameTime < cs.openUntilTick) return;
        BlockPos center = PlayerBodyReproductive.cervixCenter(slot);
        if (!level.hasChunkAt(center)) return;
        if (!isCervixOpen(level, slot)) {
            cs.openUntilTick = 0;
            return;
        }
        AABB passage = PlayerBodyReproductive.cervixOpening(slot).inflate(0.25, 0.0, 0.6);
        if (!level.getEntitiesOfClass(LivingEntity.class, passage, e -> !e.isSpectator()).isEmpty()) {
            cs.openUntilTick = gameTime + 30;
            return;
        }
        cs.openUntilTick = 0;
        setCervixOpen(level, slot, false);
        level.playSound(null, center, JRSounds.BODY_CERVIX_DILATE, SoundSource.AMBIENT, 0.45f, 0.78f);
    }

    static void setCervixOpen(ServerLevel level, long slot, boolean open) {
        AABB bounds = PlayerBodyReproductive.cervixOpening(slot);
        for (BlockPos pos : BlockPos.betweenClosed(bounds.deflate(0.5))) {
            var state = level.getBlockState(pos);
            if (state.is(JRBlocks.BODY_CERVIX) && state.getValue(CervixBlock.OPEN) != open) {
                level.setBlock(pos, state.setValue(CervixBlock.OPEN, open), Block.UPDATE_CLIENTS);
            }
        }
    }

    private static int requiredCervixTouches(Pregnant p, ReproductiveState st) {
        if (st.arousal >= 60f) return 1;
        if (p.isPregnant()) return 3;
        return switch (p.getCurrentCycle()) {
            case OVULATION -> 1;
            case LUTEINIZATION -> 3;
            case FOLLICLE, MENSTRUATION, NONE -> 2;
        };
    }

    private static boolean isWading(ServerLevel level, ServerPlayer visitor, BlockPos feet, DigestiveFluid fluid) {
        if (level.getFluidState(feet).is(fluid)) {
            return visitor.getY() <= feet.getY() + fluid.getOwnHeight(fluid.defaultFluidState()) + 0.15;
        }
        return level.getFluidState(feet.below()).is(fluid) && visitor.getY() <= feet.getY() + 0.08;
    }

    /** 构建生殖道专属实时生理与反应 ActionBar（分区 + 敏感度 + 湿润度 + 周期/孕期/浪潮状态）。 */
    public static Component buildActionBar(ServerPlayer visitor, ServerPlayer host, long slot) {
        Pregnant p = (Pregnant) (Object) host;
        ReproductiveState st = stateFor(slot, host);
        PlayerBodyReproductive.Zone zone = PlayerBodyReproductive.zoneAt(slot, visitor.getX(), visitor.getZ());
        StringBuilder sb = new StringBuilder("§d[").append(host.getName().getString())
                .append(" · ").append(zone.label).append("] ");

        if (st.surgeTicks > 0) {
            sb.append("§d§l♡ 巅峰律动浪潮 ♡ §7| ");
        } else if (st.afterglowTicks > 0) {
            sb.append("§d暖融余韵 §7| ");
        }
        if (st.holdMode) {
            sb.append(isHoldActivelyLocked(slot) ? "§c[挽留中] " : "§a[挽留松弛] ");
        } else if (st.clenchTicks > 0) {
            sb.append("§d[夹紧中] ");
        }
        UnbirthVisitorState u = UNBIRTH_STATES.get(visitor.getUUID());
        if (u != null && (zone == PlayerBodyReproductive.Zone.UTERUS || u.regression >= 10f)) {
            sb.append("§6").append(u.stageLabel()).append(" ").append(Math.round(u.regression)).append("% §7| ");
        }
        int stretchPct = getLocalStretchPercent(slot, visitor.getZ());
        String tightLabel = stretchPct >= 70 ? "§a宽润" : stretchPct >= 35 ? "§e微张" : "§c紧致";
        sb.append(tightLabel).append("(").append(stretchPct).append("%) §7| ");
        sb.append("§d敏感 ").append(Math.round(st.arousal)).append("% §7| §b湿润 ").append(Math.round(st.moisture)).append("% §7| ");

        if (!p.hasUterus()) {
            sb.append("§7无子宫");
        } else if (p.isPregnant()) {
            int daysLeft = Math.max(0, p.getPregnant() / (20 * 60 * 20));
            sb.append("§e孕期(").append(daysLeft).append("天/").append(Math.max(1, p.getBabyCount())).append("胎)");
        } else {
            sb.append("§d").append(p.getCurrentCycle().text);
        }
        if (p.isUterineCold()) {
            sb.append(" §b[宫寒]");
        }
        return Component.literal(sb.toString());
    }
}
