package org.cneko.justarod.item.rod

import net.minecraft.core.component.DataComponents
import net.minecraft.world.item.enchantment.Enchantments
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.MoverType
import net.minecraft.world.effect.MobEffect
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.TooltipFlag
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.core.Holder
import net.minecraft.network.chat.Component
import net.minecraft.world.InteractionResult
import net.minecraft.ChatFormatting
import net.minecraft.world.InteractionHand
import net.minecraft.core.BlockPos
import net.minecraft.world.phys.Vec3
import net.minecraft.world.level.Level
import net.minecraft.server.level.ServerLevel
import org.cneko.justarod.JRAttributes
import org.cneko.justarod.damage.JRDamageTypes
import org.cneko.justarod.effect.JREffects
import org.cneko.justarod.entity.Insertable
import org.cneko.justarod.entity.Powerable
import org.cneko.justarod.item.JRComponents
import org.cneko.toneko.common.mod.items.BazookaItem.Ammunition
import kotlin.math.sqrt

/*
末地烛啊喵~♡ 我也想被大调查呀♡ 我也想和别人玩扣扣空间喵♡
 */
abstract class EndRodItem(properties: Properties) : Item(properties), EndRodItemInterface {
    override fun onUse(stack: ItemStack, world: Level?, entity: LivingEntity, slot: Int, selected: Boolean,times: Int) : InteractionResult{
        // 添加计数
        val count = stack.getOrDefault(JRComponents.Companion.USED_TIME_MARK, 0)
        stack.set(JRComponents.Companion.USED_TIME_MARK, count + times)

        return InteractionResult.SUCCESS
    }

        override fun appendHoverText(
        stack: ItemStack,
        context: net.minecraft.world.item.Item.TooltipContext,
        display: net.minecraft.world.item.component.TooltipDisplay,
        adder: java.util.function.Consumer<Component>,
        type: TooltipFlag
    ) {
        super.appendHoverText(stack, context, display, adder, type)
        // 将使用次数添加到tooltip中
        val markedCount: Int = stack?.getOrDefault(JRComponents.Companion.USED_TIME_MARK, 0)!!
        adder.accept(Component.translatable("item.justarod.end_rod.used_count", markedCount).withStyle(ChatFormatting.GREEN))
        adder.accept(Component.translatable("item.justarod.end_rod.owner", stack.getOrDefault(JRComponents.Companion.OWNER,"无")).withStyle(ChatFormatting.YELLOW))
    }

    override fun onCraftedBy(
        stack: ItemStack,
        player: Player
) {
        super.onCraftedBy(stack, player)
        stack?.set(JRComponents.Companion.OWNER, player?.name?.string)
    }
    /**
     * 已插入体内的末地烛每 tick 调用一次（由 [org.cneko.justarod.entity.Insertable.tickInside] 触发）。
     * 插入的末地烛不在背包里，不能靠 inventoryTick 的 slot 参数区分——背包格子传的也是 null。
     */
    open fun tickInserted(stack: ItemStack, world: Level?, entity: LivingEntity) {
    }

    abstract fun getInstruction(): EndRodInstructions

}

abstract class OtherUsedItem(properties: Properties):EndRodItem(properties), OtherUsedItemInterface {
    override fun appendHoverText(
        stack: ItemStack,
        context: net.minecraft.world.item.Item.TooltipContext,
        display: net.minecraft.world.item.component.TooltipDisplay,
        adder: java.util.function.Consumer<Component>,
        type: TooltipFlag
    ) {
        super.appendHoverText(stack, context, display, adder, type)
        adder.accept(Component.translatable("item.justarod.end_rod.hint_other").withStyle(ChatFormatting.DARK_GRAY))
    }

    override fun useOnOther(stack: ItemStack, world: Level?, user: Player, target: LivingEntity):InteractionResult{
        // 插入其它实体
        if (getInstruction() == EndRodInstructions.USE_ON_OTHER_INSERT){
            if (world?.isClientSide == true) return InteractionResult.SUCCESS
            // 从手上减少这根末地烛
            if (!user.hasInfiniteMaterials()) {
                stack.shrink(1)
            }
            if (world is ServerLevel) {
                target.hurtServer(world, JRDamageTypes.grass(user), 3f)
            }
            // TODO : 实现目标实体插入判断逻辑和取出的逻辑
            user.sendSystemMessage(Component.translatable("item.justarod.end_rod.insert_success"))
            return InteractionResult.SUCCESS
        }else if (getInstruction() == EndRodInstructions.USE_ON_OTHER_ATTACK){
            if (world?.isClientSide == true) return InteractionResult.SUCCESS
            // 攻击其它实体
            if (world is ServerLevel) {
                target.hurtServer(world, JRDamageTypes.grass(user), 1f)
            }
            return InteractionResult.SUCCESS
        }
        return InteractionResult.PASS
    }

