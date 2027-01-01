package org.cneko.justarod.item.rod;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import org.cneko.justarod.damage.JRDamageTypes;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

public abstract class OtherUsedItem extends EndRodItem implements OtherUsedItemInterface {
    public OtherUsedItem(Properties properties) {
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
        adder.accept(Component.translatable("item.justarod.end_rod.hint_other").withStyle(ChatFormatting.DARK_GRAY));
    }

    @Override
    public InteractionResult useOnOther(ItemStack stack, @Nullable Level world, Player user, LivingEntity target) {
        // 插入其它实体
        if (getInstruction() == EndRodInstructions.USE_ON_OTHER_INSERT) {
            if (world != null && world.isClientSide()) return InteractionResult.SUCCESS;
            // 从手上减少这根末地烛
            if (!user.hasInfiniteMaterials()) {
                stack.shrink(1);
            }
            if (world instanceof ServerLevel serverLevel) {
                target.hurtServer(serverLevel, JRDamageTypes.grass(user), 3f);
            }
            // TODO : 实现目标实体插入判断逻辑和取出的逻辑
            user.sendSystemMessage(Component.translatable("item.justarod.end_rod.insert_success"));
            return InteractionResult.SUCCESS;
        } else if (getInstruction() == EndRodInstructions.USE_ON_OTHER_ATTACK) {
            if (world != null && world.isClientSide()) return InteractionResult.SUCCESS;
            // 攻击其它实体
            if (world instanceof ServerLevel serverLevel) {
                target.hurtServer(serverLevel, JRDamageTypes.grass(user), 1f);
            }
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
}
