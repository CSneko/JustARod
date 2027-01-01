package org.cneko.justarod.item.medical;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.cneko.justarod.entity.Pregnant;

import java.util.Objects;

public class AidsVaccine extends MedicalItem {

    public AidsVaccine(Properties properties) {
        super(properties);
    }

    /**
     * 当目标为未免疫的生物（或玩家）时方可接种
     */
    @Override
    public boolean canApply(Player user, LivingEntity target, ItemStack stack, InteractionHand hand) {
        // 目标必须实现了 Pregnant 接口且未获得免疫力
        return target instanceof Pregnant p && !p.isImmune2Aids();
    }

    /**
     * 获取接种失败时的提示信息
     */
    @Override
    public Component getFailureMessage(Player user, LivingEntity target, ItemStack stack) {
        if (!(target instanceof Pregnant p)) {
            return Component.literal("§c此物品只能对特定生物使用。");
        }
        if (p.isImmune2Aids()) {
            String message = Objects.equals(user, target) ? "§c你已经接种过疫苗，获得了免疫力。" : "§c对方已经接种过疫苗了。";
            return Component.literal(message);
        }
        return Component.literal("§c无法使用。"); // 通用回退提示
    }

    /**
     * 施加免疫效果
     */
    @Override
    public void applyEffect(Player user, LivingEntity target, ItemStack stack, InteractionHand hand) {
        // 通过 canApply 已确认 target 是 Pregnant
        ((Pregnant) target).setImmune2Aids(true);
    }

    /**
     * 消耗疫苗剂量
     */
    @Override
    public void consumeItem(Player user, LivingEntity target, ItemStack stack, InteractionHand hand) {
        if (!user.isCreative()) {
            stack.shrink(1);
        }
    }

    /**
     * 获取接种成功的提示消息
     */
    @Override
    public ActionMessages getSuccessMessages(Player user, LivingEntity target, ItemStack stack) {
        boolean isSelf = Objects.equals(user, target);

        return new ActionMessages(
                isSelf ? Component.literal("§a你接种了艾滋病疫苗，现在你已获得免疫力。") : Component.literal("§a你为 " + target.getDisplayName().getString() + " 接种了艾滋病疫苗。"),
                isSelf ? null : Component.literal("§a" + user.getDisplayName().getString() + " 为你接种了艾滋病疫苗，你获得了免疫力。")
        );
    }
}
