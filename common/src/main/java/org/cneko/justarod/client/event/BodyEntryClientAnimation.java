package org.cneko.justarod.client.event;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.cneko.justarod.body.BodyEntrySequenceController;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 玩家体内 3D 进入演出的客户端宿主双臂与第一人称手部动画引擎：
 * - 被抓进去（mode=1）：伸手前举把缩小玩家捧到半空 → 低头缓缓下放对准入口 → 交界处 3 次轻柔顿挫往里按压塞入 → 收手轻扶小腹；
 * - 主动钻入（mode=0）：双臂轻柔向下扶稳、微微低头注视对方一点点挤进来。
 */
public final class BodyEntryClientAnimation {
    private static final Map<Integer, AnimState> ACTIVE = new ConcurrentHashMap<>();
    @Nullable
    private static VisitorState localVisitor = null;
    private static float lastManualYaw = 0f;
    private static float lastManualPitch = 0f;
    private static int manualLookCooldown = 0;

    public record AnimState(ClientLevel level, int mode, int duration, boolean seated, long startedAt) {
        public float progress(float partialTick) {
            float age = (level.getGameTime() - startedAt) + partialTick;
            return Mth.clamp(age / Math.max(1, duration), 0f, 1f);
        }

        public boolean expired() {
            return (level.getGameTime() - startedAt) > duration + 6;
        }
    }

    public record VisitorState(ClientLevel level, int visitorId, int hostId, int mode, int duration,
                               boolean seated, long startedAt, Vec3 startPos) {
        public float progress(float partialTick) {
            float age = (level.getGameTime() - startedAt) + partialTick;
            return Mth.clamp(age / Math.max(1, duration), 0f, 1f);
        }

        public boolean expired() {
            return (level.getGameTime() - startedAt) > duration + 6;
        }
    }

    private BodyEntryClientAnimation() { }

    public static void clear() {
        ACTIVE.clear();
        localVisitor = null;
        manualLookCooldown = 0;
    }

    public static void handleSync(int hostEntityId, int mode, int packed) {
        Minecraft mc = Minecraft.getInstance();
        if (mode < 0 || mc.level == null) {
            ACTIVE.remove(hostEntityId);
            return;
        }
        int duration = Math.max(20, packed & 0xFFF);
        boolean seated = ((packed >> 12) & 1) != 0;
        ACTIVE.put(hostEntityId, new AnimState(mc.level, mode, duration, seated, mc.level.getGameTime()));
    }

    public static void handleVisitorSync(int visitorEntityId, int hostEntityId, int packed) {
        Minecraft mc = Minecraft.getInstance();
        if (hostEntityId < 0 || mc.level == null || mc.player == null || mc.player.getId() != visitorEntityId) {
            if (localVisitor != null && (hostEntityId < 0 || localVisitor.visitorId() == visitorEntityId)) {
                localVisitor = null;
                manualLookCooldown = 0;
            }
            return;
        }
        int duration = Math.max(20, packed & 0xFFF);
        int mode = (packed >> 12) & 0x3;
        boolean seated = ((packed >> 14) & 1) != 0;
        localVisitor = new VisitorState(mc.level, visitorEntityId, hostEntityId, mode, duration, seated,
                mc.level.getGameTime(), mc.player.position());
        lastManualYaw = mc.player.getYRot();
        lastManualPitch = mc.player.getXRot();
        manualLookCooldown = 0;
    }

    public static boolean isLocalVisitor(@Nullable Entity entity) {
        if (entity == null || localVisitor == null) return false;
        if (localVisitor.visitorId() != entity.getId() || localVisitor.level() != entity.level() || localVisitor.expired()) {
            if (localVisitor != null && (localVisitor.level() != entity.level() || localVisitor.expired())) {
                localVisitor = null;
            }
            return false;
        }
        return true;
    }

