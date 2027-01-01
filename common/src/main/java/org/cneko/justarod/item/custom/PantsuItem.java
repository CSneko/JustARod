package org.cneko.justarod.item.custom;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import org.cneko.justarod.item.JRComponents;
import org.cneko.justarod.item.JRComponents.PantsuState;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/*
嗯... 好变态，偷人家胖次
 */
public class PantsuItem extends Item {
    public PantsuItem(ArmorMaterial material, Properties properties) {
        super(properties.humanoidArmor(material, ArmorType.LEGGINGS));
    }

    // 26.x：inventoryTick 签名调整
    @Override
    public void inventoryTick(
            ItemStack stack,
            ServerLevel world,
            Entity entity,
            @Nullable EquipmentSlot slot
    ) {
        // 仅在服务端运行逻辑
        if (!world.isClientSide() && entity instanceof LivingEntity living) {
            if (living.getItemBySlot(EquipmentSlot.LEGS) == stack) {
                if (!stack.has(JRComponents.OWNER)) {
                    String ownerName = living.getName().getString();
                    stack.set(JRComponents.OWNER, ownerName);
                }
            }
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
        super.appendHoverText(stack, context, display, adder, type);
        List<Component> tooltips = new ArrayList<>();

        String ownerName = stack.get(JRComponents.OWNER);
        if (ownerName != null && !ownerName.isEmpty()) {
            tooltips.add(Component.translatable("tooltip.justarod.pantsu.owner", ownerName).withStyle(ChatFormatting.GOLD));
        }

        PantsuState state = stack.getOrDefault(JRComponents.PANTSU_STATE, PantsuState.CLEAN);
        if (state != PantsuState.CLEAN) {
            tooltips.add(Component.translatable(state.getTranslationKey()).withStyle(ChatFormatting.RED));
        }

        for (Component t : tooltips) {
            adder.accept(t);
        }
    }
}
