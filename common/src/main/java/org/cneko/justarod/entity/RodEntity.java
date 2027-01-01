package org.cneko.justarod.entity;

import com.geckolib.animatable.GeoEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.constant.DefaultAnimations;
import com.geckolib.util.GeckoLibUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.TimeUtil;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.world.entity.ai.goal.FollowParentGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtTargetGoal;
import net.minecraft.world.entity.ai.goal.target.ResetUniversalAngerTargetGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.cneko.justarod.api.VisualSized;
import org.cneko.justarod.block.JRBlocks;
import org.cneko.justarod.effect.JREffects;
import org.cneko.justarod.genetics.RodGenetics;
import org.cneko.toneko.common.mod.entities.NekoEntity;
import org.cneko.toneko.common.mod.genetics.api.Genome;
import org.cneko.toneko.common.mod.genetics.api.IGeneticEntity;
import org.cneko.toneko.common.mod.items.ToNekoItems;
import org.cneko.toneko.common.mod.misc.mixininterface.SlowTickable;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/*
我不敢想象，如果它真的活了过来
哇哦哇哦，那可得太爽了呀~
 */
public class RodEntity extends TamableAnimal implements GeoEntity, NeutralMob, Enemy, SlowTickable, IGeneticEntity, VisualSized {
    /** 渲染尺寸用：geckolib/models/entity/rod.geo.json 的杆高 19 像素（底座 2 + 杆 17） */
    private static final float ROD_MODEL_HEIGHT = 19.0f / 16.0f;
    /** 渲染尺寸用：底座宽 6 像素（杆只有 2 像素，取大者） */
    private static final float ROD_MODEL_WIDTH = 6.0f / 16.0f;

    private static final UniformInt ANGER_TIME_RANGE = TimeUtil.rangeOfSeconds(20, 39);

