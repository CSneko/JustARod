package org.cneko.justarod.client.maggot;

import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.model.GeoModel;
import com.geckolib.renderer.GeoEntityRenderer;
import com.geckolib.renderer.base.BoneSnapshots;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.base.RenderPassInfo;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import org.cneko.justarod.Justarod;
import org.cneko.justarod.maggot.MaggotEntity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * 蛆娘双形态 GeckoLib 5.5 渲染器：
 * <ul>
 *   <li>动态无缝切换 人工粉白蛆娘（{@code maggot}，32 骨）与 野生灰白蛆娘（{@code maggot_wild}，35 骨含 3 只盘旋飞虫）；</li>
 *   <li>尾部骨骼链 {@code tail_0..tail_4} 实时叠加果冻弹簧物理、饱食膨胀以及「半透明胃囊内容物蠕动鼓包波」；</li>
 *   <li>「0.1 秒切脸」猎奇反差演出：进食时失焦瞪眼+口部异化高频刮肉、凝视时 36° 静止歪头+针尖瞳孔、真·液化围蛹全身缩壳抽搐；</li>
 *   <li>野生蛆娘洗香香后隐藏 3 只盘旋小飞虫；头顶挂件在宿主第一人称视角自动隐身防遮挡。</li>
 * </ul>
 */
public class MaggotRenderer extends GeoEntityRenderer<MaggotEntity, MaggotRenderer.State> {

    private static final String[] TAIL_BONES = {"tail_0", "tail_1", "tail_2", "tail_3", "tail_4"};
    private static final String[] FLY_BONES = {"fly_0", "fly_1", "fly_2"};

    /** 单个温差反应堆罐子内每帧最多渲染的满精度原版蛆娘数（埋在堆里的多余实体照常发电，不浪费 GPU 重叠绘制）。 */
    private static final int MAX_VISIBLE_IN_REACTOR = 10;
    private long lastReactorQuotaBucket = Long.MIN_VALUE;
    private final IntOpenHashSet visibleReactorMaggotIds = new IntOpenHashSet();

    public static final class State extends EntityRenderState implements GeoRenderState {
        private final Map<DataTicket<?>, Object> data = new Reference2ObjectOpenHashMap<>();
        boolean wild = false;
        boolean dancing;
        float visualScale = 1.0f;
        float tailPlumpScale = 1.0f;
        float tailBounceY = 0f;
        float tailSwayX = 0f;
        boolean hideFlies = false;
        boolean glowing = false;
        int mood = MaggotEntity.MOOD_NORMAL;
        int stomachContent = MaggotEntity.STOMACH_EMPTY;
        int feedingSurface = MaggotEntity.FEED_NONE;
        float liquefyProgress = 0f;
        int cookMode = MaggotEntity.COOK_MODE_NONE;
        float cookProgress = 0f;
        float moodPhase = 0f;
        boolean moving = false;
        boolean reactorDuty = false;
        boolean lightweightBones = false;

        @Override
        public <D> void addGeckolibData(DataTicket<D> dataTicket, D value) {
            this.data.put(dataTicket, value);
        }

        @Override
        public boolean hasGeckolibData(DataTicket<?> dataTicket) {
            return this.data.containsKey(dataTicket);
        }

        @Override
        public Map<DataTicket<?>, Object> getDataMap() {
            return this.data;
        }
    }

    public MaggotRenderer(EntityRendererProvider.Context context) {
        super(context, new MaggotModel());
        this.shadowRadius = 0.36f;
    }

    @Override
    public State createRenderState(MaggotEntity animatable, Void unused) {
        return new State();
    }

