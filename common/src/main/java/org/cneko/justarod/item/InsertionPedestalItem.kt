package org.cneko.justarod.item
import org.cneko.justarod.JRIds

import org.cneko.justarod.spawnItemAtLocation

import net.minecraft.ChatFormatting
import net.minecraft.sounds.SoundEvents
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.entity.SlotAccess
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.inventory.ClickAction
import org.cneko.justarod.item.JRComponents
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.context.UseOnContext
import net.minecraft.world.item.TooltipFlag
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.world.inventory.Slot
import net.minecraft.server.level.ServerPlayer
import net.minecraft.network.chat.Component
import net.minecraft.world.level.Level
// FIXME: wildcard util.* needs manual import splitting
import net.minecraft.core.BlockPos
import org.cneko.justarod.damage.JRDamageTypes
import org.cneko.justarod.entity.Insertable
import org.cneko.justarod.item.rod.SelfUsedItemInterface
import org.cneko.toneko.common.mod.items.BazookaItem.Ammunition

/*
趁着别人不注意，偷偷脱下她的胖次给她塞一个进去
你不会以为我是姛吧
emm.... 也行
 */
class InsertionPedestalItem:Item(JRIds.itemProps("insertion_pedestal").stacksTo(1)),Ammunition {

    private fun canLoadRod(candidate: ItemStack): Boolean =
        !candidate.isEmpty && candidate.item is SelfUsedItemInterface

    private fun tryUnloadToPlayer(player: Player, usingStack: ItemStack): Boolean {
        val givingStack = usingStack.getOrDefault(JRComponents.ROD_INSIDE, ItemStack.EMPTY)
        if (givingStack.isEmpty) return false
        val copy = givingStack.copy()
        usingStack.remove(JRComponents.ROD_INSIDE)
        if (!player.addItem(copy)) {
            player.spawnItemAtLocation(copy)
        }
        player.playSound(SoundEvents.BUNDLE_REMOVE_ONE, 0.8f, 1.0f)
        return true
    }

    /** 背包里右键叠放装填/取出：拿着自用型末地烛右键点底座装入；空光标右键点已装填底座取出。 */
    override fun overrideOtherStackedOnMe(
        stack: ItemStack,
        other: ItemStack,
        slot: Slot,
        action: ClickAction,
        player: Player,
        access: SlotAccess
    ): Boolean {
        if (action != ClickAction.SECONDARY) return false
        val current = stack.getOrDefault(JRComponents.ROD_INSIDE, ItemStack.EMPTY)
        if (other.isEmpty) {
            if (current.isEmpty) return false
            access.set(current.copy())
            stack.remove(JRComponents.ROD_INSIDE)
            player.playSound(SoundEvents.BUNDLE_REMOVE_ONE, 0.8f, 1.0f)
            return true
        }
        if (canLoadRod(other)) {
            val incoming = other.split(1)
            stack.set(JRComponents.ROD_INSIDE, incoming)
            if (!current.isEmpty) {
                if (other.isEmpty) {
                    access.set(current.copy())
                } else if (!player.addItem(current.copy())) {
                    player.drop(current.copy(), false)
                }
            }
            player.playSound(SoundEvents.BUNDLE_INSERT, 0.8f, 1.0f)
            return true
        }
        return false
    }

    /** 拿着底座在背包里右键点击自用型末地烛装入，或右键点击空格取出。 */
    override fun overrideStackedOnOther(
        stack: ItemStack,
        slot: Slot,
        action: ClickAction,
        player: Player
    ): Boolean {
        if (action != ClickAction.SECONDARY) return false
        val target = slot.item
        val current = stack.getOrDefault(JRComponents.ROD_INSIDE, ItemStack.EMPTY)
        if (target.isEmpty) {
            if (current.isEmpty || !slot.mayPlace(current)) return false
            slot.set(current.copy())
            stack.remove(JRComponents.ROD_INSIDE)
            player.playSound(SoundEvents.BUNDLE_REMOVE_ONE, 0.8f, 1.0f)
            return true
        }
        if (current.isEmpty && canLoadRod(target) && slot.mayPickup(player)) {
            val taken = slot.safeTake(1, 1, player)
            if (!taken.isEmpty) {
                stack.set(JRComponents.ROD_INSIDE, taken)
                player.playSound(SoundEvents.BUNDLE_INSERT, 0.8f, 1.0f)
                return true
            }
        }
        return false
    }

    // 26.x：参数改为非空
    override fun interactLivingEntity(stack: ItemStack, user: Player, entity: LivingEntity, hand: InteractionHand): InteractionResult {
        if (entity is Insertable && !user.level().isClientSide){
            // 已经在里面了哇，塞不进去啦
            if(entity.hasRodInside()){
                user.sendSystemMessage(Component.translatable("item.justarod.insertion_pedestal.already_has_rod"))
                return InteractionResult.FAIL
            }
            val rod: ItemStack = stack.getOrDefault(JRComponents.ROD_INSIDE, ItemStack.EMPTY)
            if (rod.isEmpty){
                // 什么也没有呢...
                user.sendSystemMessage(Component.translatable("item.justarod.insertion_pedestal.no_rod"))
                return InteractionResult.FAIL
            }
            // 插入
            entity.insertRod(user, stack)
            return InteractionResult.SUCCESS
        }
        return super.interactLivingEntity(stack, user, entity, hand)
    }

