package org.cneko.justarod.client.roach;

import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.model.GeoModel;
import com.geckolib.renderer.GeoEntityRenderer;
import com.geckolib.renderer.base.BoneSnapshots;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.base.RenderPassInfo;
import com.mojang.math.Axis;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.cneko.justarod.Justarod;
import org.cneko.justarod.roach.CockroachEntity;
import org.cneko.justarod.roach.CockroachPoseState;

import java.util.Map;

/**
 * 蟑螂娘双形态（曲奇 {@code roach_cookie} × 绯缎 {@code roach_ribbon}）GeckoLib 5.5 渲染器。
 *
 * <p>核心特色：藏箱状态使用 GeckoLib 5.5 的 {@code BoneSnapshot.skipRender(true)} 仅隐藏躯干与头部立方体，
 * 同时保留 {@code head} 的子骨骼 {@code antenna_L / antenna_R} 正常渲染，配合微开箱缝实现「只露颤动触角」名场面。
 */
public class CockroachRenderer extends GeoEntityRenderer<CockroachEntity, CockroachRenderer.State> {

    private static final String[] HIDDEN_WITH_CHILDREN = {
            "leg_L", "leg_R", "wing_L", "wing_R", "arm_L", "arm_R", "cookie"
    };

    public static final class State extends EntityRenderState implements GeoRenderState {
        private final Map<DataTicket<?>, Object> data = new Reference2ObjectOpenHashMap<>();
        boolean ribbon = false;
        boolean inChest = false;
        boolean chestPeek = false;
        boolean flying = false;
        boolean squashed = false;
        boolean trapped = false;
        boolean cuddlingBed = false;
        int bedSide = 0;
        boolean bickering = false;
        Direction chestFacing = Direction.SOUTH;
        CockroachPoseState poseState = CockroachPoseState.NORMAL;
        float visualScale = 1.0f;
        float animPhase = 0f;
        float retractFactor = 0f;
        boolean moving = false;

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

    public CockroachRenderer(EntityRendererProvider.Context context) {
        super(context, new CockroachModel());
        this.shadowRadius = 0.34f;
    }

    @Override
    public State createRenderState(CockroachEntity animatable, Void unused) {
        return new State();
    }

    @Override
    public void captureDefaultRenderState(CockroachEntity animatable, Void unused, State state, float partialTick) {
        super.captureDefaultRenderState(animatable, unused, state, partialTick);
        state.ribbon = animatable.isRibbon();
        state.inChest = animatable.isInChest();
        state.chestPeek = animatable.isChestPeeking();
        state.flying = animatable.isFlying();
        state.squashed = animatable.isSquashed();
        state.trapped = animatable.isTrapped();
        state.cuddlingBed = animatable.isCuddlingBed();
        state.bedSide = animatable.getBedSide();
        state.bickering = animatable.getBickerTicks() > 0;
        state.chestFacing = animatable.getChestFacing();
        state.poseState = animatable.getPoseState();
        state.visualScale = animatable.getVisualScale();
        state.animPhase = animatable.tickCount + partialTick;
        state.moving = animatable.getDeltaMovement().horizontalDistanceSqr() > 0.0005;

        if (state.inChest) {
            state.shadowRadius = 0.0f;
            BlockPos cPos = animatable.getChestPos();
            if (cPos != null) {
                BlockPos lightSample = cPos.relative(state.chestFacing);
                state.lightCoords = LevelRenderer.getLightCoords(animatable.level(), lightSample);
            }
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null && !state.chestPeek) {
                double dist = mc.player.position().distanceTo(animatable.position());
                float proximity = Mth.clamp((float) ((3.8 - dist) / 2.2), 0f, 1f);
                // 玩家直视箱子时更警觉，间隔性探出试探
                Vec3 toChest = animatable.position().add(0, 0.65, 0).subtract(mc.player.getEyePosition()).normalize();
                float stare = Mth.clamp((float) mc.player.getLookAngle().dot(toChest), 0f, 1f);
                float cycle = 0.5f + 0.5f * Mth.sin(state.animPhase * 0.09f + animatable.getId());
                float shy = proximity * (0.45f + 0.55f * stare);
                state.retractFactor = Mth.clamp(shy * (0.45f + 0.55f * cycle), 0f, 1f);
            } else {
                state.retractFactor = 0f;
            }
        } else {
            state.shadowRadius = 0.34f * Mth.clamp(state.visualScale, 0.5f, 1.5f);
            state.retractFactor = 0f;
        }
    }

