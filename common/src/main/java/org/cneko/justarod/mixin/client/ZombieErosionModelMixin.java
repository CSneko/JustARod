package org.cneko.justarod.mixin.client;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.monster.zombie.AbstractZombieModel;
import net.minecraft.client.renderer.entity.state.ZombieRenderState;
import net.minecraft.util.Mth;
import org.cneko.justarod.client.maggot.ZombieErosionAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 僵尸被蛆娘群啃食时的肉眼可见渐进侵蚀：表皮剥落、肢体萎缩成骨、左臂/右臂/单腿逐段消失、身躯佝偻塌陷。
 */
@Mixin(AbstractZombieModel.class)
public abstract class ZombieErosionModelMixin {

    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/ZombieRenderState;)V", at = @At("TAIL"))
    private void justarod$erodeZombieLimbs(ZombieRenderState state, CallbackInfo ci) {
        HumanoidModel<?> model = (HumanoidModel<?>) (Object) this;
        // ModelPart.resetPose() 不会重置 skipDraw，每次渲染前必须显式复原
        model.head.skipDraw = false;
        model.hat.skipDraw = false;
        model.body.skipDraw = false;
        model.leftArm.skipDraw = false;
        model.rightArm.skipDraw = false;
        model.leftLeg.skipDraw = false;
        model.rightLeg.skipDraw = false;

        if (!(state instanceof ZombieErosionAccess access)) return;
        float erosion = access.justarod$getErosion();
        if (erosion <= 0.0f) return;

        float jitter = Mth.sin(state.ageInTicks * 1.35f) * 0.10f * erosion;

        // 1. 躯干横向肉量一圈圈瘪下去并痛苦佝偻
        model.body.xScale = Mth.lerp(erosion, 1.0f, 0.34f);
        model.body.zScale = Mth.lerp(erosion, 1.0f, 0.40f);
        model.body.xRot += 0.28f * erosion;

        // 2. 表皮/头皮外层率先被撕掉
        if (erosion >= 0.15f) {
            model.hat.skipDraw = true;
        }

        // 3. 左臂先萎缩成细骨 -> 中度侵蚀直接啃掉
        if (erosion >= 0.45f) {
            model.leftArm.skipDraw = true;
        } else if (erosion >= 0.20f) {
            float armThin = Mth.lerp((erosion - 0.20f) / 0.25f, 0.92f, 0.28f);
            model.leftArm.xScale = armThin;
            model.leftArm.zScale = armThin;
            model.leftArm.zRot -= 0.22f + jitter;
        }

        // 4. 头部缩瘪、歪斜剧烈抽搐
        if (erosion >= 0.50f) {
            float headP = (erosion - 0.50f) / 0.50f;
            model.head.xScale = Mth.lerp(headP, 1.0f, 0.56f);
            model.head.zScale = Mth.lerp(headP, 1.0f, 0.56f);
            model.head.yScale = Mth.lerp(headP, 1.0f, 0.68f);
            model.head.zRot += 0.36f * erosion + jitter;
            model.head.xRot += 0.18f * erosion;
        }

        // 5. 右臂萎缩 -> 高度侵蚀彻底消失
        if (erosion >= 0.68f) {
            model.rightArm.skipDraw = true;
        } else {
            float rArmThin = Mth.lerp(erosion / 0.68f, 1.0f, 0.32f);
            model.rightArm.xScale = rArmThin;
            model.rightArm.zScale = rArmThin;
            model.rightArm.zRot += 0.18f * erosion - jitter;
        }

        // 6. 双腿干瘪 -> 濒死时左腿啃没，只剩竹竿右腿苦苦支撑
        if (erosion >= 0.82f) {
            model.leftLeg.skipDraw = true;
            model.rightLeg.xScale = 0.34f;
            model.rightLeg.zScale = 0.34f;
        } else {
            float legThin = Mth.lerp(erosion / 0.82f, 1.0f, 0.38f);
            model.leftLeg.xScale = legThin;
            model.leftLeg.zScale = legThin;
            model.rightLeg.xScale = legThin;
            model.rightLeg.zScale = legThin;
        }

        // 7. 血肉消融导致整体微微下沉塌陷
        float sink = erosion * 2.2f;
        model.head.y += sink;
        model.body.y += sink * 0.7f;
        model.rightArm.y += sink * 0.7f;
        model.leftArm.y += sink * 0.7f;
    }
}
