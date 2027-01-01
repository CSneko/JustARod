package org.cneko.justarod.item.electric;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import org.cneko.justarod.item.JRComponents;

import java.util.List;
import java.util.function.Consumer;

/*
很智能的呢，多种模式任你选择~
 */
public abstract class MultiModeSelfUsedElectricRodItem extends SelfUsedElectricRodItem {
    public static final String MODE_OFF = "off";

    public MultiModeSelfUsedElectricRodItem(Properties properties) {
        super(properties);
    }

    public String getMode(ItemStack stack) {
        return stack.getOrDefault(JRComponents.MODE, this.getDefaultMode(stack));
    }

    public boolean setMode(ItemStack stack, String mode) {
        if (!getModes(stack).contains(mode)) return false;
        stack.set(JRComponents.MODE, mode);
        return true;
    }

    public String getDefaultMode(ItemStack stack) {
        return getModes(stack).getFirst();
    }

    public List<String> getModes(ItemStack stack) {
        return List.of("none");
    }

    public Component getTranslatableMode(String mode) {
        return Component.translatable("item.justarod.multi_mode_rods.mode." + mode);
    }

    public void switchMode(ItemStack stack) {
        List<String> modes = getModes(stack);
        String currentMode = getMode(stack);
        if (modes.contains(currentMode)) {
            String nextMode = modes.get((modes.indexOf(currentMode) + 1) % modes.size());
            stack.set(JRComponents.MODE, nextMode);
        } else {
            stack.set(JRComponents.MODE, getDefaultMode(stack));
        }
    }

    @Override
    public InteractionResult use(Level world, Player user, InteractionHand hand) {
        if (user.isShiftKeyDown()) {
            if (!world.isClientSide()) {
                ItemStack stack = user.getItemInHand(hand);
                switchMode(stack);
                world.playSound(null, user.getX(), user.getY(), user.getZ(), SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.6f, 1.2f);
                if (user instanceof ServerPlayer serverPlayer) {
                    serverPlayer.sendOverlayMessage(
                            Component.translatable(
                                    "item.justarod.multi_mode_rods.current_mode",
                                    getTranslatableMode(getMode(stack))
                            ).withStyle(ChatFormatting.LIGHT_PURPLE)
                    );
                }
            }
            return InteractionResult.SUCCESS;
        }
        return super.use(world, user, hand);
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            Item.TooltipContext context,
            TooltipDisplay display,
            Consumer<Component> adder,
            TooltipFlag type
    ) {
        super.appendHoverText(stack, context, display, adder, type);
        if (stack != null) {
            String mode = getTranslatableMode(getMode(stack)).getString();
            adder.accept(Component.translatable("item.justarod.multi_mode_rods.current_mode", mode));
            adder.accept(Component.translatable("item.justarod.multi_mode_rods.switch_mode"));
            adder.accept(Component.translatable("item.justarod.multi_mode_rods.all_modes"));
            for (String m : getModes(stack)) {
                adder.accept(getTranslatableMode(m));
            }
        }
    }
}