    @Override
    public void adjustModelBonesForRender(RenderPassInfo<State> renderPassInfo, BoneSnapshots snapshots) {
        super.adjustModelBonesForRender(renderPassInfo, snapshots);
        State state = renderPassInfo.renderState();
        float t = state.animPhase;

        if (state.inChest) {
            // 四肢、翅膀、曲奇斜挎包连同子骨骼一并跳过渲染
            for (String bone : HIDDEN_WITH_CHILDREN) {
                snapshots.ifPresent(bone, snap -> {
                    snap.skipRender(true);
                    snap.skipChildrenRender(true);
                });
            }
            // body 只隐藏自身立方体，绝不能 skipChildrenRender 或 setScale(0)，否则 head 和触角都会消失！
            snapshots.ifPresent("body", snap -> snap.skipRender(true));

            if (state.chestPeek) {
                // 蹲姿喂食：保留 head 可见，小幅歪头微笑探出箱缝
                snapshots.ifPresent("head", snap -> {
                    snap.skipRender(false);
                    snap.setRotX(snap.getRotX() - 0.14f);
                    snap.setRotZ(snap.getRotZ() + Mth.sin(t * 0.16f) * 0.10f);
                });
                snapshots.ifPresent("antenna_L", snap -> {
                    snap.setRotX(snap.getRotX() + Mth.sin(t * 0.32f) * 0.10f);
                    snap.setRotZ(snap.getRotZ() + Mth.cos(t * 0.25f) * 0.08f);
                });
                snapshots.ifPresent("antenna_R", snap -> {
                    snap.setRotX(snap.getRotX() + Mth.sin(t * 0.32f + 1.1f) * 0.10f);
                    snap.setRotZ(snap.getRotZ() - Mth.cos(t * 0.27f) * 0.08f);
                });
            } else {
                // 箱缝仅露触角：只跳过 head 自身方块，子骨骼 antenna_L / antenna_R 继续渲染！
                snapshots.ifPresent("head", snap -> {
                    snap.skipRender(true);
                    snap.setRotX(snap.getRotX() - 1.12f); // 前倾让向上拱起的触角水平探出箱缝
                });
                float alert = 1.0f + state.retractFactor * 1.6f;
                snapshots.ifPresent("antenna_L", snap -> {
                    snap.setRotX(snap.getRotX() + Mth.sin(t * 0.28f * alert) * 0.12f);
                    snap.setRotY(snap.getRotY() + Mth.cos(t * 0.19f) * 0.14f);
                });
                snapshots.ifPresent("antenna_R", snap -> {
                    snap.setRotX(snap.getRotX() + Mth.sin(t * 0.31f * alert + 1.4f) * 0.12f);
                    snap.setRotY(snap.getRotY() - Mth.cos(t * 0.21f + 0.8f) * 0.14f);
                });
            }
            return;
        }

        // 箱外正常状态：触角雷达轻晃 + 曲奇包惯性摆动
        snapshots.ifPresent("antenna_L", snap -> {
            snap.setRotX(snap.getRotX() + Mth.sin(t * 0.18f) * 0.06f);
            snap.setRotZ(snap.getRotZ() + Mth.cos(t * 0.14f) * 0.05f);
        });
        snapshots.ifPresent("antenna_R", snap -> {
            snap.setRotX(snap.getRotX() + Mth.sin(t * 0.19f + 0.9f) * 0.06f);
            snap.setRotZ(snap.getRotZ() - Mth.cos(t * 0.15f + 0.7f) * 0.05f);
        });

        if (!state.ribbon && state.moving) {
            snapshots.ifPresent("cookie", snap -> {
                snap.setRotZ(snap.getRotZ() + Mth.sin(t * 0.55f) * 0.12f);
                snap.setRotX(snap.getRotX() + Mth.cos(t * 0.55f) * 0.08f);
            });
        }

        // 飞行前倾姿态 + 触角随气流后掠
        if (state.flying) {
            snapshots.ifPresent("body", snap -> snap.setRotX(snap.getRotX() - 0.24f));
            snapshots.ifPresent("leg_L", snap -> snap.setRotX(snap.getRotX() + 0.35f));
            snapshots.ifPresent("leg_R", snap -> snap.setRotX(snap.getRotX() + 0.35f));
            snapshots.ifPresent("antenna_L", snap -> snap.setRotX(snap.getRotX() + 0.28f + Mth.sin(t * 1.1f) * 0.08f));
            snapshots.ifPresent("antenna_R", snap -> snap.setRotX(snap.getRotX() + 0.28f + Mth.cos(t * 1.1f) * 0.08f));
        }

        // 粘虫板上委屈扑腾
        if (state.trapped) {
            float flail = Mth.sin(t * 1.35f) * 0.45f;
            snapshots.ifPresent("arm_L", snap -> {
                snap.setRotX(snap.getRotX() - 0.75f + flail);
                snap.setRotZ(snap.getRotZ() - 0.35f);
            });
            snapshots.ifPresent("arm_R", snap -> {
                snap.setRotX(snap.getRotX() - 0.75f - flail);
                snap.setRotZ(snap.getRotZ() + 0.35f);
            });
            snapshots.ifPresent("head", snap -> snap.setRotZ(snap.getRotZ() + Mth.sin(t * 0.42f) * 0.14f));
        }

        // 钻被窝贴贴 + 争位置拌嘴动作
        if (state.cuddlingBed) {
            float lean = state.bedSide == 0 ? 0.0f : -state.bedSide * 0.22f;
            snapshots.ifPresent("body", snap -> {
                snap.setRotX(snap.getRotX() - 0.14f);
                snap.setRotZ(snap.getRotZ() + lean);
            });
            snapshots.ifPresent("leg_L", snap -> snap.setRotX(snap.getRotX() + 0.55f));
            snapshots.ifPresent("leg_R", snap -> snap.setRotX(snap.getRotX() + 0.55f));
            if (state.bickering) {
                float argue = Mth.sin(t * 0.85f);
                snapshots.ifPresent("head", snap -> snap.setRotY(snap.getRotY() + argue * 0.24f));
                snapshots.ifPresent("antenna_L", snap -> snap.setRotX(snap.getRotX() + argue * 0.18f));
                snapshots.ifPresent("antenna_R", snap -> snap.setRotX(snap.getRotX() - argue * 0.18f));
                snapshots.ifPresent("arm_R", snap -> snap.setRotX(snap.getRotX() - 0.65f + argue * 0.18f));
            }
        }

        // 强光闪光弹 / 杀虫喷雾：翻肚皮抽搐装死
        if (state.poseState == CockroachPoseState.PLAY_DEAD || state.poseState == CockroachPoseState.STUNNED_FLASH) {
            float twitch = Math.max(0f, Mth.sin(t * 0.35f) - 0.75f) * 0.28f;
            snapshots.ifPresent("leg_L", snap -> snap.setRotX(snap.getRotX() + 0.55f + twitch));
            snapshots.ifPresent("leg_R", snap -> snap.setRotX(snap.getRotX() + 0.55f - twitch));
            snapshots.ifPresent("arm_L", snap -> snap.setRotZ(snap.getRotZ() - 0.5f));
            snapshots.ifPresent("arm_R", snap -> snap.setRotZ(snap.getRotZ() + 0.5f));
        }
    }

