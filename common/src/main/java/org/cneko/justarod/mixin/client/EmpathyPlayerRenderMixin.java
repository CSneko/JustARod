package org.cneko.justarod.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import org.cneko.justarod.client.renderer.empathy.EmpathyAnimation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityRenderDispatcher.class)
public abstract class EmpathyPlayerRenderMixin {
    @Inject(method = "submit", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/renderer/entity/EntityRenderer;submit(Lnet/minecraft/client/renderer/entity/state/EntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V"))
    private void justarod$beginReaction(EntityRenderState state, CameraRenderState camera, double x, double y,
                                       double z, PoseStack poses, SubmitNodeCollector collector, CallbackInfo ci) {
        // Always balance pushes, including when the reaction expires at a frame boundary.
        poses.pushPose();
        if (state instanceof AvatarRenderState avatar) {
            var lp = org.cneko.justarod.client.roach.CockroachClientState.lapPillowState(avatar.id);
            if (lp != null) {
                // 平躺仰卧在绯缎双腿正上方，按实时体型缩放动态计算倾斜角度，头部居中稳稳枕于膝面
                float s = lp.ribbonScale();
                double headY = 0.25 * s + 0.24;
                double feetY = 0.14;
                double cosT = Mth.clamp((headY - feetY) / 1.42, 0.05, 0.55);
                double thetaRad = Math.acos(cosT);
                double zOff = 1.42 * Math.sin(thetaRad);
                poses.mulPose(Axis.YP.rotationDegrees(90.0f - lp.ribbonYaw()));
                poses.translate(0.0, feetY, zOff);
                poses.mulPose(Axis.XP.rotationDegrees((float) -Math.toDegrees(thetaRad)));
            } else if (org.cneko.justarod.client.roach.CockroachClientState.isCookieLapHost(avatar.id)) {
                poses.translate(0.0, -0.55, 0.0);
            } else {
                if (org.cneko.justarod.client.pet.PetClient.sitting(avatar.id) && !avatar.isPassenger)
                    poses.translate(0, -0.55, 0);
                var reaction = EmpathyAnimation.reaction(avatar);
                if (reaction != null) EmpathyAnimation.transform(poses, reaction, EmpathyAnimation.partialTick());
            }
        }
    }

    @Inject(method = "submit", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/renderer/entity/EntityRenderer;submit(Lnet/minecraft/client/renderer/entity/state/EntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V", shift = At.Shift.AFTER))
    private void justarod$endReaction(EntityRenderState state, CameraRenderState camera, double x, double y,
                                     double z, PoseStack poses, SubmitNodeCollector collector, CallbackInfo ci) {
        poses.popPose();
    }
}
