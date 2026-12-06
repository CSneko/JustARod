package org.cneko.justarod.body;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.cneko.justarod.ascaris.AscarisInfectionController;
import org.cneko.justarod.block.JRBlocks;
import org.cneko.justarod.block.body.CapillaryNetworkBlock;
import org.cneko.justarod.block.body.EpiglottisBlock;
import org.cneko.justarod.block.body.VocalCordBlock;
import org.cneko.justarod.effect.JREffects;
import org.cneko.justarod.entity.Pregnant;
import org.cneko.justarod.sound.JRSounds;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 玩家宿主体内「呼吸系统与双肺」实时生理与气流引擎：
 * <ul>
 *   <li>同步宿主静息/奔跑/发情/受伤时的真实呼吸频率（15～32 次/分）与 I:E 吸呼比（约 1 : 1.3）；</li>
 *   <li>同步宿主潜水屏气（Apnea）：停止气流、血氧饱和度 SpO₂ 缓慢下降、肺毛细血管网方块实时由鲜红动脉血暗化为紫红静脉血，换气出水时触发深吸气回氧；</li>
 *   <li>同步宿主吞咽反射：宿主外界进食瞬间自动闭合会厌软骨阀 3.5 秒（70 tick）防误吸；</li>
 *   <li>支持物理吸/呼气流推进（潜行抓壁抗风）、气管隆突/声带咳嗽反射、纤毛清除、肺泡毛细血管换气交互、左肺心切迹实时心音、以及膈肌打嗝反射。</li>
 * </ul>
 */
public final class PlayerBodyLungsTick {
    /** 吞咽反射导致会厌闭合的持续时间（70 tick ≈ 3.5 秒，覆盖吞咽食团通过咽喉全程） */
    public static final int SWALLOW_CLOSE_TICKS = 70;
    /** 真实生理吸呼比：吸气占呼吸周期 43%，呼气占 57%（I:E ≈ 1 : 1.33） */
    private static final double INHALE_FRACTION = 0.43;

    private static final DustParticleOptions OXYGEN_MOTE = new DustParticleOptions(0xA6F2FF, 0.85f);
    private static final DustParticleOptions CO2_MIST = new DustParticleOptions(0xE8D8D8, 0.90f);
    private static final DustParticleOptions ARTERIAL_RED = new DustParticleOptions(0xFF4B6E, 0.95f);
    private static final DustParticleOptions VENOUS_PURPLE = new DustParticleOptions(0x7B2858, 0.95f);
    private static final DustParticleOptions CILIA_GOLD = new DustParticleOptions(0xFFE4A8, 0.75f);

    private static final Map<Long, LungState> SLOT_STATES = new ConcurrentHashMap<>();
    private static final Map<UUID, VisitorCooldowns> VISITOR_COOLDOWNS = new ConcurrentHashMap<>();

    private static final class LungState {
        long lastTickTime = -1;
        long epiglottisClosedUntil = 0;
        double phase = 0.0; // 0..1 连续呼吸相位
        boolean inhaling = true;
        boolean apnea = false;
        float spo2 = 99.0f; // 动脉血氧饱和度 (%)
        int lastCapillaryLevel = 3;
        int bpm = 15; // 呼吸频率 (次/分)
        float irritation = 0.0f; // 气道刺激度 (0..100)
        int coughTicks = 0;
        long lastCoughTick = -200;
        long lastHeartbeatSoundTick = -120;
        long lastHeartbeatPulseTick = -100;
        boolean gaspPending = false;
    }

    private static final class VisitorCooldowns {
        long nextGasExchange = 0;
        long nextCilia = 0;
        long nextHiccup = 0;
        long nextVocal = 0;
        int vocalNoteIdx = 0;
    }

    private PlayerBodyLungsTick() { }

    private static LungState stateOf(long slot) {
        return SLOT_STATES.computeIfAbsent(slot, k -> new LungState());
    }

    private static VisitorCooldowns cooldownsOf(UUID visitorId) {
        return VISITOR_COOLDOWNS.computeIfAbsent(visitorId, k -> new VisitorCooldowns());
    }

    public static void clearSlot(long slot) {
        SLOT_STATES.remove(slot);
    }

    public static void clearVisitor(UUID visitorId) {
        VISITOR_COOLDOWNS.remove(visitorId);
    }

    public static float getSpo2(long slot) {
        return stateOf(slot).spo2;
    }

    public static int getRespiratoryRate(long slot) {
        return stateOf(slot).bpm;
    }

    public static boolean isInhaling(long slot) {
        return stateOf(slot).inhaling;
    }

    public static boolean isApnea(long slot) {
        return stateOf(slot).apnea;
    }

