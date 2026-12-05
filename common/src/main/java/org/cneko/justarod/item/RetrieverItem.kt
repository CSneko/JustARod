package org.cneko.justarod.item
import org.cneko.justarod.JRIds

import net.minecraft.ChatFormatting
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.TooltipFlag
import net.minecraft.world.item.component.TooltipDisplay
import net.minecraft.network.chat.Component
import net.minecraft.world.InteractionResult
import net.minecraft.world.InteractionHand
import net.minecraft.world.level.Level
import org.cneko.justarod.entity.Insertable
import java.util.function.Consumer

// 取出来，再插回去
class RetrieverItem:Item(JRIds.itemProps("retriever")) {
    private fun extractFrom(user: Player, insertable: Insertable, isClientSide: Boolean): InteractionResult {
        if (!insertable.hasRodInside()) {
            if (!isClientSide) {
                user.sendOverlayMessage(Component.translatable("item.justarod.retriever.no_rod").withStyle(ChatFormatting.GRAY))
            }
            return InteractionResult.FAIL
        }
        if (!isClientSide) {
            val rod = insertable.rodInside
            insertable.rodInside = ItemStack.EMPTY
            if (!user.addItem(rod)) {
                user.drop(rod, true)
            }
        }
        return InteractionResult.SUCCESS
    }

    // 26.x：覆写签名参数不可空
    override fun interactLivingEntity(stack: ItemStack, user: Player, entity: LivingEntity, hand: InteractionHand): InteractionResult {
        val insertable = entity as? Insertable ?: return super.interactLivingEntity(stack, user, entity, hand)
        return extractFrom(user, insertable, entity.level().isClientSide)
    }

    /** 潜行右键空气：从自己体内取出被插入的末地烛 */
    override fun use(level: Level, player: Player, hand: InteractionHand): InteractionResult {
        if (player.isShiftKeyDown && player is Insertable) {
            return extractFrom(player, player, level.isClientSide)
        }
        return super.use(level, player, hand)
    }

    override fun appendHoverText(
        stack: ItemStack,
        context: TooltipContext,
        display: TooltipDisplay,
        adder: Consumer<Component>,
        type: TooltipFlag
    ) {
        adder.accept(Component.translatable("item.justarod.retriever.hint").withStyle(ChatFormatting.GRAY))
        super.appendHoverText(stack, context, display, adder, type)
    }
}
