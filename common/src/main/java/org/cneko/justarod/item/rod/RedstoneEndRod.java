package org.cneko.justarod.item.rod;

import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.cneko.justarod.JRIds;
import org.cneko.justarod.item.JRComponents;
import org.jetbrains.annotations.Nullable;

/*
自动款的好用喵，不费力呢♡
 */
public class RedstoneEndRod extends SelfUsedItem {
    public RedstoneEndRod() {
        super(JRIds.itemProps("redstone_rod")
                .stacksTo(1)
                .durability(1000)
                .component(JRComponents.USED_TIME_MARK, 0)
                .component(JRComponents.SPEED, 2));
    }

    @Override
    public InteractionResult useOnSelf(ItemStack stack, @Nullable Level world, LivingEntity entity, int slot, boolean selected) {
        return super.useOnSelf(stack, world, entity, slot, selected);
    }
}
