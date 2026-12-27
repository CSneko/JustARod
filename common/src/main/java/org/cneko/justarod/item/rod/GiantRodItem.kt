package org.cneko.justarod.item.rod
import org.cneko.justarod.JRIds

import org.cneko.justarod.spawnItemAtLocation

import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.TooltipFlag
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.ChatFormatting
import net.minecraft.network.chat.Component
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.level.Level
import org.cneko.justarod.effect.JREffects
import org.cneko.justarod.item.JRComponents

/*
事实上没人可以把这个塞进去，哪怕扩张有多厉害
 */
class GiantRodItem: OtherUsedItem(JRIds.itemProps("giant_rod").stacksTo(1).durability(1000).component(JRComponents.Companion.USED_TIME_MARK, 0)) {
    override fun canAcceptEntity(stack: ItemStack, entity: Entity): Boolean {
        return entity.type.equals(EntityType.ENDER_DRAGON)
    }

    override fun interactLivingEntity(
        stack: ItemStack,
        user: Player,
        entity: LivingEntity,
        hand: InteractionHand
    ): InteractionResult {
        if (!canAcceptEntity(stack, entity)) {
            if (!user.level().isClientSide) {
                user.sendOverlayMessage(Component.translatable("item.justarod.giant_rod.too_big").withStyle(ChatFormatting.RED))
            }
            return InteractionResult.FAIL
        }
        return useOnOther(stack, user.level(), user, entity)
    }

    override fun useOnOther(stack: ItemStack, world: Level?, user: Player, target: LivingEntity): InteractionResult {
        if (world?.isClientSide == true) return InteractionResult.SUCCESS
        if (super.useOnOther(stack, world, user, target) == InteractionResult.FAIL) {
            user.sendOverlayMessage(Component.translatable("item.justarod.giant_rod.too_big").withStyle(ChatFormatting.RED))
            return InteractionResult.FAIL
        }
        // 给目标实体高潮效果
        JREffects.ORGASM_EFFECT?.let {
            // 26.x：JREffects 已是 Holder，直接使用
            val orgasm = MobEffectInstance(it, 100, 0)
            target.addEffect(orgasm)
        }
        // 掉一颗龙蛋
        if (world?.isClientSide == false) {
            target.spawnItemAtLocation(Items.DRAGON_EGG)
        }
        return InteractionResult.SUCCESS
    }

    override fun getInstruction(): EndRodInstructions {
        return EndRodInstructions.USE_ON_OTHER_INSERT
    }

        override fun appendHoverText(
        stack: ItemStack,
        context: net.minecraft.world.item.Item.TooltipContext,
        display: net.minecraft.world.item.component.TooltipDisplay,
        adder: java.util.function.Consumer<Component>,
        type: TooltipFlag
    ) {
        super.appendHoverText(stack, context, display, adder, type)
        adder.accept(Component.translatable("item.justarod.giant_rod.tooltip"))
    }


}