    public static boolean isEpiglottisClosed(long slot, long gameTime) {
        return gameTime < stateOf(slot).epiglottisClosedUntil;
    }

    /** 宿主外界吃完食物瞬间：触发吞咽反射，迅速盖合会厌软骨阀防止食团呛入气管！ */
    public static void onHostSwallowed(ServerLevel bodyLevel, long slot) {
        long time = bodyLevel.getGameTime();
        LungState st = stateOf(slot);
        st.epiglottisClosedUntil = time + SWALLOW_CLOSE_TICKS;
        syncEpiglottisBlocks(bodyLevel, slot, false, true);
    }

    /** 每 tick 驱动访客所在的呼吸系统生理状态（保证每个槽位每 tick 仅推进一次相位） */
    public static void tickVisitor(ServerLevel bodyLevel, ServerPlayer visitor, ServerPlayer host, long slot) {
        long time = bodyLevel.getGameTime();
        LungState st = stateOf(slot);
        boolean inLungs = PlayerBodyLungs.isInRespiratoryRegion(slot, visitor.getX(), visitor.getZ());

        // 无论访客在咽喉还是肺部，只要距离会厌较近就同步会厌开关状态
        BlockPos epiCenter = PlayerBodyLungs.epiglottisCenter(slot);
        if (time % 2 == 0 && epiCenter.distToCenterSqr(visitor.position()) < 28 * 28) {
            boolean shouldBeOpen = time >= st.epiglottisClosedUntil;
            syncEpiglottisBlocks(bodyLevel, slot, shouldBeOpen, false);
        }

        if (!inLungs) return;

        // 每个槽位每游戏刻推进一次全局呼吸生理状态
        boolean phaseFlippedToInhale = false;
        boolean phaseFlippedToExhale = false;
        if (st.lastTickTime != time) {
            st.lastTickTime = time;
            int targetBpm = computeHostRespiratoryRate(host);
            st.bpm = targetBpm;

            boolean hostApnea = host.getAirSupply() < host.getMaxAirSupply() - 10;
            if (st.apnea && !hostApnea) {
                // 宿主刚从水下换气浮出：触发深吸气回氧浪潮！
                st.gaspPending = true;
                st.phase = 0.02;
                st.inhaling = true;
                phaseFlippedToInhale = true;
            }
            st.apnea = hostApnea;

            if (st.coughTicks > 0) {
                st.coughTicks--;
            }

            if (st.apnea) {
                // 屏气/潜水：呼吸气流暂停，动脉血氧随宿主剩余氧气逐步下降
                float airFrac = Mth.clamp((float) host.getAirSupply() / Math.max(1, host.getMaxAirSupply()), 0.0f, 1.0f);
                float targetSpo2 = 64.0f + airFrac * 34.0f;
                st.spo2 = Mth.clamp(st.spo2 + (targetSpo2 - st.spo2) * 0.045f - (airFrac < 0.2f ? 0.08f : 0.0f), 60.0f, 100.0f);
            } else {
                // 推进连续呼吸周期相位（每分钟 targetBpm 次 → 每周期 1200 / targetBpm tick）
                double cycleTicks = Math.max(36.0, 1200.0 / targetBpm);
                st.phase += 1.0 / cycleTicks;
                if (st.phase >= 1.0) st.phase -= 1.0;
                boolean nowInhaling = st.phase < INHALE_FRACTION;
                if (nowInhaling && !st.inhaling) phaseFlippedToInhale = true;
                if (!nowInhaling && st.inhaling) phaseFlippedToExhale = true;
                st.inhaling = nowInhaling;

                float restTarget = host.hasEffect(MobEffects.POISON) ? 94.0f
                        : host.isOnFire() ? 93.0f : 99.0f;
                float recoverRate = st.gaspPending ? 0.14f : 0.035f;
                st.spo2 = Mth.clamp(st.spo2 + (restTarget - st.spo2) * recoverRate, 60.0f, 100.0f);
                if (st.spo2 >= 96.0f) st.gaspPending = false;
            }

            // 气道刺激度自然衰减 & 外界烟雾/蛔虫幼虫肺移行微弱刺激
            float irritationDecay = 0.16f;
            if (host.isOnFire()) {
                st.irritation = Math.min(100.0f, st.irritation + 0.35f);
            } else {
                Pregnant p = (Pregnant) (Object) host;
                int ascStage = AscarisInfectionController.stageOf(p.getAscaris());
                if (ascStage == 1 || ascStage == 2) {
                    // 科学彩蛋（Löffler 综合征）：蛔虫 I~II 期幼虫经血行移行至肺泡，带来轻微气道痒感
                    st.irritation = Math.min(85.0f, st.irritation + 0.04f);
                } else {
                    st.irritation = Math.max(0.0f, st.irritation - irritationDecay);
                }
            }

            // 同步肺泡毛细血管网方块血氧色泽（OXYGENATED 0..3）
            int capLevel = capillaryLevelForSpo2(st.spo2);
            if (capLevel != st.lastCapillaryLevel && time % 10 == 0) {
                st.lastCapillaryLevel = capLevel;
                syncCapillaryBlocks(bodyLevel, slot, capLevel);
            }
        }

        PlayerBodyLungs.Zone zone = PlayerBodyLungs.zoneAt(slot, visitor.getX(), visitor.getZ());

        // 1. 呼吸换相声景与深吸气提示
        if (phaseFlippedToInhale && !st.apnea) {
            float vol = zone.isConductingAirway() ? 0.55f : 0.42f;
            float pitch = Mth.clamp(0.88f + (st.bpm - 15) * 0.012f, 0.85f, 1.22f);
            bodyLevel.playSound(null, visitor.blockPosition(), JRSounds.BODY_LUNG_INHALE, SoundSource.AMBIENT, vol, pitch);
            if (st.gaspPending) {
                visitor.sendOverlayMessage(Component.literal("§b[深吸气换气↑] §f宿主浮出水面大口吸气，清凉的富氧洪流涌入双肺！"));
            }
        } else if (phaseFlippedToExhale && !st.apnea) {
            float vol = zone.isConductingAirway() ? 0.50f : 0.38f;
            float pitch = Mth.clamp(0.90f + (st.bpm - 15) * 0.010f, 0.85f, 1.18f);
            bodyLevel.playSound(null, visitor.blockPosition(), JRSounds.BODY_LUNG_EXHALE, SoundSource.AMBIENT, vol, pitch);
        }

        // 2. 气管隆突（Carina）高度敏感：高速冲撞/奔跑踩过隆突会累积咳嗽刺激！
        if (zone == PlayerBodyLungs.Zone.CARINA && visitor.isSprinting() && time % 10 == 0) {
            st.irritation = Math.min(100.0f, st.irritation + 24.0f);
            if (st.irritation >= 100.0f && time - st.lastCoughTick >= 80) {
                triggerCoughReflex(bodyLevel, slot, host, List.of(visitor), false,
                        "§e[气管隆突咳嗽反射！] §f你在极度敏感的气管隆突上跑动，诱发了一阵猛烈的保护性咳嗽！");
            }
        }

        // 3. 物理呼吸气流推进与 O₂ / CO₂ 气体粒子流
        if (st.coughTicks > 0) {
            applyCoughAirflow(bodyLevel, visitor, slot, st.coughTicks);
        } else if (!st.apnea && time % 5 == 0) {
            applyBreathingAirflowAndParticles(bodyLevel, visitor, slot, st, zone);
        } else if (st.apnea && time % 16 == 0) {
            // 屏气低氧期：肺泡内漂浮暗紫脱氧微粒
            bodyLevel.sendParticles(VENOUS_PURPLE,
                    visitor.getX() + (visitor.getRandom().nextDouble() - 0.5) * 3.5,
                    visitor.getY() + 0.8 + visitor.getRandom().nextDouble() * 1.6,
                    visitor.getZ() + (visitor.getRandom().nextDouble() - 0.5) * 3.5,
                    4, 0.4, 0.3, 0.4, 0.01);
        }

        // 4. 左肺「心切迹（Cardiac Notch）」专属实时心搏声景（心搏粒子按真实心率搏动，心音按 4.5s 周期无叠音播放）
        if (zone == PlayerBodyLungs.Zone.CARDIAC_NOTCH || zone == PlayerBodyLungs.Zone.LEFT_SUPERIOR_LOBE) {
            int heartPeriod = computeHeartPeriodTicks(host);
            BlockPos heartWall = PlayerBodyLungs.cardiacWindowPos(slot);
            boolean rightBesideHeart = zone == PlayerBodyLungs.Zone.CARDIAC_NOTCH;
            if (time - st.lastHeartbeatSoundTick >= Math.max(72, heartPeriod * 5)) {
                st.lastHeartbeatSoundTick = time;
                bodyLevel.playSound(null, heartWall, JRSounds.BODY_WOMB_HEARTBEAT, SoundSource.AMBIENT,
                        rightBesideHeart ? 0.85f : 0.40f,
                        Mth.clamp(1.22f - heartPeriod * 0.012f, 0.90f, 1.20f));
            }
            if (rightBesideHeart && time - st.lastHeartbeatPulseTick >= heartPeriod) {
                st.lastHeartbeatPulseTick = time;
                bodyLevel.sendParticles(ARTERIAL_RED,
                        heartWall.getX() - 0.5, heartWall.getY() + 0.5, heartWall.getZ() + 0.5,
                        8, 0.25, 0.6, 0.8, 0.02);
            }
        }

        // 5. 肺泡区持续富氧滋养 / 严重低氧提醒
        if (zone.isAlveolar() && time % 40 == 0) {
            if (st.spo2 >= 94.0f) {
                visitor.setAirSupply(visitor.getMaxAirSupply());
            } else if (st.spo2 < 74.0f && !visitor.isCreative() && !visitor.isSpectator()) {
                visitor.sendOverlayMessage(Component.literal(
                        "§c[肺泡低氧 SpO₂ " + Math.round(st.spo2) + "%] §7宿主正在水下屏气！右键发光的肺毛细血管网可紧急助氧换气！"));
            }
        }

        // 6. 宿主在烟雾/火焰中时向气管飘入淡淡烟雾微粒
        if (host.isOnFire() && time % 12 == 0) {
            bodyLevel.sendParticles(ParticleTypes.SMOKE,
                    visitor.getX() + (visitor.getRandom().nextDouble() - 0.5) * 2.5,
                    visitor.getY() + 1.2,
                    visitor.getZ() + (visitor.getRandom().nextDouble() - 0.5) * 2.5,
                    4, 0.35, 0.25, 0.35, 0.02);
        }
    }