    /** 每客户端 tick 平滑更新被抓/钻入本地玩家的位置与柔和视角引导（零 teleport 抖动、零视角抢鼠标）。 */
    public static void tickLocalVisitor(Minecraft mc) {
        if (localVisitor == null || mc.player == null || mc.level == null) {
            localVisitor = null;
            return;
        }
        if (localVisitor.level() != mc.level || localVisitor.visitorId() != mc.player.getId() || localVisitor.expired()) {
            localVisitor = null;
            return;
        }
        Entity host = mc.level.getEntity(localVisitor.hostId());
        if (host == null || !host.isAlive()) {
            localVisitor = null;
            return;
        }

        float p = localVisitor.progress(0f);
        var point = BodyEntrySequenceController.computeTrajectory(
                host.position(), host.getEyeHeight(), host.getYRot(),
                localVisitor.seated(), host.isPassenger(), localVisitor.startPos(), localVisitor.mode(), p);

        var player = mc.player;
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = 0f;
        player.setPos(point.pos().x, point.pos().y, point.pos().z);

        // 柔和视角引导：若玩家自己转动鼠标则立刻礼让，不拉扯抖动；松手后丝滑朝向宿主面庞/入口
        float curYaw = player.getYRot();
        float curPitch = player.getXRot();
        if (Math.abs(Mth.wrapDegrees(curYaw - lastManualYaw)) > 0.35f
                || Math.abs(curPitch - lastManualPitch) > 0.35f) {
            manualLookCooldown = 18;
        } else if (manualLookCooldown > 0) {
            manualLookCooldown--;
        }

        if (mc.screen == null && manualLookCooldown == 0 && !mc.options.getCameraType().isMirrored()) {
            Vec3 eyePos = point.pos().add(0, 1.62 * point.scale(), 0);
            Vec3 lookTarget = (localVisitor.mode() == BodyEntrySequenceController.MODE_GRAB_IN && p < 0.36f)
                    ? host.getEyePosition().add(0, -0.04, 0)
                    : host.position().add(0, host.getEyeHeight() * (localVisitor.seated() ? 0.50 : 0.54), 0);
            Vec3 diff = lookTarget.subtract(eyePos);
            double horiz = Math.hypot(diff.x, diff.z);
            if (horiz > 0.06) {
                float targetYaw = (float) (Mth.atan2(diff.z, diff.x) * Mth.RAD_TO_DEG) - 90.0f;
                float targetPitch = Mth.clamp((float) -(Mth.atan2(diff.y, horiz) * Mth.RAD_TO_DEG), -35f, 35f);
                float dYaw = Mth.wrapDegrees(targetYaw - curYaw);
                float dPitch = targetPitch - curPitch;
                float nextYaw = curYaw + Mth.clamp(dYaw * 0.22f, -8.5f, 8.5f);
                float nextPitch = Mth.clamp(curPitch + Mth.clamp(dPitch * 0.18f, -4.5f, 4.5f), -65f, 65f);
                player.setYRot(nextYaw);
                player.setXRot(nextPitch);
                curYaw = nextYaw;
                curPitch = nextPitch;
            }
        }
        lastManualYaw = curYaw;
        lastManualPitch = curPitch;
    }

    /** 供 AscarisCameraMixin 按渲染帧 partialTick 精确锁定第一人称相机坐标（高帧率 100% 零抖动）。 */
    @Nullable
    public static Vec3 computeSmoothCameraPos(Entity visitor, float partialTick) {
        if (!isLocalVisitor(visitor) || localVisitor == null) return null;
        Entity host = localVisitor.level().getEntity(localVisitor.hostId());
        if (host == null || !host.isAlive()) return null;

        Vec3 hostPos = host.getPosition(partialTick);
        float hostYaw = Mth.rotLerp(partialTick, host.yRotO, host.getYRot());
        float p = localVisitor.progress(partialTick);
        var point = BodyEntrySequenceController.computeTrajectory(
                hostPos, host.getEyeHeight(), hostYaw,
                localVisitor.seated(), host.isPassenger(), localVisitor.startPos(), localVisitor.mode(), p);
        return point.pos().add(0, 1.62 * point.scale(), 0);
    }

