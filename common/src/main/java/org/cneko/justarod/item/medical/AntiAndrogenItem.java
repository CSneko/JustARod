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

public class AntiAndrogenItem extends MedicalItem {

    public AntiAndrogenItem(Properties properties) {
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

        // 1. 激素机制：增加外源阻断剂浓度，压制原生睾酮分泌
        // 按照之前 SlowTick 每次衰减 0.02 的设定，增加 50.0f 大约可以维持压制效果一整个 Minecraft 天 (24000 tick)
        pregnant.setExoBlocker(pregnant.getExoBlocker() + 50.0f);

        // 2. 药效生理反应
        if (target.getRandom().nextBoolean()) {
            // 抗雄会导致肌肉无力、疲惫，以及雄性冲动消退
            target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 20 * 60, 0));
            if (target instanceof Player targetPlayer) {
                targetPlayer.sendSystemMessage(Component.literal("§7你感觉到体内的某种躁动正在消退，取而代之的是一阵虚弱感..."));
            }
        }

        if (target.getRandom().nextBoolean()) {
            // 联动排尿系统：现实中的抗雄药（螺内酯）是强效利尿剂
            // 瞬间增加极多的尿意（约 8 分钟的尿量积累）
            pregnant.setUrination(pregnant.getUrination() + 20 * 60 * 8);
            if (target instanceof Player targetPlayer) {
                targetPlayer.sendSystemMessage(Component.literal("§e药效发作了，抗雄药的利尿副作用让你突然很想去洗手间..."));
            }
        } else {
            if (target instanceof Player targetPlayer) {
                targetPlayer.sendSystemMessage(Component.literal("§b大脑深处的燥热感被压制了，身体变得异常平静..."));
            }
        }
    }

    @Override
    public void consumeItem(Player user, LivingEntity target, ItemStack stack, InteractionHand hand) {
        if (!user.isCreative()) stack.shrink(1);
    }

    @Override
    public Optional<TooltipComponent> getTooltipImage(ItemStack stack) {
        return Optional.of(
                new ChemicalStructureTooltipData(Identifier.fromNamespaceAndPath("justarod", "textures/tooltip/spironolacton.png"))
        );
    }

    @Override
    public ActionMessages getSuccessMessages(Player user, LivingEntity target, ItemStack stack) {
        boolean isSelf = Objects.equals(user, target);
        return new ActionMessages(
                isSelf ? Component.literal("§a你服用了抗雄激素（阻断剂）。")
                        : Component.literal("§a你给 " + target.getDisplayName().getString() + " 摄入了抗雄激素。"),
                isSelf ? null : Component.literal("§b" + user.getDisplayName().getString() + " 给你摄入了阻断剂，你感觉身上的力气正在流失...")
        );
    }
}
