package org.cneko.justarod.item.armor;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.component.Fireworks;
import org.cneko.justarod.JRIds;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/*
我嘞个豆~~~~~~~~~~~~~
 */
public class FireworksRodItem extends RodArmorItem<FireworksRodItem> {
    public static final String ID = "fireworks_rod";

    public FireworksRodItem() {
        super(JRArmorMaterials.FIREWORKS_ROD_MATERIAL, JRIds.itemProps("fireworks_rod").stacksTo(1).durability(1000));
    }

    @Override
    public String getId() {
        return ID;
    }

    @Override
    public void inventoryTick(
            ItemStack stack,
            ServerLevel world,
            Entity entity,
            @Nullable EquipmentSlot slot
    ) {
        super.inventoryTick(stack, world, entity, slot);
    }

    @Override
    public void onUse(ItemStack stack, ServerLevel world, Entity entity, @Nullable EquipmentSlot slot) {
        super.onUse(stack, world, entity, slot);
        if (entity instanceof Player player) {
            // 1/5的概率放一个烟花
            if (player.getRandom().nextInt(5) == 0) {
                ItemStack rocket = Items.FIREWORK_ROCKET.getDefaultInstance();
                rocket.set(DataComponents.FIREWORKS, new Fireworks(60, List.of(
                        new FireworkExplosion(
                                FireworkExplosion.Shape.STAR,
                                new IntArrayList(List.of(0xDC143C, 0xFFD700, 0xFFE4E1)),
                                new IntArrayList(List.of(0xDB7093, 0xFFF8DC, 0xC0C0C0)),
                                true,
                                true
                        )
                )));
                world.addFreshEntity(new FireworkRocketEntity(world, rocket, player));
            }
        }
    }
}
