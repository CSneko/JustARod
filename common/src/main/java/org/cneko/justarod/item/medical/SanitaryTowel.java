package org.cneko.justarod.item.medical;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.cneko.justarod.config.JRConfig;
import org.cneko.justarod.entity.Pregnant;

import java.util.Objects;

public class SanitaryTowel extends MedicalItem {

    public SanitaryTowel(Properties properties) {
        super(properties);
    }

    // 舒适效果持续时间（分钟数可配置）
    private int getComfortDurationTicks() {
        return 20 * 60 * JRConfig.getSanitaryTowelComfortMinutes();
    }

    /**
     * 卫生巾只能由当前处于月经周期的玩家使用
     */
    @Override
    public boolean canApply(Player user, LivingEntity target, ItemStack stack, InteractionHand hand) {
        // 目标必须是处于正确周期阶段的玩家
        return target instanceof Pregnant p && p.isFemale()
                && p.getMenstruationCycle() == Pregnant.MenstruationCycle.MENSTRUATION;
    }

    /**
     * 提供无法使用的解释信息
     */
    @Override
    public Component getFailureMessage(Player user, LivingEntity target, ItemStack stack) {
        if (!(target instanceof Pregnant)) {
            return Component.literal("§c此物品只能对特定玩家使用。");
        }

        // 这是最可能的失败原因
        String message = Objects.equals(user, target) ? "§c你现在不需要使用这个。" : "§c对方现在不需要使用这个。";
        return Component.literal(message);
    }

    /**
     * 对目标施加舒适效果
     */
    @Override
    public void applyEffect(Player user, LivingEntity target, ItemStack stack, InteractionHand hand) {
        // 从canApply可知目标必定是Pregnant
        ((Pregnant) target).setMenstruationComfort(getComfortDurationTicks());
    }

    /**
     * 消耗一片卫生巾
     */
    @Override
    public void consumeItem(Player user, LivingEntity target, ItemStack stack, InteractionHand hand) {
        if (!user.isCreative()) {
            stack.shrink(1);
        }
    }

    /**
     * 使用成功后提供提示信息
     */
    @Override
    public ActionMessages getSuccessMessages(Player user, LivingEntity target, ItemStack stack) {
        boolean isSelf = Objects.equals(user, target);

        return new ActionMessages(
                isSelf ? Component.literal("§a你使用了卫生巾，感觉舒服多了。") : Component.literal("§a你为 " + target.getDisplayName().getString() + " 提供了卫生巾。"),
                isSelf ? null : Component.literal("§a" + user.getDisplayName().getString() + " 给了你一片卫生巾，你感觉舒服多了。")
        );
    }
}
