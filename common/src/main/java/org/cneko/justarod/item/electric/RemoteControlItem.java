package org.cneko.justarod.item.electric;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import org.cneko.justarod.JRIds;
import org.cneko.justarod.entity.Insertable;
import org.cneko.justarod.item.JRComponents;

import java.util.List;
import java.util.function.Consumer;

/*
被别人远控会怎么样呢... 虽然咱没有过...
 */
public class RemoteControlItem extends Item {
    public RemoteControlItem(Properties properties) {
        super(JRIds.itemProps("remote_control").stacksTo(1));
    }

    private boolean bindRod(ItemStack remote, ItemStack rodStack, Player player) {
        if (!(rodStack.getItem() instanceof MultiModeSelfUsedElectricRodItem rodItem)) return false;
        Identifier id = BuiltInRegistries.ITEM.getKey(rodItem);
        remote.set(JRComponents.BOUND_ITEM_ID, id);
        remote.set(JRComponents.MODE, rodItem.getMode(rodStack));
        player.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.7f, 1.3f);
        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.sendOverlayMessage(Component.translatable(
                    "item.justarod.remote_control.bound",
                    Component.translatable(rodItem.getDescriptionId())
            ).withStyle(ChatFormatting.GREEN));
        }
        return true;
    }

    /** 背包里右键：拿着多模式电动末地烛点击遥控器完成绑定 */
    @Override
    public boolean overrideOtherStackedOnMe(
            ItemStack stack,
            ItemStack other,
            Slot slot,
            ClickAction action,
            Player player,
            SlotAccess access
    ) {
        if (action != ClickAction.SECONDARY) return false;
        return bindRod(stack, other, player);
    }

    /** 背包里右键：拿着遥控器点击多模式电动末地烛完成绑定 */
    @Override
    public boolean overrideStackedOnOther(
            ItemStack stack,
            Slot slot,
            ClickAction action,
            Player player
    ) {
        if (action != ClickAction.SECONDARY) return false;
        return bindRod(stack, slot.getItem(), player);
    }

    @Override
    public InteractionResult use(Level world, Player user, InteractionHand hand) {
        ItemStack stack = user.getItemInHand(hand);
        // 主手持遥控器、副手持多模式电动末地烛且潜行右键：快捷绑定
        if (hand == InteractionHand.MAIN_HAND && user.isShiftKeyDown()) {
            ItemStack offhand = user.getItemInHand(InteractionHand.OFF_HAND);
            if (offhand.getItem() instanceof MultiModeSelfUsedElectricRodItem) {
                if (!world.isClientSide()) {
                    bindRod(stack, offhand, user);
                }
                return InteractionResult.SUCCESS;
            }
        }

        Identifier id = stack.get(JRComponents.BOUND_ITEM_ID);
        Item rawItem = id != null ? BuiltInRegistries.ITEM.getValue(id) : null;
        if (!(rawItem instanceof MultiModeSelfUsedElectricRodItem item)) {
            if (!world.isClientSide() && user instanceof ServerPlayer serverPlayer) {
                serverPlayer.sendOverlayMessage(Component.translatable("item.justarod.remote_control.unbound_hint")
                        .withStyle(ChatFormatting.YELLOW));
            }
            return InteractionResult.FAIL;
        }

        if (user.isShiftKeyDown()) {
            if (!world.isClientSide()) {
                item.switchMode(stack);
                if (user instanceof ServerPlayer serverPlayer) {
                    serverPlayer.sendOverlayMessage(Component.translatable(
                            "item.justarod.multi_mode_rods.current_mode",
                            item.getTranslatableMode(item.getMode(stack))
                    ).withStyle(ChatFormatting.LIGHT_PURPLE));
                }
            }
            return InteractionResult.SUCCESS;
        } else {
            if (!world.isClientSide()) {
                String targetMode = item.getMode(stack);
                List<LivingEntity> targets = world.getEntitiesOfClass(
                        LivingEntity.class,
                        user.getBoundingBox().inflate(10.0),
                        it -> user.distanceTo(it) <= 10f
                );
                int switched = 0;
                for (LivingEntity target : targets) {
                    if (target instanceof Insertable insertable) {
                        ItemStack inside = insertable.getRodInside();
                        if (inside != null && !inside.isEmpty() && inside.getItem() == item) {
                            if (item.setMode(inside, targetMode)) switched++;
                        }
                    }
                    if (target != user) {
                        ItemStack offhand = target.getItemInHand(InteractionHand.OFF_HAND);
                        if (!offhand.isEmpty() && offhand.getItem() == item) {
                            if (item.setMode(offhand, targetMode)) switched++;
                        }
                    }
                }
                if (switched > 0) {
                    world.playSound(null, user.getX(), user.getY(), user.getZ(), SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.7f, 1.3f);
                }
                if (user instanceof ServerPlayer serverPlayer) {
                    if (switched > 0) {
                        serverPlayer.sendOverlayMessage(
                                Component.translatable(
                                        "item.justarod.remote_control.triggered",
                                        switched,
                                        item.getTranslatableMode(targetMode)
                                ).withStyle(ChatFormatting.LIGHT_PURPLE)
                        );
                    } else {
                        serverPlayer.sendOverlayMessage(
                                Component.translatable("item.justarod.remote_control.no_target")
                                        .withStyle(ChatFormatting.GRAY)
                        );
                    }
                }
            }
            return InteractionResult.SUCCESS;
        }
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            Item.TooltipContext context,
            TooltipDisplay display,
            Consumer<Component> adder,
            TooltipFlag type
    ) {
        Identifier id = stack.get(JRComponents.BOUND_ITEM_ID);
        Item item = id != null ? BuiltInRegistries.ITEM.getValue(id) : null;
        if (item instanceof MultiModeSelfUsedElectricRodItem multiItem) {
            adder.accept(Component.translatable("item.justarod.remote_control.bound",
                    Component.translatable(multiItem.getDescriptionId())).withStyle(ChatFormatting.AQUA));
            String mode = multiItem.getTranslatableMode(multiItem.getMode(stack)).getString();
            adder.accept(Component.translatable("item.justarod.multi_mode_rods.current_mode", mode));
            adder.accept(Component.translatable("item.justarod.remote_control.use_hint").withStyle(ChatFormatting.GRAY));
            adder.accept(Component.translatable("item.justarod.multi_mode_rods.all_modes"));
            for (String m : multiItem.getModes(stack)) {
                adder.accept(multiItem.getTranslatableMode(m));
            }
        } else {
            adder.accept(Component.translatable("item.justarod.remote_control.unbound_hint").withStyle(ChatFormatting.GRAY));
        }
        super.appendHoverText(stack, context, display, adder, type);
    }
}
