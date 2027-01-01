package org.cneko.justarod.item.syringe;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import org.cneko.justarod.JRAttributes;
import org.cneko.justarod.JRIds;

/*
喝~ 长大了（玩家优先走更丝滑防抖的萌态体型属性 player.cute_scale）
 */
public class GrowthAgentItem extends BaseSyringeItem {
    public GrowthAgentItem() {
        super(JRIds.itemProps("growth_agent"));
    }

    @Override
    public void applyEffect(LivingEntity target) {
        if (target instanceof Player player) {
            AttributeInstance cuteScale = player.getAttribute(JRAttributes.PLAYER_CUTE_SCALE);
            if (cuteScale != null) {
                if (cuteScale.getBaseValue() < 4.0) {
                    cuteScale.setBaseValue(Math.min(cuteScale.getBaseValue() + 0.1, 4.0));
                }
                return;
            }
        }
        AttributeInstance scale = target.getAttribute(Attributes.SCALE);
        if (scale != null && scale.getBaseValue() < 4) {
            scale.setBaseValue(scale.getBaseValue() + 0.1);
        }
    }
}
