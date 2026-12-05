package org.cneko.justarod.mixin.client;

import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.zombie.Zombie;
import org.cneko.justarod.client.maggot.ZombieErosionAccess;
import org.cneko.justarod.maggot.MaggotEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/**
 * 提取正在被蛆娘啃食的僵尸侵蚀程度，并随血肉被啃净逐渐呈现惨白失血腐朽色调。
 */
@Mixin(LivingEntityRenderer.class)
public abstract class ZombieErosionRenderMixin {

    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V", at = @At("TAIL"))
    private void justarod$extractZombieErosion(LivingEntity entity, LivingEntityRenderState state, float partialTick, CallbackInfo ci) {
        if (!(state instanceof ZombieErosionAccess access)) return;
        if (!(entity instanceof Zombie zombie)) {
            access.justarod$setErosion(0.0f);
            access.justarod$setMaggotCount(0);
            return;
        }
        List<MaggotEntity> maggots = zombie.level().getEntitiesOfClass(MaggotEntity.class,
                zombie.getBoundingBox().inflate(3.5),
                m -> m.isAlive() && m.isClinging() && m.getClingHostId() == zombie.getId());
        if (maggots.isEmpty()) {
            access.justarod$setErosion(0.0f);
            access.justarod$setMaggotCount(0);
            return;
        }
        float missingRatio = 1.0f - (zombie.getHealth() / Math.max(1.0f, zombie.getMaxHealth()));
        float erosion = Mth.clamp(Math.max(0.12f, missingRatio), 0.12f, 0.98f);
        access.justarod$setErosion(erosion);
        access.justarod$setMaggotCount(maggots.size());
    }

    @Inject(method = "getModelTint(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;)I", at = @At("RETURN"), cancellable = true)
    private void justarod$applyErosionTint(LivingEntityRenderState state, CallbackInfoReturnable<Integer> cir) {
        if (!(state instanceof ZombieErosionAccess access)) return;
        float erosion = access.justarod$getErosion();
        if (erosion <= 0.0f) return;

        // 随侵蚀加深由正常绿皮渐变为失血枯骨灰（255,255,255 -> 196,198,176 -> 165,156,148）
        int base = cir.getReturnValueI();
        int r = (int) Mth.lerp(erosion, 255.0f, 168.0f);
        int g = (int) Mth.lerp(erosion, 255.0f, 160.0f);
        int b = (int) Mth.lerp(erosion, 255.0f, 152.0f);
        cir.setReturnValue(ARGB.multiply(base, ARGB.color(255, r, g, b)));
    }
}