    override fun interactLivingEntity(
        stack: ItemStack,
        user: Player,
        entity: LivingEntity,
        hand: InteractionHand
    ): InteractionResult {
        if (!canAcceptEntity(stack, entity)) return InteractionResult.FAIL
        return useOnOther(stack, user.level(), user, entity)
    }


}

open class SelfUsedItem(properties: Properties) : EndRodItem(properties), SelfUsedItemInterface {
        override fun appendHoverText(
        stack: ItemStack,
        context: net.minecraft.world.item.Item.TooltipContext,
        display: net.minecraft.world.item.component.TooltipDisplay,
        adder: java.util.function.Consumer<Component>,
        type: TooltipFlag
    ) {
        super.appendHoverText(stack, context, display, adder, type)
        val speed = this.getRodSpeed(stack)
        adder.accept(Component.translatable("item.justarod.end_rod.speed", speed).withStyle(ChatFormatting.LIGHT_PURPLE))
        adder.accept(Component.translatable("item.justarod.end_rod.hint_offhand").withStyle(ChatFormatting.DARK_GRAY))
    }
    override fun inventoryTick(
        stack: ItemStack,
        world: net.minecraft.server.level.ServerLevel,
        entity: net.minecraft.world.entity.Entity,
        slot: EquipmentSlot?
) {
        super.inventoryTick(stack, world, entity, slot)
        // 如果耐久为0或者实体不是LivingEntity，则不处理
        if(stack.damageValue == stack.maxDamage || entity !is LivingEntity) return

        val e:LivingEntity = entity

        // 只在服务端执行使用逻辑（效果/伤害/移动由服务端决定并同步给客户端）
        if (world?.isClientSide == true) return

        // 只有副手这一份才触发。
        // 以前这里还判断 slot == null，但背包格子传给 inventoryTick 的 slot 也是 null，
        // 于是背包里任何一颗末地烛都会自我使用；插入态改由 tickInserted 单独驱动。
        if (isHeldInOffhand(e, stack)) {
            // 减少一点耐久 (即使没耐久也不损坏)
            stack.damageValue++
            // 执行
            useOnSelf(stack, world, e, slot?.ordinal ?: -1, true)
        }

    }

    /** 已插入体内：由 Insertable 每 tick 调用。 */
    override fun tickInserted(stack: ItemStack, world: Level?, entity: LivingEntity) {
        if (stack.damageValue == stack.maxDamage) return
        stack.damageValue++
        useOnSelf(stack, world, entity, -1, true)
    }

    override fun getInstruction(): EndRodInstructions {
        return EndRodInstructions.USE_ON_SELF
    }

}

abstract class BothUsedItem(properties: Properties) : EndRodItem(properties),SelfUsedItemInterface, OtherUsedItemInterface {

        override fun appendHoverText(
        stack: ItemStack,
        context: net.minecraft.world.item.Item.TooltipContext,
        display: net.minecraft.world.item.component.TooltipDisplay,
        adder: java.util.function.Consumer<Component>,
        type: TooltipFlag
    ) {
        super.appendHoverText(stack, context, display, adder, type)
        val speed = this.getRodSpeed(stack)
        adder.accept(Component.translatable("item.justarod.end_rod.speed", speed).withStyle(ChatFormatting.LIGHT_PURPLE))
        adder.accept(Component.translatable("item.justarod.end_rod.hint_both").withStyle(ChatFormatting.DARK_GRAY))
    }
    override fun useOnOther(stack: ItemStack, world: Level?, user: Player, target: LivingEntity):InteractionResult{
        val instruction = getInstruction()
        // 插入其它实体
        if (instruction == EndRodInstructions.SELF_AND_OTHER_INSERT || instruction == EndRodInstructions.USE_ON_OTHER_INSERT){
            if (target !is Insertable) return InteractionResult.PASS
            if (world?.isClientSide == true) return InteractionResult.SUCCESS
            if (target.hasRodInside()) {
                user.sendOverlayMessage(
                    Component.translatable("item.justarod.insertion_pedestal.already_has_rod")
                        .withStyle(ChatFormatting.RED)
                )
                return InteractionResult.FAIL
            }
            target.rodInside = stack.copyWithCount(1)
            if (!user.hasInfiniteMaterials()) {
                stack.shrink(1)
            }
            if (world is ServerLevel) {
                target.hurtServer(world, user.damageSources().generic(), 3f)
            }
            user.sendOverlayMessage(Component.translatable("item.justarod.end_rod.insert_success").withStyle(ChatFormatting.GREEN))
            (target as? Player)?.sendSystemMessage(Component.translatable("item.justarod.insertion_pedestal.insert_rod"))
            return InteractionResult.SUCCESS
        }else if (instruction == EndRodInstructions.SELF_AND_OTHER_ATTACK || instruction == EndRodInstructions.USE_ON_OTHER_ATTACK){
            if (world?.isClientSide == true) return InteractionResult.SUCCESS
            // 攻击其它实体
            if (world is ServerLevel) {
                target.hurtServer(world, user.damageSources().generic(), 1f)
            }
            onUse(stack, world, user, -1, true, 1)
            return InteractionResult.SUCCESS
        }
        return InteractionResult.PASS
    }

