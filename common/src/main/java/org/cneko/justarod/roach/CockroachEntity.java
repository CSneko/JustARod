package org.cneko.justarod.roach;

import com.geckolib.animatable.GeoEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.util.GeckoLibUtil;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.SitWhenOrderedToGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.cneko.justarod.api.VisualSized;
import org.cneko.justarod.block.JRBlocks;
import org.cneko.justarod.item.JRItems;
import org.cneko.justarod.packet.CockroachVisualEventPayload;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * 蟑螂娘双形态实体（{@code roach_cookie} 曲奇 · 奶茶棕发妹妹 × {@code roach_ribbon} 绯缎 · 酒红发姐姐）。
 *
 * <p>核心玩法：
 * <ul>
 *   <li>箱缝露触角 & 右键开箱多结局演出（偷吃逃窜 / 展翅跳脸 / 双箱买一送一 / 蹲姿喂食探头驯服 / 火把闪光弹装死）；</li>
 *   <li>姐姐（绯缎）真实飞行系统：可控起飞、空中盘旋威慑、举拖鞋警戒升空、飞扑撕粘板护妹、驯服伴飞；</li>
 *   <li>人虫整活三件套联动：蓝白拖鞋拍扁弹回（拍不死 + 掉琥珀甲片 + 死按箱盖）、杀虫喷雾抗药基因进化（0→3级免疫）、甜点粘虫板捕获与护妹撕板。</li>
 * </ul>
 */
public class CockroachEntity extends TamableAnimal implements GeoEntity, VisualSized {

    public static final int VARIANT_COOKIE = 0;
    public static final int VARIANT_RIBBON = 1;

    // ===== 家人羁绊阶段（偷偷寄居 → 默许同居 → 偷偷照顾 → 真正的家人） =====
    public static final int BOND_STOWAWAY = 0;
    public static final int BOND_TOLERATED = 1;
    public static final int BOND_CARING = 2;
    public static final int BOND_FAMILY = 3;

    private static final float COOKIE_HEIGHT = 1.18f;
    private static final float RIBBON_HEIGHT = 1.52f;
    private static final EntityDimensions COOKIE_DIMS = EntityDimensions.scalable(0.52f, COOKIE_HEIGHT).withEyeHeight(0.94f);
    private static final EntityDimensions RIBBON_DIMS = EntityDimensions.scalable(0.56f, RIBBON_HEIGHT).withEyeHeight(1.22f);

    private static final DustParticleOptions COOKIE_CRUMB_DUST = new DustParticleOptions(0xC99056, 0.85f);
    private static final DustParticleOptions RIBBON_SPARK_DUST = new DustParticleOptions(0x9E2A44, 0.85f);
    private static final DustParticleOptions AMBER_GLINT_DUST = new DustParticleOptions(0xF0A838, 0.8f);
    private static final DustParticleOptions SPRAY_MIST_DUST = new DustParticleOptions(0xB8E05C, 0.9f);

    // ===== GeckoLib 5.5 动画缓存 =====
    private static final RawAnimation COOKIE_IDLE = RawAnimation.begin().thenLoop("animation.roach_cookie.idle");
    private static final RawAnimation COOKIE_WALK = RawAnimation.begin().thenLoop("animation.roach_cookie.walk");
    private static final RawAnimation COOKIE_WING = RawAnimation.begin().thenLoop("animation.roach_cookie.wing_flutter");

    private static final RawAnimation RIBBON_IDLE = RawAnimation.begin().thenLoop("animation.roach_ribbon.idle");
    private static final RawAnimation RIBBON_WALK = RawAnimation.begin().thenLoop("animation.roach_ribbon.walk");
    private static final RawAnimation RIBBON_WING = RawAnimation.begin().thenLoop("animation.roach_ribbon.wing_flutter");

