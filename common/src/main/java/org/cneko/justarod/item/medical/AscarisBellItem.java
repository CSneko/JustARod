package org.cneko.justarod.item.medical;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import org.cneko.justarod.ascaris.AscarisEntity;
import org.cneko.justarod.ascaris.AscarisHostController;
import org.cneko.justarod.ascaris.AscarisPoseState;
import org.cneko.justarod.sound.JRSounds;

import java.util.List;
import java.util.function.Consumer;

/**
 * 蛔虫小金铃：
 * - 空地右键：摇响清脆金铃，召回 64 格内自己驯服的粉白蛔虫娘并触发挥手打招呼（若附近无体外个体且体内有寄宿，直接唤出）；
 * - 空地 Shift+右键：温柔将体内寄宿的粉白蛔虫娘唤出体外；
 * - 对着已驯服的粉白蛔虫娘右键：触发/取消双人尾巴缠绕；Shift+右键：让她钻回你的体内共生寄宿！
 */
public class AscarisBellItem extends Item {

    public AscarisBellItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level world, Player user, InteractionHand hand) {
        if (!world.isClientSide() && world instanceof ServerLevel serverLevel) {
            if (user instanceof ServerPlayer sp && sp.isShiftKeyDown()) {
                if (AscarisHostController.hasHostedAscaris(sp)) {
                    AscarisHostController.summonFromHostBody(sp, false, false);
                    sp.getCooldowns().addCooldown(sp.getItemInHand(hand), 20);
                    return InteractionResult.SUCCESS;
                }
            }
            serverLevel.playSound(null, user.blockPosition(), JRSounds.ASCARIS_BELL, SoundSource.PLAYERS, 0.9f, 1.15f);
            List<AscarisEntity> nearby = serverLevel.getEntitiesOfClass(
                    AscarisEntity.class,
                    user.getBoundingBox().inflate(64.0),
                    a -> a.isAlive() && a.isTame() && a.isOwnedBy(user)
            );
            if (nearby.isEmpty()) {
                if (user instanceof ServerPlayer sp && AscarisHostController.hasHostedAscaris(sp)) {
                    AscarisHostController.summonFromHostBody(sp, false, false);
                } else if (user instanceof ServerPlayer sp) {
                    sp.sendOverlayMessage(Component.literal("§7叮铃~ 附近 64 格内没有回应你的粉白蛔虫娘。"));
                }
            } else {
                int called = 0;
                boolean fetched = false;
                for (AscarisEntity a : nearby) {
                    if (a.getPoseState() == AscarisPoseState.TAIL_WRAP) {
                        a.releaseTailWrap(false);
                    }
                    a.setOrderedToSit(false);
                    boolean wasDormant = a.isDormantDowned();
                    if (wasDormant || a.distanceToSqr(user) > 100.0) {
                        a.teleportTo(user.getX() + 1.1, user.getY(), user.getZ() + 1.1);
                    }
                    if (wasDormant) {
                        if (a.getHealth() < 6.0f) {
                            a.setHealth(6.0f);
                        }
                        a.wakeFromDormant(serverLevel, "bell");
                    }
                    // 若附近有卡在狭缝或角落的掉落物，摇铃时顺手派她用长尾卷回来！
                    if (!fetched) {
                        List<ItemEntity> drops = serverLevel.getEntitiesOfClass(
                                ItemEntity.class,
                                user.getBoundingBox().inflate(9.0),
                                d -> d.isAlive() && !d.getItem().isEmpty() && !AscarisEntity.isDewormer(d.getItem())
                        );
                        if (!drops.isEmpty() && a.tryFetchNearbyItem(serverLevel, drops.getFirst())) {
                            fetched = true;
                        }
                    }
                    a.playTransientPose(AscarisPoseState.WAVE, 56);
                    if (called == 0) {
                        a.playVoice(JRSounds.ASCARIS_VOICE_GREET, 0.9f, 36, true);
                    }
                    serverLevel.sendParticles(ParticleTypes.HEART, a.getX(), a.getY() + 1.2, a.getZ(), 5, 0.3, 0.2, 0.3, 0.02);
                    called++;
                }
                if (user instanceof ServerPlayer sp && !fetched) {
                    sp.sendOverlayMessage(Component.literal("§d叮铃~ 召回了 " + called + " 只粉白蛔虫娘！（对她右键可发动贴贴缠绕）"));
                }
            }
            user.getCooldowns().addCooldown(user.getItemInHand(hand), 20);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            TooltipContext context,
            TooltipDisplay display,
            Consumer<Component> adder,
            TooltipFlag type
    ) {
        adder.accept(Component.translatable("item.justarod.ascaris_bell.hint_air").withStyle(ChatFormatting.GRAY));
        adder.accept(Component.translatable("item.justarod.ascaris_bell.hint_entity").withStyle(ChatFormatting.DARK_GRAY));
        super.appendHoverText(stack, context, display, adder, type);
    }
}