    // 遗传学同步数据
    private static final EntityDataAccessor<Float> LENGTH_BONUS =
            SynchedEntityData.defineId(RodEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> WIDTH_BONUS =
            SynchedEntityData.defineId(RodEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> ORGASM_INTENSITY =
            SynchedEntityData.defineId(RodEntity.class, EntityDataSerializers.FLOAT);

    public static AttributeSupplier.Builder createRodAttribute() {
        return Animal.createAnimalAttributes().add(Attributes.ATTACK_DAMAGE, 4.0);
    }

    private final EntityType<RodEntity> entityType;
    private final AnimatableInstanceCache animCache = GeckoLibUtil.createInstanceCache(this);
    private final double defSpeed = 0.8;
    private final double slowSpeed = 0.6;
    private int slowTickCount = 0;

    // ========== 遗传学相关 ==========
    private Genome genome = new Genome();
    private final CompoundTag geneticData = new CompoundTag();
    private final List<IGeneticEntity.ExpressedTrait> activeTraits = new ArrayList<>();
    private final List<Goal> activeGeneticGoals = new ArrayList<>();

    // 26.x：NeutralMob 不再由 Mob 实现，RodEntity 需自行实现“愤怒结束时间”模型。
    private long angerEndTime = NeutralMob.NO_ANGER_END_TIME;
    @Nullable
    private EntityReference<LivingEntity> angerTargetRef = null;

    public RodEntity(EntityType<RodEntity> entityType, Level world) {
        super(entityType, world);
        this.entityType = entityType;
    }

    @Override
    public Genome getGenome() {
        return genome;
    }

    @Override
    public void setGenome(Genome genome) {
        this.genome = genome;
    }

    @Override
    public CompoundTag getGeneticData() {
        return geneticData;
    }

    @Override
    public List<IGeneticEntity.ExpressedTrait> getActiveTraits() {
        return activeTraits;
    }

    @Override
    public List<Goal> getActiveGeneticGoals() {
        return activeGeneticGoals;
    }

    @Override
    public void expressTraits() {
        if (!level().isClientSide()) {
            genome.express(this);
            // 同步计算值到客户端，方便渲染
            entityData.set(LENGTH_BONUS, (float) RodGenetics.getTotalLengthBonus(geneticData));
            entityData.set(WIDTH_BONUS, (float) RodGenetics.getTotalWidthBonus(geneticData));
            entityData.set(ORGASM_INTENSITY, (float) RodGenetics.getOrgasmMultiplier(geneticData));
        }
    }

    @Override
    public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) {
        RodEntity baby = new RodEntity(entityType, level);
        if (partner instanceof IGeneticEntity geneticPartner) {
            var paternal = genome.createGamete(random);
            var maternal = geneticPartner.getGenome().createGamete(partner.getRandom());
            baby.setGenome(Genome.combine(paternal, maternal, RodGenetics.KARYOTYPE));
        } else {
            var g1 = Genome.generateFallbackGamete(random, RodGenetics.KARYOTYPE);
            var g2 = Genome.generateFallbackGamete(random, RodGenetics.KARYOTYPE);
            baby.setGenome(Genome.combine(g1, g2, RodGenetics.KARYOTYPE));
        }
        baby.expressTraits();
        return baby;
    }

    @Override
    public boolean isFood(ItemStack stack) {
        return stack.is(Items.END_ROD);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        goalSelector.addGoal(3, new BreedGoal(this, slowSpeed));
        goalSelector.addGoal(5, new FollowParentGoal(this, slowSpeed));
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.1));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 6.0f));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, defSpeed, true));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        goalSelector.addGoal(2, new TemptGoal(this, defSpeed,
                stack -> stack.is(Items.END_ROD) || stack.is(JRBlocks.GOLDEN_LEAVES.asItem()), false));
        goalSelector.addGoal(1, new FollowOwnerGoal(this, defSpeed, 10.0f, 2.0f));

        targetSelector.addGoal(1, new OwnerHurtTargetGoal(this)); // 跟踪攻击主人的目标
        targetSelector.addGoal(2, new OwnerHurtByTargetGoal(this)); // 攻击主人攻击的目标
        targetSelector.addGoal(3, new HurtByTargetGoal(this).setAlertOthers()); // 被攻击时复仇
        // 26.x：第四参数改为 TargetingConditions.Selector (test(LivingEntity, ServerLevel))
        targetSelector.addGoal(10, new NearestAttackableTargetGoal<>(
                this,
                Monster.class, // 主动攻击所有敌对生物
                true,
                (entity, level) -> true
        ));

        // 修改后的玩家目标选择条件
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(
                this,
                Player.class,
                false,
                (entity, level) ->
                        // 愤怒中的玩家作为目标
                        this.isAngry()
                                && this.getPersistentAngerTarget() != null
                                && Objects.equals(this.getPersistentAngerTarget().getUUID(), entity.getUUID())
        ));

        targetSelector.addGoal(5, new ResetUniversalAngerTargetGoal<>(this, true)); // 通用愤怒机制
    }

    // 26.x：doHurtTarget 需要 ServerLevel 参数
    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        if (target instanceof LivingEntity living) {
            float intensity = getOrgasmIntensity();
            living.addEffect(new MobEffectInstance(JREffects.ORGASM_EFFECT, (int) (100 * intensity), 0));
        }
        return super.doHurtTarget(level, target);
    }

    // GeckoLib 5：AnimationController 构造不再接收 animatable，状态类型为 AnimationTest
    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<RodEntity>("main", 20, state -> {
            if (this.getPose() == Pose.SWIMMING && !this.isInLiquid()) {
                return state.setAndContinue(DefaultAnimations.CRAWL);
            } else if (this.isInLiquid() && this.isEyeInFluid(FluidTags.WATER)) {
                return state.isMoving()
                        ? state.setAndContinue(DefaultAnimations.SWIM)
                        : state.setAndContinue(DefaultAnimations.CRAWL);
            } else if (!state.isMoving()) {
                return this.isInSittingPose()
                        ? state.setAndContinue(RawAnimation.begin().thenLoop("misc.sit"))
                        : state.setAndContinue(DefaultAnimations.IDLE);
            } else {
                return this.getDeltaMovement().length() > 0.2
                        ? state.setAndContinue(DefaultAnimations.RUN)
                        : state.setAndContinue(DefaultAnimations.WALK);
            }
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animCache;
    }

    @Override
    public void tick() {
        super.tick();
        if (random.nextInt(10) == 0) {
            level().addParticle(
                    ParticleTypes.END_ROD,
                    this.getX() + (random.nextDouble() - 0.5) * 0.5,
                    this.getY() + random.nextDouble() * 0.5,
                    this.getZ() + (random.nextDouble() - 0.5) * 0.5,
                    0.0,
                    0.0,
                    0.0
            );
        }
        tickPersistentAnger();
        // 如果头上有生物，给予orgasm（强度受基因影响）
        if (getFirstPassenger() instanceof LivingEntity passenger) {
            float intensity = getOrgasmIntensity();
            passenger.addEffect(new MobEffectInstance(JREffects.ORGASM_EFFECT, (int) (100 * intensity), 0));
        }
        if (slowTickCount++ > 20) {
            slowTickCount = 0;
            toneko$slowTick();
        }
    }

    @Override
    public void toneko$slowTick() {
        // 如果周围有猫娘，则缓慢回血
        if (level().isClientSide()) return;
        int[] nekoCount = {0};
        if (!level().getEntitiesOfClass(NekoEntity.class, this.getBoundingBox().inflate(10.0), e -> {
            nekoCount[0]++;
            return true;
        }).isEmpty()) {
            if (getHealth() < getMaxHealth()) {
                heal((float) nekoCount[0]);
            }
        }
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!isTame() && stack.is(Items.END_ROD)) {
            if (!level().isClientSide()) {
                if (random.nextInt(3) == 0) {
                    tryTame(player);
                    level().broadcastEntityEvent(this, EntityEvent.TAMING_SUCCEEDED);
                    if (!player.isCreative()) {
                        stack.shrink(1);
                    }
                    return InteractionResult.SUCCESS;
                } else {
                    level().broadcastEntityEvent(this, EntityEvent.TAMING_FAILED);
                }
            }
            return InteractionResult.SUCCESS;
        }
        if (isTame() && isOwnedBy(player)) {
            if (stack.is(JRBlocks.GOLDEN_LEAVES.asItem()) && getHealth() < getMaxHealth()) {
                if (!level().isClientSide()) {
                    heal(4.0f);
                    if (!player.isCreative()) {
                        stack.shrink(1);
                    }
                }
                return InteractionResult.SUCCESS;
            }
        }
        if (player.isHolding(i -> i.getItem() == ToNekoItems.NEKO_POTION)) {
            if (!player.isCreative()) {
                player.getItemInHand(hand).shrink(1);
                player.addItem(new ItemStack(Items.GLASS_BOTTLE));
            }
            if (level() instanceof ServerLevel) {
                this.remove(RemovalReason.DISCARDED);
                SeeeeexNekoEntity neko = new SeeeeexNekoEntity(JREntities.SEEEEEX_NEKO, level());
                neko.setPos(this.getX(), this.getY(), this.getZ());
                neko.setSexualDesire(200);
                level().addFreshEntity(neko);
                if (this.hasCustomName()) {
                    neko.setCustomName(this.getCustomName());
                }
            }
        }
        return super.mobInteract(player, hand);
    }

    // 26.x：handleDamageEvent 已移除，改在 hurtServer 中处理受击逻辑
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource damageSource, float amount) {
        if (damageSource.getEntity() instanceof Player player && !isOwnedBy(player)) {
            this.angerTargetRef = EntityReference.of(player);
            startPersistentAngerTimer();
        }
        if (damageSource.getEntity() instanceof NekoEntity neko) {
            // 变大
            AttributeInstance scale = this.getAttribute(Attributes.SCALE);
            if (scale != null) {
                scale.setBaseValue(scale.getBaseValue() + 0.2);
            }
            AttributeInstance maxHealth = this.getAttribute(Attributes.MAX_HEALTH);
            if (maxHealth != null) {
                maxHealth.setBaseValue(maxHealth.getBaseValue() + 2.0);
            }
            this.setHealth(this.getHealth() + 2.0f);
            this.angerTargetRef = EntityReference.of(neko);
        }
        return super.hurtServer(level, damageSource, amount);
    }

    // ========== 遗传学初始化（自然生成时分配随机基因） ==========
    // 26.x：MobSpawnType 更名为 EntitySpawnReason
    @Override
    @Nullable
    public SpawnGroupData finalizeSpawn(
            ServerLevelAccessor world,
            DifficultyInstance difficulty,
            EntitySpawnReason reason,
            @Nullable SpawnGroupData entityData
    ) {
        var g1 = Genome.generateFallbackGamete(random, RodGenetics.KARYOTYPE);
        var g2 = Genome.generateFallbackGamete(random, RodGenetics.KARYOTYPE);
        genome = Genome.combine(g1, g2, RodGenetics.KARYOTYPE);
        expressTraits();
        return super.finalizeSpawn(world, difficulty, reason, entityData);
    }

    // ========== 基因值查询（供渲染/效果使用） ==========

    /** 总长度加成 */
    public float getLengthBonus() {
        return entityData.get(LENGTH_BONUS);
    }

    /** 总宽度加成 */
    public float getWidthBonus() {
        return entityData.get(WIDTH_BONUS);
    }

    /** 高潮强度倍率 (1.0 = 普通) */
    public float getOrgasmIntensity() {
        return entityData.get(ORGASM_INTENSITY);
    }

    /**
     * 渲染尺寸（格）：供「缩进史莱姆体内」这类逻辑使用（见 {@link VisualSized} / SlimeContentSizing）。
     *
     * <p>GeckoLib 的渲染器不是 {@code LivingEntityRenderer}，量不到模型，而且模型本身还会
     * 按遗传学缩放（{@code RodRenderer} 里 {@code widthScale} 走 X/Z、{@code lengthScale} 走 Y），
     * 幼年再减半。碰撞箱只有 0.5 格，拿它当渲染尺寸会让杆子在体内捅出壳外。
     */
    @Override
    public float visualSize() {
        float lengthScale = 1.0f + getLengthBonus();
        float widthScale = 1.0f + getWidthBonus();
        // geckolib/models/entity/rod.geo.json：底座 6×2×6 + 杆 2×17×2（像素）→ 高 19 像素 = 1.1875 格
        float height = ROD_MODEL_HEIGHT * lengthScale;
        float width = ROD_MODEL_WIDTH * widthScale;
        float babyScale = isBaby() ? 0.5f : 1.0f;
        return Math.max(height, width) * babyScale;
    }

    private void tryTame(Player player) {
        // 26.x：TamableAnimal 用 EntityReference 存储主人
        setTame(true, true);
        tame(player);
        this.angerTargetRef = null;
        setTarget(null);
        setInSittingPose(false);
    }

    @Override
    protected void applyTamingSideEffects() {
        super.applyTamingSideEffects();
        AttributeInstance maxHealth = getAttribute(Attributes.MAX_HEALTH);
        if (maxHealth != null) {
            maxHealth.setBaseValue(40.0);
        }
        // 添加移动速度调整
        AttributeInstance movementSpeed = getAttribute(Attributes.MOVEMENT_SPEED);
        if (movementSpeed != null) {
            movementSpeed.setBaseValue(defSpeed);
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(LENGTH_BONUS, 0.0f);
        builder.define(WIDTH_BONUS, 0.0f);
        builder.define(ORGASM_INTENSITY, 1.0f);
    }

    // 26.x：实体存档改为 ValueInput/ValueOutput，NBT 数据块走 Codec
    @Override
    protected void addAdditionalSaveData(ValueOutput out) {
        super.addAdditionalSaveData(out);
        out.store("Genome", CompoundTag.CODEC, genome.save());
        out.store("GeneticData", CompoundTag.CODEC, geneticData);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        input.read("Genome", CompoundTag.CODEC).ifPresent(tag -> genome.load(tag));
        input.read("GeneticData", CompoundTag.CODEC).ifPresent(loaded -> {
            // 26.x：CompoundTag#getAllKeys -> keySet，get(String) 直接返回 Tag
            for (String key : loaded.keySet()) {
                Tag value = loaded.get(key);
                if (value != null) {
                    geneticData.put(key, value);
                }
            }
        });
        expressTraits();
    }

    @Override
    public long getPersistentAngerEndTime() {
        return angerEndTime;
    }

    @Override
    public void setPersistentAngerEndTime(long endTime) {
        angerEndTime = endTime;
    }

    @Override
    @Nullable
    public EntityReference<LivingEntity> getPersistentAngerTarget() {
        return angerTargetRef;
    }

    @Override
    public void setPersistentAngerTarget(@Nullable EntityReference<LivingEntity> persistentAngerTarget) {
        angerTargetRef = persistentAngerTarget;
    }

    @Override
    public void startPersistentAngerTimer() {
        this.setPersistentAngerEndTime(this.level().getGameTime() + ANGER_TIME_RANGE.sample(this.random));
    }

    /** 愤怒计时推进（原 tickPersistentAnger，改用 NeutralMob 默认逻辑） */
    public void tickPersistentAnger() {
        if (level().isClientSide()) return;
        if (level() instanceof ServerLevel lvl) {
            this.updatePersistentAnger(lvl, true);
        }
    }
}