    private static void applyBreathingAirflowAndParticles(ServerLevel level, ServerPlayer visitor, long slot,
                                                          LungState st, PlayerBodyLungs.Zone zone) {
        Vec3 inhaleDir = PlayerBodyLungs.airflowInhaleDirection(slot, visitor.getX(), visitor.getZ());
        Vec3 flowDir = st.inhaling ? inhaleDir : inhaleDir.scale(-1.0);
        // 粒子可视化：吸气为清凉富氧 O₂ 微粒流，呼气为温润 CO₂ 水汽微粒流
        DustParticleOptions dust = st.inhaling ? OXYGEN_MOTE : CO2_MIST;
        double px = visitor.getX() - flowDir.x * 1.4 + (visitor.getRandom().nextDouble() - 0.5) * 1.6;
        double py = visitor.getY() + 0.7 + visitor.getRandom().nextDouble() * 1.2;
        double pz = visitor.getZ() - flowDir.z * 1.4 + (visitor.getRandom().nextDouble() - 0.5) * 1.6;
        level.sendParticles(dust, px, py, pz, zone.isAlveolar() ? 4 : 3, 0.35, 0.25, 0.35, 0.02);

        // 在肺泡区额外渲染气体跨膜弥散粒子（O₂ 入血 / CO₂ 呼出）
        if (zone.isAlveolar() && level.getGameTime() % 10 == 0) {
            level.sendParticles(st.spo2 >= 85.0f ? ARTERIAL_RED : VENOUS_PURPLE,
                    visitor.getX() + (visitor.getRandom().nextDouble() - 0.5) * 4.0,
                    visitor.getY() + 1.0 + visitor.getRandom().nextDouble() * 2.0,
                    visitor.getZ() + (visitor.getRandom().nextDouble() - 0.5) * 4.0,
                    3, 0.4, 0.3, 0.4, 0.01);
        }

        // 仅在导气部（喉、气管、主支气管）施加轻柔物理气流推力；潜行（Shift）可抓稳气道壁完全抵抗
        if (!zone.isConductingAirway() || visitor.isShiftKeyDown() || visitor.isCreative() || visitor.isSpectator()) {
            return;
        }
        // 连续性方程：越狭窄的支气管（如左主支气管）或呼吸急促时流速略高，但保持温和不干扰正常步行
        double rateFactor = Mth.clamp(st.bpm / 18.0, 0.85, 1.65);
        double narrowFactor = (zone == PlayerBodyLungs.Zone.LEFT_MAIN_BRONCHUS || zone == PlayerBodyLungs.Zone.LARYNX) ? 1.18 : 1.0;
        double strength = (st.inhaling ? 0.055 : 0.048) * rateFactor * narrowFactor;
        if (st.gaspPending && st.inhaling) strength *= 1.65;
        visitor.push(flowDir.x * strength, Math.max(-0.02, flowDir.y * strength * 0.5), flowDir.z * strength);
        visitor.hurtMarked = true;
    }

