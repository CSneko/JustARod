package org.cneko.justarod.item.medical;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import org.cneko.justarod.client.gui.ScanType;
import org.cneko.justarod.entity.Pregnant;
import org.cneko.justarod.packet.XRayScanScreenPayload;

import java.util.function.Consumer;

/**
 * 腹部超声仪：右键扫描自己或对其他玩家右键，打开实时动态腹部 B 超界面。
 */
public class AbdomenScannerItem extends Item {

    public AbdomenScannerItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level world, Player user, InteractionHand hand) {
        if (!world.isClientSide() && user instanceof ServerPlayer serverPlayer) {
            world.playSound(null, serverPlayer.blockPosition(), SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.5f, 1.4f);
            ServerPlayNetworking.send(serverPlayer, new XRayScanScreenPayload(ScanType.ABDOMEN, serverPlayer.getId()));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player user, LivingEntity entity, InteractionHand hand) {
        if (!user.level().isClientSide() && user instanceof ServerPlayer serverPlayer && entity instanceof Pregnant) {
            user.level().playSound(null, entity.blockPosition(), SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.5f, 1.4f);
            ServerPlayNetworking.send(serverPlayer, new XRayScanScreenPayload(ScanType.ABDOMEN, entity.getId()));
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            TooltipContext context,
            TooltipDisplay display,
            Consumer<Component> adder,
            TooltipFlag type
    ) {
        adder.accept(Component.translatable("item.justarod.abdomen_scanner.hint").withStyle(ChatFormatting.GRAY));
        super.appendHoverText(stack, context, display, adder, type);
    }
}
