package org.cneko.justarod.item.medical;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.cneko.justarod.entity.Pregnant;

public class PenicillinItem extends MedicalItem {

    public PenicillinItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public boolean canApply(
            Player user,
            LivingEntity target,
            ItemStack stack,
            InteractionHand hand
    ) {
        return true;
    }

    @Override
    public Component getFailureMessage(
            Player user,
            LivingEntity target,
            ItemStack stack
    ) {
        return null;
    }

    @Override
    public void applyEffect(
            Player user,
            LivingEntity target,
            ItemStack stack,
            InteractionHand hand
    ) {
        Pregnant pregnant = (Pregnant) target;
        if (pregnant.getSyphilis() < 20 * 60 * 20 * 2) {
            pregnant.setSyphilis(0);
        }
    }

    @Override
    public void consumeItem(
            Player user,
            LivingEntity target,
            ItemStack stack,
            InteractionHand hand
    ) {
        stack.shrink(1);
    }

    @Override
    public ActionMessages getSuccessMessages(
            Player user,
            LivingEntity target,
            ItemStack stack
    ) {
        return null;
    }
}
