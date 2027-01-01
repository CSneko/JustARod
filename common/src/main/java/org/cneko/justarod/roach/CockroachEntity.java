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
import net.minecraft.core.component.DataComponents;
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
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Input;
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
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.cneko.justarod.api.VisualSized;
import org.cneko.justarod.block.JRBlocks;
import org.cneko.justarod.item.JRItems;
import org.cneko.justarod.packet.CockroachVisualEventPayload;
import org.cneko.justarod.sound.JRSounds;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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

    public static final float COOKIE_DEFAULT_SCALE = 1.0f;
    public static final float RIBBON_DEFAULT_SCALE = 1.50f;

    // ===== 病娇高空抛下 → 反悔极限救下状态 =====
    public static final int SKY_DROP_NONE = 0;
    public static final int SKY_DROP_ASCENDING = 1;
    public static final int SKY_DROP_DROPPED = 2;
    public static final int SKY_DROP_DIVING_CATCH = 3;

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
    private static final DustParticleOptions YANDERE_DUST = new DustParticleOptions(0xB8184A, 0.95f);

    // ===== GeckoLib 5.5 动画缓存（v9 全 23 段动作 + 4 段病娇高张力专属动作） =====
    private static final String[] ANIM_KEYS = {
            "idle", "walk", "run", "fly", "glide", "flight", "carry_fly", "wing_flutter",
            "wave", "bow", "hop", "high_five", "dance", "scout", "startle",
            "doze", "sit", "lap_pillow", "cuddle_sleep", "pet_nuzzle", "give_care", "eat",
            "trapped_struggle",
            "yandere_stare", "yandere_pounce", "yandere_lock_idle", "yandere_melt"
    };

    private static final Map<String, RawAnimation> COOKIE_ANIMS = buildAnimMap("roach_cookie");
    private static final Map<String, RawAnimation> RIBBON_ANIMS = buildAnimMap("roach_ribbon");

    private static Map<String, RawAnimation> buildAnimMap(String prefix) {
        Map<String, RawAnimation> map = new HashMap<>(ANIM_KEYS.length);
        for (String key : ANIM_KEYS) {
            map.put(key, RawAnimation.begin().thenLoop("animation." + prefix + "." + key));
        }
        return Map.copyOf(map);
    }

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
    private static final EntityDataAccessor<Integer> DATA_EMOTE =
            SynchedEntityData.defineId(CockroachEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_EMOTE_TICKS =
            SynchedEntityData.defineId(CockroachEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_RUNNING =
            SynchedEntityData.defineId(CockroachEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_GLIDING =
            SynchedEntityData.defineId(CockroachEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_CARRY_GLIDING =
            SynchedEntityData.defineId(CockroachEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_LAP_PILLOW =
            SynchedEntityData.defineId(CockroachEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_RESTING_ON_LAP =
            SynchedEntityData.defineId(CockroachEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_LAP_PET_TICKS =
            SynchedEntityData.defineId(CockroachEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_RESCUE_SPRINTING =
            SynchedEntityData.defineId(CockroachEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_RESCUE_AFTERMATH_TICKS =
            SynchedEntityData.defineId(CockroachEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_EXPRESSION_OVERRIDE =
            SynchedEntityData.defineId(CockroachEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_EXPRESSION_OVERRIDE_TICKS =
            SynchedEntityData.defineId(CockroachEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_JEALOUSY =
            SynchedEntityData.defineId(CockroachEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<String> DATA_SPEECH_TEXT =
            SynchedEntityData.defineId(CockroachEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> DATA_SPEECH_TICKS =
            SynchedEntityData.defineId(CockroachEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_SPEECH_MAX_TICKS =
            SynchedEntityData.defineId(CockroachEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_YANDERE_LOCK_TARGET_ID =
            SynchedEntityData.defineId(CockroachEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_BEHIND_STARE =
            SynchedEntityData.defineId(CockroachEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_BED_YANDERE_STARE =
            SynchedEntityData.defineId(CockroachEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_YANDERE_POUNCE_TICKS =
            SynchedEntityData.defineId(CockroachEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_YANDERE_MELT_TICKS =
            SynchedEntityData.defineId(CockroachEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_YANDERE_PINCER_TICKS =
            SynchedEntityData.defineId(CockroachEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_YANDERE_LOCK_STRUGGLES =
            SynchedEntityData.defineId(CockroachEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_YANDERE_LOCK_CALMS =
            SynchedEntityData.defineId(CockroachEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_YANDERE_SKY_DROP_STAGE =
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
    private int carryAffectionCooldown = 0;
    private int carrySoundTicker = 0;
    private int lapPillowTick = 0;
    private int lapAffectionCooldown = 0;
    private int lapSnuggleCooldown = 0;
    private int trappedHintCooldown = 0;
    private int yandereLockTicks = 0;
    private int yandereLockStruggles = 0;
    private int yandereLockCalmCount = 0;
    private int yandereLockInputCooldown = 0;
    private int yandereLockCooldown = 0;
    private boolean yandereLockPrevShift = false;
    private boolean yandereLockPrevJump = false;
    private int behindStareTicks = 0;
    private int behindStareCaughtTicks = 0;
    private int behindStareCooldown = 0;
    private int weaponApproachSayCooldown = 0;
    private int chestStalkCooldown = 0;
    private int cueCooldownTicks = 0;
    @Nullable
    private UUID skyDropTargetUuid = null;
    private double skyDropOriginX = 0.0;
    private double skyDropOriginZ = 0.0;
    private double skyDropStartY = 0.0;
    private double skyDropPeakY = 0.0;
    private int skyDropTicks = 0;
    private int skyDropEscapeAttempts = 0;
    private boolean skyDropPrevShift = false;
    private boolean skyDropCatchAftermath = false;
    @Nullable
    private UUID rescueSprintPlayerUuid = null;
    private int rescueSprintTicks = 0;
    private boolean rescueSprintLava = false;
    private boolean carryWasRescue = false;
    private boolean carryDangerRescue = false;
    private int carryAutoLiftTicks = 0;
    @Nullable
    private Vec3 rescueSafeTarget = null;
    private int chitinDropCooldown = 0;
    private int chestSlipperLocksRemaining = 1;
    private int rescueTearTicks = 0;
    private int petCooldown = 0;
    private int ambientEmoteCooldown = 160;
    private int highFiveCooldown = 200;
    @Nullable
    private UUID guardTargetUuid = null;
    private int guardTicks = 0;
    private int guardHitCooldown = 0;
    private int guardCookieCooldown = 0;
    private String lastSpokenLine = "";
    private String queuedSpeechText = "";
    private int queuedSpeechDelay = 0;
    private int queuedSpeechDuration = 0;
    @Nullable
    private Vec3 flightTarget = null;
    @Nullable
    private UUID rescueTargetUuid = null;
    @Nullable
    private Vec3 fleeTarget = null;
    @Nullable
    private BlockPos avoidedChestPos = null;
    @Nullable
    private BlockPos claimedChestPos = null;
    @Nullable
    private BlockPos lastChestPos = null;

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
        builder.define(DATA_EMOTE, CockroachEmote.NONE.id());
        builder.define(DATA_EMOTE_TICKS, 0);
        builder.define(DATA_RUNNING, false);
        builder.define(DATA_GLIDING, false);
        builder.define(DATA_CARRY_GLIDING, false);
        builder.define(DATA_LAP_PILLOW, false);
        builder.define(DATA_RESTING_ON_LAP, false);
        builder.define(DATA_LAP_PET_TICKS, 0);
        builder.define(DATA_RESCUE_SPRINTING, false);
        builder.define(DATA_RESCUE_AFTERMATH_TICKS, 0);
        builder.define(DATA_EXPRESSION_OVERRIDE, -1);
        builder.define(DATA_EXPRESSION_OVERRIDE_TICKS, 0);
        builder.define(DATA_JEALOUSY, 0);
        builder.define(DATA_SPEECH_TEXT, "");
        builder.define(DATA_SPEECH_TICKS, 0);
        builder.define(DATA_SPEECH_MAX_TICKS, 0);
        builder.define(DATA_YANDERE_LOCK_TARGET_ID, -1);
        builder.define(DATA_BEHIND_STARE, false);
        builder.define(DATA_BED_YANDERE_STARE, false);
        builder.define(DATA_YANDERE_POUNCE_TICKS, 0);
        builder.define(DATA_YANDERE_MELT_TICKS, 0);
        builder.define(DATA_YANDERE_PINCER_TICKS, 0);
        builder.define(DATA_YANDERE_LOCK_STRUGGLES, 0);
        builder.define(DATA_YANDERE_LOCK_CALMS, 0);
        builder.define(DATA_YANDERE_SKY_DROP_STAGE, SKY_DROP_NONE);
    }

    public void configureAsCookie() {
        setVariant(VARIANT_COOKIE);
        setVisualScale(COOKIE_DEFAULT_SCALE);
        applyVariantAttributes();
        this.setHealth(this.getMaxHealth());
        this.refreshDimensions();
    }

    public void configureAsRibbon() {
        setVariant(VARIANT_RIBBON);
        setVisualScale(RIBBON_DEFAULT_SCALE);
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
        entityData.set(DATA_VISUAL_SCALE, Mth.clamp(scale, 0.5f, 2.2f));
        this.refreshDimensions();
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_VISUAL_SCALE.equals(key) || DATA_VARIANT.equals(key)) {
            this.refreshDimensions();
        }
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
        int before = getAffection();
        setAffection(before + delta);
        if (before < 100 && getAffection() >= 100 && isTame() && level() instanceof ServerLevel sl) {
            if (!isBusyLocked()) {
                playEmote(CockroachEmote.DANCE);
            }
            sl.sendParticles(ParticleTypes.HEART, getX(), getY() + getVisualHeight(), getZ(),
                    10, 0.35, 0.25, 0.35, 0.03);
            if (getOwner() instanceof Player owner) {
                say(RoachDialogue.pick(this, RoachDialogue.FAMILY_MILESTONE_COOKIE, RoachDialogue.FAMILY_MILESTONE_RIBBON), 120);
                owner.sendOverlayMessage(Component.literal(
                        isRibbon() ? "§d羁绊突破 100 · 绯缎已成为「真正的家人」" : "§e羁绊突破 100 · 曲奇已成为「真正的家人」"));
            }
        }
    }

    public String getSpeechText() {
        return entityData.get(DATA_SPEECH_TEXT);
    }

    public int getSpeechTicks() {
        return entityData.get(DATA_SPEECH_TICKS);
    }

    public int getSpeechMaxTicks() {
        return entityData.get(DATA_SPEECH_MAX_TICKS);
    }

    public boolean isSpeaking() {
        return !getSpeechText().isEmpty() && getSpeechTicks() > 0;
    }

    public String getLastSpokenLine() {
        return lastSpokenLine;
    }

    public void say(String text) {
        if (text == null || text.isEmpty()) {
            clearSpeech();
            return;
        }
        int dur = Mth.clamp(55 + text.length() * 2, 75, 145);
        say(text, dur);
    }

    public void say(String text, int durationTicks) {
        queuedSpeechText = "";
        queuedSpeechDelay = 0;
        if (text == null || text.isEmpty() || durationTicks <= 0) {
            clearSpeech();
            return;
        }
        lastSpokenLine = text;
        entityData.set(DATA_SPEECH_TEXT, text);
        entityData.set(DATA_SPEECH_TICKS, durationTicks);
        entityData.set(DATA_SPEECH_MAX_TICKS, durationTicks);
        if (!level().isClientSide()) {
            net.minecraft.sounds.SoundEvent exact = RoachDialogue.voiceFor(text);
            if (exact != null) {
                level().playSound(null, blockPosition(), exact, SoundSource.VOICE, 0.95f, 1.0f);
                this.cueCooldownTicks = Math.max(this.cueCooldownTicks, 36);
            }
        }
    }

    /** 播放极简短语气词（带防刷屏冷却，仅用于合适的多变体日常节点轻点）。 */
    public void playCue(net.minecraft.sounds.SoundEvent cue, int cooldownTicks) {
        if (level().isClientSide() || cue == null || this.cueCooldownTicks > 0) {
            return;
        }
        level().playSound(null, blockPosition(), cue, SoundSource.VOICE, 0.78f, 0.98f + this.random.nextFloat() * 0.04f);
        this.cueCooldownTicks = Math.max(20, cooldownTicks);
    }

    public void sayLater(String text, int delayTicks) {
        if (text == null || text.isEmpty()) {
            return;
        }
        queuedSpeechText = text;
        queuedSpeechDelay = Math.max(1, delayTicks);
        queuedSpeechDuration = Mth.clamp(55 + text.length() * 2, 75, 145);
    }

    public void clearSpeech() {
        entityData.set(DATA_SPEECH_TEXT, "");
        entityData.set(DATA_SPEECH_TICKS, 0);
        entityData.set(DATA_SPEECH_MAX_TICKS, 0);
        queuedSpeechText = "";
        queuedSpeechDelay = 0;
    }

    public CockroachEmote getEmote() {
        return CockroachEmote.byId(entityData.get(DATA_EMOTE));
    }

    public int getEmoteTicks() {
        return entityData.get(DATA_EMOTE_TICKS);
    }

    public boolean hasActiveEmote() {
        return getEmote() != CockroachEmote.NONE && getEmoteTicks() > 0;
    }

    public void playEmote(CockroachEmote emote) {
        if (emote == null) {
            clearEmote();
            return;
        }
        playEmote(emote, emote.defaultTicks());
    }

    public void playEmote(CockroachEmote emote, int ticks) {
        if (emote == null || emote == CockroachEmote.NONE || ticks <= 0) {
            clearEmote();
            return;
        }
        entityData.set(DATA_EMOTE, emote.id());
        entityData.set(DATA_EMOTE_TICKS, ticks);
    }

    public void clearEmote() {
        entityData.set(DATA_EMOTE, CockroachEmote.NONE.id());
        entityData.set(DATA_EMOTE_TICKS, 0);
    }

    public boolean isRunning() {
        return entityData.get(DATA_RUNNING);
    }

    public boolean isGliding() {
        return entityData.get(DATA_GLIDING);
    }

    public boolean isLapPillowActive() {
        return isRibbon() && entityData.get(DATA_LAP_PILLOW) && getFirstPassenger() instanceof Player;
    }

    public boolean isRestingOnOwnerLap() {
        return isCookie() && entityData.get(DATA_RESTING_ON_LAP) && getFirstPassenger() instanceof Player;
    }

    public int getLapPetTicks() {
        return entityData.get(DATA_LAP_PET_TICKS);
    }

    public boolean isCarryingPlayer() {
        return isRibbon() && !entityData.get(DATA_LAP_PILLOW) && getFirstPassenger() instanceof Player;
    }

    public boolean isCarryGliding() {
        return isCarryingPlayer() && entityData.get(DATA_CARRY_GLIDING);
    }

    public boolean isRescueSprinting() {
        return entityData.get(DATA_RESCUE_SPRINTING);
    }

    public boolean isRescueAftermath() {
        return entityData.get(DATA_RESCUE_AFTERMATH_TICKS) > 0;
    }

    public int getRescueAftermathTicks() {
        return entityData.get(DATA_RESCUE_AFTERMATH_TICKS);
    }

    public void setExpressionOverride(@Nullable CockroachExpression expr, int ticks) {
        if (expr == null) {
            clearExpressionOverride();
            return;
        }
        entityData.set(DATA_EXPRESSION_OVERRIDE, expr.id());
        entityData.set(DATA_EXPRESSION_OVERRIDE_TICKS, ticks);
    }

    public void clearExpressionOverride() {
        entityData.set(DATA_EXPRESSION_OVERRIDE, -1);
        entityData.set(DATA_EXPRESSION_OVERRIDE_TICKS, 0);
    }

    public boolean isYandereLocking() {
        return entityData.get(DATA_YANDERE_LOCK_TARGET_ID) >= 0;
    }

    public boolean isYandereLocking(Player player) {
        return player != null && entityData.get(DATA_YANDERE_LOCK_TARGET_ID) == player.getId();
    }

    public int getYandereLockTargetId() {
        return entityData.get(DATA_YANDERE_LOCK_TARGET_ID);
    }

    public int getYandereLockStruggles() {
        return entityData.get(DATA_YANDERE_LOCK_STRUGGLES);
    }

    public int getYandereLockCalms() {
        return entityData.get(DATA_YANDERE_LOCK_CALMS);
    }

    public int getYanderePounceTicks() {
        return entityData.get(DATA_YANDERE_POUNCE_TICKS);
    }

    public void triggerYanderePounce(int ticks) {
        entityData.set(DATA_YANDERE_POUNCE_TICKS, Math.max(0, ticks));
    }

    public int getYandereMeltTicks() {
        return entityData.get(DATA_YANDERE_MELT_TICKS);
    }

    public int getYanderePincerTicks() {
        return entityData.get(DATA_YANDERE_PINCER_TICKS);
    }

    public int getYandereSkyDropStage() {
        return entityData.get(DATA_YANDERE_SKY_DROP_STAGE);
    }

    public boolean isYandereSkyDropping() {
        return entityData.get(DATA_YANDERE_SKY_DROP_STAGE) != SKY_DROP_NONE;
    }

    public boolean isYandereSkyDropAscending() {
        return getYandereSkyDropStage() == SKY_DROP_ASCENDING;
    }

    public boolean isYandereSkyDropping(@Nullable Player player) {
        return player != null && isYandereSkyDropping() && player.getUUID().equals(skyDropTargetUuid);
    }

    public boolean isBehindStaring() {
        return entityData.get(DATA_BEHIND_STARE);
    }

    public boolean isBedYandereStaring() {
        return entityData.get(DATA_BED_YANDERE_STARE);
    }

    public boolean canChestStalk() {
        return chestStalkCooldown <= 0;
    }

    public void consumeChestStalkCooldown(int ticks) {
        this.chestStalkCooldown = Math.max(this.chestStalkCooldown, ticks);
    }

    public void resetYandereCooldowns() {
        this.yandereLockCooldown = 0;
        this.behindStareCooldown = 0;
        this.weaponApproachSayCooldown = 0;
        this.chestStalkCooldown = 0;
    }

    public CockroachExpression resolveActiveExpression() {
        int overrideId = entityData.get(DATA_EXPRESSION_OVERRIDE);
        if (overrideId >= 0) {
            return CockroachExpression.byId(overrideId);
        }
        if (isStunnedOrDead() || isSquashed()) {
            return CockroachExpression.DIZZY;
        }
        if (isYandereLocking() || isBehindStaring() || (isCuddlingBed() && isBedYandereStaring())
                || getYandereSkyDropStage() == SKY_DROP_ASCENDING || getYandereSkyDropStage() == SKY_DROP_DROPPED) {
            return CockroachExpression.YANDERE;
        }
        if (getYandereSkyDropStage() == SKY_DROP_DIVING_CATCH
                || isRescueSprinting() || isTrapped()
                || getPoseState() == CockroachPoseState.CHEST_POP
                || getEmote() == CockroachEmote.STARTLE) {
            return CockroachExpression.PANIC;
        }
        if (isRescueAftermath()) {
            return CockroachExpression.TEARY;
        }
        CockroachEmote emote = getEmote();
        if (isCarryingPlayer() || isLapPillowActive() || isRestingOnOwnerLap() || isCuddlingBed()
                || emote == CockroachEmote.PET_NUZZLE
                || emote == CockroachEmote.DANCE
                || emote == CockroachEmote.HIGH_FIVE
                || emote == CockroachEmote.EAT
                || emote == CockroachEmote.GIVE_CARE) {
            return CockroachExpression.BLUSH;
        }
        if (isJealous()) {
            return CockroachExpression.YANDERE;
        }
        return CockroachExpression.NORMAL;
    }

    public int getJealousy() {
        return entityData.get(DATA_JEALOUSY);
    }

    public void setJealousy(int value) {
        entityData.set(DATA_JEALOUSY, Mth.clamp(value, 0, 100));
    }

    public void addJealousy(int delta) {
        setJealousy(getJealousy() + delta);
    }

    public boolean isJealous() {
        return isTame() && getJealousy() >= 35;
    }

    /** 对敌微病娇护主：绯缎起飞俯冲攻击敌对生物，曲奇赶到主人身边塞暖心曲奇并给回血！绝不伤害玩家或其他驯服宠物。 */
    public boolean defendOwnerAgainst(ServerLevel sl, Player owner, LivingEntity attacker) {
        if (attacker == null || !attacker.isAlive() || attacker == owner
                || attacker instanceof Player || attacker instanceof CockroachEntity
                || (attacker instanceof TamableAnimal ta && ta.isOwnedBy(owner))) {
            return false;
        }
        if (isInChest()) {
            exitChest();
        }
        if (isCuddlingBed()) {
            exitCuddleBed();
        }
        this.setOrderedToSit(false);

        if (isRibbon()) {
            this.guardTargetUuid = attacker.getUUID();
            this.guardTicks = 90;
            if (canFly()) {
                startFlying(attacker.getEyePosition().add(0, 0.4, 0), 90);
            } else {
                this.getNavigation().moveTo(attacker, 1.35);
            }
            return true;
        }

        // 曲奇：冲回主人身边递出暖心曲奇 + 生命恢复
        this.getNavigation().moveTo(owner, 1.32);
        playEmote(CockroachEmote.GIVE_CARE);
        if (guardCookieCooldown <= 0) {
            guardCookieCooldown = 200;
            ItemStack gift = new ItemStack(Items.COOKIE);
            gift.set(DataComponents.CUSTOM_NAME, Component.literal("§6曲奇死死护着递给你的曲奇"));
            ItemEntity drop = new ItemEntity(sl, owner.getX(), owner.getY() + 0.4, owner.getZ(), gift);
            drop.setDefaultPickUpDelay();
            sl.addFreshEntity(drop);
            if (owner.getHealth() < owner.getMaxHealth()) {
                owner.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 80, 0, false, true));
            }
        }
        return true;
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

    @Nullable
    public BlockPos getClaimedChestPos() {
        return claimedChestPos;
    }

    public void setClaimedChestPos(@Nullable BlockPos pos) {
        this.claimedChestPos = pos == null ? null : pos.immutable();
    }

    @Nullable
    public BlockPos getLastChestPos() {
        return lastChestPos;
    }

    public void setLastChestPos(@Nullable BlockPos pos) {
        this.lastChestPos = pos == null ? null : pos.immutable();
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
        enterCuddleBed(bedPos, side, bickerTicks, false);
    }

    public void enterCuddleBed(BlockPos bedPos, int side, int bickerTicks, boolean yandereStare) {
        if (isInChest()) {
            exitChest();
        }
        if (isFlying()) {
            stopFlying();
        }
        if (isYandereLocking()) {
            entityData.set(DATA_YANDERE_LOCK_TARGET_ID, -1);
            yandereLockTicks = 0;
        }
        entityData.set(DATA_BEHIND_STARE, false);
        behindStareTicks = 0;
        behindStareCaughtTicks = 0;
        releaseFromGlueBoard();
        clearEmote();
        this.getNavigation().stop();
        this.setOrderedToSit(false);
        this.stunnedTicks = 0;
        this.fleeTicks = 0;
        this.setDeltaMovement(Vec3.ZERO);
        setHomePos(bedPos);
        entityData.set(DATA_BED_SIDE, Mth.clamp(side, -1, 1));
        entityData.set(DATA_BICKER_TICKS, Math.max(0, bickerTicks));
        entityData.set(DATA_BED_YANDERE_STARE, yandereStare);
        setPoseState(CockroachPoseState.CUDDLE_BED);
        BlockState bedState = level().getBlockState(bedPos);
        if (bedState.getBlock() instanceof BedBlock && bedState.hasProperty(BedBlock.FACING)) {
            Direction headDir = bedState.getValue(BedBlock.FACING);
            Direction rightDir = headDir.getClockWise();
            double sideOff = side == 0 ? 0.0 : side * 0.78;
            double backOff = -0.35;
            double px = bedPos.getX() + 0.5 + rightDir.getStepX() * sideOff + headDir.getStepX() * backOff;
            double pz = bedPos.getZ() + 0.5 + rightDir.getStepZ() * sideOff + headDir.getStepZ() * backOff;
            float bedYaw = headDir.getOpposite().toYRot();
            this.setPos(px, bedPos.getY() + 0.56, pz);
            this.setYRot(bedYaw);
            this.setYBodyRot(bedYaw);
            this.setYHeadRot(bedYaw);
        } else {
            double offsetX = side == 0 ? 0.0 : side * 0.78;
            this.setPos(bedPos.getX() + 0.5 + offsetX, bedPos.getY() + 0.56, bedPos.getZ() + 0.5);
            this.setYRot(0.0f);
            this.setYBodyRot(0.0f);
            this.setYHeadRot(0.0f);
        }
    }

    public void exitCuddleBed() {
        if (isCuddlingBed()) {
            setPoseState(CockroachPoseState.NORMAL);
        }
        entityData.set(DATA_BED_SIDE, 0);
        entityData.set(DATA_BICKER_TICKS, 0);
        entityData.set(DATA_BED_YANDERE_STARE, false);
    }

    public boolean isStunnedOrDead() {
        CockroachPoseState pose = getPoseState();
        return pose == CockroachPoseState.STUNNED_FLASH || pose == CockroachPoseState.PLAY_DEAD || stunnedTicks > 0;
    }

    public boolean isBusyLocked() {
        return isInChest() || isStunnedOrDead() || isSquashed() || isTrapped() || isFlying()
                || isCuddlingBed() || isCarryingPlayer() || isLapPillowActive() || isRestingOnOwnerLap()
                || isRescueSprinting() || isRescueAftermath() || isYandereLocking() || isBehindStaring()
                || getYanderePincerTicks() > 0 || isYandereSkyDropping();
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
        if (Math.abs(s - 1.0f) < 0.01f) {
            return base;
        }
        EntityDimensions scaled = base.scale(s);
        // 姐姐默认 1.50x 视觉身高约 2.28 格，碰撞箱上限控制在 1.95 格以顺畅穿过 2 格门框
        if (s <= 1.55f && scaled.height() > 1.95f) {
            float ratio = 1.95f / scaled.height();
            return EntityDimensions.scalable(scaled.width(), 1.95f).withEyeHeight(scaled.eyeHeight() * ratio);
        }
        return scaled;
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
        return isRibbon() && !isInChest() && !isTrapped() && !isSquashed() && !isStunnedOrDead()
                && !isCarryingPlayer() && !isLapPillowActive() && !isRescueSprinting() && !isRescueAftermath();
    }

    // ===== 绝境救援电影级四段演出（破防冲刺 -> 极限兜住拉升 -> 落地后怕 -> 摸头安抚） =====

    public static boolean hasLavaBelow(ServerLevel sl, BlockPos pos, int depth) {
        for (int dy = 0; dy <= depth; dy++) {
            if (sl.getFluidState(pos.below(dy)).is(FluidTags.LAVA)) {
                return true;
            }
        }
        return false;
    }

    public static boolean isImminentImpact(ServerLevel sl, ServerPlayer player) {
        BlockPos pos = player.blockPosition();
        for (int dy = 1; dy <= 3; dy++) {
            BlockPos check = pos.below(dy);
            BlockState bs = sl.getBlockState(check);
            if (sl.getFluidState(check).is(FluidTags.LAVA)
                    || (!bs.isAir() && !bs.getCollisionShape(sl, check).isEmpty())) {
                return true;
            }
        }
        return false;
    }

    @Nullable
    private static Vec3 findNearestSafeLanding(ServerLevel sl, BlockPos origin, int radius) {
        Vec3 best = null;
        double bestDistSq = Double.MAX_VALUE;
        for (int r = 2; r <= radius; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.abs(dx) != r && Math.abs(dz) != r) continue;
                    for (int dy = 3; dy >= -4; dy--) {
                        BlockPos ground = origin.offset(dx, dy, dz);
                        BlockState gs = sl.getBlockState(ground);
                        if (gs.isAir() || gs.getCollisionShape(sl, ground).isEmpty()) continue;
                        if (sl.getFluidState(ground).is(FluidTags.LAVA)) continue;
                        BlockPos above1 = ground.above();
                        BlockPos above2 = ground.above(2);
                        if (sl.getBlockState(above1).getCollisionShape(sl, above1).isEmpty()
                                && sl.getBlockState(above2).getCollisionShape(sl, above2).isEmpty()
                                && !sl.getFluidState(above1).is(FluidTags.LAVA)) {
                            double d = ground.distSqr(origin);
                            if (d < bestDistSq) {
                                bestDistSq = d;
                                best = new Vec3(ground.getX() + 0.5, ground.getY() + 1.0, ground.getZ() + 0.5);
                            }
                            break;
                        }
                    }
                }
            }
            if (best != null) {
                return best;
            }
        }
        return null;
    }

    public boolean startRescueSprint(ServerLevel sl, ServerPlayer player, boolean lavaEmergency) {
        if (!isRibbon() || !isTame() || !isOwnedBy(player)
                || isCarryingPlayer() || isTrapped() || isSquashed()
                || isStunnedOrDead() || isCuddlingBed()) {
            return false;
        }
        if (isInChest()) {
            BlockPos cp = getChestPos();
            exitChest();
            if (cp != null) {
                this.setPos(cp.getX() + 0.5, cp.getY() + 0.95, cp.getZ() + 0.5);
                ChestRoachController.broadcastChestEvent(sl, cp,
                        CockroachVisualEventPayload.EVENT_CHEST_BURST, this.getId(), 20);
                sl.playSound(null, cp, SoundEvents.CHEST_OPEN, SoundSource.BLOCKS, 0.95f, 1.35f);
            }
        }
        this.setOrderedToSit(false);
        clearEmote();
        entityData.set(DATA_RESCUE_AFTERMATH_TICKS, 0);
        this.getNavigation().stop();
        this.setNoGravity(true);
        entityData.set(DATA_FLYING, true);
        entityData.set(DATA_RESCUE_SPRINTING, true);
        setPoseState(CockroachPoseState.FLYING);

        this.rescueSprintPlayerUuid = player.getUUID();
        this.rescueSprintTicks = 80;
        this.rescueSprintLava = lavaEmergency;

        sl.playSound(null, blockPosition(), SoundEvents.PHANTOM_FLAP, SoundSource.NEUTRAL, 1.0f, 1.55f);
        sl.sendParticles(RIBBON_SPARK_DUST, getX(), getY() + 0.7, getZ(), 12, 0.3, 0.2, 0.3, 0.05);
        sl.sendParticles(AMBER_GLINT_DUST, getX(), getY() + 0.7, getZ(), 10, 0.3, 0.2, 0.3, 0.04);
        say(RoachDialogue.pick(this, RoachDialogue.RESCUE_SPRINT_RIBBON), 60);
        return true;
    }

    public void stopRescueSprint() {
        entityData.set(DATA_RESCUE_SPRINTING, false);
        this.rescueSprintPlayerUuid = null;
        this.rescueSprintTicks = 0;
        this.rescueSprintLava = false;
        if (!isCarryingPlayer()) {
            stopFlying();
        }
    }

    private void tickRescueSprint(ServerLevel sl) {
        if (rescueSprintPlayerUuid == null || !(sl.getEntity(rescueSprintPlayerUuid) instanceof ServerPlayer target)
                || !target.isAlive() || target.isPassenger()
                || target.getAbilities().flying || target.isFallFlying()
                || rescueSprintTicks <= 0
                || (!target.isInLava() && target.onGround())) {
            stopRescueSprint();
            return;
        }
        rescueSprintTicks--;
        boolean lavaNow = rescueSprintLava || target.isInLava() || hasLavaBelow(sl, target.blockPosition(), 6);
        Vec3 intercept = target.position().add(target.getDeltaMovement().scale(1.4)).add(0, -0.35, 0);
        Vec3 delta = intercept.subtract(this.position());
        double dist = delta.length();
        if (dist <= 3.0 || this.distanceToSqr(target) <= 3.0 * 3.0
                || isImminentImpact(sl, target)
                || (target.isInLava() && dist <= 5.5)) {
            catchPlayerInMidAirRescue(sl, target, lavaNow);
            return;
        }
        double stepSpeed = Mth.clamp(dist * 0.45, 1.25, 2.35);
        Vec3 moveVec = delta.scale(stepSpeed / Math.max(0.001, dist));
        this.setDeltaMovement(moveVec);
        Vec3 before = this.position();
        this.move(MoverType.SELF, moveVec);
        if ((this.horizontalCollision || this.verticalCollision)
                && this.position().distanceToSqr(before) < 0.25 * stepSpeed * stepSpeed) {
            this.setPos(before.x + moveVec.x, before.y + moveVec.y, before.z + moveVec.z);
        }
        float yaw = (float) (Mth.atan2(-moveVec.x, moveVec.z) * (180.0 / Math.PI));
        this.setYRot(yaw);
        this.yRotO = yaw;
        this.setYBodyRot(yaw);
        this.setYHeadRot(yaw);

        sl.sendParticles(RIBBON_SPARK_DUST, getX(), getY() + 0.65, getZ(), 3, 0.22, 0.16, 0.22, 0.02);
        sl.sendParticles(AMBER_GLINT_DUST, getX(), getY() + 0.65, getZ(), 3, 0.22, 0.16, 0.22, 0.02);
        sl.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 0.65, getZ(), 1, 0.12, 0.08, 0.12, 0.01);
        if (rescueSprintTicks % 6 == 0) {
            sl.playSound(null, blockPosition(), SoundEvents.PHANTOM_FLAP, SoundSource.NEUTRAL, 0.55f, 1.6f);
        }
    }

    public boolean catchPlayerInMidAirRescue(ServerLevel sl, ServerPlayer player, boolean lavaEmergency) {
        entityData.set(DATA_RESCUE_SPRINTING, false);
        this.rescueSprintPlayerUuid = null;
        this.rescueSprintTicks = 0;
        this.rescueSprintLava = false;

        if (isInChest()) {
            BlockPos cp = getChestPos();
            exitChest();
            if (cp != null) {
                ChestRoachController.broadcastChestEvent(sl, cp,
                        CockroachVisualEventPayload.EVENT_CHEST_BURST, this.getId(), 20);
                sl.playSound(null, cp, SoundEvents.CHEST_OPEN, SoundSource.BLOCKS, 0.95f, 1.35f);
            }
        }

        float s = getVisualScale();
        float yawRad = player.getYRot() * Mth.DEG_TO_RAD;
        double fwdX = -Math.sin(yawRad);
        double fwdZ = Math.cos(yawRad);
        this.setPos(player.getX() - fwdX * 0.52 * s,
                player.getY() - 0.35 * s,
                player.getZ() - fwdZ * 0.52 * s);
        this.setYRot(player.getYRot());
        this.yRotO = player.getYRot();
        this.setYBodyRot(player.getYRot());
        this.setYHeadRot(player.getYRot());

        boolean dangerBelow = lavaEmergency || player.isInLava() || hasLavaBelow(sl, player.blockPosition(), 16);
        boolean ok = startCarryFlight(player, true);
        if (!ok) {
            return false;
        }

        this.carryWasRescue = true;
        this.carryDangerRescue = dangerBelow;
        this.carryAutoLiftTicks = dangerBelow ? 42 : 16;

        // 环形振翅冲击波特效
        for (int i = 0; i < 16; i++) {
            double ang = (Math.PI * 2.0 * i) / 16.0;
            double px = player.getX() + Math.cos(ang) * 1.2;
            double pz = player.getZ() + Math.sin(ang) * 1.2;
            sl.sendParticles(AMBER_GLINT_DUST, px, player.getY() + 0.25, pz, 1, 0.04, 0.04, 0.04, 0.01);
            sl.sendParticles(RIBBON_SPARK_DUST, px, player.getY() + 0.30, pz, 1, 0.04, 0.04, 0.04, 0.01);
            sl.sendParticles(ParticleTypes.END_ROD, px, player.getY() + 0.28, pz, 1, 0.02, 0.02, 0.02, 0.01);
        }
        sl.playSound(null, player.blockPosition(), SoundEvents.PHANTOM_FLAP, SoundSource.NEUTRAL, 1.0f, 1.15f);
        sl.playSound(null, player.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.NEUTRAL, 0.7f, 1.4f);

        if (dangerBelow) {
            player.clearFire();
            player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 120, 0, false, true));
            this.rescueSafeTarget = findNearestSafeLanding(sl, player.blockPosition(), 14);
            if ((lavaEmergency || player.isInLava()) && this.getHealth() > 6.0f) {
                this.setHealth(this.getHealth() - 2.0f);
                sl.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 0.8, getZ(), 6, 0.25, 0.2, 0.25, 0.02);
                sl.sendParticles(ParticleTypes.FLAME, getX(), getY() + 0.8, getZ(), 6, 0.25, 0.2, 0.25, 0.02);
            }
            say(RoachDialogue.pick(this, RoachDialogue.CARRY_LAVA_RESCUE_RIBBON), 95);
            setExpressionOverride(CockroachExpression.PANIC, 42);
            this.setDeltaMovement(0.0, 0.42, 0.0);
            entityData.set(DATA_CARRY_GLIDING, false);
            player.sendOverlayMessage(Component.literal("§d绯缎拼命把你从绝境中拉升了出来！§7（按住[空格]继续飞 · [Shift]安全落地）"));
        }

        RoachFamilyController.markCarryRescueCooldown(player, 160);
        return true;
    }

    // ===== 绯缎抱玩家飞行 & 滑翔（服务端权威骑乘控制） =====

    @Override
    public boolean isClientAuthoritative() {
        return false;
    }

    @Override
    protected boolean isLocalClientAuthoritative() {
        return false;
    }

    @Override
    public boolean canSimulateMovement() {
        return !level().isClientSide();
    }

    @Nullable
    @Override
    public LivingEntity getControllingPassenger() {
        return (isCarryingPlayer() && getFirstPassenger() instanceof Player p) ? p : null;
    }

    @Override
    protected void positionRider(Entity passenger, MoveFunction callback) {
        if (!this.hasPassenger(passenger)) {
            return;
        }
        float s = getVisualScale();
        float yawRad = this.yBodyRot * Mth.DEG_TO_RAD;
        double fwdX = -Math.sin(yawRad);
        double fwdZ = Math.cos(yawRad);
        if (isLapPillowActive()) {
            // 膝枕地面锚点：头部中心稳稳落在绯缎大腿中段、轻抚手掌正下方
            callback.accept(passenger,
                    this.getX() + fwdX * 0.33 * s,
                    this.getY() + 0.02,
                    this.getZ() + fwdZ * 0.33 * s);
            return;
        }
        if (isRestingOnOwnerLap()) {
            // 曲奇反向膝枕：坐姿玩家稳稳锚定在原地地面
            callback.accept(passenger, this.getX(), this.getY(), this.getZ());
            return;
        }
        callback.accept(passenger,
                this.getX() + fwdX * 0.52 * s,
                this.getY() + 0.35 * s,
                this.getZ() + fwdZ * 0.52 * s);
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        float s = getVisualScale();
        float yawRad = this.yBodyRot * Mth.DEG_TO_RAD;
        double fwdX = -Math.sin(yawRad);
        double fwdZ = Math.cos(yawRad);
        return new Vec3(this.getX() + fwdX * 0.6 * s, this.getY() + 0.1, this.getZ() + fwdZ * 0.6 * s);
    }

    @Override
    protected void removePassenger(Entity passenger) {
        boolean wasLapPillow = entityData.get(DATA_LAP_PILLOW);
        boolean wasRestingOnLap = entityData.get(DATA_RESTING_ON_LAP);
        super.removePassenger(passenger);
        boolean wasRescue = this.carryWasRescue;
        boolean wasSkyDropCatch = this.skyDropCatchAftermath;
        this.carryWasRescue = false;
        this.carryDangerRescue = false;
        this.carryAutoLiftTicks = 0;
        this.rescueSafeTarget = null;
        this.skyDropCatchAftermath = false;
        int skyStage = getYandereSkyDropStage();
        if (!level().isClientSide() && skyStage == SKY_DROP_DROPPED) {
            entityData.set(DATA_CARRY_GLIDING, false);
            return;
        }
        if (!level().isClientSide() && skyStage == SKY_DROP_ASCENDING) {
            if (passenger instanceof ServerPlayer sp && this.getY() >= skyDropStartY + 6.5) {
                entityData.set(DATA_YANDERE_SKY_DROP_STAGE, SKY_DROP_DROPPED);
                this.skyDropTicks = 0;
                this.setNoGravity(true);
                this.setDeltaMovement(0.0, 0.03, 0.0);
                sp.setOnGround(false);
                sp.setDeltaMovement(sp.getDeltaMovement().x * 0.25, Math.min(sp.getDeltaMovement().y, -0.22), sp.getDeltaMovement().z * 0.25);
                sp.hurtMarked = true;
                if (level() instanceof ServerLevel sl) {
                    ServerPlayNetworking.send(sp, new CockroachVisualEventPayload(
                            CockroachVisualEventPayload.EVENT_YANDERE_PULSE, this.getId(),
                            blockPosition().getX(), blockPosition().getY(), blockPosition().getZ(), 20));
                }
                sp.sendOverlayMessage(Component.literal("§c§o绯缎在高空松开了手——！"));
            } else {
                entityData.set(DATA_YANDERE_SKY_DROP_STAGE, SKY_DROP_NONE);
                this.skyDropTargetUuid = null;
                this.skyDropTicks = 0;
                if (!isInChest() && !isFlying()) {
                    this.setNoGravity(false);
                }
                if (passenger instanceof ServerPlayer sp) {
                    sp.resetFallDistance();
                }
            }
            return;
        }
        if (!level().isClientSide()) {
            entityData.set(DATA_LAP_PILLOW, false);
            entityData.set(DATA_RESTING_ON_LAP, false);
            entityData.set(DATA_LAP_PET_TICKS, 0);
            entityData.set(DATA_CARRY_GLIDING, false);
        }
        if (wasRestingOnLap) {
            this.lapPillowTick = 0;
            this.setOrderedToSit(true);
            if (!level().isClientSide() && passenger instanceof ServerPlayer sp
                    && this.isAlive() && !isStunnedOrDead() && !isSquashed()) {
                sp.resetFallDistance();
                say(RoachDialogue.pick(this, RoachDialogue.COOKIE_LAP_END));
            }
            return;
        }
        if (wasLapPillow) {
            this.lapPillowTick = 0;
            this.setOrderedToSit(true);
            if (!level().isClientSide() && passenger instanceof ServerPlayer sp
                    && this.isAlive() && !isStunnedOrDead() && !isSquashed()) {
                sp.resetFallDistance();
                say(RoachDialogue.pick(this, RoachDialogue.LAP_PILLOW_END_RIBBON));
            }
            return;
        }
        if (!isInChest() && !isFlying()) {
            this.setNoGravity(false);
        }
        if (!level().isClientSide()) {
            if (passenger instanceof ServerPlayer sp) {
                sp.resetFallDistance();
                if (!this.onGround() && !sp.onGround()) {
                    sp.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 60, 0, false, true));
                }
                if (wasRescue && this.isAlive() && !isStunnedOrDead() && !isSquashed()) {
                    if (wasSkyDropCatch) {
                        entityData.set(DATA_RESCUE_AFTERMATH_TICKS, 150);
                        this.getNavigation().stop();
                        this.getLookControl().setLookAt(sp, 30.0f, 30.0f);
                        addJealousy(-45);
                        addAffection(12);
                        setExpressionOverride(CockroachExpression.TEARY, 95);
                        say(RoachDialogue.pick(this, RoachDialogue.YANDERE_SKY_DROP_SORRY_RIBBON), 140);
                        if (level() instanceof ServerLevel sl) {
                            RoachFamilyController.triggerCookiePostRescueReaction(sl, sp, this);
                        }
                        sp.sendOverlayMessage(Component.literal("§d绯缎吓得浑身发抖、红着眼眶不停道歉… §7（蹲下空手摸摸她的头安抚她）"));
                    } else {
                        entityData.set(DATA_RESCUE_AFTERMATH_TICKS, 130);
                        this.getNavigation().stop();
                        this.getLookControl().setLookAt(sp, 30.0f, 30.0f);
                        addJealousy(15);
                        addAffection(12);
                        say(RoachDialogue.pick(this, RoachDialogue.RESCUE_AFTERMATH_1_RIBBON), 55);
                        sayLater(RoachDialogue.pick(this, RoachDialogue.RESCUE_AFTERMATH_2_RIBBON), 45);
                        if (level() instanceof ServerLevel sl) {
                            RoachFamilyController.triggerCookiePostRescueReaction(sl, sp, this);
                        }
                        sp.sendOverlayMessage(Component.literal("§d绯缎吓得腿软在喘气… §7（蹲下空手右键摸摸她的头安抚她）"));
                    }
                } else if (this.isAlive() && !isStunnedOrDead() && !isSquashed()) {
                    say(RoachDialogue.pick(this, RoachDialogue.CARRY_DISMOUNT_RIBBON));
                }
            }
        }
    }

    @Override
    public void travel(Vec3 travelVector) {
        if (!level().isClientSide() && getControllingPassenger() instanceof ServerPlayer rider) {
            // 病娇暴走高空抛下 Stage 1：无视玩家方向键，高速螺旋拉升至高空后狠心松手！
            if (getYandereSkyDropStage() == SKY_DROP_ASCENDING) {
                skyDropTicks++;
                this.setNoGravity(true);
                this.resetFallDistance();
                rider.resetFallDistance();
                float spiralYaw = this.getYRot() + 4.5f;
                this.setYRot(spiralYaw);
                this.yRotO = spiralYaw;
                this.setYBodyRot(spiralYaw);
                this.yBodyRotO = spiralYaw;
                this.setYHeadRot(spiralYaw);
                double angle = skyDropTicks * 0.14;
                double targetX = skyDropOriginX + Math.cos(angle) * 0.18;
                double targetZ = skyDropOriginZ + Math.sin(angle) * 0.18;
                double climbSpeed = skyDropTicks <= 8 ? 0.42 : 0.36;
                Vec3 lift = new Vec3(targetX - this.getX(), climbSpeed, targetZ - this.getZ());
                this.setDeltaMovement(lift);
                this.move(MoverType.SELF, lift);
                entityData.set(DATA_CARRY_GLIDING, false);
                if (level() instanceof ServerLevel sl) {
                    boolean curShift = rider.getLastClientInput().shift();
                    boolean shiftEdge = curShift && !skyDropPrevShift;
                    skyDropPrevShift = curShift;
                    if (skyDropTicks >= 4 && shiftEdge) {
                        skyDropEscapeAttempts++;
                        if (skyDropEscapeAttempts >= 16) {
                            if (this.getY() >= skyDropStartY + 6.5) {
                                entityData.set(DATA_YANDERE_SKY_DROP_STAGE, SKY_DROP_DROPPED);
                                this.skyDropTicks = 0;
                                rider.stopRiding();
                                rider.resetFallDistance();
                                rider.setOnGround(false);
                                rider.setDeltaMovement(0.0, -0.22, 0.0);
                                if (rider.getAbilities().flying) {
                                    rider.getAbilities().flying = false;
                                    rider.onUpdateAbilities();
                                }
                                rider.hurtMarked = true;
                                this.setNoGravity(true);
                                this.setDeltaMovement(0.0, 0.03, 0.0);
                                ServerPlayNetworking.send(rider, new CockroachVisualEventPayload(
                                        CockroachVisualEventPayload.EVENT_YANDERE_PULSE, this.getId(),
                                        blockPosition().getX(), blockPosition().getY(), blockPosition().getZ(), 20));
                                rider.sendOverlayMessage(Component.literal("§c§o绯缎在高空松开了手——！"));
                            } else {
                                entityData.set(DATA_YANDERE_SKY_DROP_STAGE, SKY_DROP_NONE);
                                this.skyDropTargetUuid = null;
                                this.skyDropTicks = 0;
                                this.skyDropEscapeAttempts = 0;
                                rider.stopRiding();
                                rider.resetFallDistance();
                                if (!isInChest() && !isFlying()) {
                                    this.setNoGravity(false);
                                }
                            }
                            return;
                        }
                        sl.playSound(null, blockPosition(), JRSounds.ASCARIS_HEARTBEAT, SoundSource.NEUTRAL, 0.95f, 1.35f);
                        sl.sendParticles(YANDERE_DUST, getX(), getY() + 0.65, getZ(), 6, 0.25, 0.16, 0.25, 0.02);
                        ServerPlayNetworking.send(rider, new CockroachVisualEventPayload(
                                CockroachVisualEventPayload.EVENT_YANDERE_PULSE, this.getId(),
                                blockPosition().getX(), blockPosition().getY(), blockPosition().getZ(), 14));
                        rider.sendOverlayMessage(Component.literal(
                                "§c§o绯缎双臂死死箍紧了你，根本挣脱不开……！（" + skyDropEscapeAttempts + "/16）"));
                    }
                    if (skyDropTicks % 4 == 0) {
                        sl.sendParticles(YANDERE_DUST, getX(), getY() + 0.65, getZ(), 4, 0.25, 0.16, 0.25, 0.02);
                        sl.sendParticles(RIBBON_SPARK_DUST, getX(), getY() + 0.65, getZ(), 3, 0.22, 0.14, 0.22, 0.02);
                    }
                    if (skyDropTicks % 8 == 0) {
                        sl.playSound(null, blockPosition(), SoundEvents.PHANTOM_FLAP, SoundSource.NEUTRAL, 0.85f, 1.18f);
                    }
                    if (skyDropTicks % 20 == 0) {
                        float progress = (float) Mth.clamp(
                                (this.getY() - skyDropStartY) / Math.max(1.0, skyDropPeakY - skyDropStartY),
                                0.0, 1.0);
                        sl.playSound(null, blockPosition(), JRSounds.ASCARIS_HEARTBEAT, SoundSource.NEUTRAL,
                                0.72f, 1.0f + progress * 0.25f);
                        ServerPlayNetworking.send(rider, new CockroachVisualEventPayload(
                                CockroachVisualEventPayload.EVENT_YANDERE_PULSE, this.getId(),
                                blockPosition().getX(), blockPosition().getY(), blockPosition().getZ(), 24));
                    }
                    if (this.getY() >= skyDropPeakY || this.verticalCollision || skyDropTicks >= 120) {
                        entityData.set(DATA_YANDERE_SKY_DROP_STAGE, SKY_DROP_DROPPED);
                        this.skyDropTicks = 0;
                        rider.stopRiding();
                        rider.resetFallDistance();
                        rider.setOnGround(false);
                        rider.setDeltaMovement(0.0, -0.22, 0.0);
                        if (rider.getAbilities().flying) {
                            rider.getAbilities().flying = false;
                            rider.onUpdateAbilities();
                        }
                        rider.hurtMarked = true;
                        this.setNoGravity(true);
                        this.setDeltaMovement(0.0, 0.03, 0.0);
                        ServerPlayNetworking.send(rider, new CockroachVisualEventPayload(
                                CockroachVisualEventPayload.EVENT_YANDERE_PULSE, this.getId(),
                                blockPosition().getX(), blockPosition().getY(), blockPosition().getZ(), 20));
                        rider.sendOverlayMessage(Component.literal("§c§o绯缎在高空松开了手——！"));
                    }
                }
                return;
            }
            Input input = rider.getLastClientInput();
            float fwd = (input.forward() ? 1.0f : 0.0f) - (input.backward() ? 1.0f : 0.0f);
            float strafe = (input.left() ? 1.0f : 0.0f) - (input.right() ? 1.0f : 0.0f);
            Vec3 look = Vec3.directionFromRotation(0.0f, rider.getYRot());
            Vec3 left = Vec3.directionFromRotation(0.0f, rider.getYRot() - 90.0f);
            Vec3 horizDir = (fwd != 0.0f || strafe != 0.0f)
                    ? look.scale(fwd).add(left.scale(strafe)).normalize()
                    : Vec3.ZERO;

            this.setYRot(rider.getYRot());
            this.yRotO = this.getYRot();
            this.setYBodyRot(this.getYRot());
            this.setYHeadRot(this.getYRot());
            this.setNoGravity(true);
            this.resetFallDistance();
            rider.resetFallDistance();

            double speed;
            double targetVy;
            boolean glidingNow;
            boolean autoLifting = false;
            if (carryAutoLiftTicks > 0) {
                carryAutoLiftTicks--;
                autoLifting = true;
                targetVy = carryDangerRescue ? 0.40 : 0.24;
                glidingNow = false;
                if (horizDir.lengthSqr() < 0.001 && rescueSafeTarget != null) {
                    Vec3 toSafe = new Vec3(rescueSafeTarget.x - this.getX(), 0.0, rescueSafeTarget.z - this.getZ());
                    if (toSafe.horizontalDistanceSqr() > 0.36) {
                        horizDir = toSafe.normalize();
                        speed = 0.48;
                    } else {
                        speed = 0.0;
                    }
                } else {
                    speed = input.sprint() ? 0.56 : 0.46;
                }
            } else if (input.jump()) {
                speed = input.sprint() ? 0.62 : 0.50;
                targetVy = 0.34;
                glidingNow = false;
            } else if (!this.onGround()) {
                speed = input.sprint() ? 0.50 : 0.42;
                targetVy = -0.075;
                glidingNow = true;
            } else {
                speed = 0.28;
                targetVy = -0.04;
                glidingNow = false;
            }

            Vec3 targetVel = new Vec3(horizDir.x * speed, targetVy, horizDir.z * speed);
            Vec3 next = this.getDeltaMovement().lerp(targetVel, 0.30);
            this.setDeltaMovement(next);
            this.move(MoverType.SELF, this.getDeltaMovement());
            entityData.set(DATA_CARRY_GLIDING, glidingNow);

            if (level() instanceof ServerLevel sl) {
                carrySoundTicker++;
                if (autoLifting && carrySoundTicker >= 6) {
                    carrySoundTicker = 0;
                    sl.playSound(null, blockPosition(), SoundEvents.PHANTOM_FLAP, SoundSource.NEUTRAL, 0.62f, 1.52f);
                    sl.sendParticles(AMBER_GLINT_DUST, getX(), getY() + 0.75, getZ(), 3, 0.28, 0.16, 0.28, 0.02);
                    sl.sendParticles(RIBBON_SPARK_DUST, getX(), getY() + 0.75, getZ(), 2, 0.24, 0.14, 0.24, 0.02);
                } else if (!autoLifting && !glidingNow && input.jump() && carrySoundTicker >= 10) {
                    carrySoundTicker = 0;
                    sl.playSound(null, blockPosition(), SoundEvents.PHANTOM_FLAP, SoundSource.NEUTRAL, 0.42f, 1.38f);
                    sl.sendParticles(AMBER_GLINT_DUST, getX(), getY() + 0.75, getZ(), 3, 0.25, 0.15, 0.25, 0.02);
                } else if (glidingNow && carrySoundTicker >= 22) {
                    carrySoundTicker = 0;
                    sl.playSound(null, blockPosition(), SoundEvents.PHANTOM_FLAP, SoundSource.NEUTRAL, 0.22f, 1.55f);
                    sl.sendParticles(AMBER_GLINT_DUST, getX(), getY() + 0.75, getZ(), 1, 0.20, 0.12, 0.20, 0.01);
                }
                if (carryWasRescue && carryAutoLiftTicks == 0 && !input.jump()
                        && this.onGround() && !hasLavaBelow(sl, this.blockPosition(), 2)) {
                    rider.stopRiding();
                }
            }
            return;
        }
        if (!level().isClientSide() && isRescueSprinting()) {
            return;
        }
        super.travel(travelVector);
    }

    public boolean startLapPillow(Player player) {
        if (!isRibbon() || !isTame() || !isOwnedBy(player)
                || isTrapped() || isSquashed() || isStunnedOrDead()
                || isVehicle() || player.isPassenger()) {
            return false;
        }
        if (isInChest()) {
            exitChest();
        }
        if (isCuddlingBed()) {
            exitCuddleBed();
        }
        stopRescueSprint();
        stopFlying();
        clearEmote();
        entityData.set(DATA_RESCUE_AFTERMATH_TICKS, 0);
        this.setOrderedToSit(true);
        this.getNavigation().stop();
        this.setNoGravity(false);
        this.setDeltaMovement(Vec3.ZERO);

        double dx = player.getX() - this.getX();
        double dz = player.getZ() - this.getZ();
        if (dx * dx + dz * dz > 0.04) {
            float yawToPlayer = (float) (Mth.atan2(-dx, dz) * (180.0 / Math.PI));
            this.setYRot(yawToPlayer);
            this.yRotO = yawToPlayer;
            this.setYBodyRot(yawToPlayer);
            this.setYHeadRot(yawToPlayer);
        }

        entityData.set(DATA_LAP_PILLOW, true);
        boolean ok = player.startRiding(this, true, true);
        if (!ok) {
            entityData.set(DATA_LAP_PILLOW, false);
            return false;
        }

        this.lapPillowTick = 0;
        player.setYRot(this.getYRot() + 180.0f);
        player.setXRot(-52.0f);
        if (getJealousy() > 0) {
            addJealousy(-20);
        }
        if (lapAffectionCooldown <= 0) {
            lapAffectionCooldown = 200;
            addAffection(6);
        }

        if (level() instanceof ServerLevel sl) {
            sl.playSound(null, blockPosition(), SoundEvents.CAT_PURR_BABY.value(), SoundSource.NEUTRAL, 0.4f, 1.4f);
            sl.sendParticles(ParticleTypes.HEART, getX(), getY() + getVisualHeight(), getZ(), 5, 0.22, 0.16, 0.22, 0.02);
            if (player instanceof ServerPlayer sp) {
                RoachFamilyController.triggerCookieLapPillowReaction(sl, sp, this);
            }
        }
        say(RoachDialogue.pick(this, RoachDialogue.LAP_PILLOW_START_RIBBON));
        player.sendOverlayMessage(Component.literal("§d枕在绯缎的腿上了 ♡ §7（按 [空格] 撒娇蹭蹭 · [Shift] 起身）"));
        return true;
    }

    /** 曲奇反向膝枕：让曲奇乖乖横卧枕在玩家腿上，供玩家低头宠爱与摸头顺毛！ */
    public boolean startOwnerLapPillow(Player player) {
        if (!isCookie() || !isTame() || !isOwnedBy(player)
                || isTrapped() || isSquashed() || isStunnedOrDead()
                || isVehicle() || player.isPassenger()) {
            return false;
        }
        if (isInChest()) {
            exitChest();
        }
        if (isCuddlingBed()) {
            exitCuddleBed();
        }
        clearEmote();
        this.setOrderedToSit(true);
        this.getNavigation().stop();
        this.setNoGravity(false);
        this.setDeltaMovement(Vec3.ZERO);

        float hostYaw = player.getYRot();
        this.setYRot(hostYaw);
        this.yRotO = hostYaw;
        this.setYBodyRot(hostYaw);
        this.yBodyRotO = hostYaw;
        this.setYHeadRot(hostYaw);

        entityData.set(DATA_RESTING_ON_LAP, true);
        entityData.set(DATA_LAP_PET_TICKS, 0);
        boolean ok = player.startRiding(this, true, true);
        if (!ok) {
            entityData.set(DATA_RESTING_ON_LAP, false);
            return false;
        }

        this.lapPillowTick = 0;
        if (getJealousy() > 0) {
            addJealousy(-20);
        }
        if (lapAffectionCooldown <= 0) {
            lapAffectionCooldown = 200;
            addAffection(6);
        }

        if (level() instanceof ServerLevel sl) {
            sl.playSound(null, blockPosition(), SoundEvents.CAT_PURR_BABY.value(), SoundSource.NEUTRAL, 0.42f, 1.55f);
            sl.sendParticles(ParticleTypes.HEART, getX(), getY() + 0.72, getZ(), 5, 0.22, 0.16, 0.22, 0.02);
            if (player instanceof ServerPlayer sp) {
                RoachFamilyController.triggerRibbonCookieLapReaction(sl, sp, this);
            }
        }
        say(RoachDialogue.pick(this, RoachDialogue.COOKIE_LAP_START));
        player.sendOverlayMessage(Component.literal("§e曲奇乖乖枕到你腿上啦 ♡ §7（按 [空格] 温柔摸摸她的头 · [Shift] 轻轻放下）"));
        return true;
    }

    public boolean startCarryFlight(Player player, boolean rescue) {
        if (!isRibbon() || !isTame() || !isOwnedBy(player)
                || isTrapped() || isSquashed() || isStunnedOrDead()
                || isVehicle() || player.isPassenger()) {
            return false;
        }
        if (isInChest()) {
            exitChest();
        }
        if (isCuddlingBed()) {
            exitCuddleBed();
        }
        this.setOrderedToSit(false);
        stopFlying();
        clearEmote();
        this.getNavigation().stop();

        float yaw = player.getYRot();
        this.setYRot(yaw);
        this.yRotO = yaw;
        this.setYBodyRot(yaw);
        this.setYHeadRot(yaw);

        boolean ok = player.startRiding(this, true, true);
        if (!ok) {
            return false;
        }

        this.setNoGravity(true);
        this.resetFallDistance();
        player.resetFallDistance();
        this.setDeltaMovement(0.0, rescue ? 0.08 : 0.30, 0.0);
        entityData.set(DATA_CARRY_GLIDING, rescue);
        this.carrySoundTicker = 0;

        if (getJealousy() > 0) {
            addJealousy(-15);
        }
        if (carryAffectionCooldown <= 0) {
            carryAffectionCooldown = 200;
            addAffection(5);
        }

        if (level() instanceof ServerLevel sl) {
            sl.playSound(null, blockPosition(), SoundEvents.PHANTOM_FLAP, SoundSource.NEUTRAL, 0.85f, 1.30f);
            sl.sendParticles(AMBER_GLINT_DUST, getX(), getY() + 0.75, getZ(), 8, 0.30, 0.18, 0.30, 0.03);
            sl.sendParticles(ParticleTypes.HEART, getX(), getY() + getVisualHeight(), getZ(), 4, 0.25, 0.18, 0.25, 0.02);
        }
        say(RoachDialogue.pick(this, rescue ? RoachDialogue.CARRY_RESCUE_RIBBON : RoachDialogue.CARRY_START_RIBBON));
        if (!rescue) {
        }
        player.sendOverlayMessage(Component.literal("§d绯缎抱起你升空啦~ §7（按住[空格]飞行 · 松开[空格]滑翔 · [Shift]降落）"));
        return true;
    }

    public boolean startFlying(@Nullable Vec3 target, int durationTicks) {
        if (!canFly()) {
            return false;
        }
        clearEmote();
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
        this.guardTargetUuid = null;
        this.guardTicks = 0;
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

        // 绯缎病娇护主俯冲打击（仅针对敌对攻击者，绝不伤害玩家/宠物）
        if (rescueSister == null && guardTargetUuid != null) {
            Entity guardEntity = level.getEntity(guardTargetUuid);
            if (guardEntity instanceof LivingEntity target && target.isAlive()
                    && target.distanceToSqr(this) <= 24.0 * 24.0 && guardTicks > 0) {
                guardTicks--;
                flightTarget = target.getEyePosition().add(0, 0.25, 0);
                flightTicks = Math.max(flightTicks, 20);
                if (this.distanceToSqr(target) <= 2.3 * 2.3 && guardHitCooldown <= 0) {
                    guardHitCooldown = 16;
                    target.hurtServer(level, this.damageSources().mobAttack(this), 6.0f);
                    Vec3 away = target.position().subtract(this.position());
                    Vec3 push = away.horizontalDistanceSqr() > 0.001
                            ? new Vec3(away.x, 0, away.z).normalize().scale(0.45)
                            : new Vec3(0.45, 0, 0);
                    target.push(push.x, 0.18, push.z);
                    target.hurtMarked = true;
                    target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 1, false, true));
                    target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0, false, true));
                    level.sendParticles(RIBBON_SPARK_DUST,
                            target.getX(), target.getY() + target.getBbHeight() * 0.6, target.getZ(),
                            10, 0.25, 0.25, 0.25, 0.04);
                    level.playSound(null, target.blockPosition(),
                            SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.NEUTRAL, 0.8f, 1.35f);
                }
            } else {
                guardTargetUuid = null;
                guardTicks = 0;
            }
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
                say(RoachDialogue.pick(this, RoachDialogue.GLUE_RIBBON_TEAR));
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

    // ===== 病娇专属：「双翼锁怀 / 独占拥抱」与「背后无声凝视 → 回头秒装乖」 =====

    public boolean startYandereLock(ServerLevel sl, ServerPlayer target) {
        if (!isRibbon() || !isTame() || !isOwnedBy(target)
                || !target.isAlive() || target.isSpectator() || target.isPassenger()
                || isTrapped() || isSquashed() || isStunnedOrDead()
                || isYandereLocking() || yandereLockCooldown > 0) {
            return false;
        }
        if (isInChest()) {
            exitChest();
        }
        if (isCuddlingBed()) {
            exitCuddleBed();
        }
        stopFlying();
        clearEmote();
        clearExpressionOverride();
        entityData.set(DATA_BEHIND_STARE, false);
        behindStareTicks = 0;
        behindStareCaughtTicks = 0;
        this.setOrderedToSit(false);
        this.getNavigation().stop();
        this.setDeltaMovement(Vec3.ZERO);

        Vec3 look = target.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0.0, look.z);
        if (flat.horizontalDistanceSqr() < 0.001) {
            float yawRad = target.getYRot() * Mth.DEG_TO_RAD;
            flat = new Vec3(-Math.sin(yawRad), 0.0, Math.cos(yawRad));
        } else {
            flat = flat.normalize();
        }
        double px = target.getX() + flat.x * 0.68;
        double pz = target.getZ() + flat.z * 0.68;
        this.setPos(px, target.getY(), pz);
        float faceOwner = (float) (Mth.atan2(-(target.getX() - px), target.getZ() - pz) * (180.0 / Math.PI));
        this.setYRot(faceOwner);
        this.yRotO = faceOwner;
        this.setYBodyRot(faceOwner);
        this.yBodyRotO = faceOwner;
        this.setYHeadRot(faceOwner);

        entityData.set(DATA_YANDERE_LOCK_TARGET_ID, target.getId());
        entityData.set(DATA_YANDERE_POUNCE_TICKS, 22);
        entityData.set(DATA_YANDERE_MELT_TICKS, 0);
        entityData.set(DATA_YANDERE_LOCK_STRUGGLES, 0);
        entityData.set(DATA_YANDERE_LOCK_CALMS, 0);
        this.yandereLockTicks = 300;
        this.yandereLockStruggles = 0;
        this.yandereLockCalmCount = 0;
        this.yandereLockInputCooldown = 14;
        Input curIn = target.getLastClientInput();
        this.yandereLockPrevShift = curIn.shift();
        this.yandereLockPrevJump = curIn.jump();

        sl.playSound(null, blockPosition(), JRSounds.ASCARIS_HEARTBEAT, SoundSource.NEUTRAL, 0.95f, 1.08f);
        sl.playSound(null, blockPosition(), SoundEvents.PHANTOM_FLAP, SoundSource.NEUTRAL, 0.90f, 0.92f);
        for (int i = 0; i < 14; i++) {
            double ang = (Math.PI * 2.0 * i) / 14.0;
            sl.sendParticles(YANDERE_DUST, target.getX() + Math.cos(ang) * 0.95, target.getY() + 0.9,
                    target.getZ() + Math.sin(ang) * 0.95, 1, 0.05, 0.12, 0.05, 0.02);
        }
        ServerPlayNetworking.send(target, new CockroachVisualEventPayload(
                CockroachVisualEventPayload.EVENT_YANDERE_PULSE, this.getId(),
                blockPosition().getX(), blockPosition().getY(), blockPosition().getZ(), 28));
        say(RoachDialogue.pick(this, RoachDialogue.YANDERE_LOCK_START_RIBBON), 90);
        target.sendOverlayMessage(Component.literal(
                "§c§o绯缎展开双翼把你锁进了怀里… §7（按 [空格]/摸头/喂甜食温柔哄好 · 按 [Shift] 挣扎）"));

        // 姐妹左右夹击：14 格内已驯服曲奇同步闪现到玩家侧后方贴紧！
        CockroachEntity cookie = sl.getEntitiesOfClass(CockroachEntity.class,
                        target.getBoundingBox().inflate(14.0),
                        e -> e.isAlive() && e != this && e.isCookie() && e.isTame() && e.isOwnedBy(target)
                                && !e.isBusyLocked())
                .stream()
                .min(Comparator.comparingDouble(e -> e.distanceToSqr(target)))
                .orElse(null);
        if (cookie != null) {
            cookie.setOrderedToSit(false);
            cookie.getNavigation().stop();
            cookie.setPos(target.getX() - flat.x * 0.68, target.getY(), target.getZ() - flat.z * 0.68);
            float cYaw = (float) (Mth.atan2(-(target.getX() - cookie.getX()), target.getZ() - cookie.getZ()) * (180.0 / Math.PI));
            cookie.setYRot(cYaw);
            cookie.yRotO = cYaw;
            cookie.setYBodyRot(cYaw);
            cookie.yBodyRotO = cYaw;
            cookie.setYHeadRot(cYaw);
            cookie.addJealousy(15);
            cookie.entityData.set(DATA_YANDERE_PINCER_TICKS, 300);
            cookie.entityData.set(DATA_YANDERE_POUNCE_TICKS, 22);
            cookie.setExpressionOverride(CockroachExpression.YANDERE, 90);
            sl.sendParticles(YANDERE_DUST, cookie.getX(), cookie.getY() + 0.75, cookie.getZ(), 8, 0.25, 0.2, 0.25, 0.02);
            cookie.sayLater(RoachDialogue.pick(cookie, RoachDialogue.YANDERE_LOCK_PINCER_COOKIE), 16);
        }
        return true;
    }

    public void calmYandereLockStep(ServerLevel sl, ServerPlayer target, boolean instantSweet) {
        if (!isYandereLocking(target)) {
            return;
        }
        yandereLockCalmCount += instantSweet ? 2 : 1;
        entityData.set(DATA_YANDERE_LOCK_CALMS, Math.min(2, yandereLockCalmCount));
        yandereLockInputCooldown = 14;
        if (yandereLockCalmCount < 2) {
            setExpressionOverride(CockroachExpression.BLUSH, 35);
            entityData.set(DATA_YANDERE_POUNCE_TICKS, 0);
            sl.sendParticles(ParticleTypes.HEART, getX(), getY() + getVisualHeight(), getZ(),
                    4, 0.22, 0.16, 0.22, 0.02);
            sl.playSound(null, blockPosition(), JRSounds.ASCARIS_HEARTBEAT, SoundSource.NEUTRAL, 0.55f, 0.90f);
            say(RoachDialogue.pick(this, RoachDialogue.YANDERE_LOCK_CALM_STEP_RIBBON), 70);
            target.sendOverlayMessage(Component.literal("§d绯缎的双翼微微松了一点… §7（再按 [空格] 或摸头哄哄她）"));
            return;
        }

        releaseYandereLock(sl, target, false);
        addJealousy(-60);
        addAffection(12);
        List<CockroachEntity> cookies = sl.getEntitiesOfClass(CockroachEntity.class,
                target.getBoundingBox().inflate(14.0),
                e -> e.isAlive() && e != this && e.isCookie() && e.isTame() && e.isOwnedBy(target));
        for (CockroachEntity c : cookies) {
            c.addJealousy(-60);
            c.addAffection(8);
            c.entityData.set(DATA_YANDERE_PINCER_TICKS, 0);
            c.entityData.set(DATA_YANDERE_POUNCE_TICKS, 0);
            c.clearExpressionOverride();
        }
        target.heal(4.0f);
        target.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 0, false, true));
        ServerPlayNetworking.send(target, new CockroachVisualEventPayload(
                CockroachVisualEventPayload.EVENT_YANDERE_MELT, this.getId(),
                blockPosition().getX(), blockPosition().getY(), blockPosition().getZ(), 28));
        setExpressionOverride(CockroachExpression.TEARY, 55);
        entityData.set(DATA_YANDERE_MELT_TICKS, 55);
        playEmote(CockroachEmote.PET_NUZZLE, 70);
        sl.sendParticles(ParticleTypes.HEART, getX(), getY() + getVisualHeight(), getZ(),
                12, 0.32, 0.24, 0.32, 0.03);
        sl.playSound(null, blockPosition(), SoundEvents.CAT_PURR_BABY.value(), SoundSource.NEUTRAL, 0.48f, 1.45f);
        say(RoachDialogue.pick(this, RoachDialogue.YANDERE_LOCK_MELT_RIBBON), 95);
        target.sendOverlayMessage(Component.literal("§d绯缎红着眼眶松开了双翼，轻轻蹭了蹭你的掌心 ♡"));
    }

    public void struggleYandereLockStep(ServerLevel sl, ServerPlayer target) {
        if (!isYandereLocking(target)) {
            return;
        }
        yandereLockStruggles++;
        entityData.set(DATA_YANDERE_LOCK_STRUGGLES, Math.min(4, yandereLockStruggles));
        yandereLockInputCooldown = 14;
        if (yandereLockStruggles < 4) {
            // 越挣扎抱得越紧：猛然前扑收拢至呼吸距离，并带动夹击的曲奇一起勒紧！
            entityData.set(DATA_YANDERE_POUNCE_TICKS, 22);
            Vec3 away = this.position().subtract(target.position());
            Vec3 flat = new Vec3(away.x, 0.0, away.z);
            if (flat.horizontalDistanceSqr() > 0.001) {
                flat = flat.normalize();
                this.setPos(target.getX() + flat.x * 0.54, target.getY(), target.getZ() + flat.z * 0.54);
            }
            for (CockroachEntity c : sl.getEntitiesOfClass(CockroachEntity.class,
                    target.getBoundingBox().inflate(6.0),
                    e -> e.isAlive() && e != this && e.isCookie() && e.getYanderePincerTicks() > 0)) {
                c.entityData.set(DATA_YANDERE_POUNCE_TICKS, 22);
            }
            float pitch = 1.15f + yandereLockStruggles * 0.10f;
            sl.playSound(null, blockPosition(), JRSounds.ASCARIS_HEARTBEAT, SoundSource.NEUTRAL, 0.95f, pitch);
            sl.playSound(null, blockPosition(), SoundEvents.PHANTOM_FLAP, SoundSource.NEUTRAL, 0.85f, 1.25f);
            sl.sendParticles(YANDERE_DUST, target.getX(), target.getY() + 0.9, target.getZ(),
                    10, 0.32, 0.25, 0.32, 0.03);
            ServerPlayNetworking.send(target, new CockroachVisualEventPayload(
                    CockroachVisualEventPayload.EVENT_YANDERE_PULSE, this.getId(),
                    blockPosition().getX(), blockPosition().getY(), blockPosition().getZ(), 22));
            say(RoachDialogue.pick(this, RoachDialogue.YANDERE_LOCK_TIGHTEN_RIBBON), 75);
            target.sendOverlayMessage(Component.literal(
                    "§c§o越挣扎双翼抱得越紧了… §7（按 [空格] 温柔哄好 / 挣扎 " + yandereLockStruggles + "/4）"));
            return;
        }

        // 第 4 次挣脱：室外净空充足时暴走抱上高空丢下并在快落地前反悔救下！
        if (startYandereSkyDrop(sl, target)) {
            return;
        }

        releaseYandereLock(sl, target, true);
        Vec3 push = target.position().subtract(this.position());
        if (push.horizontalDistanceSqr() > 0.001) {
            Vec3 n = new Vec3(push.x, 0.0, push.z).normalize().scale(0.28);
            target.push(n.x, 0.08, n.z);
            target.hurtMarked = true;
        }
        addJealousy(10);
        setExpressionOverride(CockroachExpression.TEARY, 60);
        say(RoachDialogue.pick(this, RoachDialogue.YANDERE_LOCK_BROKEN_RIBBON), 85);
        target.sendOverlayMessage(Component.literal("§c你勉强挣开了绯缎的双翼…她却在原地微笑着盯着你。"));
    }

    public void releaseYandereLock(ServerLevel sl, @Nullable ServerPlayer target, boolean struggledFree) {
        entityData.set(DATA_YANDERE_LOCK_TARGET_ID, -1);
        entityData.set(DATA_YANDERE_POUNCE_TICKS, 0);
        entityData.set(DATA_YANDERE_LOCK_STRUGGLES, 0);
        entityData.set(DATA_YANDERE_LOCK_CALMS, 0);
        this.yandereLockTicks = 0;
        this.yandereLockStruggles = 0;
        this.yandereLockCalmCount = 0;
        this.yandereLockInputCooldown = 0;
        this.yandereLockCooldown = struggledFree ? 240 : 320;
        for (CockroachEntity c : sl.getEntitiesOfClass(CockroachEntity.class,
                this.getBoundingBox().inflate(10.0),
                e -> e.isAlive() && e != this && e.isCookie() && e.getYanderePincerTicks() > 0)) {
            c.entityData.set(DATA_YANDERE_PINCER_TICKS, 0);
            c.entityData.set(DATA_YANDERE_POUNCE_TICKS, 0);
        }
    }

    private void tickYandereLock(ServerLevel sl) {
        int tid = entityData.get(DATA_YANDERE_LOCK_TARGET_ID);
        if (!(sl.getEntity(tid) instanceof ServerPlayer target)
                || !target.isAlive() || target.isSpectator() || target.isPassenger()
                || yandereLockTicks <= 0) {
            releaseYandereLock(sl, null, true);
            return;
        }
        if (this.distanceToSqr(target) > 25.0) {
            if (this.distanceToSqr(target) <= 144.0 && startYandereSkyDrop(sl, target)) {
                return;
            }
            releaseYandereLock(sl, null, true);
            return;
        }
        yandereLockTicks--;
        if (yandereLockInputCooldown > 0) {
            yandereLockInputCooldown--;
        }
        this.getNavigation().stop();
        this.setDeltaMovement(Vec3.ZERO);

        // 柔和强力维持面对面贴近（绝不扣血）
        double distSq = this.distanceToSqr(target);
        if (distSq > 0.88 * 0.88) {
            Vec3 toRoach = this.position().subtract(target.position());
            Vec3 flat = new Vec3(toRoach.x, 0.0, toRoach.z);
            if (flat.horizontalDistanceSqr() > 0.001) {
                flat = flat.normalize();
                target.setDeltaMovement(flat.x * 0.30, target.getDeltaMovement().y, flat.z * 0.30);
                target.hurtMarked = true;
            }
        }
        // 同步保持夹击曲奇贴在玩家身后
        for (CockroachEntity c : sl.getEntitiesOfClass(CockroachEntity.class,
                target.getBoundingBox().inflate(8.0),
                e -> e.isAlive() && e != this && e.isCookie() && e.getYanderePincerTicks() > 0)) {
            Vec3 away = this.position().subtract(target.position());
            Vec3 flat = new Vec3(away.x, 0.0, away.z);
            if (flat.horizontalDistanceSqr() > 0.001) {
                flat = flat.normalize();
                double cx = target.getX() - flat.x * 0.72;
                double cz = target.getZ() - flat.z * 0.72;
                c.setPos(cx, target.getY(), cz);
                float cYaw = (float) (Mth.atan2(-(target.getX() - cx), target.getZ() - cz) * (180.0 / Math.PI));
                c.setYRot(cYaw);
                c.yRotO = cYaw;
                c.setYBodyRot(cYaw);
                c.yBodyRotO = cYaw;
                c.setYHeadRot(cYaw);
            }
        }
        float yaw = (float) (Mth.atan2(-(target.getX() - this.getX()), target.getZ() - this.getZ()) * (180.0 / Math.PI));
        this.setYRot(yaw);
        this.yRotO = yaw;
        this.setYBodyRot(yaw);
        this.yBodyRotO = yaw;
        this.setYHeadRot(yaw);

        if (yandereLockTicks % 16 == 0) {
            sl.playSound(null, blockPosition(), JRSounds.ASCARIS_HEARTBEAT, SoundSource.NEUTRAL, 0.65f, 1.08f + yandereLockStruggles * 0.06f);
            sl.sendParticles(YANDERE_DUST, getX(), getY() + getVisualHeight() * 0.72, getZ(),
                    4, 0.28, 0.22, 0.28, 0.02);
        }

        Input in = target.getLastClientInput();
        boolean shiftEdge = in.shift() && !yandereLockPrevShift;
        boolean jumpEdge = in.jump() && !yandereLockPrevJump;
        boolean moving = in.forward() || in.backward() || in.left() || in.right();
        yandereLockPrevShift = in.shift();
        yandereLockPrevJump = in.jump();

        if (yandereLockInputCooldown <= 0) {
            if (jumpEdge) {
                calmYandereLockStep(sl, target, false);
            } else if (shiftEdge || moving) {
                struggleYandereLockStep(sl, target);
            }
        }
    }

    /** 病娇暴走加戏：强行抱起挣脱的玩家直冲高空 → 松手自由落体 → 离地前一秒彻底破防极限接住 → 落地哭腔道歉。 */
    public boolean startYandereSkyDrop(ServerLevel sl, ServerPlayer target) {
        if (!isRibbon() || !isTame() || !isOwnedBy(target)
                || !target.isAlive() || target.isSpectator() || target.isPassenger()
                || isTrapped() || isSquashed() || isStunnedOrDead() || isYandereSkyDropping()) {
            return false;
        }
        int clearHeadroom = 0;
        for (int dy = 2; dy <= 42; dy++) {
            AABB slice = new AABB(
                    target.getX() - 0.32, target.getY() + dy, target.getZ() - 0.32,
                    target.getX() + 0.32, target.getY() + dy + 1.0, target.getZ() + 0.32);
            if (!sl.noCollision(this, slice)) {
                break;
            }
            clearHeadroom = dy - 1;
        }
        if (clearHeadroom < 8) {
            return false;
        }
        int ascent = Mth.clamp(clearHeadroom - 2, 10, 34);

        if (isYandereLocking()) {
            releaseYandereLock(sl, target, true);
        }
        if (isInChest()) {
            exitChest();
        }
        if (isCuddlingBed()) {
            exitCuddleBed();
        }
        stopFlying();
        clearEmote();
        clearExpressionOverride();
        entityData.set(DATA_BEHIND_STARE, false);
        this.setOrderedToSit(false);
        this.getNavigation().stop();
        this.setPos(target.getX(), target.getY(), target.getZ());
        this.setYRot(target.getYRot());
        this.yRotO = target.getYRot();
        this.setYBodyRot(target.getYRot());
        this.yBodyRotO = target.getYRot();
        this.setYHeadRot(target.getYRot());

        entityData.set(DATA_YANDERE_SKY_DROP_STAGE, SKY_DROP_ASCENDING);
        target.setShiftKeyDown(false);
        boolean mounted = target.startRiding(this, true, true);
        if (!mounted) {
            entityData.set(DATA_YANDERE_SKY_DROP_STAGE, SKY_DROP_NONE);
            return false;
        }

        this.skyDropTargetUuid = target.getUUID();
        this.skyDropOriginX = target.getX();
        this.skyDropOriginZ = target.getZ();
        this.skyDropStartY = target.getY();
        this.skyDropPeakY = target.getY() + ascent;
        this.skyDropTicks = 0;
        this.skyDropEscapeAttempts = 0;
        this.skyDropPrevShift = target.getLastClientInput().shift();
        this.skyDropCatchAftermath = false;
        this.setNoGravity(true);
        this.resetFallDistance();
        target.resetFallDistance();
        this.setDeltaMovement(0.0, 0.42, 0.0);

        sl.playSound(null, blockPosition(), SoundEvents.PHANTOM_FLAP, SoundSource.NEUTRAL, 1.0f, 1.15f);
        sl.playSound(null, blockPosition(), JRSounds.ASCARIS_HEARTBEAT, SoundSource.NEUTRAL, 0.95f, 1.18f);
        sl.sendParticles(YANDERE_DUST, target.getX(), target.getY() + 0.8, target.getZ(), 14, 0.35, 0.25, 0.35, 0.04);
        ServerPlayNetworking.send(target, new CockroachVisualEventPayload(
                CockroachVisualEventPayload.EVENT_YANDERE_PULSE, this.getId(),
                blockPosition().getX(), blockPosition().getY(), blockPosition().getZ(), 36));
        say(RoachDialogue.pick(this, RoachDialogue.YANDERE_SKY_DROP_LIFT_RIBBON), 120);
        target.sendOverlayMessage(Component.literal("§c§o绯缎黑化失控，强行抱起你直冲高空……！"));
        return true;
    }

    private static double measureGroundClearance(ServerLevel sl, ServerPlayer target) {
        BlockPos pos = target.blockPosition();
        for (int dy = 1; dy <= 48; dy++) {
            BlockPos check = pos.below(dy);
            BlockState bs = sl.getBlockState(check);
            if (sl.getFluidState(check).is(FluidTags.LAVA)
                    || (!bs.isAir() && !bs.getCollisionShape(sl, check).isEmpty())) {
                return Math.max(0.0, target.getY() - (check.getY() + 1.0));
            }
        }
        return 48.0;
    }

    private void tickYandereSkyDrop(ServerLevel sl) {
        int stage = getYandereSkyDropStage();
        if (stage == SKY_DROP_ASCENDING) {
            return; // 由 travel() 权威驱动螺旋拉升
        }
        if (skyDropTargetUuid == null || !(sl.getEntity(skyDropTargetUuid) instanceof ServerPlayer target)
                || !target.isAlive() || target.isSpectator()) {
            entityData.set(DATA_YANDERE_SKY_DROP_STAGE, SKY_DROP_NONE);
            this.skyDropTargetUuid = null;
            this.skyDropTicks = 0;
            this.setNoGravity(false);
            return;
        }
        this.getNavigation().stop();
        this.setNoGravity(true);
        skyDropTicks++;

        if (stage == SKY_DROP_DROPPED) {
            // 悬停高空冷冷俯视，直至离地快撞击前瞬间彻底破防俯冲！
            this.setDeltaMovement(0.0, 0.02, 0.0);
            float yaw = (float) (Mth.atan2(-(target.getX() - this.getX()), target.getZ() - this.getZ()) * (180.0 / Math.PI));
            this.setYRot(yaw);
            this.yRotO = yaw;
            this.setYBodyRot(yaw);
            this.yBodyRotO = yaw;
            this.setYHeadRot(yaw);

            double clearance = measureGroundClearance(sl, target);
            double fallen = skyDropPeakY - target.getY();
            double triggerFall = Math.max(6.0, (skyDropPeakY - skyDropStartY) * 0.55);
            if ((skyDropTicks >= 6 && target.onGround())
                    || (skyDropTicks >= 8 && (clearance <= 9.0 || fallen >= triggerFall || isImminentImpact(sl, target)))
                    || skyDropTicks >= 32) {
                entityData.set(DATA_YANDERE_SKY_DROP_STAGE, SKY_DROP_DIVING_CATCH);
                this.skyDropTicks = 0;
                setExpressionOverride(CockroachExpression.PANIC, 45);
                say(RoachDialogue.pick(this, RoachDialogue.YANDERE_SKY_DROP_CATCH_RIBBON), 75);
                sl.playSound(null, blockPosition(), SoundEvents.PHANTOM_FLAP, SoundSource.NEUTRAL, 1.0f, 1.62f);
            }
            return;
        }

        if (stage == SKY_DROP_DIVING_CATCH) {
            Vec3 intercept = target.position().add(target.getDeltaMovement().scale(1.2));
            Vec3 delta = intercept.subtract(this.position());
            double dist = delta.length();
            double clearance = measureGroundClearance(sl, target);
            if (dist <= 3.6 || clearance <= 4.2 || isImminentImpact(sl, target) || target.onGround()) {
                entityData.set(DATA_YANDERE_SKY_DROP_STAGE, SKY_DROP_NONE);
                this.skyDropTargetUuid = null;
                this.skyDropTicks = 0;
                this.skyDropCatchAftermath = true;
                String keptLine = getSpeechText();
                int keptTicks = getSpeechTicks();
                target.resetFallDistance();
                boolean caught = catchPlayerInMidAirRescue(sl, target, false);
                if (caught) {
                    this.carryAutoLiftTicks = 12;
                    if (!keptLine.isEmpty() && keptTicks > 10) {
                        entityData.set(DATA_SPEECH_TEXT, keptLine);
                        entityData.set(DATA_SPEECH_TICKS, Math.max(keptTicks, 45));
                        entityData.set(DATA_SPEECH_MAX_TICKS, Math.max(keptTicks, 45));
                    }
                    target.sendOverlayMessage(Component.literal("§d绯缎在离地前一秒拼命接住了你！"));
                } else {
                    target.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 60, 0, false, true));
                    this.skyDropCatchAftermath = false;
                }
                return;
            }
            double stepSpeed = Mth.clamp(dist * 0.58, 2.4, 4.4);
            Vec3 moveVec = delta.scale(stepSpeed / Math.max(0.001, dist));
            this.setPos(this.getX() + moveVec.x, this.getY() + moveVec.y, this.getZ() + moveVec.z);
            float yaw = (float) (Mth.atan2(-moveVec.x, moveVec.z) * (180.0 / Math.PI));
            this.setYRot(yaw);
            this.yRotO = yaw;
            this.setYBodyRot(yaw);
            this.yBodyRotO = yaw;
            this.setYHeadRot(yaw);
            sl.sendParticles(RIBBON_SPARK_DUST, getX(), getY() + 0.65, getZ(), 4, 0.22, 0.16, 0.22, 0.02);
            sl.sendParticles(AMBER_GLINT_DUST, getX(), getY() + 0.65, getZ(), 4, 0.22, 0.16, 0.22, 0.02);
        }
    }

    public boolean startBehindStare(ServerLevel sl, ServerPlayer owner) {
        if (!isTame() || !isOwnedBy(owner) || !owner.isAlive() || owner.isSpectator()
                || owner.isSleeping() || owner.isPassenger() || isBusyLocked() || behindStareCooldown > 0) {
            return false;
        }
        Vec3 look = owner.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0.0, look.z);
        if (flat.horizontalDistanceSqr() < 0.001) {
            float yawRad = owner.getYRot() * Mth.DEG_TO_RAD;
            flat = new Vec3(-Math.sin(yawRad), 0.0, Math.cos(yawRad));
        } else {
            flat = flat.normalize();
        }
        double dist = 1.65;
        BlockPos tryPos = BlockPos.containing(owner.getX() - flat.x * dist, owner.getY(), owner.getZ() - flat.z * dist);
        if (!sl.getBlockState(tryPos).getCollisionShape(sl, tryPos).isEmpty()) {
            dist = 1.1;
        }
        double px = owner.getX() - flat.x * dist;
        double pz = owner.getZ() - flat.z * dist;
        this.setOrderedToSit(false);
        this.getNavigation().stop();
        this.setDeltaMovement(Vec3.ZERO);
        this.setPos(px, owner.getY(), pz);
        float yaw = (float) (Mth.atan2(-(owner.getX() - px), owner.getZ() - pz) * (180.0 / Math.PI));
        this.setYRot(yaw);
        this.yRotO = yaw;
        this.setYBodyRot(yaw);
        this.setYHeadRot(yaw);

        entityData.set(DATA_BEHIND_STARE, true);
        this.behindStareTicks = 180;
        this.behindStareCaughtTicks = 0;
        sl.sendParticles(YANDERE_DUST, px, owner.getY() + 0.8, pz, 6, 0.22, 0.18, 0.22, 0.02);
        return true;
    }

    private void tickBehindStare(ServerLevel sl) {
        if (!(getOwner() instanceof ServerPlayer owner) || !owner.isAlive()
                || owner.level() != sl || this.distanceToSqr(owner) > 64.0) {
            entityData.set(DATA_BEHIND_STARE, false);
            behindStareTicks = 0;
            behindStareCaughtTicks = 0;
            return;
        }
        this.getNavigation().stop();
        this.setDeltaMovement(Vec3.ZERO);
        float yaw = (float) (Mth.atan2(-(owner.getX() - this.getX()), owner.getZ() - this.getZ()) * (180.0 / Math.PI));
        this.setYRot(yaw);
        this.setYBodyRot(yaw);
        this.setYHeadRot(yaw);

        if (behindStareCaughtTicks > 0) {
            behindStareCaughtTicks--;
            if (behindStareCaughtTicks == 0) {
                entityData.set(DATA_BEHIND_STARE, false);
                behindStareTicks = 0;
                behindStareCooldown = 480;
                setExpressionOverride(CockroachExpression.BLUSH, 50);
                playEmote(isRibbon() ? CockroachEmote.WAVE : CockroachEmote.HOP, 46);
                say(RoachDialogue.pick(this, RoachDialogue.YANDERE_BEHIND_CAUGHT_COOKIE, RoachDialogue.YANDERE_BEHIND_CAUGHT_RIBBON), 90);
            }
            return;
        }

        behindStareTicks--;
        if (behindStareTicks <= 0) {
            entityData.set(DATA_BEHIND_STARE, false);
            behindStareCooldown = 360;
            return;
        }
        if (behindStareTicks % 20 == 0) {
            sl.playSound(null, blockPosition(), JRSounds.ASCARIS_HEARTBEAT, SoundSource.NEUTRAL, 0.36f, 0.96f);
            sl.sendParticles(YANDERE_DUST, getX(), getY() + getVisualHeight() * 0.8, getZ(), 2, 0.16, 0.12, 0.16, 0.01);
        }

        Vec3 toRoach = this.getEyePosition().subtract(owner.getEyePosition());
        if (toRoach.lengthSqr() > 0.01) {
            double dot = owner.getLookAngle().normalize().dot(toRoach.normalize());
            if (dot > 0.65 && (180 - behindStareTicks) >= 8) {
                behindStareCaughtTicks = 16;
                ServerPlayNetworking.send(owner, new CockroachVisualEventPayload(
                        CockroachVisualEventPayload.EVENT_YANDERE_PULSE, this.getId(),
                        blockPosition().getX(), blockPosition().getY(), blockPosition().getZ(), 16));
            }
        }
    }

    // ===== 整活三件套交互逻辑 =====

    /** 蓝白人字拖拍打 / 飞掷命中：拍成 3 秒贴地扁片（拍不死）并震落琥珀甲片 + 呼叫姐姐护妹！ */
    public void onSlappedBySlipper(@Nullable Player attacker) {
        if (!(level() instanceof ServerLevel level)) {
            return;
        }
        // 满羁绊家人反转：不再吓跑或护妹敌对，改发温馨/微病娇吐槽（高醋意绯缎直接反手双翼锁怀！）
        if (isFamily() && attacker != null && isOwnedBy(attacker)) {
            if (isRibbon() && getJealousy() >= 65 && attacker instanceof ServerPlayer sp
                    && startYandereLock(level, sp)) {
                return;
            }
            playEmote(isRibbon() ? CockroachEmote.PET_NUZZLE : CockroachEmote.HOP);
            level.sendParticles(ParticleTypes.HEART, getX(), getY() + getVisualHeight(), getZ(), 3, 0.18, 0.12, 0.18, 0.02);
            if (isJealous()) {
                say(RoachDialogue.pick(this, RoachDialogue.SLIPPER_JEALOUS_PLAY_COOKIE, RoachDialogue.SLIPPER_JEALOUS_PLAY_RIBBON));
            } else {
                say(RoachDialogue.pick(this, RoachDialogue.SLIPPER_FAMILY_PLAY_COOKIE, RoachDialogue.SLIPPER_FAMILY_PLAY_RIBBON));
            }
            return;
        }
        clearEmote();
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

        say(RoachDialogue.pick(this, RoachDialogue.SLIPPER_WILD_SQUASH_COOKIE, RoachDialogue.SLIPPER_WILD_SQUASH_RIBBON));
        playCue(isRibbon() ? JRSounds.ROACH_RIBBON_STARTLE : JRSounds.ROACH_COOKIE_STARTLE, 36);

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
            if (sprayer != null && isFamily() && isOwnedBy(sprayer)) {
                if (isRibbon() && getJealousy() >= 65 && sprayer instanceof ServerPlayer sp
                        && startYandereLock(level, sp)) {
                    return;
                }
                say(RoachDialogue.pick(this, RoachDialogue.SPRAY_IMMUNE_FAMILY_COOKIE, RoachDialogue.SPRAY_IMMUNE_FAMILY_RIBBON));
            } else {
                say(RoachDialogue.pick(this, RoachDialogue.SPRAY_IMMUNE_WILD_COOKIE, RoachDialogue.SPRAY_IMMUNE_WILD_RIBBON));
            }
            if (sprayer != null) {
                sprayer.sendOverlayMessage(Component.literal(
                        isRibbon() ? "§d绯缎已满级抗药，喷雾反而回血了" : "§a曲奇已满级抗药，完全免疫"));
            }
            if (isRibbon() && canFly()) {
                Vec3 soar = sprayer != null ? sprayer.getEyePosition().add(0, 1.3, 0) : this.position().add(0, 2.8, 0);
                startFlying(soar, 65);
            } else {
                playEmote(CockroachEmote.HOP);
            }
            return;
        }

        int nextRes = res + 1;
        setPesticideResistance(nextRes);
        clearEmote();
        int stun = switch (res) {
            case 0 -> 70;
            case 1 -> 30;
            default -> 10;
        };
        this.stunnedTicks = stun;
        setPoseState(res == 0 ? CockroachPoseState.PLAY_DEAD : CockroachPoseState.STUNNED_FLASH);
        String line = switch (res) {
            case 0 -> RoachDialogue.pick(this, RoachDialogue.SPRAY_LV0_COOKIE, RoachDialogue.SPRAY_LV0_RIBBON);
            case 1 -> RoachDialogue.pick(this, RoachDialogue.SPRAY_LV1_COOKIE, RoachDialogue.SPRAY_LV1_RIBBON);
            default -> RoachDialogue.pick(this, RoachDialogue.SPRAY_LV2_COOKIE, RoachDialogue.SPRAY_LV2_RIBBON);
        };
        say(line);
        if (sprayer != null) {
            String msg = switch (res) {
                case 0 -> "§a抗药进化 Lv.0 → Lv.1";
                case 1 -> "§e抗药进化 Lv.1 → Lv.2";
                default -> "§c抗药进化 Lv.2 → Lv.3 MAX";
            };
            sprayer.sendOverlayMessage(Component.literal(msg));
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
        clearEmote();
        this.getNavigation().stop();
        this.setDeltaMovement(Vec3.ZERO);
        entityData.set(DATA_TRAPPED_POS, Optional.of(boardPos.immutable()));
        setPoseState(CockroachPoseState.TRAPPED);
        this.setPos(boardPos.getX() + 0.5, boardPos.getY() + 0.08, boardPos.getZ() + 0.5);
        if (level() instanceof ServerLevel sl) {
            sl.playSound(null, boardPos, SoundEvents.SLIME_BLOCK_PLACE, SoundSource.BLOCKS, 0.9f, 1.2f);
            sl.sendParticles(COOKIE_CRUMB_DUST, getX(), getY() + 0.2, getZ(), 10, 0.22, 0.12, 0.22, 0.02);
            if (!isTame()) {
                this.trappedHintCooldown = 90;
                say(RoachDialogue.pick(this, RoachDialogue.TRAPPED_HINT_COOKIE, RoachDialogue.TRAPPED_HINT_RIBBON), 100);
            }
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
        clearEmote();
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
        this.lastChestPos = pos.immutable();
        if (isTame()) {
            setClaimedChestPos(pos);
        }
        if (level() instanceof ServerLevel sl) {
            ChestRoachController.markChestOccupied(sl, pos);
        }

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
                    RoachFamilyController.handleJealousyOnOtherRoach(opener, this);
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
                        setClaimedChestPos(cPos);
                        ChestRoachController.markChestOccupied(level, cPos);
                        exitChest();
                        this.setPos(cPos.getX() + 0.5, cPos.getY() + 0.94, cPos.getZ() + 0.5);
                        this.setDeltaMovement(facing.getStepX() * 0.12, 0.25, facing.getStepZ() * 0.12);
                        setPoseState(CockroachPoseState.NORMAL);
                        say(RoachDialogue.pick(this, RoachDialogue.TAME_SUCCESS_COOKIE, RoachDialogue.TAME_SUCCESS_RIBBON));
                        opener.sendOverlayMessage(Component.literal(
                                isRibbon() ? "§d绯缎已成为你的家人伙伴" : "§e曲奇已成为你的家人伙伴"));
                        return;
                    } else {
                        entityData.set(DATA_PEEK_TICKS, 38);
                        setPoseState(CockroachPoseState.CHEST_PEEK);
                        say(RoachDialogue.pick(this, RoachDialogue.CHEST_PEEK_FEED_COOKIE, RoachDialogue.CHEST_PEEK_FEED_RIBBON));
                        opener.sendOverlayMessage(Component.literal("§e信任 " + getTrust() + "/100"));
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
                this.startleTicks = 14;
                playEmote(CockroachEmote.STARTLE, 14);
                this.fleeTicks = 90;
                this.seekHideChestCooldown = 36;
                if (opener != null) {
                    Vec3 away = this.position().subtract(opener.position());
                    if (away.horizontalDistanceSqr() < 0.01) {
                        away = new Vec3(facing.getStepX(), 0, facing.getStepZ());
                    }
                    this.fleeTarget = this.position().add(away.normalize().scale(7.5));
                    say(RoachDialogue.pick(this, RoachDialogue.CHEST_SCURRY_COOKIE));
                    playCue(JRSounds.ROACH_COOKIE_STARTLE, 36);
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
                    say(RoachDialogue.pick(this, RoachDialogue.CHEST_JUMPSCARE_RIBBON));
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
                say(RoachDialogue.pick(this, RoachDialogue.CHEST_FLASHBANG_COOKIE, RoachDialogue.CHEST_FLASHBANG_RIBBON));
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
                playEmote(CockroachEmote.STARTLE, 24);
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
        if (petCooldown > 0) {
            petCooldown--;
        }
        if (ambientEmoteCooldown > 0) {
            ambientEmoteCooldown--;
        }
        if (highFiveCooldown > 0) {
            highFiveCooldown--;
        }
        if (guardHitCooldown > 0) {
            guardHitCooldown--;
        }
        if (guardCookieCooldown > 0) {
            guardCookieCooldown--;
        }
        if (carryAffectionCooldown > 0) {
            carryAffectionCooldown--;
        }
        if (lapAffectionCooldown > 0) {
            lapAffectionCooldown--;
        }
        if (lapSnuggleCooldown > 0) {
            lapSnuggleCooldown--;
        }
        if (yandereLockCooldown > 0) {
            yandereLockCooldown--;
        }
        if (behindStareCooldown > 0) {
            behindStareCooldown--;
        }
        if (weaponApproachSayCooldown > 0) {
            weaponApproachSayCooldown--;
        }
        if (chestStalkCooldown > 0) {
            chestStalkCooldown--;
        }
        if (cueCooldownTicks > 0) {
            cueCooldownTicks--;
        }

        if (!level().isClientSide()) {
            int sTicks = entityData.get(DATA_SPEECH_TICKS);
            if (sTicks > 0) {
                sTicks--;
                entityData.set(DATA_SPEECH_TICKS, sTicks);
                if (sTicks == 0) {
                    entityData.set(DATA_SPEECH_TEXT, "");
                    entityData.set(DATA_SPEECH_MAX_TICKS, 0);
                }
            }
            if (queuedSpeechDelay > 0) {
                queuedSpeechDelay--;
                if (queuedSpeechDelay == 0 && !queuedSpeechText.isEmpty()) {
                    String nextText = queuedSpeechText;
                    int nextDur = queuedSpeechDuration;
                    queuedSpeechText = "";
                    say(nextText, nextDur);
                }
            }
            int eTicks = entityData.get(DATA_EMOTE_TICKS);
            if (eTicks > 0) {
                eTicks--;
                entityData.set(DATA_EMOTE_TICKS, eTicks);
                if (eTicks == 0) {
                    entityData.set(DATA_EMOTE, CockroachEmote.NONE.id());
                }
            }
            int exprTicks = entityData.get(DATA_EXPRESSION_OVERRIDE_TICKS);
            if (exprTicks > 0) {
                exprTicks--;
                entityData.set(DATA_EXPRESSION_OVERRIDE_TICKS, exprTicks);
                if (exprTicks == 0) {
                    entityData.set(DATA_EXPRESSION_OVERRIDE, -1);
                }
            }
            int lpPet = entityData.get(DATA_LAP_PET_TICKS);
            if (lpPet > 0) {
                entityData.set(DATA_LAP_PET_TICKS, lpPet - 1);
            }
            int yp = entityData.get(DATA_YANDERE_POUNCE_TICKS);
            if (yp > 0) {
                entityData.set(DATA_YANDERE_POUNCE_TICKS, yp - 1);
            }
            int ym = entityData.get(DATA_YANDERE_MELT_TICKS);
            if (ym > 0) {
                entityData.set(DATA_YANDERE_MELT_TICKS, ym - 1);
            }
            int ypi = entityData.get(DATA_YANDERE_PINCER_TICKS);
            if (ypi > 0) {
                entityData.set(DATA_YANDERE_PINCER_TICKS, ypi - 1);
            }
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

        // 绯缎抱玩家飞行/滑翔状态：保持无重力、清空摔落距离，并由 travel() 驱动
        if (isCarryingPlayer()) {
            this.getNavigation().stop();
            this.setNoGravity(true);
            this.resetFallDistance();
            if (getFirstPassenger() instanceof Player p) {
                p.resetFallDistance();
            }
            if (!level().isClientSide()) {
                entityData.set(DATA_FLYING, false);
                entityData.set(DATA_GLIDING, false);
                entityData.set(DATA_RUNNING, false);
            }
            return;
        }

        // 绯缎膝枕状态：静坐轻抚、缓慢回血、安抚醋意、轻声低语
        if (isLapPillowActive()) {
            this.getNavigation().stop();
            Vec3 dm = this.getDeltaMovement();
            this.setDeltaMovement(0.0, dm.y, 0.0);
            this.setNoGravity(false);
            if (!level().isClientSide() && level() instanceof ServerLevel sl) {
                lapPillowTick++;
                if (getFirstPassenger() instanceof ServerPlayer rider
                        && rider.getLastClientInput().jump() && lapSnuggleCooldown <= 0) {
                    lapSnuggleCooldown = 45;
                    if (rider.getHealth() < rider.getMaxHealth()) {
                        rider.heal(2.0f);
                    }
                    if (getJealousy() > 0) {
                        addJealousy(-10);
                    }
                    addAffection(4);
                    sl.sendParticles(ParticleTypes.HEART, getX(), getY() + getVisualHeight() * 0.85, getZ(),
                            6, 0.24, 0.18, 0.24, 0.02);
                    sl.playSound(null, blockPosition(), SoundEvents.CAT_PURR_BABY.value(), SoundSource.NEUTRAL, 0.45f, 1.55f);
                    say(RoachDialogue.pick(this, RoachDialogue.LAP_PILLOW_SNUGGLE_RIBBON));
                    rider.sendOverlayMessage(Component.literal("§d你往绯缎腿里蹭了蹭，她耳根红透了 ♡"));
                }
                if (lapPillowTick % 40 == 0 && getFirstPassenger() instanceof Player rider) {
                    if (rider.getHealth() < rider.getMaxHealth()) {
                        rider.heal(1.0f);
                    }
                    rider.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 60, 0, false, true));
                    sl.sendParticles(ParticleTypes.HEART, getX(), getY() + getVisualHeight() * 0.9, getZ(),
                            2, 0.18, 0.14, 0.18, 0.02);
                    sl.playSound(null, blockPosition(), SoundEvents.CAT_PURR_BABY.value(), SoundSource.NEUTRAL, 0.22f, 1.45f);
                    if (getJealousy() > 0) {
                        addJealousy(-5);
                    }
                }
                if (lapPillowTick % 140 == 0) {
                    say(RoachDialogue.pick(this, RoachDialogue.LAP_PILLOW_IDLE_RIBBON));
                    addAffection(2);
                }
            }
            return;
        }

        // 曲奇反向膝枕状态：乖乖枕在主人腿上，按空格摸头顺毛、缓慢回血、安抚醋意
        if (isRestingOnOwnerLap()) {
            this.getNavigation().stop();
            Vec3 dm = this.getDeltaMovement();
            this.setDeltaMovement(0.0, dm.y, 0.0);
            this.setNoGravity(false);
            this.yBodyRotO = this.yBodyRot = this.getYRot();
            if (!level().isClientSide() && level() instanceof ServerLevel sl) {
                lapPillowTick++;
                if (getFirstPassenger() instanceof ServerPlayer rider
                        && rider.getLastClientInput().jump() && lapSnuggleCooldown <= 0) {
                    lapSnuggleCooldown = 40;
                    entityData.set(DATA_LAP_PET_TICKS, 28);
                    if (rider.getHealth() < rider.getMaxHealth()) {
                        rider.heal(2.0f);
                    }
                    this.heal(2.0f);
                    if (getJealousy() > 0) {
                        addJealousy(-10);
                    }
                    addAffection(4);
                    sl.sendParticles(ParticleTypes.HEART, getX(), getY() + 0.78, getZ(),
                            6, 0.24, 0.18, 0.24, 0.02);
                    sl.playSound(null, blockPosition(), SoundEvents.CAT_PURR_BABY.value(), SoundSource.NEUTRAL, 0.45f, 1.62f);
                    say(RoachDialogue.pick(this, RoachDialogue.COOKIE_LAP_PET));
                    rider.sendOverlayMessage(Component.literal("§e你温柔地顺着曲奇的触角摸了摸，她舒服得直蹭你掌心 ♡"));
                }
                if (lapPillowTick % 40 == 0 && getFirstPassenger() instanceof Player rider) {
                    if (rider.getHealth() < rider.getMaxHealth()) {
                        rider.heal(1.0f);
                    }
                    rider.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 60, 0, false, true));
                    sl.sendParticles(ParticleTypes.HEART, getX(), getY() + 0.74, getZ(),
                            2, 0.18, 0.14, 0.18, 0.02);
                    sl.playSound(null, blockPosition(), SoundEvents.CAT_PURR_BABY.value(), SoundSource.NEUTRAL, 0.22f, 1.55f);
                    if (getJealousy() > 0) {
                        addJealousy(-5);
                    }
                }
                if (lapPillowTick % 140 == 0) {
                    say(RoachDialogue.pick(this, RoachDialogue.COOKIE_LAP_IDLE));
                    addAffection(2);
                }
            }
            return;
        }

        // 绝境救援全速俯冲冲刺
        if (!level().isClientSide() && level() instanceof ServerLevel sl && isRescueSprinting()) {
            tickRescueSprint(sl);
            return;
        }

        // 病娇双翼锁怀
        if (!level().isClientSide() && level() instanceof ServerLevel sl && isYandereLocking()) {
            tickYandereLock(sl);
            return;
        }

        // 病娇背后无声凝视
        if (!level().isClientSide() && level() instanceof ServerLevel sl && isBehindStaring()) {
            tickBehindStare(sl);
            return;
        }

        // 病娇高空抛下 → 反悔极限救下
        if (!level().isClientSide() && level() instanceof ServerLevel sl && isYandereSkyDropping()) {
            tickYandereSkyDrop(sl);
            return;
        }

        // 绝境救援落地后怕喘气状态
        int aftermath = entityData.get(DATA_RESCUE_AFTERMATH_TICKS);
        if (aftermath > 0) {
            if (!level().isClientSide()) {
                aftermath--;
                entityData.set(DATA_RESCUE_AFTERMATH_TICKS, aftermath);
                this.getNavigation().stop();
                Vec3 dm = this.getDeltaMovement();
                this.setDeltaMovement(0.0, dm.y, 0.0);
                if (getOwner() instanceof Player owner && owner.distanceToSqr(this) <= 16.0 * 16.0) {
                    this.getLookControl().setLookAt(owner, 30.0f, 30.0f);
                }
                if (aftermath % 12 == 0 && level() instanceof ServerLevel sl) {
                    sl.sendParticles(ParticleTypes.CLOUD, getX(), getY() + getVisualHeight() * 0.85, getZ(),
                            1, 0.14, 0.08, 0.14, 0.01);
                    sl.sendParticles(ParticleTypes.SPLASH, getX(), getY() + getVisualHeight() * 0.92, getZ(),
                            2, 0.16, 0.08, 0.16, 0.02);
                }
                if (aftermath % 14 == 0 && level() instanceof ServerLevel sl) {
                    sl.playSound(null, blockPosition(), JRSounds.ASCARIS_HEARTBEAT, SoundSource.NEUTRAL, 0.42f, 1.28f);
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
                if (!level().isClientSide() && !isTame()) {
                    if (trappedHintCooldown > 0) {
                        trappedHintCooldown--;
                    } else if (!isSpeaking()) {
                        trappedHintCooldown = 90;
                        say(RoachDialogue.pick(this, RoachDialogue.TRAPPED_HINT_COOKIE, RoachDialogue.TRAPPED_HINT_RIBBON), 90);
                    }
                }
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

        // 滑翔物理 & 奔跑/滑翔同步标志
        boolean gliding = !isInChest() && !isFlying() && !isTrapped() && !isSquashed()
                && !isStunnedOrDead() && !isCuddlingBed() && !onGround() && !isInWater()
                && getDeltaMovement().y < -0.10;
        if (gliding && getDeltaMovement().y < -0.14) {
            Vec3 dm = getDeltaMovement();
            this.setDeltaMovement(dm.x, -0.14, dm.z);
        }
        if (!level().isClientSide() && level() instanceof ServerLevel sl) {
            entityData.set(DATA_GLIDING, gliding || isFlutting());
            boolean running = fleeTicks > 0 || (!isBusyLocked() && !isOrderedToSit()
                    && getNavigation().isInProgress() && getDeltaMovement().horizontalDistanceSqr() > 0.022);
            entityData.set(DATA_RUNNING, running);

            // 吃醋/黏人时紧跟在主人身边，并飘暗玫瑰红粒子与低沉轻心跳
            if (isJealous() && !isInChest()) {
                if (this.tickCount % 10 == 0) {
                    sl.sendParticles(YANDERE_DUST, getX(), getY() + getVisualHeight() * 0.72, getZ(),
                            2, 0.22, 0.16, 0.22, 0.01);
                }
                if (getJealousy() >= 60 && this.tickCount % 24 == 0
                        && getOwner() instanceof Player owner && this.distanceToSqr(owner) <= 25.0) {
                    sl.playSound(null, blockPosition(), JRSounds.ASCARIS_HEARTBEAT, SoundSource.NEUTRAL, 0.28f, 1.05f);
                }
                if (!isBusyLocked() && !isOrderedToSit() && this.tickCount % 20 == 0
                        && getOwner() instanceof Player owner) {
                    double dSq = this.distanceToSqr(owner);
                    if (dSq > 4.0 && dSq <= 18.0 * 18.0) {
                        this.getNavigation().moveTo(owner, 1.22);
                    }
                }
            }

            // 满羁绊高醋意：面对拖鞋/杀虫剂不逃反一步步逼近主人！
            if (isFamily() && getJealousy() >= 45 && !isBusyLocked()
                    && getOwner() instanceof ServerPlayer owner && this.distanceToSqr(owner) <= 100.0) {
                ItemStack main = owner.getMainHandItem();
                ItemStack off = owner.getOffhandItem();
                boolean threatening = ChestRoachController.isSlipperItem(main) || ChestRoachController.isSlipperItem(off)
                        || main.is(JRItems.Companion.getINSECTICIDE_SPRAY()) || off.is(JRItems.Companion.getINSECTICIDE_SPRAY());
                if (threatening) {
                    this.setOrderedToSit(false);
                    this.getLookControl().setLookAt(owner, 30.0f, 30.0f);
                    if (this.tickCount % 12 == 0) {
                        this.getNavigation().moveTo(owner, 0.88);
                    }
                    if (weaponApproachSayCooldown <= 0) {
                        weaponApproachSayCooldown = 160;
                        say(RoachDialogue.pick(this, RoachDialogue.YANDERE_APPROACH_WEAPON_COOKIE, RoachDialogue.YANDERE_APPROACH_WEAPON_RIBBON), 90);
                    }
                }
            }

            // 打盹时主人走近 -> 立刻惊醒迎接！
            if (getEmote() == CockroachEmote.DOZE && isTame() && getOwner() instanceof Player owner
                    && owner.distanceToSqr(this) <= 4.5 * 4.5) {
                playEmote(isRibbon() ? CockroachEmote.WAVE : CockroachEmote.HOP);
                sl.sendParticles(ParticleTypes.HEART, getX(), getY() + getVisualHeight(), getZ(),
                        2, 0.16, 0.1, 0.16, 0.02);
            }

            // 待机日常生动表情（深夜打盹 / 姐妹默契击掌 / 家人开心旋舞 / 触角探路）
            if (!isBusyLocked() && !hasActiveEmote() && !running
                    && getDeltaMovement().horizontalDistanceSqr() < 0.002 && ambientEmoteCooldown <= 0) {
                ambientEmoteCooldown = 180 + this.random.nextInt(160);
                if (isTame()) {
                    boolean night = (sl.getOverworldClockTime() % 24000L) >= 13000L;
                    BlockPos home = getHomePos();
                    boolean nearHome = home == null || blockPosition().distSqr(home) <= 16.0 * 16.0;
                    if (night && (nearHome || isOrderedToSit()) && this.random.nextFloat() < 0.45f) {
                        playEmote(CockroachEmote.DOZE);
                    } else if (isCookie() && highFiveCooldown <= 0 && !isOrderedToSit()) {
                        UUID ownerUuid = getOwnerReference() != null ? getOwnerReference().getUUID() : null;
                        List<CockroachEntity> ribbons = sl.getEntitiesOfClass(CockroachEntity.class,
                                this.getBoundingBox().inflate(3.5),
                                e -> e.isAlive() && e != this && e.isRibbon() && e.isTame()
                                        && ownerUuid != null && e.getOwnerReference() != null
                                        && ownerUuid.equals(e.getOwnerReference().getUUID())
                                        && !e.isBusyLocked() && !e.isOrderedToSit() && !e.hasActiveEmote());
                        if (!ribbons.isEmpty()) {
                            CockroachEntity ribbon = ribbons.getFirst();
                            float yaw = this.getYRot();
                            ribbon.setYRot(yaw);
                            ribbon.setYBodyRot(yaw);
                            ribbon.setYHeadRot(yaw);
                            playEmote(CockroachEmote.HIGH_FIVE);
                            ribbon.playEmote(CockroachEmote.HIGH_FIVE);
                            highFiveCooldown = 600;
                            ribbon.highFiveCooldown = 600;
                            sl.sendParticles(ParticleTypes.HEART,
                                    (getX() + ribbon.getX()) * 0.5, getY() + 1.0, (getZ() + ribbon.getZ()) * 0.5,
                                    4, 0.2, 0.15, 0.2, 0.02);
                        }
                    } else if (isFamily() && getOwner() instanceof Player owner
                            && owner.distanceToSqr(this) <= 8.0 * 8.0 && this.random.nextFloat() < 0.20f) {
                        playEmote(CockroachEmote.DANCE);
                    } else if (isRibbon() && isFamily() && !isOrderedToSit() && !sl.isRaining()
                            && getOwner() instanceof Player owner && owner.distanceToSqr(this) <= 10.0 * 10.0
                            && this.random.nextFloat() < 0.16f) {
                        playEmote(CockroachEmote.FLIGHT_SHOW);
                        sl.sendParticles(AMBER_GLINT_DUST, getX(), getY() + getVisualHeight() * 0.7, getZ(),
                                8, 0.35, 0.25, 0.35, 0.03);
                    } else if (this.random.nextFloat() < 0.25f) {
                        playEmote(CockroachEmote.SCOUT);
                    }
                } else if (this.random.nextFloat() < 0.35f) {
                    playEmote(CockroachEmote.SCOUT);
                }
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

        // 双翼锁怀互动：喂甜食瞬间融化哄好，空手轻点/摸头分两步融化！
        if (isYandereLocking(player)) {
            if (!level().isClientSide() && level() instanceof ServerLevel sl && player instanceof ServerPlayer sp) {
                if (ChestRoachController.isSweetTreat(stack)) {
                    if (!player.getAbilities().instabuild) {
                        stack.shrink(1);
                    }
                    calmYandereLockStep(sl, sp, true);
                } else {
                    calmYandereLockStep(sl, sp, false);
                }
            }
            return InteractionResult.SUCCESS;
        }

        // 粘虫板上潜行空手温柔抱下解救（关键破冰转折点！）
        if (isTrapped() && stack.isEmpty() && (player.isShiftKeyDown() || player.isCrouching())) {
            if (!level().isClientSide()) {
                releaseFromGlueBoard();
                addTrust(35);
                addAffection(15);
                if (player instanceof ServerPlayer sp) {
                    RoachFamilyController.handleJealousyOnOtherRoach(sp, this);
                }
                if (!isBusyLocked() && getEmote() != CockroachEmote.DANCE) {
                    playEmote(CockroachEmote.BOW);
                }
                if (level() instanceof ServerLevel sl) {
                    sl.sendParticles(ParticleTypes.HEART, getX(), getY() + getVisualHeight(), getZ(),
                            5, 0.2, 0.15, 0.2, 0.02);
                    if (isCookie()) {
                        if (getSpeechText().isEmpty() || !getLastSpokenLine().equals(getSpeechText()) || getEmote() != CockroachEmote.DANCE) {
                            say(RoachDialogue.pick(this, RoachDialogue.GLUE_RESCUE_SELF_COOKIE));
                        }
                        player.sendOverlayMessage(Component.literal("§e信任 " + getTrust() + "/100"));
                        // 温柔放生妹妹同步软化附近野生绯缎！
                        List<CockroachEntity> sisters = sl.getEntitiesOfClass(CockroachEntity.class,
                                this.getBoundingBox().inflate(16.0),
                                e -> e.isAlive() && e != this && e.isRibbon() && !e.isTame());
                        for (CockroachEntity sister : sisters) {
                            sister.addTrust(25);
                            sister.addAffection(15);
                            if (!sister.isBusyLocked()) {
                                sister.playEmote(CockroachEmote.WAVE, 40);
                            }
                            sister.say(RoachDialogue.pick(sister, RoachDialogue.GLUE_RESCUE_SOFTEN_RIBBON));
                            sl.sendParticles(ParticleTypes.HEART, sister.getX(), sister.getY() + sister.getVisualHeight(), sister.getZ(),
                                    3, 0.18, 0.12, 0.18, 0.02);
                        }
                    } else {
                        say(RoachDialogue.pick(this, RoachDialogue.GLUE_RESCUE_SELF_RIBBON));
                        player.sendOverlayMessage(Component.literal("§d信任 " + getTrust() + "/100"));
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
                if (isTame() && getJealousy() > 0) {
                    addJealousy(-25);
                }
                if (player instanceof ServerPlayer sp) {
                    RoachFamilyController.handleJealousyOnOtherRoach(sp, this);
                }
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
                    playEmote(CockroachEmote.HOP);
                    say(RoachDialogue.pick(this, RoachDialogue.TAME_SUCCESS_COOKIE, RoachDialogue.TAME_SUCCESS_RIBBON));
                    player.sendOverlayMessage(Component.literal(
                            isRibbon() ? "§d绯缎已被驯服" : "§e曲奇已被驯服"));
                } else if (!isTame()) {
                    playEmote(CockroachEmote.EAT);
                    say(RoachDialogue.pick(this, RoachDialogue.WILD_FEED_COOKIE, RoachDialogue.WILD_FEED_RIBBON));
                    player.sendOverlayMessage(Component.literal("§e信任 " + getTrust() + "/100"));
                } else if (isFamily()) {
                    if (getEmote() != CockroachEmote.DANCE) {
                        playEmote(CockroachEmote.EAT);
                        say(RoachDialogue.pick(this, RoachDialogue.FAMILY_FEED_COOKIE, RoachDialogue.FAMILY_FEED_RIBBON));
                    }
                    player.sendOverlayMessage(Component.literal("§d羁绊 " + getAffection()));
                } else {
                    if (getEmote() != CockroachEmote.DANCE) {
                        playEmote(CockroachEmote.EAT);
                        say(RoachDialogue.pick(this, RoachDialogue.TAMED_FEED_COOKIE, RoachDialogue.TAMED_FEED_RIBBON));
                    }
                    player.sendOverlayMessage(Component.literal("§d羁绊 " + getAffection() + "/100"));
                }
            }
            return InteractionResult.SUCCESS;
        }

        // 送花双向奔赴：任意花朵都能让驯服姐妹害羞爆棚并大幅涨羁绊！
        if (isTame() && isOwnedBy(player) && stack.is(ItemTags.FLOWERS)
                && !isTrapped() && !isSquashed() && !isStunnedOrDead()) {
            if (!level().isClientSide()) {
                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                }
                addAffection(15);
                if (getJealousy() > 0) {
                    addJealousy(-25);
                }
                this.heal(4.0f);
                playEmote(isFamily() ? CockroachEmote.DANCE : CockroachEmote.BOW);
                setExpressionOverride(CockroachExpression.BLUSH, 60);
                if (level() instanceof ServerLevel sl) {
                    sl.sendParticles(ParticleTypes.HEART, getX(), getY() + getVisualHeight(), getZ(),
                            6, 0.25, 0.18, 0.25, 0.02);
                    sl.sendParticles(ParticleTypes.CHERRY_LEAVES, getX(), getY() + getVisualHeight() * 0.85, getZ(),
                            8, 0.32, 0.22, 0.32, 0.02);
                    sl.playSound(null, blockPosition(), SoundEvents.CAT_PURR_BABY.value(), SoundSource.NEUTRAL, 0.4f, 1.5f);
                }
                say(RoachDialogue.pick(this, RoachDialogue.GIFT_FLOWER_COOKIE, RoachDialogue.GIFT_FLOWER_RIBBON));
                playCue(isRibbon() ? JRSounds.ROACH_RIBBON_SHY : JRSounds.ROACH_COOKIE_GIGGLE, 36);
                player.sendOverlayMessage(Component.literal(
                        isRibbon() ? "§d绯缎害羞地收下了你的花（羁绊 +15）" : "§e曲奇开心地把花别在触角旁（羁绊 +15）"));
            }
            return InteractionResult.SUCCESS;
        }

        // 曲奇反向膝枕：羊毛/地毯（不消耗）让曲奇枕到主人腿上！
        if (isCookie() && isTame() && isOwnedBy(player)
                && !isTrapped() && !isSquashed() && !isStunnedOrDead()
                && !isVehicle() && !player.isPassenger()
                && (stack.is(ItemTags.WOOL) || stack.is(ItemTags.WOOL_CARPETS))) {
            if (!level().isClientSide()) {
                startOwnerLapPillow(player);
            }
            return InteractionResult.SUCCESS;
        }

        // 绯缎膝枕 & 抱飞交互：羊毛/地毯（不消耗）触发膝枕；羽毛/琥珀甲片或空中非潜行空手右键触发抱飞
        if (isRibbon() && isTame() && isOwnedBy(player)
                && !isTrapped() && !isSquashed() && !isStunnedOrDead()
                && !isVehicle() && !player.isPassenger()) {
            if (stack.is(ItemTags.WOOL) || stack.is(ItemTags.WOOL_CARPETS)) {
                if (!level().isClientSide()) {
                    startLapPillow(player);
                }
                return InteractionResult.SUCCESS;
            }
            boolean holdCarryItem = stack.is(Items.FEATHER)
                    || stack.is(JRItems.Companion.getAMBER_CHITIN_PLATE());
            boolean airborneEmptyHand = stack.isEmpty() && !player.isShiftKeyDown() && !player.isCrouching()
                    && (!player.onGround() || isFlying());
            if (holdCarryItem || airborneEmptyHand) {
                if (!level().isClientSide()) {
                    startCarryFlight(player, false);
                }
                return InteractionResult.SUCCESS;
            }
        }

        if (isTame() && isOwnedBy(player) && stack.isEmpty()) {
            if (!level().isClientSide()) {
                if (player.isShiftKeyDown() || player.isCrouching()) {
                    // 绝境救援后怕安抚优先（避免靠箱子落地时反而被塞进箱子！）
                    if (isRescueAftermath()) {
                        entityData.set(DATA_RESCUE_AFTERMATH_TICKS, 0);
                        playEmote(CockroachEmote.PET_NUZZLE, 80);
                        this.heal(4.0f);
                        if (getJealousy() > 0) {
                            addJealousy(-30);
                        }
                        addAffection(12);
                        if (level() instanceof ServerLevel sl) {
                            sl.sendParticles(ParticleTypes.HEART, getX(), getY() + getVisualHeight(), getZ(),
                                    10, 0.28, 0.22, 0.28, 0.03);
                            for (int i = 0; i < 12; i++) {
                                double ang = (Math.PI * 2.0 * i) / 12.0;
                                double px = getX() + Math.cos(ang) * 0.9;
                                double pz = getZ() + Math.sin(ang) * 0.9;
                                sl.sendParticles(AMBER_GLINT_DUST, px, getY() + 0.65, pz, 1, 0.03, 0.05, 0.03, 0.01);
                                sl.sendParticles(ParticleTypes.END_ROD, px, getY() + 0.72, pz, 1, 0.02, 0.04, 0.02, 0.01);
                            }
                            sl.playSound(null, blockPosition(), SoundEvents.CAT_PURR_BABY.value(), SoundSource.NEUTRAL, 0.45f, 1.45f);
                            sl.playSound(null, blockPosition(), JRSounds.ASCARIS_HEARTBEAT, SoundSource.NEUTRAL, 0.32f, 0.85f);
                        }
                        say(RoachDialogue.pick(this, RoachDialogue.RESCUE_COMFORT_RIBBON), 95);
                        player.sendOverlayMessage(Component.literal("§d绯缎安心地蹭了蹭你的掌心 ♡"));
                        return InteractionResult.SUCCESS;
                    }
                    // 坐姿害羞摸头二连：第 1 次蹲摸脸红蹭手，第 2 次进入膝枕（绯缎接住你 / 曲奇枕上你）！
                    if (isOrderedToSit() && getEmote() == CockroachEmote.PET_NUZZLE
                            && !isVehicle() && !player.isPassenger()) {
                        if (isRibbon()) {
                            startLapPillow(player);
                        } else {
                            startOwnerLapPillow(player);
                        }
                        return InteractionResult.SUCCESS;
                    }
                    // 潜行空手永远优先温柔摸头贴贴（不再被附近箱子抢占；要邀她进箱猫窝请潜行空手右键空箱子）
                    if (player instanceof ServerPlayer sp) {
                        RoachFamilyController.handleJealousyOnOtherRoach(sp, this);
                    }
                    stopFlying();
                    this.getNavigation().stop();
                    this.getLookControl().setLookAt(player, 30.0f, 30.0f);
                    playEmote(CockroachEmote.PET_NUZZLE);
                    this.heal(2.0f);
                    boolean wasJealous = isJealous();
                    if (wasJealous) {
                        addJealousy(-35);
                    } else if (getJealousy() > 0) {
                        addJealousy(-20);
                    }
                    if (petCooldown <= 0) {
                        petCooldown = 100;
                        addAffection(wasJealous ? 8 : 5);
                    }
                    if (level() instanceof ServerLevel sl) {
                        sl.sendParticles(ParticleTypes.HEART, getX(), getY() + getVisualHeight(), getZ(),
                                5, 0.22, 0.16, 0.22, 0.02);
                        sl.playSound(null, blockPosition(), SoundEvents.CAT_PURR_BABY.value(), SoundSource.NEUTRAL, 0.35f, 1.45f);
                    }
                    if (wasJealous) {
                        say(RoachDialogue.pick(this, RoachDialogue.PET_SOOTHE_JEALOUS_COOKIE, RoachDialogue.PET_SOOTHE_JEALOUS_RIBBON));
                        playCue(isRibbon() ? JRSounds.ROACH_RIBBON_SHY : JRSounds.ROACH_COOKIE_GIGGLE, 36);
                        player.sendOverlayMessage(Component.literal(
                                isRibbon() ? "§d绯缎的醋意消散了" : "§e曲奇的醋意消散了"));
                    } else if (getEmote() != CockroachEmote.DANCE) {
                        if (isFamily()) {
                            say(RoachDialogue.pick(this, RoachDialogue.PET_FAMILY_COOKIE, RoachDialogue.PET_FAMILY_RIBBON));
                        } else {
                            say(RoachDialogue.pick(this, RoachDialogue.PET_NORMAL_COOKIE, RoachDialogue.PET_NORMAL_RIBBON));
                        }
                        playCue(isRibbon() ? JRSounds.ROACH_RIBBON_SHY : JRSounds.ROACH_COOKIE_GIGGLE, 36);
                        if (isOrderedToSit()) {
                            player.sendOverlayMessage(Component.literal(
                                    isRibbon()
                                            ? "§d绯缎耳根泛红地蹭了蹭你 §7（似乎还想再被摸一次头……）"
                                            : "§e曲奇开心地蹭着你的手心 §7（再摸一次，她会枕到你腿上哦）"));
                        }
                    }
                    return InteractionResult.SUCCESS;
                }
                stopFlying();
                clearEmote();
                boolean nextSit = !isOrderedToSit();
                setOrderedToSit(nextSit);
                this.getNavigation().stop();
                say(nextSit
                        ? RoachDialogue.pick(this, RoachDialogue.SIT_DOWN_COOKIE, RoachDialogue.SIT_DOWN_RIBBON)
                        : RoachDialogue.pick(this, RoachDialogue.FOLLOW_UP_COOKIE, RoachDialogue.FOLLOW_UP_RIBBON));
                if (nextSit) {
                    playCue(isRibbon() ? JRSounds.ROACH_RIBBON_HMPH : JRSounds.ROACH_COOKIE_HMPH, 36);
                }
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

    public String resolveActiveAnimationKey(boolean moving) {
        if (isInChest() || isStunnedOrDead() || isSquashed() || isRestingOnOwnerLap()) {
            return "idle";
        }
        if (isTrapped()) {
            return "trapped_struggle";
        }
        if (isCuddlingBed()) {
            return isBedYandereStaring() ? "yandere_stare" : "cuddle_sleep";
        }
        if (getYanderePounceTicks() > 0) {
            return "yandere_pounce";
        }
        if (isYandereLocking() || getYanderePincerTicks() > 0) {
            return "yandere_lock_idle";
        }
        if (getYandereMeltTicks() > 0) {
            return "yandere_melt";
        }
        if (isBehindStaring()) {
            return "yandere_stare";
        }
        int skyStage = getYandereSkyDropStage();
        if (skyStage == SKY_DROP_ASCENDING) {
            return "carry_fly";
        }
        if (skyStage == SKY_DROP_DROPPED || skyStage == SKY_DROP_DIVING_CATCH) {
            return "fly";
        }
        if (isLapPillowActive()) {
            return "lap_pillow";
        }
        if (isCarryingPlayer()) {
            return "carry_fly";
        }
        if (isRescueSprinting()) {
            return "fly";
        }
        if (isFlying()) {
            return "fly";
        }
        if (isRescueAftermath()) {
            return "sit";
        }
        if (isGliding() || isFlutting()) {
            return "glide";
        }
        if (getPoseState() == CockroachPoseState.CHEST_POP) {
            return "startle";
        }
        if (isOrderedToSit()) {
            if (hasActiveEmote()) {
                CockroachEmote emote = getEmote();
                if (emote == CockroachEmote.EAT || emote == CockroachEmote.PET_NUZZLE
                        || emote == CockroachEmote.GIVE_CARE || emote == CockroachEmote.WAVE
                        || emote == CockroachEmote.BOW || emote == CockroachEmote.DOZE
                        || emote == CockroachEmote.HOP || emote == CockroachEmote.WING_FLUTTER) {
                    return emote.animKey();
                }
            }
            return "sit";
        }
        if (hasActiveEmote()) {
            CockroachEmote emote = getEmote();
            boolean passive = emote == CockroachEmote.DOZE || emote == CockroachEmote.SCOUT;
            if (!passive || (!moving && !isRunning() && !isFleeing())) {
                return emote.animKey();
            }
        }
        if (moving || isRunning() || isFleeing()) {
            return (isRunning() || isFleeing()) ? "run" : "walk";
        }
        if (isJealous() && getJealousy() >= 55 && !isOrderedToSit()) {
            return "yandere_stare";
        }
        return "idle";
    }

    public String resolveActiveAnimationName(boolean moving) {
        String prefix = isRibbon() ? "animation.roach_ribbon." : "animation.roach_cookie.";
        return prefix + resolveActiveAnimationKey(moving);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>("main", 4, state -> {
            String key = resolveActiveAnimationKey(state.isMoving());
            Map<String, RawAnimation> anims = isRibbon() ? RIBBON_ANIMS : COOKIE_ANIMS;
            return state.setAndContinue(anims.getOrDefault(key, anims.get("idle")));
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
        out.putInt("RoachJealousy", getJealousy());
        BlockPos hp = getHomePos();
        if (hp != null) {
            out.putInt("RoachHomeX", hp.getX());
            out.putInt("RoachHomeY", hp.getY());
            out.putInt("RoachHomeZ", hp.getZ());
        }
        if (claimedChestPos != null) {
            out.putInt("RoachClaimedChestX", claimedChestPos.getX());
            out.putInt("RoachClaimedChestY", claimedChestPos.getY());
            out.putInt("RoachClaimedChestZ", claimedChestPos.getZ());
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
        setVisualScale(in.getFloatOr("RoachScale", isRibbon() ? RIBBON_DEFAULT_SCALE : COOKIE_DEFAULT_SCALE));
        setPesticideResistance(in.getIntOr("RoachPesticideRes", 0));
        setAffection(in.getIntOr("RoachAffection", 0));
        setJealousy(in.getIntOr("RoachJealousy", 0));
        if (in.contains("RoachHomeX")) {
            setHomePos(new BlockPos(
                    in.getIntOr("RoachHomeX", blockPosition().getX()),
                    in.getIntOr("RoachHomeY", blockPosition().getY()),
                    in.getIntOr("RoachHomeZ", blockPosition().getZ())
            ));
        }
        if (in.contains("RoachClaimedChestX")) {
            setClaimedChestPos(new BlockPos(
                    in.getIntOr("RoachClaimedChestX", blockPosition().getX()),
                    in.getIntOr("RoachClaimedChestY", blockPosition().getY()),
                    in.getIntOr("RoachClaimedChestZ", blockPosition().getZ())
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
                        if (ChestRoachController.isChestClaimedByTamed(roach.level(), p)) continue;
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
