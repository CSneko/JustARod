package org.cneko.justarod.item.tooltip;

import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.tooltip.TooltipComponent;

/**
 * 化学结构式 Tooltip 数据载体
 */
public record ChemicalStructureTooltipData(Identifier texture) implements TooltipComponent {
}
