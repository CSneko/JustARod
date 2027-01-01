package org.cneko.justarod.quirks;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import org.cneko.justarod.effect.JREffects;
import org.cneko.justarod.entity.Pregnant;
import org.cneko.toneko.common.mod.entities.INeko;

public class YuriQuirk extends JRDefaultQuirk {
    public YuriQuirk() {
        super("yuri");
    }

    @Override
    public int getInteractionValue() {
        return 2;
    }

    @Override
    public InteractionResult onInteractionOther(
            Player player,
            Level level,
            InteractionHand hand,
            INeko other,
            EntityHitResult hitResult
    ) {
        LivingEntity entity = other != null ? other.getEntity() : null;

        if (entity == null || player == null || level == null || hand == null) {
            return super.onInteractionOther(player, level, hand, other, hitResult);
        }

        // 1. 如果是副手，直接给父类处理，不触发贴贴
        if (hand != InteractionHand.MAIN_HAND) {
            return super.onInteractionOther(player, level, hand, other, hitResult);
        }

        // 2. 如果手里拿着物品，也直接交给父类，保证物品交互能正常触发
        if (!player.getItemInHand(hand).isEmpty()) {
            return super.onInteractionOther(player, level, hand, other, hitResult);
        }

        // —— 走到这里，说明是【主手】且是【空手】 ——

        // 3. 核心判定：双方必须都是百合
        if (player instanceof Pregnant playerPregnant
                && entity instanceof Pregnant nekoPregnant
                && playerPregnant.isYuri()
                && nekoPregnant.isYuri()) {

            // 仅在服务端执行核心逻辑
            if (!level.isClientSide() && level instanceof ServerLevel serverLevel) {
                // 播粒子
                serverLevel.sendParticles(ParticleTypes.HEART, entity.getX(), entity.getY() + 1.0, entity.getZ(), 5, 0.5, 0.5, 0.5, 0.1);
                serverLevel.sendParticles(ParticleTypes.HEART, player.getX(), player.getY() + 1.0, player.getZ(), 5, 0.5, 0.5, 0.5, 0.1);

                // 给BUFF
                entity.addEffect(new MobEffectInstance(JREffects.LILY_PHEROMONE_EFFECT, 20 * 5, 0));
                player.addEffect(new MobEffectInstance(JREffects.LILY_PHEROMONE_EFFECT, 20 * 5, 0));

                // 发送提示文本
                if (player instanceof ServerPlayer serverPlayer) {
                    String msgKey = "你与 " + entity.getName().getString() + " 贴贴了!";
                    serverPlayer.sendSystemMessage(Component.literal(msgKey).withStyle(ChatFormatting.LIGHT_PURPLE));
                }
                if (entity instanceof ServerPlayer targetPlayer) {
                    String msgKey = "你与 " + player.getName().getString() + " 贴贴了!";
                    targetPlayer.sendSystemMessage(Component.literal(msgKey).withStyle(ChatFormatting.LIGHT_PURPLE));
                }
            }

            return InteractionResult.SUCCESS;
        }

        // 4. 不满足百合条件，交给父类兜底
        return super.onInteractionOther(player, level, hand, other, hitResult);
    }
}
