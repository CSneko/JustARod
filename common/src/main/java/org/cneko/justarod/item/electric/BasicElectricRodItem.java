package org.cneko.justarod.item.electric;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import org.cneko.justarod.JRIds;
import org.cneko.justarod.damage.JRDamageTypes;
import org.cneko.justarod.item.JRComponents;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

/*
其实漏电也不错的说... 低压的话还是挺棒的哦
酥酥麻麻耶嘿嘿~
 */
public class BasicElectricRodItem extends SelfUsedElectricRodItem {
    public BasicElectricRodItem() {
        super(JRIds.itemProps("basic_electric_rod")
                .component(JRComponents.USED_TIME_MARK, 0)
                .component(JRComponents.SPEED, 10)
                .durability(10000));
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            Item.TooltipContext context,
            TooltipDisplay display,
            Consumer<Component> adder,
            TooltipFlag type
    ) {
        adder.accept(Component.translatable("item.justarod.basic_electric_rod.tooltip"));
        super.appendHoverText(stack, context, display, adder, type);
    }

    @Override
    public void damage(ItemStack stack, int amount, @Nullable Level world) {
        super.damage(stack, amount, world);
        // 随机额外减少
        if (stack.getDamageValue() != stack.getMaxDamage()) {
            if (world != null) {
                int random = world.getRandom().nextInt(500);
                if (random + stack.getDamageValue() >= stack.getMaxDamage()) {
                    stack.setDamageValue(stack.getMaxDamage());
                }
            }
        }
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
            // 减少实体0.1~1.5血量
            if (world != null) {
                int random = world.getRandom().nextInt(5) + 1;
                entity.hurt(JRDamageTypes.sexualExcitement(entity), (float) random);
            }
        }
        return result;
    }
}