    override fun interactLivingEntity(
        stack: ItemStack,
        user: Player,
        entity: LivingEntity,
        hand: InteractionHand
    ): InteractionResult {
        if (!canAcceptEntity(stack, entity)) return InteractionResult.FAIL
        return useOnOther(stack, user.level(), user, entity)
    }

    override fun inventoryTick(
        stack: ItemStack,
        world: net.minecraft.server.level.ServerLevel,
        entity: net.minecraft.world.entity.Entity,
        slot: EquipmentSlot?
) {
        super.inventoryTick(stack, world, entity, slot)

        // 如果耐久为0或者实体不是LivingEntity，则不处理
        if(stack.damageValue == stack.maxDamage || entity !is LivingEntity) return

        val e:LivingEntity = entity

        // 只在服务端执行使用逻辑（效果/伤害/移动由服务端决定并同步给客户端）
        if (world?.isClientSide == true) return

        // 只有副手这一份才触发（背包格子传的 slot 也是 null，不能用来判断插入态）。
        if (isHeldInOffhand(e, stack)) {
            // 减少一点耐久 (即使没耐久也不损坏)
            stack.damageValue++
            // 执行
            useOnSelf(stack, world, e, slot?.ordinal ?: -1, true)
        }

    }

    /** 已插入体内：由 Insertable 每 tick 调用。 */
    override fun tickInserted(stack: ItemStack, world: Level?, entity: LivingEntity) {
        if (stack.damageValue == stack.maxDamage) return
        stack.damageValue++
        useOnSelf(stack, world, entity, -1, true)
    }
}

/**
 * 给自己使用的末地烛接口
 */
interface SelfUsedItemInterface : EndRodItemInterface{
    /**
     * 使用末地烛
     * @param stack 使用的末地烛
     * @param world 使用的末地烛所在的世界
     * @param entity 使用的末地烛所在的实体
     * @param slot 使用的末地烛所在的槽位
     * @param selected 是否是选中的末地烛
     * @return 使用结果
     */
    fun useOnSelf(stack: ItemStack, world: Level?, entity: LivingEntity, slot: Int, selected: Boolean):InteractionResult{
        val speed = this.getRodSpeed(stack)
        if (this.canDamage(stack, speed)){
           this.damage(stack, speed, world)
        }else{
            return InteractionResult.FAIL
        }
        if (speed<=0){
            // 喵？
            return InteractionResult.FAIL
        }
        // 这个速度... 什么东西啊
        if (speed >= 10000) return InteractionResult.PASS
        onUse(stack, world, entity, slot, selected,speed)

        // 要... 要高潮了
        // 已有高潮效果时不再刷新，让它可以自然结束（避免无限高潮）
        if (!entity.hasEffect(JREffects.ORGASM_EFFECT)) {
            entity.addEffect(JREffects.ORGASM_EFFECT,100,sqrt(speed.toFloat()).toInt())
        }

        // 润滑还是得要的哦
        var lubricate = entity.getAttributeValue(JRAttributes.PLAYER_LUBRICATING)

        if (lubricate == 0.toDouble()) lubricate = 1.0

        // 最终的伤害指数
        val amount = speed / (lubricate)

        if (amount >=10){
            // 痛死了！！！
            entity.hurt(JRDamageTypes.sexualExcitement(entity), (amount*0.3).toFloat())
        }
        if (amount >= 100){
            // 被草飞了喵
            val random = world?.random
            entity.move(MoverType.SHULKER_BOX, Vec3((random?.nextFloat()?.times(1) ?: 0f).toDouble()*0.05,
                (random?.nextFloat()?.times(amount) ?: 0f).toDouble()*0.01, (random?.nextFloat()?.times(1) ?: 0f).toDouble()*0.05)
            )
        }

        // 要晕掉惹...
        if (entity is Powerable){
            entity.power = entity.power - 0.1
        }

        // TODO： 淫叫
        return InteractionResult.SUCCESS
    }
    fun getRodSpeed(stack: ItemStack?):Int{
        if (stack != null) return stack.components.getOrDefault(JRComponents.Companion.SPEED,1)
        return 1
    }
}

