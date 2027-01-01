package org.cneko.justarod.item.armor;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;
import org.cneko.justarod.JRUtil;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * 26.x 迁移说明：ArmorMaterial 变为 record（不再注册），ArmorItem 移除后
 * 由 Item.Properties#humanoidArmor 装配，装备资源使用 custom EquipmentAsset。
 */
public class JRArmorMaterials {
    public static final ArmorMaterial FIREWORKS_ROD_MATERIAL = create(
            "fireworks_rod",
            Map.of(
                    ArmorType.BOOTS, 1,
                    ArmorType.LEGGINGS, 1,
                    ArmorType.CHESTPLATE, 1,
                    ArmorType.HELMET, 1
            ),
            15,
            1,
            SoundEvents.ARMOR_EQUIP_NETHERITE,
            TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("c", "paper")),
            0f,
            0f
    );

    public static final ArmorMaterial PANTSU_MATERIAL = create(
            "pantsu",
            Map.of(
                    ArmorType.BOOTS, 1,
                    ArmorType.LEGGINGS, 3,
                    ArmorType.CHESTPLATE, 2,
                    ArmorType.HELMET, 1
            ),
            15,
            15,
            SoundEvents.ARMOR_EQUIP_LEATHER,
            TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("c", "wool")),
            0f,
            0f
    );

    public static final ArmorMaterial DIAPER_MATERIAL = create(
            "diaper",
            Map.of(
                    ArmorType.BOOTS, 1,
                    ArmorType.LEGGINGS, 4,
                    ArmorType.CHESTPLATE, 3,
                    ArmorType.HELMET, 1
            ),
            15,
            10,
            SoundEvents.ARMOR_EQUIP_LEATHER,
            TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("c", "wool")),
            0f,
            0f
    );

    private static ArmorMaterial create(
            String id,
            Map<ArmorType, Integer> defense,
            int durability,
            int enchantability,
            @Nullable Holder<SoundEvent> equipSound,
            TagKey<Item> repairTag,
            float toughness,
            float knockbackResistance
    ) {
        ResourceKey<EquipmentAsset> asset = ResourceKey.create(EquipmentAssets.ROOT_ID, JRUtil.rodId(id));
        return new ArmorMaterial(
                durability,
                defense,
                enchantability,
                equipSound != null ? equipSound : SoundEvents.ARMOR_EQUIP_GENERIC, // 26.x：SoundEvents 字段本身即 Holder.Reference
                toughness,
                knockbackResistance,
                repairTag,
                asset
        );
    }
}
