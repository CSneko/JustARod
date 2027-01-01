package org.cneko.justarod.client.roach;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.model.GeoModel;
import com.geckolib.renderer.GeoEntityRenderer;
import com.geckolib.renderer.base.BoneSnapshots;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.base.RenderPassInfo;
import com.mojang.math.Axis;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.cneko.justarod.Justarod;
import org.cneko.justarod.roach.CockroachEntity;
import org.cneko.justarod.roach.CockroachExpression;
import org.cneko.justarod.roach.CockroachPoseState;

import java.util.List;
import java.util.Map;

/**
 * 蟑螂娘双形态（曲奇 {@code roach_cookie} × 绯缎 {@code roach_ribbon}）GeckoLib 5.5 渲染器。
 *
 * <p>核心特色：藏箱状态使用 GeckoLib 5.5 的 {@code BoneSnapshot.skipRender(true)} 仅隐藏躯干与头部立方体，
 * 同时保留 {@code head} 的子骨骼 {@code antenna_L / antenna_R} 正常渲染，配合微开箱缝实现「只露颤动触角」名场面。
 */
public class CockroachRenderer extends GeoEntityRenderer<CockroachEntity, CockroachRenderer.State> {

    private static final String[] HIDDEN_WITH_CHILDREN = {
            "leg_L", "leg_R", "wing_L", "wing_R", "hindwing_L", "hindwing_R", "arm_L", "arm_R", "cookie"
    };

