package org.cneko.justarod.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

/**
 * 暖腹余温：从粉白蛔虫娘体内温暖离开或在其暖窝小睡后获得的温柔余温加成。
 * - 持续驱散宫寒与疲劳；
 * - 轻缓回复少量饥饿感；
 * - 隔绝生肉/生鱼/腐肉中的野生蛔虫卵感染。
 */
public class WarmBellyEffect extends MobEffect {
    public WarmBellyEffect() {
        super(MobEffectCategory.BENEFICIAL, 0xFFB8A8);
    }
}