    // ===== 同步数据 =====
    private static final EntityDataAccessor<Integer> DATA_VARIANT =
            SynchedEntityData.defineId(CockroachEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_POSE_STATE =
            SynchedEntityData.defineId(CockroachEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_TRUST =
            SynchedEntityData.defineId(CockroachEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_VISUAL_SCALE =
            SynchedEntityData.defineId(CockroachEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> DATA_IN_CHEST =
            SynchedEntityData.defineId(CockroachEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Optional<BlockPos>> DATA_CHEST_POS =
            SynchedEntityData.defineId(CockroachEntity.class, EntityDataSerializers.OPTIONAL_BLOCK_POS);
    private static final EntityDataAccessor<Integer> DATA_CHEST_FACING =
            SynchedEntityData.defineId(CockroachEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_PEEK_TICKS =
            SynchedEntityData.defineId(CockroachEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_FLYING =
            SynchedEntityData.defineId(CockroachEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_SQUASHED_TICKS =
            SynchedEntityData.defineId(CockroachEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_PESTICIDE_RESISTANCE =
            SynchedEntityData.defineId(CockroachEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Optional<BlockPos>> DATA_TRAPPED_POS =
            SynchedEntityData.defineId(CockroachEntity.class, EntityDataSerializers.OPTIONAL_BLOCK_POS);
    private static final EntityDataAccessor<Integer> DATA_AFFECTION =
            SynchedEntityData.defineId(CockroachEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Optional<BlockPos>> DATA_HOME_POS =
            SynchedEntityData.defineId(CockroachEntity.class, EntityDataSerializers.OPTIONAL_BLOCK_POS);
    private static final EntityDataAccessor<Integer> DATA_BED_SIDE =
            SynchedEntityData.defineId(CockroachEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_BICKER_TICKS =
            SynchedEntityData.defineId(CockroachEntity.class, EntityDataSerializers.INT);

    public enum PopReason {
        SCURRY_COOKIE,
        JUMPSCARE_RIBBON,
        FLASHBANG_TORCH,
        GENTLE_PEEK_FEED,
        TAMED_HOP_OUT,
        CHEST_BROKEN
    }

    private final AnimatableInstanceCache animCache = GeckoLibUtil.createInstanceCache(this);

    private int startleTicks = 0;
    private int fleeTicks = 0;
    private int flutterTicks = 0;
    private int stunnedTicks = 0;
    private int chestAmbientTicker = 40;
    private int seekHideChestCooldown = 120;
    private int flightTicks = 0;
    private int flightSoundTicker = 0;
    private int chitinDropCooldown = 0;
    private int chestSlipperLocksRemaining = 1;
    private int rescueTearTicks = 0;
    @Nullable
    private Vec3 flightTarget = null;
    @Nullable
    private UUID rescueTargetUuid = null;
    @Nullable
    private Vec3 fleeTarget = null;
    @Nullable
    private BlockPos avoidedChestPos = null;

    public CockroachEntity(EntityType<? extends TamableAnimal> type, Level level) {
        super(type, level);
        this.xpReward = 2;
    }

    public static AttributeSupplier.Builder createCockroachAttributes() {
        return Animal.createAnimalAttributes()
                .add(Attributes.MAX_HEALTH, 26.0)
                .add(Attributes.MOVEMENT_SPEED, 0.32)
                .add(Attributes.FLYING_SPEED, 0.55)
                .add(Attributes.ATTACK_DAMAGE, 3.0)
                .add(Attributes.FOLLOW_RANGE, 20.0)
                .add(Attributes.STEP_HEIGHT, 1.05)
                .add(Attributes.SCALE, 1.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_VARIANT, VARIANT_COOKIE);
        builder.define(DATA_POSE_STATE, CockroachPoseState.NORMAL.id());
        builder.define(DATA_TRUST, 20);
        builder.define(DATA_VISUAL_SCALE, 1.0f);
        builder.define(DATA_IN_CHEST, false);
        builder.define(DATA_CHEST_POS, Optional.empty());
        builder.define(DATA_CHEST_FACING, Direction.SOUTH.get2DDataValue());
        builder.define(DATA_PEEK_TICKS, 0);
        builder.define(DATA_FLYING, false);
        builder.define(DATA_SQUASHED_TICKS, 0);
        builder.define(DATA_PESTICIDE_RESISTANCE, 0);
        builder.define(DATA_TRAPPED_POS, Optional.empty());
        builder.define(DATA_AFFECTION, 0);
        builder.define(DATA_HOME_POS, Optional.empty());
        builder.define(DATA_BED_SIDE, 0);
        builder.define(DATA_BICKER_TICKS, 0);
    }

    public void configureAsCookie() {
        setVariant(VARIANT_COOKIE);
        applyVariantAttributes();
        this.setHealth(this.getMaxHealth());
        this.refreshDimensions();
    }

    public void configureAsRibbon() {
        setVariant(VARIANT_RIBBON);
        applyVariantAttributes();
        this.setHealth(this.getMaxHealth());
        this.refreshDimensions();
    }

    private void applyVariantAttributes() {
        AttributeInstance maxHp = this.getAttribute(Attributes.MAX_HEALTH);
        if (maxHp != null) {
            double targetHp = isRibbon() ? 32.0 : 24.0;
            maxHp.setBaseValue(targetHp);
            if (this.getHealth() > targetHp) {
                this.setHealth((float) targetHp);
            }
        }
        AttributeInstance speed = this.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.setBaseValue(isRibbon() ? 0.31 : 0.33);
        }
        AttributeInstance step = this.getAttribute(Attributes.STEP_HEIGHT);
        if (step != null && step.getBaseValue() < 1.05) {
            step.setBaseValue(1.05);
        }
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new SitWhenOrderedToGoal(this));
        this.goalSelector.addGoal(2, new RibbonAirborneGuardGoal(this));
        this.goalSelector.addGoal(3, new ScurryFleeGoal(this));
        this.goalSelector.addGoal(4, new SeekBaitedGlueTrapGoal(this));
        this.goalSelector.addGoal(5, new SeekDarkChestGoal(this));
        this.goalSelector.addGoal(6, new TemptGoal(this, 1.08, ChestRoachController::isSweetTreat, false) {
            @Override
            public boolean canUse() {
                return !isBusyLocked() && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return !isBusyLocked() && super.canContinueToUse();
            }
        });
        this.goalSelector.addGoal(7, new FollowOwnerGoal(this, 1.15, 6.0f, 2.0f) {
            @Override
            public boolean canUse() {
                return !isBusyLocked() && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return !isBusyLocked() && super.canContinueToUse();
            }
        });
        this.goalSelector.addGoal(8, new WaterAvoidingRandomStrollGoal(this, 0.9) {
            @Override
            public boolean canUse() {
                return !isBusyLocked() && startleTicks <= 0 && super.canUse();
            }
        });
        this.goalSelector.addGoal(9, new LookAtPlayerGoal(this, Player.class, 6.0f) {
            @Override
            public boolean canUse() {
                return !isInChest() && !isStunnedOrDead() && !isSquashed() && super.canUse();
            }
        });
        this.goalSelector.addGoal(10, new RandomLookAroundGoal(this) {
            @Override
            public boolean canUse() {
                return !isInChest() && !isStunnedOrDead() && !isSquashed() && !isTrapped() && super.canUse();
            }
        });
    }

    // ===== 基础属性访问器 =====

    public int getVariant() {
        return entityData.get(DATA_VARIANT);
    }

    public void setVariant(int variant) {
        int clamped = (variant == VARIANT_RIBBON) ? VARIANT_RIBBON : VARIANT_COOKIE;
        entityData.set(DATA_VARIANT, clamped);
        if (!isRibbon() && isFlying()) {
            stopFlying();
        }
        this.refreshDimensions();
    }

    public boolean isCookie() {
        return getVariant() == VARIANT_COOKIE;
    }

    public boolean isRibbon() {
        return getVariant() == VARIANT_RIBBON;
    }

    public CockroachPoseState getPoseState() {
        return CockroachPoseState.byId(entityData.get(DATA_POSE_STATE));
    }

    public void setPoseState(CockroachPoseState state) {
        entityData.set(DATA_POSE_STATE, state.id());
    }

    public int getTrust() {
        return entityData.get(DATA_TRUST);
    }

    public void setTrust(int trust) {
        entityData.set(DATA_TRUST, Mth.clamp(trust, 0, 100));
    }

    public void addTrust(int delta) {
        setTrust(getTrust() + delta);
    }

    public float getVisualScale() {
        return entityData.get(DATA_VISUAL_SCALE);
    }

    public void setVisualScale(float scale) {
        entityData.set(DATA_VISUAL_SCALE, Mth.clamp(scale, 0.5f, 1.8f));
        this.refreshDimensions();
    }

    public float getVisualHeight() {
        return (isRibbon() ? RIBBON_HEIGHT : COOKIE_HEIGHT) * getVisualScale();
    }

    @Override
    public float visualSize() {
        return getVisualHeight();
    }

    public boolean isInChest() {
        return entityData.get(DATA_IN_CHEST);
    }

    @Nullable
    public BlockPos getChestPos() {
        return entityData.get(DATA_CHEST_POS).orElse(null);
    }

    public Direction getChestFacing() {
        return Direction.from2DDataValue(entityData.get(DATA_CHEST_FACING));
    }

    public int getPeekTicks() {
        return entityData.get(DATA_PEEK_TICKS);
    }

    public boolean isChestPeeking() {
        return isInChest() && (getPoseState() == CockroachPoseState.CHEST_PEEK || getPeekTicks() > 0);
    }

    public boolean isFlying() {
        return entityData.get(DATA_FLYING);
    }

    public boolean isSquashed() {
        return entityData.get(DATA_SQUASHED_TICKS) > 0 || getPoseState() == CockroachPoseState.SQUASHED;
    }

    public int getPesticideResistance() {
        return entityData.get(DATA_PESTICIDE_RESISTANCE);
    }

    public void setPesticideResistance(int level) {
        entityData.set(DATA_PESTICIDE_RESISTANCE, Mth.clamp(level, 0, 3));
    }

    @Nullable
    public BlockPos getTrappedPos() {
        return entityData.get(DATA_TRAPPED_POS).orElse(null);
    }

    public boolean isTrapped() {
        return entityData.get(DATA_TRAPPED_POS).isPresent() || getPoseState() == CockroachPoseState.TRAPPED;
    }

    public int getAffection() {
        return entityData.get(DATA_AFFECTION);
    }

    public void setAffection(int affection) {
        entityData.set(DATA_AFFECTION, Mth.clamp(affection, 0, 200));
    }

    public void addAffection(int delta) {
        setAffection(getAffection() + delta);
    }

    public int getBondStage() {
        if (isTame() && getAffection() >= 100) {
            return BOND_FAMILY;
        }
        if (isTame() || getTrust() >= 75) {
            return BOND_CARING;
        }
        if (getTrust() >= 40) {
            return BOND_TOLERATED;
        }
        return BOND_STOWAWAY;
    }

    public boolean isCaring() {
        return getBondStage() >= BOND_CARING;
    }

    public boolean isFamily() {
        return getBondStage() >= BOND_FAMILY;
    }

    @Nullable
    public BlockPos getHomePos() {
        return entityData.get(DATA_HOME_POS).orElse(null);
    }

    public void setHomePos(@Nullable BlockPos pos) {
        entityData.set(DATA_HOME_POS, pos == null ? Optional.empty() : Optional.of(pos.immutable()));
    }

    public int getBedSide() {
        return entityData.get(DATA_BED_SIDE);
    }

    public int getBickerTicks() {
        return entityData.get(DATA_BICKER_TICKS);
    }

    public boolean isCuddlingBed() {
        return getPoseState() == CockroachPoseState.CUDDLE_BED;
    }

    public void enterCuddleBed(BlockPos bedPos, int side, int bickerTicks) {
        if (isInChest()) {
            exitChest();
        }
        if (isFlying()) {
            stopFlying();
        }
        releaseFromGlueBoard();
        this.getNavigation().stop();
        this.setOrderedToSit(false);
        this.stunnedTicks = 0;
        this.fleeTicks = 0;
        this.setDeltaMovement(Vec3.ZERO);
        setHomePos(bedPos);
        entityData.set(DATA_BED_SIDE, Mth.clamp(side, -1, 1));
        entityData.set(DATA_BICKER_TICKS, Math.max(0, bickerTicks));
        setPoseState(CockroachPoseState.CUDDLE_BED);
        double offsetX = side == 0 ? 0.0 : side * 0.78;
        this.setPos(bedPos.getX() + 0.5 + offsetX, bedPos.getY() + 0.56, bedPos.getZ() + 0.5);
    }

    public void exitCuddleBed() {
        if (isCuddlingBed()) {
            setPoseState(CockroachPoseState.NORMAL);
        }
        entityData.set(DATA_BED_SIDE, 0);
        entityData.set(DATA_BICKER_TICKS, 0);
    }

    public boolean isStunnedOrDead() {
        CockroachPoseState pose = getPoseState();
        return pose == CockroachPoseState.STUNNED_FLASH || pose == CockroachPoseState.PLAY_DEAD || stunnedTicks > 0;
    }

    public boolean isBusyLocked() {
        return isInChest() || isStunnedOrDead() || isSquashed() || isTrapped() || isFlying() || isCuddlingBed();
    }

    public boolean isFleeing() {
        return fleeTicks > 0;
    }

    public boolean isFlutting() {
        return flutterTicks > 0 || getPoseState() == CockroachPoseState.FLUTTER_GLIDE;
    }

    public boolean consumeChestSlipperLock() {
        if (chestSlipperLocksRemaining > 0) {
            chestSlipperLocksRemaining--;
            return true;
        }
        return false;
    }

    @Override
    public EntityDimensions getDefaultDimensions(Pose pose) {
        EntityDimensions base = isRibbon() ? RIBBON_DIMS : COOKIE_DIMS;
        float s = getVisualScale();
        return (Math.abs(s - 1.0f) < 0.01f) ? base : base.scale(s);
    }

    @Override
    public boolean isPickable() {
        if (isInChest()) {
            return false; // 藏箱时不挡住准星，确保右键直接命中箱子触发开箱演出
        }
        return super.isPickable();
    }

    @Override
    public boolean isPushable() {
        return !isInChest() && !isTrapped() && super.isPushable();
    }

    @Override
    public boolean isInWall() {
        if (isInChest()) {
            return false;
        }
        return super.isInWall();
    }

    @Override
    public boolean causeFallDamage(double fallDistance, float damageMultiplier, DamageSource source) {
        return false;
    }

    @Override
    public boolean canBeAffected(MobEffectInstance effect) {
        if (effect.is(MobEffects.POISON) || effect.is(MobEffects.WITHER)) {
            return false;
        }
        return super.canBeAffected(effect);
    }

    @Override
    public boolean isInvulnerableTo(ServerLevel level, DamageSource source) {
        if ((source.is(DamageTypes.IN_WALL) || source.is(DamageTypes.CRAMMING)) && isInChest()) {
            return true;
        }
        return super.isInvulnerableTo(level, source);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (isInvulnerableTo(level, source)) {
            return false;
        }
        boolean slipperHit = source.getEntity() instanceof LivingEntity le
                && ChestRoachController.isSlipperItem(le.getMainHandItem());
        if (slipperHit && isFamily() && source.getEntity() instanceof Player p && isOwnedBy(p)) {
            return false; // 已是真正的家人，主人拖鞋只是闹着玩，不扣血！
        }
        float adjusted = source.is(DamageTypeTags.IS_FIRE) ? amount * 0.5f : amount;
        if (slipperHit) {
            // 拖鞋根本拍不死蟑螂！最多留 1 点血
            adjusted = Math.min(adjusted, Math.max(0.0f, this.getHealth() - 1.0f));
        }
        boolean hit = super.hurtServer(level, source, adjusted);
        if (hit && isInChest()) {
            popOutFromChest(source.getEntity() instanceof ServerPlayer sp ? sp : null, PopReason.CHEST_BROKEN);
        }
        if (hit && slipperHit && this.getHealth() <= 1.0f) {
            this.setHealth(1.0f);
        }
        return hit;
    }

    // ===== 姐姐（绯缎）真飞行系统 =====

    public boolean canFly() {
        return isRibbon() && !isInChest() && !isTrapped() && !isSquashed() && !isStunnedOrDead();
    }

    public boolean startFlying(@Nullable Vec3 target, int durationTicks) {
        if (!canFly()) {
            return false;
        }
        this.getNavigation().stop();
        this.setOrderedToSit(false);
        this.setNoGravity(true);
        entityData.set(DATA_FLYING, true);
        setPoseState(CockroachPoseState.FLYING);
        this.flightTicks = Math.max(this.flightTicks, Math.max(20, durationTicks));
        this.flightTarget = target;
        this.flightSoundTicker = 0;

        Vec3 dm = this.getDeltaMovement();
        if (dm.y < 0.28) {
            this.setDeltaMovement(dm.x, 0.30, dm.z);
        }
        if (level() instanceof ServerLevel sl) {
            sl.playSound(null, blockPosition(), SoundEvents.PHANTOM_FLAP, SoundSource.NEUTRAL, 0.75f, 1.35f);
            sl.sendParticles(AMBER_GLINT_DUST, getX(), getY() + 0.6, getZ(), 8, 0.25, 0.15, 0.25, 0.03);
        }
        return true;
    }

    public void stopFlying() {
        if (isFlying()) {
            entityData.set(DATA_FLYING, false);
        }
        if (!isInChest()) {
            this.setNoGravity(false);
        }
        this.flightTicks = 0;
        this.flightTarget = null;
        this.rescueTargetUuid = null;
        this.rescueTearTicks = 0;
        if (getPoseState() == CockroachPoseState.FLYING) {
            setPoseState(CockroachPoseState.NORMAL);
        }
    }

    private void tickFlight(ServerLevel level) {
        if (!canFly() || isInWater()) {
            stopFlying();
            return;
        }
        this.setNoGravity(true);

        // 若正在护妹撕粘板，实时追踪被粘曲奇位置
        CockroachEntity rescueSister = null;
        if (rescueTargetUuid != null && level.getEntity(rescueTargetUuid) instanceof CockroachEntity r
                && r.isAlive() && r.isTrapped()) {
            rescueSister = r;
            BlockPos bp = r.getTrappedPos();
            if (bp != null) {
                flightTarget = new Vec3(bp.getX() + 0.5, bp.getY() + 1.18, bp.getZ() + 0.5);
                flightTicks = Math.max(flightTicks, 30);
            }
        } else if (rescueTargetUuid != null) {
            rescueTargetUuid = null;
            rescueTearTicks = 0;
        }

        if (flightTarget == null) {
            double ang = this.random.nextDouble() * Math.PI * 2.0;
            double rad = 3.0 + this.random.nextDouble() * 3.5;
            flightTarget = new Vec3(
                    getX() + Math.cos(ang) * rad,
                    getY() + 2.2 + this.random.nextDouble() * 1.4,
                    getZ() + Math.sin(ang) * rad
            );
        }

        Vec3 delta = flightTarget.subtract(this.position());
        double dist = delta.length();

        if (rescueSister != null && dist < 1.85) {
            rescueTearTicks++;
            level.sendParticles(RIBBON_SPARK_DUST, rescueSister.getX(), rescueSister.getY() + 0.45, rescueSister.getZ(),
                    3, 0.2, 0.15, 0.2, 0.02);
            if (rescueTearTicks >= 28) {
                BlockPos bp = rescueSister.getTrappedPos();
                if (bp != null && level.getBlockState(bp).is(JRBlocks.ROACH_GLUE_TRAP)) {
                    level.destroyBlock(bp, false);
                }
                rescueSister.releaseFromGlueBoard();
                rescueSister.fleeTicks = 90;
                rescueSister.fleeTarget = rescueSister.position().add(
                        (this.random.nextDouble() - 0.5) * 10.0, 0, (this.random.nextDouble() - 0.5) * 10.0);
                level.playSound(null, rescueSister.blockPosition(), SoundEvents.SHEEP_SHEAR, SoundSource.NEUTRAL, 0.9f, 1.25f);
                for (Player p : level.getEntitiesOfClass(Player.class, rescueSister.getBoundingBox().inflate(14.0))) {
                    p.sendSystemMessage(Component.literal("§d「想抓我妹妹？门都没有！」§7绯缎俯冲撕碎了粘虫板救走了曲奇！"));
                }
                rescueTargetUuid = null;
                rescueTearTicks = 0;
                flightTicks = 45;
                flightTarget = this.position().add(0, 3.0, 0);
            }
        } else {
            rescueTearTicks = 0;
        }

        if (dist > 0.35) {
            Vec3 dir = delta.scale(1.0 / dist);
            double horizSpeed = Math.min(0.42, Math.sqrt(dir.x * dir.x + dir.z * dir.z) * 0.42);
            double vx = dir.x * 0.42;
            double vy = Mth.clamp(dir.y * 0.28, -0.24, 0.28);
            double vz = dir.z * 0.42;
            if (this.horizontalCollision) {
                vy = Math.max(vy, 0.26);
            }
            Vec3 next = this.getDeltaMovement().lerp(new Vec3(vx, vy, vz), 0.28);
            if (next.horizontalDistanceSqr() > 0.42 * 0.42) {
                double scale = horizSpeed / Math.max(0.001, next.horizontalDistance());
                next = new Vec3(next.x * scale, next.y, next.z * scale);
            }
            this.setDeltaMovement(next);
            float yaw = (float) (Mth.atan2(-dir.x, dir.z) * (180.0 / Math.PI));
            this.setYRot(Mth.rotLerp(0.3f, this.getYRot(), yaw));
            this.setYBodyRot(this.getYRot());
            this.setYHeadRot(this.getYRot());
        } else {
            this.setDeltaMovement(this.getDeltaMovement().scale(0.65));
            if (rescueSister == null && flightTicks <= 0) {
                stopFlying();
                return;
            }
        }

        if (++flightSoundTicker >= 12) {
            flightSoundTicker = 0;
            level.playSound(null, blockPosition(), SoundEvents.PHANTOM_FLAP, SoundSource.NEUTRAL, 0.38f, 1.45f);
            level.sendParticles(AMBER_GLINT_DUST, getX(), getY() + 0.55, getZ(), 2, 0.22, 0.12, 0.22, 0.01);
        }

        if (flightTicks > 0) {
            flightTicks--;
        } else if (rescueSister == null) {
            stopFlying();
        }
    }

    // ===== 整活三件套交互逻辑 =====

    /** 蓝白人字拖拍打 / 飞掷命中：拍成 3 秒贴地扁片（拍不死）并震落琥珀甲片 + 呼叫姐姐护妹！ */
    public void onSlappedBySlipper(@Nullable Player attacker) {
        if (!(level() instanceof ServerLevel level)) {
            return;
        }
        // 满羁绊家人反转：不再吓跑或护妹敌对，改发温馨吐槽
        if (isFamily() && attacker != null && isOwnedBy(attacker)) {
            level.sendParticles(ParticleTypes.HEART, getX(), getY() + getVisualHeight(), getZ(), 3, 0.18, 0.12, 0.18, 0.02);
            attacker.sendSystemMessage(Component.literal(
                    isRibbon()
                            ? "§d「都一家人了，还拿这破拖鞋吓唬人，你幼稚不幼稚啊？」"
                            : "§e「嘿嘿~ 杂鱼主人想拿拖鞋跟曲奇玩吗♡」"));
            return;
        }
        if (isInChest()) {
            exitChest();
        }
        if (isFlying()) {
            stopFlying();
        }
        if (this.getHealth() < 1.0f) {
            this.setHealth(1.0f);
        }
        this.getNavigation().stop();
        this.setDeltaMovement(0.0, this.getDeltaMovement().y < 0 ? 0.0 : this.getDeltaMovement().y * 0.2, 0.0);
        entityData.set(DATA_SQUASHED_TICKS, 60);
        setPoseState(CockroachPoseState.SQUASHED);
        level.playSound(null, blockPosition(), SoundEvents.SLIME_SQUISH, SoundSource.NEUTRAL, 1.0f, 1.15f);
        level.sendParticles(isRibbon() ? RIBBON_SPARK_DUST : COOKIE_CRUMB_DUST,
                getX(), getY() + 0.2, getZ(), 14, 0.35, 0.08, 0.35, 0.04);

        if (chitinDropCooldown <= 0) {
            chitinDropCooldown = 600;
            ItemEntity drop = new ItemEntity(level, getX(), getY() + 0.35, getZ(),
                    new ItemStack(JRItems.Companion.getAMBER_CHITIN_PLATE()));
            drop.setDefaultPickUpDelay();
            level.addFreshEntity(drop);
        }

        if (attacker != null) {
            attacker.sendSystemMessage(Component.literal(
                    isRibbon()
                            ? "§c啪叽！绯缎被拍成了一张扁片……§7（根本拍不死，3 秒后她就要起飞反扑了！）"
                            : "§e啪叽！曲奇被拍扁成小饼干片了！§7（根本拍不死！）"));
        }

        // 若拍的是曲奇，通知附近 16 格内所有护卫/野生绯缎起飞护妹！
        if (isCookie()) {
            List<CockroachEntity> sisters = level.getEntitiesOfClass(CockroachEntity.class,
                    this.getBoundingBox().inflate(16.0),
                    e -> e.isAlive() && e != this && e.isRibbon() && e.canFly());
            for (CockroachEntity sister : sisters) {
                Vec3 dest = attacker != null ? attacker.getEyePosition().add(0, 0.6, 0) : this.position().add(0, 2.5, 0);
                sister.startFlying(dest, 85);
            }
        }
    }

    /** 拟除虫菊酯杀虫喷雾：0→1→2→3 级抗药基因进化，满级彻底免疫当香水回血！ */
    public void onSprayedByInsecticide(@Nullable Player sprayer) {
        if (!(level() instanceof ServerLevel level)) {
            return;
        }
        if (isInChest()) {
            BlockPos cp = getChestPos();
            Direction facing = getChestFacing();
            exitChest();
            if (cp != null) {
                this.setPos(cp.getX() + 0.5 + facing.getStepX() * 0.78, cp.getY() + 0.2,
                        cp.getZ() + 0.5 + facing.getStepZ() * 0.78);
            }
        }
        if (isFlying()) {
            stopFlying();
        }
        level.sendParticles(SPRAY_MIST_DUST, getX(), getY() + 0.6, getZ(), 10, 0.25, 0.25, 0.25, 0.03);

        int res = getPesticideResistance();
        if (res >= 3) {
            this.stunnedTicks = 0;
            if (isStunnedOrDead()) {
                setPoseState(CockroachPoseState.NORMAL);
            }
            this.heal(4.0f);
            level.sendParticles(ParticleTypes.HEART, getX(), getY() + getVisualHeight(), getZ(), 5, 0.22, 0.15, 0.22, 0.02);
            if (sprayer != null) {
                sprayer.sendSystemMessage(Component.literal(
                        isRibbon()
                                ? "§d「啊~ 是熟悉的新香水呢♪」§7（绯缎已满级抗药，反而回血了！）"
                                : "§a「好香呀，还有吗？」§7（曲奇已满级抗药，完全免疫！）"));
            }
            if (isRibbon() && canFly()) {
                Vec3 soar = sprayer != null ? sprayer.getEyePosition().add(0, 1.3, 0) : this.position().add(0, 2.8, 0);
                startFlying(soar, 65);
            }
            return;
        }

        int nextRes = res + 1;
        setPesticideResistance(nextRes);
        int stun = switch (res) {
            case 0 -> 70;
            case 1 -> 30;
            default -> 10;
        };
        this.stunnedTicks = stun;
        setPoseState(res == 0 ? CockroachPoseState.PLAY_DEAD : CockroachPoseState.STUNNED_FLASH);
        if (sprayer != null) {
            String msg = switch (res) {
                case 0 -> "§a嘶——她呛得翻肚皮抽搐了！§7（抗药进化 Lv.0 → Lv.1）";
                case 1 -> "§e好像没刚才管用了……她晃了晃触角。§7（抗药进化 Lv.1 → Lv.2）";
                default -> "§c她只是打了个喷嚏！下次怕是要彻底免疫了。§7（抗药进化 Lv.2 → Lv.3 MAX）";
            };
            sprayer.sendSystemMessage(Component.literal(msg));
        }
    }

    /** 被甜点粘虫板粘住扑腾！ */
    public void trapOnGlueBoard(BlockPos boardPos) {
        if (isInChest()) {
            exitChest();
        }
        if (isFlying()) {
            stopFlying();
        }
        this.getNavigation().stop();
        this.setDeltaMovement(Vec3.ZERO);
        entityData.set(DATA_TRAPPED_POS, Optional.of(boardPos.immutable()));
        setPoseState(CockroachPoseState.TRAPPED);
        this.setPos(boardPos.getX() + 0.5, boardPos.getY() + 0.08, boardPos.getZ() + 0.5);
        if (level() instanceof ServerLevel sl) {
            sl.playSound(null, boardPos, SoundEvents.SLIME_BLOCK_PLACE, SoundSource.BLOCKS, 0.9f, 1.2f);
            sl.sendParticles(COOKIE_CRUMB_DUST, getX(), getY() + 0.2, getZ(), 10, 0.22, 0.12, 0.22, 0.02);
        }
    }

    public void releaseFromGlueBoard() {
        entityData.set(DATA_TRAPPED_POS, Optional.empty());
        if (getPoseState() == CockroachPoseState.TRAPPED) {
            setPoseState(CockroachPoseState.NORMAL);
        }
    }

    // ===== 藏箱与开箱多结局状态机 =====

    public void enterChest(BlockPos pos, Direction facing) {
        stopFlying();
        releaseFromGlueBoard();
        this.getNavigation().stop();
        this.setOrderedToSit(false);
        this.setDeltaMovement(Vec3.ZERO);
        this.setNoGravity(true);
        this.noPhysics = true;
        this.startleTicks = 0;
        this.fleeTicks = 0;
        this.flutterTicks = 0;
        this.stunnedTicks = 0;
        this.chestSlipperLocksRemaining = 1;

        entityData.set(DATA_IN_CHEST, true);
        entityData.set(DATA_CHEST_POS, Optional.of(pos.immutable()));
        entityData.set(DATA_CHEST_FACING, facing.get2DDataValue());
        entityData.set(DATA_PEEK_TICKS, 0);
        setPoseState(CockroachPoseState.IN_CHEST);

        float yaw = facing.toYRot();
        this.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        this.setYRot(yaw);
        this.setYBodyRot(yaw);
        this.setYHeadRot(yaw);
        this.chestAmbientTicker = 45 + this.random.nextInt(45);
    }

    public void exitChest() {
        entityData.set(DATA_IN_CHEST, false);
        entityData.set(DATA_CHEST_POS, Optional.empty());
        entityData.set(DATA_PEEK_TICKS, 0);
        this.setNoGravity(false);
        this.noPhysics = false;
        if (getPoseState() == CockroachPoseState.IN_CHEST || getPoseState() == CockroachPoseState.CHEST_PEEK) {
            setPoseState(CockroachPoseState.NORMAL);
        }
    }

    public void popOutFromChest(@Nullable ServerPlayer opener, PopReason reason) {
        if (!isInChest() || !(level() instanceof ServerLevel level)) {
            return;
        }
        BlockPos cPos = getChestPos();
        if (cPos == null) {
            exitChest();
            return;
        }
        Direction facing = getChestFacing();
        Vec3 front = Vec3.atLowerCornerOf(cPos).add(
                0.5 + facing.getStepX() * 0.78,
                0.35,
                0.5 + facing.getStepZ() * 0.78
        );

        switch (reason) {
            case GENTLE_PEEK_FEED -> {
                if (opener != null) {
                    ItemStack treat = findHeldTreat(opener);
                    if (!treat.isEmpty() && !opener.getAbilities().instabuild) {
                        treat.shrink(1);
                    }
                    addTrust(35);
                    level.sendParticles(ParticleTypes.HEART,
                            cPos.getX() + 0.5 + facing.getStepX() * 0.45,
                            cPos.getY() + 0.85,
                            cPos.getZ() + 0.5 + facing.getStepZ() * 0.45,
                            4, 0.18, 0.12, 0.18, 0.02);
                    level.playSound(null, cPos, SoundEvents.CHEST_OPEN, SoundSource.BLOCKS, 0.35f, 1.35f);
                    level.playSound(null, cPos, SoundEvents.GENERIC_EAT.value(), SoundSource.NEUTRAL, 0.55f, 1.25f);

                    if (getTrust() >= 100 && !isTame()) {
                        this.tame(opener);
                        setAffection(Math.max(getAffection(), 60));
                        setHomePos(cPos);
                        exitChest();
                        this.setPos(cPos.getX() + 0.5, cPos.getY() + 0.94, cPos.getZ() + 0.5);
                        this.setDeltaMovement(facing.getStepX() * 0.12, 0.25, facing.getStepZ() * 0.12);
                        setPoseState(CockroachPoseState.NORMAL);
                        opener.sendSystemMessage(Component.literal(
                                isRibbon()
                                        ? "§d「别、别误会！只是看你一个人住这破屋子太可怜了，才勉强留下来顺手照顾一下你而已！」§7（绯缎成为你的家人伙伴了）"
                                        : "§e「哼哼~ 杂鱼主人以后可要天天给曲奇准备饼干哦！不准赶我们走啦♡」§7（曲奇从箱子里开心跳出来了！）"));
                        return;
                    } else {
                        entityData.set(DATA_PEEK_TICKS, 38);
                        setPoseState(CockroachPoseState.CHEST_PEEK);
                        opener.sendSystemMessage(Component.literal(
                                isRibbon()
                                        ? "§d「……哼，算你这笨蛋还挺识相。」§7酒红眼眸从缝里收走了零食（信任 " + getTrust() + "/100）"
                                        : "§e「杂鱼人类居然主动上供曲奇？嘿嘿，真好骗呀~」§7（信任 " + getTrust() + "/100）"));
                        return;
                    }
                }
            }
            case SCURRY_COOKIE -> {
                exitChest();
                this.avoidedChestPos = cPos.immutable();
                this.setPos(front.x, cPos.getY() + 0.38, front.z);
                float yaw = facing.toYRot();
                this.setYRot(yaw);
                this.setYHeadRot(yaw);
                this.setDeltaMovement(facing.getStepX() * 0.22, 0.36, facing.getStepZ() * 0.22);
                setPoseState(CockroachPoseState.CHEST_POP);
                this.startleTicks = 5;
                this.fleeTicks = 90;
                this.seekHideChestCooldown = 36;
                if (opener != null) {
                    Vec3 away = this.position().subtract(opener.position());
                    if (away.horizontalDistanceSqr() < 0.01) {
                        away = new Vec3(facing.getStepX(), 0, facing.getStepZ());
                    }
                    this.fleeTarget = this.position().add(away.normalize().scale(7.5));
                    opener.sendSystemMessage(Component.literal("§e「略略略~ 抓不到我吧杂鱼！」§7曲奇抱着鼓鼓的斜挎包从箱子里窜出来了！"));
                }
                level.sendParticles(COOKIE_CRUMB_DUST, front.x, cPos.getY() + 0.72, front.z, 14, 0.28, 0.18, 0.28, 0.04);
                level.playSound(null, cPos, SoundEvents.SILVERFISH_STEP, SoundSource.NEUTRAL, 0.85f, 1.35f);
                tryNibbleChestAndDropGift(level, cPos);
            }
            case JUMPSCARE_RIBBON -> {
                exitChest();
                this.avoidedChestPos = cPos.immutable();
                this.setPos(front.x, cPos.getY() + 0.52, front.z);
                this.flutterTicks = 36;
                this.fleeTicks = 70;
                this.seekHideChestCooldown = 80;
                if (opener != null) {
                    Vec3 toEye = opener.getEyePosition().subtract(this.position());
                    Vec3 dir = toEye.lengthSqr() > 0.01 ? toEye.normalize() : new Vec3(facing.getStepX(), 0.2, facing.getStepZ());
                    this.setDeltaMovement(dir.x * 0.62, Math.max(0.28, dir.y * 0.42 + 0.20), dir.z * 0.62);
                    float yawToOpener = (float) (Mth.atan2(-dir.x, dir.z) * (180.0 / Math.PI));
                    this.setYRot(yawToOpener);
                    this.setYBodyRot(yawToOpener);
                    this.setYHeadRot(yawToOpener);
                    Vec3 push = new Vec3(dir.x * 0.34, 0.12, dir.z * 0.34);
                    opener.push(push.x, push.y, push.z);
                    opener.hurtMarked = true;
                    ServerPlayNetworking.send(opener, new CockroachVisualEventPayload(
                            CockroachVisualEventPayload.EVENT_WING_JUMPSCARE, this.getId(),
                            cPos.getX(), cPos.getY(), cPos.getZ(), 24));
                    opener.sendSystemMessage(Component.literal("§c§l唰啦啦——！§r§d「偷窥女孩子的箱子？真恶心，给我滚远点！」"));
                    // 无缝进入真飞行空中盘旋威慑！
                    startFlying(opener.getEyePosition().add(facing.getStepX() * 2.0, 1.4, facing.getStepZ() * 2.0), 75);
                    this.fleeTarget = this.position().add(facing.getStepX() * 5.0 + this.random.nextGaussian() * 2.5,
                            1.5, facing.getStepZ() * 5.0 + this.random.nextGaussian() * 2.5);
                } else {
                    this.setDeltaMovement(facing.getStepX() * 0.42, 0.35, facing.getStepZ() * 0.42);
                    setPoseState(CockroachPoseState.FLUTTER_GLIDE);
                }
                level.sendParticles(RIBBON_SPARK_DUST, front.x, cPos.getY() + 0.85, front.z, 18, 0.35, 0.25, 0.35, 0.05);
                level.sendParticles(AMBER_GLINT_DUST, front.x, cPos.getY() + 0.85, front.z, 10, 0.28, 0.22, 0.28, 0.04);
                level.playSound(null, cPos, SoundEvents.PHANTOM_FLAP, SoundSource.NEUTRAL, 1.0f, 1.25f);
                level.playSound(null, cPos, SoundEvents.BEE_LOOP, SoundSource.NEUTRAL, 0.75f, 1.65f);
            }
            case FLASHBANG_TORCH -> {
                exitChest();
                this.avoidedChestPos = cPos.immutable();
                this.setPos(front.x, cPos.getY() + 0.36, front.z);
                this.setDeltaMovement(facing.getStepX() * 0.16, 0.26, facing.getStepZ() * 0.16);
                setPoseState(CockroachPoseState.PLAY_DEAD);
                this.stunnedTicks = 55;
                level.sendParticles(ParticleTypes.GLOW, cPos.getX() + 0.5, cPos.getY() + 0.85, cPos.getZ() + 0.5, 6, 0.15, 0.15, 0.15, 0.02);
                level.sendParticles(ParticleTypes.END_ROD, front.x, cPos.getY() + 0.6, front.z, 12, 0.25, 0.2, 0.25, 0.04);
                level.playSound(null, cPos, SoundEvents.FIREWORK_ROCKET_TWINKLE, SoundSource.NEUTRAL, 0.55f, 1.6f);
                if (opener != null) {
                    opener.sendSystemMessage(Component.literal("§e强光直射！箱子里的蟑螂娘捂着眼翻肚皮装死了！"));
                }
            }
            case TAMED_HOP_OUT -> {
                exitChest();
                this.setPos(cPos.getX() + 0.5, cPos.getY() + 0.94, cPos.getZ() + 0.5);
                this.setDeltaMovement(0.0, 0.22, 0.0);
                setPoseState(CockroachPoseState.NORMAL);
                this.setOrderedToSit(true);
                level.sendParticles(ParticleTypes.HEART, cPos.getX() + 0.5, cPos.getY() + 1.4, cPos.getZ() + 0.5,
                        3, 0.18, 0.12, 0.18, 0.02);
            }
            case CHEST_BROKEN -> {
                exitChest();
                this.setPos(cPos.getX() + 0.5, cPos.getY() + 0.25, cPos.getZ() + 0.5);
                this.setDeltaMovement((this.random.nextDouble() - 0.5) * 0.24, 0.26, (this.random.nextDouble() - 0.5) * 0.24);
                setPoseState(CockroachPoseState.NORMAL);
                this.fleeTicks = 60;
                this.seekHideChestCooldown = 80;
            }
        }
    }

    private void tryNibbleChestAndDropGift(ServerLevel level, BlockPos cPos) {
        if (!(level.getBlockEntity(cPos) instanceof Container container)) {
            return;
        }
        if (this.random.nextFloat() < 0.50f) {
            for (int i = 0; i < container.getContainerSize(); i++) {
                ItemStack stack = container.getItem(i);
                if (!stack.isEmpty() && isNibbleable(stack)) {
                    stack.shrink(1);
                    container.setChanged();
                    break;
                }
            }
            ItemStack gift = switch (this.random.nextInt(3)) {
                case 0 -> new ItemStack(Items.IRON_NUGGET);
                case 1 -> new ItemStack(Items.FEATHER);
                default -> new ItemStack(Items.SWEET_BERRIES);
            };
            ItemEntity drop = new ItemEntity(level, cPos.getX() + 0.5, cPos.getY() + 0.85, cPos.getZ() + 0.5, gift);
            drop.setDefaultPickUpDelay();
            level.addFreshEntity(drop);
        }
    }

    private static boolean isNibbleable(ItemStack stack) {
        return stack.is(Items.COOKIE) || stack.is(Items.CAKE) || stack.is(Items.BREAD)
                || stack.is(Items.PAPER) || stack.is(Items.SWEET_BERRIES);
    }

    private static ItemStack findHeldTreat(Player player) {
        if (ChestRoachController.isSweetTreat(player.getMainHandItem())) {
            return player.getMainHandItem();
        }
        if (ChestRoachController.isSweetTreat(player.getOffhandItem())) {
            return player.getOffhandItem();
        }
        return ItemStack.EMPTY;
    }

    // ===== 每 Tick 逻辑 =====

    @Override
    public void aiStep() {
        super.aiStep();

        if (chitinDropCooldown > 0) {
            chitinDropCooldown--;
        }

        if (isInChest()) {
            BlockPos cPos = getChestPos();
            if (cPos != null) {
                if (!level().isClientSide() && !(level().getBlockState(cPos).getBlock() instanceof ChestBlock)) {
                    popOutFromChest(null, PopReason.CHEST_BROKEN);
                    return;
                }
                Direction facing = getChestFacing();
                float yaw = facing.toYRot();
                this.setPos(cPos.getX() + 0.5, cPos.getY(), cPos.getZ() + 0.5);
                this.setDeltaMovement(Vec3.ZERO);
                this.setYRot(yaw);
                this.setYBodyRot(yaw);
                this.setYHeadRot(yaw);

                if (!level().isClientSide() && level() instanceof ServerLevel serverLevel) {
                    int peek = entityData.get(DATA_PEEK_TICKS);
                    if (peek > 0) {
                        peek--;
                        entityData.set(DATA_PEEK_TICKS, peek);
                        if (peek == 0) {
                            setPoseState(CockroachPoseState.IN_CHEST);
                            ChestRoachController.broadcastChestEvent(serverLevel, cPos,
                                    CockroachVisualEventPayload.EVENT_CHEST_SHIVER, this.getId(), 12);
                        }
                    } else if (--chestAmbientTicker <= 0) {
                        chestAmbientTicker = 55 + this.random.nextInt(45);
                        if (isCookie()) {
                            serverLevel.playSound(null, cPos, SoundEvents.GENERIC_EAT.value(), SoundSource.NEUTRAL, 0.28f, 1.35f);
                            serverLevel.sendParticles(COOKIE_CRUMB_DUST,
                                    cPos.getX() + 0.5 + facing.getStepX() * 0.42,
                                    cPos.getY() + 0.62,
                                    cPos.getZ() + 0.5 + facing.getStepZ() * 0.42,
                                    2, 0.14, 0.04, 0.14, 0.01);
                        } else {
                            serverLevel.playSound(null, cPos, SoundEvents.SILVERFISH_STEP, SoundSource.NEUTRAL, 0.24f, 0.9f);
                            serverLevel.sendParticles(RIBBON_SPARK_DUST,
                                    cPos.getX() + 0.5 + facing.getStepX() * 0.42,
                                    cPos.getY() + 0.62,
                                    cPos.getZ() + 0.5 + facing.getStepZ() * 0.42,
                                    1, 0.12, 0.04, 0.12, 0.01);
                        }
                    }
                }
            } else if (!level().isClientSide()) {
                exitChest();
            }
            return;
        }

        // 钻被窝/争位置拌嘴状态
        if (isCuddlingBed()) {
            this.getNavigation().stop();
            this.setDeltaMovement(Vec3.ZERO);
            int bicker = entityData.get(DATA_BICKER_TICKS);
            if (bicker > 0) {
                bicker--;
                entityData.set(DATA_BICKER_TICKS, bicker);
                if (!level().isClientSide() && level() instanceof ServerLevel sl && bicker % 20 == 0) {
                    sl.sendParticles(ParticleTypes.HEART, getX(), getY() + getVisualHeight(), getZ(),
                            1, 0.12, 0.08, 0.12, 0.01);
                }
            }
            return;
        }

        // 粘板锁定检查
        BlockPos trapPos = getTrappedPos();
        if (trapPos != null) {
            if (!level().isClientSide() && !level().getBlockState(trapPos).is(JRBlocks.ROACH_GLUE_TRAP)) {
                releaseFromGlueBoard();
            } else {
                this.getNavigation().stop();
                this.setPos(trapPos.getX() + 0.5, trapPos.getY() + 0.08, trapPos.getZ() + 0.5);
                this.setDeltaMovement(Vec3.ZERO);
            }
        }

        // 拍扁倒计时与“啪”地弹回
        int sq = entityData.get(DATA_SQUASHED_TICKS);
        if (sq > 0) {
            sq--;
            entityData.set(DATA_SQUASHED_TICKS, sq);
            this.getNavigation().stop();
            if (sq == 0) {
                if (isTrapped()) {
                    setPoseState(CockroachPoseState.TRAPPED);
                } else {
                    setPoseState(CockroachPoseState.NORMAL);
                    this.setDeltaMovement(0.0, 0.36, 0.0);
                    if (!level().isClientSide() && level() instanceof ServerLevel sl) {
                        sl.playSound(null, blockPosition(), SoundEvents.SLIME_JUMP, SoundSource.NEUTRAL, 0.7f, 1.4f);
                        if (isRibbon()) {
                            startFlying(this.position().add(0, 2.5, 0), 70);
                        }
                    }
                }
            }
            return;
        }

        if (!level().isClientSide() && level() instanceof ServerLevel serverLevel && isFlying()) {
            tickFlight(serverLevel);
            return;
        }

        if (seekHideChestCooldown > 0) {
            seekHideChestCooldown--;
        }
        if (startleTicks > 0) {
            startleTicks--;
            this.getNavigation().stop();
            this.setDeltaMovement(this.getDeltaMovement().multiply(0.4, 1.0, 0.4));
            if (startleTicks == 0 && getPoseState() == CockroachPoseState.CHEST_POP) {
                setPoseState(CockroachPoseState.NORMAL);
            }
        }
        if (flutterTicks > 0) {
            flutterTicks--;
            Vec3 dm = this.getDeltaMovement();
            if (!this.onGround() && dm.y < -0.08) {
                this.setDeltaMovement(dm.x, Math.max(dm.y, -0.08), dm.z);
            }
            if (flutterTicks == 0 && getPoseState() == CockroachPoseState.FLUTTER_GLIDE) {
                setPoseState(CockroachPoseState.NORMAL);
            }
        }
        if (stunnedTicks > 0) {
            stunnedTicks--;
            this.getNavigation().stop();
            if (stunnedTicks == 0 && !isTrapped()) {
                setPoseState(CockroachPoseState.NORMAL);
                this.fleeTicks = 60;
            }
        }
        if (fleeTicks > 0) {
            fleeTicks--;
            if (fleeTicks == 0) {
                fleeTarget = null;
            }
        }
    }

    // ===== 实体右键交互 =====

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (isInChest()) {
            return InteractionResult.PASS;
        }
        ItemStack stack = player.getItemInHand(hand);

        // 粘虫板上潜行空手温柔抱下解救（关键破冰转折点！）
        if (isTrapped() && stack.isEmpty() && (player.isShiftKeyDown() || player.isCrouching())) {
            if (!level().isClientSide()) {
                releaseFromGlueBoard();
                addTrust(35);
                addAffection(15);
                if (level() instanceof ServerLevel sl) {
                    sl.sendParticles(ParticleTypes.HEART, getX(), getY() + getVisualHeight(), getZ(),
                            5, 0.2, 0.15, 0.2, 0.02);
                    if (isCookie()) {
                        player.sendSystemMessage(Component.literal(
                                "§e「才、才不是在谢谢杂鱼人类呢……不过看你手这么轻，曲奇勉强原谅你一次啦♡」§7（信任 " + getTrust() + "/100）"));
                        // 温柔放生妹妹同步软化附近野生绯缎！
                        List<CockroachEntity> sisters = sl.getEntitiesOfClass(CockroachEntity.class,
                                this.getBoundingBox().inflate(16.0),
                                e -> e.isAlive() && e != this && e.isRibbon() && !e.isTame());
                        for (CockroachEntity sister : sisters) {
                            sister.addTrust(25);
                            sister.addAffection(15);
                            sl.sendParticles(ParticleTypes.HEART, sister.getX(), sister.getY() + sister.getVisualHeight(), sister.getZ(),
                                    3, 0.18, 0.12, 0.18, 0.02);
                        }
                        if (!sisters.isEmpty()) {
                            player.sendSystemMessage(Component.literal("§d「……哼，算你这笨蛋还有点良心，没欺负她。」§7（附近绯缎好感上升！）"));
                        }
                    } else {
                        player.sendSystemMessage(Component.literal(
                                "§d「别以为帮了我一次我就会感激你……不过，谢谢。」§7（信任 " + getTrust() + "/100）"));
                    }
                }
            }
            return InteractionResult.SUCCESS;
        }

        if (ChestRoachController.isSweetTreat(stack)) {
            if (!level().isClientSide()) {
                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                }
                int gain = isTrapped() ? 50 : 35;
                addTrust(gain);
                addAffection(isTame() ? 12 : 8);
                this.heal(4.0f);
                if (level() instanceof ServerLevel sl) {
                    sl.sendParticles(ParticleTypes.HEART, getX(), getY() + getVisualHeight(), getZ(),
                            4, 0.2, 0.15, 0.2, 0.02);
                    sl.playSound(null, blockPosition(), SoundEvents.GENERIC_EAT.value(), SoundSource.NEUTRAL, 0.7f, 1.25f);
                }
                if (!isTame() && getTrust() >= 100) {
                    this.tame(player);
                    setAffection(Math.max(getAffection(), 60));
                    if (getHomePos() == null) {
                        setHomePos(blockPosition());
                    }
                    this.setOrderedToSit(false);
                    player.sendSystemMessage(Component.literal(
                            isRibbon()
                                    ? "§d「别、别误会！只是看你一个人住这破屋子太可怜了，才勉强留下来顺手照顾一下你而已！」§7（绯缎已被驯服）"
                                    : "§e「哼哼~ 杂鱼主人以后可要天天给曲奇准备饼干哦！不准赶我们走啦♡」§7（曲奇已被驯服）"));
                } else if (!isTame()) {
                    player.sendSystemMessage(Component.literal(
                            isRibbon()
                                    ? "§d「……哼，味道勉强还行吧。」§7（信任 " + getTrust() + "/100）"
                                    : "§e「哇啊，笨蛋人类真的乖乖进贡甜点啦♡」§7（信任 " + getTrust() + "/100）"));
                } else if (isFamily()) {
                    player.sendSystemMessage(Component.literal(
                            isRibbon()
                                    ? "§d「……谢、谢谢。下次你也记得留一份给自己啊，笨蛋。」§7（羁绊 " + getAffection() + "）"
                                    : "§e「嘿嘿~ 最喜欢杂鱼主人啦，以后每天都要一起吃曲奇哦♡」§7（羁绊 " + getAffection() + "）"));
                }
            }
            return InteractionResult.SUCCESS;
        }

        if (isTame() && isOwnedBy(player) && stack.isEmpty()) {
            if (!level().isClientSide()) {
                if (player.isShiftKeyDown()) {
                    BlockPos nearChest = findNearbyOpenableChest(2);
                    if (nearChest != null) {
                        BlockState bs = level().getBlockState(nearChest);
                        Direction facing = bs.hasProperty(ChestBlock.FACING) ? bs.getValue(ChestBlock.FACING) : Direction.SOUTH;
                        enterChest(nearChest, facing);
                        player.sendSystemMessage(Component.literal("§7她悄悄钻进箱子里当猫窝啦~"));
                        return InteractionResult.SUCCESS;
                    }
                }
                stopFlying();
                boolean nextSit = !isOrderedToSit();
                setOrderedToSit(nextSit);
                this.getNavigation().stop();
                player.sendSystemMessage(Component.literal(nextSit ? "§7她乖乖坐下了。" : "§7她晃晃触角跟上来了。"));
            }
            return InteractionResult.SUCCESS;
        }
        return super.mobInteract(player, hand);
    }

    @Nullable
    private BlockPos findNearbyOpenableChest(int radius) {
        BlockPos origin = blockPosition();
        BlockPos best = null;
        double bestDistSq = Double.MAX_VALUE;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    BlockPos p = origin.offset(dx, dy, dz);
                    if (level().getBlockState(p).getBlock() instanceof ChestBlock
                            && ChestRoachController.findRoachesInChest(level(), p).isEmpty()) {
                        double d = p.distSqr(origin);
                        if (d < bestDistSq) {
                            bestDistSq = d;
                            best = p;
                        }
                    }
                }
            }
        }
        return best;
    }

    @Override
    public boolean isFood(ItemStack stack) {
        return ChestRoachController.isSweetTreat(stack);
    }

    @Nullable
    @Override
    public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob otherParent) {
        return null;
    }

    // ===== GeckoLib 5.5 动画控制器 =====

    public String resolveActiveAnimationName(boolean moving) {
        boolean ribbon = isRibbon();
        if (isFlying() || isFlutting() || (ribbon && getPoseState() == CockroachPoseState.CHEST_POP)) {
            return ribbon ? "animation.roach_ribbon.wing_flutter" : "animation.roach_cookie.wing_flutter";
        }
        if (moving) {
            return ribbon ? "animation.roach_ribbon.walk" : "animation.roach_cookie.walk";
        }
        return ribbon ? "animation.roach_ribbon.idle" : "animation.roach_cookie.idle";
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>("main", 4, state -> {
            boolean ribbon = isRibbon();
            if (isInChest() || isStunnedOrDead() || isSquashed()) {
                return state.setAndContinue(ribbon ? RIBBON_IDLE : COOKIE_IDLE);
            }
            if (isFlying() || isFlutting() || (ribbon && getPoseState() == CockroachPoseState.CHEST_POP)) {
                return state.setAndContinue(ribbon ? RIBBON_WING : COOKIE_WING);
            }
            if (state.isMoving() || isFleeing()) {
                return state.setAndContinue(ribbon ? RIBBON_WALK : COOKIE_WALK);
            }
            return state.setAndContinue(ribbon ? RIBBON_IDLE : COOKIE_IDLE);
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animCache;
    }

    // ===== 存档持久化（MC 26.1.2 ValueInput/ValueOutput） =====

    @Override
    protected void addAdditionalSaveData(ValueOutput out) {
        super.addAdditionalSaveData(out);
        out.putInt("RoachVariant", getVariant());
        out.putInt("RoachPose", getPoseState().id());
        out.putInt("RoachTrust", getTrust());
        out.putFloat("RoachScale", getVisualScale());
        out.putBoolean("RoachInChest", isInChest());
        out.putBoolean("RoachFlying", isFlying());
        out.putInt("RoachPesticideRes", getPesticideResistance());
        out.putInt("RoachAffection", getAffection());
        BlockPos hp = getHomePos();
        if (hp != null) {
            out.putInt("RoachHomeX", hp.getX());
            out.putInt("RoachHomeY", hp.getY());
            out.putInt("RoachHomeZ", hp.getZ());
        }
        BlockPos cp = getChestPos();
        if (cp != null) {
            out.putInt("RoachChestX", cp.getX());
            out.putInt("RoachChestY", cp.getY());
            out.putInt("RoachChestZ", cp.getZ());
        }
        out.putInt("RoachChestFacing", entityData.get(DATA_CHEST_FACING));
    }

    @Override
    protected void readAdditionalSaveData(ValueInput in) {
        super.readAdditionalSaveData(in);
        setVariant(in.getIntOr("RoachVariant", VARIANT_COOKIE));
        applyVariantAttributes();
        setPoseState(CockroachPoseState.byId(in.getIntOr("RoachPose", CockroachPoseState.NORMAL.id())));
        setTrust(in.getIntOr("RoachTrust", 20));
        setVisualScale(in.getFloatOr("RoachScale", 1.0f));
        setPesticideResistance(in.getIntOr("RoachPesticideRes", 0));
        setAffection(in.getIntOr("RoachAffection", 0));
        if (in.contains("RoachHomeX")) {
            setHomePos(new BlockPos(
                    in.getIntOr("RoachHomeX", blockPosition().getX()),
                    in.getIntOr("RoachHomeY", blockPosition().getY()),
                    in.getIntOr("RoachHomeZ", blockPosition().getZ())
            ));
        }
        boolean savedInChest = in.getBooleanOr("RoachInChest", false);
        int facingId = in.getIntOr("RoachChestFacing", Direction.SOUTH.get2DDataValue());
        entityData.set(DATA_CHEST_FACING, facingId);
        if (savedInChest) {
            BlockPos cp = new BlockPos(
                    in.getIntOr("RoachChestX", blockPosition().getX()),
                    in.getIntOr("RoachChestY", blockPosition().getY()),
                    in.getIntOr("RoachChestZ", blockPosition().getZ())
            );
            enterChest(cp, Direction.from2DDataValue(facingId));
        } else if (in.getBooleanOr("RoachFlying", false) && isRibbon()) {
            startFlying(null, 80);
        }
    }

    // ===== 内部 AI Goals =====

    /** 姐姐（绯缎）空中护卫 AI：护妹撕粘板、举拖鞋警戒起飞、驯服远距伴飞、偶尔空中巡航。 */
    private static final class RibbonAirborneGuardGoal extends Goal {
        private final CockroachEntity roach;

        private RibbonAirborneGuardGoal(CockroachEntity roach) {
            this.roach = roach;
        }

        @Override
        public boolean canUse() {
            return roach.isRibbon() && roach.canFly() && !roach.isFlying() && !roach.isOrderedToSit();
        }

        @Override
        public void tick() {
            // 1. 护妹优先：14 格内发现被粘虫板粘住或被拖鞋拍扁的曲奇
            List<CockroachEntity> trappedCookies = roach.level().getEntitiesOfClass(CockroachEntity.class,
                    roach.getBoundingBox().inflate(14.0),
                    e -> e.isAlive() && e.isCookie() && e.isTrapped());
            if (!trappedCookies.isEmpty()) {
                CockroachEntity target = trappedCookies.getFirst();
                roach.rescueTargetUuid = target.getUUID();
                roach.rescueTearTicks = 0;
                roach.startFlying(target.position().add(0, 1.2, 0), 140);
                return;
            }

            // 2. 举蓝白人字拖警戒升空（已是满羁绊家人时对主人不再警戒！）
            List<Player> slipperPlayers = roach.level().getEntitiesOfClass(Player.class,
                    roach.getBoundingBox().inflate(7.5),
                    p -> !p.isSpectator() && !(roach.isFamily() && roach.isOwnedBy(p))
                            && !roach.isOwnedBy(p)
                            && (ChestRoachController.isSlipperItem(p.getMainHandItem())
                            || ChestRoachController.isSlipperItem(p.getOffhandItem())));
            if (!slipperPlayers.isEmpty()) {
                Player threat = slipperPlayers.getFirst();
                Vec3 away = roach.position().subtract(threat.position());
                if (away.horizontalDistanceSqr() < 0.01) {
                    away = new Vec3(1, 0, 0);
                }
                Vec3 hover = roach.position().add(away.normalize().scale(2.5)).add(0, 2.8, 0);
                roach.startFlying(hover, 65);
                return;
            }

            // 3. 已驯服绯缎远距/高差伴飞追上主人
            if (roach.isTame() && roach.getOwner() instanceof Player owner) {
                double distSq = roach.distanceToSqr(owner);
                double dy = Math.abs(owner.getY() - roach.getY());
                if (distSq > 81.0 || dy > 2.5) {
                    roach.startFlying(owner.position().add(0, 1.8, 0), 90);
                    return;
                }
            }

            // 4. 野生绯缎偶尔短距空中巡航
            if (!roach.isTame() && roach.random.nextInt(180) == 0) {
                double ang = roach.random.nextDouble() * Math.PI * 2.0;
                Vec3 patrol = roach.position().add(Math.cos(ang) * 4.5, 2.6, Math.sin(ang) * 4.5);
                roach.startFlying(patrol, 65);
            }
        }
    }

    private static final class ScurryFleeGoal extends Goal {
        private final CockroachEntity roach;

        private ScurryFleeGoal(CockroachEntity roach) {
            this.roach = roach;
            this.setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return !roach.isBusyLocked() && roach.startleTicks <= 0
                    && roach.fleeTicks > 0 && roach.fleeTarget != null;
        }

        @Override
        public boolean canContinueToUse() {
            return canUse() && !roach.getNavigation().isDone();
        }

        @Override
        public void start() {
            if (roach.fleeTarget != null) {
                roach.getNavigation().moveTo(roach.fleeTarget.x, roach.fleeTarget.y, roach.fleeTarget.z, 1.38);
            }
        }
    }

    /** 野生蟑螂娘闻到 10 格内带诱饵粘虫板的甜味时会主动凑过去踩陷阱！ */
    private static final class SeekBaitedGlueTrapGoal extends Goal {
        private final CockroachEntity roach;
        @Nullable
        private BlockPos targetTrap;

        private SeekBaitedGlueTrapGoal(CockroachEntity roach) {
            this.roach = roach;
            this.setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (roach.isBusyLocked() || roach.isTame() || roach.fleeTicks > 0 || roach.startleTicks > 0) {
                return false;
            }
            if (roach.random.nextInt(45) != 0) {
                return false;
            }
            targetTrap = findBaitedTrap();
            return targetTrap != null;
        }

        @Override
        public boolean canContinueToUse() {
            return targetTrap != null && !roach.isBusyLocked() && !roach.isTame()
                    && roach.level().getBlockState(targetTrap).is(JRBlocks.ROACH_GLUE_TRAP)
                    && roach.level().getBlockState(targetTrap).getValue(RoachGlueTrapBlock.BAITED);
        }

        @Override
        public void start() {
            if (targetTrap != null) {
                roach.getNavigation().moveTo(targetTrap.getX() + 0.5, targetTrap.getY(), targetTrap.getZ() + 0.5, 1.05);
            }
        }

        @Nullable
        private BlockPos findBaitedTrap() {
            BlockPos origin = roach.blockPosition();
            BlockPos best = null;
            double bestDistSq = Double.MAX_VALUE;
            for (int dx = -10; dx <= 10; dx++) {
                for (int dy = -2; dy <= 2; dy++) {
                    for (int dz = -10; dz <= 10; dz++) {
                        BlockPos p = origin.offset(dx, dy, dz);
                        BlockState bs = roach.level().getBlockState(p);
                        if (!bs.is(JRBlocks.ROACH_GLUE_TRAP) || !bs.getValue(RoachGlueTrapBlock.BAITED)) continue;
                        double d = p.distSqr(origin);
                        if (d < bestDistSq) {
                            bestDistSq = d;
                            best = p;
                        }
                    }
                }
            }
            return best;
        }
    }

    /** 野生逃跑或闲逛时寻找附近 10 格内的空暗箱钻入，形成“连环躲猫猫”喜剧效果。 */
    private static final class SeekDarkChestGoal extends Goal {
        private final CockroachEntity roach;
        @Nullable
        private BlockPos targetChest;

        private SeekDarkChestGoal(CockroachEntity roach) {
            this.roach = roach;
            this.setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (roach.isBusyLocked() || roach.isTame() || roach.startleTicks > 0) {
                return false;
            }
            if (roach.seekHideChestCooldown > 0) {
                return false;
            }
            if (roach.fleeTicks <= 0 && roach.random.nextInt(90) != 0) {
                return false;
            }
            targetChest = findDarkChest();
            return targetChest != null;
        }

        @Override
        public boolean canContinueToUse() {
            return targetChest != null && !roach.isBusyLocked()
                    && roach.level().getBlockState(targetChest).getBlock() instanceof ChestBlock
                    && roach.distanceToSqr(Vec3.atCenterOf(targetChest)) < 144.0;
        }

        @Override
        public void start() {
            if (targetChest != null) {
                roach.getNavigation().moveTo(targetChest.getX() + 0.5, targetChest.getY(), targetChest.getZ() + 0.5,
                        roach.fleeTicks > 0 ? 1.42 : 1.05);
            }
        }

        @Override
        public void tick() {
            if (targetChest == null) return;
            if (roach.distanceToSqr(Vec3.atCenterOf(targetChest)) <= 2.9) {
                BlockState bs = roach.level().getBlockState(targetChest);
                if (bs.getBlock() instanceof ChestBlock && ChestRoachController.findRoachesInChest(roach.level(), targetChest).isEmpty()) {
                    Direction facing = bs.hasProperty(ChestBlock.FACING) ? bs.getValue(ChestBlock.FACING) : Direction.SOUTH;
                    roach.enterChest(targetChest, facing);
                    if (roach.level() instanceof ServerLevel sl) {
                        sl.playSound(null, targetChest, SoundEvents.CHEST_CLOSE, SoundSource.BLOCKS, 0.35f, 1.4f);
                    }
                    roach.avoidedChestPos = null;
                    roach.seekHideChestCooldown = 120;
                }
                targetChest = null;
            }
        }

        @Nullable
        private BlockPos findDarkChest() {
            BlockPos origin = roach.blockPosition();
            BlockPos best = null;
            double bestDistSq = Double.MAX_VALUE;
            for (int dx = -8; dx <= 8; dx++) {
                for (int dy = -2; dy <= 2; dy++) {
                    for (int dz = -8; dz <= 8; dz++) {
                        BlockPos p = origin.offset(dx, dy, dz);
                        if (p.equals(roach.avoidedChestPos)) continue;
                        BlockState bs = roach.level().getBlockState(p);
                        if (!(bs.getBlock() instanceof ChestBlock)) continue;
                        if (roach.level().getMaxLocalRawBrightness(p.above()) > 5) continue;
                        if (!ChestRoachController.findRoachesInChest(roach.level(), p).isEmpty()) continue;
                        double d = p.distSqr(origin);
                        if (d < bestDistSq) {
                            bestDistSq = d;
                            best = p;
                        }
                    }
                }
            }
            return best;
        }
    }
}
