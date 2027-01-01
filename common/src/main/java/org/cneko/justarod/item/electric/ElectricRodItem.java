package org.cneko.justarod.item.electric;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import org.cneko.justarod.item.rod.EndRodItem;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

/*
电动的就不需要自己动手啦... 不那么费力的说
但是振动的话就是越快越爽呢
 */
public abstract class ElectricRodItem extends EndRodItem {
    public ElectricRodItem(Properties properties) {
        super(properties);
    }

    // 26.x：TeamReborn Energy 接口已移除，这些改为普通方法（仅内部能量语义）
    public long getEnergyCapacity(ItemStack stack) {
        return stack.getMaxDamage();
    }

    public long getEnergyMaxInput(ItemStack stack) {
        return 1000L;
    }

    public long getEnergyMaxOutput(ItemStack stack) {
        return 1000L;
    }

    // 26.x 的 TeamReborn Energy 尚未适配；这里直接用耐久值充当内部能量存储。
    public long getStoredEnergy(@Nullable ItemStack stack) {
        return (stack != null ? (long) stack.getMaxDamage() : 0L) - (stack != null ? stack.getDamageValue() : 0);
    }

    public void setStoredEnergy(@Nullable ItemStack stack, long energy) {
        if (stack == null) return;
        long clamped = Math.clamp(energy, 0L, (long) stack.getMaxDamage());
        stack.setDamageValue(Math.max(stack.getMaxDamage() - (int) clamped, 0));
    }

    private static String formatEnergy(long energy) {
        if (energy >= 1000L && energy <= 1000000L) {
            return (energy / 1000L) + "k";
        } else if (energy >= 1000000L) {
            return (energy / 1000000L) + "M";
        } else {
            return String.valueOf(energy);
        }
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
        long energy = getStoredEnergy(stack);
        String showEnergy = formatEnergy(energy);
        long maxEnergy = getEnergyCapacity(stack);
        String maxShowEnergy = formatEnergy(maxEnergy);
        adder.accept(Component.translatable("item.justarod.electric_rod.tooltip", showEnergy, maxShowEnergy).withStyle(ChatFormatting.GOLD));
    }

    @Override
    public void onCraftedPostProcess(ItemStack stack, Level world) {
        super.onCraftedPostProcess(stack, world);
        stack.setDamageValue(stack.getMaxDamage());
    }

    @Override
    public void damage(ItemStack stack, int amount, @Nullable Level world) {
        super.damage(stack, amount, world);
        stack.setDamageValue(Math.min(stack.getDamageValue(), stack.getMaxDamage()));
        this.setStoredEnergy(stack, stack.getMaxDamage() - stack.getDamageValue());
    }

    @Override
    public boolean canDamage(ItemStack stack, int amount) {
        return this.getStoredEnergy(stack) > this.getEnergyCapacity(stack) * 0.01 && this.getStoredEnergy(stack) >= amount;
    }

    @Override
    public void inventoryTick(
            ItemStack stack,
            ServerLevel world,
            Entity entity,
            @Nullable EquipmentSlot slot
    ) {
        // 设置耐久与能量同步
        stack.setDamageValue(stack.getMaxDamage() - (int) this.getStoredEnergy(stack));
        super.inventoryTick(stack, world, entity, slot);
    }
}