    private static void applyCoughAirflow(ServerLevel level, ServerPlayer visitor, long slot, int remainingTicks) {
        if (remainingTicks % 2 != 0) return;
        Vec3 exhaleDir = PlayerBodyLungs.airflowInhaleDirection(slot, visitor.getX(), visitor.getZ()).scale(-1.0);
        level.sendParticles(ParticleTypes.CLOUD,
                visitor.getX(), visitor.getY() + 0.9, visitor.getZ(),
                4, 0.35, 0.25, 0.35, 0.06);
        if (visitor.isSpectator() || visitor.getAbilities().flying) return;
        double strength = visitor.isShiftKeyDown() ? 0.10 : 0.48;
        Vec3 cur = visitor.getDeltaMovement();
        visitor.setDeltaMovement(cur.x * 0.4 + exhaleDir.x * strength,
                Math.max(cur.y, Math.max(0.08, exhaleDir.y * strength + 0.10)),
                cur.z * 0.4 + exhaleDir.z * strength);
        visitor.hurtMarked = true;
    }

    /** 触发一次完整的咳嗽反射波（可由隆突/声带刺激或宿主 /body cough 发动） */
    public static int triggerCoughReflex(ServerLevel bodyLevel, long slot, ServerPlayer host,
                                         List<ServerPlayer> visitors, boolean fromHostCommand, String visitorMsg) {
        LungState st = stateOf(slot);
        st.coughTicks = 12;
        st.lastCoughTick = bodyLevel.getGameTime();
        st.irritation = Math.max(0.0f, st.irritation - 65.0f);

        // 外界宿主发出真实的咳嗽声与气雾粒子
        if (host.level() instanceof ServerLevel hostLevel) {
            hostLevel.playSound(null, host.blockPosition(), JRSounds.BODY_LUNG_COUGH, SoundSource.PLAYERS, 0.95f, 1.0f);
            Vec3 look = host.getLookAngle();
            hostLevel.sendParticles(ParticleTypes.CLOUD,
                    host.getX() + look.x * 0.5, host.getEyeY() - 0.15, host.getZ() + look.z * 0.5,
                    8, 0.15, 0.12, 0.15, 0.08);
            if (!fromHostCommand) {
                host.sendOverlayMessage(Component.literal("§e「咳咳——！」§7你感觉气管里痒痒的，忍不住咳嗽了一声！"));
            }
        }

        int affected = 0;
        for (ServerPlayer visitor : visitors) {
            affected++;
            bodyLevel.playSound(null, visitor.blockPosition(), JRSounds.BODY_LUNG_COUGH, SoundSource.AMBIENT, 0.95f, 0.92f);
            bodyLevel.sendParticles(ParticleTypes.CLOUD,
                    visitor.getX(), visitor.getY() + 1.0, visitor.getZ(),
                    16, 0.5, 0.4, 0.5, 0.12);

            // 若宿主主动 /body cough，且访客正处于口腔/咽喉/喉口/声带附近且未潜行抓紧，则直接把访客安全咳到宿主体外！
            double dx = visitor.getX() - BodyRegionData.centerX(slot);
            double dz = visitor.getZ() - BodyRegionData.centerZ(slot);
            boolean nearUpperExit = (dz <= 15.5 && dx >= -68.5 && dx <= -50.0);
            if (fromHostCommand && nearUpperExit && !visitor.isShiftKeyDown()) {
                BodyWorld.completeCoughExit(visitor, host);
                continue;
            }
            visitor.sendSystemMessage(Component.literal(visitorMsg));
        }
        return affected;
    }

