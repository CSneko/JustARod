package org.cneko.justarod.effect;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.cneko.justarod.JRUtil;

public class SmearyEffect extends MobEffect {
    public SmearyEffect() {
        super(
                MobEffectCategory.HARMFUL, // 类型为有害
                0xD9D95B // 颜色：淡黄/浑浊色，符合“弄脏/尿液”的感觉
        );
        this.addAttributeModifier(
                Attributes.MOVEMENT_SPEED,
                JRUtil.rodId("smeary"),
                -0.15, // 速度减少 15% (0级时)，随等级提升
                AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL
        );
    }

    // 允许每 tick 运行逻辑 (为了粒子效果和清洗检测)
    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        return true;
    }

    @Override
    public boolean applyEffectTick(ServerLevel world, LivingEntity entity, int amplifier) {
        RandomSource random = entity.getRandom();

        // 1. 粒子效果逻辑
        // 生成类似海绵吸水后的滴水效果，或者湿身的效果
        // 频率：约每 2-3 tick 生成一次，看起来像是在不断滴落
        if (world.isClientSide()) {
            if (random.nextInt(3) == 0) {
                float width = entity.getBbWidth();
                float height = entity.getBbHeight();

                // 随机在实体的碰撞箱范围内生成粒子
                double x = entity.getX() + (random.nextDouble() - 0.5) * width;
                // 高度随机，模拟从身上流下
                double y = entity.getY() + random.nextDouble() * height * 0.8 + 0.2;
                double z = entity.getZ() + (random.nextDouble() - 0.5) * width;

                world.addParticle(
                        ParticleTypes.DRIPPING_WATER, // 滴水粒子
                        x, y, z,
                        0.0, 0.0, 0.0 // 速度
                );
            }

            // 如果移动速度较快，偶尔生成溅射粒子
            if (entity.getDeltaMovement().lengthSqr() > 0.01 && random.nextInt(10) == 0) {
                world.addParticle(
                        ParticleTypes.SPLASH,
                        entity.getX(), entity.getY(), entity.getZ(),
                        0.0, 0.1, 0.0
                );
            }
        }

        // 2. 清洗机制 (补全逻辑)
        // 如果实体在水中（isTouchingWater）或者在雨中（isWet），效果应该更快消失
        if (!world.isClientSide()) {
            // 如果完全浸泡在水中（洗澡）
            if (entity.isUnderWater()) {
                if (random.nextInt(40) == 0) { // 约每2秒判定一次
                    entity.removeEffect(BuiltInRegistries.MOB_EFFECT.wrapAsHolder(this));
                }
            }
        }

        return super.applyEffectTick(world, entity, amplifier);
    }
}
