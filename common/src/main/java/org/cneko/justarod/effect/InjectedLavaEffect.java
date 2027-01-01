package org.cneko.justarod.effect;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;

/**
 * 岩浆：「好烫...」，和原来「点燃」的效果一致，只是换成了图标。
 * 每 tick 把火焰补满，让原版按 20 tick 一次结算烧伤；跳进水里立刻熄火并移除。
 */
public class InjectedLavaEffect extends MobEffect {
    /** 维持燃烧所需的火焰 tick（原版每 20 tick 结算一次伤害）。 */
    public static final int BURN_TICKS = 20;

    public InjectedLavaEffect() {
        super(MobEffectCategory.HARMFUL, 0xFF4A00);
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        return true;
    }

    @Override
    public void onEffectAdded(LivingEntity entity, int amplifier) {
        super.onEffectAdded(entity, amplifier);
        entity.setRemainingFireTicks(Math.max(entity.getRemainingFireTicks(), BURN_TICKS));
    }

    @Override
    public boolean applyEffectTick(ServerLevel world, LivingEntity entity, int amplifier) {
        if (entity.isInWater()) {
            entity.setRemainingFireTicks(0);
            entity.removeEffect(BuiltInRegistries.MOB_EFFECT.wrapAsHolder(this));
            return false;
        }
        entity.setRemainingFireTicks(Math.max(entity.getRemainingFireTicks(), BURN_TICKS));
        return true;
    }
}