    /** 右键会厌软骨阀：播报当前呼吸开放/吞咽闭合状态 */
    public static boolean inspectEpiglottis(ServerPlayer visitor, long slot, BlockPos pos) {
        if (!PlayerBodyLungs.isEpiglottisOpening(slot, pos) || pos.distToCenterSqr(visitor.position()) > 25) {
            return false;
        }
        ServerLevel level = (ServerLevel) visitor.level();
        long time = level.getGameTime();
        LungState st = stateOf(slot);
        long remain = Math.max(0, st.epiglottisClosedUntil - time);
        if (remain > 0) {
            long sec = (remain + 19) / 20;
            visitor.sendSystemMessage(Component.translatable("body.player.epiglottis_closed", sec));
        } else {
            visitor.sendSystemMessage(Component.translatable("body.player.epiglottis_open"));
        }
        return true;
    }

    /** 右键喉部真声带：拨动声带发出共鸣音，累积喉部痒感并向外界宿主反馈 */
    public static boolean interactVocalCord(ServerPlayer visitor, ServerPlayer host, long slot, BlockPos pos) {
        ServerLevel level = (ServerLevel) visitor.level();
        long time = level.getGameTime();
        VisitorCooldowns cd = cooldownsOf(visitor.getUUID());
        if (time < cd.nextVocal) return true;
        cd.nextVocal = time + 12;

        float[] scale = { 0.80f, 0.90f, 1.00f, 1.06f, 1.20f, 1.34f };
        float pitch = scale[cd.vocalNoteIdx++ % scale.length];
        for (BlockPos vcPos : PlayerBodyLungs.vocalCordPositions(slot)) {
            BlockState s = level.getBlockState(vcPos);
            if (s.is(JRBlocks.BODY_VOCAL_CORD)) {
                VocalCordBlock.vibrate(level, vcPos, s, pitch);
            }
        }

        LungState st = stateOf(slot);
        st.irritation = Math.min(100.0f, st.irritation + 26.0f);
        host.sendOverlayMessage(Component.literal("§d喉间一阵酥痒共鸣……§f" + visitor.getName().getString() + " §d轻拨了你的声带♪"));
        visitor.sendOverlayMessage(Component.literal("§d♪ 声带在气流中震颤共鸣！§7（过度拨动会诱发咳嗽反射哦）"));

        if (st.irritation >= 100.0f && time - st.lastCoughTick >= 80) {
            triggerCoughReflex(level, slot, host, List.of(visitor), false,
                    "§e[喉部咳嗽反射！] §f声带被反复撩拨，一阵强力咳嗽气流将你向上吹退！");
        }
        return true;
    }

