package org.cneko.justarod.item.medical;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.cneko.justarod.effect.JREffects;
import org.cneko.justarod.entity.Pregnant;

import java.util.Objects;

public class TamsulosinCapsuleItem extends MedicalItem {

    public TamsulosinCapsuleItem(Properties properties) {
        super(properties);
    }

    /**
     * 判断是否可以使用药物
     * 只有当目标患有前列腺炎、尿道炎，或者有积尿时才允许使用，避免浪费
     */
    @Override
    public boolean canApply(Player user, LivingEntity target, ItemStack stack, InteractionHand hand) {
        if (!(target instanceof Pregnant p)) return false;

        // 有前列腺炎 OR 有尿意 OR 有尿道炎 都可以吃
        return p.getProstatitis() > 0 || p.getUrination() > 0 || p.getUrethritis() > 0;
    }

    @Override
    public Component getFailureMessage(Player user, LivingEntity target, ItemStack stack) {
        if (Objects.equals(user, target)) {
            return Component.literal("§7你感觉身体状况良好，不需要服用坦索罗辛。");
        } else {
            return Component.literal("§7目标看起来不需要这种药物。");
        }
    }

    @Override
    public void applyEffect(Player user, LivingEntity target, ItemStack stack, InteractionHand hand) {
        if (target instanceof Pregnant p) {
            // 1. 治疗前列腺炎 (大幅减轻)
            // 减少 3天 的病程
            if (p.getProstatitis() > 0) {
                target.removeEffect(JREffects.PROSTATITIS_EFFECT);
                p.cureProstatitis(20 * 60 * 20 * 3);
            }

            // 2. 药理作用：松弛平滑肌，帮助排尿
            // 如果玩家有尿意，吃下药后会感到放松，尿意瞬间清空
            if (p.getUrination() > 0) {
                p.setUrination(0);
            }

            // 3. 辅助治疗尿道炎 (抗炎作用)
            // 稍微缓解一下尿道炎 (减少1天)，防止前列腺炎立刻复发
            if (p.getUrethritis() > 0) {
                target.removeEffect(JREffects.URETHRITIS_EFFECT);
                int newUrethritis = Math.max(0, p.getUrethritis() - 20 * 60 * 20);
                p.setUrethritis(newUrethritis);
            }

            // 4. 移除痛苦带来的 Debuff
            target.removeEffect(MobEffects.MINING_FATIGUE);
            target.removeEffect(MobEffects.WEAKNESS);
        }
    }

    @Override
    public void consumeItem(Player user, LivingEntity target, ItemStack stack, InteractionHand hand) {
        if (!user.isCreative()) {
            stack.shrink(1);
        }
    }

    @Override
    public ActionMessages getSuccessMessages(Player user, LivingEntity target, ItemStack stack) {
        // 构建反馈消息
        boolean isSelf = Objects.equals(user, target);

        Component userMsg = isSelf
                ? Component.literal("§a你吞下了坦索罗辛胶囊。")
                : Component.literal("§a你给" + target.getName().getString() + "喂下了坦索罗辛胶囊。");

        Component targetMsg = isSelf
                ? null // 自己已经在 userMsg 里发过了
                : Component.literal("§a你被喂下了坦索罗辛胶囊。");

        // 额外的效果描述 (Flavor Component)
        Component effectMsg = Component.literal("§a随着药效发挥，下半身的肌肉放松了，积攒的尿液顺畅地排了出来，疼痛也减轻了...");

        return new ActionMessages(
                userMsg,
                targetMsg,
                isSelf ? effectMsg : null,
                !isSelf ? effectMsg : null
        );
    }
}
