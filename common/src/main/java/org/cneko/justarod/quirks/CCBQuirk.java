package org.cneko.justarod.quirks;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import org.cneko.justarod.effect.JREffects;
import org.cneko.toneko.common.mod.entities.INeko;

// 不好吃
public class CCBQuirk extends JRDefaultQuirk {
    public CCBQuirk() {
        super("ccb");
    }

    @Override
    public int getInteractionValue() {
        return 1;
    }

    @Override
    public InteractionResult onInteractionOther(
            Player player,
            Level level,
            InteractionHand hand,
            INeko other,
            EntityHitResult hitResult
    ) {
        if (other == null) {
            return InteractionResult.FAIL;
        }
        LivingEntity entity = other.getEntity();
        if (entity == null) {
            return InteractionResult.FAIL;
        }
        ItemStack legs = entity.getItemBySlot(EquipmentSlot.LEGS);
        if (legs != null && !legs.isEmpty()) {
            return InteractionResult.FAIL;
        } else {
            // 创建水滴粒子
            RandomSource random = level != null ? level.getRandom() : null;
            if (random != null && random.nextInt(5) == 0) {
                level.addParticle(
                        ParticleTypes.RAIN,
                        entity.getX(),
                        entity.getY(),
                        entity.getZ(),
                        0.0,
                        0.01,
                        0.0
                );
            }
            // 1/10给予对方1s的高超效果
            if (random != null && random.nextInt(10) == 0) {
                entity.addEffect(new MobEffectInstance(JREffects.ORGASM_EFFECT, 20, 0));
            }
            // 显示提示
            if (player instanceof ServerPlayer serverPlayer) {
                serverPlayer.sendSystemMessage(
                        Component.translatable("quirk.toneko.ccb.user.success", entity.getName())
                                .withStyle(ChatFormatting.LIGHT_PURPLE)
                );
            }
            if (entity instanceof ServerPlayer targetPlayer) {
                targetPlayer.sendSystemMessage(
                        Component.translatable("quirk.toneko.ccb.neko.success", player != null ? player.getName() : Component.empty())
                                .withStyle(ChatFormatting.LIGHT_PURPLE)
                );
            }
        }
        return super.onInteractionOther(player, level, hand, other, hitResult);
    }
}
