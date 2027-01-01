package org.cneko.justarod.item.medical;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import org.cneko.justarod.JRIds;
import org.cneko.justarod.effect.JREffects;
import org.cneko.justarod.entity.Pregnant;
import org.cneko.justarod.item.JRComponents;

import java.util.Objects;
import java.util.function.Consumer;

/**
 * 棉签物品类，用于医疗采样
 */
public class CottonSwabItem extends MedicalItem {

    public CottonSwabItem(Properties properties) {
        super(JRIds.itemProps("cotton_swab").stacksTo(1));
    }

    // 工具提示逻辑仅用于显示，保留在此类中
    @Override
    public void appendHoverText(
            ItemStack stack,
            Item.TooltipContext context,
            TooltipDisplay display,
            Consumer<Component> adder,
            TooltipFlag type
    ) {
        super.appendHoverText(stack, context, display, adder, type);
        String appearance = stack.get(JRComponents.SECRETIONS_APPEARANCE);
        if (appearance != null) {
            adder.accept(Component.literal("§7颜色&气味: §f" + appearance)); // 添加分泌物外观提示
        }
    }

    /**
     * 判断是否可以使用棉签
     *
     * @return 当目标是玩家且棉签未被使用过时返回true
     */
    @Override
    public boolean canApply(Player user, LivingEntity target, ItemStack stack, InteractionHand hand) {
        return target instanceof Pregnant p && p.isFemale() && !stack.has(JRComponents.SECRETIONS_APPEARANCE);
    }

    /**
     * 获取使用失败时的提示消息
     */
    @Override
    public Component getFailureMessage(Player user, LivingEntity target, ItemStack stack) {
        if (!(target instanceof Pregnant)) {
            return Component.literal("§c只能对玩家使用。"); // 非玩家目标提示
        }
        if (stack.has(JRComponents.SECRETIONS_APPEARANCE)) {
            return Component.literal("§c这根棉签已经被使用过了哦。"); // 已使用提示
        }
        return Component.literal("§c无法使用。"); // 通用失败提示
    }

    /**
     * 应用效果：从目标采集样本并将结果存储在棉签上
     * 读取目标状态但不修改
     */
    @Override
    public void applyEffect(Player user, LivingEntity target, ItemStack stack, InteractionHand hand) {
        Pregnant pregnant = (Pregnant) target;
        if (!pregnant.isFemale()) return;

        String appearance;
        if (target.hasEffect(JREffects.VAGINITIS_EFFECT)) {
            appearance = "§7灰白色，鱼腥味"; // 阴道炎效果
        } else if (pregnant.isHydatidiformMole()) {
            appearance = "§4暗红色，无明显异味"; // 葡萄胎
        } else if (pregnant.getMenstruationCycle() == Pregnant.MenstruationCycle.MENSTRUATION) {
            appearance = "§c鲜红色，轻微金属味"; // 月经期
        } else if (pregnant.getHPV() >= 20 * 60 * 20 * 3) {
            appearance = "§6褐色，恶臭味"; // HPV感染
        } else if (pregnant.isPCOS()) {
            appearance = "§o量过少，难以观察"; // 多囊卵巢综合征
        } else {
            appearance = "§f乳白色半透明，无明显异味"; // 正常情况
        }

        // 在物品堆栈上设置数据组件
        stack.set(JRComponents.SECRETIONS_APPEARANCE, appearance);
    }

    /**
     * 棉签使用后不会被消耗，而是改变状态
     * 因此此方法不做任何操作
     */
    @Override
    public void consumeItem(Player user, LivingEntity target, ItemStack stack, InteractionHand hand) {
        // 不消耗物品
    }

    /**
     * 获取采样操作的成功消息
     */
    @Override
    public ActionMessages getSuccessMessages(Player user, LivingEntity target, ItemStack stack) {
        boolean isSelf = Objects.equals(user, target); // 是否对自己使用

        return new ActionMessages(
                isSelf ? Component.literal("§a你成功采集了样本。") : Component.literal("§a你成功为 " + target.getDisplayName().getString() + " 采集了样本。"), // 使用者成功消息
                isSelf ? null : Component.literal("§e" + user.getDisplayName().getString() + " 使用棉签采集了你的样本。") // 目标成功消息
        );
    }
}
