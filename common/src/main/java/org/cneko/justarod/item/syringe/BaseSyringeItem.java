package org.cneko.justarod.item.syringe;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import org.cneko.toneko.common.mod.items.BazookaItem;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

public abstract class BaseSyringeItem extends Item implements BazookaItem.Ammunition {
    public BaseSyringeItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level world, Player user, InteractionHand hand) {
        if (!user.isShiftKeyDown()) {
            return InteractionResult.PASS;
        }
        if (!world.isClientSide()) {
            applyEffect(user);
            consumeItem(user, hand);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player user, LivingEntity entity, InteractionHand hand) {
        if (!user.level().isClientSide()) {
            applyEffect(entity);
            consumeItem(user, hand);
        }
        return InteractionResult.SUCCESS;
    }

    public abstract void applyEffect(LivingEntity target);

    private void consumeItem(Player user, InteractionHand hand) {
        if (!user.hasInfiniteMaterials()) {
            user.getItemInHand(hand).shrink(1);
        }
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            TooltipContext context,
            TooltipDisplay display,
            Consumer<Component> adder,
            TooltipFlag type
    ) {
        adder.accept(Component.translatable("item.justarod.syringe.hint").withStyle(ChatFormatting.GRAY));
        super.appendHoverText(stack, context, display, adder, type);
    }

    @Override
    public void hitOnAir(@Nullable LivingEntity shooter, @Nullable BlockPos pos, @Nullable ItemStack bazooka, @Nullable ItemStack ammunition) {
    }

    @Override
    public void hitOnEntity(@Nullable LivingEntity shooter, @Nullable LivingEntity target, @Nullable ItemStack bazooka, @Nullable ItemStack ammunition) {
        if (target != null) {
            applyEffect(target);
        }
    }

    @Override
    public void hitOnBlock(@Nullable LivingEntity shooter, @Nullable BlockPos pos, @Nullable ItemStack bazooka, @Nullable ItemStack ammunition) {
    }

    @Override
    public float getMaxDistance(@Nullable ItemStack bazooka, @Nullable ItemStack ammunition) {
        return 30f;
    }

    @Override
    public float getSpeed(@Nullable ItemStack bazooka, @Nullable ItemStack ammunition) {
        return 1f;
    }

    @Override
    public int getCooldownTicks(@Nullable ItemStack bazooka, @Nullable ItemStack ammunition) {
        return 20;
    }
}
