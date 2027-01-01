package org.cneko.justarod.item;

import net.minecraft.ChatFormatting;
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
import org.cneko.justarod.JRIds;
import org.cneko.justarod.entity.Insertable;

import java.util.function.Consumer;

// 取出来，再插回去
public class RetrieverItem extends Item {

    public RetrieverItem() {
        super(JRIds.itemProps("retriever"));
    }

    private InteractionResult extractFrom(Player user, Insertable insertable, boolean isClientSide) {
        if (!insertable.hasRodInside()) {
            if (!isClientSide) {
                user.sendOverlayMessage(Component.translatable("item.justarod.retriever.no_rod").withStyle(ChatFormatting.GRAY));
            }
            return InteractionResult.FAIL;
        }
        if (!isClientSide) {
            ItemStack rod = insertable.getRodInside();
            insertable.setRodInside(ItemStack.EMPTY);
            if (!user.addItem(rod)) {
                user.drop(rod, true);
            }
        }
        return InteractionResult.SUCCESS;
    }

    // 26.x：覆写签名参数不可空
    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player user, LivingEntity entity, InteractionHand hand) {
        if (!(entity instanceof Insertable insertable)) {
            return super.interactLivingEntity(stack, user, entity, hand);
        }
        return extractFrom(user, insertable, entity.level().isClientSide());
    }

    /** 潜行右键空气：从自己体内取出被插入的末地烛 */
    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (player.isShiftKeyDown() && player instanceof Insertable insertable) {
            return extractFrom(player, insertable, level.isClientSide());
        }
        return super.use(level, player, hand);
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            TooltipContext context,
            TooltipDisplay display,
            Consumer<Component> adder,
            TooltipFlag type
    ) {
        adder.accept(Component.translatable("item.justarod.retriever.hint").withStyle(ChatFormatting.GRAY));
        super.appendHoverText(stack, context, display, adder, type);
    }
}
