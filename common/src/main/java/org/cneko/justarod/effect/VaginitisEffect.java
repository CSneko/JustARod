package org.cneko.justarod.effect;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;

public class VaginitisEffect extends MobEffect {
    public VaginitisEffect() {
        super(MobEffectCategory.HARMFUL, 0xD3D3D3);
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        return true;
    }

    @Override
    public boolean applyEffectTick(ServerLevel world, LivingEntity entity, int amplifier) {
        // 1/200的概率缓慢
        if (entity != null && entity.getRandom().nextInt(200) == 0) {
            entity.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 200, 0));
        }
        return super.applyEffectTick(world, entity, amplifier);
    }
}
