package org.cneko.justarod.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import org.cneko.justarod.JRIds;
import org.cneko.justarod.entity.Pregnant;

import java.util.function.Consumer;

public class YuriMatingMatingMatingItem extends Item {

    public YuriMatingMatingMatingItem() {
        super(JRIds.itemProps("yuri_mating_mating_mating").stacksTo(1).rarity(Rarity.RARE));
    }

    // 26.x：参数改为非空
    @Override
    public InteractionResult interactLivingEntity(
            ItemStack stack,
            Player user,
            LivingEntity entity,
            InteractionHand hand
    ) {
        Level world = user.level();
        if (world.isClientSide()) return InteractionResult.PASS;
        if (!(entity instanceof Pregnant pregnant)) return InteractionResult.PASS;
        if (!pregnant.isYuri()) {
            user.sendSystemMessage(Component.literal("毕竟人家不是百合哦~ 还是不要强迫人家啦...").withStyle(ChatFormatting.LIGHT_PURPLE));
            return InteractionResult.FAIL;
        }
        if (pregnant.tryYuriPregnant()) {
            user.sendSystemMessage(Component.literal("成功了哦~ 祝福你们的百合结晶健康成长吧！").withStyle(ChatFormatting.LIGHT_PURPLE));
        } else {
            user.sendSystemMessage(Component.literal("啊... 似乎失败了呢...").withStyle(ChatFormatting.LIGHT_PURPLE));
        }
        return super.interactLivingEntity(stack, user, entity, hand);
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
        adder.accept(Component.literal("§d对着她来吧"));
        adder.accept(Component.literal("§d一起产生百合之间爱の结晶"));
    }
}
