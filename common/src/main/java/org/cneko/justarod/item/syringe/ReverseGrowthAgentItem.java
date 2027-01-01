package org.cneko.justarod.item.syringe;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import org.cneko.justarod.JRAttributes;
import org.cneko.justarod.JRIds;

public class ReverseGrowthAgentItem extends BaseSyringeItem {
    public ReverseGrowthAgentItem() {
        super(JRIds.itemProps("reverse_growth_agent"));
    }

    @Override
    public void applyEffect(LivingEntity target) {
        if (target instanceof Player player) {
            AttributeInstance cuteScale = player.getAttribute(JRAttributes.PLAYER_CUTE_SCALE);
            if (cuteScale != null) {
                if (cuteScale.getBaseValue() > 0.25) {
                    cuteScale.setBaseValue(Math.max(cuteScale.getBaseValue() - 0.1, 0.25));
                }
                return;
            }
        }
        AttributeInstance scale = target.getAttribute(Attributes.SCALE);
        if (scale != null && scale.getBaseValue() > 0.2) {
            scale.setBaseValue(scale.getBaseValue() - 0.1);
        }
    }
}
