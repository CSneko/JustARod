package org.cneko.justarod.item.syringe;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.cneko.justarod.JRIds;
import org.cneko.justarod.effect.JREffects;
import org.cneko.justarod.entity.JREntities;
import org.cneko.justarod.entity.RodEntity;
import org.cneko.toneko.common.mod.entities.NekoEntity;

/*
主人快超我喵~~♡ 嗯啊~~♡ 主人~~
 */
public class RodAgentItem extends BaseSyringeItem {
    public RodAgentItem() {
        super(JRIds.itemProps("rod_agent"));
    }

    @Override
    public void applyEffect(LivingEntity target) {
        // 如果生物是Neko
        if (target instanceof NekoEntity) {
            // 变成Rod
            if (target.level() instanceof ServerLevel serverWorld) {
                target.remove(Entity.RemovalReason.DISCARDED);
                RodEntity rod = new RodEntity(JREntities.ROD, serverWorld);
                rod.setPos(target.getX(), target.getY() + 1, target.getZ());
                serverWorld.addFreshEntity(rod);
                // 如果有名字的话
                if (target.hasCustomName()) {
                    rod.setCustomName(target.getCustomName());
                }
            }
        } else {
            // 否则给发情效果
            target.addEffect(new MobEffectInstance(JREffects.ESTRUS_EFFECT, 3600, 0));
        }
    }
}
