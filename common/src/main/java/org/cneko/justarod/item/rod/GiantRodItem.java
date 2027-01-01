package org.cneko.justarod.item.rod;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import org.cneko.justarod.JRIds;
import org.cneko.justarod.JRUtil;
import org.cneko.justarod.effect.JREffects;
import org.cneko.justarod.item.JRComponents;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

/*
事实上没人可以把这个塞进去，哪怕扩张有多厉害
 */
public class GiantRodItem extends OtherUsedItem {
    public GiantRodItem() {
        super(JRIds.itemProps("giant_rod").stacksTo(1).durability(1000).component(JRComponents.USED_TIME_MARK, 0));
    }

    @Override
    public boolean canAcceptEntity(ItemStack stack, Entity entity) {
        return entity.getType().equals(EntityType.ENDER_DRAGON);
    }

    @Override
    public InteractionResult interactLivingEntity(
            ItemStack stack,
            Player user,
            LivingEntity entity,
            InteractionHand hand
    ) {
        if (!canAcceptEntity(stack, entity)) {
            if (!user.level().isClientSide()) {
                user.sendOverlayMessage(Component.translatable("item.justarod.giant_rod.too_big").withStyle(ChatFormatting.RED));
            }
            return InteractionResult.FAIL;
        }
        return useOnOther(stack, user.level(), user, entity);
    }

    @Override
    public InteractionResult useOnOther(ItemStack stack, @Nullable Level world, Player user, LivingEntity target) {
        if (world != null && world.isClientSide()) return InteractionResult.SUCCESS;
        if (super.useOnOther(stack, world, user, target) == InteractionResult.FAIL) {
            user.sendOverlayMessage(Component.translatable("item.justarod.giant_rod.too_big").withStyle(ChatFormatting.RED));
            return InteractionResult.FAIL;
        }
        // 给目标实体高潮效果
        if (JREffects.ORGASM_EFFECT != null) {
            // 26.x：JREffects 已是 Holder，直接使用
            MobEffectInstance orgasm = new MobEffectInstance(JREffects.ORGASM_EFFECT, 100, 0);
            target.addEffect(orgasm);
        }
        // 掉一颗龙蛋
        if (world != null && !world.isClientSide()) {
            JRUtil.spawnItemAtLocation(target, Items.DRAGON_EGG);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public EndRodInstructions getInstruction() {
        return EndRodInstructions.USE_ON_OTHER_INSERT;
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
        adder.accept(Component.translatable("item.justarod.giant_rod.tooltip"));
    }
}
