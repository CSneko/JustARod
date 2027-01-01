package org.cneko.justarod.item.armor;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import org.cneko.justarod.client.renderer.armor.RodArmorRenderer;
import org.cneko.toneko.common.mod.items.NekoArmor;
import org.jetbrains.annotations.Nullable;

/*
好玩嘿嘿
 */
public abstract class RodArmorItem<T extends RodArmorItem<T>> extends NekoArmor<T> {
    public RodArmorItem(ArmorMaterial material, Properties settings) {
        super(settings.humanoidArmor(material, ArmorType.CHESTPLATE));
    }

    @Override
    public Object getRenderer() {
        return new RodArmorRenderer<T>(getId());
    }

    public abstract String getId();

    @Override
    public void inventoryTick(
            ItemStack stack,
            ServerLevel world,
            Entity entity,
            @Nullable EquipmentSlot slot
    ) {
        // 降低耐久（胸口槽位）
        if (slot == EquipmentSlot.CHEST) {
            if (entity instanceof LivingEntity living) {
                stack.hurtAndBreak(1, living, EquipmentSlot.CHEST);
                onUse(stack, world, living, slot);
            }
        }
    }

    public void onUse(ItemStack stack, ServerLevel world, Entity entity, @Nullable EquipmentSlot slot) {
    }
}
