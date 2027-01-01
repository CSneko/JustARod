package org.cneko.justarod.item.rod;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

public class SelfUsedItem extends EndRodItem implements SelfUsedItemInterface {
    public SelfUsedItem(Properties properties) {
        super(properties);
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
        int speed = this.getRodSpeed(stack);
        adder.accept(Component.translatable("item.justarod.end_rod.speed", speed).withStyle(ChatFormatting.LIGHT_PURPLE));
        adder.accept(Component.translatable("item.justarod.end_rod.hint_offhand").withStyle(ChatFormatting.DARK_GRAY));
    }

    @Override
    public void inventoryTick(
            ItemStack stack,
            ServerLevel world,
            Entity entity,
            @Nullable EquipmentSlot slot
    ) {
        super.inventoryTick(stack, world, entity, slot);
        // 如果耐久为0或者实体不是LivingEntity，则不处理
        if (stack.getDamageValue() == stack.getMaxDamage() || !(entity instanceof LivingEntity e)) return;

        // 只在服务端执行使用逻辑（效果/伤害/移动由服务端决定并同步给客户端）
        if (world.isClientSide()) return;

        // 只有副手这一份才触发。
        // 以前这里还判断 slot == null，但背包格子传给 inventoryTick 的 slot 也是 null，
        // 于是背包里任何一颗末地烛都会自我使用；插入态改由 tickInserted 单独驱动。
        if (isHeldInOffhand(e, stack)) {
            // 减少一点耐久 (即使没耐久也不损坏)
            stack.setDamageValue(stack.getDamageValue() + 1);
            // 执行
            useOnSelf(stack, world, e, slot != null ? slot.ordinal() : -1, true);
        }
    }

    /** 已插入体内：由 Insertable 每 tick 调用。 */
    @Override
    public void tickInserted(ItemStack stack, @Nullable Level world, LivingEntity entity) {
        if (stack.getDamageValue() == stack.getMaxDamage()) return;
        stack.setDamageValue(stack.getDamageValue() + 1);
        useOnSelf(stack, world, entity, -1, true);
    }

    @Override
    public EndRodInstructions getInstruction() {
        return EndRodInstructions.USE_ON_SELF;
    }
}
