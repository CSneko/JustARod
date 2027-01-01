package org.cneko.justarod.item.electric;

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
import org.cneko.justarod.item.rod.EndRodInstructions;
import org.cneko.justarod.item.rod.EndRodItem;
import org.cneko.justarod.item.rod.SelfUsedItemInterface;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.function.Consumer;

public abstract class SelfUsedElectricRodItem extends ElectricRodItem implements SelfUsedItemInterface {
    public SelfUsedElectricRodItem(Properties properties) {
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
        if (stack.getDamageValue() >= stack.getMaxDamage() || !(entity instanceof LivingEntity e)) return;

        // 只在服务端执行使用逻辑（效果/伤害/移动由服务端决定并同步给客户端）
        if (world.isClientSide()) return;

        // 只有副手这一份才触发；用引用比较，避免背包里组件相同的另一颗也被判成「手上这份」
        if (EndRodItem.isHeldInOffhand(e, stack)) {
            if (this instanceof MultiModeSelfUsedElectricRodItem multi
                    && Objects.equals(multi.getMode(stack), MultiModeSelfUsedElectricRodItem.MODE_OFF)) {
                return;
            }
            // 减少一点耐久 (即使没耐久也不损坏)
            stack.setDamageValue(Math.min(stack.getDamageValue() + 1, stack.getMaxDamage()));
            // 执行
            useOnSelf(stack, world, e, slot != null ? slot.ordinal() : -1, true);
        }
    }

    /** 已插入体内：由 Insertable 每 tick 调用。 */
    @Override
    public void tickInserted(ItemStack stack, @Nullable Level world, LivingEntity entity) {
        if (world != null && world.isClientSide()) return;
        if (stack.getDamageValue() >= stack.getMaxDamage()) return;
        if (this instanceof MultiModeSelfUsedElectricRodItem multi
                && Objects.equals(multi.getMode(stack), MultiModeSelfUsedElectricRodItem.MODE_OFF)) {
            return;
        }
        stack.setDamageValue(Math.min(stack.getDamageValue() + 1, stack.getMaxDamage()));
        useOnSelf(stack, world, entity, -1, true);
    }

    @Override
    public EndRodInstructions getInstruction() {
        return EndRodInstructions.USE_ON_SELF;
    }
}
