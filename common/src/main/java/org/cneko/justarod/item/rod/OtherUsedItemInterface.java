package org.cneko.justarod.item.rod;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.cneko.toneko.common.mod.items.BazookaItem;
import org.jetbrains.annotations.Nullable;

public interface OtherUsedItemInterface extends EndRodItemInterface, BazookaItem.Ammunition {
    boolean canAcceptEntity(ItemStack stack, Entity entity);

    InteractionResult useOnOther(ItemStack stack, @Nullable Level world, Player user, LivingEntity target);

    @Override
    default float getSpeed(@Nullable ItemStack p0, @Nullable ItemStack p1) {
        return 1f;
    }

    @Override
    default int getCooldownTicks(@Nullable ItemStack p0, @Nullable ItemStack p1) {
        return 20;
    }

    @Override
    default float getMaxDistance(@Nullable ItemStack p0, @Nullable ItemStack p1) {
        return 30f;
    }

    @Override
    default void hitOnEntity(@Nullable LivingEntity shooter, @Nullable LivingEntity target, @Nullable ItemStack stack, @Nullable ItemStack p3) {
        if (shooter instanceof Player player) {
            if (stack != null && target != null) {
                if (canAcceptEntity(stack, target)) {
                    useOnOther(stack, shooter.level(), player, target);
                }
            }
        }
    }

    @Override
    default void hitOnAir(@Nullable LivingEntity p0, @Nullable BlockPos p1, @Nullable ItemStack p2, @Nullable ItemStack p3) {
    }

    @Override
    default void hitOnBlock(@Nullable LivingEntity p0, @Nullable BlockPos p1, @Nullable ItemStack p2, @Nullable ItemStack p3) {
    }
}
