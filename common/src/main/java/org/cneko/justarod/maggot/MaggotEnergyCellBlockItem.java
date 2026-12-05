package org.cneko.justarod.maggot;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.block.Block;
import org.cneko.justarod.energy.JREnergyBridge;

import java.util.function.Consumer;

/**
 * 生物凝胶蓄电舱方块物品：
 * <ul>
 *   <li>破坏方块后完整保留内部 FE 电量，可当作便携大充电宝带走；</li>
 *   <li>鼠标悬停显示当前电量、容量百分比与兼容说明；</li>
 *   <li>同时通过平台能量 API 向外部科技模组暴露为可充放电物品。</li>
 * </ul>
 */
public class MaggotEnergyCellBlockItem extends BlockItem {

    public static final String KEY_STORED_ENERGY = "StoredEnergy";

    public MaggotEnergyCellBlockItem(Block block, Properties properties) {
        super(block, properties);
    }

    public static long getStoredEnergy(ItemStack stack) {
        if (stack.isEmpty()) return 0L;
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return Math.max(0L, Math.min(MaggotEnergyCellBlockEntity.CAPACITY, tag.getLongOr(KEY_STORED_ENERGY, 0L)));
    }

    public static void setStoredEnergy(ItemStack stack, long energy) {
        if (stack.isEmpty()) return;
        long clamped = Math.max(0L, Math.min(MaggotEnergyCellBlockEntity.CAPACITY, energy));
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        if (clamped <= 0L) {
            tag.remove(KEY_STORED_ENERGY);
        } else {
            tag.putLong(KEY_STORED_ENERGY, clamped);
        }
        if (tag.isEmpty()) {
            stack.remove(DataComponents.CUSTOM_DATA);
        } else {
            stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        }
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return getStoredEnergy(stack) > 0L;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        long stored = getStoredEnergy(stack);
        if (stored <= 0L) return 0;
        return Math.max(1, Math.min(13, (int) Math.round((stored * 13.0) / MaggotEnergyCellBlockEntity.CAPACITY)));
    }

    @Override
    public int getBarColor(ItemStack stack) {
        double ratio = (double) getStoredEnergy(stack) / MaggotEnergyCellBlockEntity.CAPACITY;
        if (ratio >= 0.75) return 0x66FFDD; // 满电冷光青粉
        if (ratio >= 0.35) return 0xFF99CC; // 中电粉白生物凝胶色
        return 0xFFCC55;                    // 低电暖琥珀
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> adder, TooltipFlag flag) {
        super.appendHoverText(stack, context, display, adder, flag);
        long stored = getStoredEnergy(stack);
        int pct = (int) ((stored * 100L) / MaggotEnergyCellBlockEntity.CAPACITY);
        adder.accept(Component.translatable(
                "tooltip.justarod.maggot_energy_cell.energy",
                JREnergyBridge.formatEnergy(stored),
                JREnergyBridge.formatEnergy(MaggotEnergyCellBlockEntity.CAPACITY),
                pct
        ).withStyle(ChatFormatting.AQUA));
        adder.accept(Component.translatable("tooltip.justarod.maggot_energy_cell.hint")
                .withStyle(ChatFormatting.GRAY));
    }
}
