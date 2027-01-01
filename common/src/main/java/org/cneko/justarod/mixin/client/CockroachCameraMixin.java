package org.cneko.justarod.mixin.client;

import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.cneko.justarod.client.roach.CockroachClientState;
import org.cneko.justarod.roach.CockroachEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 绯缎开箱展翅跳脸时的短促第一人称惊吓震屏。
 */
@Mixin(Camera.class)
public abstract class CockroachCameraMixin {

    @Shadow
    protected abstract void setPosition(Vec3 position);

    @Shadow
    protected abstract void setRotation(float yaw, float pitch);

    @Inject(method = "update", at = @At("TAIL"))
    private void justarod$cockroachJumpscareShake(DeltaTracker tracker, CallbackInfo ci) {
        Camera self = (Camera) (Object) this;
        Entity camEntity = self.entity();
        Minecraft mc = Minecraft.getInstance();
        if (camEntity == null || camEntity != mc.player || self.isDetached()) {
            return;
        }
        float pt = self.getCameraEntityPartialTicks(tracker);
        if (camEntity.getVehicle() instanceof CockroachEntity roach && roach.isLapPillowActive()) {
            float s = roach.getVisualScale();
            float ribbonYaw = Mth.rotLerp(pt, roach.yBodyRotO, roach.yBodyRot);
            float yawRad = ribbonYaw * Mth.DEG_TO_RAD;
            double fwdX = -Math.sin(yawRad);
            double fwdZ = Math.cos(yawRad);
            double rx = Mth.lerp(pt, roach.xo, roach.getX());
            double ry = Mth.lerp(pt, roach.yo, roach.getY());
            double rz = Mth.lerp(pt, roach.zo, roach.getZ());
            float breath = Mth.sin((roach.tickCount + pt) * 0.08f);
            setPosition(new Vec3(rx + fwdX * 0.33 * s, ry + (0.25 * s + 0.24) + breath * 0.008, rz + fwdZ * 0.33 * s));
            // 刚躺下时柔和引导视线仰望绯缎脸颊，随后完全把鼠标自由交给玩家
            if (CockroachClientState.isLapIntroActive() && mc.player != null) {
                float targetYaw = ribbonYaw + 180.0f;
                float targetPitch = -66.0f;
                float ny = Mth.rotLerp(0.28f, mc.player.getYRot(), targetYaw);
                float np = Mth.lerp(0.28f, mc.player.getXRot(), targetPitch);
                mc.player.setYRot(ny);
                mc.player.setXRot(np);
                setRotation(ny, Mth.clamp(np + breath * 0.65f, -89.5f, 89.5f));
            } else {
                setRotation(self.yRot(), Mth.clamp(self.xRot() + breath * 0.65f, -89.5f, 89.5f));
            }
            return;
        } else if (camEntity.getVehicle() instanceof CockroachEntity roach && roach.isRestingOnOwnerLap()) {
            float hostYaw = Mth.rotLerp(pt, roach.yBodyRotO, roach.yBodyRot);
            double rx = Mth.lerp(pt, roach.xo, roach.getX());
            double ry = Mth.lerp(pt, roach.yo, roach.getY());
            double rz = Mth.lerp(pt, roach.zo, roach.getZ());
            float breath = Mth.sin((roach.tickCount + pt) * 0.08f);
            setPosition(new Vec3(rx, ry + 1.12 + breath * 0.008, rz));
            if (CockroachClientState.isCookieLapIntroActive() && mc.player != null) {
                float ny = Mth.rotLerp(0.28f, mc.player.getYRot(), hostYaw);
                float np = Mth.rotLerp(0.28f, mc.player.getXRot(), 46.0f);
                mc.player.setYRot(ny);
                mc.player.setXRot(np);
                setRotation(ny, Mth.clamp(np + breath * 0.45f, -89.5f, 89.5f));
            } else {
                setRotation(self.yRot(), Mth.clamp(self.xRot() + breath * 0.45f, -89.5f, 89.5f));
            }
            return;
        }
        // 病娇双翼锁怀 / 心跳脉冲：柔和牵引视角看向她的黑化笑脸（绝不锁死鼠标）+ 极轻心跳微震
        float yPulse = CockroachClientState.yanderePulse(pt);
        boolean yLock = CockroachClientState.isYandereLockActive();
        if ((yLock || yPulse > 0.05f) && mc.level != null && mc.player != null) {
            CockroachEntity focus = null;
            int pulseId = CockroachClientState.yanderePulseEntityId();
            if (pulseId >= 0 && mc.level.getEntity(pulseId) instanceof CockroachEntity r && r.isAlive()) {
                focus = r;
            } else if (yLock) {
                var list = mc.level.getEntitiesOfClass(CockroachEntity.class,
                        mc.player.getBoundingBox().inflate(4.0),
                        r -> r.isAlive() && r.isYandereLocking(mc.player));
                if (!list.isEmpty()) {
                    focus = list.getFirst();
                }
            }
            if (focus != null) {
                Vec3 delta = focus.getEyePosition().subtract(mc.player.getEyePosition());
                double hd = delta.horizontalDistance();
                if (hd > 0.05) {
                    float tYaw = (float) Math.toDegrees(Math.atan2(delta.z, delta.x)) - 90.0f;
                    float tPitch = (float) -Math.toDegrees(Math.atan2(delta.y, hd));
                    float pull = yLock ? (0.24f + 0.10f * yPulse) : (0.12f * yPulse);
                    float ny = Mth.rotLerp(pull, mc.player.getYRot(), tYaw);
                    float np = Mth.lerp(pull, mc.player.getXRot(), tPitch);
                    mc.player.setYRot(ny);
                    mc.player.setXRot(np);
                    float t = camEntity.tickCount + pt;
                    float shake = yLock ? (0.65f + 2.6f * yPulse) : (1.6f * yPulse);
                    setRotation(ny + Mth.sin(t * 2.8f) * shake,
                            Mth.clamp(np + Mth.cos(t * 3.2f) * shake * 0.75f, -89.5f, 89.5f));
                }
            }
        }
        float intensity = CockroachClientState.jumpscareIntensity(pt);
        if (intensity <= 0.01f) {
            return;
        }
        float t = camEntity.tickCount + pt;
        float amp = intensity * intensity * 3.8f;
        float yawOff = Mth.sin(t * 2.9f) * amp;
        float pitchOff = Mth.cos(t * 3.5f) * amp * 0.78f;
        setRotation(self.yRot() + yawOff, Mth.clamp(self.xRot() + pitchOff, -89.5f, 89.5f));
    }
}
