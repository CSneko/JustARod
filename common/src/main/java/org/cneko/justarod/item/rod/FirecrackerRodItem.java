package org.cneko.justarod.item.rod;

import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.cneko.justarod.JRIds;
import org.jetbrains.annotations.Nullable;

/*
请勿模仿
 */
public class FirecrackerRodItem extends SelfUsedItem {
    public FirecrackerRodItem() {
        super(JRIds.itemProps("firecracker_rod").stacksTo(1).durability(2000));
    }

    @Override
    public InteractionResult useOnSelf(ItemStack stack, @Nullable Level world, LivingEntity entity, int slot, boolean selected) {
        InteractionResult result = super.useOnSelf(stack, world, entity, slot, selected);
        if (result == InteractionResult.SUCCESS) {
            // 生成没有伤害的爆炸效果
            if (world != null && world.getRandom().nextInt(6) == 0) {
                entity.level().explode(
                        entity,
                        entity.position().x,
                        entity.position().y,
                        entity.position().z,
                        3.0f,
                        false,
                        Level.ExplosionInteraction.NONE
                );
            }
        }
        return result;
    }
}
