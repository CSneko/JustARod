package org.cneko.justarod.effect;

import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.cneko.justarod.JRUtil;

public class JumpNerfEffect extends MobEffect {
    public static final Identifier LOCATION = JRUtil.rodId("jump_nerf");

    public JumpNerfEffect() {
        super(MobEffectCategory.HARMFUL, 0xe81845);
        this.addAttributeModifier(
                Attributes.JUMP_STRENGTH,
                LOCATION,
                -0.3,
                AttributeModifier.Operation.ADD_MULTIPLIED_BASE
        );
    }
}
