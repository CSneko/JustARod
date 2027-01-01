package org.cneko.justarod.item.rod;

import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.cneko.justarod.JRIds;
import org.jetbrains.annotations.Nullable;

/*
现实中不建议这么玩！！！
 */
public class CactusRodItem extends SelfUsedItem {
    public CactusRodItem() {
        super(JRIds.itemProps("cactus_rod").stacksTo(1).durability(2000));
    }

    @Override
    public InteractionResult useOnSelf(ItemStack stack, @Nullable Level world, LivingEntity entity, int slot, boolean selected) {
        if (super.useOnSelf(stack, world, entity, slot, selected) == InteractionResult.SUCCESS) {
            // 扣血
            entity.hurt(entity.level().damageSources().cactus(), 10f);
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }
}
