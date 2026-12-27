package org.cneko.justarod.item.electric
import org.cneko.justarod.JRIds

import net.minecraft.ChatFormatting
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.SlotAccess
import net.minecraft.world.entity.player.Player
import net.minecraft.world.inventory.ClickAction
import net.minecraft.world.inventory.Slot
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.TooltipFlag
import net.minecraft.world.level.Level
import org.cneko.justarod.entity.Insertable
import org.cneko.justarod.item.JRComponents

/*
被别人远控会怎么样呢... 虽然咱没有过...
 */
class RemoteControlItem(properties: Properties): Item(JRIds.itemProps("remote_control").stacksTo(1)) {

    private fun bindRod(remote: ItemStack, rodStack: ItemStack, player: Player): Boolean {
        val rodItem = rodStack.item as? MultiModeSelfUsedElectricRodItem ?: return false
        val id = BuiltInRegistries.ITEM.getKey(rodItem)
        remote.set(JRComponents.BOUND_ITEM_ID, id)
        remote.set(JRComponents.MODE, rodItem.getMode(rodStack))
        player.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.7f, 1.3f)
        if (player is ServerPlayer) {
            player.sendOverlayMessage(Component.translatable(
                "item.justarod.remote_control.bound",
                Component.translatable(rodItem.descriptionId)
            ).withStyle(ChatFormatting.GREEN))
        }
        return true
    }

    /** 背包里右键：拿着多模式电动末地烛点击遥控器完成绑定 */
    override fun overrideOtherStackedOnMe(
        stack: ItemStack,
        other: ItemStack,
        slot: Slot,
        action: ClickAction,
        player: Player,
        access: SlotAccess
    ): Boolean {
        if (action != ClickAction.SECONDARY) return false
        return bindRod(stack, other, player)
    }

    /** 背包里右键：拿着遥控器点击多模式电动末地烛完成绑定 */
    override fun overrideStackedOnOther(
        stack: ItemStack,
        slot: Slot,
        action: ClickAction,
        player: Player
    ): Boolean {
        if (action != ClickAction.SECONDARY) return false
        return bindRod(stack, slot.item, player)
    }

    override fun use(world: Level, user: Player, hand: InteractionHand): InteractionResult {
        val stack = user.getItemInHand(hand)
        // 主手持遥控器、副手持多模式电动末地烛且潜行右键：快捷绑定
        if (hand == InteractionHand.MAIN_HAND && user.isShiftKeyDown) {
            val offhand = user.getItemInHand(InteractionHand.OFF_HAND)
            if (offhand.item is MultiModeSelfUsedElectricRodItem) {
                if (!world.isClientSide) {
                    bindRod(stack, offhand, user)
                }
                return InteractionResult.SUCCESS
            }
        }

        val id = stack.get(JRComponents.BOUND_ITEM_ID)
        val item = id?.let { BuiltInRegistries.ITEM.getValue(it) } as? MultiModeSelfUsedElectricRodItem
        if (item == null) {
            if (!world.isClientSide && user is ServerPlayer) {
                user.sendOverlayMessage(Component.translatable("item.justarod.remote_control.unbound_hint")
                    .withStyle(ChatFormatting.YELLOW))
            }
            return InteractionResult.FAIL
        }

        if (user.isShiftKeyDown) {
            if (!world.isClientSide) {
                item.switchMode(stack)
                if (user is ServerPlayer) {
                    user.sendOverlayMessage(Component.translatable(
                        "item.justarod.multi_mode_rods.current_mode",
                        item.getTranslatableMode(item.getMode(stack))
                    ).withStyle(ChatFormatting.LIGHT_PURPLE))
                }
            }
            return InteractionResult.SUCCESS
        } else {
            if (!world.isClientSide) {
                val targetMode = item.getMode(stack)
                val targets = world.getEntitiesOfClass(
                    LivingEntity::class.java,
                    user.boundingBox.inflate(10.0)
                ) { user.distanceTo(it) <= 10f }
                var switched = 0
                targets.forEach { target ->
                    val inside = (target as? Insertable)?.rodInside
                    if (inside != null && !inside.isEmpty && inside.item == item) {
                        if (item.setMode(inside, targetMode)) switched++
                    }
                    if (target !== user) {
                        val offhand = target.getItemInHand(InteractionHand.OFF_HAND)
                        if (!offhand.isEmpty && offhand.item == item) {
                            if (item.setMode(offhand, targetMode)) switched++
                        }
                    }
                }
                if (switched > 0) {
                    world.playSound(null, user.x, user.y, user.z, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.7f, 1.3f)
                }
                if (user is ServerPlayer) {
                    if (switched > 0) {
                        user.sendOverlayMessage(
                            Component.translatable(
                                "item.justarod.remote_control.triggered",
                                switched,
                                item.getTranslatableMode(targetMode)
                            ).withStyle(ChatFormatting.LIGHT_PURPLE)
                        )
                    } else {
                        user.sendOverlayMessage(
                            Component.translatable("item.justarod.remote_control.no_target")
                                .withStyle(ChatFormatting.GRAY)
                        )
                    }
                }
            }
            return InteractionResult.SUCCESS
        }
    }

    override fun appendHoverText(
        stack: ItemStack,
        context: net.minecraft.world.item.Item.TooltipContext,
        display: net.minecraft.world.item.component.TooltipDisplay,
        adder: java.util.function.Consumer<Component>,
        type: TooltipFlag
    ) {
        val item = stack.get(JRComponents.BOUND_ITEM_ID)?.let {
            BuiltInRegistries.ITEM.getValue(it)
        }
        if (item is MultiModeSelfUsedElectricRodItem){
            adder.accept(Component.translatable("item.justarod.remote_control.bound",
                Component.translatable(item.descriptionId)).withStyle(ChatFormatting.AQUA))
            val mode = item.getTranslatableMode(item.getMode(stack)).string
            adder.accept(Component.translatable("item.justarod.multi_mode_rods.current_mode", mode))
            adder.accept(Component.translatable("item.justarod.remote_control.use_hint").withStyle(ChatFormatting.GRAY))
            adder.accept(Component.translatable("item.justarod.multi_mode_rods.all_modes"))
            item.getModes(stack).forEach {
                adder.accept(item.getTranslatableMode(it))
            }
        } else {
            adder.accept(Component.translatable("item.justarod.remote_control.unbound_hint").withStyle(ChatFormatting.GRAY))
        }
        super.appendHoverText(stack, context, display, adder, type)
    }
}