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

public class TestosteroneItem extends MedicalItem {

    public TestosteroneItem(Properties properties) {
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

        // 1. 激素机制：直接注入大量外源睾酮
        pregnant.setExoT(pregnant.getExoT() + 200.0f);

        // 2. 药效生理反应 (类固醇狂热)
        // 瞬间获得少量力量增益，呼应激素系统长期的 +攻击力 Buff
        target.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 20 * 30, 0));

        if (target.getRandom().nextBoolean()) {
            // 雄性激素导致代谢加快，容易饥饿
            target.addEffect(new MobEffectInstance(MobEffects.HUNGER, 20 * 60, 0));
            if (target instanceof Player targetPlayer) {
                targetPlayer.sendSystemMessage(Component.literal("§c一股暴躁的力量在体内横冲直撞，你感觉异常亢奋！"));
            }
        } else {
            if (target instanceof Player targetPlayer) {
                targetPlayer.sendSystemMessage(Component.literal("§6肌肉微微发热，你感觉充满力量。"));
            }
        }
    }

    @Override
    public Optional<TooltipComponent> getTooltipImage(ItemStack stack) {
        return Optional.of(
                new ChemicalStructureTooltipData(Identifier.fromNamespaceAndPath("justarod", "textures/tooltip/testosterone.png"))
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
                isSelf ? Component.literal("§a你使用了雄激素制剂。")
                        : Component.literal("§a你给 " + target.getDisplayName().getString() + " 摄入了雄激素。"),
                isSelf ? null : Component.literal("§6" + user.getDisplayName().getString() + " 给你摄入了雄激素，你感到烦躁且充满力量...")
        );
    }
}
