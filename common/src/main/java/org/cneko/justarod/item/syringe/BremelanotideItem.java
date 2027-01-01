package org.cneko.justarod.item.syringe;

import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import org.cneko.justarod.JRIds;
import org.cneko.justarod.effect.JREffects;

/*
这个的话呢.... 怎么说呢....
它...
可能...
就是...
咱也不了解
 */
public class BremelanotideItem extends BaseSyringeItem {
    public static final String CHEMICAL_FORMULA = "C50H68N14O10";

    public BremelanotideItem() {
        super(JRIds.itemProps("bremelanotide"));
    }

    @Override
    public void applyEffect(LivingEntity target) {
        target.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 600, 1));
        if (JREffects.ESTRUS_EFFECT != null) {
            // 26.x：JREffects 已是 Holder，直接使用
            target.addEffect(new MobEffectInstance(JREffects.ESTRUS_EFFECT, 5000, 1));
        }
    }
}
