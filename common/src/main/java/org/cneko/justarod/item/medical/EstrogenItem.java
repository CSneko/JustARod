package org.cneko.justarod.item.medical;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import org.cneko.justarod.entity.Pregnant;
import org.cneko.justarod.item.tooltip.ChemicalStructureTooltipData;

import java.util.Objects;
import java.util.Optional;

public class EstrogenItem extends MedicalItem {

    public EstrogenItem(Properties properties) {
        super(properties);
    }

    @Override
    public boolean canApply(Player user, LivingEntity target, ItemStack stack, InteractionHand hand) {
        return target instanceof Pregnant;
    }

    @Override
    public Component getFailureMessage(Player user, LivingEntity target, ItemStack stack) {
        return Component.empty();
    }

    @Override
    public void applyEffect(Player user, LivingEntity target, ItemStack stack, InteractionHand hand) {
        Pregnant pregnant = (Pregnant) target;

        // 1. 激素机制：直接注入大量外源雌二醇
        pregnant.setExoE2(pregnant.getExoE2() + 150.0f);

        // 2. 药效生理反应
        if (target.getRandom().nextBoolean()) {
            // 激素冲击带来的晕眩/恶心
            target.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 120, 0));
        }
        if (target.getRandom().nextBoolean()) {
            // 胸部发育/胀痛感
            target.hurt(target.level().damageSources().magic(), 1.0f);
            if (target instanceof Player targetPlayer) {
                targetPlayer.sendSystemMessage(Component.literal("§d你感觉胸口传来一阵胀痛，身体变得异常敏感..."));
            }
        } else {
            if (target instanceof Player targetPlayer) {
                targetPlayer.sendSystemMessage(Component.literal("§d一股温热的感觉流遍全身..."));
            }
        }
    }

    @Override
    public Optional<TooltipComponent> getTooltipImage(ItemStack stack) {
        return Optional.of(
                new ChemicalStructureTooltipData(Identifier.fromNamespaceAndPath("justarod", "textures/tooltip/estradiol.png"))
        );
    }

    @Override
    public void consumeItem(Player user, LivingEntity target, ItemStack stack, InteractionHand hand) {
        if (!user.isCreative()) stack.shrink(1);
    }

    @Override
    public ActionMessages getSuccessMessages(Player user, LivingEntity target, ItemStack stack) {
        boolean isSelf = Objects.equals(user, target);
        return new ActionMessages(
                isSelf ? Component.literal("§a你使用了雌激素制剂。")
                        : Component.literal("§a你给 " + target.getDisplayName().getString() + " 摄入了雌激素。"),
                isSelf ? null : Component.literal("§d" + user.getDisplayName().getString() + " 给你摄入了雌激素，你感觉体温在升高...")
        );
    }
}
