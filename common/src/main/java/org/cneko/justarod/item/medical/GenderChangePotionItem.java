package org.cneko.justarod.item.medical;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.cneko.justarod.config.JRConfig;
import org.cneko.justarod.entity.Pregnant;

import java.util.concurrent.ThreadLocalRandom;

public class GenderChangePotionItem extends MedicalItem {

    private final Gender gender;

    public GenderChangePotionItem(Properties properties, Gender gender) {
        super(properties);
        this.gender = gender;
    }

    public Gender getGender() {
        return gender;
    }

    @Override
    public boolean canApply(
            Player user,
            LivingEntity target,
            ItemStack stack,
            InteractionHand hand
    ) {
        // 不需要条件，任何目标都能使用
        return target instanceof Pregnant;
    }

    @Override
    public Component getFailureMessage(
            Player user,
            LivingEntity target,
            ItemStack stack
    ) {
        return null;
    }

    @Override
    public void applyEffect(
            Player user,
            LivingEntity target,
            ItemStack stack,
            InteractionHand hand
    ) {
        if (target instanceof Pregnant pregnant) {
            ThreadLocalRandom random = ThreadLocalRandom.current();
            // 概率可配置（默认 20%）出现性别异常
            if (random.nextDouble() < JRConfig.getGenderAnomalyChance()) {
                if (random.nextBoolean()) {
                    // 同时为 male 和 female
                    pregnant.forceToMaleAndFemale();
                } else {
                    // 同时不是 male 和 female
                    pregnant.forceToNoSex();
                }
            } else {
                switch (gender) {
                    case MALE -> pregnant.forceToMale();
                    case FEMALE -> pregnant.forceToFemale();
                }
            }
        }
    }

    @Override
    public void consumeItem(
            Player user,
            LivingEntity target,
            ItemStack stack,
            InteractionHand hand
    ) {
        // 使用一次后减少数量
        stack.shrink(1);
    }

    @Override
    public ActionMessages getSuccessMessages(
            Player user,
            LivingEntity target,
            ItemStack stack
    ) {
        return new ActionMessages(
                Component.literal("你使用了变性药水，成功改变了 " + target.getName().getString() + " 的性别！"),
                Component.literal("你的性别被改变了！")
        );
    }

    public enum Gender {
        MALE,
        FEMALE
    }
}
