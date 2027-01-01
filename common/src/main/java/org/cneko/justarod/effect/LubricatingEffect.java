package org.cneko.justarod.effect;

import com.google.common.collect.ArrayListMultimap;
import com.google.common.collect.Multimap;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import org.cneko.justarod.JRAttributes;

/*
在玩耍的过程中呢，润滑还是很必要的，不然会有点疼，还容易受伤
 */
public class LubricatingEffect extends MobEffect {
    public LubricatingEffect() {
        super(MobEffectCategory.BENEFICIAL, 3507428);
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        return true;
    }

    @Override
    public boolean applyEffectTick(ServerLevel world, LivingEntity entity, int amplifier) {
        // 为玩家属性添加
        if (entity instanceof Player player) {
            Multimap<Holder<Attribute>, AttributeModifier> attributes = ArrayListMultimap.create();
            attributes.put(
                    JRAttributes.PLAYER_LUBRICATING,
                    new AttributeModifier(
                            JRAttributes.PLAYER_LUBRICATING_ID,
                            (amplifier + 1) * 2.0,
                            AttributeModifier.Operation.ADD_VALUE
                    )
            );
            player.getAttributes().addTransientAttributeModifiers(attributes);
        }
        return super.applyEffectTick(world, entity, amplifier);
    }
}
