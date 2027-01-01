package org.cneko.justarod.effect;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;

/**
 * 注入式末地烛喷入水/牛奶后的「喷... 喷进来了...」。
 * 水和牛奶共用这一个效果，减速由注入时一并施加；
 * 这里只负责图标、持续时间和屁股上的水花。
 */
public class InjectedFluidEffect extends MobEffect {
    public InjectedFluidEffect() {
        super(MobEffectCategory.HARMFUL, 0x9FD8FF);
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        return duration % 2 == 0;
    }

    @Override
    public boolean applyEffectTick(ServerLevel world, LivingEntity entity, int amplifier) {
        double yaw = Math.toRadians(entity.getYRot());
        // 屁股：脚上方约 0.55 格、朝向的反方向稍微偏后
        double x = entity.getX() + Math.sin(yaw) * 0.18;
        double y = entity.getY() + 0.55;
        double z = entity.getZ() - Math.cos(yaw) * 0.18;
        world.sendParticles(ParticleTypes.SPLASH, x, y, z, 2, 0.08, 0.04, 0.08, 0.0);
        return true;
    }
}
