package org.cneko.justarod.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import org.cneko.justarod.client.event.OrgasmClientEffect;
import org.cneko.justarod.client.maggot.MaggotCompoundEyeRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 高潮期间的帧率无关屏幕/镜头震动：
 * 在 GameRenderer#bobHurt 入口非取消叠加多频平移与旋转微颤，
 * 不篡改玩家真实 yaw/pitch 或移动输入，避免视角被拉偏或影响操作手感。
 */
@Mixin(GameRenderer.class)
public abstract class OrgasmShakeMixin {

    @Inject(method = "bobHurt", at = @At("HEAD"))
    private void justarod$orgasmScreenShake(CameraRenderState state, PoseStack poseStack, CallbackInfo ci) {
        if (MaggotCompoundEyeRenderer.isCapturingAux()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || !state.entityRenderState.isPlayer) {
            return;
        }
        // Respect the vanilla accessibility slider for damage camera motion.
        float damageTilt = mc.options.damageTiltStrength().get().floatValue();
        if (damageTilt <= 0.0f) {
            return;
        }
        float partialTick = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        float weight = OrgasmClientEffect.intensity(partialTick);
        if (weight <= 0.004f) {
            return;
        }

        float time = OrgasmClientEffect.renderTime(player, partialTick);
        float strength = weight * Math.min(OrgasmClientEffect.ampScale(), 1.6f) * damageTilt;

        float tx = (Mth.sin(time * 47.0f) * 0.65f + Mth.cos(time * 73.0f) * 0.35f) * 0.032f * strength;
        float ty = (Mth.cos(time * 53.0f) * 0.65f + Mth.sin(time * 81.0f) * 0.35f) * 0.028f * strength;
        float rollDeg = (Mth.sin(time * 38.0f) * 0.6f + Mth.sin(time * 67.0f) * 0.4f) * 2.2f * strength;
        float pitchDeg = (Mth.cos(time * 43.0f) * 0.6f + Mth.sin(time * 71.0f) * 0.4f) * 1.4f * strength;
        float yawDeg = (Mth.sin(time * 41.0f) * 0.6f + Mth.cos(time * 61.0f) * 0.4f) * 1.1f * strength;

        poseStack.translate(tx, ty, 0.0f);
        poseStack.mulPose(Axis.ZP.rotationDegrees(rollDeg));
        poseStack.mulPose(Axis.XP.rotationDegrees(pitchDeg));
        poseStack.mulPose(Axis.YP.rotationDegrees(yawDeg));
    }
}