    @Override
    public boolean firePreRenderEvent(RenderPassInfo<State> info, SubmitNodeCollector collector) {
        boolean result = super.firePreRenderEvent(info, collector);
        State state = info.renderState();

        if (state.inChest) {
            // 按世界方向将触角/探头推出箱缝外侧，并精确对齐到箱缝高度 Y ≈ 0.59
            float pushOut = state.chestPeek ? 0.30f : (0.34f - state.retractFactor * 0.16f);
            float baseDropY = state.ribbon ? -0.95f : -0.70f;
            float dy = baseDropY + (state.chestPeek ? 0.24f : 0.0f);
            info.poseStack().translate(
                    state.chestFacing.getStepX() * pushOut,
                    dy,
                    state.chestFacing.getStepZ() * pushOut
            );
        }

        float s = state.visualScale;
        if (Math.abs(s - 1.0f) > 0.005f) {
            info.poseStack().scale(s, s, s);
        }

        if (!state.inChest && state.squashed) {
            float breathe = 0.16f + 0.025f * Mth.sin(state.animPhase * 0.48f);
            info.poseStack().scale(1.85f, breathe, 1.85f);
        } else if (!state.inChest && state.flying) {
            info.poseStack().translate(0.0f, Mth.sin(state.animPhase * 0.25f) * 0.08f, 0.0f);
        } else if (!state.inChest && state.cuddlingBed) {
            info.poseStack().translate(0.0f, -0.18f, 0.0f);
        } else if (!state.inChest && (state.poseState == CockroachPoseState.PLAY_DEAD || state.poseState == CockroachPoseState.STUNNED_FLASH)) {
            float wobble = Mth.sin(state.animPhase * 0.42f) * 4.0f;
            info.poseStack().translate(0.0f, 0.28f, 0.0f);
            info.poseStack().mulPose(Axis.XP.rotationDegrees(-88.0f + wobble));
        }
        return result;
    }

    public static final class CockroachModel extends GeoModel<CockroachEntity> {
        private static final Identifier MODEL_COOKIE = Identifier.fromNamespaceAndPath(Justarod.MODID, "entity/roach_cookie");
        private static final Identifier MODEL_RIBBON = Identifier.fromNamespaceAndPath(Justarod.MODID, "entity/roach_ribbon");
        private static final Identifier ANIM_COOKIE = Identifier.fromNamespaceAndPath(Justarod.MODID, "entity/roach_cookie");
        private static final Identifier ANIM_RIBBON = Identifier.fromNamespaceAndPath(Justarod.MODID, "entity/roach_ribbon");
        private static final Identifier TEX_COOKIE = Identifier.fromNamespaceAndPath(Justarod.MODID, "textures/entity/roach_cookie.png");
        private static final Identifier TEX_RIBBON = Identifier.fromNamespaceAndPath(Justarod.MODID, "textures/entity/roach_ribbon.png");

        @Override
        public Identifier getModelResource(GeoRenderState renderState) {
            return (renderState instanceof State s && s.ribbon) ? MODEL_RIBBON : MODEL_COOKIE;
        }

        @Override
        public Identifier getTextureResource(GeoRenderState renderState) {
            return (renderState instanceof State s && s.ribbon) ? TEX_RIBBON : TEX_COOKIE;
        }

        @Override
        public Identifier getAnimationResource(CockroachEntity animatable) {
            return animatable.isRibbon() ? ANIM_RIBBON : ANIM_COOKIE;
        }
    }
}