    public static AnimState stateFor(AvatarRenderState avatar) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return null;
        return stateForId(mc.level, avatar.id);
    }

    public static AnimState stateFor(Entity entity) {
        if (entity == null || !(entity.level() instanceof ClientLevel cl)) return null;
        return stateForId(cl, entity.getId());
    }

    private static AnimState stateForId(ClientLevel level, int id) {
        AnimState s = ACTIVE.get(id);
        if (s == null) return null;
        if (s.level() != level || s.expired()) {
            ACTIVE.remove(id);
            return null;
        }
        return s;
    }

    /** 第三人称 / 他人视角：驱动宿主双臂与头部动作（举高捧起 → 下放对准 → 交界 3 次轻按推进 → 扶腹）。 */
    public static void applyHumanoidPose(HumanoidModel<?> model, AnimState state, float partialTick) {
        float p = state.progress(partialTick);
        float blend = Mth.clamp(p / 0.08f, 0f, 1f) * Mth.clamp((1f - p) / 0.08f, 0f, 1f);
        if (blend <= 0.001f) return;

        float armX;
        float armYInward;
        float armZSpread;
        float headPitch;

        if (state.mode() == 1) {
            // 被抓进去：四段手部演出
            if (p < 0.22f) {
                // 阶段 1：伸手抓起并举到胸前/眼前半空中！
                float t = smooth(p / 0.22f);
                armX = Mth.lerp(t, -0.45f, state.seated() ? -1.58f : -1.68f);
                armYInward = Mth.lerp(t, 0.12f, 0.36f);
                armZSpread = Mth.lerp(t, 0.15f, -0.06f);
                headPitch = Mth.lerp(t, 0.05f, -0.05f);
            } else if (p < 0.43f) {
                // 阶段 2：捧着小人从半空缓缓下放对准入口，头也温柔低下来看
                float t = smooth((p - 0.22f) / 0.21f);
                armX = Mth.lerp(t, state.seated() ? -1.58f : -1.68f, state.seated() ? -0.78f : -0.84f);
                armYInward = Mth.lerp(t, 0.36f, 0.44f);
                armZSpread = -0.04f;
                headPitch = Mth.lerp(t, -0.05f, 0.44f);
            } else if (p < 0.85f) {
                // 阶段 3：交界处缓慢往里塞（带 3 次细腻按压推进律动！）
                float t = (p - 0.43f) / 0.42f;
                float nudge = (float) Math.sin(t * Math.PI * 6.0) * 0.14f;
                float basePress = Mth.lerp(smooth(t), state.seated() ? -0.78f : -0.84f, -0.58f);
                armX = basePress - Math.max(0f, nudge) * 0.85f;
                armYInward = 0.44f + Math.max(0f, nudge) * 0.35f;
                armZSpread = -0.05f - Math.max(0f, nudge) * 0.12f;
                headPitch = 0.46f + (float) Math.sin(t * Math.PI * 3.0) * 0.07f;
            } else {
                // 阶段 4：完全没入，双手轻柔贴在小腹前护着
                float t = smooth((p - 0.85f) / 0.15f);
                armX = Mth.lerp(t, -0.60f, -0.52f);
                armYInward = Mth.lerp(t, 0.46f, 0.50f);
                armZSpread = -0.06f;
                headPitch = Mth.lerp(t, 0.46f, 0.32f);
            }
        } else {
            // 主动钻入：宿主微微低头、双臂温柔下垂微拢轻扶
            float t = smooth(p);
            float pulse = (float) Math.sin(p * Math.PI * 6.0) * 0.07f;
            armX = -0.66f + pulse;
            armYInward = Mth.lerp(t, 0.22f, 0.42f);
            armZSpread = -0.03f;
            headPitch = 0.38f + pulse * 0.5f;
        }

        model.rightArm.xRot = Mth.lerp(blend, model.rightArm.xRot, armX);
        model.leftArm.xRot = Mth.lerp(blend, model.leftArm.xRot, armX);
        model.rightArm.yRot = Mth.lerp(blend, model.rightArm.yRot, -armYInward);
        model.leftArm.yRot = Mth.lerp(blend, model.leftArm.yRot, armYInward);
        model.rightArm.zRot = Mth.lerp(blend, model.rightArm.zRot, armZSpread);
        model.leftArm.zRot = Mth.lerp(blend, model.leftArm.zRot, -armZSpread);
        model.head.xRot = Mth.lerp(blend, model.head.xRot, headPitch);
    }

    /** 第一人称视角：让宿主本人也能直观看到自己的手举高捧起 → 缓缓下压 → 3 次轻柔往里塞！ */
    public static void applyFirstPersonHands(PoseStack poses, AnimState state, float partialTick) {
        float p = state.progress(partialTick);
        float blend = Mth.clamp(p / 0.08f, 0f, 1f) * Mth.clamp((1f - p) / 0.08f, 0f, 1f);
        if (blend <= 0.001f) return;

        float liftY;
        float pushZ;
        float tiltX;
        if (state.mode() == 1) {
            if (p < 0.22f) {
                float t = smooth(p / 0.22f);
                liftY = Mth.lerp(t, 0f, 0.22f);
                pushZ = Mth.lerp(t, 0f, -0.14f);
                tiltX = Mth.lerp(t, 0f, 16f);
            } else if (p < 0.43f) {
                float t = smooth((p - 0.22f) / 0.21f);
                liftY = Mth.lerp(t, 0.22f, -0.14f);
                pushZ = Mth.lerp(t, -0.14f, -0.06f);
                tiltX = Mth.lerp(t, 16f, -14f);
            } else if (p < 0.85f) {
                float t = (p - 0.43f) / 0.42f;
                float nudge = Math.max(0f, (float) Math.sin(t * Math.PI * 6.0));
                liftY = -0.14f - nudge * 0.07f;
                pushZ = -0.06f - nudge * 0.09f;
                tiltX = -14f - nudge * 10f;
            } else {
                float t = smooth((p - 0.85f) / 0.15f);
                liftY = Mth.lerp(t, -0.16f, -0.06f);
                pushZ = Mth.lerp(t, -0.06f, 0f);
                tiltX = Mth.lerp(t, -14f, -4f);
            }
        } else {
            float nudge = (float) Math.sin(p * Math.PI * 6.0) * 0.03f;
            liftY = -0.08f + nudge;
            pushZ = -0.04f;
            tiltX = -8f;
        }

        poses.translate(0.0, liftY * blend, pushZ * blend);
        poses.mulPose(Axis.XP.rotationDegrees(tiltX * blend));
    }

    private static float smooth(float t) {
        t = Mth.clamp(t, 0f, 1f);
        return t * t * (3f - 2f * t);
    }
}
