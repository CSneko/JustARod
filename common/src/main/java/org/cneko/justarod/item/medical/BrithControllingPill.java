package org.cneko.justarod.item.medical;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.cneko.justarod.entity.Pregnant;

import java.util.Objects;

public class BrithControllingPill extends MedicalItem {

    private static final int BIRTH_CONTROL_DURATION_TICKS = 20 * 60 * 20; // 1个MC天

    public BrithControllingPill(Properties properties) {
        super(properties);
    }

    @Override
    public boolean canApply(Player user, LivingEntity target, ItemStack stack, InteractionHand hand) {
        return target instanceof Pregnant p && p.isFemale();
    }

    @Override
    public Component getFailureMessage(Player user, LivingEntity target, ItemStack stack) {
        if (!(target instanceof Pregnant p) || !p.isFemale()) {
            return Component.literal("§c此物品只能对女性体质使用。");
        }
        return Component.literal("§c无法使用。");
    }

    @Override
    public void applyEffect(Player user, LivingEntity target, ItemStack stack, InteractionHand hand) {
        Pregnant pregnant = (Pregnant) target;

        // 1. 激素机制：补充外源雌孕激素 (强制锁死黄体期，不排卵，长内膜)
        pregnant.setExoP(pregnant.getExoP() + 15.0f);  // 孕酮大幅增加，大于5就会被底层判定为黄体期
        pregnant.setExoE2(pregnant.getExoE2() + 30.0f); // 补充适量雌激素维持内膜

        // 2. 物理锁定机制
        boolean wasTaking = pregnant.getBrithControlling() > 0;
        pregnant.setBrithControlling(BIRTH_CONTROL_DURATION_TICKS);

        // 3. 过量/重复服药的副作用 (激素超标导致恶心)
        if (wasTaking || pregnant.getExoP() > 30.0f) {
            target.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 20 * 15, 0));
            if (target instanceof Player targetPlayer) {
                targetPlayer.sendSystemMessage(Component.literal("§c短时间内重复服药导致体内激素紊乱，你感到一阵恶心。"));
            }
        }

        // 4. 医学治疗：长效抑制雄激素，治疗多囊卵巢综合征 (PCOS)
        if (pregnant.isPCOS() && target.getRandom().nextInt(3) == 0) {
            pregnant.setPCOS(false);
            if (target instanceof Player targetPlayer) {
                targetPlayer.sendSystemMessage(Component.literal("§a在药物调节下，多囊卵巢的症状得到了缓解！"));
            }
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
        boolean isSelf = Objects.equals(user, target);
        return new ActionMessages(
                isSelf ? Component.literal("§a你服下了一粒避孕药。(停药将导致撤退性出血)")
                        : Component.literal("§a你给 " + target.getDisplayName().getString() + " 服用了一粒避孕药。"),
                isSelf ? null : Component.literal("§e" + user.getDisplayName().getString() + " 给你服用了一粒避孕药。")
        );
    }
}