    /** 右键呼吸道纤毛上皮：协助「黏液纤毛清除梯」排尘平复气道刺激 */
    public static boolean interactRespiratoryCilia(ServerPlayer visitor, ServerPlayer host, long slot, BlockPos pos) {
        ServerLevel level = (ServerLevel) visitor.level();
        long time = level.getGameTime();
        VisitorCooldowns cd = cooldownsOf(visitor.getUUID());
        if (time < cd.nextCilia) {
            visitor.sendOverlayMessage(Component.literal("§7纤毛正在节律摆动清理黏液……稍后再试~"));
            return true;
        }
        cd.nextCilia = time + 80;

        LungState st = stateOf(slot);
        st.irritation = Math.max(0.0f, st.irritation - 45.0f);
        level.sendParticles(CILIA_GOLD, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5,
                14, 0.5, 0.3, 0.5, 0.03);
        level.playSound(null, pos, SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, SoundSource.AMBIENT, 0.55f, 1.35f);
        visitor.addEffect(new MobEffectInstance(MobEffects.SPEED, 200, 0, false, true, true));
        visitor.sendOverlayMessage(Component.literal("§a[黏液纤毛清除] §f纤毛整齐向上摆动清除了气道微尘，呼吸更加通畅轻盈！"));
        host.sendOverlayMessage(Component.literal("§b感觉喉咙和气管清爽了许多~"));
        return true;
    }

