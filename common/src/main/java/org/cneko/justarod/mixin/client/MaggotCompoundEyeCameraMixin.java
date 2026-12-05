package org.cneko.justarod.mixin.client;

import net.minecraft.client.Camera;
import org.cneko.justarod.client.maggot.MaggotCompoundEyeRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 蛆娘「真实 360° 昆虫复眼」相机覆写：
 * 在离屏捕获左/右/后视角以及 360° 全景主视野时，精确调整相机偏航角、水平地平线与 90° 水平视场角，
 * 让原版视锥剔除（prepareCullFrustum）与投影矩阵（setupPerspective）自动完全匹配！
 */
@Mixin(Camera.class)
public abstract class MaggotCompoundEyeCameraMixin {

    @Shadow
    private float xRot;

    @Shadow
    private float yRot;

    @Shadow
    protected abstract void setRotation(float yRot, float xRot);

    @Inject(method = "alignWithEntity", at = @At("TAIL"))
    private void justarod$maggotCompoundCameraAngle(float partialTick, CallbackInfo ci) {
        if (MaggotCompoundEyeRenderer.isCameraOverrideActive()) {
            float targetYaw = this.yRot + MaggotCompoundEyeRenderer.yawOffset();
            float targetPitch = MaggotCompoundEyeRenderer.resolvePitch(this.xRot);
            this.setRotation(targetYaw, targetPitch);
        }
    }

    @Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
    private void justarod$maggotCompoundFov(float partialTick, CallbackInfoReturnable<Float> cir) {
        if (MaggotCompoundEyeRenderer.isFovOverrideActive()) {
            cir.setReturnValue(MaggotCompoundEyeRenderer.resolveFov(cir.getReturnValue()));
        }
    }
}
