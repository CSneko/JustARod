package org.cneko.justarod.entity;

import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.animation.object.PlayState;
import com.geckolib.constant.DefaultAnimations;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.cneko.justarod.effect.JREffects;
import org.cneko.justarod.entity.ai.SexualIntercourseGoal;
import org.cneko.justarod.entity.ai.SuckMilkGoal;
import org.cneko.justarod.item.JRItems;
import org.cneko.toneko.common.mod.api.NekoLevelRegistry;
import org.cneko.toneko.common.mod.entities.INeko;
import org.cneko.toneko.common.mod.entities.NekoEntity;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Objects;

/*
小猫娘~~ 可可爱爱
 */
public class SeeeeexNekoEntity extends NekoEntity implements Sexual {
    public static final String SKIN = "shiuri_neko";
    public static final EntityDataAccessor<Integer> SEXUAL_DESIRE_ID =
            SynchedEntityData.defineId(SeeeeexNekoEntity.class, EntityDataSerializers.INT);

    // 全局开关：是否允许自动和其他Neko交配
    public static boolean AUTO_MATE_WITH_NEKO = false;

    private final EntityType<SeeeeexNekoEntity> type;
    public boolean isMasturbation = false;
    @Nullable
    public SexualIntercourseGoal sexualIntercourseGoal = null;
    @Nullable
    public SuckMilkGoal suckMilkGoal = null;

    public SeeeeexNekoEntity(EntityType<SeeeeexNekoEntity> type, Level world) {
        super(type, world);
        this.type = type;
    }

    public boolean isMasturbation() {
        return isMasturbation;
    }

    public void setMasturbation(boolean masturbation) {
        isMasturbation = masturbation;
    }

    @Override
    @Nullable
    public NekoEntity getBreedOffspring(ServerLevel world, INeko neko) {
        return new SeeeeexNekoEntity(this.type, world);
    }

    @Override
    public void registerGoals() {
        super.registerGoals();
        sexualIntercourseGoal = new SexualIntercourseGoal(this);
        this.goalSelector.addGoal(5, sexualIntercourseGoal);
        suckMilkGoal = new SuckMilkGoal(this);
        this.goalSelector.addGoal(5, suckMilkGoal);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SEXUAL_DESIRE_ID, 20);
    }

    @Override
    public boolean canMate(@Nullable INeko other) {
        if (other instanceof Pregnant pregnant && !pregnant.canPregnant()) {
            return false;
        }
        return super.canMate(other) && this.getSexualDesire() >= 40;
    }

    @Override
    public void breed(ServerLevel level, INeko mate) {
        if (mate instanceof Pregnant pregnant) {
            if (mate.getEntity() instanceof Player player) {
                // 26.x：Inventory#offhand 字段移除，改用 getOffhandItem()
                if (player.getOffhandItem().is(JRItems.BYT)) {
                    NekoLevelRegistry.base().addRaw(this, 0.1);
                    NekoLevelRegistry.base().addRaw(mate, 0.1);
                    this.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 3000, 0));
                    player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 3000, 0));
                    player.sendSystemMessage(Component.literal("§b你没有怀孕！"));
                    player.sendSystemMessage(Component.literal("§d好感度+10，等级+0.1"));
                    return;
                }
            }
            // 怀孕10天
            pregnant.tryPregnant();
            pregnant.setBabyCount(pregnant.calculateBabyCount(this));
            NekoLevelRegistry.base().addRaw(this, 0.1);
            NekoLevelRegistry.base().addRaw(mate, 0.1);
            this.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 3000, 0));
            if (mate.getEntity() instanceof Player player) {
                player.sendSystemMessage(Component.literal("§a你怀孕了！"));
            }
            // 获取自己的效果
            List<MobEffectInstance> effects = this.getActiveEffects().stream()
                    .filter(it -> !it.getEffect().value().isBeneficial())
                    .toList();
            if (!effects.isEmpty()) {
                // 添加到对方的（复制实例避免共享可变对象）
                for (MobEffectInstance effect : effects) {
                    mate.getEntity().addEffect(new MobEffectInstance(effect));
                }
            }
            // 如果自己有艾滋，对方无免疫就传染
            if (effects.stream().anyMatch(it -> Objects.equals(it.getEffect(), JREffects.AIDS_EFFECT))) {
                if (!pregnant.isImmune2Aids() && pregnant.getAids() <= 0) {
                    pregnant.setAids(1);
                }
            }
            // 如果有HPV，对方无免疫就传染
            if (effects.stream().anyMatch(it -> Objects.equals(it.getEffect(), JREffects.HPV_EFFECT))) {
                if (!pregnant.isImmune2HPV() && pregnant.getHPV() <= 0) {
                    pregnant.setHPV(1);
                }
            }
        } else {
            super.breed(level, mate);
        }
    }

    // 26.x：实体存档改为 ValueInput/ValueOutput
    @Override
    protected void addAdditionalSaveData(ValueOutput out) {
        super.addAdditionalSaveData(out);
        if (this.getSexualDesire() > 0) {
            out.putInt("SexualDesire", this.getSexualDesire());
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        input.getInt("SexualDesire").ifPresent(this::setSexualDesire);
    }

    @Override
    public void afterMate() {
        super.afterMate();
        this.decreaseSexualDesire(30);
    }

    // GeckoLib 5：AnimationController 构造不再接收 animatable，状态类型为 AnimationTest
    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<SeeeeexNekoEntity>("main", 20, state -> {
            if (this.isMasturbation) {
                return state.setAndContinue(RawAnimation.begin().thenLoop("jr.mb"));
            } else if (this.getPose() == Pose.SWIMMING && !this.isInLiquid()) {
                return state.setAndContinue(DefaultAnimations.CRAWL);
            } else if (this.isInLiquid() && this.isEyeInFluid(FluidTags.WATER)) {
                return state.isMoving()
                        ? state.setAndContinue(DefaultAnimations.SWIM)
                        : state.setAndContinue(DefaultAnimations.CRAWL);
            } else if (!state.isMoving()) {
                return this.isSitting()
                        ? state.setAndContinue(RawAnimation.begin().thenLoop("misc.sit"))
                        : state.setAndContinue(DefaultAnimations.IDLE);
            } else if (state.isMoving()) {
                return this.getDeltaMovement().length() > 0.2
                        ? state.setAndContinue(DefaultAnimations.RUN)
                        : state.setAndContinue(DefaultAnimations.WALK);
            } else {
                return PlayState.CONTINUE;
            }
        }));
    }

    @Override
    public int getSexualDesire() {
        return this.entityData.get(SEXUAL_DESIRE_ID);
    }

    @Override
    public void setSexualDesire(int desire) {
        this.entityData.set(SEXUAL_DESIRE_ID, desire);
    }

    @Override
    public void slowTick() {
        super.slowTick();
        if (!level().isClientSide()) {
            if (sexualIntercourseGoal != null) {
                sexualIntercourseGoal.slowTick();
            }
            this.sexualSlowTick(this);
        }
    }

    @Override
    public String getSkin() {
        return SKIN;
    }

    @Override
    public String getRandomSkin() {
        return SKIN;
    }
}