    /** 右键肺泡毛细血管网：促进肺泡-毛细血管气体交换，为访客与外界宿主同步充氧提神！ */
    public static boolean interactAlveolarCapillary(ServerPlayer visitor, ServerPlayer host, long slot, BlockPos pos) {
        ServerLevel level = (ServerLevel) visitor.level();
        long time = level.getGameTime();
        VisitorCooldowns cd = cooldownsOf(visitor.getUUID());
        if (time < cd.nextGasExchange) {
            visitor.sendOverlayMessage(Component.literal("§b毛细血管正在持续完成 O₂ / CO₂ 弥散交换……"));
            return true;
        }
        cd.nextGasExchange = time + 100;

        LungState st = stateOf(slot);
        st.spo2 = Math.min(100.0f, st.spo2 + 14.0f);
        int capLevel = capillaryLevelForSpo2(st.spo2);
        st.lastCapillaryLevel = capLevel;
        syncCapillaryBlocks(level, slot, capLevel);

        // 访客获得富氧增益
        visitor.setAirSupply(visitor.getMaxAirSupply());
        visitor.heal(1.5f);
        visitor.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 400, 0, false, true, true));
        visitor.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 120, 0, false, true, true));

        // 双向共生：为外界宿主紧急补氧（潜水时救命！）并缓解疲劳
        boolean rescuedBreath = false;
        if (host.getAirSupply() < host.getMaxAirSupply()) {
            host.setAirSupply(Math.min(host.getMaxAirSupply(), host.getAirSupply() + 80));
            rescuedBreath = true;
        }
        Pregnant p = (Pregnant) (Object) host;
        if (p.getFatigue() > 0) {
            p.setFatigue(Math.max(0, p.getFatigue() - 800));
        }

        level.sendParticles(OXYGEN_MOTE, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                16, 0.5, 0.5, 0.5, 0.04);
        level.sendParticles(ARTERIAL_RED, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                12, 0.45, 0.45, 0.45, 0.03);
        level.playSound(null, pos, JRSounds.BODY_LUNG_INHALE, SoundSource.AMBIENT, 0.72f, 1.18f);

        visitor.sendOverlayMessage(Component.literal(
                "§b[肺泡气体交换 ↑] §fO₂ 渗入毛细血管、CO₂ 顺利排出！§a(SpO₂ " + Math.round(st.spo2) + "%，获得富氧舒畅增益)"));
        if (rescuedBreath) {
            host.sendOverlayMessage(Component.literal(
                    "§b[肺内紧急助氧] §f" + visitor.getName().getString() + " §f在你的肺泡里帮你加速换气，胸口一下子顺畅了！"));
        } else {
            host.sendOverlayMessage(Component.literal(
                    "§b一股清新的富氧暖流在胸腔散开，整个人都精神了起来~"));
        }
        return true;
    }

    /** 右键或重踏膈肌穹窿：诱发「膈肌痉挛（打嗝反射 Hiccup）」！ */
    public static boolean interactDiaphragm(ServerPlayer visitor, ServerPlayer host, long slot, BlockPos pos) {
        ServerLevel level = (ServerLevel) visitor.level();
        long time = level.getGameTime();
        VisitorCooldowns cd = cooldownsOf(visitor.getUUID());
        if (time < cd.nextHiccup) return true;
        cd.nextHiccup = time + 50;

        visitor.push(0.0, 0.34, 0.0);
        visitor.hurtMarked = true;
        level.playSound(null, pos, JRSounds.BODY_LUNG_INHALE, SoundSource.AMBIENT, 0.85f, 1.55f);
        level.sendParticles(OXYGEN_MOTE, visitor.getX(), visitor.getY() + 0.4, visitor.getZ(),
                12, 0.45, 0.2, 0.45, 0.05);
        visitor.sendOverlayMessage(Component.literal("§d[膈肌痉挛 · 嗝！] §f膈肌突然猛地向下抽搐了一下，把你轻轻弹了起来~"));

        if (host.level() instanceof ServerLevel hostLevel) {
            hostLevel.playSound(null, host.blockPosition(), SoundEvents.PLAYER_BURP, SoundSource.PLAYERS, 0.45f, 1.65f);
            host.sendOverlayMessage(Component.literal(
                    "§d「嗝——！」§7你的膈肌被里面的 §f" + visitor.getName().getString() + " §7挠得突然打了个小嗝！"));
        }
        return true;
    }

    /** 生成呼吸系统专属实时 ActionBar 生理监护条 */
    public static Component buildActionBar(ServerPlayer visitor, ServerPlayer host, long slot) {
        LungState st = stateOf(slot);
        long time = ((ServerLevel) visitor.level()).getGameTime();
        PlayerBodyLungs.Zone zone = PlayerBodyLungs.zoneAt(slot, visitor.getX(), visitor.getZ());

        String phaseText;
        if (st.coughTicks > 0) {
            phaseText = "§e咳嗽冲气↑↑";
        } else if (st.apnea) {
            phaseText = "§9屏气/潜水";
        } else if (st.inhaling) {
            phaseText = "§b吸气↓(O₂涌入)";
        } else {
            phaseText = "§f呼气↑(CO₂排出)";
        }

        int spo2Int = Math.round(st.spo2);
        String spo2Color = spo2Int >= 94 ? "§a" : spo2Int >= 82 ? "§e" : "§c";

        StringBuilder sb = new StringBuilder("§b[").append(zone.label).append("] ")
                .append(phaseText)
                .append(" §7| ").append(spo2Color).append("SpO₂ ").append(spo2Int).append("%")
                .append(" §7| §f").append(st.bpm).append("次/分");

        if (time < st.epiglottisClosedUntil) {
            sb.append(" §7| §6会厌闭合(吞咽)");
        } else if (zone == PlayerBodyLungs.Zone.CARDIAC_NOTCH) {
            int hr = Math.round(1200.0f / computeHeartPeriodTicks(host));
            sb.append(" §7| §c♥ ").append(hr).append(" bpm");
        } else if (st.irritation >= 45.0f) {
            sb.append(" §7| §e气道发痒 ").append(Math.round(st.irritation)).append("%");
        }
        return Component.literal(sb.toString());
    }

    /** 宿主或访客执行 /body breath 查看实时呼吸生理遥测 */
    public static int inspectBreathStatus(ServerPlayer requester, ServerPlayer host, long slot,
                                          @Nullable ServerLevel bodyLevel, List<ServerPlayer> lungVisitors) {
        LungState st = stateOf(slot);
        int bpm = computeHostRespiratoryRate(host);
        int spo2Int = Math.round(st.spo2);
        String phase = st.apnea ? "屏气/潜水" : st.inhaling ? "吸气相" : "呼气相";
        requester.sendSystemMessage(Component.literal(
                "§b[呼吸生理监护 · " + host.getName().getString() + "] §f频率 §b" + bpm
                        + " 次/分 §7| §fSpO₂ §a" + spo2Int + "% §7| §f相位 §e" + phase
                        + " §7| §f气道刺激 §6" + Math.round(st.irritation) + "%"));
        if (lungVisitors.isEmpty()) {
            requester.sendSystemMessage(Component.literal("§7当前没有访客停留在呼吸道或肺叶内。"));
        } else {
            for (ServerPlayer v : lungVisitors) {
                var z = PlayerBodyLungs.zoneAt(slot, v.getX(), v.getZ());
                requester.sendSystemMessage(Component.literal(
                        "§b  • §f" + v.getName().getString() + " §7位于 §b" + z.label));
            }
        }
        return Math.max(1, lungVisitors.size());
    }

    /** 同步动态会厌软骨阀的开关状态（若门口正站着生物，绝不强行闭合夹人） */
    public static void syncEpiglottisBlocks(ServerLevel level, long slot, boolean open, boolean playSound) {
        BlockPos center = PlayerBodyLungs.epiglottisCenter(slot);
        if (!level.hasChunkAt(center)) return;
        AABB bounds = PlayerBodyLungs.epiglottisOpening(slot);
        if (!open) {
            AABB passage = bounds.deflate(0, 0, 0.35);
            if (!level.getEntitiesOfClass(LivingEntity.class, passage, e -> !e.isSpectator()).isEmpty()) {
                return;
            }
        }
        boolean changed = false;
        for (BlockPos pos : BlockPos.betweenClosed(bounds.deflate(0.5))) {
            BlockState state = level.getBlockState(pos);
            if (state.is(JRBlocks.BODY_EPIGLOTTIS) && state.getValue(EpiglottisBlock.OPEN) != open) {
                level.setBlock(pos, state.setValue(EpiglottisBlock.OPEN, open), Block.UPDATE_CLIENTS);
                changed = true;
            }
        }
        if (changed && playSound) {
            level.playSound(null, center, SoundEvents.SLIME_SQUISH_SMALL, SoundSource.AMBIENT, 0.65f, open ? 1.05f : 0.72f);
        }
    }

    /** 根据血氧饱和度实时刷新肺泡毛细血管网方块的氧合色泽（0 = 紫红脱氧，3 = 鲜红动脉化） */
    public static void syncCapillaryBlocks(ServerLevel level, long slot, int levelValue) {
        int clamped = Mth.clamp(levelValue, 0, 3);
        for (BlockPos pos : PlayerBodyLungs.capillarySamplePositions(slot)) {
            if (!level.hasChunkAt(pos)) continue;
            BlockState state = level.getBlockState(pos);
            if (state.is(JRBlocks.BODY_CAPILLARY_NETWORK)
                    && state.getValue(CapillaryNetworkBlock.OXYGENATED) != clamped) {
                level.setBlock(pos, state.setValue(CapillaryNetworkBlock.OXYGENATED, clamped), Block.UPDATE_CLIENTS);
            }
        }
    }

    public static int capillaryLevelForSpo2(float spo2) {
        if (spo2 >= 94.0f) return 3;
        if (spo2 >= 85.0f) return 2;
        if (spo2 >= 75.0f) return 1;
        return 0;
    }

    /** 根据外界宿主实时状态计算科学的呼吸频率（静息 15 次/分，奔跑/游泳/受伤/发情最高 32 次/分） */
    public static int computeHostRespiratoryRate(ServerPlayer host) {
        int bpm = 15;
        if (host.isSprinting()) bpm += 9;
        if (host.isSwimming()) bpm += 6;
        if (host.getHealth() < host.getMaxHealth() * 0.5f) bpm += 5;
        if (host.hasEffect(JREffects.Companion.getESTRUS_EFFECT())
                || host.hasEffect(JREffects.Companion.getORGASM_EFFECT())) {
            bpm += 7;
        }
        if (host.isOnFire()) bpm += 6;
        Pregnant p = (Pregnant) (Object) host;
        if (p.isPregnant()) bpm += 2; // 孕期耗氧量增加，呼吸略加深加快
        return Mth.clamp(bpm, 12, 32);
    }

    private static int computeHeartPeriodTicks(ServerPlayer host) {
        // 静息 ~72 bpm (17 ticks/beat)，奔跑/发情 ~120 bpm (10 ticks/beat)
        int hr = 72;
        if (host.isSprinting()) hr += 32;
        if (host.getHealth() < host.getMaxHealth() * 0.5f) hr += 18;
        if (host.hasEffect(JREffects.Companion.getESTRUS_EFFECT())
                || host.hasEffect(JREffects.Companion.getORGASM_EFFECT())) {
            hr += 24;
        }
        return Mth.clamp(Math.round(1200.0f / hr), 9, 20);
    }
}
