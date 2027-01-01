package org.cneko.justarod.item.rod;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

public interface EndRodItemInterface {
    /**
     * 使用末地烛
     *
     * @param stack    使用的末地烛
     * @param world    使用的末地烛所在的世界
     * @param entity   使用的末地烛所在的实体
     * @param slot     使用的末地烛所在的槽位
     * @param selected 是否是选中的末地烛
     */
    InteractionResult onUse(ItemStack stack, @Nullable Level world, LivingEntity entity, int slot, boolean selected, int times);

    default void damage(ItemStack stack, int amount, @Nullable Level world) {
        stack.setDamageValue(stack.getDamageValue() + getDamageAmount(stack, amount, world));
    }

    default int getDamageAmount(ItemStack stack, int amount, @Nullable Level world) {
        // 无法破坏
        if (stack.has(DataComponents.UNBREAKABLE)) {
            return 0;
        }
        // 获取物品上的耐久附魔等级
        // 26.x：lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(ResourceKey)
        int unbreakingLevel = 0;
        if (world != null) {
            var holder = world.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.UNBREAKING);
            unbreakingLevel = stack.getEnchantments().getLevel(holder);
        }
        int total = 0;
        // 遍历每一点潜在耐久损失，进行概率判定
        for (int i = 1; i <= amount; i++) {
            // 计算损失耐久的概率
            double chance = 1.0 / (unbreakingLevel + 1);

            // 判断是否真正损失耐久
            if (Math.random() < chance) {
                total++;
            }
        }
        return total;
    }

    default boolean canDamage(ItemStack stack, int amount) {
        return stack.getDamageValue() + amount < stack.getMaxDamage();
    }
}
