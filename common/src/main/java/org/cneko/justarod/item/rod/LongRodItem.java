package org.cneko.justarod.item.rod;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import org.cneko.justarod.JRIds;
import org.cneko.justarod.damage.JRDamageTypes;
import org.cneko.justarod.item.JRComponents;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

/*
其实可以插到顶了
 */
public class LongRodItem extends BothUsedItem {
    public LongRodItem() {
        super(JRIds.itemProps("long_rod").component(JRComponents.USED_TIME_MARK, 0).durability(2000).stacksTo(1));
    }

    @Override
    public EndRodInstructions getInstruction() {
        return EndRodInstructions.USE_ON_OTHER_INSERT;
    }

    @Override
    public boolean canAcceptEntity(ItemStack stack, Entity entity) {
        return true;
    }

    @Override
    public InteractionResult useOnSelf(ItemStack stack, @Nullable Level world, LivingEntity entity, int slot, boolean selected) {
        InteractionResult result = super.useOnSelf(stack, world, entity, slot, selected);
        if (result == InteractionResult.SUCCESS) {
            entity.hurt(JRDamageTypes.sexualExcitement(entity), 5.0f);
            if (entity instanceof Player player) {
                player.sendSystemMessage(Component.translatable("item.justarod.long_rod.already_top"));
            }
        }
        return result;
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
        adder.accept(Component.translatable("item.justarod.long_rod.tooltip"));
    }
}
