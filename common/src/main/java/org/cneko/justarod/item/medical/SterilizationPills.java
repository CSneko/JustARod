package org.cneko.justarod.item.medical;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import org.cneko.justarod.entity.Pregnant;

import java.util.Objects;
import java.util.function.Consumer;

public class SterilizationPills extends MedicalItem {

    public SterilizationPills(Properties properties) {
        super(properties);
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
        adder.accept(Component.literal("§c请谨慎使用！！！"));
        adder.accept(Component.literal("§c你没有悔改的机会！！！"));
    }

    /**
     * 检查是否可以进行绝育
     */
    @Override
    public boolean canApply(Player user, LivingEntity target, ItemStack stack, InteractionHand hand) {
        // 目标必须是玩家且尚未绝育
        return target instanceof Pregnant p && !p.isSterilization();
    }

    /**
     * 获取失败时的消息
     */
    @Override
    public Component getFailureMessage(Player user, LivingEntity target, ItemStack stack) {
        if (!(target instanceof Pregnant p)) {
            return Component.literal("§c只能对玩家使用！");
        }
        if (p.isSterilization()) {
            return Objects.equals(user, target) ? Component.literal("§c你已经绝育了！") : Component.literal("§c对方已经绝育了！");
        }
        return Component.literal("§c无法使用。"); // 默认失败消息
    }

    /**
     * 执行绝育效果
     */
    @Override
    public void applyEffect(Player user, LivingEntity target, ItemStack stack, InteractionHand hand) {
        if (target instanceof Pregnant p) {
            p.setSterilization(true);
        }
    }

    /**
     * 消耗一粒药丸
     */
    @Override
    public void consumeItem(Player user, LivingEntity target, ItemStack stack, InteractionHand hand) {
        if (!user.isCreative()) {
            stack.shrink(1);
        }
    }

    /**
     * 获取成功时的消息
     */
    @Override
    public ActionMessages getSuccessMessages(Player user, LivingEntity target, ItemStack stack) {
        boolean isSelf = Objects.equals(user, target);

        if (isSelf) {
            return new ActionMessages(
                    Component.literal("§c你绝育了！"),
                    null,
                    Component.literal("§c你将无法再次怀孕！"),
                    null
            );
        } else {
            return new ActionMessages(
                    Component.literal("§a已为对方进行绝育！"),
                    Component.literal("§c你被绝育了！"),
                    null,
                    Component.literal("§c你将无法再次怀孕！")
            );
        }
    }
}
