package org.cneko.justarod.item.bdsm

import net.minecraft.ChatFormatting
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.server.level.ServerLevel
import net.minecraft.sounds.SoundEvents
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.level.Level
import net.minecraft.world.phys.Vec3
import org.cneko.justarod.entity.BDSMable

/*
被电击，齁哦哦哦♡ 好爽~~♡
哒... 哒咩！不...不要提高挡数了喵♡ 要受不了惹♡
 */
class ElectricShockController(properties: Properties): Item(properties) {
    override fun use(world: Level, user: Player, hand: InteractionHand): InteractionResult {
        if (world !is ServerLevel){
            return super.use(world, user, hand)
        }
        // 寻找附近16格的实体
        val nearbyEntities = user.level().getEntitiesOfClass(
            LivingEntity::class.java,
            user.boundingBox.inflate(16.0, 16.0, 16.0)
        ) {it is BDSMable && it.electricShock > 0}
        var shocked = 0
        for (entity in nearbyEntities) {
            // 触发电击
            entity.hurtServer(world, world.damageSources().magic(), 0.2f)
            // 跳起来
            entity.addDeltaMovement(Vec3(0.0, 0.5, 0.0))
            // 播放声音
            entity.level().playSound(
                null,
                entity.x,
                entity.y,
                entity.z,
                SoundEvents.LIGHTNING_BOLT_THUNDER,
                entity.soundSource,
                1.0f,
                1.0f
            )
            // 播放粒子
            world.sendParticles(
                ParticleTypes.ELECTRIC_SPARK,
                entity.x,
                entity.y + entity.bbHeight / 2.0,
                entity.z,
                10,
                0.0, 0.0, 0.0, 0.1
            )
            shocked++
        }
        if (shocked > 0) {
            user.cooldowns.addCooldown(user.getItemInHand(hand), 10)
            user.sendOverlayMessage(
                Component.translatable("item.justarod.electric_shock_controller.triggered", shocked)
                    .withStyle(ChatFormatting.YELLOW)
            )
            return InteractionResult.SUCCESS
        }
        user.sendOverlayMessage(
            Component.translatable("item.justarod.electric_shock_controller.no_target")
                .withStyle(ChatFormatting.GRAY)
        )
        return InteractionResult.FAIL
    }
}
