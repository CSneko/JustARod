package org.cneko.justarod.item.rod;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import org.cneko.justarod.JRIds;
import org.cneko.justarod.item.JRComponents;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

/*
毕竟是铜做的，多少带点毒吧
 */
public class LightningEndRodItem extends SelfUsedItem {
    public LightningEndRodItem() {
        super(JRIds.itemProps("lightning_end_rod").stacksTo(1).durability(2000).component(JRComponents.USED_TIME_MARK, 0));
    }

    @Override
    public InteractionResult useOnSelf(
            ItemStack stack,
            @Nullable Level world,
            LivingEntity entity,
            int slot,
            boolean selected
    ) {
        InteractionResult result = super.useOnSelf(stack, world, entity, slot, selected);
        if (result == InteractionResult.SUCCESS) {
            // 中毒中毒~
            MobEffectInstance e = new MobEffectInstance(MobEffects.POISON, 200, 0);
            entity.addEffect(e);
            // 雷雨天，召唤雷电
            if (entity.level().isThundering() && world != null && world.getRandom().nextInt(3) == 0) {
                LightningBolt light = new LightningBolt(EntityType.LIGHTNING_BOLT, world);
                light.setPos(entity.getX(), entity.getY(), entity.getZ());
                entity.level().addFreshEntity(light);
            }
            return result;
        }
        return result;
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            Item.TooltipContext context,
            TooltipDisplay display,
            Consumer<Component> adder,
            TooltipFlag type
    ) {
        super.appendHoverText(stack, context, display, adder, type);
        adder.accept(Component.translatable("item.justarod.lightning_end_rod.tooltip"));
    }
}
