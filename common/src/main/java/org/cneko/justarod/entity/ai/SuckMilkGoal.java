package org.cneko.justarod.entity.ai;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import org.cneko.justarod.entity.Pregnant;
import org.cneko.toneko.common.mod.entities.NekoEntity;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;

public class SuckMilkGoal extends Goal {
    private final NekoEntity baby;
    @Nullable
    private LivingEntity targetMother = null;
    private int suckTick = 0;

    public SuckMilkGoal(NekoEntity baby) {
        this.baby = baby;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        // 只有幼年，且饥饿或血量不满时才找奶
        if (!baby.isBaby()) return false;
        if (baby.getHealth() >= baby.getMaxHealth() && baby.getRandom().nextInt(50) != 0) return false;

        // 扫描附近 16 格内所有带有 Pregnant 接口且有奶的实体（有奶就是娘）
        List<LivingEntity> potentialMothers = baby.level().getEntitiesOfClass(
                LivingEntity.class,
                baby.getBoundingBox().inflate(16.0),
                entity -> entity != baby && entity instanceof Pregnant pregnant && pregnant.getMilk() > 50.0f
        );

        if (potentialMothers.isEmpty()) return false;

        // 找到奶水最多的那个
        targetMother = potentialMothers.stream()
                .max(Comparator.comparingDouble(it -> ((Pregnant) it).getMilk()))
                .orElse(null);
        return targetMother != null;
    }

    @Override
    public boolean canContinueToUse() {
        if (targetMother == null || !targetMother.isAlive()) return false;
        Pregnant mother = (Pregnant) targetMother;
        return baby.isBaby() && mother.getMilk() > 0f && baby.distanceToSqr(targetMother) < 256.0;
    }

    @Override
    public void start() {
        suckTick = 0;
    }

    @Override
    public void tick() {
        LivingEntity motherEntity = targetMother;
        if (motherEntity == null) return;
        Pregnant mother = (Pregnant) motherEntity;

        // baby.lookGoal.Flag.lookAt(targetMother, 30.0f, 30.0f)

        // 距离大于 2 格，走过去
        if (baby.distanceToSqr(motherEntity) > 4.0) {
            baby.getNavigation().moveTo(motherEntity, 0.6);
        } else {
            // 贴贴喝奶阶段
            baby.getNavigation().stop();
            suckTick++;

            // 每隔 1 秒 (20 tick) 吸一次
            if (suckTick % 20 == 0) {
                float extracted = mother.extractMilk(100.0f); // 每次吸 100 奶量
                if (extracted > 0) {
                    // 幼崽获得治疗
                    baby.heal(2.0f);
                    // 加速成长 (原版机制：减少幼年期负数 tick)
                    baby.setAge(baby.getAge() + 600); // 加速半分钟

                    // 冒出爱心粒子
                    if (baby.level() instanceof ServerLevel world) {
                        world.sendParticles(
                                ParticleTypes.HEART,
                                motherEntity.getX(), motherEntity.getY() + 1.0, motherEntity.getZ(),
                                1, 0.3, 0.5, 0.3, 0.0
                        );
                    }

                    // ====== 疾病传播逻辑 ======
                    // 1. 艾滋病 (AIDS) 垂直传播
                    if (mother.getAids() > 0 && baby instanceof Pregnant babyPregnant) {
                        if (babyPregnant.getAids() == 0 && baby.getRandom().nextInt(10) == 0) {
                            babyPregnant.setAids(1); // 幼崽染上艾滋
                        }
                    }
                    // 2. 梅毒 (Syphilis) 传播
                    if (mother.getSyphilis() > 0 && baby instanceof Pregnant babyPregnant) {
                        if (babyPregnant.getSyphilis() == 0 && baby.getRandom().nextInt(10) == 0) {
                            babyPregnant.setSyphilis(1);
                        }
                    }
                    // 3. 喝了严重乳腺炎的毒奶 -> 拉肚子/中毒
                    if (mother.getMastitis() > 20 * 60 * 10) {
                        baby.addEffect(new MobEffectInstance(MobEffects.POISON, 20 * 5, 0));
                        baby.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 20 * 10, 0));
                    }
                }
            }
        }
    }

    @Override
    public void stop() {
        targetMother = null;
        suckTick = 0;
    }
}
