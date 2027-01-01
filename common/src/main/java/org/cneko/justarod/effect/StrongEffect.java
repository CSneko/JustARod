package org.cneko.justarod.effect;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import org.cneko.justarod.entity.Powerable;

public class StrongEffect extends MobEffect {
    public StrongEffect() {
        super(MobEffectCategory.BENEFICIAL, 0xffb6c1);
    }

    // 每tick都会调用一次，直到返回false
    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        return true;
    }

    // 这个方法在应用药水效果时的每个tick会被调用。
    @Override
    public boolean applyEffectTick(ServerLevel world, LivingEntity entity, int amplifier) {
        // 如果有虚弱的效果，则取消该效果。
        if (entity.hasEffect(MobEffects.WEAKNESS)) {
            entity.removeEffect(MobEffects.WEAKNESS);
        }
        // 增加体力
        if (entity instanceof Powerable powerable) {
            powerable.setPower(powerable.getPower() + 0.03 * (amplifier + 1));
        }
        return super.applyEffectTick(world, entity, amplifier);
    }
}