    /** 潜行右键空气或副手持末地烛装入/取出，不再局限于必须对着方块。 */
    override fun use(level: Level, player: Player, hand: InteractionHand): InteractionResult {
        val usingStack = player.getItemInHand(hand)
        if (hand == InteractionHand.MAIN_HAND) {
            val offhand = player.getItemInHand(InteractionHand.OFF_HAND)
            if (usingStack.getOrDefault(JRComponents.ROD_INSIDE, ItemStack.EMPTY).isEmpty && canLoadRod(offhand)) {
                if (!level.isClientSide) {
                    val incoming = offhand.split(1)
                    usingStack.set(JRComponents.ROD_INSIDE, incoming)
                    player.playSound(SoundEvents.BUNDLE_INSERT, 0.8f, 1.0f)
                    if (player is ServerPlayer) {
                        player.sendOverlayMessage(Component.translatable(
                            "item.justarod.insertion_pedestal.loaded",
                            Component.translatable(incoming.item.descriptionId)
                        ).withStyle(ChatFormatting.GREEN))
                    }
                }
                return InteractionResult.SUCCESS
            }
        }
        if (player.isShiftKeyDown && usingStack.has(JRComponents.ROD_INSIDE)) {
            if (!level.isClientSide) {
                tryUnloadToPlayer(player, usingStack)
            }
            return InteractionResult.SUCCESS
        }
        return super.use(level, player, hand)
    }

    override fun useOn(context: UseOnContext): InteractionResult {
        val player = context.player
        val usingStack = context.itemInHand
        if (player != null && player.isShiftKeyDown && usingStack.has(JRComponents.ROD_INSIDE)) {
            if (!context.level.isClientSide) {
                tryUnloadToPlayer(player, usingStack)
            }
            return InteractionResult.SUCCESS
        }
        return super.useOn(context)
    }

    override fun appendHoverText(
        stack: ItemStack,
        context: net.minecraft.world.item.Item.TooltipContext,
        display: net.minecraft.world.item.component.TooltipDisplay,
        adder: java.util.function.Consumer<Component>,
        type: TooltipFlag
    ) {
        super.appendHoverText(stack, context, display, adder, type)
        val rod = stack.getOrDefault(JRComponents.ROD_INSIDE, ItemStack.EMPTY)
        if (rod.isEmpty){
            adder.accept(Component.translatable("item.justarod.insertion_pedestal.no_rod").withStyle(ChatFormatting.GRAY))
            adder.accept(Component.translatable("item.justarod.insertion_pedestal.hint_load").withStyle(ChatFormatting.DARK_GRAY))
        } else {
            adder.accept(Component.translatable("item.justarod.insertion_pedestal.has_rod",Component.translatable(rod.item.descriptionId)).withStyle(ChatFormatting.LIGHT_PURPLE))
            rod.item.appendHoverText(rod,context,display,adder,type)
            adder.accept(Component.translatable("item.justarod.insertion_pedestal.hint_use").withStyle(ChatFormatting.DARK_GRAY))
        }
    }

    override fun hitOnEntity(shooter: LivingEntity?, target: LivingEntity?, bazooka: ItemStack?, ammo: ItemStack?) {
        if (target is Insertable && shooter is Player && !target.level().isClientSide){
            interactLivingEntity(ammo!!, shooter, target!!, InteractionHand.MAIN_HAND)
        }
    }

    override fun hitOnBlock(p0: LivingEntity?, p1: BlockPos?, p2: ItemStack?, p3: ItemStack?) {
    }

    override fun hitOnAir(p0: LivingEntity?, p1: BlockPos?, p2: ItemStack?, p3: ItemStack?) {
    }

    override fun getSpeed(p0: ItemStack?, p1: ItemStack?): Float {
        return 1f
    }

    override fun getMaxDistance(p0: ItemStack?, p1: ItemStack?): Float {
        return 30f
    }

    override fun getCooldownTicks(p0: ItemStack?, p1: ItemStack?): Int {
        return 20
    }
}

fun ServerPlayer.hasRodInside(): Boolean{
    return (this as Insertable).hasRodInside()
}
fun <T> T.insertRod(player: Player,pedestal: ItemStack): InteractionResult
        where T : LivingEntity, T : Insertable {
    this.rodInside = pedestal.getOrDefault(JRComponents.ROD_INSIDE, ItemStack.EMPTY)
    if (!player.isCreative) {
        pedestal.remove(JRComponents.ROD_INSIDE)
    }
    // 受伤（26.x：Entity#hurt(DamageSource,float) 移除，改用 hurtServer）
    val lvl = this.level()
    if (lvl is net.minecraft.server.level.ServerLevel) {
        this.hurtServer(lvl, JRDamageTypes.sexualExcitement(this), 4f)
    }
    (this as? net.minecraft.world.entity.player.Player)?.sendSystemMessage(Component.translatable("item.justarod.insertion_pedestal.insert_rod"))
    return InteractionResult.SUCCESS
}


private fun Item.getId(): String {
    return BuiltInRegistries.ITEM.getKey(this)?.path ?: ""
}
