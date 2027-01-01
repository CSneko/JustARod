package org.cneko.justarod.item.bdsm;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.cneko.justarod.entity.BDSMable;

import java.util.List;

/*
被电击，齁哦哦哦♡ 好爽~~♡
哒... 哒咩！不...不要提高挡数了喵♡ 要受不了惹♡
 */
public class ElectricShockController extends Item {
    public ElectricShockController(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level world, Player user, InteractionHand hand) {
        if (!(world instanceof ServerLevel serverLevel)) {
            return super.use(world, user, hand);
        }
        // 寻找附近16格的实体
        List<LivingEntity> nearbyEntities = user.level().getEntitiesOfClass(
                LivingEntity.class,
                user.getBoundingBox().inflate(16.0, 16.0, 16.0),
                it -> it instanceof BDSMable bdsm && bdsm.getElectricShock() > 0
        );
        int shocked = 0;
        for (LivingEntity entity : nearbyEntities) {
            // 触发电击
            entity.hurtServer(serverLevel, serverLevel.damageSources().magic(), 0.2f);
            // 跳起来
            entity.addDeltaMovement(new Vec3(0.0, 0.5, 0.0));
            // 播放声音
            entity.level().playSound(
                    null,
                    entity.getX(),
                    entity.getY(),
                    entity.getZ(),
                    SoundEvents.LIGHTNING_BOLT_THUNDER,
                    entity.getSoundSource(),
                    1.0f,
                    1.0f
            );
            // 播放粒子
            serverLevel.sendParticles(
                    ParticleTypes.ELECTRIC_SPARK,
                    entity.getX(),
                    entity.getY() + entity.getBbHeight() / 2.0,
                    entity.getZ(),
                    10,
                    0.0, 0.0, 0.0, 0.1
            );
            shocked++;
        }
        if (shocked > 0) {
            user.getCooldowns().addCooldown(user.getItemInHand(hand), 10);
            user.sendOverlayMessage(
                    Component.translatable("item.justarod.electric_shock_controller.triggered", shocked)
                            .withStyle(ChatFormatting.YELLOW)
            );
            return InteractionResult.SUCCESS;
        }
        user.sendOverlayMessage(
                Component.translatable("item.justarod.electric_shock_controller.no_target")
                        .withStyle(ChatFormatting.GRAY)
        );
        return InteractionResult.FAIL;
    }
}
