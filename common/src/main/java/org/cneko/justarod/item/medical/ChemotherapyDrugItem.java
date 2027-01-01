package org.cneko.justarod.item.medical;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.cneko.justarod.config.JRConfig;
import org.cneko.justarod.entity.Pregnant;

import java.util.Objects;

/**
 * 化疗药物 (Chemotherapy Drug)
 * 用于治疗卵巢癌的疗程制药物，同时辅助抑制乳腺癌。
 *
 * <p>药理设定：
 * - 每粒为一个疗程，可削减卵巢癌 3 天病程（天数可配置）/ 抑制乳腺癌 1 天病程
 * - 化疗是"杀敌一千自损八百"的疗法：服药后会有明显的副作用
 *   （恶心、虚弱、少量掉血、脱发），癌症越到晚期越需要多个疗程
 */
public class ChemotherapyDrugItem extends MedicalItem {

    // 辅助抑制乳腺癌 = 1个Minecraft天 病程
    public static final int BREAST_CANCER_SUPPRESS = 20 * 60 * 20;

    public ChemotherapyDrugItem(Properties properties) {
        super(properties);
    }

    // 一个疗程可削减的卵巢癌病程（天数可配置）
    private int getOvarianCancerCourse() {
        return 20 * 60 * 20 * JRConfig.getChemoReductionDays();
    }

    @Override
    public boolean canApply(Player user, LivingEntity target, ItemStack stack, InteractionHand hand) {
        if (!(target instanceof Pregnant p)) return false;
        // 患有卵巢癌或乳腺癌时才能使用，避免浪费
        return p.getOvarianCancer() > 0 || p.getBreastCancer() > 0;
    }

    @Override
    public Component getFailureMessage(Player user, LivingEntity target, ItemStack stack) {
        if (Objects.equals(user, target)) {
            return Component.literal("§7你目前没有需要化疗的肿瘤，是药三分毒，别乱吃。");
        } else {
            return Component.literal("§7目标看起来没有患癌，不需要化疗。");
        }
    }

    @Override
    public void applyEffect(Player user, LivingEntity target, ItemStack stack, InteractionHand hand) {
        if (!(target instanceof Pregnant p)) return;

        boolean curedOvarianCancer = false;

        // ---------------- 1. 主要疗效：卵巢癌化疗 ----------------
        if (p.getOvarianCancer() > 0) {
            int newCourse = Math.max(0, p.getOvarianCancer() - getOvarianCancerCourse());
            p.setOvarianCancer(newCourse);
            if (newCourse <= 0) {
                curedOvarianCancer = true;
            }
        }

        // ---------------- 2. 辅助疗效：抑制乳腺癌 ----------------
        if (p.getBreastCancer() > 0) {
            p.setBreastCancer(Math.max(0, p.getBreastCancer() - BREAST_CANCER_SUPPRESS));
        }

        // ---------------- 3. 化疗副作用 (杀敌一千自损八百) ----------------
        // 细胞毒性药物不分敌我，正常细胞也遭殃
        target.hurt(target.level().damageSources().magic(), 2.0f);
        target.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 20 * 30, 1));   // 剧烈恶心呕吐
        target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 20 * 60, 1)); // 免疫力下降
        target.addEffect(new MobEffectInstance(MobEffects.HUNGER, 20 * 30, 0));   // 食欲不振
        // "脱发"
        if (target instanceof Player targetPlayer) {
            targetPlayer.sendSystemMessage(Component.literal("§7你感觉头皮传来一阵刺痒，几缕头发悄然飘落..."));
        }

        // ---------------- 4. 治愈反馈 ----------------
        if (curedOvarianCancer) {
            if (target instanceof Player targetPlayer) {
                targetPlayer.sendSystemMessage(Component.literal("§a最后一个疗程结束，影像检查显示卵巢上的肿瘤完全消失了！"));
            }
            target.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 20 * 10, 1));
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
        // 核心反馈已在 applyEffect 中通过 sendSystemMessage 发送（包含疗程/治愈/副作用信息），此处不再重复
        return null;
    }
}
