package org.cneko.justarod.body;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.cneko.justarod.block.JRBlocks;
import org.cneko.justarod.block.body.DigestiveFluid;
import org.cneko.justarod.block.body.ElasticUrotheliumBlock;
import org.cneko.justarod.block.body.UreterOrificeBlock;
import org.cneko.justarod.block.body.UrethralSphincterBlock;
import org.cneko.justarod.entity.Pregnant;
import org.cneko.justarod.packet.AscarisVisualEventPayload;
import org.cneko.justarod.sound.JRSounds;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 玩家宿主体内「膀胱与泌尿道」动态尿动力学与排尿冲刷引擎：
 * <ul>
 *   <li>实时将宿主 {@link Pregnant#getUrination()} 映射为真实尿量（0～550 mL）、液面层高（0～6 格真实流体 {@link DigestiveFluid#URINE}）与符合尿动力学顺应性曲线的膀胱内压（6～65 cmH₂O）；</li>
 *   <li>膀胱内壁与穹顶的 {@link ElasticUrotheliumBlock}（0..4 档）随储尿量实时向外舒展平坦，并在憋尿高压时产生逼尿肌阵发性收缩波；</li>
 *   <li>每数秒驱动左右输尿管口交替蠕动喷射金黄尿液细流（孕期产尿速率 1.5 倍同步加速）；</li>
 *   <li>排尿启动（宿主排尿热键 / {@code /jr urination release} / {@code /body pee} / 4 期失禁 / 访客诱发牵张反射）后，触发完整的「内括约肌协同大开 → 逼尿肌由后顶向膀胱颈波浪式强力挤压收缩 → 液位逐层排空 → 尿道高压金黄急流冲刷」过程，未按住潜行抓壁的访客会被顺流一路冲出宿主体外！</li>
 * </ul>
 */
public final class PlayerBodyBladderTick {
    /** 1 Minecraft 日（24000 tick）对应 100% 满盈膀胱（约 500 mL 功能容量） */
    public static final int FULL_URINATION_TICKS = 20 * 60 * 20;

    private static final DustParticleOptions GOLDEN_URINE = new DustParticleOptions(0xF6D365, 1.0f);
    private static final DustParticleOptions WARM_AMBER = new DustParticleOptions(0xF0A830, 0.9f);
    private static final DustParticleOptions IRRITATION_RED = new DustParticleOptions(0xE85A4F, 0.9f);

    private static final Map<Long, BladderState> SLOT_STATES = new ConcurrentHashMap<>();
    private static final Map<UUID, VisitorCooldowns> VISITOR_COOLDOWNS = new ConcurrentHashMap<>();

    public static final class BladderState {
        long lastTickTime = -1;
        float fillPct = 20.0f;           // 当前显示/模拟的充盈度 (0..100%)
        int pressureCmH2O = 8;           // 真实尿动力学膀胱内压 (cmH₂O)
        int lastFluidLayers = -1;
        boolean lastUrethraStream = false;
        boolean lastHighJet = false;

        // 动态排尿过程状态
        boolean voiding = false;
        boolean voidFromIncontinence = false;
        int voidTicksRemaining = 0;
        int voidTotalTicks = 0;
        float voidStartFillPct = 0.0f;

        // 逼尿肌阵发性尿急收缩波（高充盈憋尿时）
        int spasmTicks = 0;
        long nextSpasmTick = 0;

        // 尿道内括约肌访客手动推开维持时刻
        long manualSphincterOpenUntil = 0;
        int sphincterTouchCount = 0;

        // 输尿管节律喷尿状态
        int ureterPhase = 0;
        int activeUreterSide = 0; // 0 = left, 1 = right
        int ureterActiveTicks = 0;

        // 标记已校验过密闭外壳升级（兼容老存档原地热修）
        boolean airtightChecked = false;
    }

    private static final class VisitorCooldowns {
        long nextDetrusor = 0;
        long nextUreter = 0;
        long nextSphincter = 0;
    }

    private PlayerBodyBladderTick() { }

    static BladderState stateOf(long slot) {
        return SLOT_STATES.computeIfAbsent(slot, k -> new BladderState());
    }

    private static VisitorCooldowns cooldownsOf(UUID id) {
        return VISITOR_COOLDOWNS.computeIfAbsent(id, k -> new VisitorCooldowns());
    }

    public static void clearSlot(long slot) {
        SLOT_STATES.remove(slot);
    }

    public static void clearVisitor(UUID id) {
        VISITOR_COOLDOWNS.remove(id);
    }

    public static boolean isVoiding(long slot) {
        return stateOf(slot).voiding;
    }

    public static float getFillPercent(long slot) {
        return stateOf(slot).fillPct;
    }

    public static int getPressureCmH2O(long slot) {
        return stateOf(slot).pressureCmH2O;
    }

    public static int fillPercentFromHost(Pregnant host) {
        if (host == null) return 0;
        return Mth.clamp((int) Math.round(host.getUrination() * 100.0 / FULL_URINATION_TICKS), 0, 100);
    }

    /** 充盈度 (0..100%) → 膀胱内部真实尿液层高 (0..6 格) */
    public static int fluidLayersForFill(int fillPct) {
        if (fillPct < 10) return 0;
        if (fillPct < 25) return 1;
        if (fillPct < 45) return 2;
        if (fillPct < 65) return 3;
        if (fillPct < 83) return 4;
        if (fillPct < 95) return 5;
        return 6;
    }

    /** 充盈度 (0..100%) → 膀胱移行上皮基础壁厚（空虚时厚折=4，满盈时平坦伸展=0） */
    public static int baseDomeThicknessForFill(int fillPct) {
        if (fillPct >= 82) return 0;
        if (fillPct >= 60) return 1;
        if (fillPct >= 38) return 2;
        if (fillPct >= 16) return 3;
        return 4;
    }

    /** 尿动力学压力估算（储尿期呈高顺应性平缓平台，超 65% 急升，排尿逼尿肌收缩飙升至 45..65 cmH₂O） */
    public static int computePressureCmH2O(float fillPct, boolean voiding, boolean spasm, boolean prostatitis) {
        if (voiding) {
            int base = 42 + Math.round(fillPct * 0.22f) + (prostatitis ? 12 : 0);
            return Mth.clamp(base, 36, 72);
        }
        float p;
        if (fillPct <= 60f) {
            p = 6.0f + fillPct * 0.14f; // 高顺应性储尿平台期：6 ~ 14.4 cmH₂O
        } else {
            p = 14.4f + (fillPct - 60f) * 0.62f; // 逼尿肌牵张急迫期：15 ~ 39 cmH₂O
        }
        if (spasm) p += 11.0f;
        return Mth.clamp(Math.round(p), 5, 68);
    }

    /** 启动一次完整的「逼尿肌动态收缩 + 尿道高压冲刷排空」排尿周期！ */
    public static boolean startVoiding(ServerLevel bodyLevel, long slot, ServerPlayer host,
                                       int previousUrinationTicks, boolean fromIncontinence, boolean forceMinimal) {
        BladderState st = stateOf(slot);
        float pct = Mth.clamp(previousUrinationTicks * 100.0f / FULL_URINATION_TICKS, 0.0f, 100.0f);
        if (pct < 12.0f && !forceMinimal) return false;
        float effectivePct = Math.max(pct, forceMinimal ? 32.0f : pct);

        st.voiding = true;
        st.voidFromIncontinence = fromIncontinence;
        st.voidStartFillPct = effectivePct;
        st.fillPct = effectivePct;
        st.voidTotalTicks = Mth.clamp(70 + Math.round(effectivePct * 0.72f), 80, 145);
        st.voidTicksRemaining = st.voidTotalTicks;
        st.pressureCmH2O = computePressureCmH2O(effectivePct, true, false, ((Pregnant) (Object) host).getProstatitis() > 0);
        st.spasmTicks = 0;

        // 脑桥排尿中枢协同：内括约肌瞬间大开 + 逼尿肌收缩声 + 尿道金黄急流注满！
        setSphincterOpen(bodyLevel, slot, true, true);
        int layers = fluidLayersForFill(Math.round(effectivePct));
        st.lastFluidLayers = layers;
        st.lastUrethraStream = true;
        st.lastHighJet = effectivePct >= 45.0f;
        PlayerBodyBladder.syncBladderFluidLevel(bodyLevel, slot, layers, true, st.lastHighJet);

        BlockPos center = new BlockPos(BodyRegionData.centerX(slot) + PlayerBodyBladder.BASE_X,
                BodyWorld.FLOOR_Y + 3, BodyRegionData.centerZ(slot) + PlayerBodyBladder.BLADDER_CENTER_Z);
        if (bodyLevel.hasChunkAt(center)) {
            bodyLevel.playSound(null, center, JRSounds.BODY_BLADDER_CONTRACT, SoundSource.AMBIENT, 0.95f, 0.90f);
            bodyLevel.playSound(null, center, JRSounds.BODY_URINATION_STREAM, SoundSource.AMBIENT, 0.95f, 1.0f);
        }
        if (host.level() instanceof ServerLevel hostLevel) {
            hostLevel.playSound(null, host.blockPosition(), JRSounds.BODY_URINATION_STREAM, SoundSource.PLAYERS, 0.75f, 1.05f);
        }
        return true;
    }

    /** 每 tick 驱动膀胱动态收缩形变、尿液液位、输尿管喷尿与排尿水流冲出 */
    public static void tickVisitor(ServerLevel bodyLevel, ServerPlayer visitor, ServerPlayer host, long slot) {
        if (!PlayerBodyBladder.isInBladderRegion(slot, visitor.getX(), visitor.getZ())) return;
        long time = bodyLevel.getGameTime();
        Pregnant hp = (Pregnant) (Object) host;
        BladderState st = stateOf(slot);
        boolean prostatitis = hp.getProstatitis() > 0;
        boolean urethritis = hp.getUrethritis() > 0;
        boolean hostFemale = hp.isFemale();

        // 每个槽位每游戏刻统一推进一次膀胱全局动力学
        if (st.lastTickTime != time) {
            st.lastTickTime = time;
            if (!st.airtightChecked) {
                st.airtightChecked = true;
                PlayerBodyBladder.ensureAirtightUpgraded(bodyLevel, slot, hp);
            }
            advanceSlotDynamics(bodyLevel, slot, host, hp, st, time, prostatitis, urethritis);
        }

        // 更新访客所在尿道附近的局部弹性撑开 & 膀胱穹窿收缩形变（每 2 tick 刷新一次平滑动画）
        if (time % 2 == 0) {
            updateElasticWalls(bodyLevel, slot, visitor, st, hostFemale, prostatitis);
        }

        // 尿道炎/前列腺炎局部病理粒子提示
        if ((urethritis || prostatitis) && time % 18 == 0) {
            bodyLevel.sendParticles(IRRITATION_RED,
                    visitor.getX() + (visitor.getRandom().nextDouble() - 0.5) * 2.2,
                    visitor.getY() + 0.9,
                    visitor.getZ() + (visitor.getRandom().nextDouble() - 0.5) * 2.2,
                    3, 0.3, 0.2, 0.3, 0.01);
        }

        // 排尿期间的强力漩涡吸力与高压射流冲出！
        if (st.voiding) {
            applyVoidingCurrentAndFlush(bodyLevel, visitor, host, slot, st, prostatitis);
        } else if (st.spasmTicks > 0 && time % 4 == 0 && !visitor.isSpectator() && !visitor.getAbilities().flying) {
            // 高充盈逼尿肌阵发性收缩时的池水晃荡微推
            double dz = visitor.getZ() - BodyRegionData.centerZ(slot);
            if (dz >= PlayerBodyBladder.BLADDER_START_Z && !visitor.isShiftKeyDown()) {
                Vec3 cur = visitor.getDeltaMovement();
                visitor.setDeltaMovement(cur.x, Math.max(cur.y, 0.04), cur.z - 0.16);
                visitor.hurtMarked = true;
            }
        }
    }

    private static void advanceSlotDynamics(ServerLevel bodyLevel, long slot, ServerPlayer host, Pregnant hp,
                                            BladderState st, long time, boolean prostatitis, boolean urethritis) {
        int hostFill = fillPercentFromHost(hp);
        if (st.voiding) {
            st.voidTicksRemaining--;
            float progress = 1.0f - (st.voidTicksRemaining / (float) Math.max(1, st.voidTotalTicks));
            // 非线性加速排空曲线：前中段强劲排放，尾段收束排尽
            float drainedFrac = Mth.clamp(progress * progress * 0.35f + progress * 0.65f, 0.0f, 1.0f);
            st.fillPct = Math.max(0.0f, st.voidStartFillPct * (1.0f - drainedFrac));
            st.pressureCmH2O = computePressureCmH2O(st.fillPct, true, false, prostatitis);

            // 同步真实尿液液位层高（逐层肉眼可见下降！）+ 尿道持续奔涌金黄急流
            int layers = fluidLayersForFill(Math.round(st.fillPct));
            boolean highJet = st.fillPct >= 35.0f && st.voidTicksRemaining > 18;
            if (layers != st.lastFluidLayers || !st.lastUrethraStream || highJet != st.lastHighJet) {
                st.lastFluidLayers = layers;
                st.lastUrethraStream = true;
                st.lastHighJet = highJet;
                PlayerBodyBladder.syncBladderFluidLevel(bodyLevel, slot, layers, true, highJet);
            }

            // 外界宿主脚下/身前同步喷出金黄排尿水花粒子
            if (time % 4 == 0 && host.level() instanceof ServerLevel hostLevel && !hostLevel.dimension().equals(BodyWorld.DIMENSION)) {
                Vec3 look = host.getLookAngle();
                hostLevel.sendParticles(GOLDEN_URINE,
                        host.getX() + look.x * 0.35, host.getY() + 0.55, host.getZ() + look.z * 0.35,
                        5, 0.14, 0.12, 0.14, 0.04);
                hostLevel.sendParticles(ParticleTypes.SPLASH,
                        host.getX() + look.x * 0.5, host.getY() + 0.15, host.getZ() + look.z * 0.5,
                        4, 0.2, 0.08, 0.2, 0.05);
            }
            if (time % 28 == 0) {
                BlockPos neck = PlayerBodyBladder.sphincterCenter(slot);
                bodyLevel.playSound(null, neck, JRSounds.BODY_URINATION_STREAM, SoundSource.AMBIENT, 0.85f,
                        Mth.clamp(0.88f + st.fillPct * 0.003f, 0.88f, 1.18f));
            }
            if (time % 34 == 0) {
                BlockPos center = new BlockPos(BodyRegionData.centerX(slot) + PlayerBodyBladder.BASE_X,
                        BodyWorld.FLOOR_Y + 3, BodyRegionData.centerZ(slot) + PlayerBodyBladder.BLADDER_CENTER_Z);
                bodyLevel.playSound(null, center, JRSounds.BODY_BLADDER_CONTRACT, SoundSource.AMBIENT, 0.72f, 0.96f);
            }

            // 排尿结束：关闭内括约肌、排干尿道水流、回归静息空虚折叠态！
            if (st.voidTicksRemaining <= 0) {
                st.voiding = false;
                st.voidFromIncontinence = false;
                st.fillPct = Math.min(hostFill, 4.0f);
                st.pressureCmH2O = 6;
                st.lastFluidLayers = 0;
                st.lastUrethraStream = false;
                st.lastHighJet = false;
                PlayerBodyBladder.syncBladderFluidLevel(bodyLevel, slot, 0, false, false);
                setSphincterOpen(bodyLevel, slot, false, true);
            }
        } else {
            // 储尿期：平滑跟随宿主真实憋尿进度
            st.fillPct = Mth.lerp(0.18f, st.fillPct, hostFill);
            if (Math.abs(st.fillPct - hostFill) < 0.4f) st.fillPct = hostFill;

            // 高充盈（>= 65%）或炎症/失禁时产生逼尿肌阵发性尿急收缩波
            if (st.spasmTicks > 0) {
                st.spasmTicks--;
            } else if ((st.fillPct >= 65.0f || urethritis || hp.getUrinaryIncontinence() > 20 * 60 * 20 * 2)
                    && time >= st.nextSpasmTick) {
                st.spasmTicks = 24;
                st.nextSpasmTick = time + (st.fillPct >= 85.0f ? 95 : 145);
                BlockPos center = new BlockPos(BodyRegionData.centerX(slot) + PlayerBodyBladder.BASE_X,
                        BodyWorld.FLOOR_Y + 2, BodyRegionData.centerZ(slot) + PlayerBodyBladder.BLADDER_CENTER_Z);
                if (bodyLevel.hasChunkAt(center)) {
                    bodyLevel.playSound(null, center, JRSounds.BODY_BLADDER_CONTRACT, SoundSource.AMBIENT, 0.65f, 0.85f);
                }
            }

            st.pressureCmH2O = computePressureCmH2O(st.fillPct, false, st.spasmTicks > 0, prostatitis);

            // 同步膀胱内真实尿液层高
            int layers = fluidLayersForFill(Math.round(st.fillPct));
            if (layers != st.lastFluidLayers || st.lastUrethraStream) {
                st.lastFluidLayers = layers;
                st.lastUrethraStream = false;
                st.lastHighJet = false;
                PlayerBodyBladder.syncBladderFluidLevel(bodyLevel, slot, layers, false, false);
            }

            // 同步尿道内括约肌：非手动开放期自动闭合锁住尿液
            if (time % 5 == 0) {
                boolean shouldOpen = time < st.manualSphincterOpenUntil;
                setSphincterOpen(bodyLevel, slot, shouldOpen, false);
            }
        }

        // 左右输尿管口节律性蠕动喷尿（模拟真实肾脏经输尿管分批排入膀胱；孕期 1.5 倍速！）
        tickUreteralJets(bodyLevel, slot, hp, st);
    }

    private static void tickUreteralJets(ServerLevel bodyLevel, long slot, Pregnant hp, BladderState st) {
        int period = hp.isPregnant() ? 38 : 56;
        st.ureterPhase++;
        List<BlockPos> orifices = PlayerBodyBladder.ureterOrificePositions(slot);

        if (st.ureterPhase >= period) {
            st.ureterPhase = 0;
            st.activeUreterSide = 1 - st.activeUreterSide;
            st.ureterActiveTicks = 16;
            BlockPos activePos = orifices.get(st.activeUreterSide);
            if (bodyLevel.hasChunkAt(activePos)) {
                BlockState s = bodyLevel.getBlockState(activePos);
                if (s.is(JRBlocks.BODY_URETER_ORIFICE) && !s.getValue(UreterOrificeBlock.ACTIVE)) {
                    bodyLevel.setBlock(activePos, s.setValue(UreterOrificeBlock.ACTIVE, true), Block.UPDATE_CLIENTS);
                }
                bodyLevel.playSound(null, activePos, JRSounds.BODY_BLADDER_DRIP, SoundSource.AMBIENT, 0.50f,
                        0.92f + (st.activeUreterSide * 0.14f));
            }
        }

        if (st.ureterActiveTicks > 0) {
            st.ureterActiveTicks--;
            BlockPos activePos = orifices.get(st.activeUreterSide);
            if (bodyLevel.hasChunkAt(activePos) && st.ureterActiveTicks % 3 == 0) {
                bodyLevel.sendParticles(GOLDEN_URINE,
                        activePos.getX() + 0.5, activePos.getY() + 0.35, activePos.getZ() - 0.35,
                        4, 0.12, 0.15, 0.18, 0.02);
                bodyLevel.sendParticles(ParticleTypes.FALLING_HONEY,
                        activePos.getX() + 0.5, activePos.getY() + 0.2, activePos.getZ() - 0.55,
                        2, 0.08, 0.05, 0.12, 0.01);
            }
            if (st.ureterActiveTicks == 0) {
                for (BlockPos p : orifices) {
                    if (!bodyLevel.hasChunkAt(p)) continue;
                    BlockState s = bodyLevel.getBlockState(p);
                    if (s.is(JRBlocks.BODY_URETER_ORIFICE) && s.getValue(UreterOrificeBlock.ACTIVE)) {
                        bodyLevel.setBlock(p, s.setValue(UreterOrificeBlock.ACTIVE, false), Block.UPDATE_CLIENTS);
                    }
                }
            }
        }
    }

    /**
     * 核心视觉与触觉亮点：动态形变弹性尿道壁 & 膀胱逼尿肌收缩波！
     * - 储尿期：膀胱壁厚随尿量平滑由 4（折叠空虚）→ 0（饱满舒展）展开；憋尿痉挛时产生挤压波纹；
     * - 排尿期：尿道全程瞬间撑开（THICKNESS = 0，前列腺炎时前列腺段略紧），膀胱穹窿则从后顶 z = 76 向膀胱颈 z = 56 逐层强力向内挤压收缩（0 → 4）！
     */
    private static void updateElasticWalls(ServerLevel level, long slot, ServerPlayer visitor,
                                           BladderState st, boolean hostFemale, boolean prostatitis) {
        double visLocalZ = visitor.getZ() - BodyRegionData.centerZ(slot);

        // 1. 尿道段（z = 37..53）
        for (int z = PlayerBodyBladder.ENTRY_Z; z < PlayerBodyBladder.SPHINCTER_Z; z++) {
            int targetT;
            if (st.voiding) {
                // 排尿时尿道全线扩张通水；若男性宿主有前列腺炎，前列腺段（z = 48..52）明显肿胀变窄！
                boolean inProstate = !hostFemale && z >= PlayerBodyBladder.PROSTATE_START_Z && z <= PlayerBodyBladder.PROSTATE_END_Z;
                targetT = (inProstate && prostatitis) ? 2 : 0;
            } else {
                // 平时尿道紧致合拢，访客挤到哪里就把哪里软软撑开
                double distZ = Math.abs(z - visLocalZ);
                if (distZ <= 1.2) targetT = 0;
                else if (distZ <= 2.4) targetT = 1;
                else if (distZ <= 3.6) targetT = 2;
                else targetT = 3;
                if (!hostFemale && prostatitis && z >= PlayerBodyBladder.PROSTATE_START_Z && z <= PlayerBodyBladder.PROSTATE_END_Z) {
                    targetT = Math.min(4, targetT + 1);
                }
            }
            applySliceThickness(level, slot, z, targetT);
        }

        // 2. 膀胱体与穹窿（z = 56..76）
        int baseDomeT = baseDomeThicknessForFill(Math.round(st.fillPct));
        float voidProgress = st.voiding
                ? 1.0f - (st.voidTicksRemaining / (float) Math.max(1, st.voidTotalTicks))
                : 0.0f;
        // 排尿收缩波波峰从后顶（z = 76）向膀胱颈（z = 56）循环横扫推进！
        double waveCenterZ = PlayerBodyBladder.BLADDER_END_Z
                - ((voidProgress * 2.5) % 1.0) * (PlayerBodyBladder.BLADDER_END_Z - PlayerBodyBladder.BLADDER_START_Z);
        double spasmWaveZ = PlayerBodyBladder.BLADDER_END_Z
                - ((24 - st.spasmTicks) / 24.0) * (PlayerBodyBladder.BLADDER_END_Z - PlayerBodyBladder.BLADDER_START_Z);

        for (int z = PlayerBodyBladder.BLADDER_START_Z; z <= PlayerBodyBladder.BLADDER_END_Z; z++) {
            int targetT = baseDomeT;
            if (st.voiding) {
                // 排尿期间：随着排空进度整体从饱满舒展逐步挤压向 4 档，并在收缩波峰处额外猛烈收紧！
                int squeezeBase = Math.min(4, baseDomeT + Math.round(voidProgress * 2.2f));
                double distWave = Math.abs(z - waveCenterZ);
                int crestBoost = distWave <= 2.5 ? 2 : (distWave <= 5.0 ? 1 : 0);
                targetT = Mth.clamp(squeezeBase + crestBoost, 1, 4);
            } else if (st.spasmTicks > 0) {
                double distSpasm = Math.abs(z - spasmWaveZ);
                int crest = distSpasm <= 3.0 ? 2 : (distSpasm <= 5.5 ? 1 : 0);
                targetT = Mth.clamp(baseDomeT + crest, 0, 4);
            }
            applySliceThickness(level, slot, z, targetT);
        }
    }

    private static void applySliceThickness(ServerLevel level, long slot, int localZ, int targetT) {
        int clamped = Mth.clamp(targetT, 0, 4);
        for (BlockPos p : PlayerBodyBladder.elasticSlicePositions(slot, localZ)) {
            if (!level.hasChunkAt(p)) continue;
            BlockState s = level.getBlockState(p);
            if (s.is(JRBlocks.BODY_ELASTIC_UROTHELIUM) && s.getValue(ElasticUrotheliumBlock.THICKNESS) != clamped) {
                level.setBlock(p, s.setValue(ElasticUrotheliumBlock.THICKNESS, clamped), Block.UPDATE_CLIENTS);
            }
        }
    }

    /**
     * 排尿水流流体力学推力（连续每 tick 直接驱动速度并同步客户端，克服地面摩擦与水阻）：
     * - 仅旁观模式或正在飞行时免疫（创造模式步行/游泳同样可以真实体验排尿冲刷与被带出！）；
     * - 膀胱内形成指向膀胱颈的强劲排水漩涡；进入狭窄尿道后遵循文丘里效应高速喷涌推向尿道外口；
     * - 按住 Shift 可抓壁大幅抵抗，松手则会被奔腾暖流一路带出宿主体外！
     */
    private static void applyVoidingCurrentAndFlush(ServerLevel level, ServerPlayer visitor, ServerPlayer host,
                                                    long slot, BladderState st, boolean prostatitis) {
        if (visitor.isSpectator() || visitor.getAbilities().flying) return;
        double centerX = BodyRegionData.centerX(slot) + PlayerBodyBladder.BASE_X + 0.5;
        double localZ = visitor.getZ() - BodyRegionData.centerZ(slot);
        boolean sneaking = visitor.isShiftKeyDown();
        boolean inUrine = level.getFluidState(visitor.blockPosition()).is(DigestiveFluid.URINE)
                || level.getFluidState(visitor.blockPosition().below()).is(DigestiveFluid.URINE);

        // 压力因子：尿量越满、压力越高，冲刷水流越汹涌（前列腺炎时流量略降）
        double pressureFactor = Mth.clamp(st.pressureCmH2O / 40.0, 0.85, 1.50) * (prostatitis ? 0.80 : 1.0);
        Vec3 cur = visitor.getDeltaMovement();

        if (level.getGameTime() % 12 == 0) {
            ServerPlayNetworking.send(visitor, new AscarisVisualEventPayload(
                    AscarisVisualEventPayload.EVENT_BELLY_RUMBLE, visitor.getId(), 2, 0));
        }

        if (localZ >= PlayerBodyBladder.BLADDER_START_Z - 1.0) {
            // 膀胱腔内：强力排水漩涡把访客拉向膀胱颈漏斗 (centerX, z = 54)
            double dxToNeck = centerX - visitor.getX();
            if (sneaking) {
                // 潜行抓壁抵抗：仍有明显水流拉扯感，但可以勉强稳住身形
                double pullX = Mth.clamp(dxToNeck * 0.05, -0.09, 0.09);
                double pullZ = -0.10 * pressureFactor;
                visitor.setDeltaMovement(cur.x * 0.6 + pullX, cur.y, Math.min(cur.z, pullZ));
            } else {
                double pullX = Mth.clamp(dxToNeck * 0.16, -0.32, 0.32);
                double pullZ = -(inUrine ? 0.42 : 0.32) * pressureFactor;
                double liftY = visitor.onGround() ? 0.07 : (inUrine ? 0.02 : cur.y);
                visitor.setDeltaMovement(cur.x * 0.35 + pullX, Math.max(cur.y, liftY), Math.min(cur.z * 0.4 + pullZ, pullZ));
            }
            visitor.hurtMarked = true;

            if (level.getGameTime() % 4 == 0) {
                level.sendParticles(GOLDEN_URINE, visitor.getX(), visitor.getY() + 0.6, visitor.getZ(),
                        6, 0.4, 0.25, 0.4, 0.05);
            }
        } else {
            // 膀胱颈与尿道腔（z < 55）：文丘里窄管高压急流，强劲冲向尿道外口 (-Z)！
            double dxToCenter = centerX - visitor.getX();
            if (sneaking) {
                double pullX = Mth.clamp(dxToCenter * 0.10, -0.14, 0.14);
                double jetZ = -0.14 * pressureFactor;
                visitor.setDeltaMovement(cur.x * 0.5 + pullX, cur.y, Math.min(cur.z, jetZ));
            } else {
                double pullX = Mth.clamp(dxToCenter * 0.28, -0.30, 0.30);
                double jetZ = -0.56 * pressureFactor;
                double liftY = visitor.onGround() ? 0.08 : 0.02;
                visitor.setDeltaMovement(pullX, Math.max(cur.y, liftY), Math.min(cur.z * 0.3 + jetZ, jetZ));
            }
            visitor.hurtMarked = true;

            if (level.getGameTime() % 3 == 0) {
                level.sendParticles(ParticleTypes.SPLASH, visitor.getX(), visitor.getY() + 0.6, visitor.getZ(),
                        7, 0.28, 0.25, 0.35, 0.07);
                level.sendParticles(GOLDEN_URINE, visitor.getX(), visitor.getY() + 0.5, visitor.getZ(),
                        5, 0.25, 0.2, 0.3, 0.05);
            }

            // 抵达尿道外口（z <= 39.5）且未抓紧 → 直接被奔涌的排尿水流冲出宿主体外！！
            if (localZ <= PlayerBodyBladder.ENTRY_Z + 2.5 && !sneaking) {
                BodyWorld.completeUrinationFlushExit(visitor, host, st.voidFromIncontinence);
            }
        }
    }

    /** 右键尿道内括约肌：储尿期轻柔推开通行，在膀胱侧潜行右键可直接尝试诱发排尿！ */
    public static boolean interactSphincter(ServerPlayer visitor, ServerPlayer host, long slot, BlockPos pos) {
        if (!PlayerBodyBladder.isSphincterOpening(slot, pos) || pos.distToCenterSqr(visitor.position()) > 25) {
            return false;
        }
        ServerLevel level = (ServerLevel) visitor.level();
        long time = level.getGameTime();
        VisitorCooldowns cd = cooldownsOf(visitor.getUUID());
        if (time < cd.nextSphincter) return true;
        cd.nextSphincter = time + 12;

        BladderState st = stateOf(slot);
        double localZ = visitor.getZ() - BodyRegionData.centerZ(slot);
        boolean fromBladderSide = localZ > PlayerBodyBladder.SPHINCTER_Z;

        // 膀胱侧潜行右键内括约肌：刺激膀胱颈排尿反射，直接启动排尿冲刷！
        if (fromBladderSide && visitor.isShiftKeyDown()) {
            return tryTriggerReflexVoiding(level, visitor, host, slot);
        }

        if (st.voiding || isSphincterOpen(level, slot)) {
            visitor.sendOverlayMessage(Component.literal("§e尿道内括约肌已舒张开放，可以顺利通行~"));
            return true;
        }

        // 高压憋尿时括约肌绷得很紧，需温柔推开 2 次；平常 1 次即可舒张 8 秒
        int needed = st.fillPct >= 70.0f ? 2 : 1;
        st.sphincterTouchCount++;
        if (st.sphincterTouchCount >= needed) {
            st.sphincterTouchCount = 0;
            st.manualSphincterOpenUntil = time + 160;
            setSphincterOpen(level, slot, true, true);
            visitor.sendOverlayMessage(Component.literal("§e[内括约肌舒张] §f膀胱颈括约肌温柔松开了约 8 秒，请趁机通过~"));
        } else {
            level.playSound(null, pos, SoundEvents.SLIME_SQUISH_SMALL, SoundSource.AMBIENT, 0.6f, 0.78f);
            visitor.sendOverlayMessage(Component.literal("§6宿主正用力憋尿，内括约肌绷得很紧……再轻推一次试试！"));
        }
        return true;
    }

    /** 右键逼尿肌/移行上皮壁：普通右键安抚缓解尿急与炎痛；潜行右键刺激膀胱三角牵张感受器诱发排尿！ */
    public static boolean interactDetrusor(ServerPlayer visitor, ServerPlayer host, long slot, BlockPos pos) {
        ServerLevel level = (ServerLevel) visitor.level();
        long time = level.getGameTime();
        VisitorCooldowns cd = cooldownsOf(visitor.getUUID());
        if (time < cd.nextDetrusor) return true;
        cd.nextDetrusor = time + 30;

        if (visitor.isShiftKeyDown()) {
            return tryTriggerReflexVoiding(level, visitor, host, slot);
        }

        Pregnant hp = (Pregnant) (Object) host;
        BladderState st = stateOf(slot);
        st.spasmTicks = 0;
        st.nextSpasmTick = time + 180;
        boolean easedInflammation = false;
        if (hp.getUrethritis() > 0) {
            hp.setUrethritis(Math.max(0, hp.getUrethritis() - 600));
            easedInflammation = true;
        }
        if (hp.getProstatitis() > 0) {
            hp.setProstatitis(Math.max(0, hp.getProstatitis() - 600));
            easedInflammation = true;
        }
        level.sendParticles(WARM_AMBER, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                10, 0.4, 0.4, 0.4, 0.02);
        level.playSound(null, pos, JRSounds.BODY_BLADDER_CONTRACT, SoundSource.AMBIENT, 0.48f, 1.15f);
        if (easedInflammation) {
            visitor.sendOverlayMessage(Component.literal("§a[安抚逼尿肌] §f你轻柔按揉了膀胱壁，帮宿主缓解了一阵尿道/前列腺炎痛与尿急~"));
            host.sendOverlayMessage(Component.literal("§a小腹深处传来一阵温和的舒缓感，尿急与灼痛减轻了许多~"));
        } else {
            visitor.sendOverlayMessage(Component.literal("§e[安抚逼尿肌] §f你轻抚了光滑的移行上皮，平复了膀胱的急迫收缩~ §7（潜行右键可刺激牵张反射诱发排尿）"));
            host.sendOverlayMessage(Component.literal("§e小腹膀胱处传来轻微的温热摩挲感，尿意暂时平复了一些~"));
        }
        return true;
    }

    /** 右键输尿管喷尿口：探查肾脏滤过速率并触发一小股暖流喷射 */
    public static boolean interactUreterOrifice(ServerPlayer visitor, ServerPlayer host, long slot, BlockPos pos) {
        ServerLevel level = (ServerLevel) visitor.level();
        long time = level.getGameTime();
        VisitorCooldowns cd = cooldownsOf(visitor.getUUID());
        if (time < cd.nextUreter) return true;
        cd.nextUreter = time + 40;

        Pregnant hp = (Pregnant) (Object) host;
        // 轻微加速一股新鲜尿液进入膀胱（+1200 tick ≈ +5% 充盈度，便于体验水位涨升）
        hp.setUrination(Math.min(FULL_URINATION_TICKS * 2, hp.getUrination() + 1200));
        BladderState st = stateOf(slot);
        st.ureterActiveTicks = 18;
        if (!st.voiding) {
            st.fillPct = fillPercentFromHost(hp);
            int layers = fluidLayersForFill(Math.round(st.fillPct));
            st.lastFluidLayers = layers;
            PlayerBodyBladder.syncBladderFluidLevel(level, slot, layers, false, false);
        }

        BlockState cur = level.getBlockState(pos);
        if (cur.is(JRBlocks.BODY_URETER_ORIFICE)) {
            level.setBlock(pos, cur.setValue(UreterOrificeBlock.ACTIVE, true), Block.UPDATE_CLIENTS);
        }
        level.playSound(null, pos, JRSounds.BODY_BLADDER_DRIP, SoundSource.AMBIENT, 0.72f, 1.05f);
        level.sendParticles(GOLDEN_URINE, pos.getX() + 0.5, pos.getY() + 0.35, pos.getZ() - 0.35,
                14, 0.25, 0.25, 0.35, 0.04);

        int ml = Math.round(st.fillPct * 5.0f);
        String rateNote = hp.isPregnant() ? "孕期肾血流量增高 (1.5×)" : "正常肾小球滤过速率 (1.0×)";
        visitor.sendOverlayMessage(Component.literal(
                "§6[输尿管蠕动喷尿] §f一股温热尿液自输尿管口喷入膀胱！§7(" + rateNote + " | 当前约 " + ml + " mL)"));
        return true;
    }

    /** 访客潜行刺激膀胱三角牵张感受器，尝试诱发真实排尿反射！ */
    private static boolean tryTriggerReflexVoiding(ServerLevel level, ServerPlayer visitor, ServerPlayer host, long slot) {
        BladderState st = stateOf(slot);
        if (st.voiding) {
            visitor.sendOverlayMessage(Component.literal("§e膀胱逼尿肌正在剧烈收缩排尿中！按住 Shift 抓壁或顺流滑出！"));
            return true;
        }
        Pregnant hp = (Pregnant) (Object) host;
        int prevTicks = hp.getUrination();
        int fillPct = fillPercentFromHost(hp);
        if (fillPct < 20) {
            // 充盈不足 20% 时先轻微刺激涨尿意，告知需更高充盈度
            hp.setUrination(prevTicks + 1600);
            visitor.sendOverlayMessage(Component.literal(
                    "§e[牵张刺激] §f膀胱内仅充盈 §6" + fillPct + "%§f（不足 20%），尚未达到排尿反射阈值~ §7（可右键输尿管口或等宿主蓄尿/输入 /body pee）"));
            host.sendOverlayMessage(Component.literal("§e感觉膀胱被轻轻顶了一下，涌起了一丝尿意……"));
            return true;
        }

        hp.setUrination(0);
        startVoiding(level, slot, host, prevTicks, false, false);
        visitor.sendSystemMessage(Component.literal(
                "§e§l[排尿反射触发！] §f你刺激了敏感的膀胱三角！内括约肌骤然大开，逼尿肌波浪式收缩挤压，汹涌的暖流开始向外奔腾！（按住 Shift 可抓壁抗流）"));
        host.sendSystemMessage(Component.literal(
                "§e§l[突发排尿反射！] §f里面的 §f" + visitor.getName().getString() + " §f刺激了你的膀胱三角，你忍不住哗啦一下排尿了！"));
        return true;
    }

    public static boolean isSphincterOpen(ServerLevel level, long slot) {
        BlockPos c = PlayerBodyBladder.sphincterCenter(slot);
        if (!level.hasChunkAt(c)) return false;
        BlockState s = level.getBlockState(c);
        return s.is(JRBlocks.BODY_URETHRAL_SPHINCTER) && s.getValue(UrethralSphincterBlock.OPEN);
    }

    public static void setSphincterOpen(ServerLevel level, long slot, boolean open, boolean playSound) {
        BlockPos center = PlayerBodyBladder.sphincterCenter(slot);
        if (!level.hasChunkAt(center)) return;
        AABB bounds = PlayerBodyBladder.sphincterOpening(slot);
        if (!open) {
            AABB passage = bounds.deflate(0, 0, 0.35);
            if (!level.getEntitiesOfClass(LivingEntity.class, passage, e -> !e.isSpectator()).isEmpty()) {
                return;
            }
        }
        boolean changed = false;
        for (BlockPos pos : BlockPos.betweenClosed(bounds.deflate(0.5))) {
            BlockState s = level.getBlockState(pos);
            if (s.is(JRBlocks.BODY_URETHRAL_SPHINCTER) && s.getValue(UrethralSphincterBlock.OPEN) != open) {
                level.setBlock(pos, s.setValue(UrethralSphincterBlock.OPEN, open), Block.UPDATE_CLIENTS);
                changed = true;
            }
        }
        if (changed && playSound) {
            level.playSound(null, center, SoundEvents.SLIME_SQUISH_SMALL, SoundSource.AMBIENT, 0.7f, open ? 1.08f : 0.74f);
        }
    }

    /** 生成泌尿道/膀胱专属实时尿动力学 ActionBar 监护条 */
    public static Component buildActionBar(ServerPlayer visitor, ServerPlayer host, long slot) {
        BladderState st = stateOf(slot);
        Pregnant hp = (Pregnant) (Object) host;
        var zone = PlayerBodyBladder.zoneAt(slot, visitor.getX(), visitor.getZ(), hp.isFemale());
        int fillInt = Math.round(st.fillPct);
        int ml = Math.round(st.fillPct * 5.0f);
        String fillColor = fillInt >= 80 ? "§c" : fillInt >= 50 ? "§6" : "§e";

        StringBuilder sb = new StringBuilder("§e[").append(zone.label).append("] ");
        if (st.voiding) {
            sb.append("§6§l排尿收缩中↓↓↓ §7| ")
                    .append(fillColor).append("余量 ").append(fillInt).append("% (").append(ml).append("mL)")
                    .append(" §7| §c腔压 ").append(st.pressureCmH2O).append("cmH₂O");
        } else {
            sb.append(fillColor).append("充盈 ").append(fillInt).append("% (").append(ml).append("mL)")
                    .append(" §7| §f腔压 ").append(st.pressureCmH2O).append("cmH₂O");
            if (st.spasmTicks > 0) {
                sb.append(" §7| §c逼尿肌痉挛！");
            } else if (hp.getUrethritis() > 0) {
                sb.append(" §7| §c尿道炎");
            } else if (!hp.isFemale() && hp.getProstatitis() > 0) {
                sb.append(" §7| §c前列腺肿大");
            } else if (fillInt >= 75) {
                sb.append(" §7| §6憋尿高压");
            }
        }
        return Component.literal(sb.toString());
    }

    /** 宿主或访客执行 /body bladder 查看实时膀胱尿动力学状态 */
    public static int inspectBladderStatus(ServerPlayer requester, ServerPlayer host, long slot,
                                           List<ServerPlayer> visitors) {
        BladderState st = stateOf(slot);
        Pregnant hp = (Pregnant) (Object) host;
        int fill = st.voiding ? Math.round(st.fillPct) : fillPercentFromHost(hp);
        int ml = Math.round(fill * 5.0f);
        int pressure = computePressureCmH2O(fill, st.voiding, st.spasmTicks > 0, hp.getProstatitis() > 0);
        String stateText = st.voiding ? "§6排尿收缩排空中" : fill >= 80 ? "§c极度憋尿高压" : fill >= 45 ? "§e明显充盈" : "§a低压储尿期";

        requester.sendSystemMessage(Component.literal(
                "§e[膀胱尿动力学 · " + host.getName().getString() + "] §f充盈 §6" + fill + "% (" + ml
                        + " mL) §7| §f内压 §e" + pressure + " cmH₂O §7| §f状态 " + stateText));
        if (visitors.isEmpty()) {
            requester.sendSystemMessage(Component.literal("§7当前没有访客停留在尿道或膀胱内。"));
        } else {
            for (ServerPlayer v : visitors) {
                var z = PlayerBodyBladder.zoneAt(slot, v.getX(), v.getZ(), hp.isFemale());
                requester.sendSystemMessage(Component.literal(
                        "§e  • §f" + v.getName().getString() + " §7位于 §e" + z.label));
            }
        }
        return Math.max(1, visitors.size());
    }
}
