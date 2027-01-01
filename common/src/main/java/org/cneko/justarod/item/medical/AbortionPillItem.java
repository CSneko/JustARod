package org.cneko.justarod.item.medical;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.cneko.justarod.JRUtil;
import org.cneko.justarod.entity.Pregnant;
import org.cneko.justarod.item.JRItems;
import org.cneko.toneko.common.mod.util.TickTaskQueue;

import java.util.Objects;

public class AbortionPillItem extends MedicalItem {

    private static final int LATE_TERM_PREGNANCY_TICKS = 20 * 60 * 20 * 7; // 7个Minecraft日

    public AbortionPillItem(Properties properties) {
        super(properties);
    }

    @Override
    public boolean canApply(Player user, LivingEntity target, ItemStack stack, InteractionHand hand) {
        return target instanceof Pregnant p && p.isFemale() && p.getPregnant() > 0;
    }

    @Override
    public Component getFailureMessage(Player user, LivingEntity target, ItemStack stack) {
        if (!(target instanceof Pregnant p) || !p.isFemale()) {
            return Component.literal("§c此物品只能对怀孕的女性玩家使用。");
        }
        if (p.getPregnant() <= 0) {
            String message = Objects.equals(user, target) ? "§c你没有怀孕，不需要使用这个。" : "§c对方没有怀孕。";
            return Component.literal(message);
        }
        return Component.literal("§c现在无法使用。");
    }

    @Override
    public void applyEffect(Player user, LivingEntity target, ItemStack stack, InteractionHand hand) {
        Pregnant pregnant = (Pregnant) target;

        if (pregnant.getPregnant() >= LATE_TERM_PREGNANCY_TICKS) {
            target.hurt(target.level().damageSources().generic(), 1f);
            if (target instanceof Player targetPlayer) {
                targetPlayer.sendSystemMessage(Component.literal("§c手术过程似乎比较顺利，但你仍然感到一阵剧痛。"));
            }
        } else {
            TickTaskQueue task = new TickTaskQueue();
            for (int i = 1; i <= 10; i++) {
                task.addTask(20 * i, () -> {
                    if (!target.isDeadOrDying()) {
                        target.hurt(target.level().damageSources().generic(), 2f);
                    }
                });
            }
            if (target.getRandom().nextInt(5) == 0) {
                pregnant.setSterilization(true);
                // 修复：原 addEffect(CONFUSION, 0, 20*15) 参数顺序错误（时长0/等级300），改为标准写法
                target.addEffect(new MobEffectInstance(
                        MobEffects.NAUSEA, 20 * 15, 0
                ));
                if (!Objects.equals(user, target)) {
                    user.sendSystemMessage(Component.literal("§e并发症发生了..."));
                }
                if (target instanceof Player targetPlayer) {
                    targetPlayer.sendSystemMessage(Component.literal("§c并发症！对你造成了永久性损伤！"));
                }
            }
        }

        pregnant.setPregnant(0);
        JRUtil.spawnItemAtLocation(target, JRItems.MOLE.getDefaultInstance());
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
                isSelf ? Component.literal("§e你服下了药丸，终止了妊娠...") : Component.literal("§e你帮助 " + target.getDisplayName().getString() + " 终止了妊娠。"),
                isSelf ? null : Component.literal("§c" + user.getDisplayName().getString() + " 给你服用了堕胎药，终止了你的妊娠！")
        );
    }
}
