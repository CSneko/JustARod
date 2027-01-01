package org.cneko.justarod.item.electric;

import net.minecraft.world.item.ItemStack;
import org.cneko.justarod.JRIds;
import org.cneko.justarod.item.JRComponents;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/*
电动的确实好用的说，比普通的棒子要舒服多了
 */
public class AdvancedElectricRodItem extends MultiModeSelfUsedElectricRodItem {
    public AdvancedElectricRodItem() {
        super(JRIds.itemProps("advanced_electric_rod")
                .component(JRComponents.USED_TIME_MARK, 0)
                .durability(100000)
                .component(JRComponents.SPEED, 20)
                .component(JRComponents.MODE, "zako"));
    }

    @Override
    public List<String> getModes(ItemStack stack) {
        return List.of(MODE_OFF, "zako", "normal", "quick");
    }

    @Override
    public String getDefaultMode(ItemStack stack) {
        return "zako";
    }

    @Override
    public int getRodSpeed(@Nullable ItemStack stack) {
        String mode = stack != null ? getMode(stack) : null;
        if (mode == null) return 10;
        return switch (mode) {
            case MODE_OFF -> 0;
            case "zako" -> 5;
            case "normal" -> 15;
            case "quick" -> 25;
            default -> 10;
        };
    }

    @Override
    public long getEnergyMaxInput(ItemStack stack) {
        return 10000L;
    }
}
