package org.cneko.justarod.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.cneko.toneko.common.mod.effects.ExcitingEffect;

public class KenjaTimeEffect extends MobEffect {
    public KenjaTimeEffect() {
        super(MobEffectCategory.BENEFICIAL, 0x3cfa3c);
        this.addAttributeModifier(
                Attributes.MOVEMENT_SPEED,
                ExcitingEffect.LOCATION,
                -0.15,
                AttributeModifier.Operation.ADD_MULTIPLIED_BASE
        );
    }
}
