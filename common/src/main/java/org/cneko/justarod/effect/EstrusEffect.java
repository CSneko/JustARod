package org.cneko.justarod.effect;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import org.cneko.justarod.entity.Sexual;
import org.cneko.toneko.common.mod.api.EntityPoseManager;
import org.cneko.toneko.common.mod.effects.ExcitingEffect;

/*
其实人类没啥发情期，感觉到的发情也就是想要涩涩而已
 */
public class EstrusEffect extends MobEffect {
    public EstrusEffect() {
        super(MobEffectCategory.BENEFICIAL, 0xffb6c1);
        this.addAttributeModifier(
                Attributes.MOVEMENT_SPEED,
                ExcitingEffect.LOCATION,
                0.3,
                AttributeModifier.Operation.ADD_MULTIPLIED_BASE
        );
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        return true;
    }

    @Override
    public boolean applyEffectTick(ServerLevel world, LivingEntity entity, int amplifier) {
        RandomSource random = world.getRandom();
        // 添加爱心效果
        world.addParticle(
                ParticleTypes.HEART,
                entity.getX() + random.nextInt(2) - 1,
                entity.getY() + random.nextInt(2) + 2,
                entity.getZ() + random.nextInt(2) - 1,
                0.0,
                2.0,
                0.0
        );

        if (entity instanceof Sexual sexual) {
            // 1/10的概率增加性欲
            if (entity.getRandom().nextInt(10) == 0) {
                sexual.increaseSexualDesire(1);
            }
        } else {
            // 让实体趴下
            EntityPoseManager.setPose(entity, Pose.SWIMMING);

            // 随机移动位置（同样只由服务端挪，不然客户端挪的和服务端同步的打架，看起来像橡皮筋）
            if (!world.isClientSide()) {
                int x = random.nextInt(10) - 5;
                int z = random.nextInt(10) - 5;
                entity.move(MoverType.SHULKER_BOX, new Vec3(x * 0.03, 0.01, z * 0.03));
            }
        }

        return super.applyEffectTick(world, entity, amplifier);
    }
}
