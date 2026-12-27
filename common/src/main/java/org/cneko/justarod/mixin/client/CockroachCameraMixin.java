package org.cneko.justarod.mixin.client;

import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import org.cneko.justarod.client.roach.CockroachClientState;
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
