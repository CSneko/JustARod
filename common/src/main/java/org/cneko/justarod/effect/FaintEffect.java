package org.cneko.justarod.effect;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.cneko.toneko.common.mod.api.EntityPoseManager;
import org.cneko.toneko.common.mod.effects.ExcitingEffect;

// 虽然但是，晕乎乎的还是不舒服对吧
public class FaintEffect extends MobEffect {
    public FaintEffect() {
        super(MobEffectCategory.BENEFICIAL, 0x3c3c3c);
        this.addAttributeModifier(
                Attributes.MOVEMENT_SPEED,
                ExcitingEffect.LOCATION,
                -2.0,
                AttributeModifier.Operation.ADD_MULTIPLIED_BASE
        );
        this.addAttributeModifier(
                Attributes.ATTACK_DAMAGE,
                ExcitingEffect.LOCATION,
                -2.0,
                AttributeModifier.Operation.ADD_MULTIPLIED_BASE
        );
        this.addAttributeModifier(
                Attributes.ATTACK_SPEED,
                ExcitingEffect.LOCATION,
                -2.0,
                AttributeModifier.Operation.ADD_MULTIPLIED_BASE
        );
        this.addAttributeModifier(
                Attributes.JUMP_STRENGTH,
                ExcitingEffect.LOCATION,
                -2.0,
                AttributeModifier.Operation.ADD_MULTIPLIED_BASE
        );
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        return true;
    }

    @Override
    public boolean applyEffectTick(ServerLevel world, LivingEntity entity, int amplifier) {
        EntityPoseManager.setPose(entity, Pose.SLEEPING);
        return super.applyEffectTick(world, entity, amplifier);
    }
}