    public static final class State extends EntityRenderState implements GeoRenderState {
        private final Map<DataTicket<?>, Object> data = new Reference2ObjectOpenHashMap<>();
        boolean ribbon = false;
        boolean inChest = false;
        boolean chestPeek = false;
        boolean flying = false;
        boolean gliding = false;
        boolean carrying = false;
        boolean lapPillow = false;
        boolean restingOnLap = false;
        boolean yandereLocking = false;
        boolean yanderePouncing = false;
        boolean behindStaring = false;
        int lapPetTicks = 0;
        float bodyYaw = 0f;
        boolean rescueSprinting = false;
        boolean rescueAftermath = false;
        boolean hasEmote = false;
        boolean squashed = false;
        boolean trapped = false;
        boolean cuddlingBed = false;
        int bedSide = 0;
        boolean bickering = false;
        Direction chestFacing = Direction.SOUTH;
        CockroachPoseState poseState = CockroachPoseState.NORMAL;
        CockroachExpression expression = CockroachExpression.NORMAL;
        float visualScale = 1.0f;
        float animPhase = 0f;
        float retractFactor = 0f;
        boolean moving = false;
        String speechText = "";
        int speechTicks = 0;
        int speechMaxTicks = 0;
        float entityVisualHeight = 1.18f;
        boolean sitting = false;
        float partialTick = 0f;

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
        state.gliding = animatable.isGliding();
        state.carrying = animatable.isCarryingPlayer();
        state.lapPillow = animatable.isLapPillowActive();
        state.restingOnLap = animatable.isRestingOnOwnerLap();
        state.yandereLocking = animatable.isYandereLocking();
        state.yanderePouncing = animatable.getYanderePounceTicks() > 0;
        state.behindStaring = animatable.isBehindStaring();
        state.lapPetTicks = animatable.getLapPetTicks();
        state.bodyYaw = Mth.rotLerp(partialTick, animatable.yBodyRotO, animatable.yBodyRot);
        state.rescueSprinting = animatable.isRescueSprinting();
        state.rescueAftermath = animatable.isRescueAftermath();
        state.hasEmote = animatable.hasActiveEmote();
        state.squashed = animatable.isSquashed();
        state.trapped = animatable.isTrapped();
        state.cuddlingBed = animatable.isCuddlingBed();
        state.bedSide = animatable.getBedSide();
        state.bickering = animatable.getBickerTicks() > 0;
        state.chestFacing = animatable.getChestFacing();
        state.poseState = animatable.getPoseState();
        state.expression = animatable.resolveActiveExpression();
        state.visualScale = animatable.getVisualScale();
        state.animPhase = animatable.tickCount + partialTick;
        state.moving = animatable.getDeltaMovement().horizontalDistanceSqr() > 0.0005;
        state.speechText = animatable.getSpeechText();
        state.speechTicks = animatable.getSpeechTicks();
        state.speechMaxTicks = animatable.getSpeechMaxTicks();
        state.entityVisualHeight = animatable.getVisualHeight();
        state.sitting = animatable.isOrderedToSit();
        state.partialTick = partialTick;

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
                // 蹲姿喂食：保留 head 和 eyelids 可见，小幅歪头微笑探出箱缝
                snapshots.ifPresent("head", snap -> {
                    snap.skipRender(false);
                    snap.setRotX(snap.getRotX() - 0.14f);
                    snap.setRotZ(snap.getRotZ() + Mth.sin(t * 0.16f) * 0.10f);
                });
                snapshots.ifPresent("eyelids", snap -> snap.skipRender(false));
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
                // head 略微后仰 (+0.65 rad) 把触角根部藏进暗箱内部，再将左右触角向前摆出 (±1.10 rad) 越过 Y=0.625 的箱口上沿探出缝外
                snapshots.ifPresent("head", snap -> {
                    snap.skipRender(true);
                    snap.setRotX(snap.getRotX() + 0.65f);
                });
                snapshots.ifPresent("eyelids", snap -> snap.skipRender(true));
                float alert = 1.0f + state.retractFactor * 1.6f;
                snapshots.ifPresent("antenna_L", snap -> {
                    snap.setRotX(snap.getRotX() + 0.30f + Mth.sin(t * 0.28f * alert) * 0.10f);
                    snap.setRotY(snap.getRotY() + 1.10f + Mth.cos(t * 0.19f) * 0.12f);
                });
                snapshots.ifPresent("antenna_R", snap -> {
                    snap.setRotX(snap.getRotX() + 0.30f + Mth.sin(t * 0.31f * alert + 1.4f) * 0.10f);
                    snap.setRotY(snap.getRotY() - 1.10f - Mth.cos(t * 0.21f + 0.8f) * 0.12f);
                });
            }
            return;
        }

        // 箱外正常待机/行走状态：轻度触角雷达轻晃 + 曲奇包惯性摆动（不覆盖 v9/病娇已编排好的动作）
        if (!state.hasEmote && !state.flying && !state.gliding && !state.carrying && !state.lapPillow
                && !state.restingOnLap && !state.yandereLocking && !state.yanderePouncing && !state.behindStaring
                && !state.rescueSprinting && !state.rescueAftermath && !state.trapped
                && !state.cuddlingBed && !state.squashed && state.poseState == CockroachPoseState.NORMAL) {
            snapshots.ifPresent("antenna_L", snap -> {
                snap.setRotX(snap.getRotX() + Mth.sin(t * 0.18f) * 0.06f);
                snap.setRotZ(snap.getRotZ() + Mth.cos(t * 0.14f) * 0.05f);
            });
            snapshots.ifPresent("antenna_R", snap -> {
                snap.setRotX(snap.getRotX() + Mth.sin(t * 0.19f + 0.9f) * 0.06f);
                snap.setRotZ(snap.getRotZ() - Mth.cos(t * 0.15f + 0.7f) * 0.05f);
            });
        }

        if (!state.ribbon && state.moving && !state.hasEmote && !state.cuddlingBed) {
            snapshots.ifPresent("cookie", snap -> {
                snap.setRotZ(snap.getRotZ() + Mth.sin(t * 0.55f) * 0.12f);
                snap.setRotX(snap.getRotX() + Mth.cos(t * 0.55f) * 0.08f);
            });
        }

        // 曲奇反向膝枕骨骼精调：横卧放松仰望主人，被摸头时幸福蹭手扭头与触角轻颤
        if (state.restingOnLap) {
            float breath = Mth.sin(t * 0.11f);
            float petWave = state.lapPetTicks > 0 ? Mth.sin(t * 0.52f) : 0f;
            float antFast = state.lapPetTicks > 0 ? Mth.sin(t * 0.70f) * 0.14f : Mth.sin(t * 0.22f) * 0.05f;
            snapshots.ifPresent("leg_L", snap -> {
                snap.setRotX(snap.getRotX() - 0.18f + breath * 0.02f);
                snap.setRotZ(snap.getRotZ() - 0.06f);
            });
            snapshots.ifPresent("leg_R", snap -> {
                snap.setRotX(snap.getRotX() - 0.28f - breath * 0.02f);
                snap.setRotZ(snap.getRotZ() + 0.06f);
            });
            snapshots.ifPresent("arm_L", snap -> {
                snap.setRotX(snap.getRotX() - 0.42f);
                snap.setRotZ(snap.getRotZ() + 0.20f);
            });
            snapshots.ifPresent("arm_R", snap -> {
                snap.setRotX(snap.getRotX() - 0.46f);
                snap.setRotZ(snap.getRotZ() - 0.20f);
            });
            snapshots.ifPresent("head", snap -> {
                snap.setRotX(snap.getRotX() - 0.10f + breath * 0.02f);
                snap.setRotY(snap.getRotY() + 0.22f + petWave * 0.10f);
                snap.setRotZ(snap.getRotZ() - 0.18f + petWave * 0.08f);
            });
            snapshots.ifPresent("antenna_L", snap -> snap.setRotX(snap.getRotX() + antFast));
            snapshots.ifPresent("antenna_R", snap -> snap.setRotX(snap.getRotX() - antFast));
        }

        // 病娇扑锁 / 挣扎收紧瞬间：在专属 yandere_pounce 动作之上叠加高频窒息颤抖！
        if (state.yanderePouncing) {
            float shiver = Mth.sin(t * 2.6f) * 0.045f;
            float nod = Mth.cos(t * 2.9f) * 0.035f;
            snapshots.ifPresent("body", snap -> snap.setRotZ(snap.getRotZ() + shiver));
            snapshots.ifPresent("head", snap -> {
                snap.setRotX(snap.getRotX() + nod);
                snap.setRotZ(snap.getRotZ() - shiver * 1.15f);
            });
        }

        // 绝境救援全速俯冲前倾姿态
        if (state.rescueSprinting) {
            snapshots.ifPresent("body", snap -> snap.setRotX(snap.getRotX() + 0.24f));
        }

        // 绝境救援落地后怕发抖与低头喘气
        if (state.rescueAftermath) {
            float shiver = Mth.sin(t * 1.4f) * 0.035f;
            float pant = Mth.sin(t * 0.45f) * 0.04f;
            snapshots.ifPresent("body", snap -> snap.setRotZ(snap.getRotZ() + shiver));
            snapshots.ifPresent("head", snap -> snap.setRotX(snap.getRotX() + 0.14f + pant));
            snapshots.ifPresent("antenna_L", snap -> snap.setRotX(snap.getRotX() + 0.20f));
            snapshots.ifPresent("antenna_R", snap -> snap.setRotX(snap.getRotX() + 0.20f));
        }

        // 钻被窝刚上床那 3 秒拌嘴：在 cuddle_sleep 动画基础上叠加轻微转头与触角抖动
        if (state.cuddlingBed && state.bickering) {
            float argue = Mth.sin(t * 0.85f);
            snapshots.ifPresent("head", snap -> snap.setRotY(snap.getRotY() + argue * 0.16f));
            snapshots.ifPresent("antenna_L", snap -> snap.setRotX(snap.getRotX() + argue * 0.12f));
            snapshots.ifPresent("antenna_R", snap -> snap.setRotX(snap.getRotX() - argue * 0.12f));
        }

        // 强光闪光弹 / 杀虫喷雾：翻肚皮抽搐装死
        if (state.poseState == CockroachPoseState.PLAY_DEAD || state.poseState == CockroachPoseState.STUNNED_FLASH) {
            float twitch = Math.max(0f, Mth.sin(t * 0.35f) - 0.75f) * 0.28f;
            snapshots.ifPresent("leg_L", snap -> snap.setRotX(snap.getRotX() + 0.55f + twitch));
            snapshots.ifPresent("leg_R", snap -> snap.setRotX(snap.getRotX() + 0.55f - twitch));
            snapshots.ifPresent("arm_L", snap -> snap.setRotZ(snap.getRotZ() - 0.5f));
            snapshots.ifPresent("arm_R", snap -> snap.setRotZ(snap.getRotZ() + 0.5f));
        }

        // 惊慌 / 病娇 / 晕眩表情下禁用眨眼眼睑，防止盖住特种眼神
        if (state.expression == CockroachExpression.PANIC
                || state.expression == CockroachExpression.YANDERE
                || state.expression == CockroachExpression.DIZZY) {
            snapshots.ifPresent("eyelids", snap -> snap.skipRender(true));
        }
    }

    @Override
    public boolean firePreRenderEvent(RenderPassInfo<State> info, SubmitNodeCollector collector) {
        boolean result = super.firePreRenderEvent(info, collector);
        State state = info.renderState();

        if (state.inChest) {
            // 触角根部藏在暗箱内侧，尖端越过箱体上沿 (Y=0.625) 从微开箱口探出；蹲姿喂食时头部位于箱口正上方探头
            float pushOut = state.chestPeek ? 0.10f : (0.34f - state.retractFactor * 0.16f);
            float baseDropY = state.ribbon ? -0.84f : -0.58f;
            float dy = baseDropY + (state.chestPeek ? 0.32f : 0.0f);
            info.poseStack().translate(
                    state.chestFacing.getStepX() * pushOut,
                    dy,
                    state.chestFacing.getStepZ() * pushOut
            );
        }

        // 藏箱状态保持 1.0 缩放以对齐箱缝露触角位置，箱外恢复角色真实体型（绯缎 1.50x）
        float s = state.inChest ? 1.0f : state.visualScale;
        if (!state.inChest && state.restingOnLap) {
            float yawRad = state.bodyYaw * Mth.DEG_TO_RAD;
            float fwdX = -Mth.sin(yawRad);
            float fwdZ = Mth.cos(yawRad);
            float leftX = Mth.cos(yawRad);
            float leftZ = Mth.sin(yawRad);
            info.poseStack().translate(fwdX * 0.42f + leftX * 0.84f * s, 0.12f, fwdZ * 0.42f + leftZ * 0.84f * s);
            info.poseStack().mulPose(Axis.YP.rotationDegrees(-state.bodyYaw));
            info.poseStack().mulPose(Axis.ZP.rotationDegrees(76.0f));
            info.poseStack().mulPose(Axis.YP.rotationDegrees(-80.0f - (180.0f - state.bodyYaw)));
            if (Math.abs(s - 1.0f) > 0.005f) {
                info.poseStack().scale(s, s, s);
            }
            return result;
        }
        if (Math.abs(s - 1.0f) > 0.005f) {
            info.poseStack().scale(s, s, s);
        }

        if (!state.inChest && state.squashed) {
            float breathe = 0.16f + 0.025f * Mth.sin(state.animPhase * 0.48f);
            info.poseStack().scale(1.85f, breathe, 1.85f);
        } else if (!state.inChest && (state.poseState == CockroachPoseState.PLAY_DEAD || state.poseState == CockroachPoseState.STUNNED_FLASH)) {
            float wobble = Mth.sin(state.animPhase * 0.42f) * 4.0f;
            info.poseStack().translate(0.0f, 0.28f, 0.0f);
            info.poseStack().mulPose(Axis.XP.rotationDegrees(-88.0f + wobble));
        }
        return result;
    }

    @Override
    public void postRenderPass(RenderPassInfo<State> renderPassInfo, SubmitNodeCollector renderTasks) {
        super.postRenderPass(renderPassInfo, renderTasks);
        State state = renderPassInfo.renderState();
        CameraRenderState camera = renderPassInfo.cameraState();
        if (camera == null || state.speechText == null || state.speechText.isEmpty() || state.speechTicks <= 0) {
            return;
        }
        if (state.distanceToCameraSq > 26.0 * 26.0) {
            return;
        }
        renderSpeechBubble(renderPassInfo.poseStack(), renderTasks, state, camera);
    }

    private void renderSpeechBubble(PoseStack poseStack, SubmitNodeCollector renderTasks,
                                    State state, CameraRenderState camera) {
        Font font = Minecraft.getInstance().font;
        List<FormattedCharSequence> lines = font.split(Component.literal(state.speechText), 132);
        if (lines.isEmpty()) {
            return;
        }

        float remaining = Math.max(0f, state.speechTicks - state.partialTick);
        float maxTicks = Math.max(1f, state.speechMaxTicks);
        float elapsed = Math.max(0f, maxTicks - remaining);
        float fadeIn = Mth.clamp(elapsed / 4.0f, 0f, 1f);
        float fadeOut = Mth.clamp(remaining / 12.0f, 0f, 1f);
        float alpha = Math.min(fadeIn, fadeOut);
        if (alpha <= 0.04f) {
            return;
        }
        float pop = elapsed < 4.0f
                ? (0.82f + 0.22f * Mth.sin(fadeIn * Mth.HALF_PI))
                : (elapsed < 7.0f ? Mth.lerp((elapsed - 4.0f) / 3.0f, 1.04f, 1.0f) : 1.0f);

        int maxW = 0;
        for (FormattedCharSequence line : lines) {
            int w = font.width(line);
            if (w > maxW) maxW = w;
        }

        int padX = 6;
        int padY = 4;
        int lineH = 10;
        int tailH = 4;
        float boxW = maxW + padX * 2;
        float boxH = lines.size() * lineH + padY * 2 - 1;
        float left = -boxW * 0.5f;
        float right = boxW * 0.5f;
        float bottom = -tailH;
        float top = bottom - boxH;

        float anchorX = 0f;
        float anchorZ = 0f;
        float anchorY;
        if (state.inChest) {
            anchorY = 1.24f;
            anchorX = state.chestFacing.getStepX() * 0.16f;
            anchorZ = state.chestFacing.getStepZ() * 0.16f;
        } else if (state.squashed) {
            anchorY = 0.65f;
        } else if (state.restingOnLap) {
            float yawRad = state.bodyYaw * Mth.DEG_TO_RAD;
            anchorX = -Mth.sin(yawRad) * 0.36f;
            anchorZ = Mth.cos(yawRad) * 0.36f;
            anchorY = 0.82f;
        } else if (state.lapPillow) {
            anchorY = Math.max(0.85f, state.entityVisualHeight - 0.34f);
        } else if (state.cuddlingBed) {
            anchorY = Math.max(0.85f, state.entityVisualHeight - 0.10f) + (state.ribbon ? 0.22f : 0.0f);
        } else if (state.sitting || state.rescueAftermath) {
            anchorY = Math.max(0.85f, state.entityVisualHeight - 0.10f);
        } else if (state.carrying) {
            anchorY = state.entityVisualHeight + 0.12f;
        } else {
            anchorY = state.entityVisualHeight + 0.34f;
        }
        anchorY += Mth.sin(state.animPhase * 0.10f) * 0.025f;

        int fillR = state.ribbon ? 44 : 46;
        int fillG = state.ribbon ? 18 : 32;
        int fillB = state.ribbon ? 28 : 24;
        int fillA = Mth.clamp((int) (212 * alpha), 0, 255);

        int borderR = state.ribbon ? 229 : 245;
        int borderG = state.ribbon ? 107 : 193;
        int borderB = state.ribbon ? 138 : 108;
        int borderA = Mth.clamp((int) (235 * alpha), 0, 255);

        poseStack.pushPose();
        poseStack.translate(anchorX, anchorY, anchorZ);
        poseStack.mulPose(camera.orientation);
        float scale = 0.021f * pop;
        poseStack.scale(scale, -scale, scale);

        renderTasks.submitCustomGeometry(poseStack, RenderTypes.textBackground(), (pose, vc) -> {
            // 主背景填充
            emitQuad(vc, pose, left, top, right, bottom, -0.04f, fillR, fillG, fillB, fillA);
            // 1px 角色主题边框（曲奇暖金 / 绯缎玫红）
            emitQuad(vc, pose, left - 1f, top - 1f, right + 1f, top, -0.03f, borderR, borderG, borderB, borderA);
            emitQuad(vc, pose, left - 1f, bottom, right + 1f, bottom + 1f, -0.03f, borderR, borderG, borderB, borderA);
            emitQuad(vc, pose, left - 1f, top, left, bottom, -0.03f, borderR, borderG, borderB, borderA);
            emitQuad(vc, pose, right, top, right + 1f, bottom, -0.03f, borderR, borderG, borderB, borderA);
            // 底部居中小三角尾巴
            vc.addVertex(pose, -3.5f, bottom + 0.5f, -0.035f).setColor(borderR, borderG, borderB, borderA).setLight(LightCoordsUtil.FULL_BRIGHT);
            vc.addVertex(pose, -0.6f, 0.0f, -0.035f).setColor(borderR, borderG, borderB, borderA).setLight(LightCoordsUtil.FULL_BRIGHT);
            vc.addVertex(pose, 0.6f, 0.0f, -0.035f).setColor(borderR, borderG, borderB, borderA).setLight(LightCoordsUtil.FULL_BRIGHT);
            vc.addVertex(pose, 3.5f, bottom + 0.5f, -0.035f).setColor(borderR, borderG, borderB, borderA).setLight(LightCoordsUtil.FULL_BRIGHT);
        });

        int textAlpha = Mth.clamp((int) (255 * alpha), 10, 255);
        int textColor = (textAlpha << 24) | 0xFFFFFF;
        for (int i = 0; i < lines.size(); i++) {
            FormattedCharSequence line = lines.get(i);
            float lx = -font.width(line) * 0.5f;
            float ly = top + padY + i * lineH;
            renderTasks.submitText(poseStack, lx, ly, line, false, Font.DisplayMode.NORMAL,
                    LightCoordsUtil.FULL_BRIGHT, textColor, 0, 0);
        }

        poseStack.popPose();
    }

    private static void emitQuad(VertexConsumer vc, PoseStack.Pose pose,
                                 float x0, float y0, float x1, float y1, float z,
                                 int r, int g, int b, int a) {
        vc.addVertex(pose, x0, y0, z).setColor(r, g, b, a).setLight(LightCoordsUtil.FULL_BRIGHT);
        vc.addVertex(pose, x0, y1, z).setColor(r, g, b, a).setLight(LightCoordsUtil.FULL_BRIGHT);
        vc.addVertex(pose, x1, y1, z).setColor(r, g, b, a).setLight(LightCoordsUtil.FULL_BRIGHT);
        vc.addVertex(pose, x1, y0, z).setColor(r, g, b, a).setLight(LightCoordsUtil.FULL_BRIGHT);
    }

    public static final class CockroachModel extends GeoModel<CockroachEntity> {
        private static final Identifier MODEL_COOKIE = Identifier.fromNamespaceAndPath(Justarod.MODID, "entity/roach_cookie");
        private static final Identifier MODEL_RIBBON = Identifier.fromNamespaceAndPath(Justarod.MODID, "entity/roach_ribbon");
        private static final Identifier ANIM_COOKIE = Identifier.fromNamespaceAndPath(Justarod.MODID, "entity/roach_cookie");
        private static final Identifier ANIM_RIBBON = Identifier.fromNamespaceAndPath(Justarod.MODID, "entity/roach_ribbon");
        private static final Identifier[] TEX_COOKIE = buildTextures("roach_cookie");
        private static final Identifier[] TEX_RIBBON = buildTextures("roach_ribbon");

        private static Identifier[] buildTextures(String prefix) {
            CockroachExpression[] all = CockroachExpression.values();
            Identifier[] arr = new Identifier[all.length];
            for (CockroachExpression expr : all) {
                arr[expr.id()] = Identifier.fromNamespaceAndPath(
                        Justarod.MODID, "textures/entity/" + prefix + expr.textureSuffix() + ".png");
            }
            return arr;
        }

        @Override
        public Identifier getModelResource(GeoRenderState renderState) {
            return (renderState instanceof State s && s.ribbon) ? MODEL_RIBBON : MODEL_COOKIE;
        }

        @Override
        public Identifier getTextureResource(GeoRenderState renderState) {
            if (renderState instanceof State s) {
                int idx = s.expression != null ? s.expression.id() : 0;
                return s.ribbon ? TEX_RIBBON[idx] : TEX_COOKIE[idx];
            }
            return TEX_COOKIE[0];
        }

        @Override
        public Identifier getAnimationResource(CockroachEntity animatable) {
            return animatable.isRibbon() ? ANIM_RIBBON : ANIM_COOKIE;
        }
    }
}
