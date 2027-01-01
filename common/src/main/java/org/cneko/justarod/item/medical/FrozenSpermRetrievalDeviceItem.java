package org.cneko.justarod.item.medical;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.Level;

public class FrozenSpermRetrievalDeviceItem extends SpermRetrievalDeviceItem {

    public FrozenSpermRetrievalDeviceItem(Properties properties) {
        super(36000, properties);
    }

    // 食用时间加倍
    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) {
        return 64;
    }

    // 食用逻辑（使用方效果）
    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level world, LivingEntity user) {
        ItemStack result = super.finishUsingItem(stack, world, user);

        if (world instanceof ServerLevel serverLevel) {
            applyFrozenEffectWithParticles(user, serverLevel);
        }

        return result;
    }

    // 注入/采集精液时被使用方的冰冻效果
    @Override
    public void applyEffect(Player user, LivingEntity target, ItemStack stack, InteractionHand hand) {
        super.applyEffect(user, target, stack, hand);

        // 给使用方和被使用方添加冰冻效果及雪粒子
        if (user.level() instanceof ServerLevel userLevel) {
            applyFrozenEffectWithParticles(user, userLevel);
        }
        if (target.level() instanceof ServerLevel targetLevel) {
            applyFrozenEffectWithParticles(target, targetLevel);
        }
    }

    private void applyFrozenEffectWithParticles(LivingEntity entity, ServerLevel world) {
        // 添加冰冻状态
        MobEffectInstance iceEffect = new MobEffectInstance(MobEffects.SLOWNESS, 20 * 10, 1);
        MobEffectInstance frostEffect = new MobEffectInstance(MobEffects.MINING_FATIGUE, 20 * 10, 0);
        entity.addEffect(iceEffect);
        entity.addEffect(frostEffect);

        // 持续生成雪粒子（模拟雪地环绕）
        for (int i = 0; i < 5; i++) { // 重复5次，每次稍有随机偏移
            world.sendParticles(
                    ParticleTypes.SNOWFLAKE,
                    entity.getX(), entity.getY() + 0.5, entity.getZ(),
                    10, // 每次生成10个粒子
                    0.5, 0.5, 0.5, // x, y, z 偏移量
                    0.1 // 粒子速度
            );
        }
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return ItemUseAnimation.DRINK;
    }
}
