package org.cneko.justarod.maggot;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * 粉白营养凝胶：蛆娘消化腐肉与有机垃圾后提纯产出的软糯高营养甜点，食用可清除中毒/饥饿并获得短暂生命恢复。
 */
public class MaggotNutrientGelItem extends Item {

    public MaggotNutrientGelItem(Properties properties) {
        super(properties);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        ItemStack result = super.finishUsingItem(stack, level, entity);
        if (!level.isClientSide()) {
            entity.removeEffect(MobEffects.POISON);
            entity.removeEffect(MobEffects.HUNGER);
            entity.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 120, 0));
            if (entity instanceof ServerPlayer sp) {
                sp.sendOverlayMessage(Component.literal("§d温热微甜的奶冻在舌尖化开，尾韵却留下一丝腐肉发酵的微酸——那是她替你嚼碎过的味道。"));
            }
        }
        return result;
    }
}
