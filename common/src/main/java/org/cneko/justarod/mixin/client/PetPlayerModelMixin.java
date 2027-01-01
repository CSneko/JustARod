package org.cneko.justarod.mixin.client;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.util.Mth;
import org.cneko.justarod.client.pet.PetClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HumanoidModel.class)
public abstract class PetPlayerModelMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V", at = @At("TAIL"))
    private void justarod$petPose(HumanoidRenderState state, CallbackInfo ci) {
        if (state instanceof AvatarRenderState avatar) {
            if (org.cneko.justarod.client.roach.CockroachClientState.isLapPillow(avatar.id)) {
                HumanoidModel<?> model = (HumanoidModel<?>) (Object) this;
                // 放松惬意的仰卧睡姿：微微歪头、双手轻放胸腹、双腿自然微曲
                model.head.xRot = 0.0f;
                model.head.yRot = 0.0f;
                model.head.zRot = 0.10f;
                model.leftLeg.xRot = 0.28f;
                model.rightLeg.xRot = 0.14f;
                model.leftLeg.zRot = -0.08f;
                model.rightLeg.zRot = 0.08f;
                model.leftArm.xRot = -0.35f;
                model.rightArm.xRot = -0.28f;
                model.leftArm.zRot = 0.24f;
                model.rightArm.zRot = -0.22f;
                return;
            }
            var host = org.cneko.justarod.client.roach.CockroachClientState.cookieLapHostState(avatar.id);
            if (host != null) {
                HumanoidModel<?> model = (HumanoidModel<?>) (Object) this;
                // 坐姿膝枕宿主：双腿前伸盘坐承托曲奇，右手轻柔抚摸曲奇头顶，温柔低头凝视
                model.rightLeg.xRot = -1.42f;
                model.leftLeg.xRot = -1.42f;
                model.rightLeg.yRot = 0.16f;
                model.leftLeg.yRot = -0.16f;
                model.rightLeg.zRot = 0.05f;
                model.leftLeg.zRot = -0.05f;
                float stroke = Mth.sin(avatar.ageInTicks * (host.petting() ? 0.36f : 0.16f))
                        * (host.petting() ? 0.14f : 0.06f);
                model.rightArm.xRot = -0.78f + stroke;
                model.rightArm.yRot = -0.22f;
                model.rightArm.zRot = -0.08f;
                model.leftArm.xRot = -0.35f;
                model.leftArm.zRot = 0.18f;
                model.head.xRot = 0.42f;
                return;
            }
            PetClient.pose((HumanoidModel<?>) (Object) this, avatar);
        }
    }
}
