package org.cneko.justarod.item.rod;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import org.cneko.justarod.entity.Insertable;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

public abstract class BothUsedItem extends EndRodItem implements SelfUsedItemInterface, OtherUsedItemInterface {
    public BothUsedItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            Item.TooltipContext context,
            TooltipDisplay display,
            Consumer<Component> adder,
            TooltipFlag type
    ) {
        super.appendHoverText(stack, context, display, adder, type);
        int speed = this.getRodSpeed(stack);
        adder.accept(Component.translatable("item.justarod.end_rod.speed", speed).withStyle(ChatFormatting.LIGHT_PURPLE));
        adder.accept(Component.translatable("item.justarod.end_rod.hint_both").withStyle(ChatFormatting.DARK_GRAY));
    }

    @Override
    public InteractionResult useOnOther(ItemStack stack, @Nullable Level world, Player user, LivingEntity target) {
        EndRodInstructions instruction = getInstruction();
        // 插入其它实体
        if (instruction == EndRodInstructions.SELF_AND_OTHER_INSERT || instruction == EndRodInstructions.USE_ON_OTHER_INSERT) {
            if (!(target instanceof Insertable insertable)) return InteractionResult.PASS;
            if (world != null && world.isClientSide()) return InteractionResult.SUCCESS;
            if (insertable.hasRodInside()) {
                user.sendOverlayMessage(
                        Component.translatable("item.justarod.insertion_pedestal.already_has_rod")
                                .withStyle(ChatFormatting.RED)
                );
                return InteractionResult.FAIL;
            }
            insertable.setRodInside(stack.copyWithCount(1));
            if (!user.hasInfiniteMaterials()) {
                stack.shrink(1);
            }
            if (world instanceof ServerLevel serverLevel) {
                target.hurtServer(serverLevel, user.damageSources().generic(), 3f);
            }
            user.sendOverlayMessage(Component.translatable("item.justarod.end_rod.insert_success").withStyle(ChatFormatting.GREEN));
            if (target instanceof Player targetPlayer) {
                targetPlayer.sendSystemMessage(Component.translatable("item.justarod.insertion_pedestal.insert_rod"));
            }
            return InteractionResult.SUCCESS;
        } else if (instruction == EndRodInstructions.SELF_AND_OTHER_ATTACK || instruction == EndRodInstructions.USE_ON_OTHER_ATTACK) {
            if (world != null && world.isClientSide()) return InteractionResult.SUCCESS;
            // 攻击其它实体
            if (world instanceof ServerLevel serverLevel) {
                target.hurtServer(serverLevel, user.damageSources().generic(), 1f);
            }
            onUse(stack, world, user, -1, true, 1);
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    @Override
    public InteractionResult interactLivingEntity(
            ItemStack stack,
            Player user,
            LivingEntity entity,
            InteractionHand hand
    ) {
        if (!canAcceptEntity(stack, entity)) return InteractionResult.FAIL;
        return useOnOther(stack, user.level(), user, entity);
    }

    @Override
    public void inventoryTick(
            ItemStack stack,
            ServerLevel world,
            Entity entity,
            @Nullable EquipmentSlot slot
    ) {
        super.inventoryTick(stack, world, entity, slot);

        // 如果耐久为0或者实体不是LivingEntity，则不处理
        if (stack.getDamageValue() == stack.getMaxDamage() || !(entity instanceof LivingEntity e)) return;

        // 只在服务端执行使用逻辑（效果/伤害/移动由服务端决定并同步给客户端）
        if (world.isClientSide()) return;

        // 只有副手这一份才触发（背包格子传的 slot 也是 null，不能用来判断插入态）。
        if (isHeldInOffhand(e, stack)) {
            // 减少一点耐久 (即使没耐久也不损坏)
            stack.setDamageValue(stack.getDamageValue() + 1);
            // 执行
            useOnSelf(stack, world, e, slot != null ? slot.ordinal() : -1, true);
        }
    }

    /** 已插入体内：由 Insertable 每 tick 调用。 */
    @Override
    public void tickInserted(ItemStack stack, @Nullable Level world, LivingEntity entity) {
        if (stack.getDamageValue() == stack.getMaxDamage()) return;
        stack.setDamageValue(stack.getDamageValue() + 1);
        useOnSelf(stack, world, entity, -1, true);
    }
}