    private void refreshReactorVisibleQuota(Minecraft mc) {
        if (mc.level == null) return;
        long bucket = mc.level.getGameTime() / 10L;
        if (bucket == lastReactorQuotaBucket) return;
        lastReactorQuotaBucket = bucket;
        visibleReactorMaggotIds.clear();

        // 按 12×12×12 区域分组，每个反应堆罐子稳定挑选最多 MAX_VISIBLE_IN_REACTOR 只满精度蛆娘渲染（零闪烁）
        Long2ObjectOpenHashMap<List<MaggotEntity>> clusters = new Long2ObjectOpenHashMap<>();
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e instanceof MaggotEntity m && m.isAlive() && m.isOnReactorDuty()) {
                long rx = Math.floorDiv(m.getBlockX(), 12);
                long ry = Math.floorDiv(m.getBlockY(), 12);
                long rz = Math.floorDiv(m.getBlockZ(), 12);
                long key = ((rx & 0x1FFFFFL) << 42) | ((rz & 0x1FFFFFL) << 21) | (ry & 0x1FFFFFL);
                clusters.computeIfAbsent(key, k -> new ArrayList<>()).add(m);
            }
        }
        Comparator<MaggotEntity> stableOrder = Comparator
                .<MaggotEntity>comparingInt(m -> (m.hasCustomName() ? 0 : 2) + (m.getFlavorType() == MaggotEntity.FLAVOR_GLOW ? 0 : 1))
                .thenComparingInt(Entity::getId);
        for (List<MaggotEntity> group : clusters.values()) {
            if (group.size() > MAX_VISIBLE_IN_REACTOR) {
                group.sort(stableOrder);
            }
            int limit = Math.min(group.size(), MAX_VISIBLE_IN_REACTOR);
            for (int i = 0; i < limit; i++) {
                visibleReactorMaggotIds.add(group.get(i).getId());
            }
        }
    }

    @Override
    public boolean shouldRender(MaggotEntity entity, Frustum frustum, double camX, double camY, double camZ) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.getCameraType().isFirstPerson() && entity.isClinging()
                && entity.getClingSlot() == MaggotEntity.CLING_HEAD
                && mc.getCameraEntity() != null
                && entity.getClingHostId() == mc.getCameraEntity().getId()) {
            return false; // 趴在本机玩家头顶时，第一人称防遮挡视线
        }
        // 仅针对反应堆罐子内部集群做可见数量上限与视距优化；罐子外面 100% 保持原样不裁剪！
        if (entity.isOnReactorDuty()) {
            double dx = entity.getX() - camX;
            double dy = entity.getY() - camY;
            double dz = entity.getZ() - camZ;
            if (dx * dx + dy * dy + dz * dz > 1296.0) { // > 36 格提前剔除
                return false;
            }
            refreshReactorVisibleQuota(mc);
            if (!visibleReactorMaggotIds.contains(entity.getId())) {
                return false;
            }
        }
        return super.shouldRender(entity, frustum, camX, camY, camZ);
    }

    @Override
    public void captureDefaultRenderState(MaggotEntity animatable, Void unused, State state, float partialTick) {
        super.captureDefaultRenderState(animatable, unused, state, partialTick);
        state.wild = animatable.isWild();
        state.dancing = animatable.isDancing();
        state.visualScale = animatable.getEffectiveScale();
        state.reactorDuty = animatable.isOnReactorDuty();

        // 仅在反应堆罐子内部关闭叠层阴影和次级微骨骼；罐子外面的蛆娘 100% 保持满血原版画质与特效！
        state.shadowRadius = state.reactorDuty ? 0.0f : (0.36f * Mth.clamp(state.visualScale, 0.5f, 1.5f));
        state.lightweightBones = state.reactorDuty;

        state.hideFlies = animatable.isWild() && !animatable.hasActiveFlies();
        state.glowing = animatable.getFlavorType() == MaggotEntity.FLAVOR_GLOW;
        state.mood = animatable.getMoodState();
        state.cookMode = animatable.getCookMode();
        state.moodPhase = animatable.tickCount + partialTick;

        if (!state.lightweightBones) {
            state.tailPlumpScale = animatable.getTailPlumpScale();
            state.tailBounceY = animatable.getTailBounceY(partialTick);
            state.tailSwayX = animatable.getTailSwayX(partialTick);
            state.stomachContent = animatable.getStomachContent();
            state.feedingSurface = animatable.getFeedingSurface();
            state.liquefyProgress = animatable.getLiquefyProgress() / 100.0f;
            state.cookProgress = animatable.getCookProgress() / 100.0f;
            state.moving = animatable.getDeltaMovement().horizontalDistanceSqr() > 0.0005
                    || animatable.getPoseState() == org.cneko.justarod.maggot.MaggotPoseState.CRAWL;
        } else {
            state.tailPlumpScale = 1.0f;
            state.tailBounceY = 0.0f;
            state.tailSwayX = 0.0f;
            state.stomachContent = MaggotEntity.STOMACH_EMPTY;
            state.feedingSurface = MaggotEntity.FEED_NONE;
            state.liquefyProgress = 0.0f;
            state.cookProgress = 0.0f;
            state.moving = false;
        }
        if (state.glowing) {
            state.lightCoords = LightCoordsUtil.FULL_BRIGHT;
        }
    }

    @Override
    public void adjustModelBonesForRender(RenderPassInfo<State> renderPassInfo, BoneSnapshots snapshots) {
        super.adjustModelBonesForRender(renderPassInfo, snapshots);
        State state = renderPassInfo.renderState();
        if (state.dancing) return; // 舞蹈已包含尾巴、呆毛和表情的关键帧

        // 反应堆集群/中远距轻量化骨骼快速路径：完整保留原版 32/35 骨高精度模型与 GeckoLib 主动画，
        // 仅省略每帧数十次字符串查表与次级微表情/弹簧/胃波脚本（洗净隐藏飞虫仍照常生效）
        if (state.lightweightBones
                && state.cookMode == MaggotEntity.COOK_MODE_NONE
                && state.mood != MaggotEntity.MOOD_SQUASHED
                && state.mood != MaggotEntity.MOOD_LIQUEFYING) {
            if (state.hideFlies) {
                for (String flyBone : FLY_BONES) {
                    snapshots.ifPresent(flyBone, snap -> snap.setScale(0.0f, 0.0f, 0.0f));
                }
            }
            return;
        }

        float t = state.moodPhase;

        // 1. 大水滴尾部的果冻弹簧物理 + 吃饱变胖膨胀 + 胃囊内容物逐节蠕动鼓包
        float plump = state.tailPlumpScale;
        float by = state.tailBounceY;
        float bx = state.tailSwayX;
        boolean hasSpring = Math.abs(by) > 0.002f || Math.abs(bx) > 0.002f;
        boolean hasPlump = Math.abs(plump - 1.0f) > 0.005f;
        boolean hasStomachWave = state.stomachContent != MaggotEntity.STOMACH_EMPTY
                && state.mood != MaggotEntity.MOOD_SQUASHED;

        // 消化波中心沿 tail_0 -> tail_4 周期性缓慢向后推进，呈现吞咽肉块/腐液在半透明体腔里移动的触感
        float bolusPos = (t * 0.085f) % 5.6f;

        if (hasSpring || hasPlump || hasStomachWave || state.moving) {
            for (int i = 0; i < TAIL_BONES.length; i++) {
                final int seg = i;
                snapshots.ifPresent(TAIL_BONES[seg], snap -> {
                    float w = 0.25f + seg * 0.22f;
                    if (hasSpring) {
                        snap.setRotX(snap.getRotX() + by * 0.26f * w);
                        snap.setRotY(snap.getRotY() + bx * 0.28f * w);
                        float sqY = Mth.clamp(1.0f - by * 0.07f * w, 0.88f, 1.14f);
                        float sqX = Mth.clamp(1.0f + by * 0.06f * w, 0.90f, 1.12f);
                        snap.setScale(snap.getScaleX() * sqX, snap.getScaleY() * sqY, snap.getScaleZ());
                    }
                    if (hasPlump && seg <= 3) {
                        float segPlump = Mth.lerp(seg * 0.22f, plump, 1.0f);
                        snap.setScale(snap.getScaleX() * segPlump, snap.getScaleY() * segPlump, snap.getScaleZ() * segPlump);
                    }
                    // 半透明胃囊内容物鼓包推进 / 产卵前尾尖规律胎动脉冲
                    if (hasStomachWave) {
                        if (state.stomachContent == MaggotEntity.STOMACH_EGG_PULSE) {
                            if (seg >= 2) {
                                float beat = Math.max(0f, Mth.sin(t * 0.36f - (4 - seg) * 0.5f));
                                float eggBulge = 1.0f + beat * beat * (seg == 4 ? 0.34f : 0.22f);
                                snap.setScale(snap.getScaleX() * eggBulge, snap.getScaleY() * eggBulge, snap.getScaleZ() * (1.0f + beat * 0.12f));
                            }
                        } else {
                            float dist = Math.abs(bolusPos - seg);
                            if (dist < 1.35f) {
                                float bulgeAmp = (state.stomachContent == MaggotEntity.STOMACH_FLESH_RED
                                        || state.stomachContent == MaggotEntity.STOMACH_ROT_GREEN) ? 0.28f : 0.18f;
                                float factor = 1.0f + (1.0f - dist / 1.35f) * bulgeAmp;
                                snap.setScale(snap.getScaleX() * factor, snap.getScaleY() * factor, snap.getScaleZ() * (1.0f - (factor - 1.0f) * 0.25f));
                            }
                        }
                    }
                    // 波浪蠕动（移动或拱爬时一伸一缩推进）
                    if (state.moving && state.mood != MaggotEntity.MOOD_SQUASHED && state.mood != MaggotEntity.MOOD_LIQUEFYING) {
                        float wave = Mth.sin(t * 0.55f - seg * 0.85f);
                        snap.setScale(
                                snap.getScaleX() * (1.0f + wave * 0.08f),
                                snap.getScaleY() * (1.0f + wave * 0.08f),
                                snap.getScaleZ() * (1.0f - wave * 0.11f));
                    }
                });
            }
        }
        if (state.moving && state.mood != MaggotEntity.MOOD_SQUASHED && state.mood != MaggotEntity.MOOD_LIQUEFYING) {
            float bodyWave = Mth.sin(t * 0.55f);
            snapshots.ifPresent("body", snap -> snap.setScale(
                    snap.getScaleX() * (1.0f + bodyWave * 0.06f),
                    snap.getScaleY() * (1.0f - bodyWave * 0.07f),
                    snap.getScaleZ() * (1.0f + bodyWave * 0.06f)));
        }

        // 2. 野生蛆娘洗干净后隐藏 3 只盘旋体素小飞虫
        if (state.hideFlies) {
            for (String flyBone : FLY_BONES) {
                snapshots.ifPresent(flyBone, snap -> snap.setScale(0.0f, 0.0f, 0.0f));
            }
        }

        // 3. 猎奇反差心情与趴附进食（趴蛋糕 / 趴玩家胸口舔伤口 / 趴断肢）程序化骨骼演出
        applyUncannyMoodBones(state, snapshots);
        applySurfaceFeedingBones(state, snapshots);
    }

    private void applySurfaceFeedingBones(State state, BoneSnapshots snapshots) {
        int feed = state.feedingSurface;
        if (feed == MaggotEntity.FEED_NONE || state.mood == MaggotEntity.MOOD_SQUASHED
                || state.mood == MaggotEntity.MOOD_LIQUEFYING) {
            return;
        }
        float t = state.moodPhase;
        float thrust = Mth.sin(t * 1.8f);

        if (feed == MaggotEntity.FEED_CAKE || feed == MaggotEntity.FEED_PART) {
            // 伏趴在蛋糕/断肢上方：GeckoLib 负 rotX = 前倾/低头！抵消 crawl 的抬头后把整张脸朝下埋进奶油/断肢里节奏啃食
            snapshots.ifPresent("hips", snap -> snap.setTranslateY(snap.getTranslateY() - 0.65f));
            snapshots.ifPresent("body", snap -> snap.setRotX(snap.getRotX() - 0.44f - 0.05f * thrust));
            snapshots.ifPresent("head", snap -> {
                snap.setRotX(snap.getRotX() - 0.96f - 0.16f * thrust);
                snap.setRotZ(snap.getRotZ() + 0.06f * Mth.cos(t * 2.1f));
            });
            snapshots.ifPresent("arm_left", snap -> {
                snap.setRotX(snap.getRotX() - 0.22f);
                snap.setRotY(snap.getRotY() - 0.24f);
            });
            snapshots.ifPresent("arm_right", snap -> {
                snap.setRotX(snap.getRotX() - 0.22f);
                snap.setRotY(snap.getRotY() + 0.24f);
            });
            for (int i = 0; i < TAIL_BONES.length; i++) {
                final int seg = i;
                snapshots.ifPresent(TAIL_BONES[seg], snap -> {
                    snap.setRotX(snap.getRotX() - 0.12f - seg * 0.04f);
                    snap.setRotY(snap.getRotY() + 0.18f * Mth.sin(t * 0.68f - seg * 0.5f));
                });
            }
        } else if (feed == MaggotEntity.FEED_WOUND) {
            // 紧紧趴附在玩家胸口/伤口上：负 rotX 前倾埋头贴进胸膛高频刮吮，双臂往内搂紧，尾巴随呼吸起伏！
            snapshots.ifPresent("body", snap -> snap.setRotX(snap.getRotX() - 0.24f - 0.04f * thrust));
            snapshots.ifPresent("head", snap -> {
                snap.setRotX(snap.getRotX() - 0.44f - 0.14f * thrust);
                snap.setRotZ(snap.getRotZ() + 0.07f * Mth.cos(t * 2.25f));
            });
            snapshots.ifPresent("arm_left", snap -> snap.setRotY(snap.getRotY() - 0.28f));
            snapshots.ifPresent("arm_right", snap -> snap.setRotY(snap.getRotY() + 0.28f));
            for (int i = 0; i < TAIL_BONES.length; i++) {
                final int seg = i;
                snapshots.ifPresent(TAIL_BONES[seg], snap -> {
                    float wave = Mth.sin(t * 0.52f - seg * 0.6f);
                    snap.setRotX(snap.getRotX() - 0.10f + wave * 0.08f);
                });
            }
        }
    }

    private void applyUncannyMoodBones(State state, BoneSnapshots snapshots) {
        int mood = state.mood;
        if (mood == MaggotEntity.MOOD_NORMAL) return;
        float t = state.moodPhase;

        if (mood == MaggotEntity.MOOD_FEAST) {
            // 食腐/进食本能：微俯头贴近食物 + 眼睁大停眨眼 + 嘴部节奏张合啃食
            float jitter = Mth.sin(t * 2.4f) * 0.05f;
            snapshots.ifPresent("head", snap -> {
                snap.setRotX(snap.getRotX() - 0.16f - jitter);
                snap.setRotZ(snap.getRotZ() + Mth.cos(t * 1.9f) * 0.06f);
            });
            float eyePulse = 1.18f + 0.06f * Mth.sin(t * 1.4f);
            snapshots.ifPresent("eye_left", snap -> snap.setScale(snap.getScaleX() * eyePulse, snap.getScaleY() * eyePulse, snap.getScaleZ()));
            snapshots.ifPresent("eye_right", snap -> snap.setScale(snap.getScaleX() * eyePulse, snap.getScaleY() * eyePulse, snap.getScaleZ()));
            snapshots.ifPresent("eye_lid_left", snap -> snap.setScale(snap.getScaleX(), 0.05f, snap.getScaleZ()));
            snapshots.ifPresent("eye_lid_right", snap -> snap.setScale(snap.getScaleX(), 0.05f, snap.getScaleZ()));

            // 隐藏卖萌笑嘴，让主嘴/卷嘴剧烈张合前突啃食
            snapshots.ifPresent("mouth_happy", snap -> snap.setScale(0.0f, 0.0f, 0.0f));
            float chompY = 1.25f + 0.75f * Math.abs(Mth.sin(t * 1.55f));
            float chompX = 1.28f + 0.20f * Mth.cos(t * 1.55f);
            snapshots.ifPresent("mouth", snap -> {
                snap.setScale(snap.getScaleX() * chompX, snap.getScaleY() * chompY, snap.getScaleZ() * 1.3f);
                snap.setTranslateZ(snap.getTranslateZ() - 0.3f * Math.abs(Mth.sin(t * 1.55f)));
            });
            snapshots.ifPresent("mouth_curl", snap -> {
                snap.setScale(snap.getScaleX() * 1.35f, snap.getScaleY() * chompY, snap.getScaleZ());
                snap.setRotX(snap.getRotX() - 0.30f * Mth.sin(t * 1.55f));
            });

            // 呆毛像嗅觉雷达般高频直立抖动
            snapshots.ifPresent("ahoge", snap -> snap.setRotX(snap.getRotX() - 0.28f + 0.22f * Mth.sin(t * 2.1f)));
            snapshots.ifPresent("ahoge_tip", snap -> snap.setRotZ(snap.getRotZ() + 0.38f * Mth.cos(t * 2.3f)));

            // 后气门呼吸：埋头啃食时，尾巴尖翘起并有节律地张合喘气
            float breathe = 1.0f + 0.16f * Mth.sin(t * 0.48f);
            snapshots.ifPresent("tail_2", snap -> snap.setRotX(snap.getRotX() - 0.16f));
            snapshots.ifPresent("tail_3", snap -> snap.setRotX(snap.getRotX() - 0.22f));
            snapshots.ifPresent("tail_4", snap -> {
                snap.setRotX(snap.getRotX() - 0.26f);
                snap.setScale(snap.getScaleX() * breathe, snap.getScaleY() * breathe, snap.getScaleZ() * breathe);
            });
        } else if (mood == MaggotEntity.MOOD_CREEPY_STARE) {
            // 纯真天然呆的非人专注凝视（非病娇斜视）：轻微 12° 歪头 + 圆溜溜不眨眼的清澈大眼
            snapshots.ifPresent("head", snap -> snap.setRotZ(snap.getRotZ() + 0.20f));
            snapshots.ifPresent("eye_left", snap -> snap.setScale(snap.getScaleX() * 1.06f, snap.getScaleY() * 1.06f, snap.getScaleZ()));
            snapshots.ifPresent("eye_right", snap -> snap.setScale(snap.getScaleX() * 1.06f, snap.getScaleY() * 1.06f, snap.getScaleZ()));
            snapshots.ifPresent("mouth_happy", snap -> snap.setScale(0.0f, 0.0f, 0.0f));
        } else if (mood == MaggotEntity.MOOD_PUPATING) {
            // 假结茧：尾巴紧缩成茧 + 头部微埋（负 rotX = 低头前俯）
            snapshots.ifPresent("head", snap -> snap.setRotX(snap.getRotX() - 0.32f));
            for (int i = 0; i < TAIL_BONES.length; i++) {
                final int seg = i;
                snapshots.ifPresent(TAIL_BONES[seg], snap -> {
                    snap.setRotX(snap.getRotX() + 0.18f * (seg + 1));
                    snap.setScale(snap.getScaleX() * 1.14f, snap.getScaleY() * 1.14f, snap.getScaleZ() * 0.92f);
                });
            }
        } else if (mood == MaggotEntity.MOOD_LIQUEFYING) {
            // 真·液化围蛹危机：随进度全身内缩硬化成鼓胀围蛹，头部深埋进胸口（负 rotX = 低头），偶尔内部抽搐！
            float prog = Mth.clamp(state.liquefyProgress, 0.15f, 1.0f);
            float throb = 1.0f + 0.08f * prog * Mth.sin(t * (0.55f + prog * 0.75f));
            snapshots.ifPresent("head", snap -> {
                snap.setRotX(snap.getRotX() - 0.55f * prog);
                snap.setTranslateY(snap.getTranslateY() - 1.6f * prog);
                snap.setScale(snap.getScaleX() * (1.0f - 0.12f * prog), snap.getScaleY() * (1.0f - 0.14f * prog), snap.getScaleZ());
            });
            snapshots.ifPresent("eye_lid_left", snap -> snap.setTranslateY(snap.getTranslateY() - 0.75f));
            snapshots.ifPresent("eye_lid_right", snap -> snap.setTranslateY(snap.getTranslateY() - 0.75f));
            snapshots.ifPresent("mouth_happy", snap -> snap.setScale(0.0f, 0.0f, 0.0f));
            snapshots.ifPresent("body", snap -> snap.setScale(
                    snap.getScaleX() * (1.0f + 0.24f * prog) * throb,
                    snap.getScaleY() * (1.0f - 0.16f * prog),
                    snap.getScaleZ() * (1.0f + 0.28f * prog) * throb));
            snapshots.ifPresent("arm_left", snap -> {
                snap.setRotZ(snap.getRotZ() + 0.75f * prog);
                snap.setScale(snap.getScaleX() * (1.0f - 0.35f * prog), snap.getScaleY() * (1.0f - 0.35f * prog), snap.getScaleZ() * (1.0f - 0.35f * prog));
            });
            snapshots.ifPresent("arm_right", snap -> {
                snap.setRotZ(snap.getRotZ() - 0.75f * prog);
                snap.setScale(snap.getScaleX() * (1.0f - 0.35f * prog), snap.getScaleY() * (1.0f - 0.35f * prog), snap.getScaleZ() * (1.0f - 0.35f * prog));
            });
            snapshots.ifPresent("leg_left", snap -> snap.setScale(snap.getScaleX() * (1.0f - 0.45f * prog), snap.getScaleY() * (1.0f - 0.45f * prog), snap.getScaleZ()));
            snapshots.ifPresent("leg_right", snap -> snap.setScale(snap.getScaleX() * (1.0f - 0.45f * prog), snap.getScaleY() * (1.0f - 0.45f * prog), snap.getScaleZ()));
            for (int i = 0; i < TAIL_BONES.length; i++) {
                final int seg = i;
                snapshots.ifPresent(TAIL_BONES[seg], snap -> {
                    snap.setRotX(snap.getRotX() + (0.24f + 0.12f * prog) * (seg + 1));
                    float swell = (1.16f + 0.26f * prog) * throb;
                    snap.setScale(snap.getScaleX() * swell, snap.getScaleY() * swell, snap.getScaleZ() * (0.94f - 0.08f * prog));
                });
            }
        } else if (mood == MaggotEntity.MOOD_WING_FAIL) {
            // 疯狂扑腾双臂假装长出翅膀起飞！
            float flap = Mth.sin(t * 2.1f) * 1.25f;
            snapshots.ifPresent("arm_left", snap -> snap.setRotZ(snap.getRotZ() + flap - 0.6f));
            snapshots.ifPresent("arm_right", snap -> snap.setRotZ(snap.getRotZ() - flap + 0.6f));
            snapshots.ifPresent("ahoge", snap -> snap.setRotX(snap.getRotX() - 0.35f));
        } else if (mood == MaggotEntity.MOOD_BURROW) {
            // 倒栽葱钻进箱子/堆肥桶：头身朝下埋进去，只剩大尾巴和小短腿在外面疯狂扭动！
            snapshots.ifPresent("hips", snap -> {
                snap.setRotX(snap.getRotX() + 1.95f);
                snap.setTranslateY(snap.getTranslateY() - 4.2f);
            });
            float wiggle = Mth.sin(t * 0.65f);
            snapshots.ifPresent("leg_left", snap -> snap.setRotX(snap.getRotX() + 0.45f * wiggle));
            snapshots.ifPresent("leg_right", snap -> snap.setRotX(snap.getRotX() - 0.45f * wiggle));
            for (int i = 0; i < TAIL_BONES.length; i++) {
                final int seg = i;
                snapshots.ifPresent(TAIL_BONES[seg], snap -> {
                    snap.setRotX(snap.getRotX() - 0.25f);
                    snap.setRotY(snap.getRotY() + 0.28f * Mth.sin(t * 0.65f - seg * 0.45f));
                });
            }
        } else if (mood == MaggotEntity.MOOD_COOKING_STRUGGLE) {
            // 锅内 / 煎锅 / 案板活体发抖与挣扎细节：高频微颤 + 烫到激灵抽搐 + 双手扒拉锅沿 + 蹬腿拍水 + 挤眼哭求 + 呆毛铃铛狂颤！
            float heat = Mth.clamp(state.cookProgress, 0.08f, 1.0f);
            boolean onBoard = state.cookMode == MaggotEntity.COOK_MODE_CUTTING_BOARD;
            boolean onSkillet = state.cookMode == MaggotEntity.COOK_MODE_SKILLET;
            // 0%->75% 越烫越剧烈；78%->100% 逐渐力竭化作细碎剧颤
            float vigor = heat > 0.78f ? Mth.lerp((heat - 0.78f) / 0.22f, 1.0f, 0.38f) : (0.55f + 0.45f * (heat / 0.78f));
            float panicFreq = onBoard ? 2.4f : (1.75f + heat * 2.1f);
            float shiverA = Mth.sin(t * 7.8f);
            float shiverB = Mth.cos(t * 12.3f);
            float microShiver = (shiverA * 0.65f + shiverB * 0.35f) * (0.045f + 0.065f * heat);
            // 间歇性被热汤/热油烫到的痉挛激灵波
            float spasm = Math.max(0f, Mth.sin(t * (onSkillet ? 0.68f : 0.44f)) - 0.58f) * 2.4f;
            float flail = Mth.sin(t * panicFreq) * vigor;

            // 身体紧绷微缩 + 急促喘息 + 高频发抖
            float pant = 1.0f + 0.065f * Mth.sin(t * (2.6f + heat * 1.4f));
            snapshots.ifPresent("body", snap -> {
                snap.setRotX(snap.getRotX() - 0.14f - spasm * 0.14f + microShiver * 0.6f);
                snap.setRotZ(snap.getRotZ() + microShiver * 1.55f + flail * (onBoard ? 0.06f : 0.12f));
                snap.setRotY(snap.getRotY() + Mth.cos(t * panicFreq * 0.7f) * (onBoard ? 0.05f : 0.14f) * vigor);
                snap.setScale(snap.getScaleX() * pant, snap.getScaleY() * (1.0f - spasm * 0.07f), snap.getScaleZ() * pant);
            });

            // 头部惊慌左右张望 + 仰头无助望向锅外玩家 + 剧烈哆嗦
            snapshots.ifPresent("head", snap -> {
                float pleadPitch = onBoard ? (-0.12f + 0.10f * Mth.sin(t * 1.1f)) : (0.24f + 0.14f * Mth.sin(t * panicFreq * 0.55f));
                snap.setRotX(snap.getRotX() + pleadPitch - spasm * 0.22f + microShiver * 0.8f);
                snap.setRotY(snap.getRotY() + Mth.sin(t * (onBoard ? 1.8f : panicFreq * 0.65f)) * (onBoard ? 0.24f : 0.34f) * vigor);
                snap.setRotZ(snap.getRotZ() + microShiver * 2.1f + Mth.cos(t * panicFreq * 0.8f) * 0.12f);
            });

            // 眼睛惊恐圆睁微颤；烫到痉挛时用力挤闭眼皮（被烫哭/忍痛再睁眼望向你！）
            boolean wincing = spasm > 0.38f || (heat > 0.82f && Mth.sin(t * 0.9f) > 0.2f);
            float eyeScale = 1.18f + 0.07f * Math.abs(shiverA);
            snapshots.ifPresent("eye_left", snap -> snap.setScale(snap.getScaleX() * eyeScale, snap.getScaleY() * eyeScale, snap.getScaleZ()));
            snapshots.ifPresent("eye_right", snap -> snap.setScale(snap.getScaleX() * eyeScale, snap.getScaleY() * eyeScale, snap.getScaleZ()));
            float lidDrop = wincing ? -0.78f : -0.10f * heat;
            snapshots.ifPresent("eye_lid_left", snap -> {
                snap.setTranslateY(snap.getTranslateY() + lidDrop);
                snap.setRotZ(snap.getRotZ() + (wincing ? 0.18f : 0.07f));
            });
            snapshots.ifPresent("eye_lid_right", snap -> {
                snap.setTranslateY(snap.getTranslateY() + lidDrop);
                snap.setRotZ(snap.getRotZ() - (wincing ? 0.18f : 0.07f));
            });

            // 隐藏卖萌笑嘴，换成惊恐喘气/颤抖呜咽的张嘴！
            snapshots.ifPresent("mouth_happy", snap -> snap.setScale(0.0f, 0.0f, 0.0f));
            float gaspY = 1.32f + 0.68f * Math.abs(Mth.sin(t * 2.3f)) + spasm * 0.35f;
            float gaspX = 1.15f + 0.16f * shiverB;
            snapshots.ifPresent("mouth", snap -> snap.setScale(snap.getScaleX() * gaspX, snap.getScaleY() * gaspY, snap.getScaleZ() * 1.15f));
            snapshots.ifPresent("mouth_curl", snap -> {
                snap.setScale(snap.getScaleX() * 1.25f, snap.getScaleY() * gaspY, snap.getScaleZ());
                snap.setRotX(snap.getRotX() - 0.18f - 0.14f * Math.abs(shiverA));
            });

            // 呆毛吓到笔直炸毛狂颤 + 胸前铃铛与蝴蝶结叮当乱晃
            snapshots.ifPresent("ahoge", snap -> {
                snap.setRotX(snap.getRotX() - 0.38f + microShiver * 3.8f);
                snap.setRotZ(snap.getRotZ() + shiverB * 0.36f);
            });
            snapshots.ifPresent("ahoge_tip", snap -> snap.setRotZ(snap.getRotZ() - shiverA * 0.52f));
            snapshots.ifPresent("bell", snap -> snap.setRotZ(snap.getRotZ() + shiverA * (0.42f + 0.25f * heat)));
            snapshots.ifPresent("bow_left", snap -> snap.setRotZ(snap.getRotZ() + shiverA * 0.28f));
            snapshots.ifPresent("bow_right", snap -> snap.setRotZ(snap.getRotZ() - shiverA * 0.28f));

            // 双手：砧板上抱胸缩肩发抖；炖锅/煎锅里交替向上疯狂扒拉锅沿挣扎！
            if (onBoard) {
                snapshots.ifPresent("arm_left", snap -> {
                    snap.setRotX(snap.getRotX() + 0.65f + microShiver * 1.8f);
                    snap.setRotZ(snap.getRotZ() + 0.55f);
                });
                snapshots.ifPresent("arm_right", snap -> {
                    snap.setRotX(snap.getRotX() + 0.65f - microShiver * 1.8f);
                    snap.setRotZ(snap.getRotZ() - 0.55f);
                });
                snapshots.ifPresent("forearm_left", snap -> snap.setRotX(snap.getRotX() + 0.62f));
                snapshots.ifPresent("forearm_right", snap -> snap.setRotX(snap.getRotX() + 0.62f));
            } else {
                float armWaveL = Mth.sin(t * panicFreq * 1.15f) * vigor;
                float armWaveR = -armWaveL;
                snapshots.ifPresent("arm_left", snap -> {
                    snap.setRotX(snap.getRotX() + 1.18f + 0.62f * armWaveL + spasm * 0.28f);
                    snap.setRotZ(snap.getRotZ() - 0.36f - 0.24f * Math.abs(armWaveL) + microShiver * 2.0f);
                });
                snapshots.ifPresent("arm_right", snap -> {
                    snap.setRotX(snap.getRotX() + 1.18f + 0.62f * armWaveR + spasm * 0.28f);
                    snap.setRotZ(snap.getRotZ() + 0.36f + 0.24f * Math.abs(armWaveR) - microShiver * 2.0f);
                });
                snapshots.ifPresent("forearm_left", snap -> snap.setRotX(snap.getRotX() + 0.52f + 0.35f * Math.max(0f, armWaveL)));
                snapshots.ifPresent("forearm_right", snap -> snap.setRotX(snap.getRotX() + 0.52f + 0.35f * Math.max(0f, armWaveR)));
            }

            // 小短腿在锅底/热油里高频交替乱蹬！
            float kick = Mth.sin(t * panicFreq * 1.35f) * vigor;
            snapshots.ifPresent("leg_left", snap -> {
                snap.setRotX(snap.getRotX() + 0.45f + (onBoard ? microShiver * 2.5f : 0.55f * kick));
                snap.setRotZ(snap.getRotZ() - 0.14f + microShiver);
            });
            snapshots.ifPresent("leg_right", snap -> {
                snap.setRotX(snap.getRotX() + 0.45f - (onBoard ? microShiver * 2.5f : 0.55f * kick));
                snap.setRotZ(snap.getRotZ() + 0.14f - microShiver);
            });

            // 5 节果冻大尾巴：惊恐翘卷护身同时剧烈左右拍打汤面！
            for (int i = 0; i < TAIL_BONES.length; i++) {
                final int seg = i;
                snapshots.ifPresent(TAIL_BONES[seg], snap -> {
                    float curlUp = 0.20f + seg * 0.09f + spasm * 0.08f;
                    float lash = Mth.sin(t * (panicFreq * 1.1f) - seg * 0.65f) * (onBoard ? 0.12f : (0.28f + seg * 0.06f)) * vigor;
                    snap.setRotX(snap.getRotX() + curlUp);
                    snap.setRotY(snap.getRotY() + lash + microShiver * 1.4f);
                    float tense = 1.0f - 0.06f * spasm;
                    snap.setScale(snap.getScaleX() * tense, snap.getScaleY() * tense, snap.getScaleZ());
                });
            }
        } else if (mood == MaggotEntity.MOOD_COOKING_ONSEN) {
            // 温泉泡澡反转彩蛋：眯眼享受温热甜汤 + 悠闲摇晃尾巴 + 双手搭在锅沿！
            float sway = Mth.sin(t * 0.18f);
            snapshots.ifPresent("head", snap -> {
                snap.setRotX(snap.getRotX() + 0.14f + 0.04f * Mth.sin(t * 0.26f));
                snap.setRotZ(snap.getRotZ() + 0.12f * sway);
            });
            snapshots.ifPresent("eye_lid_left", snap -> snap.setTranslateY(snap.getTranslateY() - 0.55f));
            snapshots.ifPresent("eye_lid_right", snap -> snap.setTranslateY(snap.getTranslateY() - 0.55f));
            snapshots.ifPresent("arm_left", snap -> {
                snap.setRotX(snap.getRotX() + 0.72f);
                snap.setRotZ(snap.getRotZ() - 0.45f);
            });
            snapshots.ifPresent("arm_right", snap -> {
                snap.setRotX(snap.getRotX() + 0.72f);
                snap.setRotZ(snap.getRotZ() + 0.45f);
            });
            for (int i = 0; i < TAIL_BONES.length; i++) {
                final int seg = i;
                snapshots.ifPresent(TAIL_BONES[seg], snap -> {
                    snap.setRotX(snap.getRotX() + 0.16f + seg * 0.06f);
                    snap.setRotY(snap.getRotY() + 0.14f * Mth.sin(t * 0.22f - seg * 0.5f));
                    snap.setScale(snap.getScaleX() * 1.12f, snap.getScaleY() * 1.12f, snap.getScaleZ());
                });
            }
        }
    }

    @Override
    public boolean firePreRenderEvent(RenderPassInfo<State> info, SubmitNodeCollector collector) {
        boolean result = super.firePreRenderEvent(info, collector);
        State state = info.renderState();
        float s = state.visualScale;
        if (Math.abs(s - 1.0f) > 0.005f) {
            info.poseStack().scale(s, s, s);
        }
        if (state.mood == MaggotEntity.MOOD_SQUASHED) {
            // 压扁成融化蜡油般的薄饼贴在地上，略微缓慢呼吸起伏
            float breathe = 0.16f + 0.03f * Mth.sin(state.moodPhase * 0.45f);
            info.poseStack().scale(1.88f, breathe, 1.88f);
        } else if (state.mood == MaggotEntity.MOOD_PUPATING) {
            float jitter = Mth.sin(state.moodPhase * 2.2f) * 0.025f;
            info.poseStack().translate(jitter, 0f, -jitter * 0.7f);
        } else if (state.mood == MaggotEntity.MOOD_LIQUEFYING) {
            // 真液化围蛹：间歇性剧烈内部痉挛抽搐
            float p = state.liquefyProgress;
            float spasm = Math.max(0f, Mth.sin(state.moodPhase * 0.35f) - 0.55f) * 2.2f;
            float jitter = Mth.sin(state.moodPhase * 3.1f) * (0.015f + (0.028f + spasm * 0.022f) * p);
            float squashY = 1.0f - 0.22f * p;
            float swellXZ = 1.0f + 0.18f * p;
            info.poseStack().translate(jitter, 0f, -jitter * 0.8f);
            info.poseStack().scale(swellXZ, squashY, swellXZ);
        } else if (state.cookMode != MaggotEntity.COOK_MODE_NONE) {
            float t = state.moodPhase;
            float p = state.cookProgress;
            if (state.mood == MaggotEntity.MOOD_COOKING_ONSEN) {
                // 温泉泡澡：微微漂浮、越喝越圆润
                float floatY = Mth.sin(t * 0.16f) * 0.024f;
                float plump = 0.78f + 0.10f * p;
                info.poseStack().translate(0f, floatY, 0f);
                info.poseStack().scale(plump, 0.76f, plump);
            } else if (state.cookMode == MaggotEntity.COOK_MODE_SKILLET) {
                // 煎锅 / 营火：烫脚弹跳 + 高频热油滋滋抖动 + 临近出锅略微紧缩酥脆
                float jx = Mth.sin(t * 9.2f) * (0.018f + 0.028f * p);
                float jz = Mth.cos(t * 11.4f) * (0.018f + 0.028f * p);
                float hop = Math.abs(Mth.sin(t * (1.25f + p * 0.9f))) * (0.065f * (1.0f - p * 0.45f));
                float fit = 0.82f - 0.08f * p;
                info.poseStack().translate(jx, hop, jz);
                info.poseStack().scale(fit, fit * (1.0f - 0.08f * p), fit);
            } else if (state.cookMode == MaggotEntity.COOK_MODE_CUTTING_BOARD) {
                // 砧板：抱紧自己高频瑟瑟发抖
                float jx = Mth.sin(t * 10.6f) * 0.022f;
                float jz = Mth.cos(t * 13.1f) * 0.018f;
                info.poseStack().translate(jx, 0f, jz);
                info.poseStack().scale(0.84f, 0.80f, 0.84f);
            } else {
                // 炖锅 / 沸腾炼药锅 / 农夫乐事厨锅：贴合锅口尺寸 + 高频哆嗦 + 试图蹦出锅外的挣扎起伏！
                float spasm = Math.max(0f, Mth.sin(t * 0.44f) - 0.60f) * 2.4f;
                float amp = 0.014f + 0.028f * p + 0.015f * spasm;
                float jx = Mth.sin(t * 8.4f) * amp;
                float jz = Mth.cos(t * 10.9f) * amp;
                float struggleBob = Math.max(0f, Mth.sin(t * (0.85f + p * 0.65f))) * (0.052f * (1.0f - p * 0.4f));
                float fit = 0.76f;
                info.poseStack().translate(jx, struggleBob, jz);
                info.poseStack().scale(fit, fit, fit);
            }
        }
        return result;
    }

    public static final class MaggotModel extends GeoModel<MaggotEntity> {
        private static final Identifier MODEL_ART = Identifier.fromNamespaceAndPath(Justarod.MODID, "entity/maggot");
        private static final Identifier MODEL_WILD = Identifier.fromNamespaceAndPath(Justarod.MODID, "entity/maggot_wild");
        private static final Identifier ANIM_ART = Identifier.fromNamespaceAndPath(Justarod.MODID, "entity/maggot");
        private static final Identifier ANIM_WILD = Identifier.fromNamespaceAndPath(Justarod.MODID, "entity/maggot_wild");
        private static final Identifier ANIM_DANCE = Identifier.fromNamespaceAndPath(Justarod.MODID, "entity/maggot_dance");
        private static final Identifier TEX_ART = Identifier.fromNamespaceAndPath(Justarod.MODID, "textures/entity/maggot.png");
        private static final Identifier TEX_WILD = Identifier.fromNamespaceAndPath(Justarod.MODID, "textures/entity/maggot_wild.png");

        @Override
        public Identifier getModelResource(GeoRenderState renderState) {
            return (renderState instanceof State s && s.wild) ? MODEL_WILD : MODEL_ART;
        }

        @Override
        public Identifier getTextureResource(GeoRenderState renderState) {
            return (renderState instanceof State s && s.wild) ? TEX_WILD : TEX_ART;
        }

        @Override
        public Identifier getAnimationResource(MaggotEntity animatable) {
            if (animatable.isDancing()) return ANIM_DANCE;
            return animatable.isWild() ? ANIM_WILD : ANIM_ART;
        }
    }
}
