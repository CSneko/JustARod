package org.cneko.justarod.effect;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import org.cneko.justarod.entity.Pregnant;

public class LilyPheromoneEffect extends MobEffect {
    public LilyPheromoneEffect() {
        super(MobEffectCategory.BENEFICIAL, 0xFFC0CB);
    }

    // 决定效果多久执行一次
    // 设定为每 40 tick (2秒) 触发一次核心逻辑，避免每 tick 运算消耗性能
    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        return duration % 40 == 0;
    }

    // 每次触发时执行的具体逻辑
    @Override
    public boolean applyEffectTick(ServerLevel world, LivingEntity entity, int amplifier) {
        super.applyEffectTick(world, entity, amplifier);

        // 仅在服务端处理数值和粒子
        if (entity.level().isClientSide()) return true;

        // 1. 基础治愈：微量回血 (百合的治愈之力)
        if (entity.getHealth() < entity.getMaxHealth()) {
            entity.heal(1.0f + (float) amplifier); // 每次回半颗心
        }

        // 2. 视觉表现：散发阵阵花香
        // 樱花花瓣 (CHERRY_LEAVES) 非常适合百合氛围
        if (entity.level() instanceof ServerLevel serverWorld) {
            serverWorld.sendParticles(
                    ParticleTypes.CHERRY_LEAVES,
                    entity.getX(), entity.getY() + 1.0, entity.getZ(),
                    2, 0.4, 0.5, 0.4, 0.05
            );
        }

        // 3. 核心生理系统联动：驱散病痛
        if (entity instanceof Pregnant pregnant) {

            // (1) 驱散宫寒 (UterineCold)
            // 每次触发减少 100 tick 的寒气积累 (两人抱在一起取暖)
            int currentCold = pregnant.getUterineCold();
            if (currentCold > 0) {
                pregnant.setUterineCold(Math.max(0, currentCold - 100 * (amplifier + 1)));
            }

            // (2) 缓解痛经 (MenstruationComfort)
            // 极大补充月经舒适度。因为每 2 秒触发一次，这里补充 600 tick (30秒) 的舒适度
            // 这样只要身上有这个 Buff，舒适度就会永远处于溢出状态，从而完全免疫痛经扣血
            pregnant.setMenstruationComfort(pregnant.getMenstruationComfort() + 600);

            // (3) 舒缓紧张与焦虑
            // 稍微减缓憋尿/憋屎带来的急迫感（精神放松），每次扣减 20 tick 进度
            if (pregnant.getUrination() > 0) {
                pregnant.setUrination(Math.max(0, pregnant.getUrination() - 20));
            }
            if (pregnant.getExcretion() > 0) {
                pregnant.setExcretion(Math.max(0, pregnant.getExcretion() - 20));
            }
        }
        return true;
    }
}