interface OtherUsedItemInterface: EndRodItemInterface,Ammunition{
    fun canAcceptEntity(stack :ItemStack,entity: Entity):Boolean
    fun useOnOther(stack: ItemStack, world: Level?, user: Player,target: LivingEntity):InteractionResult

    override fun getSpeed(p0: ItemStack?, p1: ItemStack?): Float {
        return 1f
    }

    override fun getCooldownTicks(p0: ItemStack?, p1: ItemStack?): Int {
        return 20
    }

    override fun getMaxDistance(p0: ItemStack?, p1: ItemStack?): Float {
        return 30f
    }

    override fun hitOnEntity(shooter: LivingEntity?, target: LivingEntity?, stack: ItemStack?, p3: ItemStack?) {
        if (shooter is Player){
            if (stack != null && target != null) {
                if (canAcceptEntity(stack, target)) {
                    useOnOther(stack, shooter.level(), shooter, target)
                }
            }
        }
    }

    override fun hitOnAir(p0: LivingEntity?, p1: BlockPos?, p2: ItemStack?, p3: ItemStack?) {
    }

    override fun hitOnBlock(p0: LivingEntity?, p1: BlockPos?, p2: ItemStack?, p3: ItemStack?) {
    }
}
interface EndRodItemInterface{
    /**
     * 使用末地烛
     * @param stack 使用的末地烛
     * @param world 使用的末地烛所在的世界
     * @param entity 使用的末地烛所在的实体
     * @param slot 使用的末地烛所在的槽位
     * @param selected 是否是选中的末地烛
     */
    fun onUse(stack: ItemStack, world: Level?, entity: LivingEntity, slot: Int, selected: Boolean, times: Int) : InteractionResult
    fun damage(stack: ItemStack, amount: Int, world: Level?) {
        stack.damageValue += getDamageAmount(stack, amount, world)
    }

    fun getDamageAmount(stack: ItemStack, amount: Int, world: Level?): Int {
        // 无法破坏
        if (stack.has(DataComponents.UNBREAKABLE)){
            return 0
        }
        // 获取物品上的耐久附魔等级
        // 26.x：lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(ResourceKey)
        val unbreakingLevel = world?.registryAccess()
            ?.lookupOrThrow(Registries.ENCHANTMENT)
            ?.getOrThrow(Enchantments.UNBREAKING)
            ?.let { stack.enchantments.getLevel(it) } ?: 0
        var total = 0
        // 遍历每一点潜在耐久损失，进行概率判定
        for (i in 1..amount) {
            // 计算损失耐久的概率
            val chance = 1.0 / (unbreakingLevel + 1)

            // 判断是否真正损失耐久
            if (Math.random() < chance) {
                total++
            }
        }
        return total
    }

    fun canDamage(stack: ItemStack, amount: Int):Boolean{
        return stack.damageValue+amount < stack.maxDamage
    }
}
enum class EndRodInstructions{
    USE_ON_SELF,
    USE_ON_OTHER_INSERT,
    USE_ON_OTHER_ATTACK,
    SELF_AND_OTHER_INSERT,
    SELF_AND_OTHER_ATTACK
}

/**
 * 这一份末地烛是不是正被拿在副手。
 * 用引用比较：ItemStack.equals 只比较物品与组件，背包里另一颗相同的烛也会被判为 true。
 */
fun isHeldInOffhand(entity: LivingEntity, stack: ItemStack): Boolean {
    if (entity.getItemInHand(InteractionHand.OFF_HAND) !== stack) return false
    val mainHand = entity.getItemInHand(InteractionHand.MAIN_HAND)
    if (mainHand.item is org.cneko.justarod.item.InsertionPedestalItem && !mainHand.has(JRComponents.ROD_INSIDE)) return false
    if (mainHand.item is org.cneko.justarod.item.electric.RemoteControlItem) return false
    return true
}


fun LivingEntity.addEffect(effect: MobEffect?, duration: Int, amplifier: Int) {
    effect?.let {
        // 使用注册表 Holder 而不是 Holder.direct：
        // 这样添加的效果与服务端同步给客户端的效果 key 一致，能正确合并/匹配
        this.addEffect(MobEffectInstance(BuiltInRegistries.MOB_EFFECT.wrapAsHolder(it), duration, amplifier))
    }
}
fun LivingEntity?.addEffect(effect: Holder<MobEffect>?, duration: Int, amplifier: Int) {
    if (effect == null) return
    this?.addEffect(MobEffectInstance(effect, duration, amplifier))
}
fun LivingEntity.hasEffect(effect: MobEffect?): Boolean {
    // 26.x：JREffects 已是 Holder，这里仅处理可能传入裸 MobEffect 的旧调用
    return effect?.let { this.hasEffect(BuiltInRegistries.MOB_EFFECT.wrapAsHolder(it)) } ?: false
}