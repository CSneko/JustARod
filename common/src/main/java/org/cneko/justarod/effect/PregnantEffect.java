package org.cneko.justarod.effect;

import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.cneko.justarod.JRUtil;
import org.jetbrains.annotations.Nullable;

public class PregnantEffect extends MobEffect {
    public static final String ID = "pregnant";
    public static final Identifier IDENTIFIER = JRUtil.rodId(ID);

    public PregnantEffect() {
        super(MobEffectCategory.NEUTRAL, 0xe9b8b3);
        // 速度减慢
        this.addAttributeModifier(Attributes.MOVEMENT_SPEED, IDENTIFIER, -0.03, AttributeModifier.Operation.ADD_VALUE);
        // 跳跃高度减小
        this.addAttributeModifier(Attributes.JUMP_STRENGTH, IDENTIFIER, -0.1, AttributeModifier.Operation.ADD_VALUE);
        // 攻击力降低
        this.addAttributeModifier(Attributes.ATTACK_DAMAGE, IDENTIFIER, -0.5, AttributeModifier.Operation.ADD_VALUE);
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        return true;
    }

    @Override
    public void applyInstantenousEffect(
            ServerLevel world,
            @Nullable Entity source,
            @Nullable Entity attacker,
            LivingEntity target,
            int amplifier,
            double proximity
    ) {
        super.applyInstantenousEffect(world, source, attacker, target, amplifier, proximity);
        // 0.0005%的几率触发反胃
        if (target.getRandom().nextInt(200000) == 0) {
            target.addEffect(
                    new MobEffectInstance(
                            MobEffects.NAUSEA,
                            100, // 持续时间为5秒
                            0
                    )
            );
        }
    }
}
