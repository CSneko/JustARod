package org.cneko.justarod.item.rod;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.fox.Fox;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.cneko.justarod.JRIds;
import org.cneko.justarod.item.JRComponents;

/*
其实用过之后味道是有点酸的，也会有点咸咸的，你要喜欢可以舔舔，虽然可能有点细菌，不过不是不能接受
（自己的就算了，毕竟... 不太好吃... 甚至有点难以下口）
 */
public class EatableRodItem extends SelfUsedItem {
    public EatableRodItem() {
        super(JRIds.itemProps("eatable_rod")
                .food(new FoodProperties.Builder().nutrition(1).saturationModifier(0.2f).build())
                .component(JRComponents.USED_TIME_MARK, 0)
                .durability(200));
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level world, LivingEntity user) {
        ItemStack itemStack = super.finishUsingItem(stack, world, user);
        if (!world.isClientSide()) {
            for (int i = 0; i <= 15; i++) {
                double d = user.getX() + (user.getRandom().nextDouble() - 0.5) * 16.0;
                // 26.x：minBuildHeight -> minY (getMinY)，logicalHeight -> getLogicalHeight()
                double e = Mth.clamp(
                        user.getY() + (double) (user.getRandom().nextInt(16) - 8),
                        (double) world.getMinY(),
                        (double) (world.getMinY() + world.getHeight() - 1)
                );
                double f = user.getZ() + (user.getRandom().nextDouble() - 0.5) * 16.0;
                if (user.isPassenger()) {
                    user.stopRiding();
                }

                if (user.randomTeleport(d, e, f, true)) {
                    SoundSource soundCategory;
                    SoundEvent soundEvent;
                    if (user instanceof Fox) {
                        soundEvent = SoundEvents.FOX_TELEPORT;
                        soundCategory = SoundSource.NEUTRAL;
                    } else {
                        soundEvent = SoundEvents.CHORUS_FRUIT_TELEPORT;
                        soundCategory = SoundSource.PLAYERS;
                    }

                    world.playSound((Entity) null, user.getX(), user.getY(), user.getZ(), soundEvent, soundCategory);
                    user.resetFallDistance();
                    break;
                }
            }

            if (user instanceof Player playerEntity) {
                playerEntity.getCooldowns().addCooldown(stack, 20);
            }
        }

        return itemStack;
    }
}
