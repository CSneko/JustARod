package org.cneko.justarod.item.electric;

import net.minecraft.world.item.ItemStack;
import org.cneko.justarod.JRIds;
import org.cneko.justarod.item.JRComponents;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/*
这这这已经不是人可以承受的了，我我我我至少承受不住
 */
public class IndustrialElectricRodItem extends MultiModeSelfUsedElectricRodItem {
    public IndustrialElectricRodItem() {
        super(JRIds.itemProps("industrial_electric_rod")
                .component(JRComponents.USED_TIME_MARK, 0)
                .durability(10000000)
                .component(JRComponents.SPEED, 50)
                .component(JRComponents.MODE, "normal"));
    }

    @Override
    public List<String> getModes(ItemStack stack) {
        return List.of(MODE_OFF, "normal", "quick", "fly");
    }

    @Override
    public String getDefaultMode(ItemStack stack) {
        return "normal";
    }

    @Override
    public int getRodSpeed(@Nullable ItemStack stack) {
        String mode = stack != null ? getMode(stack) : null;
        if (mode == null) return 50;
        return switch (mode) {
            case MODE_OFF -> 0;
            case "normal" -> 30;
            case "quick" -> 60;
            case "fly" -> 100;
            default -> 50;
        };
    }

    @Override
    public long getEnergyMaxInput(ItemStack stack) {
        return 100000L;
    }
}
