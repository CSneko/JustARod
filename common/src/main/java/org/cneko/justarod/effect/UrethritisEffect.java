package org.cneko.justarod.effect;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import org.cneko.justarod.entity.Pregnant;

public class UrethritisEffect extends MobEffect {
    public UrethritisEffect() {
        super(MobEffectCategory.HARMFUL, 0xff0ead0);
    }

    @Override
    public boolean applyEffectTick(ServerLevel world, LivingEntity entity, int amplifier) {
        if (entity instanceof Pregnant pregnant) {
            if (pregnant.getUrethritis() <= 0) {
                // 清除效果
                entity.removeEffect(JREffects.URETHRITIS_EFFECT);
            }
        }
        return super.applyEffectTick(world, entity, amplifier);
    }
}
