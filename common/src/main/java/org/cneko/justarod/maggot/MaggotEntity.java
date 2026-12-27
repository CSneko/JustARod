package org.cneko.justarod.maggot;

import com.geckolib.animatable.GeoEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.animation.object.PlayState;
import com.geckolib.util.GeckoLibUtil;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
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
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.Containers;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.feline.Cat;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CakeBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.cneko.justarod.api.VisualSized;
import org.cneko.justarod.ascaris.AscarisEntity;
import org.cneko.justarod.ascaris.AscarisPoseState;
import org.cneko.justarod.disassembly.BodyPart;
import org.cneko.justarod.disassembly.DetachedPartEntity;
import org.cneko.justarod.disassembly.DisassemblyState;
import org.cneko.justarod.item.JRItems;
import org.cneko.justarod.packet.MaggotVisualEventPayload;
import org.cneko.justarod.sound.JRSounds;
import org.cneko.justarod.sound.JRSounds.MaggotVoice;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 蛆娘双形态实体（{@code maggot} 人工粉白培育版 × {@code maggot_wild} 野外流浪野生版）。
 *
 * <p>核心特色：
 * <ul>
 *   <li>人工粉白蛆娘：天生温顺粘人、无菌医用清创（舔掉中毒/凋零/饥饿并回血）、自动消化背包腐肉垃圾产出营养凝胶与蛆娘丝；</li>
 *   <li>野生灰白蛆娘：初始警惕怕生（跑近会抱头打滚逃跑，需潜行喂食或丢食破冰）、免疫中毒与凋零、血厚能抗、自带 3 只盘旋护卫飞虫骚扰敌人、会主动刨土拾荒报恩；</li>
 *   <li>全身 4 槽位活体贴贴挂件（头顶 / 背后 / 左大腿 / 右大腿 + 潜行静坐自动膝枕 {@code cling_lap}），且头顶挂件支持联动身体拆卸「无头替身」彩蛋；</li>
 *   <li>大尾巴果冻弹簧物理 + 吃饱变胖缩放 + 笨蛋绊倒保龄球打滚（可滚飞僵尸）+ 肉垫防摔 + 洗香香互动 + 人工/野生交友与蛔虫娘双虫吃醋联动。</li>
 * </ul>
 */
public class MaggotEntity extends TamableAnimal implements GeoEntity, VisualSized {

    public static final int VARIANT_ARTIFICIAL = 0;
    public static final int VARIANT_WILD = 1;

    public static final int CLING_NONE = 0;
    public static final int CLING_HEAD = 1;
    public static final int CLING_BACK = 2;
    public static final int CLING_LEFT_THIGH = 3;
    public static final int CLING_RIGHT_THIGH = 4;
    public static final int CLING_LAP = 5;
    public static final int CLING_WOUND = 6;

    public static final int FEED_NONE = 0;
    public static final int FEED_CAKE = 1;
    public static final int FEED_WOUND = 2;
    public static final int FEED_PART = 3;

    public static final int FLAVOR_NONE = 0;
    public static final int FLAVOR_GLOW = 1;
    public static final int FLAVOR_HONEY = 2;
    public static final int FLAVOR_CHORUS = 3;

    public static final int MOOD_NORMAL = 0;
    public static final int MOOD_FEAST = 1;
    public static final int MOOD_CREEPY_STARE = 2;
    public static final int MOOD_PUPATING = 3;
    public static final int MOOD_WING_FAIL = 4;
    public static final int MOOD_BURROW = 5;
    public static final int MOOD_SQUASHED = 6;
    public static final int MOOD_LIQUEFYING = 7;
    public static final int MOOD_COOKING_STRUGGLE = 8;
    public static final int MOOD_COOKING_ONSEN = 9;

    public static final int COOK_MODE_NONE = 0;
    public static final int COOK_MODE_SIMMER = 1;
    public static final int COOK_MODE_SKILLET = 2;
    public static final int COOK_MODE_CUTTING_BOARD = 3;
    public static final int COOK_MODE_ONSEN = 4;

    public static final int STOMACH_EMPTY = 0;
    public static final int STOMACH_FLESH_RED = 1;
    public static final int STOMACH_ROT_GREEN = 2;
    public static final int STOMACH_SWEET_PINK = 3;
    public static final int STOMACH_EGG_PULSE = 4;

    private static final float BASE_HEIGHT = 1.09f;
    private static final EntityDimensions STAND_DIMS = EntityDimensions.scalable(0.56f, 1.09f).withEyeHeight(0.84f);
    private static final EntityDimensions LOW_DIMS = EntityDimensions.scalable(0.58f, 0.56f).withEyeHeight(0.38f);

    private static final DustParticleOptions PINK_DUST = new DustParticleOptions(0xFFA8CC, 0.9f);
    private static final DustParticleOptions CREAM_DUST = new DustParticleOptions(0xFFF3E8, 0.8f);
    private static final DustParticleOptions MUD_DUST = new DustParticleOptions(0x8C7458, 0.85f);
    private static final DustParticleOptions GLOW_DUST = new DustParticleOptions(0xFFEE7E, 0.9f);
    private static final DustParticleOptions HONEY_DUST = new DustParticleOptions(0xFFBC52, 0.85f);
    private static final DustParticleOptions FLY_SWARM_DUST = new DustParticleOptions(0x3D4A2A, 0.75f);
    private static final DustParticleOptions FLESH_GREEN_DUST = new DustParticleOptions(0x557C36, 1.0f);
    private static final DustParticleOptions FLESH_RED_DUST = new DustParticleOptions(0x8C1E22, 0.95f);
    private static final DustParticleOptions WARM_STEAM_DUST = new DustParticleOptions(0xFFD6B8, 0.85f);

    private static final int DANCE_TICKS = 8 * 20;
    private static final RawAnimation DANCE = RawAnimation.begin().thenPlayAndHold("animation.maggot.dance");

    // ===== GeckoLib 5.5 人工版动画缓存 =====
    private static final RawAnimation ART_REST = RawAnimation.begin().thenLoop("animation.maggot.rest");
    private static final RawAnimation ART_IDLE = RawAnimation.begin().thenLoop("animation.maggot.idle");
    private static final RawAnimation ART_BLINK = RawAnimation.begin().thenLoop("animation.maggot.blink");
    private static final RawAnimation ART_HAPPY = RawAnimation.begin().thenLoop("animation.maggot.happy");
    private static final RawAnimation ART_WALK = RawAnimation.begin().thenLoop("animation.maggot.walk");
    private static final RawAnimation ART_CRAWL = RawAnimation.begin().thenLoop("animation.maggot.crawl");
    private static final RawAnimation ART_RUN = RawAnimation.begin().thenLoop("animation.maggot.run");
    private static final RawAnimation ART_ROLL = RawAnimation.begin().thenLoop("animation.maggot.roll");
    private static final RawAnimation ART_FALL = RawAnimation.begin().thenPlayAndHold("animation.maggot.fall");
    private static final RawAnimation ART_GET_UP = RawAnimation.begin().thenPlay("animation.maggot.get_up");
    private static final RawAnimation ART_JUMP = RawAnimation.begin().thenLoop("animation.maggot.jump");
    private static final RawAnimation ART_SIT = RawAnimation.begin().thenLoop("animation.maggot.sit");
    private static final RawAnimation ART_CLING_HEAD = RawAnimation.begin().thenLoop("animation.maggot.cling_head");
    private static final RawAnimation ART_CLING_BACK = RawAnimation.begin().thenLoop("animation.maggot.cling_back");
    private static final RawAnimation ART_CLING_LAP = RawAnimation.begin().thenLoop("animation.maggot.cling_lap");
    private static final RawAnimation ART_CLING_THIGH = RawAnimation.begin().thenLoop("animation.maggot.cling_thigh");

    // ===== GeckoLib 5.5 野生版动画缓存 =====
    private static final RawAnimation WILD_REST = RawAnimation.begin().thenLoop("animation.maggot_wild.rest");
    private static final RawAnimation WILD_IDLE = RawAnimation.begin().thenLoop("animation.maggot_wild.idle");
    private static final RawAnimation WILD_BLINK = RawAnimation.begin().thenLoop("animation.maggot_wild.blink");
    private static final RawAnimation WILD_HAPPY = RawAnimation.begin().thenLoop("animation.maggot_wild.happy");
    private static final RawAnimation WILD_WALK = RawAnimation.begin().thenLoop("animation.maggot_wild.walk");
    private static final RawAnimation WILD_CRAWL = RawAnimation.begin().thenLoop("animation.maggot_wild.crawl");
    private static final RawAnimation WILD_RUN = RawAnimation.begin().thenLoop("animation.maggot_wild.run");
    private static final RawAnimation WILD_ROLL = RawAnimation.begin().thenLoop("animation.maggot_wild.roll");
    private static final RawAnimation WILD_FALL = RawAnimation.begin().thenPlayAndHold("animation.maggot_wild.fall");
    private static final RawAnimation WILD_GET_UP = RawAnimation.begin().thenPlay("animation.maggot_wild.get_up");
    private static final RawAnimation WILD_JUMP = RawAnimation.begin().thenLoop("animation.maggot_wild.jump");
    private static final RawAnimation WILD_SIT = RawAnimation.begin().thenLoop("animation.maggot_wild.sit");
    private static final RawAnimation WILD_CLING_HEAD = RawAnimation.begin().thenLoop("animation.maggot_wild.cling_head");
    private static final RawAnimation WILD_CLING_BACK = RawAnimation.begin().thenLoop("animation.maggot_wild.cling_back");
    private static final RawAnimation WILD_CLING_LAP = RawAnimation.begin().thenLoop("animation.maggot_wild.cling_lap");
    private static final RawAnimation WILD_CLING_THIGH = RawAnimation.begin().thenLoop("animation.maggot_wild.cling_thigh");

    // ===== 同步数据 =====
    private static final EntityDataAccessor<Integer> DATA_VARIANT =
            SynchedEntityData.defineId(MaggotEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_POSE_STATE =
            SynchedEntityData.defineId(MaggotEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_HUNGER =
            SynchedEntityData.defineId(MaggotEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_TRUST =
            SynchedEntityData.defineId(MaggotEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_CLEANLINESS =
            SynchedEntityData.defineId(MaggotEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_FLAVOR =
            SynchedEntityData.defineId(MaggotEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_CLING_HOST_ID =
            SynchedEntityData.defineId(MaggotEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_CLING_SLOT =
            SynchedEntityData.defineId(MaggotEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_VISUAL_SCALE =
            SynchedEntityData.defineId(MaggotEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_MOOD =
            SynchedEntityData.defineId(MaggotEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_HYPER_BLOAT =
            SynchedEntityData.defineId(MaggotEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_STOMACH_CONTENT =
            SynchedEntityData.defineId(MaggotEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_LIQUEFY_PROGRESS =
            SynchedEntityData.defineId(MaggotEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_FEEDING_SURFACE =
            SynchedEntityData.defineId(MaggotEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_BACKPACK_USED =
            SynchedEntityData.defineId(MaggotEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_COOK_MODE =
            SynchedEntityData.defineId(MaggotEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_COOK_PROGRESS =
            SynchedEntityData.defineId(MaggotEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_REACTOR_DUTY =
            SynchedEntityData.defineId(MaggotEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Long> DATA_DANCE_START =
            SynchedEntityData.defineId(MaggotEntity.class, EntityDataSerializers.LONG);

    private final AnimatableInstanceCache animCache = GeckoLibUtil.createInstanceCache(this);
    private final MaggotBackpackContainer backpack = new MaggotBackpackContainer(this);

    // ===== 不可达目标临时黑名单（避免反复贴墙/冲向够不到的物品、箱子、蛋糕或怪物导致卡死） =====
    private final Map<BlockPos, Integer> unreachableBlocks = new HashMap<>();
    private final Map<UUID, Integer> unreachableEntities = new HashMap<>();

    private int transientTimer = 0;
    private long nextVoiceTime;
    private long nextCuriousVoiceTime;
    private boolean manualPoseHold = false;
    private int moodTimer = 0;
    private boolean manualMoodHold = false;
    private int pupateTicks = 0;
    private int liquefyTicks = 0;
    private int autoPupateCooldown = 1200;
    private int stomachContentTicks = 0;
    private int woundDebrideTicks = 0;
    private int woundDebrideTargetId = -1;
    private boolean woundDebrideNonSterile = false;
    private int reactorDutyTicks = 0;
    private boolean woundDetachesAfter = false;
    private boolean perchedOnCake = false;
    @Nullable
    private BlockPos vigilDeathPos = null;
    private int vigilTicks = 0;
    private int partLickTicks = 0;
    private int headlessVisionSyncTicker = 0;
    private boolean sentHeadlessVision = false;
    private int bedStareCooldown = 0;
    private int partGuardCooldown = 0;
    private int partBribeSuppressTicks = 0;
    private boolean nextJealousyBite = false;
    private int zombieBiteTicker = 0;
    private int packAttackTargetId = -1;
    private int packAttackTicks = 0;
    private int spiracleWarnCooldown = 0;
    private int maggotMassNotifyCooldown = 0;
    private int skeletonChipCooldown = 0;
    private int squashedTicks = 0;
    private int villagerFleeCooldown = 0;
    private int stinkCloudCooldown = 0;
    private int bowlGagCooldown = 0;
    private int huddleCooldown = 160;
    private int burrowCooldown = 180;
    private int hyperBloatTicks = 0;
    private float hyperBloatBlend = 0.0f;
    private int regurgitateCooldown = 0;
    private int tasteOwnerCooldown = 0;
    private int eggLayCooldown = 0;
    private int ownerIdleTicks = 0;
    private int delayedHealOwnerTicks = 0;
    private int hungerTickCounter = 0;
    private int digestionPoints = 0;
    private int flavorTicks = 0;
    private int rollTicks = 0;
    private Vec3 rollVelocity = Vec3.ZERO;
    private int stumbleStage = 0; // 0 none, 1 fall -> roll, 2 get_up
    private int medicalCooldown = 0;
    private int radarCooldown = 0;
    private int garbageDigestCooldown = 0;
    private int flySwarmCooldown = 0;
    private int scavengeCooldown = 260;
    private int socialCooldown = 200;
    private int jealousyTriggerCooldown = 140;
    private int startledCooldown = 0;
    private int ownerStillSneakTicks = 0;
    private int savedThighSlotBeforeLap = CLING_LEFT_THIGH;
    private int headlessMessageCooldown = 0;
    private int dirtyTickCounter = 0;
    private int airTicks = 0;
    private int backpackFullNoticeCooldown = 0;
    private int stepJumpCooldown = 0;
    private int vigilRepathCooldown = 0;
    private int vigilStuckTicks = 0;
    private Vec3 vigilLastPos = Vec3.ZERO;
    private int bedStareRepathCooldown = 0;

    // ===== 活体烹煮 / 锅内挣扎状态 =====
    @Nullable
    private BlockPos cookingPotPos = null;
    @Nullable
    private UUID cookingChefUuid = null;
    private int cookingTicks = 0;
    private int cookingDuration = 220;
    private int cookingEscapeCooldown = 0;
    private boolean cookingEscapeChecked = false;
    private final List<String> cookingSeasonings = new ArrayList<>();

    // ===== 尾部果冻阻尼弹簧（双端同步计算） =====
    private boolean springInit = false;
    private double lastSpringX = 0.0;
    private double lastSpringY = 0.0;
    private double lastSpringZ = 0.0;
    private float lastSpringYaw = 0f;
    private double lastSpringVelY = 0.0;
    private boolean wasSpringOnGround = true;

    private float tailPosY = 0f;
    private float prevTailPosY = 0f;
    private float tailVelY = 0f;
    private float tailPosX = 0f;
    private float prevTailPosX = 0f;
    private float tailVelX = 0f;

    public MaggotEntity(EntityType<? extends TamableAnimal> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createMaggotAttributes() {
        return Animal.createAnimalAttributes()
                .add(Attributes.MAX_HEALTH, 24.0)
                .add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.ATTACK_DAMAGE, 2.5)
                .add(Attributes.FOLLOW_RANGE, 20.0)
                .add(Attributes.STEP_HEIGHT, 1.05)
                .add(Attributes.SCALE, 1.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_VARIANT, VARIANT_ARTIFICIAL);
        builder.define(DATA_POSE_STATE, MaggotPoseState.NORMAL.id());
        builder.define(DATA_HUNGER, 70);
        builder.define(DATA_TRUST, 35);
        builder.define(DATA_CLEANLINESS, 100);
        builder.define(DATA_FLAVOR, FLAVOR_NONE);
        builder.define(DATA_CLING_HOST_ID, -1);
        builder.define(DATA_CLING_SLOT, CLING_NONE);
        builder.define(DATA_VISUAL_SCALE, 1.0f);
        builder.define(DATA_MOOD, MOOD_NORMAL);
        builder.define(DATA_HYPER_BLOAT, false);
        builder.define(DATA_STOMACH_CONTENT, STOMACH_EMPTY);
        builder.define(DATA_LIQUEFY_PROGRESS, 0);
        builder.define(DATA_FEEDING_SURFACE, FEED_NONE);
        builder.define(DATA_BACKPACK_USED, 0);
        builder.define(DATA_COOK_MODE, COOK_MODE_NONE);
        builder.define(DATA_COOK_PROGRESS, 0);
        builder.define(DATA_REACTOR_DUTY, false);
        builder.define(DATA_DANCE_START, -1L);
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty,
                                        EntitySpawnReason reason, @Nullable SpawnGroupData spawnData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, spawnData);
        // 自然刷怪默认是野生灰白蛆娘
        if (reason == EntitySpawnReason.NATURAL || reason == EntitySpawnReason.CHUNK_GENERATION) {
            configureAsWild();
        }
        return data;
    }

    /** 初始化为人工粉白培育形态（干净、温顺、高亲密度） */
    public void configureAsArtificial() {
        setVariant(VARIANT_ARTIFICIAL);
        setCleanliness(100);
        setTrust(Math.max(getTrust(), 60));
        setHunger(Math.max(getHunger(), 75));
        applyVariantAttributes();
        this.setHealth(this.getMaxHealth());
    }

    /** 初始化为野外流浪形态（沾泥、3只盘旋飞虫、初始警惕、血厚抗毒） */
    public void configureAsWild() {
        setVariant(VARIANT_WILD);
        setCleanliness(15);
        if (!isTame()) {
            setTrust(0);
        }
        setHunger(45);
        applyVariantAttributes();
        this.setHealth(this.getMaxHealth());
    }

    private void applyVariantAttributes() {
        AttributeInstance maxHp = this.getAttribute(Attributes.MAX_HEALTH);
        if (maxHp != null) {
            double targetHp = isWild() ? 34.0 : 24.0;
            if (Math.abs(maxHp.getBaseValue() - targetHp) > 0.1) {
                maxHp.setBaseValue(targetHp);
                if (this.getHealth() > targetHp) {
                    this.setHealth((float) targetHp);
                }
            }
        }
        AttributeInstance speed = this.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.setBaseValue(isWild() ? 0.27 : 0.24);
        }
        AttributeInstance step = this.getAttribute(Attributes.STEP_HEIGHT);
        if (step != null && step.getBaseValue() < 1.05) {
            step.setBaseValue(1.05);
        }
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new WildShyFleeGoal(this));
        this.goalSelector.addGoal(2, new SwarmFeastAttackGoal(this));
        this.goalSelector.addGoal(3, new EatDroppedFoodGoal(this));
        this.goalSelector.addGoal(3, new TemptGoal(this, 1.05, MaggotEntity::isLikedTreat, false) {
            @Override
            public boolean canUse() {
                if (MaggotEntity.this.isMovementLocked() || MaggotEntity.this.isClinging()
                        || MaggotEntity.this.isOnReactorDuty()) return false;
                if (!super.canUse() || this.player == null) return false;
                if (MaggotEntity.this.isWild() && !MaggotEntity.this.isTame() && MaggotEntity.this.getTrust() < 30) {
                    // 未破冰的野生蛆娘只接受潜行靠近投喂
                    if (!this.player.isCrouching() && !this.player.isShiftKeyDown()) return false;
                }
                if (MaggotEntity.this.isEntityUnreachable(this.player)) return false;
                return MaggotEntity.this.isEntityDirectlyReachable(this.player, 2.6, 1.8)
                        || MaggotEntity.this.createReachablePathToEntity(this.player, 2.6, 1.8) != null;
            }

            @Override
            public boolean canContinueToUse() {
                if (MaggotEntity.this.isMovementLocked() || MaggotEntity.this.isClinging()
                        || MaggotEntity.this.isOnReactorDuty()) return false;
                if (this.player == null || MaggotEntity.this.isEntityUnreachable(this.player)) return false;
                if (Math.abs(this.player.getY() - MaggotEntity.this.getY()) > 2.5
                        && !MaggotEntity.this.hasDirectSightTo(this.player.getEyePosition())) {
                    return false;
                }
                return super.canContinueToUse();
            }
        });
        this.goalSelector.addGoal(4, new FollowOwnerGoal(this, 1.12, 6.5f, 2.0f) {
            @Override
            public boolean canUse() {
                return !MaggotEntity.this.isClinging()
                        && !MaggotEntity.this.isMovementLocked()
                        && !MaggotEntity.this.isOrderedToSit()
                        && !MaggotEntity.this.isOnReactorDuty()
                        && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return !MaggotEntity.this.isClinging()
                        && !MaggotEntity.this.isMovementLocked()
                        && !MaggotEntity.this.isOrderedToSit()
                        && !MaggotEntity.this.isOnReactorDuty()
                        && super.canContinueToUse();
            }
        });
        this.goalSelector.addGoal(5, new DetachedPartSnuggleGoal(this));
        this.goalSelector.addGoal(6, new CakeFeastGoal(this));
        this.goalSelector.addGoal(6, new BurrowContainerGoal(this));
        this.goalSelector.addGoal(7, new ClusterHuddleGoal(this));
        this.goalSelector.addGoal(8, new WaterAvoidingRandomStrollGoal(this, 0.75) {
            @Override
            public boolean canUse() {
                if (MaggotEntity.this.isClinging()
                        || MaggotEntity.this.isMovementLocked()
                        || MaggotEntity.this.isOrderedToSit()) return false;
                // 反应堆值班期间大幅降频：每 ~4.5 秒偶尔小步扭动，极大节省群体 A* 寻路 TPS
                if (MaggotEntity.this.isOnReactorDuty()
                        && ((MaggotEntity.this.tickCount + MaggotEntity.this.getId()) % 90 != 0)) {
                    return false;
                }
                return super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return !MaggotEntity.this.isClinging()
                        && !MaggotEntity.this.isMovementLocked()
                        && !MaggotEntity.this.isOrderedToSit()
                        && super.canContinueToUse();
            }
        });
        this.goalSelector.addGoal(9, new LookAtPlayerGoal(this, Player.class, 8.0f) {
            @Override
            public boolean canUse() {
                if (MaggotEntity.this.isClinging() || MaggotEntity.this.isMovementLocked()) return false;
                if (MaggotEntity.this.isOnReactorDuty()
                        && ((MaggotEntity.this.tickCount + MaggotEntity.this.getId()) % 25 != 0)) {
                    return false;
                }
                return super.canUse();
            }

            @Override
            public void start() {
                super.start();
                MaggotEntity maggot = MaggotEntity.this;
                long now = maggot.level().getGameTime();
                if (!maggot.isOnReactorDuty() && now >= maggot.nextCuriousVoiceTime
                        && now >= maggot.nextVoiceTime && maggot.random.nextInt(3) == 0) {
                    maggot.playMaggotVoice(MaggotVoice.CURIOUS, 0.65f, 28);
                    maggot.nextCuriousVoiceTime = now + 160;
                }
            }
        });
        this.goalSelector.addGoal(10, new RandomLookAroundGoal(this) {
            @Override
            public boolean canUse() {
                if (MaggotEntity.this.isClinging() || MaggotEntity.this.isMovementLocked()) return false;
                if (MaggotEntity.this.isOnReactorDuty()
                        && ((MaggotEntity.this.tickCount + MaggotEntity.this.getId()) % 25 != 0)) {
                    return false;
                }
                return super.canUse();
            }
        });
    }

    // ===== GeckoLib 5.5 动画控制器 =====

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<MaggotEntity>("main", 4, state -> {
            RawAnimation animation = resolveMainAnimation(state.isMoving());
            state.setAnimation(animation);
            if (animation == DANCE) {
                // 两位舞者共用世界时钟，镜头移开再回来时也能接上同一拍。
                state.controller().setTransitionTicks(0);
                double ticks = danceTicks() + state.renderState().getPartialTick();
                state.controller().setAnimationTime(Mth.clamp(ticks, 0.0, DANCE_TICKS) / 20.0);
            }
            return PlayState.CONTINUE;
        }));

        controllers.add(new AnimationController<MaggotEntity>("blink", 2, state -> {
            int mood = this.getMoodState();
            if (isDancing() || this.isOnReactorDuty()
                    || this.getPoseState().blocksBlink() || mood == MOOD_CREEPY_STARE || mood == MOOD_FEAST
                    || mood == MOOD_PUPATING || mood == MOOD_LIQUEFYING
                    || mood == MOOD_COOKING_STRUGGLE || mood == MOOD_COOKING_ONSEN) {
                return PlayState.STOP;
            }
            return state.setAndContinue(this.isWild() ? WILD_BLINK : ART_BLINK);
        }));
    }

    public RawAnimation resolveMainAnimation(boolean controllerMoving) {
        if (isDancing()) return DANCE;
        boolean wild = this.isWild();
        MaggotPoseState pose = this.getPoseState();
        if (this.isBeingCooked()) {
            if (getCookMode() == COOK_MODE_ONSEN && getCookProgress() >= 25) {
                return wild ? WILD_HAPPY : ART_HAPPY;
            }
            return wild ? WILD_SIT : ART_SIT;
        }
        if (this.isClinging()) {
            return switch (getClingSlot()) {
                case CLING_HEAD -> wild ? WILD_CLING_HEAD : ART_CLING_HEAD;
                case CLING_BACK, CLING_WOUND -> wild ? WILD_CLING_BACK : ART_CLING_BACK;
                case CLING_LAP -> wild ? WILD_CLING_LAP : ART_CLING_LAP;
                case CLING_LEFT_THIGH, CLING_RIGHT_THIGH -> wild ? WILD_CLING_THIGH : ART_CLING_THIGH;
                default -> wild ? WILD_IDLE : ART_IDLE;
            };
        }
        return switch (pose) {
            case REST -> wild ? WILD_REST : ART_REST;
            case IDLE -> wild ? WILD_IDLE : ART_IDLE;
            case HAPPY -> wild ? WILD_HAPPY : ART_HAPPY;
            case CRAWL -> wild ? WILD_CRAWL : ART_CRAWL;
            case RUN -> wild ? WILD_RUN : ART_RUN;
            case ROLL -> wild ? WILD_ROLL : ART_ROLL;
            case FALL -> wild ? WILD_FALL : ART_FALL;
            case GET_UP -> wild ? WILD_GET_UP : ART_GET_UP;
            case JUMP -> wild ? WILD_JUMP : ART_JUMP;
            case SIT -> wild ? WILD_SIT : ART_SIT;
            case CLING_HEAD -> wild ? WILD_CLING_HEAD : ART_CLING_HEAD;
            case CLING_BACK -> wild ? WILD_CLING_BACK : ART_CLING_BACK;
            case CLING_LAP -> wild ? WILD_CLING_LAP : ART_CLING_LAP;
            case CLING_THIGH -> wild ? WILD_CLING_THIGH : ART_CLING_THIGH;
            case NORMAL -> {
                if (this.isOrderedToSit()) {
                    yield wild ? WILD_SIT : ART_SIT;
                }
                if (!this.onGround() && (this.airTicks >= 3 || this.getDeltaMovement().y > 0.16 || this.fallDistance > 0.5f)) {
                    yield wild ? WILD_JUMP : ART_JUMP;
                }
                double horizSpeedSqr = this.getDeltaMovement().horizontalDistanceSqr();
                boolean moving = controllerMoving || horizSpeedSqr > 0.0007;
                if (moving) {
                    if (horizSpeedSqr > 0.018 || this.isSprinting()) {
                        yield wild ? WILD_RUN : ART_RUN;
                    }
                    // 吃得很饱或正在贴地拱爬时偶尔用 crawl，显得更软糯
                    if (this.getHunger() >= 90 && (this.tickCount / 40) % 2 == 0) {
                        yield wild ? WILD_CRAWL : ART_CRAWL;
                    }
                    yield wild ? WILD_WALK : ART_WALK;
                }
                yield wild ? WILD_IDLE : ART_IDLE;
            }
        };
    }

    public String resolveActiveAnimationName(boolean controllerMoving) {
        RawAnimation anim = resolveMainAnimation(controllerMoving);
        var stages = anim.getAnimationStages();
        return stages.isEmpty() ? "" : stages.getFirst().animationName();
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animCache;
    }

    // ===== 尺寸与视觉缩放 =====

    @Override
    public EntityDimensions getDefaultDimensions(Pose pose) {
        EntityDimensions base = (this.isClinging() || this.isBeingCooked() || getPoseState().isLowHitbox()) ? LOW_DIMS : STAND_DIMS;
        float vs = this.getVisualScale();
        return Math.abs(vs - 1.0f) < 0.01f ? base : base.scale(vs);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_POSE_STATE.equals(key) || DATA_CLING_SLOT.equals(key) || DATA_VISUAL_SCALE.equals(key) || DATA_COOK_MODE.equals(key)) {
            this.refreshDimensions();
        }
    }

    public float getEffectiveScale() {
        float attrScale = (float) this.getAttributeValue(Attributes.SCALE);
        return Mth.clamp(attrScale * this.getVisualScale(), 0.35f, 3.0f);
    }

    @Override
    public float visualSize() {
        return BASE_HEIGHT * getEffectiveScale();
    }

    /**
     * 平时保持精致软萌（0.88x ~ 1.22x）；仅在刚吞完整只僵尸/整块蛋糕等“撑爆消化期”才短暂肿成 1.87x 巨型大水袋！
     */
    public float getTailPlumpScale() {
        float ratio = Mth.clamp(getHunger() / 100.0f, 0.0f, 1.0f);
        return 0.88f + ratio * 0.34f + hyperBloatBlend * 0.65f;
    }

    public boolean isHyperBloated() {
        return entityData.get(DATA_HYPER_BLOAT);
    }

    public void triggerHyperBloat(ServerLevel level, int durationTicks) {
        this.hyperBloatTicks = Math.max(this.hyperBloatTicks, durationTicks);
        this.hyperBloatBlend = 1.0f;
        entityData.set(DATA_HYPER_BLOAT, true);
        addTailImpulse(0.55f);
        level.playSound(null, blockPosition(), SoundEvents.SLIME_SQUISH, SoundSource.NEUTRAL, 0.75f, 0.85f);
    }

    /** 仅由 /maggot dance 在生成临时舞者时调用。 */
    public void prepareDance(Vec3 pos, float yaw, long start) {
        entityData.set(DATA_DANCE_START, start);
        snapTo(pos, yaw, 0);
        setYHeadRot(yaw);
        setYBodyRot(yaw);
        setNoAi(true);
        setNoGravity(true);
        setInvulnerable(true);
        setSilent(true);
    }

    public boolean isDancing() {
        return entityData.get(DATA_DANCE_START) >= 0;
    }

    private long danceTicks() {
        return level().getGameTime() - entityData.get(DATA_DANCE_START);
    }

    @Override
    public boolean shouldBeSaved() {
        return !isDancing() && super.shouldBeSaved();
    }

    @Override
    public boolean isPickable() {
        return !isDancing() && super.isPickable();
    }

    // ===== 贴贴挂件时禁用推挤碰撞 =====

    @Override
    public boolean isPushable() {
        return !isDancing() && !isClinging() && !isBeingCooked() && !isOnReactorDuty() && super.isPushable();
    }

    @Override
    protected void doPush(Entity entity) {
        if (isDancing() || isClinging() || isBeingCooked() || isOnReactorDuty()) return;
        super.doPush(entity);
    }

    @Override
    public void push(Entity entity) {
        if (isDancing() || isClinging() || isBeingCooked() || isOnReactorDuty()) return;
        super.push(entity);
    }

    // ===== 主循环 =====

    @Override
    public void tick() {
        if (isDancing()) setDeltaMovement(Vec3.ZERO);
        super.tick();
        if (isDancing()) {
            if (!level().isClientSide() && danceTicks() >= DANCE_TICKS + 10) discard();
            return;
        }
        if (!level().isClientSide() && this.reactorDutyTicks > 0) {
            this.reactorDutyTicks--;
            if (this.reactorDutyTicks == 0 && entityData.get(DATA_REACTOR_DUTY)) {
                entityData.set(DATA_REACTOR_DUTY, false);
            }
        }
        if (this.onGround() || this.isClinging()) {
            this.airTicks = 0;
        } else {
            this.airTicks++;
        }

        // 客户端与服务端同步更新尾巴果冻阻尼弹簧（反应堆集群值班期间休眠弹簧物理以省 CPU）
        boolean onDuty = isOnReactorDuty();
        if (!onDuty) {
            tickTailSpring();
        } else {
            tailPosY = 0f;
            prevTailPosY = 0f;
            tailPosX = 0f;
            prevTailPosX = 0f;
        }
        if (isHyperBloated()) {
            hyperBloatBlend = Math.min(1.0f, hyperBloatBlend + 0.08f);
        } else if (hyperBloatBlend > 0.0f) {
            hyperBloatBlend = Math.max(0.0f, hyperBloatBlend - 0.04f);
        }

        // 贴贴期间或活体入锅期间两端同步锁位
        if (this.isBeingCooked()) {
            this.noPhysics = true;
            this.setNoGravity(true);
            this.setDeltaMovement(Vec3.ZERO);
            this.clearFire();
        } else if (this.isClinging()) {
            this.noPhysics = true;
            this.setNoGravity(true);
            Entity hostEnt = level().getEntity(getClingHostId());
            if (hostEnt instanceof LivingEntity host && host.isAlive()) {
                syncPositionToHost(host);
            } else if (!level().isClientSide()) {
                if (hostEnt instanceof Zombie deadZombie && !deadZombie.isRemoved() && deadZombie.isDeadOrDying()) {
                    tryStripZombieToSkeleton((ServerLevel) level(), deadZombie);
                } else {
                    detachFromHost(false);
                }
            }
        } else {
            if (this.noPhysics) this.noPhysics = false;
            if (this.isNoGravity() && !this.perchedOnCake) this.setNoGravity(false);
        }

        if (level().isClientSide()) {
            return;
        }
        ServerLevel serverLevel = (ServerLevel) level();

        // 反应堆集群值班轻量化快速路径：跳过十几套地面交互/实体扫描/粒子风暴，极大节省 TPS！
        if (onDuty && !this.isBeingCooked() && !this.isClinging()) {
            tickReactorDutyLite(serverLevel);
            return;
        }

        tickCooldowns();
        if (this.isBeingCooked()) {
            MaggotCookingController.tickCookingMaggot(serverLevel, this);
            return;
        }
        if (!this.isClinging() && cookingEscapeCooldown <= 0 && (tickCount % 4 == 0)) {
            if (MaggotCookingController.tryCaptureNearbyHotCookware(serverLevel, this)) {
                return;
            }
        }
        tickSquashedPancake(serverLevel);
        tickLiquefactionCrisis(serverLevel);
        tickPupation(serverLevel);
        tickWoundDebridementSession(serverLevel);
        tickStomachContentVisuals(serverLevel);
        tickDeathVigil(serverLevel);
        tickTransientAndStumble(serverLevel);
        tickRollingBowling(serverLevel);
        tickBouncyTailCushion(serverLevel);
        tickHungerAndCleanliness(serverLevel);
        tickFlavorEffects(serverLevel);

        if (this.isClinging()) {
            tickClingPerks(serverLevel);
        } else {
            clearHeadlessVisionIfSent(serverLevel);
            tickGroundInteractions(serverLevel);
        }

        // 后气门呼吸：如果整只（含尾巴尖后气门）淹没在水下，会慌张往上扑腾换气
        if (this.isUnderWater() && !isClinging() && tickCount % 25 == 0) {
            Vec3 m = getDeltaMovement();
            setDeltaMovement(m.x, Math.max(m.y, 0.28), m.z);
            hurtMarked = true;
            serverLevel.sendParticles(ParticleTypes.BUBBLE_POP, getX(), getY() + 0.5, getZ(), 6, 0.2, 0.2, 0.2, 0.04);
        }

        // 野生蛆娘自带免疫中毒/凋零/饥饿
        if (isWild()) {
            if (hasEffect(MobEffects.POISON)) removeEffect(MobEffects.POISON);
            if (hasEffect(MobEffects.WITHER)) removeEffect(MobEffects.WITHER);
            if (hasEffect(MobEffects.HUNGER)) removeEffect(MobEffects.HUNGER);
        }
    }

    private void tickCooldowns() {
        if (medicalCooldown > 0) medicalCooldown--;
        if (radarCooldown > 0) radarCooldown--;
        if (garbageDigestCooldown > 0) garbageDigestCooldown--;
        if (flySwarmCooldown > 0) flySwarmCooldown--;
        if (scavengeCooldown > 0) scavengeCooldown--;
        if (socialCooldown > 0) socialCooldown--;
        if (jealousyTriggerCooldown > 0) jealousyTriggerCooldown--;
        if (startledCooldown > 0) startledCooldown--;
        if (headlessMessageCooldown > 0) headlessMessageCooldown--;
        if (autoPupateCooldown > 0) autoPupateCooldown--;
        if (bedStareCooldown > 0) bedStareCooldown--;
        if (partGuardCooldown > 0) partGuardCooldown--;
        if (partBribeSuppressTicks > 0) partBribeSuppressTicks--;
        if (spiracleWarnCooldown > 0) spiracleWarnCooldown--;
        if (maggotMassNotifyCooldown > 0) maggotMassNotifyCooldown--;
        if (skeletonChipCooldown > 0) skeletonChipCooldown--;
        if (villagerFleeCooldown > 0) villagerFleeCooldown--;
        if (stinkCloudCooldown > 0) stinkCloudCooldown--;
        if (bowlGagCooldown > 0) bowlGagCooldown--;
        if (huddleCooldown > 0) huddleCooldown--;
        if (burrowCooldown > 0) burrowCooldown--;
        if (regurgitateCooldown > 0) regurgitateCooldown--;
        if (tasteOwnerCooldown > 0) tasteOwnerCooldown--;
        if (eggLayCooldown > 0) eggLayCooldown--;
        if (backpackFullNoticeCooldown > 0) backpackFullNoticeCooldown--;
        if (stepJumpCooldown > 0) stepJumpCooldown--;
        if (vigilRepathCooldown > 0) vigilRepathCooldown--;
        if (bedStareRepathCooldown > 0) bedStareRepathCooldown--;
        if (cookingEscapeCooldown > 0) cookingEscapeCooldown--;
        if (delayedHealOwnerTicks > 0) {
            delayedHealOwnerTicks--;
            if (delayedHealOwnerTicks == 0 && getOwner() instanceof Player owner && owner.isAlive()
                    && level() instanceof ServerLevel sl) {
                owner.heal(2.0f);
                sl.sendParticles(ParticleTypes.HEART, owner.getX(), owner.getY() + 1.0, owner.getZ(), 4, 0.3, 0.2, 0.3, 0.02);
            }
        }
        if (hyperBloatTicks > 0) {
            hyperBloatTicks--;
            if (hyperBloatTicks <= 45 && getStomachContent() != STOMACH_EGG_PULSE) {
                setStomachContent(STOMACH_EGG_PULSE, 70);
            }
            if (hyperBloatTicks == 0) {
                entityData.set(DATA_HYPER_BLOAT, false);
                if (eggLayCooldown <= 0 && level() instanceof ServerLevel sl) {
                    tryLayMaggotEgg(sl);
                }
            }
        }
        if (packAttackTicks > 0) {
            packAttackTicks--;
            if (packAttackTicks == 0) {
                packAttackTargetId = -1;
            }
        }
        if (moodTimer > 0) {
            moodTimer--;
            if (moodTimer == 0 && !manualMoodHold && pupateTicks <= 0 && liquefyTicks <= 0 && squashedTicks <= 0) {
                setMoodState(MOOD_NORMAL);
            }
        }
    }

    /** 软体压扁复原：没有骨骼的软体被压成湿软一摊，随后像融化又凝固的蜡一样缓缓鼓回人形 */
    public void triggerPancakeSquash(ServerLevel level) {
        if (isClinging()) detachFromHost(false);
        this.manualPoseHold = false;
        this.manualMoodHold = false;
        this.pupateTicks = 0;
        this.liquefyTicks = 0;
        entityData.set(DATA_LIQUEFY_PROGRESS, 0);
        this.rollTicks = 0;
        this.squashedTicks = 45;
        setPoseState(MaggotPoseState.REST);
        setMoodState(MOOD_SQUASHED);
        setDeltaMovement(0, Math.min(getDeltaMovement().y, 0.0), 0);
        level.playSound(null, blockPosition(), JRSounds.MAGGOT_REGURGITATE, SoundSource.NEUTRAL, 0.85f, 1.35f);
        level.sendParticles(CREAM_DUST, getX(), getY() + 0.18, getZ(), 14, 0.45, 0.08, 0.45, 0.04);
        level.sendParticles(PINK_DUST, getX(), getY() + 0.18, getZ(), 10, 0.45, 0.08, 0.45, 0.04);
    }

    private void tickSquashedPancake(ServerLevel level) {
        if (squashedTicks <= 0) return;
        squashedTicks--;
        setDeltaMovement(0, Math.min(getDeltaMovement().y, 0.0), 0);
        if (squashedTicks == 0) {
            if (!manualMoodHold) {
                setMoodState(MOOD_NORMAL);
            }
            setPoseState(this.isOrderedToSit() ? MaggotPoseState.SIT : MaggotPoseState.HAPPY);
            transientTimer = 28;
            addTailImpulse(0.95f);
            setDeltaMovement(0, 0.34, 0);
            hurtMarked = true;
            level.playSound(null, blockPosition(), JRSounds.MAGGOT_PURE_CHIME, SoundSource.NEUTRAL, 0.7f, 1.25f);
            level.sendParticles(PINK_DUST, getX(), getY() + 0.45, getZ(), 12, 0.3, 0.2, 0.3, 0.05);
            for (Player nearby : level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(10.0))) {
                if (nearby instanceof ServerPlayer sp) {
                    sp.sendOverlayMessage(Component.literal("§d「刚才好像听见脆脆的声音了……幸好人家里面本来就没有骨头呢♡」"));
                }
            }
        }
    }

    /**
     * 真·液化围蛹危机：体表逐渐硬化紧缩成发烫的围蛹，内部组织开始液化翻涌；
     * 期间可通过喂甜食（稳住保幼激素）或空手右键「亲手破茧剥出」营救！
     */
    public void startLiquefactionCrisis(ServerLevel level) {
        if (isClinging()) detachFromHost(false);
        this.manualPoseHold = false;
        this.manualMoodHold = false;
        this.transientTimer = 0;
        this.stumbleStage = 0;
        this.rollTicks = 0;
        this.pupateTicks = 0;
        this.liquefyTicks = 300;
        entityData.set(DATA_LIQUEFY_PROGRESS, 15);
        setPoseState(MaggotPoseState.ROLL);
        setMoodState(MOOD_LIQUEFYING);
        addTailImpulse(0.35f);
        level.playSound(null, blockPosition(), JRSounds.MAGGOT_PUPATION_LIQUEFY, SoundSource.NEUTRAL, 0.9f, 0.95f);
        level.sendParticles(WARM_STEAM_DUST, getX(), getY() + 0.4, getZ(), 14, 0.3, 0.25, 0.3, 0.02);
        level.sendParticles(FLESH_RED_DUST, getX(), getY() + 0.35, getZ(), 8, 0.28, 0.2, 0.28, 0.02);
        for (Player nearby : level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(14.0))) {
            if (nearby instanceof ServerPlayer sp) {
                sp.sendOverlayMessage(Component.literal("§7……" + getDisplayName().getString()
                        + " 缩成了一枚发烫发硬的围蛹：「主人，皮肤变硬了……里面好热，好像正在化开……」（喂甜食 / 空手剥开壳）"));
            }
        }
    }

    private void tickLiquefactionCrisis(ServerLevel level) {
        if (liquefyTicks <= 0) return;
        liquefyTicks--;
        setDeltaMovement(0.0, Math.min(getDeltaMovement().y, 0.0), 0.0);
        int prog = Mth.clamp(15 + Math.round((300 - liquefyTicks) * 85.0f / 300.0f), 15, 100);
        entityData.set(DATA_LIQUEFY_PROGRESS, prog);

        if (liquefyTicks % 10 == 0) {
            level.sendParticles(WARM_STEAM_DUST, getX(), getY() + 0.42, getZ(), 3, 0.25, 0.18, 0.25, 0.02);
            if (prog >= 50) {
                level.sendParticles(FLESH_RED_DUST, getX(), getY() + 0.35, getZ(), 3, 0.25, 0.18, 0.25, 0.02);
            }
        }
        if (liquefyTicks == 210 || liquefyTicks == 110 || liquefyTicks == 40) {
            level.playSound(null, blockPosition(), JRSounds.MAGGOT_PUPATION_LIQUEFY, SoundSource.NEUTRAL, 0.9f, 0.88f + (100 - prog) * 0.002f);
            String whisper = liquefyTicks == 210
                    ? "§7……围蛹里传来黏稠翻涌的闷响：「好暗……手和脚都找不到了，变成黏糊糊的一团了……」"
                    : liquefyTicks == 110
                    ? "§c……壳壁发烫发颤：「主人，再不帮我把壳剥开，我就要记不清你的气味了……」"
                    : "§c……壳内只剩细碎的湿润咕嘟声：「……翅膀……正在从背上长出来……」";
            for (Player nearby : level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(14.0))) {
                if (nearby instanceof ServerPlayer sp) {
                    sp.sendOverlayMessage(Component.literal(whisper));
                }
            }
        }
        if (liquefyTicks == 0) {
            // 放任至临界：半羽化失败，湿淋淋吐出一摊组织丝液并虚弱缩回原形
            entityData.set(DATA_LIQUEFY_PROGRESS, 0);
            setPoseState(MaggotPoseState.FALL);
            transientTimer = 36;
            stumbleStage = 1;
            playMaggotVoice(MaggotVoice.FALL, 0.82f, 20);
            if (!manualMoodHold) {
                setMoodState(MOOD_CREEPY_STARE);
                moodTimer = 90;
            }
            setHunger(Math.max(25, getHunger() - 40));
            storeOutputItem(level, new ItemStack(JRItems.Companion.getMAGGOT_SILK(), 1), true);
            level.playSound(null, blockPosition(), JRSounds.MAGGOT_SWARM_WRIGGLE, SoundSource.NEUTRAL, 0.9f, 0.85f);
            level.sendParticles(FLESH_RED_DUST, getX(), getY() + 0.35, getZ(), 18, 0.4, 0.2, 0.4, 0.04);
            level.sendParticles(CREAM_DUST, getX(), getY() + 0.35, getZ(), 16, 0.4, 0.2, 0.4, 0.04);
            for (Player nearby : level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(14.0))) {
                if (nearby instanceof ServerPlayer sp) {
                    sp.sendOverlayMessage(Component.literal("§7咔嚓——围蛹裂开，她浑身沾着温热半透明的组织液发抖爬出：「……刚才在壳里，差点把主人的脸忘掉了。」"));
                }
            }
        }
    }

    /** 亲手破茧剥出 / 保幼甜食挽救真·液化围蛹 */
    public boolean rescueFromLiquefaction(ServerLevel level, Player rescuer, boolean bySweet) {
        if (liquefyTicks <= 0 && getMoodState() != MOOD_LIQUEFYING) {
            return false;
        }
        liquefyTicks = 0;
        entityData.set(DATA_LIQUEFY_PROGRESS, 0);
        this.manualPoseHold = false;
        this.manualMoodHold = false;
        setPoseState(MaggotPoseState.HAPPY);
        setMoodState(MOOD_NORMAL);
        transientTimer = 44;
        setTrust(Math.min(100, getTrust() + 20));
        addTailImpulse(0.7f);
        if (!bySweet) {
            storeOutputItem(level, new ItemStack(JRItems.Companion.getMAGGOT_SILK(), 2), true);
            level.playSound(null, blockPosition(), JRSounds.MAGGOT_SWARM_WRIGGLE, SoundSource.NEUTRAL, 0.85f, 1.1f);
        }
        level.playSound(null, blockPosition(), JRSounds.MAGGOT_PURE_CHIME, SoundSource.NEUTRAL, 0.8f, 1.15f);
        level.sendParticles(PINK_DUST, getX(), getY() + 0.65, getZ(), 16, 0.35, 0.25, 0.35, 0.03);
        level.sendParticles(ParticleTypes.HEART, getX(), getY() + 0.95, getZ(), 6, 0.3, 0.25, 0.3, 0.02);
        if (rescuer instanceof ServerPlayer sp) {
            sp.sendOverlayMessage(Component.literal(bySweet
                    ? "§d温热的甜味渗进壳缝，硬化瞬间软化褪去——她湿漉漉地发抖抱住你的手指：「……还好没真的变成苍蝇。」"
                    : "§d你掰开微温发脆的蛹壳，把湿软发抖、还没融完的她从组织液里掏了出来：「……谢谢主人没有丢下我♡」"));
        }
        return true;
    }

    /** 假结茧羽化演出（围蛹发抖 -> 幻觉振翅 -> 摔回地面） */
    public void startPseudoPupation(ServerLevel level) {
        if (isClinging()) detachFromHost(false);
        this.manualPoseHold = false;
        this.manualMoodHold = false;
        this.transientTimer = 0;
        this.stumbleStage = 0;
        this.rollTicks = 0;
        this.liquefyTicks = 0;
        entityData.set(DATA_LIQUEFY_PROGRESS, 0);
        this.pupateTicks = 115;
        setPoseState(MaggotPoseState.ROLL);
        setMoodState(MOOD_PUPATING);
        addTailImpulse(0.4f);
        level.playSound(null, blockPosition(), JRSounds.MAGGOT_PUPATION_LIQUEFY, SoundSource.NEUTRAL, 0.85f, 1.05f);
        level.sendParticles(CREAM_DUST, getX(), getY() + 0.4, getZ(), 18, 0.35, 0.25, 0.35, 0.03);
        for (Player nearby : level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(14.0))) {
            if (nearby instanceof ServerPlayer sp) {
                sp.sendOverlayMessage(Component.literal("§7" + getDisplayName().getString()
                        + " 体表突然收紧发烫，蜷成一枚细微颤抖的围蛹……再不喂颗甜食，里面的东西好像要变样了。"));
            }
        }
    }

    private void tickPupation(ServerLevel level) {
        if (pupateTicks <= 0) return;
        pupateTicks--;

        if (pupateTicks > 60) {
            setDeltaMovement(0.0, Math.min(getDeltaMovement().y, 0.0), 0.0);
            if (pupateTicks % 5 == 0) {
                level.sendParticles(CREAM_DUST, getX(), getY() + 0.38, getZ(), 5, 0.32, 0.22, 0.32, 0.02);
            }
            if (pupateTicks % 24 == 0) {
                level.playSound(null, blockPosition(), JRSounds.MAGGOT_PUPATION_LIQUEFY, SoundSource.NEUTRAL, 0.5f, 1.0f);
            }
            return;
        }

        if (pupateTicks == 60) {
            setPoseState(MaggotPoseState.JUMP);
            setMoodState(MOOD_WING_FAIL);
            setDeltaMovement(0.0, 0.48, 0.0);
            hurtMarked = true;
            level.playSound(null, blockPosition(), SoundEvents.BEE_LOOP_AGGRESSIVE, SoundSource.NEUTRAL, 0.8f, 1.55f);
            level.sendParticles(FLY_SWARM_DUST, getX(), getY() + 0.7, getZ(), 18, 0.4, 0.3, 0.4, 0.06);
            storeOutputItem(level, new ItemStack(JRItems.Companion.getMAGGOT_SILK(), 1), true);
            return;
        }

        if (pupateTicks > 34) {
            if (onGround()) {
                setDeltaMovement(0.0, 0.26, 0.0);
                hurtMarked = true;
            }
            if (pupateTicks % 4 == 0) {
                level.sendParticles(FLY_SWARM_DUST, getX(), getY() + 0.55, getZ(), 3, 0.3, 0.2, 0.3, 0.02);
            }
            return;
        }

        if (pupateTicks == 34) {
            setPoseState(MaggotPoseState.FALL);
            playMaggotVoice(MaggotVoice.FALL, 0.82f, 20);
            setMoodState(MOOD_NORMAL);
            addTailImpulse(-0.75f);
            level.playSound(null, blockPosition(), JRSounds.MAGGOT_SWARM_WRIGGLE, SoundSource.NEUTRAL, 0.85f, 1.15f);
            level.sendParticles(MUD_DUST, getX(), getY() + 0.2, getZ(), 14, 0.4, 0.12, 0.4, 0.05);
            for (Player nearby : level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(14.0))) {
                if (nearby instanceof ServerPlayer sp) {
                    sp.sendOverlayMessage(Component.literal("§d她扑腾着跌回泥里，眨了眨眼轻轻笑起来：「……飞不起来也好，飞走了就闻不到主人的气味了。」"));
                }
            }
            return;
        }

        if (pupateTicks == 14) {
            setPoseState(MaggotPoseState.GET_UP);
            playMaggotVoice(MaggotVoice.GET_UP, 0.72f, 24);
            return;
        }

        if (pupateTicks == 0) {
            setPoseState(this.isOrderedToSit() ? MaggotPoseState.SIT : MaggotPoseState.NORMAL);
            if (!manualMoodHold) {
                setMoodState(MOOD_NORMAL);
            }
        }
    }

    /** 创口寄居清创持续会话：趴在玩家胸口/伤口上啃食坏死组织，驱动活体血条 HUD，结束时 0.1 秒切回纯真笑容并轻跳下来 */
    private void tickWoundDebridementSession(ServerLevel level) {
        if (woundDebrideTicks <= 0) return;
        woundDebrideTicks--;
        Entity target = level.getEntity(woundDebrideTargetId);
        if (!(target instanceof Player player) || !player.isAlive() || player.level() != level
                || (!isClinging() && distanceToSqr(player) > 25.0)) {
            finishWoundDebridementSession(level, null);
            return;
        }
        setFeedingSurface(FEED_WOUND);

        if (woundDebrideTicks > 0 && woundDebrideTicks % 30 == 0) {
            if (player.getHealth() < player.getMaxHealth()) {
                player.heal(1.0f);
            }
            playTransientMood(MOOD_FEAST, 28);
            setStomachContent(STOMACH_FLESH_RED, 220);
            addTailImpulse(0.24f);
            level.playSound(null, player.blockPosition(), JRSounds.MAGGOT_HOOK_SCRAPE, SoundSource.NEUTRAL, 0.65f, 1.15f + random.nextFloat() * 0.15f);
            level.sendParticles(FLESH_RED_DUST, getX(), getY() + 0.55, getZ(), 4, 0.2, 0.16, 0.2, 0.02);
            level.sendParticles(PINK_DUST, getX(), getY() + 0.55, getZ(), 4, 0.2, 0.16, 0.2, 0.02);
            sendWoundHudPulse(player, woundDebrideTicks, true, woundDebrideNonSterile);
        } else if (woundDebrideTicks == 0) {
            finishWoundDebridementSession(level, player);
        }
    }

    private void finishWoundDebridementSession(ServerLevel level, @Nullable Player player) {
        woundDebrideTicks = 0;
        woundDebrideTargetId = -1;
        if (getFeedingSurface() == FEED_WOUND) {
            setFeedingSurface(FEED_NONE);
        }
        boolean shouldDetach = woundDetachesAfter && isClinging() && getClingSlot() == CLING_WOUND;
        woundDetachesAfter = false;
        if (shouldDetach) {
            detachFromHost(true);
        }
        // 0.1 秒切脸：前一帧还埋头贴在胸口舔伤口，下一帧立刻恢复纯真微笑并响起清澈微铃
        if (!manualMoodHold && pupateTicks <= 0 && liquefyTicks <= 0) {
            setMoodState(MOOD_NORMAL);
            moodTimer = 0;
        }
        if (player != null) {
            level.playSound(null, player.blockPosition(), JRSounds.MAGGOT_PURE_CHIME, SoundSource.NEUTRAL, 0.6f, 1.25f);
            level.sendParticles(ParticleTypes.HEART, getX(), getY() + 0.9, getZ(), 4, 0.25, 0.2, 0.25, 0.02);
            if (player instanceof ServerPlayer sp) {
                sp.sendOverlayMessage(Component.literal("§d她擦了擦嘴角的一点红，歪头朝你弯起眼睛：「坏掉的那层已经吃干净啦……活着的肉，人家乖乖忍住了哦♡」"));
            }
        }
    }

    private void attachForWoundDebridement(Player player) {
        if (!isClinging()) {
            if (attachToHost(player, CLING_WOUND)) {
                this.woundDetachesAfter = true;
            }
        } else {
            this.woundDetachesAfter = false;
        }
        setFeedingSurface(FEED_WOUND);
    }

    private void sendWoundHudPulse(Player player, int durationTicks, boolean bitePulse, boolean nonSterile) {
        if (player instanceof ServerPlayer sp) {
            int flags = (isWild() ? 1 : 0) | (bitePulse ? 2 : 0) | (nonSterile ? 4 : 0);
            ServerPlayNetworking.send(sp, new MaggotVisualEventPayload(
                    MaggotVisualEventPayload.EVENT_WOUND_DEBRIDE_PULSE, getId(), durationTicks, flags));
        }
    }

    /** 半透明肥尾胃囊内容物粒子渗出（让刚吞下去的血肉/腐液/甜汁/卵泡肉眼可见） */
    private void tickStomachContentVisuals(ServerLevel level) {
        if (stomachContentTicks > 0) {
            stomachContentTicks--;
            if (stomachContentTicks == 0) {
                entityData.set(DATA_STOMACH_CONTENT, STOMACH_EMPTY);
                return;
            }
        }
        int content = getStomachContent();
        if (content == STOMACH_EMPTY || tickCount % 14 != 0) return;
        float rad = this.yBodyRot * Mth.DEG_TO_RAD;
        double backX = Math.sin(rad) * 0.42;
        double backZ = -Math.cos(rad) * 0.42;
        DustParticleOptions dust = switch (content) {
            case STOMACH_FLESH_RED -> FLESH_RED_DUST;
            case STOMACH_ROT_GREEN -> FLESH_GREEN_DUST;
            case STOMACH_EGG_PULSE -> WARM_STEAM_DUST;
            default -> PINK_DUST;
        };
        level.sendParticles(dust, getX() + backX, getY() + 0.34, getZ() + backZ, 2, 0.16, 0.10, 0.16, 0.01);
    }

    /** 玩家死亡点安静守尸：默默爬到旧身体倒下的地方静坐等待，主人复活归来时把掉落物推回脚边 */
    public void beginOwnerDeathVigil(BlockPos deathPos) {
        if (isClinging()) {
            detachFromHost(false);
        }
        this.vigilDeathPos = deathPos.immutable();
        this.vigilTicks = 2400; // 最多守候 2 分钟
        this.vigilRepathCooldown = 0;
        this.vigilStuckTicks = 0;
        this.vigilLastPos = this.position();
        this.setOrderedToSit(false);
        playTransientMood(MOOD_CREEPY_STARE, 120);
    }

    public boolean isOnDeathVigil() {
        return vigilDeathPos != null && vigilTicks > 0;
    }

    private void tickDeathVigil(ServerLevel level) {
        if (vigilDeathPos == null || vigilTicks <= 0) {
            vigilDeathPos = null;
            return;
        }
        vigilTicks--;
        if (isClinging() || isMovementLocked()) {
            return;
        }
        Vec3 spot = Vec3.atCenterOf(vigilDeathPos);
        if (this.distanceToSqr(spot) > 3.2 && vigilStuckTicks < 45) {
                if (vigilRepathCooldown <= 0 && canEvaluateGroundPath()) {
                    vigilRepathCooldown = 15;
                    Path path = createReachablePathToBlock(vigilDeathPos, 2.2, 1.8);
                    if (path != null) {
                        this.getNavigation().moveTo(path, 1.02);
                    } else {
                        // 死亡点在够不到的地方（墙后/高台/深坑），原地就近安静守候不再硬撞墙
                        vigilStuckTicks = 45;
                        this.getNavigation().stop();
                    }
                }
            if (tickCount % 10 == 0) {
                if (this.position().distanceToSqr(vigilLastPos) < 0.08) {
                    vigilStuckTicks += 10;
                } else {
                    vigilStuckTicks = 0;
                    vigilLastPos = this.position();
                }
            }
        } else {
            this.getNavigation().stop();
            setPoseState(MaggotPoseState.SIT);
            playTransientMood(MOOD_CREEPY_STARE, 30);
            if (tickCount % 35 == 0) {
                level.sendParticles(FLESH_RED_DUST, getX(), getY() + 0.45, getZ(), 2, 0.2, 0.15, 0.2, 0.01);
            }
        }
        if (getOwner() instanceof ServerPlayer owner && owner.isAlive() && owner.level() == level
                && owner.distanceToSqr(spot) <= 36.0 && this.distanceToSqr(owner) <= 49.0) {
            triggerVigilReunion(level, owner);
        } else if (vigilTicks == 0) {
            vigilDeathPos = null;
            setPoseState(MaggotPoseState.NORMAL);
        }
    }

    public void triggerVigilReunion(ServerLevel level, ServerPlayer owner) {
        BlockPos spot = vigilDeathPos != null ? vigilDeathPos : blockPosition();
        vigilDeathPos = null;
        vigilTicks = 0;
        if (!manualMoodHold) {
            setMoodState(MOOD_NORMAL);
            moodTimer = 0;
        }
        playTransientPose(MaggotPoseState.HAPPY, 48);
        setStomachContent(STOMACH_FLESH_RED, 240);
        // 把散落在死亡点附近的掉落物温柔聚拢推到主人脚边
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, new net.minecraft.world.phys.AABB(spot).inflate(5.0), Entity::isAlive)) {
            Vec3 toOwner = owner.position().subtract(item.position());
            if (toOwner.lengthSqr() > 0.25) {
                item.setDeltaMovement(toOwner.normalize().scale(0.32).add(0, 0.16, 0));
            }
        }
        level.playSound(null, blockPosition(), JRSounds.MAGGOT_PURE_CHIME, SoundSource.NEUTRAL, 0.85f, 1.15f);
        level.sendParticles(ParticleTypes.HEART, getX(), getY() + 0.95, getZ(), 6, 0.3, 0.2, 0.3, 0.02);
        level.sendParticles(FLESH_RED_DUST, getX(), getY() + 0.6, getZ(), 6, 0.25, 0.2, 0.25, 0.02);
        owner.sendSystemMessage(Component.literal("§d" + getDisplayName().getString()
                + " 嘴角沾着一点暗红，乖乖把你的东西推回脚边：「主人刚才丢下的旧身体，我已经一点不剩地收干净啦……现在这个新的，闻起来还是一样的呢♡」"));
    }

    private void clearHeadlessVisionIfSent(ServerLevel level) {
        if (!sentHeadlessVision) return;
        sentHeadlessVision = false;
        if (getOwner() instanceof ServerPlayer sp) {
            ServerPlayNetworking.send(sp, new MaggotVisualEventPayload(
                    MaggotVisualEventPayload.EVENT_HEADLESS_VISION, getId(), 0, 0));
        }
    }

    private void playMaggotVoice(MaggotVoice voice, float volume, int cooldownTicks) {
        if (!(level() instanceof ServerLevel level)) return;
        long now = level.getGameTime();
        if (now < nextVoiceTime) return;
        level.playSound(null, blockPosition(), voice.sound(isWild()), SoundSource.VOICE, volume, 1.0f);
        nextVoiceTime = now + cooldownTicks;
    }

    private void tickTransientAndStumble(ServerLevel level) {
        if (pupateTicks > 0) return;
        if (transientTimer > 0) {
            transientTimer--;
            if (transientTimer == 0 && !manualPoseHold && !isClinging()) {
                if (stumbleStage == 1) {
                    // 摔倒结束 -> 顺势爬起来
                    stumbleStage = 2;
                    setPoseState(MaggotPoseState.GET_UP);
                    playMaggotVoice(MaggotVoice.GET_UP, 0.72f, 24);
                    transientTimer = 28;
                } else {
                    stumbleStage = 0;
                    setPoseState(this.isOrderedToSit() ? MaggotPoseState.SIT : MaggotPoseState.NORMAL);
                }
            }
        }

        // 吃撑急跑时的笨蛋绊倒喜剧
        if (!isClinging() && !manualPoseHold && !isMovementLocked() && rollTicks <= 0
                && this.onGround() && getHunger() >= 86
                && getDeltaMovement().horizontalDistanceSqr() > 0.017
                && random.nextInt(140) == 0) {
            triggerClumsyStumble(level);
        }

        // 吃撑到 98+ 时偶发化蛹事件：暗处触发真·液化围蛹危机，明处触发假结茧
        if (!isClinging() && !manualPoseHold && !isMovementLocked() && rollTicks <= 0
                && autoPupateCooldown <= 0 && this.onGround() && getHunger() >= 98
                && random.nextInt(380) == 0) {
            autoPupateCooldown = 3600;
            if (level.getMaxLocalRawBrightness(blockPosition()) <= 7) {
                startLiquefactionCrisis(level);
            } else {
                startPseudoPupation(level);
            }
        }
    }

    /** 触发一次「屁股太沉自己绊倒 -> 打滚 -> 委屈爬起」 */
    public void triggerClumsyStumble(ServerLevel level) {
        if (isClinging()) detachFromHost(false);
        Vec3 forward = getLookAngle().multiply(1.0, 0.0, 1.0);
        if (forward.lengthSqr() < 0.01) forward = new Vec3(0, 0, 1);
        forward = forward.normalize();
        stumbleStage = 1;
        setPoseState(MaggotPoseState.FALL);
        transientTimer = 18;
        playMaggotVoice(MaggotVoice.FALL, 0.82f, 20);
        addTailImpulse(0.45f);
        level.playSound(null, blockPosition(), SoundEvents.SLIME_SQUISH_SMALL, SoundSource.NEUTRAL, 0.7f, 1.35f);
        level.sendParticles(isWild() ? MUD_DUST : PINK_DUST, getX(), getY() + 0.35, getZ(), 8, 0.25, 0.15, 0.25, 0.03);
        // 绊倒后短距离滚出去
        startBowlingRoll(forward.scale(0.32), 26);
    }

    /** 启动保龄球打滚（可冲撞沿途僵尸/怪物！） */
    public void startBowlingRoll(Vec3 horizontalVelocity, int durationTicks) {
        if (isClinging()) detachFromHost(false);
        this.manualPoseHold = false;
        this.rollTicks = Math.max(12, durationTicks);
        this.rollVelocity = new Vec3(horizontalVelocity.x, 0.0, horizontalVelocity.z);
        if (this.rollVelocity.horizontalDistanceSqr() > 0.0001) {
            float yaw = (float) (Mth.atan2(-this.rollVelocity.x, this.rollVelocity.z) * Mth.RAD_TO_DEG);
            this.setYRot(yaw);
            this.yBodyRot = yaw;
            this.setYHeadRot(yaw);
        }
        setPoseState(MaggotPoseState.ROLL);
        this.transientTimer = this.rollTicks + 4;
        this.stumbleStage = 1;
        addTailImpulse(0.55f);
    }

    private void tickRollingBowling(ServerLevel level) {
        if (rollTicks <= 0) return;
        rollTicks--;
        if (isClinging()) {
            rollTicks = 0;
            return;
        }
        double decay = rollTicks > 8 ? 0.96 : 0.86;
        rollVelocity = rollVelocity.scale(decay);
        Vec3 cur = getDeltaMovement();
        double nextY = cur.y;

        // 遇到 1 格台阶自动翻越弹跳，遇到 2 格及以上实心高墙则提前结束滚动改走寻路，彻底防止卡墙
        if (this.horizontalCollision && rollVelocity.horizontalDistanceSqr() > 0.002) {
            Vec3 dir = rollVelocity.normalize();
            BlockPos ahead = BlockPos.containing(getX() + dir.x * 0.65, getY() + 0.1, getZ() + dir.z * 0.65);
            boolean lowBlocked = !level.getBlockState(ahead).getCollisionShape(level, ahead).isEmpty();
            boolean upperFree = level.getBlockState(ahead.above()).getCollisionShape(level, ahead.above()).isEmpty();
            if (lowBlocked && upperFree) {
                nextY = Math.max(nextY, 0.44);
                // 翻越台阶时维持冲劲，避免被碰撞阻尼瞬间吞掉速度
                rollVelocity = dir.scale(Math.max(0.36, rollVelocity.horizontalDistance()));
            } else if (lowBlocked && !upperFree) {
                // 撞到高墙：轻弹收尾，立刻恢复自由寻路绕开
                rollTicks = 0;
                rollVelocity = dir.scale(-0.14);
                setDeltaMovement(rollVelocity.x, Math.max(nextY, 0.12), rollVelocity.z);
                hurtMarked = true;
                if (!manualPoseHold) {
                    stumbleStage = 0;
                    setPoseState(MaggotPoseState.NORMAL);
                    transientTimer = 0;
                }
                return;
            }
        }

        setDeltaMovement(rollVelocity.x, nextY, rollVelocity.z);
        hurtMarked = true;

        if (rollTicks % 4 == 0) {
            level.sendParticles(isWild() ? MUD_DUST : CREAM_DUST, getX(), getY() + 0.25, getZ(), 3, 0.2, 0.1, 0.2, 0.02);
        }

        // 保龄球撞飞沿途敌对生物（对僵尸系额外狠啃，击杀时直接啃成发抖的骷髅！）
        if (rollVelocity.horizontalDistanceSqr() > 0.025) {
            List<LivingEntity> targets = level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.55),
                    e -> e != this && e != getOwner() && e.isAlive() && (e instanceof Enemy || e.is(EntityTypeTags.UNDEAD)));
            for (LivingEntity enemy : targets) {
                Vec3 knock = rollVelocity.normalize().scale(0.65);
                enemy.setDeltaMovement(knock.x, 0.34, knock.z);
                enemy.hurtMarked = true;
                boolean undead = enemy.is(EntityTypeTags.UNDEAD);
                float dmg = undead ? (isWild() ? 6.5f : 4.5f) : (isWild() ? 5.0f : 3.0f);
                boolean hurtOk = enemy.hurtServer(level, damageSources().mobAttack(this), dmg);
                if (hurtOk && undead) {
                    playTransientMood(MOOD_FEAST, 42);
                }
                enemy.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 50, 1, false, true));
                level.playSound(null, enemy.blockPosition(), JRSounds.MAGGOT_HOOK_SCRAPE, SoundSource.NEUTRAL, 0.85f, 1.1f);
                level.sendParticles(ParticleTypes.CRIT, enemy.getX(), enemy.getY() + 0.8, enemy.getZ(), 8, 0.3, 0.3, 0.3, 0.08);
                if (enemy instanceof Zombie zombie && zombie.isDeadOrDying()) {
                    tryStripZombieToSkeleton(level, zombie);
                }
            }
        }

        if (rollTicks == 0 && !manualPoseHold) {
            stumbleStage = 2;
            setPoseState(MaggotPoseState.GET_UP);
            playMaggotVoice(MaggotVoice.GET_UP, 0.72f, 24);
            transientTimer = 26;
        }
    }

    /** 软糯大尾巴肉垫：玩家从高处踩到她的大尾巴上不会摔伤，而是被 Q 弹弹起来！ */
    private void tickBouncyTailCushion(ServerLevel level) {
        if (isClinging() || tickCount % 2 != 0) return;
        List<Player> fallingPlayers = level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(0.35, 0.55, 0.35),
                p -> !p.isSpectator() && p.getDeltaMovement().y < -0.32 && p.getY() >= this.getY() + 0.25);
        for (Player p : fallingPlayers) {
            p.resetFallDistance();
            double bounce = Math.min(0.85, Math.max(0.48, -p.getDeltaMovement().y * 0.72));
            p.setDeltaMovement(p.getDeltaMovement().x, bounce, p.getDeltaMovement().z);
            p.hurtMarked = true;
            addTailImpulse(-0.65f);
            level.playSound(null, blockPosition(), SoundEvents.SLIME_BLOCK_FALL, SoundSource.NEUTRAL, 0.9f, 1.35f);
            level.sendParticles(CREAM_DUST, getX(), getY() + 0.65, getZ(), 10, 0.35, 0.15, 0.35, 0.04);
            if (!isMovementLocked()) {
                triggerPancakeSquash(level);
            }
            if (p instanceof ServerPlayer sp) {
                sp.sendOverlayMessage(Component.literal("§d噗叽——她顺着你的鞋底被踩成湿软一摊，却软绵绵笑起来：「主人的鞋底……好暖和呀。」"));
            }
        }
    }

    private void tickHungerAndCleanliness(ServerLevel level) {
        // 饥饿缓慢下降
        if (++hungerTickCounter >= 320) {
            hungerTickCounter = 0;
            if (getHunger() > 15) {
                setHunger(getHunger() - 1);
            }
        }

        // 在装水炼药锅里自动洗香香！
        BlockState feetState = level.getBlockState(blockPosition());
        if (feetState.is(Blocks.WATER_CAULDRON) && getCleanliness() < 100 && tickCount % 10 == 0) {
            washClean(level, getOwner() instanceof Player p ? p : null);
            int waterLevel = feetState.getValue(LayeredCauldronBlock.LEVEL);
            if (waterLevel > 1) {
                level.setBlockAndUpdate(blockPosition(), feetState.setValue(LayeredCauldronBlock.LEVEL, waterLevel - 1));
            } else {
                level.setBlockAndUpdate(blockPosition(), Blocks.CAULDRON.defaultBlockState());
            }
            return;
        }

        // 人工粉白蛆娘在雨里或泥巴上久待会委屈变脏；野生蛆娘在泥巴/雨里反而开心打滚
        boolean muddyOrRain = level.isRainingAt(blockPosition())
                || level.getBlockState(blockPosition().below()).is(Blocks.MUD)
                || level.getBlockState(blockPosition().below()).is(Blocks.MUDDY_MANGROVE_ROOTS);
        if (muddyOrRain && !isClinging()) {
            if (++dirtyTickCounter >= 120) {
                dirtyTickCounter = 0;
                if (!isWild() && getCleanliness() > 25) {
                    setCleanliness(getCleanliness() - 8);
                    level.sendParticles(MUD_DUST, getX(), getY() + 0.5, getZ(), 5, 0.25, 0.2, 0.25, 0.02);
                } else if (isWild() && getCleanliness() > 20) {
                    setCleanliness(getCleanliness() - 5);
                    if (random.nextInt(4) == 0 && !isMovementLocked()) {
                        playTransientPose(MaggotPoseState.HAPPY, 36);
                    }
                }
            }
        } else {
            dirtyTickCounter = 0;
        }

        // 未洗干净的野生蛆娘周围偶尔冒出泥点/小飞虫粒子
        if (isWild() && hasActiveFlies() && tickCount % 18 == 0) {
            level.sendParticles(FLY_SWARM_DUST, getX(), getY() + 0.95, getZ(), 2, 0.35, 0.2, 0.35, 0.01);
        }
    }

    private void tickFlavorEffects(ServerLevel level) {
        if (flavorTicks > 0) {
            flavorTicks--;
            if (tickCount % 15 == 0) {
                int fl = getFlavorType();
                if (fl == FLAVOR_GLOW) {
                    level.sendParticles(GLOW_DUST, getX(), getY() + 0.45, getZ(), 2, 0.3, 0.2, 0.3, 0.01);
                } else if (fl == FLAVOR_HONEY) {
                    level.sendParticles(HONEY_DUST, getX(), getY() + 0.45, getZ(), 2, 0.25, 0.2, 0.25, 0.01);
                }
            }
            if (flavorTicks == 0) {
                setFlavorType(FLAVOR_NONE);
            }
        }
    }

    // ===== 贴贴挂件系统（4槽位 + 膝枕 + 无头替身 + 实用被动技能） =====

    private void tickClingPerks(ServerLevel level) {
        Entity hostEnt = level.getEntity(getClingHostId());
        if (!(hostEnt instanceof LivingEntity host) || !host.isAlive() || host.level() != level) {
            detachFromHost(false);
            return;
        }
        int slot = getClingSlot();

        // 玩家抱大腿期间潜行静止 1 秒 -> 自动钻进怀里膝枕 (CLING_LAP)！起身自动回到大腿
        if (host instanceof Player player) {
            if ((slot == CLING_LEFT_THIGH || slot == CLING_RIGHT_THIGH)
                    && player.isCrouching() && player.getDeltaMovement().horizontalDistanceSqr() < 0.0005) {
                if (++ownerStillSneakTicks >= 20) {
                    savedThighSlotBeforeLap = slot;
                    setClingSlot(CLING_LAP);
                    setPoseState(MaggotPoseState.CLING_LAP);
                    ownerStillSneakTicks = 0;
                }
            } else if (slot == CLING_LAP && (!player.isCrouching() || player.getDeltaMovement().horizontalDistanceSqr() > 0.008)) {
                setClingSlot(savedThighSlotBeforeLap);
                setPoseState(MaggotPoseState.CLING_THIGH);
                ownerStillSneakTicks = 0;
            } else {
                ownerStillSneakTicks = 0;
            }

            // 联动身体拆卸：若主人拆掉了自己的头且蛆娘趴在头顶，启用真实六边形昆虫复眼后处理着色器（不再套用平庸原版夜视！）
            if (slot == CLING_HEAD && DisassemblyState.of(player).missing(BodyPart.HEAD)) {
                playTransientMood(MOOD_CREEPY_STARE, 30);
                if (tickCount % 60 == 0) {
                    for (LivingEntity mob : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(12.0),
                            e -> e != this && e != player && e.isAlive())) {
                        mob.addEffect(new MobEffectInstance(MobEffects.GLOWING, 50, 0, true, false));
                    }
                }
                if (player instanceof ServerPlayer sp && ++headlessVisionSyncTicker >= 15) {
                    headlessVisionSyncTicker = 0;
                    syncHeadlessVisionHud(level, sp);
                }
                if (headlessMessageCooldown <= 0) {
                    headlessMessageCooldown = 600;
                    level.playSound(null, player.blockPosition(), JRSounds.MAGGOT_PURE_CHIME,
                            SoundSource.NEUTRAL, 0.45f, 1.05f);
                }
            } else if (slot == CLING_HEAD) {
                clearHeadlessVisionIfSent(level);
            }

            // 满身 3~4 只贴贴同步：在宿主屏幕最角落探出软糯尾尖，并偶发轻柔群聚蠕动声
            if (player instanceof ServerPlayer sp && tickCount % 20 == 0) {
                List<MaggotEntity> allOnPlayer = getClingingMaggotsOn(level, player);
                if (!allOnPlayer.isEmpty() && allOnPlayer.getFirst() == this) {
                    int wildCnt = 0;
                    for (MaggotEntity cm : allOnPlayer) {
                        if (cm.isWild()) wildCnt++;
                    }
                    ServerPlayNetworking.send(sp, new MaggotVisualEventPayload(
                            MaggotVisualEventPayload.EVENT_SWARM_CLING_SYNC, getId(), allOnPlayer.size(), wildCnt));
                    if (allOnPlayer.size() >= 4 && tickCount % 160 == 0) {
                        level.playSound(null, player.blockPosition(), JRSounds.MAGGOT_SWARM_WRIGGLE,
                                SoundSource.NEUTRAL, 0.45f, 1.1f);
                    }
                }
            }

            // 越界亲密 1：主人饥饿濒危时，直接口对口把预消化草莓肉泥反刍喂进主人嘴里！
            if (regurgitateCooldown <= 0 && getHunger() >= 30 && !player.isCreative() && !player.isSpectator()
                    && player.getFoodData().getFoodLevel() <= 8) {
                tryRegurgitationFeed(level, player, false);
            }

            // 越界亲密 2：主人站着发呆/睡觉久了，贴在身上的蛆娘会顺手咬一口试吃死皮
            if (player.isSleeping() || player.getDeltaMovement().horizontalDistanceSqr() < 0.0004) {
                if (++ownerIdleTicks >= 160 && tasteOwnerCooldown <= 0) {
                    tryTasteOwner(level, player);
                }
            } else {
                ownerIdleTicks = 0;
            }

            // 1. 无菌医用清创疗法（人工版 或 已洗干净的野生版）
            if (medicalCooldown <= 0 && (!isWild() || getCleanliness() >= 75)) {
                tryMedicalDebridement(level, player);
            }

            // 2. 没洗干净的野生蛆娘太早贴脸：轻微泥腥反胃
            if (isWild() && hasActiveFlies() && tickCount % 160 == 0 && !player.hasEffect(MobEffects.NAUSEA)) {
                player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 60, 0, true, false));
            }

            // 3. 头顶挂件：亡灵/腐肉雷达 + 发光浆果夜视
            if (slot == CLING_HEAD) {
                if (getFlavorType() == FLAVOR_GLOW && tickCount % 40 == 0) {
                    player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 240, 0, true, false));
                }
                if (radarCooldown <= 0) {
                    tickUndeadRadar(level, player);
                }
            }

            // 4. 背后挂件：活体自动垃圾处理器（自动吃背包腐肉/蜘蛛眼/毒马铃薯并产出营养凝胶与蛆娘丝！）
            if (slot == CLING_BACK && garbageDigestCooldown <= 0) {
                tickAutoGarbageDigester(level, player);
            }

            // 5. 抱大腿/膝枕：轻微撒娇护主，威慑靠近的亡灵生物
            if ((slot == CLING_LEFT_THIGH || slot == CLING_RIGHT_THIGH || slot == CLING_LAP) && tickCount % 30 == 0) {
                List<LivingEntity> undead = level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(3.5),
                        e -> e.isAlive() && e.is(EntityTypeTags.UNDEAD));
                for (LivingEntity u : undead) {
                    Vec3 away = u.position().subtract(player.position());
                    double len = Math.max(0.1, away.horizontalDistance());
                    u.setDeltaMovement(away.x / len * 0.25, 0.12, away.z / len * 0.25);
                    u.hurtMarked = true;
                }
            }

            // 6. 野生护卫飞虫（贴身时也会主动出击骚扰靠近主人的敌对生物！）
            if (isWild() && flySwarmCooldown <= 0) {
                tryWildFlySwarm(level, player);
            }

            // 7. 联动粉白蛔虫娘：双虫修罗场吃醋彩蛋！
            if (jealousyTriggerCooldown <= 0 && tickCount % 20 == 0) {
                checkAscarisJealousy(level, player);
            }
        } else if (host instanceof Zombie zombie) {
            tickZombieBackFeast(level, zombie);
        }
    }

    /** 蛆娘趴在僵尸身上（后背/头顶/双腿最多4只同时挂身）持续啃噬侵蚀血肉，僵尸无法反击直至变成骷髅！ */
    private void tickZombieBackFeast(ServerLevel level, Zombie zombie) {
        playTransientMood(MOOD_FEAST, 25);
        if (zombie.getTarget() == this) {
            zombie.setTarget(null);
        }
        if (zombie.getLastHurtByMob() == this) {
            zombie.setLastHurtByMob(null);
        }
        List<MaggotEntity> attached = getClingingMaggotsOn(level, zombie);
        boolean maggotMass = attached.size() >= 3;
        if (tickCount % 15 == 0) {
            int slowAmp = Math.min(3, Math.max(0, attached.size() - 1));
            zombie.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 35, slowAmp, false, true));
            for (Zombie other : level.getEntitiesOfClass(Zombie.class, zombie.getBoundingBox().inflate(6.0),
                    z -> z.getTarget() == this)) {
                other.setTarget(null);
            }
            // 蛆团发热效应（Maggot Mass）：3只以上高密度聚团代谢产热，升温至 42°C 帮周围主人驱散冻伤并冒热气！
            if (maggotMass) {
                level.sendParticles(ParticleTypes.CLOUD, zombie.getX(), zombie.getY() + 1.15, zombie.getZ(),
                        4, 0.35, 0.35, 0.35, 0.02);
                level.sendParticles(WARM_STEAM_DUST, zombie.getX(), zombie.getY() + 0.9, zombie.getZ(),
                        5, 0.35, 0.35, 0.35, 0.02);
                for (Player nearby : level.getEntitiesOfClass(Player.class, zombie.getBoundingBox().inflate(4.5))) {
                    if (nearby.getTicksFrozen() > 0) {
                        nearby.setTicksFrozen(0);
                    }
                }
            }
        }

        if (++zombieBiteTicker >= 16) {
            zombieBiteTicker = 0;
            zombie.invulnerableTime = 0; // 多只蛆娘从不同部位同时撕咬，不受单次无敌帧吞伤害
            float dmg = (isWild() ? 3.0f : 2.5f) + (maggotMass ? 1.5f : 0.0f);
            zombie.hurtServer(level, damageSources().mobAttack(this), dmg);
            if (zombie.getTarget() == this) {
                zombie.setTarget(null);
            }
            if (zombie.getLastHurtByMob() == this) {
                zombie.setLastHurtByMob(null);
            }
            setHunger(Math.min(100, getHunger() + 10));
            setStomachContent(STOMACH_ROT_GREEN, 260);
            this.heal(1.5f);
            addTailImpulse(0.32f);
            level.playSound(null, zombie.blockPosition(), JRSounds.MAGGOT_HOOK_SCRAPE,
                    SoundSource.NEUTRAL, 0.78f, 1.05f + random.nextFloat() * 0.2f);
            level.playSound(null, zombie.blockPosition(), JRSounds.MAGGOT_REGURGITATE,
                    SoundSource.NEUTRAL, 0.42f, 1.25f);
            // 肉眼可见的碎肉/腐汁喷溅特效
            double cy = zombie.getY() + zombie.getBbHeight() * 0.62;
            level.sendParticles(FLESH_GREEN_DUST, zombie.getX(), cy, zombie.getZ(), 7, 0.28, 0.28, 0.28, 0.04);
            level.sendParticles(FLESH_RED_DUST, zombie.getX(), cy, zombie.getZ(), 5, 0.24, 0.24, 0.24, 0.04);
            level.sendParticles(CREAM_DUST, getX(), getY() + 0.55, getZ(), 5, 0.22, 0.18, 0.22, 0.02);
            level.sendParticles(ParticleTypes.CRIT, zombie.getX(), zombie.getY() + zombie.getBbHeight() * 0.72,
                    zombie.getZ(), 4, 0.25, 0.2, 0.25, 0.04);

            if (zombie.isDeadOrDying()) {
                tryStripZombieToSkeleton(level, zombie);
            }
        }
    }

    public static List<MaggotEntity> getClingingMaggotsOn(ServerLevel level, LivingEntity host) {
        return level.getEntitiesOfClass(MaggotEntity.class, host.getBoundingBox().inflate(3.5),
                m -> m.isAlive() && m.isClinging() && m.getClingHostId() == host.getId());
    }

    public static int findFreeZombieClingSlot(ServerLevel level, Zombie zombie) {
        boolean[] occupied = new boolean[6];
        for (MaggotEntity m : getClingingMaggotsOn(level, zombie)) {
            int s = m.getClingSlot();
            if (s >= 1 && s < occupied.length) occupied[s] = true;
        }
        int[] order = {CLING_BACK, CLING_HEAD, CLING_LEFT_THIGH, CLING_RIGHT_THIGH};
        for (int s : order) {
            if (!occupied[s]) return s;
        }
        return CLING_NONE;
    }

    public static boolean hasMaggotOnBack(ServerLevel level, Zombie zombie) {
        return findFreeZombieClingSlot(level, zombie) == CLING_NONE;
    }

    public boolean attachToZombieBack(ServerLevel level, Zombie zombie) {
        int slot = findFreeZombieClingSlot(level, zombie);
        if (slot == CLING_NONE) return false;
        return attachToZombieSlot(level, zombie, slot);
    }

    public boolean attachToZombieSlot(ServerLevel level, Zombie zombie, int slot) {
        if (!zombie.isAlive() || slot == CLING_NONE) return false;
        if (!attachToHost(zombie, slot)) return false;
        this.zombieBiteTicker = switch (slot) {
            case CLING_BACK -> 12;
            case CLING_HEAD -> 8;
            case CLING_LEFT_THIGH -> 4;
            default -> 0;
        }; // 4 个部位错峰轮流撕咬
        this.packAttackTargetId = -1;
        this.packAttackTicks = 0;
        playTransientMood(MOOD_FEAST, 40);
        if (zombie.getTarget() == this) {
            zombie.setTarget(null);
        }
        level.playSound(null, zombie.blockPosition(), JRSounds.MAGGOT_HOOK_SCRAPE, SoundSource.NEUTRAL, 0.8f, 1.15f);
        level.sendParticles(FLY_SWARM_DUST, zombie.getX(), zombie.getY() + 1.2, zombie.getZ(), 10, 0.3, 0.25, 0.3, 0.03);
        rallySwarmToTarget(level, zombie);
        return true;
    }

    /** 招呼周围同伙一起集火进攻同一目标（前4只挂身啃食，其余在地面保龄球群殴！） */
    public int rallySwarmToTarget(ServerLevel level, LivingEntity target) {
        if (!target.isAlive()) return 0;
        List<MaggotEntity> sisters = level.getEntitiesOfClass(MaggotEntity.class, target.getBoundingBox().inflate(16.0),
                m -> m != this && m.isAlive() && !m.isClinging() && !m.isOrderedToSit()
                        && !m.isMovementLocked() && m.pupateTicks <= 0);
        int count = 0;
        for (MaggotEntity sister : sisters) {
            sister.packAttackTargetId = target.getId();
            sister.packAttackTicks = 180;
            sister.playTransientMood(MOOD_FEAST, 80);
            count++;
        }
        return count;
    }

    private void tickGroundInteractions(ServerLevel level) {
        // 医疗清创（在地面且靠近主人时也可触发）
        if (isTame() && medicalCooldown <= 0 && (!isWild() || getCleanliness() >= 75)
                && getOwner() instanceof Player owner && owner.level() == level && distanceToSqr(owner) <= 9.0) {
            tryMedicalDebridement(level, owner);
        }

        // 地面上的越界亲密：主人饥饿时扑过去强制反刍投喂；睡觉或挂机发呆久了顺手咬一口试吃死皮
        if (isTame() && !isOrderedToSit() && !isMovementLocked()
                && getOwner() instanceof Player owner && owner.level() == level && distanceToSqr(owner) <= 12.25) {
            if (regurgitateCooldown <= 0 && getHunger() >= 30 && !owner.isCreative() && !owner.isSpectator()
                    && owner.getFoodData().getFoodLevel() <= 8) {
                tryRegurgitationFeed(level, owner, false);
            }
            if (owner.isSleeping() || owner.getDeltaMovement().horizontalDistanceSqr() < 0.0004) {
                if (++ownerIdleTicks >= 160 && tasteOwnerCooldown <= 0) {
                    tryTasteOwner(level, owner);
                }
            } else {
                ownerIdleTicks = 0;
            }
        }

        // 刻板印象彩蛋 1：村民和猫咪看到没洗干净的野生蛆娘会捂鼻惊恐逃跑！
        if (isWild() && getCleanliness() < 75 && villagerFleeCooldown <= 0 && tickCount % 25 == 0) {
            List<Villager> villagers = level.getEntitiesOfClass(Villager.class, getBoundingBox().inflate(6.5), Entity::isAlive);
            List<Cat> cats = level.getEntitiesOfClass(Cat.class, getBoundingBox().inflate(6.5), Entity::isAlive);
            if (!villagers.isEmpty() || !cats.isEmpty()) {
                villagerFleeCooldown = 160;
                for (Villager v : villagers) {
                    Vec3 away = v.position().subtract(this.position()).multiply(1, 0, 1);
                    if (away.lengthSqr() < 0.01) away = new Vec3(1, 0, 0);
                    Vec3 dest = v.position().add(away.normalize().scale(7.0));
                    v.getNavigation().moveTo(dest.x, dest.y, dest.z, 0.72);
                    level.sendParticles(ParticleTypes.ANGRY_VILLAGER, v.getX(), v.getY() + 1.9, v.getZ(), 2, 0.2, 0.1, 0.2, 0.01);
                }
                for (Cat c : cats) {
                    Vec3 away = c.position().subtract(this.position()).multiply(1, 0, 1);
                    if (away.lengthSqr() < 0.01) away = new Vec3(1, 0, 0);
                    Vec3 dest = c.position().add(away.normalize().scale(6.5));
                    c.getNavigation().moveTo(dest.x, dest.y, dest.z, 1.3);
                }
                if (!villagers.isEmpty()) {
                    level.playSound(null, villagers.getFirst().blockPosition(), SoundEvents.VILLAGER_NO, SoundSource.NEUTRAL, 0.75f, 1.15f);
                } else {
                    level.playSound(null, cats.getFirst().blockPosition(), SoundEvents.CAT_HISS_BABY.value(), SoundSource.NEUTRAL, 0.7f, 1.0f);
                }
            }
        }

        // 刻板印象彩蛋 2：看到玩家手拿汤碗或蛋糕，扑过去从碗沿/蛋糕里探头
        if (bowlGagCooldown <= 0 && !isMovementLocked() && !isOrderedToSit() && tickCount % 18 == 0) {
            Player nearby = level.getNearestPlayer(this, 3.0);
            if (nearby != null && (isBowlOrCake(nearby.getMainHandItem()) || nearby.getMainHandItem().is(Items.BOWL))) {
                bowlGagCooldown = 260;
                Vec3 dir = nearby.position().subtract(this.position()).multiply(1, 0, 1);
                if (dir.lengthSqr() > 0.01) {
                    dir = dir.normalize().scale(0.32);
                    setDeltaMovement(dir.x, 0.36, dir.z);
                    hurtMarked = true;
                }
                playTransientPose(MaggotPoseState.HAPPY, 44);
                playTransientMood(MOOD_FEAST, 48);
                addTailImpulse(0.7f);
                level.playSound(null, blockPosition(), JRSounds.MAGGOT_PURE_CHIME, SoundSource.NEUTRAL, 0.55f, 1.35f);
            }
        }

        // 野生蛆娘战斗护主（护卫飞虫 + 智能翻坡保龄球冲撞亡灵；先校验可达性，避免冲向地下洞穴/墙后怪物卡住）
        if (isWild() && isTame() && getOwner() instanceof Player owner && owner.level() == level && distanceToSqr(owner) <= 144.0) {
            if (flySwarmCooldown <= 0) {
                tryWildFlySwarm(level, owner);
            }
            if (rollTicks <= 0 && !isOrderedToSit() && !isMovementLocked() && tickCount % 20 == 0) {
                List<LivingEntity> threats = level.getEntitiesOfClass(LivingEntity.class, owner.getBoundingBox().inflate(6.0),
                        e -> e.isAlive() && !isEntityUnreachable(e) && (e instanceof Enemy || e.is(EntityTypeTags.UNDEAD)));
                threats.sort(Comparator.comparingDouble(this::distanceToSqr));
                LivingEntity chosen = null;
                Path chosenPath = null;
                int checked = 0;
                for (LivingEntity candidate : threats) {
                    if (++checked > 4) break;
                    if (isEntityDirectlyReachable(candidate, 2.35, 1.5)) {
                        chosen = candidate;
                        break;
                    }
                    Path p = createReachablePathToEntity(candidate, 2.35, 1.5);
                    if (p != null) {
                        chosen = candidate;
                        chosenPath = p;
                        break;
                    }
                    if (canEvaluateGroundPath()) {
                        markEntityUnreachable(candidate, 100);
                    }
                }
                if (chosen != null) {
                    if (chosen instanceof Zombie zombie && !hasMaggotOnBack(level, zombie)) {
                        if (this.distanceToSqr(zombie) <= 5.29
                                && Math.abs(zombie.getY() - this.getY()) <= 1.6
                                && hasDirectSightTo(zombie.getBoundingBox().getCenter())) {
                            attachToZombieBack(level, zombie);
                        } else if (chosenPath != null) {
                            this.getNavigation().moveTo(chosenPath, 1.28);
                        }
                    } else if (isDirectRollPathClear(chosen.position())) {
                        Vec3 dir = chosen.position().subtract(this.position()).multiply(1, 0, 1);
                        double dy = chosen.getY() - this.getY();
                        if (dir.lengthSqr() > 0.04) {
                            startBowlingRoll(dir.normalize().scale(0.55), 24);
                            if (dy > 0.35 && this.onGround()) {
                                this.setDeltaMovement(this.getDeltaMovement().x, 0.42, this.getDeltaMovement().z);
                                this.hurtMarked = true;
                            }
                        }
                    } else if (chosenPath != null) {
                        this.getNavigation().moveTo(chosenPath, 1.28);
                    }
                }
            }
        }

        // 通用爬坡兜底：常规移动撞到 1 格可翻越方块/堆肥桶沿时顺手轻跳翻上去（跳过栅栏/高墙并带冷却，避免贴墙原地疯跳）
        if (stepJumpCooldown <= 0 && !isClinging() && !isOrderedToSit() && !isMovementLocked()
                && this.horizontalCollision && this.onGround()
                && (this.getNavigation().isInProgress() || this.getDeltaMovement().horizontalDistanceSqr() > 0.001)) {
            Vec3 look = this.getLookAngle().multiply(1, 0, 1);
            if (look.lengthSqr() > 0.01) {
                Vec3 n = look.normalize();
                BlockPos ahead = BlockPos.containing(getX() + n.x * 0.65, getY() + 0.1, getZ() + n.z * 0.65);
                VoxelShape lowShape = level.getBlockState(ahead).getCollisionShape(level, ahead);
                boolean climbableStep = !lowShape.isEmpty() && lowShape.max(net.minecraft.core.Direction.Axis.Y) <= 1.05;
                boolean upperFree = level.getBlockState(ahead.above()).getCollisionShape(level, ahead.above()).isEmpty();
                if (climbableStep && upperFree) {
                    this.jumpFromGround();
                    this.stepJumpCooldown = 12;
                }
            }
        }

        // 深夜床边凝视彩蛋：主人睡觉时悄悄爬到床边歪头死盯（若房门关闭/楼层隔绝够不到，则不再贴墙卡住）
        if (isTame() && !isOrderedToSit() && !isMovementLocked() && pupateTicks <= 0
                && getOwner() instanceof Player owner && owner.level() == level
                && owner.isSleeping() && distanceToSqr(owner) <= 196.0) {
            if (distanceToSqr(owner) > 4.5) {
                if (bedStareRepathCooldown <= 0 && !isEntityUnreachable(owner) && canEvaluateGroundPath()) {
                    bedStareRepathCooldown = 16;
                    Path path = createReachablePathToEntity(owner, 2.3, 1.5);
                    if (path != null) {
                        this.getNavigation().moveTo(path, 0.9);
                    } else {
                        markEntityUnreachable(owner, 120);
                        this.getNavigation().stop();
                    }
                }
            } else {
                this.getNavigation().stop();
                this.getLookControl().setLookAt(owner, 30.0f, 30.0f);
                playTransientMood(MOOD_CREEPY_STARE, 40);
                if (bedStareCooldown <= 0) {
                    bedStareCooldown = 1200;
                    level.playSound(null, blockPosition(), JRSounds.MAGGOT_PURE_CHIME, SoundSource.NEUTRAL, 0.5f, 0.92f);
                    if (owner instanceof ServerPlayer sp) {
                        sp.sendOverlayMessage(Component.literal("§7床边静悄悄的。她歪着头盯着你的呼吸：「……睡吧，要是夜里哪块肉冷掉了，我会替你收好的。」"));
                    }
                }
            }
        }

        // 野生蛆娘拾荒报恩：在泥土/草地/泥巴上刨出小宝藏，乖乖收进自己的小背包（不再满地乱丢杂物！）
        if (isWild() && isTame() && !isOrderedToSit() && scavengeCooldown <= 0
                && getOwner() instanceof Player owner && owner.level() == level && distanceToSqr(owner) <= 100.0) {
            BlockState below = level.getBlockState(blockPosition().below());
            if (below.is(BlockTags.DIRT) || below.is(Blocks.MUD) || below.is(Blocks.GRASS_BLOCK)) {
                scavengeCooldown = 900 + random.nextInt(500);
                ItemStack gift = pickWildScavengeGift();
                ItemStack leftover = storeInBackpack(level, gift, false);
                if (leftover.getCount() < gift.getCount()) {
                    playTransientPose(MaggotPoseState.HAPPY, 36);
                    level.sendParticles(MUD_DUST, getX(), getY() + 0.3, getZ(), 8, 0.3, 0.15, 0.3, 0.03);
                    level.playSound(null, blockPosition(), SoundEvents.BUNDLE_INSERT, SoundSource.NEUTRAL, 0.55f, 1.25f);
                } else {
                    // 小背包已经装满：安静跳过拾荒，绝不往地上乱丢垃圾
                    scavengeCooldown = 1200;
                }
            } else {
                scavengeCooldown = 160;
            }
        }

        // 人工粉白蛆娘 × 野生灰白蛆娘 同框交友彩蛋！
        if (socialCooldown <= 0 && !isMovementLocked() && tickCount % 40 == 0) {
            List<MaggotEntity> friends = level.getEntitiesOfClass(MaggotEntity.class, getBoundingBox().inflate(4.5),
                    other -> other != this && other.isAlive() && !other.isClinging() && other.getVariant() != this.getVariant());
            if (!friends.isEmpty()) {
                MaggotEntity other = friends.getFirst();
                socialCooldown = 500;
                other.socialCooldown = 500;
                this.getLookControl().setLookAt(other, 30.0f, 30.0f);
                other.getLookControl().setLookAt(this, 30.0f, 30.0f);
                this.playTransientPose(MaggotPoseState.HAPPY, 44);
                other.playTransientPose(MaggotPoseState.HAPPY, 44);
                level.sendParticles(ParticleTypes.HEART,
                        (getX() + other.getX()) * 0.5, getY() + 1.0, (getZ() + other.getZ()) * 0.5,
                        6, 0.35, 0.25, 0.35, 0.02);
                level.playSound(null, blockPosition(), JRSounds.MAGGOT_PURE_CHIME, SoundSource.NEUTRAL, 0.45f, 1.35f);
            }
        }
    }

    private ItemStack pickWildScavengeGift() {
        int roll = random.nextInt(100);
        if (roll < 22) return new ItemStack(Items.OAK_LEAVES, 1); // 她觉得最软的枯叶床！
        if (roll < 42) return new ItemStack(Items.ROTTEN_FLESH, 2 + random.nextInt(2)); // 腐肉花束
        if (roll < 57) return new ItemStack(Items.BONE, 1);
        if (roll < 72) return new ItemStack(Items.SPIDER_EYE, 1 + random.nextInt(2));
        if (roll < 84) return new ItemStack(Items.IRON_NUGGET, 2 + random.nextInt(3));
        if (roll < 94) return new ItemStack(Items.GLOW_BERRIES, 1 + random.nextInt(2));
        if (roll < 98) return new ItemStack(Items.ZOMBIE_HEAD, 1); // 最浪漫的枕头！
        return new ItemStack(Items.EMERALD, 1);
    }

    /** 越界亲密：口对口强行反刍温热预消化肉泥喂给饥饿主人（带湿黏反刍音、糊屏黏膜 HUD 与反胃） */
    public boolean tryRegurgitationFeed(ServerLevel level, Player player, boolean force) {
        if (!force && (regurgitateCooldown > 0 || getHunger() < 30)) {
            return false;
        }
        regurgitateCooldown = 360;
        setHunger(Math.max(10, getHunger() - 20));
        setStomachContent(STOMACH_SWEET_PINK, 180);
        playTransientMood(MOOD_FEAST, 55);
        addTailImpulse(0.75f);
        if (!isClinging()) {
            Vec3 hop = player.position().subtract(this.position()).multiply(1, 0, 1);
            if (hop.lengthSqr() > 0.01) {
                hop = hop.normalize().scale(0.32);
                setDeltaMovement(hop.x, 0.34, hop.z);
                hurtMarked = true;
            }
        }
        player.getFoodData().eat(6, 0.7f);
        player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 65, 0, true, false));
        level.playSound(null, player.blockPosition(), JRSounds.MAGGOT_REGURGITATE, SoundSource.NEUTRAL, 0.95f, 1.02f);
        level.playSound(null, player.blockPosition(), JRSounds.MAGGOT_PURE_CHIME, SoundSource.NEUTRAL, 0.45f, 1.15f);
        level.sendParticles(PINK_DUST, player.getX(), player.getEyeY() - 0.15, player.getZ(), 10, 0.25, 0.18, 0.25, 0.03);
        level.sendParticles(CREAM_DUST, player.getX(), player.getEyeY() - 0.15, player.getZ(), 8, 0.22, 0.15, 0.22, 0.02);
        if (player instanceof ServerPlayer sp) {
            ServerPlayNetworking.send(sp, new MaggotVisualEventPayload(
                    MaggotVisualEventPayload.EVENT_REGURGITATE_SPLASH, getId(), 68, isWild() ? 1 : 0));
            sp.sendOverlayMessage(Component.literal("§d她凑近吻住你的唇角，把温热黏稠的肉泥推进来：「别吐出来呀……主人太久没吃会干掉的，我已经帮你嚼得碎碎的了。」"));
        }
        return true;
    }

    /** 越界亲密：主人睡觉或站着发呆太久时，偷偷啃一口试吃死皮（真扣 1 血后再奶回 2 血，伴随暗红微闪 HUD！） */
    public boolean tryTasteOwner(ServerLevel level, Player player) {
        tasteOwnerCooldown = 500;
        ownerIdleTicks = 0;
        playTransientMood(MOOD_CREEPY_STARE, 60);
        setStomachContent(STOMACH_FLESH_RED, 220);
        addTailImpulse(0.45f);
        if (player.getHealth() > 4.0f && !player.getAbilities().invulnerable
                && player.hurtServer(level, damageSources().cactus(), 1.0f)) {
            delayedHealOwnerTicks = 8;
        }
        level.playSound(null, player.blockPosition(), JRSounds.MAGGOT_HOOK_SCRAPE, SoundSource.NEUTRAL, 0.72f, 1.25f);
        level.playSound(null, player.blockPosition(), JRSounds.MAGGOT_PURE_CHIME, SoundSource.NEUTRAL, 0.45f, 1.18f);
        level.sendParticles(FLESH_RED_DUST, player.getX(), player.getY() + 0.9, player.getZ(), 5, 0.22, 0.18, 0.22, 0.02);
        level.sendParticles(PINK_DUST, player.getX(), player.getY() + 0.9, player.getZ(), 6, 0.25, 0.2, 0.25, 0.02);
        if (player instanceof ServerPlayer sp) {
            ServerPlayNetworking.send(sp, new MaggotVisualEventPayload(
                    MaggotVisualEventPayload.EVENT_TASTE_BITE, getId(), 26, 0));
            sp.sendOverlayMessage(Component.literal("§7……轻轻的一声细刮。她舔去嘴边一点微红，乖乖看着你：「主人站着不动的时候，差点以为已经冷掉了……刚才那口好甜呀。」"));
        }
        return true;
    }

    /** 活体排卵彩蛋：巨型肥尾消化期结束时，从尾尖啵叽产出一颗温热的「无菌粉白蛆卵」（已驯服优先收入小背包） */
    public void tryLayMaggotEgg(ServerLevel level) {
        eggLayCooldown = 1800;
        ItemStack egg = new ItemStack(JRItems.Companion.getMAGGOT_EGG(), 1);
        boolean storedInBag = false;
        if (isTame()) {
            ItemStack leftover = storeInBackpack(level, egg, true);
            storedInBag = leftover.isEmpty();
        } else {
            this.spawnAtLocation(level, egg, 0.25f);
        }
        addTailImpulse(0.8f);
        setStomachContent(STOMACH_EMPTY, 0);
        playTransientPose(MaggotPoseState.HAPPY, 36);
        level.playSound(null, blockPosition(), JRSounds.MAGGOT_REGURGITATE, SoundSource.NEUTRAL, 0.75f, 1.18f);
        level.playSound(null, blockPosition(), JRSounds.MAGGOT_PURE_CHIME, SoundSource.NEUTRAL, 0.65f, 1.25f);
        level.sendParticles(PINK_DUST, getX(), getY() + 0.5, getZ(), 14, 0.35, 0.25, 0.35, 0.03);
        level.sendParticles(CREAM_DUST, getX(), getY() + 0.5, getZ(), 10, 0.3, 0.2, 0.3, 0.03);
        for (Player nearby : level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(12.0))) {
            if (nearby instanceof ServerPlayer sp) {
                sp.sendOverlayMessage(Component.literal(storedInBag
                        ? "§d肥尾微微抽搐着缩回，她把一枚还带着体温的「无菌粉白蛆卵」悄悄收进了小背包里：「……里面也有心跳哦，主人。」"
                        : "§d肥尾微微抽搐着缩回，尾尖滑出一枚还带着体温、轻轻搏动的「无菌粉白蛆卵」：「……它里面也有心跳哦，主人。」"));
            }
        }
    }

    /** 猎奇反差：把被啃死的僵尸直接剥肉脱骨成一具发抖的骷髅！ */
    public void tryStripZombieToSkeleton(ServerLevel level, Zombie zombie) {
        if (zombie.isRemoved()) return;
        List<MaggotEntity> swarm = getClingingMaggotsOn(level, zombie);
        int swarmCount = Math.max(1, swarm.size());
        for (MaggotEntity m : swarm) {
            m.detachFromHost(true);
            m.setHunger(100);
            m.heal(4.0f);
            m.addTailImpulse(0.7f);
            m.playTransientMood(MOOD_FEAST, 65);
            m.triggerHyperBloat(level, 300);
            m.packAttackTicks = 0;
            m.packAttackTargetId = -1;
        }
        // 让周围正在围殴这只僵尸的地上同伴也停止本轮冲锋，给新生成的发抖骷髅留出演出时间
        for (MaggotEntity nearby : level.getEntitiesOfClass(MaggotEntity.class, zombie.getBoundingBox().inflate(10.0),
                m -> m.isAlive() && m.packAttackTargetId == zombie.getId())) {
            nearby.packAttackTicks = 0;
            nearby.packAttackTargetId = -1;
            nearby.rollTicks = 0;
            nearby.playTransientPose(MaggotPoseState.HAPPY, 36);
        }

        Skeleton skeleton = EntityType.SKELETON.create(level, EntitySpawnReason.CONVERSION);
        if (skeleton != null) {
            skeleton.setPos(zombie.getX(), zombie.getY(), zombie.getZ());
            skeleton.setYRot(zombie.getYRot());
            skeleton.setXRot(zombie.getXRot());
            skeleton.setHealth(skeleton.getMaxHealth());
            skeleton.invulnerableTime = 40; // 刚脱骨转化时 2 秒保护，让发抖骷髅完整露脸
            skeleton.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 90, 2, false, true));
            skeleton.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 120, 1, false, true));
            zombie.discard();
            level.addFreshEntity(skeleton);
        } else {
            zombie.discard();
        }
        setHunger(100);
        setStomachContent(STOMACH_ROT_GREEN, 320);
        this.heal(4.0f);
        addTailImpulse(0.75f);
        playTransientMood(MOOD_FEAST, 65);
        triggerHyperBloat(level, 300);
        level.playSound(null, blockPosition(), JRSounds.MAGGOT_HOOK_SCRAPE, SoundSource.NEUTRAL, 0.9f, 0.95f);
        level.playSound(null, blockPosition(), SoundEvents.SKELETON_HURT, SoundSource.NEUTRAL, 0.85f, 1.3f);
        level.playSound(null, blockPosition(), JRSounds.MAGGOT_PURE_CHIME, SoundSource.NEUTRAL, 0.55f, 1.2f);
        level.sendParticles(FLESH_GREEN_DUST, zombie.getX(), zombie.getY() + 0.9, zombie.getZ(), 16, 0.45, 0.4, 0.45, 0.05);
        level.sendParticles(CREAM_DUST, getX(), getY() + 0.65, getZ(), 20, 0.45, 0.35, 0.45, 0.05);
        level.sendParticles(ParticleTypes.HEART, getX(), getY() + 1.0, getZ(), 6, 0.3, 0.25, 0.3, 0.02);
        for (Player nearby : level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(14.0))) {
            if (nearby instanceof ServerPlayer sp) {
                sp.sendOverlayMessage(Component.literal(swarmCount >= 2
                        ? "§d" + swarmCount + " 只蛆娘转眼间把僵尸剃得只剩一具发抖的白骨，随后齐刷刷擦净嘴角朝你笑起来♡"
                        : "§d几声湿润的细刮后，僵尸的肉被剥得一干二净——她鼓着半透明的肥尾歪头冲你微笑：「吃干净了，没有浪费哦♡」"));
            }
        }
    }

    /** 主动进入开饭冲锋姿态，并呼唤周围蛆娘军团一起扑向目标 */
    public boolean triggerFeastCharge(ServerLevel level, double radius) {
        playTransientMood(MOOD_FEAST, 70);
        List<LivingEntity> threats = level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(radius),
                e -> e != this && e != getOwner() && e.isAlive() && (e instanceof Zombie || e.is(EntityTypeTags.UNDEAD) || e instanceof Enemy));
        if (threats.isEmpty()) return false;
        LivingEntity target = threats.getFirst();
        rallySwarmToTarget(level, target);
        if (target instanceof Zombie zombie) {
            int freeSlot = findFreeZombieClingSlot(level, zombie);
            if (freeSlot != CLING_NONE) {
                if (this.distanceToSqr(zombie) <= 16.0) {
                    return attachToZombieSlot(level, zombie, freeSlot);
                }
                this.packAttackTargetId = zombie.getId();
                this.packAttackTicks = 180;
                this.getNavigation().moveTo(zombie, 1.35);
                return true;
            }
        }
        Vec3 dir = target.position().subtract(this.position()).multiply(1, 0, 1);
        if (dir.lengthSqr() < 0.01) dir = new Vec3(1, 0, 0);
        startBowlingRoll(dir.normalize().scale(0.66), 30);
        return true;
    }

    /** 无菌医用清创疗法：舔净主人的中毒/凋零/饥饿/虚弱并轻度回血 */
    public boolean tryMedicalDebridement(ServerLevel level, Player player) {
        boolean curedBadEffect = false;
        if (player.hasEffect(MobEffects.POISON)) {
            player.removeEffect(MobEffects.POISON);
            curedBadEffect = true;
        } else if (player.hasEffect(MobEffects.WITHER)) {
            player.removeEffect(MobEffects.WITHER);
            curedBadEffect = true;
        } else if (player.hasEffect(MobEffects.HUNGER)) {
            player.removeEffect(MobEffects.HUNGER);
            curedBadEffect = true;
        } else if (player.hasEffect(MobEffects.WEAKNESS)) {
            player.removeEffect(MobEffects.WEAKNESS);
            curedBadEffect = true;
        }
        boolean healed = false;
        if (player.getHealth() < player.getMaxHealth() * 0.85f) {
            player.heal(isWild() ? 1.5f : 2.0f);
            healed = true;
        }
        if (!curedBadEffect && !healed) {
            return false;
        }
        medicalCooldown = isWild() ? 140 : 110;
        setHunger(Math.min(100, getHunger() + 6));
        setStomachContent(STOMACH_FLESH_RED, 240);
        addTailImpulse(0.28f);
        playTransientMood(MOOD_FEAST, 45);
        level.sendParticles(FLESH_RED_DUST, player.getX(), player.getY() + 1.05, player.getZ(), 5, 0.3, 0.25, 0.3, 0.02);
        level.sendParticles(PINK_DUST, player.getX(), player.getY() + 1.1, player.getZ(), 8, 0.35, 0.3, 0.35, 0.02);
        level.sendParticles(ParticleTypes.HEART, getX(), getY() + 0.9, getZ(), 3, 0.25, 0.2, 0.25, 0.01);
        level.playSound(null, player.blockPosition(), JRSounds.MAGGOT_HOOK_SCRAPE, SoundSource.NEUTRAL, 0.7f, 1.25f);
        boolean nonSterileArtificial = !isWild() && getCleanliness() < 60;
        if (nonSterileArtificial) {
            player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 50, 0, true, false));
        }
        // 启动持续 4.5 秒的「创口寄居清创」会话：若在地面则直接扑上玩家胸口/伤口贴附进食！
        attachForWoundDebridement(player);
        this.woundDebrideTicks = 90;
        this.woundDebrideTargetId = player.getId();
        this.woundDebrideNonSterile = nonSterileArtificial;
        sendWoundHudPulse(player, 90, true, nonSterileArtificial);
        return true;
    }

    /** 主动为指定玩家演示一次「创口寄居清创 · 扑身舔伤口 + 活体血条」演出 */
    public void triggerWoundDebridementShowcase(ServerLevel level, Player player) {
        attachForWoundDebridement(player);
        this.woundDebrideTicks = 100;
        this.woundDebrideTargetId = player.getId();
        this.woundDebrideNonSterile = !isWild() && getCleanliness() < 60;
        setStomachContent(STOMACH_FLESH_RED, 240);
        playTransientMood(MOOD_FEAST, 45);
        level.playSound(null, player.blockPosition(), JRSounds.MAGGOT_HOOK_SCRAPE, SoundSource.NEUTRAL, 0.75f, 1.2f);
        sendWoundHudPulse(player, 100, true, this.woundDebrideNonSterile);
        if (player instanceof ServerPlayer sp) {
            sp.sendOverlayMessage(Component.literal("§d细碎湿软的触感贴上你的伤口：「……别动哦，人家只啃掉已经坏死的那一层。」"));
        }
    }

    private void syncHeadlessVisionHud(ServerLevel level, ServerPlayer player) {
        LivingEntity nearest = null;
        double bestDistSq = 18.0 * 18.0;
        for (LivingEntity mob : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(18.0),
                e -> e != this && e != player && e.isAlive())) {
            double d = mob.distanceToSqr(player);
            if (d < bestDistSq) {
                bestDistSq = d;
                nearest = mob;
            }
        }
        int type = MaggotVisualEventPayload.HEADLESS_TARGET_NONE;
        int dist = 0;
        if (nearest != null) {
            dist = Mth.clamp((int) Math.round(Math.sqrt(bestDistSq)), 1, 99);
            var et = nearest.getType();
            if (et == EntityType.SKELETON || et == EntityType.WITHER_SKELETON || et == EntityType.STRAY) {
                type = MaggotVisualEventPayload.HEADLESS_TARGET_DRY_BONE;
            } else if (nearest.is(EntityTypeTags.UNDEAD)) {
                type = MaggotVisualEventPayload.HEADLESS_TARGET_ROTTEN;
            } else {
                type = MaggotVisualEventPayload.HEADLESS_TARGET_FRESH;
            }
        }
        sentHeadlessVision = true;
        int packed = (dist & 0xFF) | ((type & 0xF) << 8);
        ServerPlayNetworking.send(player, new MaggotVisualEventPayload(
                MaggotVisualEventPayload.EVENT_HEADLESS_VISION, getId(), 1, packed));
    }

    /** 背后挂件自动吞食主人背包里的腐烂垃圾，消化产出营养凝胶或蛆娘丝 */
    public boolean tickAutoGarbageDigester(ServerLevel level, Player player) {
        garbageDigestCooldown = 90;
        var inv = player.getInventory();
        int foundSlot = -1;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack st = inv.getItem(i);
            if (!st.isEmpty() && isGarbageFood(st)) {
                foundSlot = i;
                break;
            }
        }
        if (foundSlot < 0) return false;
        ItemStack stack = inv.getItem(foundSlot);
        String eatenName = stack.getHoverName().getString();
        stack.shrink(1);
        setHunger(Math.min(100, getHunger() + 14));
        setStomachContent(STOMACH_ROT_GREEN, 220);
        this.heal(2.0f);
        addTailImpulse(0.32f);
        playTransientMood(MOOD_FEAST, 35);
        level.playSound(null, blockPosition(), JRSounds.MAGGOT_HOOK_SCRAPE, SoundSource.NEUTRAL, 0.52f, 1.3f);
        level.playSound(null, blockPosition(), JRSounds.MAGGOT_REGURGITATE, SoundSource.NEUTRAL, 0.5f, 1.25f);
        level.sendParticles(CREAM_DUST, getX(), getY() + 0.6, getZ(), 6, 0.25, 0.2, 0.25, 0.02);

        digestionPoints++;
        if (digestionPoints >= 3) {
            digestionPoints = 0;
            ItemStack reward = random.nextFloat() < 0.62f
                    ? new ItemStack(JRItems.Companion.getMAGGOT_NUTRIENT_GEL(), 1)
                    : new ItemStack(JRItems.Companion.getMAGGOT_SILK(), 1);
            // 优先收进蛆娘自己的小背包，装满后再尝试塞给主人背包，最后才掉落，彻底告别满地杂物
            ItemStack leftover = storeInBackpack(level, reward, false);
            if (!leftover.isEmpty() && !inv.add(leftover)) {
                player.spawnAtLocation(level, leftover, 0.25f);
            }
            level.sendParticles(PINK_DUST, getX(), getY() + 0.7, getZ(), 8, 0.3, 0.2, 0.3, 0.02);
        }
        return true;
    }

    /** 头顶挂件：探测周围亡灵目标（发光描边 + 微铃声，不刷屏文字） */
    private void tickUndeadRadar(ServerLevel level, Player player) {
        radarCooldown = 160;
        List<LivingEntity> undead = level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(18.0),
                e -> e.isAlive() && e.is(EntityTypeTags.UNDEAD));
        if (undead.isEmpty()) return;
        LivingEntity nearest = undead.getFirst();
        nearest.addEffect(new MobEffectInstance(MobEffects.GLOWING, 80, 0, true, false));
        level.playSound(null, blockPosition(), JRSounds.MAGGOT_PURE_CHIME, SoundSource.NEUTRAL, 0.35f, 1.25f);
        level.sendParticles(PINK_DUST, getX(), getY() + 1.0, getZ(), 5, 0.2, 0.15, 0.2, 0.02);
    }

    /** 野生蛆娘 3 只盘旋飞虫护卫出击 */
    public boolean tryWildFlySwarm(ServerLevel level, LivingEntity protectedTarget) {
        List<LivingEntity> enemies = level.getEntitiesOfClass(LivingEntity.class, protectedTarget.getBoundingBox().inflate(6.5),
                e -> e != this && e != protectedTarget && e.isAlive() && e instanceof Enemy);
        if (enemies.isEmpty()) return false;
        LivingEntity enemy = enemies.getFirst();
        flySwarmCooldown = 95;
        enemy.addEffect(new MobEffectInstance(MobEffects.POISON, 80, 0, false, true));
        enemy.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 1, false, true));
        enemy.hurtServer(level, damageSources().mobAttack(this), 2.5f);
        level.playSound(null, enemy.blockPosition(), SoundEvents.BEE_LOOP_AGGRESSIVE, SoundSource.NEUTRAL, 0.55f, 1.45f);
        for (int i = 0; i < 12; i++) {
            double ang = i * 0.6;
            level.sendParticles(FLY_SWARM_DUST,
                    enemy.getX() + Math.cos(ang) * 0.6,
                    enemy.getY() + 0.6 + (i % 3) * 0.3,
                    enemy.getZ() + Math.sin(ang) * 0.6,
                    1, 0.05, 0.05, 0.05, 0.02);
        }
        return true;
    }

    /** 双虫修罗场联动：蛔虫娘吃醋盯梢 -> 蛆娘突然两眼放光把病娇姐姐当成“粉白大面条”扑上去啃一口！ */
    private void checkAscarisJealousy(ServerLevel level, Player owner) {
        List<AscarisEntity> ascarisList = level.getEntitiesOfClass(AscarisEntity.class, owner.getBoundingBox().inflate(9.0),
                a -> a.isAlive() && a.isTame() && a.isOwnedBy(owner));
        if (ascarisList.isEmpty()) return;
        AscarisEntity ascaris = ascarisList.getFirst();
        jealousyTriggerCooldown = 420;
        if (!nextJealousyBite && ascaris.getPoseState() != AscarisPoseState.YANDERE_STARE) {
            nextJealousyBite = true;
            ascaris.setObsession(Math.min(100, ascaris.getObsession() + 4));
            if (!ascaris.isMovementLocked()) {
                ascaris.playTransientPose(AscarisPoseState.YANDERE_STARE, 50);
            }
            level.sendParticles(ParticleTypes.ANGRY_VILLAGER, ascaris.getX(), ascaris.getY() + 1.35, ascaris.getZ(), 3, 0.25, 0.15, 0.25, 0.01);
            level.sendParticles(ParticleTypes.HEART, getX(), getY() + 0.8, getZ(), 3, 0.2, 0.15, 0.2, 0.01);
        } else {
            nextJealousyBite = false;
            playTransientMood(MOOD_FEAST, 60);
            addTailImpulse(0.55f);
            ascaris.playTransientPose(AscarisPoseState.CURL_UP, 70);
            level.playSound(null, ascaris.blockPosition(), JRSounds.MAGGOT_HOOK_SCRAPE, SoundSource.NEUTRAL, 0.65f, 1.25f);
            level.sendParticles(PINK_DUST, ascaris.getX(), ascaris.getY() + 0.9, ascaris.getZ(), 10, 0.3, 0.25, 0.3, 0.03);
        }
    }

    // ===== 玩家交互 =====

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        // 0. 正在锅里/煎锅/案板上活体烹煮时：空手可捞出营救、撒调味料、或砧板一刀活造刺身
        if (this.isBeingCooked()) {
            return MaggotCookingController.handleInteractWhileCooking(this, player, hand, stack);
        }

        // 0.5. 潜行 + 空碗右键：活捉进「活体碗装蛆娘」，可直接倒入任意热锅/农夫乐事厨具！
        if ((player.isCrouching() || player.isShiftKeyDown()) && stack.is(Items.BOWL)) {
            if (!level().isClientSide()) {
                return MaggotCookingController.captureIntoLiveBowl((ServerLevel) level(), this, player, hand, stack);
            }
            return InteractionResult.SUCCESS;
        }

        // 0.6. 手持「蛆娘群收纳罐」右键单只蛆娘：直接收入罐中方便批量管理！
        if (stack.getItem() instanceof MaggotSwarmJarItem) {
            if (!level().isClientSide() && level() instanceof ServerLevel sl) {
                return MaggotSwarmJarItem.captureSingle(sl, stack, this, player);
            }
            return InteractionResult.SUCCESS;
        }

        // 1. 驱虫药恐惧彩蛋
        if (isDewormer(stack)) {
            if (!level().isClientSide()) {
                ServerLevel sl = (ServerLevel) level();
                Vec3 away = this.position().subtract(player.position()).multiply(1, 0, 1);
                if (away.lengthSqr() < 0.01) away = new Vec3(1, 0, 0);
                startBowlingRoll(away.normalize().scale(0.45), 30);
                sl.playSound(null, blockPosition(), SoundEvents.SLIME_SQUISH_SMALL, SoundSource.NEUTRAL, 0.8f, 1.55f);
            }
            return InteractionResult.SUCCESS;
        }

        // 2. 海绵 / 水桶：洗香香互动！
        if (stack.is(Items.SPONGE) || stack.is(Items.WET_SPONGE) || stack.is(Items.WATER_BUCKET)) {
            if (!level().isClientSide()) {
                washClean((ServerLevel) level(), player);
            }
            return InteractionResult.SUCCESS;
        }

        // 3. 粉红蝴蝶结铃铛：把洗干净的野生蛆娘打扮成人工粉白小公主（可逆？仅装饰升华！）
        if (stack.is(JRItems.Companion.getMAGGOT_BEAUTY_BOW())) {
            if (!level().isClientSide()) {
                ServerLevel sl = (ServerLevel) level();
                if (!isWild()) {
                    playTransientPose(MaggotPoseState.HAPPY, 40);
                    return InteractionResult.SUCCESS;
                }
                if (!isTame() || getCleanliness() < 75) {
                    if (player instanceof ServerPlayer sp) {
                        sp.sendOverlayMessage(Component.literal("§e请先驯服野生蛆娘，并用海绵帮她洗香香后再戴蝴蝶结铃铛哦！"));
                    }
                    return InteractionResult.SUCCESS;
                }
                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                }
                setVariant(VARIANT_ARTIFICIAL);
                setCleanliness(100);
                applyVariantAttributes();
                playTransientPose(MaggotPoseState.HAPPY, 60);
                sl.playSound(null, blockPosition(), JRSounds.MAGGOT_PURE_CHIME, SoundSource.NEUTRAL, 0.85f, 1.28f);
                sl.sendParticles(PINK_DUST, getX(), getY() + 0.7, getZ(), 24, 0.45, 0.45, 0.45, 0.05);
                sl.sendParticles(ParticleTypes.HEART, getX(), getY() + 1.0, getZ(), 10, 0.4, 0.3, 0.4, 0.03);
                if (player instanceof ServerPlayer sp) {
                    sp.sendSystemMessage(Component.literal("§d✦ 野生蛆娘换上了粉红蝴蝶结与金色小铃铛，华丽变身为干干净净的粉白蛆娘~♡"));
                }
            }
            return InteractionResult.SUCCESS;
        }

        // 4. 喂食（甜食 / 腐肉垃圾 / 营养凝胶 / 紫颂果）
        if (isLikedTreat(stack)) {
            if (!level().isClientSide()) {
                handleFeed((ServerLevel) level(), player, stack);
            }
            return InteractionResult.SUCCESS;
        }

        // 4.5. 老板加菜互动（手持汤/炖菜/蛋糕右键）
        if (isBowlOrCake(stack) || stack.is(Items.BOWL)) {
            if (!level().isClientSide()) {
                ServerLevel sl = (ServerLevel) level();
                playTransientPose(MaggotPoseState.HAPPY, 48);
                playTransientMood(MOOD_FEAST, 52);
                addTailImpulse(0.75f);
                sl.playSound(null, blockPosition(), JRSounds.MAGGOT_PURE_CHIME, SoundSource.NEUTRAL, 0.6f, 1.35f);
                sl.sendParticles(ParticleTypes.HEART, getX(), getY() + 0.9, getZ(), 6, 0.3, 0.25, 0.3, 0.02);
            }
            return InteractionResult.SUCCESS;
        }

        // 4.6. 拿重物（重锤/铁砧/铁块）敲一下 -> 假爆浆压扁成粉白薄饼！
        if (isHeavySquashItem(stack)) {
            if (!level().isClientSide()) {
                triggerPancakeSquash((ServerLevel) level());
            }
            return InteractionResult.SUCCESS;
        }

        // 5. 木棍 / 末地烛 潜行轻戳 -> 保龄球推滚互动！
        if ((player.isCrouching() || player.isShiftKeyDown()) && (stack.is(Items.STICK) || stack.is(Items.END_ROD))) {
            if (!level().isClientSide()) {
                Vec3 dir = player.getLookAngle().multiply(1, 0, 1);
                if (dir.lengthSqr() < 0.01) dir = new Vec3(0, 0, 1);
                startBowlingRoll(dir.normalize().scale(0.62), 34);
                level().playSound(null, blockPosition(), SoundEvents.SLIME_SQUISH, SoundSource.NEUTRAL, 0.8f, 1.3f);
            }
            return InteractionResult.SUCCESS;
        }

        // 5.5. 空手右键正处于真·液化围蛹危机中的蛆娘 -> 亲手掰开脆壳把半融化的她掏出来营救！
        if (stack.isEmpty() && (liquefyTicks > 0 || getMoodState() == MOOD_LIQUEFYING)) {
            if (!level().isClientSide()) {
                rescueFromLiquefaction((ServerLevel) level(), player, false);
            }
            return InteractionResult.SUCCESS;
        }

        // 5.6. 手持箱子 / 木桶 / 收纳袋右键已驯服蛆娘 -> 直接打开她的小背包
        if (isTame() && isOwnedBy(player) && isBackpackOpenItem(stack)) {
            if (!level().isClientSide()) {
                openBackpack(player);
            }
            return InteractionResult.SUCCESS;
        }

        // 6. 空手交互（已驯服主人）
        if (stack.isEmpty() && isTame() && isOwnedBy(player)) {
            if (!level().isClientSide()) {
                ServerLevel sl = (ServerLevel) level();
                if (getMoodState() == MOOD_BURROW) {
                    setMoodState(MOOD_NORMAL);
                    setPoseState(MaggotPoseState.HAPPY);
                    transientTimer = 30;
                    burrowCooldown = 260;
                    addTailImpulse(0.65f);
                    sl.playSound(null, blockPosition(), SoundEvents.SLIME_SQUISH_SMALL, SoundSource.NEUTRAL, 0.7f, 1.4f);
                    return InteractionResult.SUCCESS;
                }
                if (player.isCrouching() || player.isShiftKeyDown()) {
                    // 潜行空手：打开蛆娘贴贴/背包管理面板（直接选头/背/左腿/右腿，无需盲目循环或去点后背碰撞箱）
                    if (player instanceof ServerPlayer sp) {
                        ServerPlayNetworking.send(sp, new MaggotVisualEventPayload(
                                MaggotVisualEventPayload.EVENT_OPEN_CLING_MENU, this.getId(), 0, 0));
                    } else {
                        cycleClingOnOwner(sl, player);
                    }
                } else {
                    // 站立空手：贴在主人身上时打开小背包并摸头；在地面时切换待机坐姿
                    if (isClinging()) {
                        if (getClingHostId() != player.getId()) {
                            detachFromHost(true);
                        } else {
                            addTailImpulse(0.35f);
                            sl.sendParticles(ParticleTypes.HEART, getX(), getY() + 0.85, getZ(), 5, 0.25, 0.2, 0.25, 0.02);
                            openBackpack(player);
                        }
                    } else {
                        boolean nextSit = !isOrderedToSit();
                        setOrderedToSit(nextSit);
                        setPoseState(nextSit ? MaggotPoseState.SIT : MaggotPoseState.HAPPY);
                        if (!nextSit) transientTimer = 32;
                        addTailImpulse(0.30f);
                        setTrust(Math.min(100, getTrust() + 3));
                        sl.sendParticles(ParticleTypes.HEART, getX(), getY() + 0.95, getZ(), 5, 0.3, 0.25, 0.3, 0.02);
                        sl.playSound(null, blockPosition(), JRSounds.MAGGOT_PURE_CHIME, SoundSource.NEUTRAL, 0.5f, 1.3f);
                        if (player instanceof ServerPlayer sp) {
                            int used = getBackpackUsedSlots();
                            sp.sendOverlayMessage(Component.translatable(
                                    nextSit ? "justarod.maggot.sit_hint" : "justarod.maggot.follow_hint",
                                    getDisplayName(), used, MaggotBackpackContainer.SIZE));
                        }
                    }
                }
            }
            return InteractionResult.SUCCESS;
        }

        // 7. 潜行 + 手持任意其他非特殊物品右键已驯服蛆娘 -> 打开小背包
        if (!stack.isEmpty() && isTame() && isOwnedBy(player) && (player.isCrouching() || player.isShiftKeyDown())) {
            if (!level().isClientSide()) {
                openBackpack(player);
            }
            return InteractionResult.SUCCESS;
        }

        return super.mobInteract(player, hand);
    }

    private void handleFeed(ServerLevel level, Player player, ItemStack stack) {
        boolean isGel = stack.is(JRItems.Companion.getMAGGOT_NUTRIENT_GEL());
        boolean isGarbage = isGarbageFood(stack);
        boolean isGlow = stack.is(Items.GLOW_BERRIES);
        boolean isHoney = stack.is(Items.HONEY_BOTTLE);
        boolean isChorus = stack.is(Items.CHORUS_FRUIT);

        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
            if (isHoney) {
                ItemStack bottle = new ItemStack(Items.GLASS_BOTTLE);
                if (!player.getInventory().add(bottle)) {
                    player.spawnAtLocation(level, bottle, 0.2f);
                }
            }
        }

        playMaggotVoice(MaggotVoice.FEED, 0.8f, 34);
        setHunger(Math.min(100, getHunger() + (isGel ? 35 : isGarbage ? 24 : 18)));
        this.heal(isWild() && isGarbage ? 6.0f : 3.5f);
        addTailImpulse(0.35f);
        partBribeSuppressTicks = 240;
        if (isGarbage) {
            playTransientMood(MOOD_FEAST, 55);
            boolean rotten = stack.is(Items.ROTTEN_FLESH) || stack.is(Items.SPIDER_EYE) || stack.is(Items.POISONOUS_POTATO);
            setStomachContent(rotten ? STOMACH_ROT_GREEN : STOMACH_FLESH_RED, 260);
            level.playSound(null, blockPosition(), JRSounds.MAGGOT_HOOK_SCRAPE, SoundSource.NEUTRAL, 0.72f, 1.25f);
        } else {
            setStomachContent(STOMACH_SWEET_PINK, 200);
            level.playSound(null, blockPosition(), SoundEvents.GENERIC_EAT.value(), SoundSource.NEUTRAL, 0.7f, 1.35f);
        }
        level.sendParticles(isGlow ? GLOW_DUST : isHoney ? HONEY_DUST : PINK_DUST,
                getX(), getY() + 0.7, getZ(), 10, 0.3, 0.25, 0.3, 0.03);

        if (isGlow) {
            setFlavorType(FLAVOR_GLOW);
            flavorTicks = 1200;
        } else if (isHoney) {
            setFlavorType(FLAVOR_HONEY);
            flavorTicks = 1200;
        } else if (isChorus) {
            setFlavorType(FLAVOR_CHORUS);
            flavorTicks = 400;
        }

        // 真·液化围蛹危机期间喂一颗甜食 -> 立刻稳住保幼激素退回少女态！
        if ((liquefyTicks > 0 || getMoodState() == MOOD_LIQUEFYING) && !isGarbage) {
            rescueFromLiquefaction(level, player, true);
            return;
        }

        // 滞育激素稳态：假结茧发抖期间喂一颗甜食，保幼激素立刻压制蜕皮激素退回软萌三龄期！
        if (pupateTicks > 0 && !isGarbage) {
            pupateTicks = 0;
            setPoseState(MaggotPoseState.HAPPY);
            setMoodState(MOOD_NORMAL);
            transientTimer = 44;
            level.playSound(null, blockPosition(), JRSounds.MAGGOT_PURE_CHIME, SoundSource.NEUTRAL, 0.65f, 1.25f);
            level.sendParticles(ParticleTypes.HEART, getX(), getY() + 0.9, getZ(), 6, 0.3, 0.2, 0.3, 0.02);
            if (player instanceof ServerPlayer sp) {
                sp.sendOverlayMessage(Component.literal("§d甜味化开后，发硬的体表软了下来。她眨眼抱住你的手：「……嗯，这次没有变成苍蝇呢。」"));
            }
            return;
        }

        // 野生蛆娘信任破冰 / 人工蛆娘秒驯服
        if (!isTame()) {
            boolean sneaking = player.isCrouching() || player.isShiftKeyDown();
            int gain = isWild()
                    ? (isGel ? 55 : (sneaking ? 38 : 22))
                    : 65;
            int nextTrust = Math.min(100, getTrust() + gain);
            setTrust(nextTrust);
            if (nextTrust >= 100) {
                this.tame(player);
                this.setOrderedToSit(false);
                playTransientPose(MaggotPoseState.HAPPY, 50);
                level.sendParticles(ParticleTypes.HEART, getX(), getY() + 1.0, getZ(), 10, 0.35, 0.3, 0.35, 0.03);
                level.playSound(null, blockPosition(), JRSounds.MAGGOT_PURE_CHIME, SoundSource.NEUTRAL, 0.75f, 1.35f);
                if (player instanceof ServerPlayer sp) {
                    sp.sendSystemMessage(Component.literal(isWild()
                            ? "§a✦ 野生蛆娘终于放下戒心，蹭着你的手心认你当主人啦！快潜行空手抱她贴贴，或拿箱子/收纳袋右键（及手持普通物品潜行右键）打开她的小背包吧~"
                            : "§d✦ 粉白蛆娘开心极了，正式成为你的粘人小跟班~♡（潜行空手即可贴贴；拿箱子/收纳袋右键或手持普通物品潜行右键可打开小背包！）"));
                }
            } else {
                playTransientPose(MaggotPoseState.HAPPY, 26);
                if (player instanceof ServerPlayer sp) {
                    sp.sendOverlayMessage(Component.literal("§e野生蛆娘小心翼翼叼走了食物……信任度 §a" + nextTrust + "%"));
                }
            }
            return;
        }

        // 已驯服：吃垃圾直接积攒吐宝进度（优先收进小背包，不再满地乱丢）
        playTransientPose(MaggotPoseState.HAPPY, 36);
        if (isGarbage) {
            digestionPoints++;
            if (digestionPoints >= 2) {
                digestionPoints = 0;
                ItemStack out = random.nextFloat() < 0.6f
                        ? new ItemStack(JRItems.Companion.getMAGGOT_NUTRIENT_GEL(), 1)
                        : new ItemStack(JRItems.Companion.getMAGGOT_SILK(), 1);
                storeOutputItem(level, out, true);
                level.playSound(null, blockPosition(), JRSounds.MAGGOT_REGURGITATE, SoundSource.NEUTRAL, 0.65f, 1.25f);
            }
        } else if (isChorus && isOwnedBy(player)) {
            // 紫颂果彩蛋：瞬间闪现贴到主人头顶！
            attachToHost(player, CLING_HEAD);
            level.playSound(null, player.blockPosition(), SoundEvents.CHORUS_FRUIT_TELEPORT, SoundSource.NEUTRAL, 0.75f, 1.3f);
        } else if (isGel && getCleanliness() < 100) {
            setCleanliness(Math.min(100, getCleanliness() + 25));
        }
    }

    /** 洗香香：清除泥渍、驱散盘旋飞虫并触发开心动画 */
    public void washClean(ServerLevel level, @Nullable Player washer) {
        setCleanliness(100);
        playTransientPose(MaggotPoseState.HAPPY, 44);
        addTailImpulse(0.4f);
        level.playSound(null, blockPosition(), SoundEvents.BUCKET_EMPTY, SoundSource.NEUTRAL, 0.65f, 1.45f);
        level.sendParticles(ParticleTypes.SPLASH, getX(), getY() + 0.6, getZ(), 18, 0.35, 0.3, 0.35, 0.08);
        level.sendParticles(ParticleTypes.BUBBLE_POP, getX(), getY() + 0.8, getZ(), 12, 0.3, 0.3, 0.3, 0.05);
        level.sendParticles(ParticleTypes.HEART, getX(), getY() + 1.05, getZ(), 5, 0.3, 0.2, 0.3, 0.02);
    }

    // ===== 贴贴槽位管理（支持 4 只同身叠叠乐！） =====

    public void cycleClingOnOwner(ServerLevel level, Player owner) {
        if (isClinging()) {
            if (getClingHostId() != owner.getId()) {
                detachFromHost(false);
                int free = findFirstFreeClingSlot(level, owner);
                if (free != CLING_NONE) {
                    attachToHost(owner, free);
                }
                return;
            }
            int cur = getClingSlot();
            int next = findNextFreeClingSlotAfter(level, owner, cur);
            if (next != CLING_NONE) {
                attachToHost(owner, next);
            } else {
                detachFromHost(true);
            }
        } else {
            int free = findFirstFreeClingSlot(level, owner);
            if (free == CLING_NONE) {
                if (owner instanceof ServerPlayer sp) {
                    sp.sendOverlayMessage(Component.literal("§e身上已经挂满 4 只蛆娘了。"));
                }
                return;
            }
            attachToHost(owner, free);
        }
    }

    public boolean attachToHost(LivingEntity host, int slot) {
        if (host == null || !host.isAlive() || slot == CLING_NONE) return false;
        boolean climbedOntoHead = host instanceof Player && slot == CLING_HEAD
                && (getClingSlot() != CLING_HEAD || getClingHostId() != host.getId());
        this.manualPoseHold = false;
        this.rollTicks = 0;
        this.pupateTicks = 0;
        this.setOrderedToSit(false);
        this.getNavigation().stop();
        entityData.set(DATA_CLING_HOST_ID, host.getId());
        entityData.set(DATA_CLING_SLOT, slot);
        setPoseState(poseForSlot(slot));
        if (slot == CLING_LEFT_THIGH || slot == CLING_RIGHT_THIGH) {
            savedThighSlotBeforeLap = slot;
        }
        syncPositionToHost(host);
        if (!level().isClientSide()) {
            level().playSound(null, host.blockPosition(), JRSounds.MAGGOT_PURE_CHIME, SoundSource.NEUTRAL, 0.55f, 1.35f);
            if (climbedOntoHead) {
                playMaggotVoice(MaggotVoice.CLIMB_HEAD, 0.8f, 36);
            }
        }
        return true;
    }

    public void detachFromHost(boolean gentleHop) {
        Entity hostEnt = level().getEntity(getClingHostId());
        if (level() instanceof ServerLevel sl) {
            clearHeadlessVisionIfSent(sl);
        }
        if (getFeedingSurface() == FEED_WOUND) {
            setFeedingSurface(FEED_NONE);
        }
        this.woundDetachesAfter = false;
        entityData.set(DATA_CLING_HOST_ID, -1);
        entityData.set(DATA_CLING_SLOT, CLING_NONE);
        this.noPhysics = false;
        this.setNoGravity(false);
        setPoseState(MaggotPoseState.NORMAL);
        if (gentleHop && hostEnt instanceof LivingEntity host) {
            float rad = host.getYRot() * Mth.DEG_TO_RAD;
            double x = host.getX() - Math.sin(rad) * 0.9;
            double z = host.getZ() + Math.cos(rad) * 0.9;
            this.setPos(x, host.getY() + 0.1, z);
            this.setDeltaMovement(0, 0.15, 0);
        }
    }

    public static MaggotPoseState poseForSlot(int slot) {
        return switch (slot) {
            case CLING_HEAD -> MaggotPoseState.CLING_HEAD;
            case CLING_BACK, CLING_WOUND -> MaggotPoseState.CLING_BACK;
            case CLING_LAP -> MaggotPoseState.CLING_LAP;
            case CLING_LEFT_THIGH, CLING_RIGHT_THIGH -> MaggotPoseState.CLING_THIGH;
            default -> MaggotPoseState.NORMAL;
        };
    }

    public static int findFirstFreeClingSlot(ServerLevel level, LivingEntity host) {
        return findNextFreeClingSlotAfter(level, host, CLING_NONE);
    }

    public static int findNextFreeClingSlotAfter(ServerLevel level, LivingEntity host, int currentSlot) {
        boolean[] occupied = new boolean[6];
        List<MaggotEntity> clinging = level.getEntitiesOfClass(MaggotEntity.class, host.getBoundingBox().inflate(4.0),
                m -> m.isAlive() && m.isClinging() && m.getClingHostId() == host.getId());
        for (MaggotEntity m : clinging) {
            int s = m.getClingSlot();
            if (s >= 1 && s < occupied.length) occupied[s] = true;
            if (s == CLING_LAP) occupied[CLING_LEFT_THIGH] = true;
        }
        int[] order = {CLING_HEAD, CLING_BACK, CLING_LEFT_THIGH, CLING_RIGHT_THIGH};
        boolean passed = (currentSlot == CLING_NONE);
        for (int s : order) {
            if (!passed) {
                if (s == currentSlot || (currentSlot == CLING_LAP && s == CLING_LEFT_THIGH)) {
                    passed = true;
                }
                continue;
            }
            if (!occupied[s]) return s;
        }
        return CLING_NONE;
    }

    /** 计算贴贴时的精确世界坐标与朝向（对应 manifest.json cling_demo 参数） */
    public ClingTransform computeClingTransform(LivingEntity host, float partialTick) {
        int slot = getClingSlot();
        double hx = Mth.lerp(partialTick, host.xo, host.getX());
        double hy = Mth.lerp(partialTick, host.yo, host.getY());
        double hz = Mth.lerp(partialTick, host.zo, host.getZ());
        float bodyYaw = Mth.rotLerp(partialTick, host.yBodyRotO, host.yBodyRot);
        float headYaw = Mth.rotLerp(partialTick, host.yHeadRotO, host.yHeadRot);
        float baseYaw = (slot == CLING_HEAD) ? headYaw : bodyYaw;
        float rad = baseYaw * Mth.DEG_TO_RAD;
        double fwdX = -Math.sin(rad);
        double fwdZ = Math.cos(rad);
        double rightX = -Math.cos(rad);
        double rightZ = -Math.sin(rad);

        double h = host.getBbHeight();
        boolean headless = host instanceof Player p && DisassemblyState.of(p).missing(BodyPart.HEAD);

        return switch (slot) {
            case CLING_HEAD -> {
                boolean onZombie = host instanceof Zombie;
                double yOff = onZombie ? (h + 0.01) : (headless ? (h - 0.52) : (h + 0.01));
                double fwd = onZombie ? 0.06 : (headless ? 0.02 : 0.10);
                yield new ClingTransform(hx + fwdX * fwd, hy + yOff, hz + fwdZ * fwd, headYaw);
            }
            case CLING_BACK -> {
                boolean onZombie = host instanceof Zombie;
                double yOff = onZombie ? (h * 0.48) : (h * 0.45);
                double back = onZombie ? -0.34 : -0.35;
                double side = onZombie ? 0.16 : 0.24;
                yield new ClingTransform(
                        hx + fwdX * back + rightX * side,
                        hy + yOff,
                        hz + fwdZ * back + rightZ * side,
                        bodyYaw);
            }
            case CLING_LEFT_THIGH -> {
                boolean onZombie = host instanceof Zombie;
                double side = onZombie ? -0.40 : -0.43;
                double fwd = onZombie ? 0.04 : 0.02;
                yield new ClingTransform(
                        hx + fwdX * fwd + rightX * side,
                        hy,
                        hz + fwdZ * fwd + rightZ * side,
                        bodyYaw - 84.0f);
            }
            case CLING_RIGHT_THIGH -> {
                boolean onZombie = host instanceof Zombie;
                double side = onZombie ? 0.40 : 0.43;
                double fwd = onZombie ? 0.04 : 0.02;
                yield new ClingTransform(
                        hx + fwdX * fwd + rightX * side,
                        hy,
                        hz + fwdZ * fwd + rightZ * side,
                        bodyYaw + 84.0f);
            }
            case CLING_LAP -> {
                double fwd = 0.62;
                yield new ClingTransform(
                        hx + fwdX * fwd,
                        hy,
                        hz + fwdZ * fwd,
                        bodyYaw + 180.0f);
            }
            case CLING_WOUND -> {
                // 像大型寄生幼体般紧紧趴附在宿主胸腹/肋侧，面朝宿主胸口埋头啃食伤口！
                double yOff = h * 0.36;
                double fwd = 0.34;
                double side = 0.16;
                yield new ClingTransform(
                        hx + fwdX * fwd + rightX * side,
                        hy + yOff,
                        hz + fwdZ * fwd + rightZ * side,
                        bodyYaw + 162.0f);
            }
            default -> new ClingTransform(hx, hy, hz, bodyYaw);
        };
    }

    public record ClingTransform(double x, double y, double z, float yaw) {
    }

    private void syncPositionToHost(LivingEntity host) {
        ClingTransform t = computeClingTransform(host, 1.0f);
        this.setPos(t.x(), t.y(), t.z());
        this.setDeltaMovement(Vec3.ZERO);
        this.setYRot(t.yaw());
        this.yBodyRot = t.yaw();
        this.setYHeadRot(t.yaw());
        this.setXRot(0.0f);
    }

    // ===== 尾巴果冻弹簧物理 =====

    private void tickTailSpring() {
        prevTailPosY = tailPosY;
        prevTailPosX = tailPosX;
        double x = getX(), y = getY(), z = getZ();
        float yaw = yBodyRot;
        if (!springInit) {
            springInit = true;
            lastSpringX = x;
            lastSpringY = y;
            lastSpringZ = z;
            lastSpringYaw = yaw;
            lastSpringVelY = 0;
            wasSpringOnGround = onGround();
            return;
        }
        double dy = y - lastSpringY;
        double accY = dy - lastSpringVelY;
        float dYaw = Mth.wrapDegrees(yaw - lastSpringYaw);

        tailVelY += (float) (-accY * 2.1);
        if (!wasSpringOnGround && onGround() && lastSpringVelY < -0.06) {
            tailVelY += (float) Math.min(0.65, -lastSpringVelY * 1.4);
        }
        tailVelX += Mth.clamp(-dYaw * 0.015f, -0.35f, 0.35f);

        // 弹簧回复力 + 阻尼
        tailVelY += (-0.26f * tailPosY - 0.22f * tailVelY);
        tailVelX += (-0.24f * tailPosX - 0.24f * tailVelX);
        tailPosY = Mth.clamp(tailPosY + tailVelY, -0.65f, 0.65f);
        tailPosX = Mth.clamp(tailPosX + tailVelX, -0.55f, 0.55f);

        lastSpringX = x;
        lastSpringY = y;
        lastSpringZ = z;
        lastSpringYaw = yaw;
        lastSpringVelY = dy;
        wasSpringOnGround = onGround();
    }

    public void addTailImpulse(float impulseY) {
        this.tailVelY = Mth.clamp(this.tailVelY + impulseY, -0.8f, 0.8f);
    }

    public float getTailBounceY(float partialTick) {
        return Mth.lerp(partialTick, prevTailPosY, tailPosY);
    }

    public float getTailSwayX(float partialTick) {
        return Mth.lerp(partialTick, prevTailPosX, tailPosX);
    }

    // ===== 伤害、食物与繁殖 =====

    public boolean isClingingOnZombie() {
        return isClinging() && level().getEntity(getClingHostId()) instanceof Zombie;
    }

    @Override
    public boolean canBeSeenAsEnemy() {
        if (isClingingOnZombie()) {
            return false;
        }
        return super.canBeSeenAsEnemy();
    }

    @Override
    public boolean isInvulnerableTo(ServerLevel level, DamageSource source) {
        if (isBeingCooked()) {
            if (source.is(net.minecraft.tags.DamageTypeTags.IS_FIRE)
                    || source.is(net.minecraft.world.damagesource.DamageTypes.IN_WALL)
                    || source.is(net.minecraft.world.damagesource.DamageTypes.CRAMMING)
                    || source.is(net.minecraft.world.damagesource.DamageTypes.DROWN)
                    || source.is(net.minecraft.world.damagesource.DamageTypes.CAMPFIRE)
                    || source.is(net.minecraft.world.damagesource.DamageTypes.HOT_FLOOR)) {
                return true;
            }
        }
        if (isClinging()) {
            Entity host = level.getEntity(getClingHostId());
            if (source.getEntity() == host) {
                return true;
            }
            if (host instanceof Zombie && (source.getEntity() instanceof Zombie
                    || source.getDirectEntity() instanceof Zombie
                    || source.getEntity() == getOwner())) {
                return true;
            }
        }
        return super.isInvulnerableTo(level, source);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (isInvulnerableTo(level, source)) {
            return false;
        }
        boolean hit = super.hurtServer(level, source, amount);
        if (hit) {
            addTailImpulse(-0.5f);
            if (isClinging() && amount >= 4.0f) {
                detachFromHost(true);
            }
            if (isWild() && getCleanliness() < 75 && stinkCloudCooldown <= 0
                    && (amount >= 4.0f || this.getHealth() < this.getMaxHealth() * 0.45f)) {
                releaseStinkCloud(level);
            }
            if (isWild() && source.getEntity() instanceof LivingEntity attacker && attacker != getOwner()) {
                tryWildFlySwarm(level, this);
            }
        }
        return hit;
    }

    /** 应激腐胺臭气弹：浓绿臭气云把周围非主人怪物熏出反胃、虚弱和失明 */
    public void releaseStinkCloud(ServerLevel level) {
        stinkCloudCooldown = 140;
        addTailImpulse(0.65f);
        level.playSound(null, blockPosition(), SoundEvents.SLIME_SQUISH, SoundSource.NEUTRAL, 0.9f, 0.6f);
        level.sendParticles(FLESH_GREEN_DUST, getX(), getY() + 0.55, getZ(), 28, 1.2, 0.5, 1.2, 0.04);
        level.sendParticles(FLY_SWARM_DUST, getX(), getY() + 0.65, getZ(), 18, 1.1, 0.5, 1.1, 0.03);
        level.sendParticles(ParticleTypes.SMOKE, getX(), getY() + 0.5, getZ(), 14, 1.0, 0.4, 1.0, 0.02);
        List<LivingEntity> enemies = level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(4.5),
                e -> e != this && e != getOwner() && e.isAlive() && e instanceof Enemy);
        for (LivingEntity enemy : enemies) {
            enemy.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 120, 0, false, true));
            enemy.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 1, false, true));
            enemy.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 70, 0, false, true));
            Vec3 away = enemy.position().subtract(this.position()).multiply(1, 0, 1);
            if (away.lengthSqr() > 0.01) {
                Vec3 push = away.normalize().scale(0.45);
                enemy.setDeltaMovement(push.x, 0.22, push.z);
                enemy.hurtMarked = true;
            }
        }
    }

    public static boolean isBowlOrCake(ItemStack stack) {
        return stack.is(Items.MUSHROOM_STEW)
                || stack.is(Items.BEETROOT_SOUP)
                || stack.is(Items.RABBIT_STEW)
                || stack.is(Items.SUSPICIOUS_STEW)
                || stack.is(Items.CAKE);
    }

    public static boolean isHeavySquashItem(ItemStack stack) {
        return stack.is(Items.MACE)
                || stack.is(Items.IRON_BLOCK)
                || stack.is(Items.ANVIL)
                || stack.is(Items.CHIPPED_ANVIL)
                || stack.is(Items.DAMAGED_ANVIL)
                || stack.is(Items.HEAVY_CORE);
    }

    @Override
    public boolean isFood(ItemStack stack) {
        return isLikedTreat(stack);
    }

    public static boolean isLikedTreat(ItemStack stack) {
        return isGarbageFood(stack)
                || stack.is(Items.SUGAR)
                || stack.is(Items.SWEET_BERRIES)
                || stack.is(Items.GLOW_BERRIES)
                || stack.is(Items.HONEY_BOTTLE)
                || stack.is(Items.COOKIE)
                || stack.is(Items.APPLE)
                || stack.is(Items.BREAD)
                || stack.is(Items.CHORUS_FRUIT)
                || stack.is(JRItems.Companion.getMAGGOT_NUTRIENT_GEL());
    }

    public static boolean isGarbageFood(ItemStack stack) {
        return stack.is(Items.ROTTEN_FLESH)
                || stack.is(Items.SPIDER_EYE)
                || stack.is(Items.POISONOUS_POTATO)
                || stack.is(Items.PORKCHOP)
                || stack.is(Items.BEEF)
                || stack.is(Items.CHICKEN)
                || stack.is(Items.MUTTON)
                || stack.is(Items.RABBIT);
    }

    public static boolean isDewormer(ItemStack stack) {
        return stack.is(JRItems.Companion.getALBENDAZOLE())
                || stack.is(JRItems.Companion.getPAGODA_CANDY());
    }

    public static boolean isBackpackOpenItem(ItemStack stack) {
        return stack.is(Items.CHEST)
                || stack.is(Items.TRAPPED_CHEST)
                || stack.is(Items.BARREL)
                || stack.is(ItemTags.BUNDLES);
    }

    // ===== 随身小背包（2×9 = 18 格） =====

    public MaggotBackpackContainer getBackpack() {
        return this.backpack;
    }

    public int getBackpackUsedSlots() {
        return entityData.get(DATA_BACKPACK_USED);
    }

    public void syncBackpackUsedSlots() {
        if (!level().isClientSide()) {
            entityData.set(DATA_BACKPACK_USED, this.backpack.countOccupiedSlots());
        }
    }

    public int countBackpackItem(Item item) {
        return this.backpack.countItem(item);
    }

    /**
     * 尝试把物品放进蛆娘的小背包，返回放不下的剩余堆叠。
     * 若 {@code dropOverflow} 为 true 且背包已满，则把放不下的部分掉落在地面。
     */
    public ItemStack storeInBackpack(ServerLevel level, ItemStack stack, boolean dropOverflow) {
        if (stack.isEmpty()) return ItemStack.EMPTY;
        ItemStack leftover = this.backpack.addItem(stack.copy());
        if (!leftover.isEmpty()) {
            if (dropOverflow) {
                this.spawnAtLocation(level, leftover, 0.25f);
            } else if (backpackFullNoticeCooldown <= 0 && getOwner() instanceof ServerPlayer sp
                    && sp.level() == level && this.distanceToSqr(sp) <= 256.0) {
                backpackFullNoticeCooldown = 1200;
                sp.sendOverlayMessage(Component.literal("§e" + getDisplayName().getString()
                        + " 的小背包已经塞满啦（" + MaggotBackpackContainer.SIZE + "/" + MaggotBackpackContainer.SIZE
                        + " 格），快帮她清一下吧~"));
            }
        }
        return leftover;
    }

    /**
     * 统一产出收纳：已驯服时优先收进小背包；未驯服（或背包满且允许溢出掉落）才掉落在地面。
     */
    private ItemStack storeOutputItem(ServerLevel level, ItemStack stack, boolean dropOverflow) {
        if (stack.isEmpty()) return ItemStack.EMPTY;
        if (isTame()) {
            return storeInBackpack(level, stack, dropOverflow);
        }
        if (dropOverflow) {
            this.spawnAtLocation(level, stack.copy(), 0.25f);
        }
        return stack;
    }

    /** 主人打开蛆娘的随身小背包界面。 */
    public boolean openBackpack(Player player) {
        if (!isTame() || !isOwnedBy(player)) {
            return false;
        }
        if (!level().isClientSide()) {
            Component title = Component.translatable("container.justarod.maggot_backpack", this.getDisplayName());
            player.openMenu(new SimpleMenuProvider(
                    (containerId, playerInv, p) -> new ChestMenu(
                            MenuType.GENERIC_9x2, containerId, playerInv, this.backpack, MaggotBackpackContainer.ROWS),
                    title
            ));
            addTailImpulse(0.28f);
            level().playSound(null, blockPosition(), SoundEvents.BUNDLE_DROP_CONTENTS, SoundSource.NEUTRAL, 0.65f, 1.25f);
            level().playSound(null, blockPosition(), JRSounds.MAGGOT_PURE_CHIME, SoundSource.NEUTRAL, 0.4f, 1.35f);
        }
        return true;
    }

    @Override
    protected void dropEquipment(ServerLevel level) {
        super.dropEquipment(level);
        if (!this.backpack.isEmpty()) {
            Containers.dropContents(level, this, this.backpack);
            this.backpack.clearContent();
        }
    }

    @Nullable
    @Override
    public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob otherParent) {
        return null;
    }

    // ===== 状态 Getter / Setter =====

    public int getVariant() { return entityData.get(DATA_VARIANT); }
    public boolean isWild() { return getVariant() == VARIANT_WILD; }
    public void setVariant(int v) {
        entityData.set(DATA_VARIANT, v == VARIANT_WILD ? VARIANT_WILD : VARIANT_ARTIFICIAL);
        if (!level().isClientSide()) applyVariantAttributes();
    }

    public MaggotPoseState getPoseState() { return MaggotPoseState.byId(entityData.get(DATA_POSE_STATE)); }
    public void setPoseState(MaggotPoseState state) { entityData.set(DATA_POSE_STATE, state.id()); }

    public void playTransientPose(MaggotPoseState pose, int ticks) {
        if (isClinging()) return;
        this.manualPoseHold = false;
        setPoseState(pose);
        this.transientTimer = Math.max(1, ticks);
    }

    public void forcePoseForShowcase(MaggotPoseState pose) {
        this.pupateTicks = 0;
        if (pose == MaggotPoseState.NORMAL) {
            this.manualPoseHold = false;
            this.transientTimer = 0;
            if (isClinging()) detachFromHost(false);
            setPoseState(MaggotPoseState.NORMAL);
        } else {
            this.manualPoseHold = true;
            this.transientTimer = 0;
            if (isClinging() && !pose.isClingingPose()) detachFromHost(false);
            setPoseState(pose);
        }
    }

    public boolean isMovementLocked() {
        return getPoseState().locksLocomotion() || rollTicks > 0 || pupateTicks > 0 || liquefyTicks > 0 || squashedTicks > 0 || isBeingCooked();
    }

    public int getMoodState() { return entityData.get(DATA_MOOD); }
    public void setMoodState(int mood) { entityData.set(DATA_MOOD, Mth.clamp(mood, 0, MOOD_COOKING_ONSEN)); }

    // ===== 活体烹煮状态访问器 =====
    public int getCookMode() { return entityData.get(DATA_COOK_MODE); }
    public boolean isBeingCooked() { return getCookMode() != COOK_MODE_NONE; }
    public int getCookProgress() { return entityData.get(DATA_COOK_PROGRESS); }
    public void setCookModeInternal(int mode) { entityData.set(DATA_COOK_MODE, Mth.clamp(mode, COOK_MODE_NONE, COOK_MODE_ONSEN)); }
    public void setCookProgressInternal(int progress) { entityData.set(DATA_COOK_PROGRESS, Mth.clamp(progress, 0, 100)); }
    @Nullable public BlockPos getCookingPotPos() { return cookingPotPos; }
    public void setCookingPotPos(@Nullable BlockPos pos) { this.cookingPotPos = pos; }
    @Nullable public UUID getCookingChefUuid() { return cookingChefUuid; }
    public void setCookingChefUuid(@Nullable UUID uuid) { this.cookingChefUuid = uuid; }
    public int getCookingTicks() { return cookingTicks; }
    public void setCookingTicks(int ticks) { this.cookingTicks = Math.max(0, ticks); }
    public int getCookingDuration() { return cookingDuration; }
    public void setCookingDuration(int duration) { this.cookingDuration = Math.max(40, duration); }
    public int getCookingEscapeCooldown() { return cookingEscapeCooldown; }
    public void setCookingEscapeCooldown(int ticks) { this.cookingEscapeCooldown = Math.max(0, ticks); }
    public boolean isCookingEscapeChecked() { return cookingEscapeChecked; }
    public void setCookingEscapeChecked(boolean checked) { this.cookingEscapeChecked = checked; }
    public List<String> getCookingSeasonings() { return cookingSeasonings; }
    public void clearCookingRuntimeState() {
        setCookModeInternal(COOK_MODE_NONE);
        setCookProgressInternal(0);
        this.cookingPotPos = null;
        this.cookingChefUuid = null;
        this.cookingTicks = 0;
        this.cookingEscapeChecked = false;
        this.cookingSeasonings.clear();
        this.noPhysics = false;
        this.setNoGravity(false);
        if (getMoodState() == MOOD_COOKING_STRUGGLE || getMoodState() == MOOD_COOKING_ONSEN) {
            setMoodState(MOOD_NORMAL);
        }
    }

    public int getStomachContent() { return entityData.get(DATA_STOMACH_CONTENT); }
    public void setStomachContent(int content, int durationTicks) {
        entityData.set(DATA_STOMACH_CONTENT, Mth.clamp(content, STOMACH_EMPTY, STOMACH_EGG_PULSE));
        this.stomachContentTicks = Math.max(0, durationTicks);
    }

    public int getLiquefyProgress() { return entityData.get(DATA_LIQUEFY_PROGRESS); }
    public boolean isLiquefying() { return liquefyTicks > 0 || getMoodState() == MOOD_LIQUEFYING; }
    public boolean isWoundDebriding() { return woundDebrideTicks > 0; }

    public void playTransientMood(int mood, int ticks) {
        if (manualMoodHold || pupateTicks > 0 || liquefyTicks > 0) return;
        setMoodState(mood);
        this.moodTimer = Math.max(this.moodTimer, Math.max(1, ticks));
    }

    public void forceMoodForShowcase(int mood) {
        this.pupateTicks = 0;
        this.liquefyTicks = 0;
        entityData.set(DATA_LIQUEFY_PROGRESS, mood == MOOD_LIQUEFYING ? 75 : 0);
        if (mood == MOOD_NORMAL) {
            this.manualMoodHold = false;
            this.moodTimer = 0;
            setMoodState(MOOD_NORMAL);
        } else {
            this.manualMoodHold = true;
            this.moodTimer = 0;
            setMoodState(mood);
        }
    }

    public int getHunger() { return entityData.get(DATA_HUNGER); }
    public void setHunger(int v) { entityData.set(DATA_HUNGER, Mth.clamp(v, 0, 100)); }

    public int getTrust() { return entityData.get(DATA_TRUST); }
    public void setTrust(int v) { entityData.set(DATA_TRUST, Mth.clamp(v, 0, 100)); }

    public int getCleanliness() { return entityData.get(DATA_CLEANLINESS); }
    public void setCleanliness(int v) { entityData.set(DATA_CLEANLINESS, Mth.clamp(v, 0, 100)); }

    /** 野生蛆娘未洗净时显示头侧 3 只盘旋体素小飞虫 */
    public boolean hasActiveFlies() {
        return isWild() && getCleanliness() < 75;
    }

    public int getFlavorType() { return entityData.get(DATA_FLAVOR); }
    public void setFlavorType(int f) { entityData.set(DATA_FLAVOR, Mth.clamp(f, 0, 3)); }

    public int getClingHostId() { return entityData.get(DATA_CLING_HOST_ID); }
    public int getClingSlot() { return entityData.get(DATA_CLING_SLOT); }
    public void setClingSlot(int slot) { entityData.set(DATA_CLING_SLOT, Mth.clamp(slot, 0, CLING_WOUND)); }
    public boolean isClinging() { return getClingSlot() != CLING_NONE && getClingHostId() >= 0; }

    public int getFeedingSurface() { return entityData.get(DATA_FEEDING_SURFACE); }
    public void setFeedingSurface(int surface) { entityData.set(DATA_FEEDING_SURFACE, Mth.clamp(surface, FEED_NONE, FEED_PART)); }
    public boolean isPerchedOnCake() { return perchedOnCake && getFeedingSurface() == FEED_CAKE; }

    public float getVisualScale() { return entityData.get(DATA_VISUAL_SCALE); }
    public void setVisualScale(float scale) {
        float clamped = Mth.clamp(scale, 0.35f, 2.5f);
        entityData.set(DATA_VISUAL_SCALE, clamped);
        this.refreshDimensions();
    }

    // ===== 存档读写 (MC 26.1.2 ValueInput/ValueOutput) =====

    /**
     * 反应堆集群值班期间的极轻量服务端 Tick：
     * 跳过地面社交、刨土、猫吓唬、肉垫玩家扫描、保龄球、厨具扫描与个体粒子风暴，仅保留必要计时衰减与野生抗毒。
     */
    private void tickReactorDutyLite(ServerLevel serverLevel) {
        if (transientTimer > 0 && !manualPoseHold) {
            transientTimer--;
            if (transientTimer == 0) {
                setPoseState(MaggotPoseState.NORMAL);
            }
        }
        if (moodTimer > 0 && !manualMoodHold) {
            moodTimer--;
            if (moodTimer == 0 && getMoodState() != MOOD_NORMAL) {
                setMoodState(MOOD_NORMAL);
            }
        }
        if (stomachContentTicks > 0) {
            stomachContentTicks--;
            if (stomachContentTicks == 0 && getStomachContent() != STOMACH_EMPTY) {
                entityData.set(DATA_STOMACH_CONTENT, STOMACH_EMPTY);
            }
        }
        if (flavorTicks > 0) {
            flavorTicks--;
            if (flavorTicks == 0 && getFlavorType() != FLAVOR_NONE) {
                setFlavorType(FLAVOR_NONE);
            }
        }
        if (hyperBloatTicks > 0) {
            hyperBloatTicks--;
            if (hyperBloatTicks == 0 && isHyperBloated()) {
                entityData.set(DATA_HYPER_BLOAT, false);
            }
        }
        if (isWild() && ((tickCount + getId()) % 20 == 0)) {
            if (hasEffect(MobEffects.POISON)) removeEffect(MobEffects.POISON);
            if (hasEffect(MobEffects.WITHER)) removeEffect(MobEffects.WITHER);
            if (hasEffect(MobEffects.HUNGER)) removeEffect(MobEffects.HUNGER);
        }
    }

    /** 正在多方块蛆团温差反应堆内发电值班时返回 true，期间禁止向主人传送、禁止刷消失、并启用 TPS/FPS 轻量化路径。 */
    public boolean isOnReactorDuty() {
        return level().isClientSide() ? entityData.get(DATA_REACTOR_DUTY) : (reactorDutyTicks > 0);
    }

    public void markReactorDuty(int ticks) {
        this.reactorDutyTicks = Math.max(this.reactorDutyTicks, ticks);
        if (!level().isClientSide() && this.reactorDutyTicks > 0 && !entityData.get(DATA_REACTOR_DUTY)) {
            entityData.set(DATA_REACTOR_DUTY, true);
        }
    }

    @Override
    protected void pushEntities() {
        // 反应堆内数十只蛆娘紧挨在一起，跳过 O(N²) 实体互推避免 TPS 骤降与速度同步包风暴
        if (isOnReactorDuty()) return;
        super.pushEntities();
    }

    @Override
    public boolean shouldTryTeleportToOwner() {
        return !isOnReactorDuty() && super.shouldTryTeleportToOwner();
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return !isOnReactorDuty() && super.removeWhenFarAway(distanceToClosestPlayer);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput out) {
        super.addAdditionalSaveData(out);
        out.putInt("MaggotVariant", getVariant());
        out.putInt("MaggotPose", isClinging() ? MaggotPoseState.NORMAL.id() : getPoseState().id());
        out.putInt("MaggotHunger", getHunger());
        out.putInt("MaggotTrust", getTrust());
        out.putInt("MaggotCleanliness", getCleanliness());
        out.putInt("MaggotFlavor", getFlavorType());
        out.putInt("MaggotFlavorTicks", flavorTicks);
        out.putFloat("MaggotVisualScale", getVisualScale());
        out.putBoolean("MaggotManualPose", manualPoseHold);
        out.putInt("MaggotDigestionPoints", digestionPoints);
        out.putInt("MaggotMood", manualMoodHold ? getMoodState() : MOOD_NORMAL);
        out.putBoolean("MaggotManualMood", manualMoodHold);
        out.putInt("MaggotStomachContent", getStomachContent());
        out.putInt("MaggotStomachTicks", stomachContentTicks);
        out.putInt("MaggotCookMode", getCookMode());
        out.putInt("MaggotCookTicks", cookingTicks);
        out.putInt("MaggotCookDuration", cookingDuration);
        if (reactorDutyTicks > 0) {
            out.putInt("MaggotReactorDutyTicks", reactorDutyTicks);
        }
        if (cookingPotPos != null) {
            out.putInt("MaggotCookX", cookingPotPos.getX());
            out.putInt("MaggotCookY", cookingPotPos.getY());
            out.putInt("MaggotCookZ", cookingPotPos.getZ());
        }
        if (cookingChefUuid != null) {
            out.putString("MaggotCookChef", cookingChefUuid.toString());
        }
        if (!cookingSeasonings.isEmpty()) {
            out.putString("MaggotCookSeasonings", String.join(",", cookingSeasonings));
        }
        this.backpack.save(out);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput in) {
        super.readAdditionalSaveData(in);
        setVariant(in.getIntOr("MaggotVariant", VARIANT_ARTIFICIAL));
        MaggotPoseState saved = MaggotPoseState.byId(in.getIntOr("MaggotPose", 0));
        setPoseState(saved.isClingingPose() ? MaggotPoseState.NORMAL : saved);
        setHunger(in.getIntOr("MaggotHunger", 70));
        setTrust(in.getIntOr("MaggotTrust", 35));
        setCleanliness(in.getIntOr("MaggotCleanliness", isWild() ? 15 : 100));
        setFlavorType(in.getIntOr("MaggotFlavor", FLAVOR_NONE));
        flavorTicks = Math.max(0, in.getIntOr("MaggotFlavorTicks", 0));
        setVisualScale(in.getFloatOr("MaggotVisualScale", 1.0f));
        manualPoseHold = in.getBooleanOr("MaggotManualPose", false);
        digestionPoints = Math.max(0, in.getIntOr("MaggotDigestionPoints", 0));
        manualMoodHold = in.getBooleanOr("MaggotManualMood", false);
        setMoodState(manualMoodHold ? in.getIntOr("MaggotMood", MOOD_NORMAL) : MOOD_NORMAL);
        setStomachContent(in.getIntOr("MaggotStomachContent", STOMACH_EMPTY),
                Math.max(0, in.getIntOr("MaggotStomachTicks", 0)));
        int savedCookMode = in.getIntOr("MaggotCookMode", COOK_MODE_NONE);
        setCookModeInternal(savedCookMode);
        cookingTicks = Math.max(0, in.getIntOr("MaggotCookTicks", 0));
        reactorDutyTicks = Math.max(0, in.getIntOr("MaggotReactorDutyTicks", 0));
        entityData.set(DATA_REACTOR_DUTY, reactorDutyTicks > 0);
        cookingDuration = Math.max(40, in.getIntOr("MaggotCookDuration", 220));
        if (savedCookMode != COOK_MODE_NONE) {
            cookingPotPos = new BlockPos(
                    in.getIntOr("MaggotCookX", blockPosition().getX()),
                    in.getIntOr("MaggotCookY", blockPosition().getY()),
                    in.getIntOr("MaggotCookZ", blockPosition().getZ())
            );
            setCookProgressInternal((cookingTicks * 100) / Math.max(1, cookingDuration));
            setMoodState(savedCookMode == COOK_MODE_ONSEN && getCookProgress() >= 25
                    ? MOOD_COOKING_ONSEN : MOOD_COOKING_STRUGGLE);
        } else {
            cookingPotPos = null;
        }
        String chefStr = in.getStringOr("MaggotCookChef", "");
        if (!chefStr.isEmpty()) {
            try {
                cookingChefUuid = UUID.fromString(chefStr);
            } catch (IllegalArgumentException ignored) {
                cookingChefUuid = null;
            }
        }
        cookingSeasonings.clear();
        String seasStr = in.getStringOr("MaggotCookSeasonings", "");
        if (!seasStr.isEmpty()) {
            for (String s : seasStr.split(",")) {
                if (!s.isEmpty()) cookingSeasonings.add(s);
            }
        }
        this.backpack.load(in);
    }

    // ===== 可达性检测、防卡死与临时不可达黑名单 =====

    /** 仅当在地面或液体中时，原版 GroundPathNavigation.createPath 才会真正计算路径（浮空/起跳帧恒返回 null）。 */
    public boolean canEvaluateGroundPath() {
        return this.onGround() || this.isInLiquid();
    }

    public boolean isBlockUnreachable(BlockPos pos) {
        Integer until = unreachableBlocks.get(pos);
        if (until == null) return false;
        if (tickCount >= until) {
            unreachableBlocks.remove(pos);
            return false;
        }
        return true;
    }

    public void markBlockUnreachable(BlockPos pos, int durationTicks) {
        if (unreachableBlocks.size() >= 64) {
            unreachableBlocks.entrySet().removeIf(e -> e.getValue() <= tickCount);
            if (unreachableBlocks.size() >= 64) {
                unreachableBlocks.clear();
            }
        }
        unreachableBlocks.put(pos.immutable(), tickCount + Math.max(20, durationTicks));
    }

    public boolean isEntityUnreachable(Entity entity) {
        Integer until = unreachableEntities.get(entity.getUUID());
        if (until == null) return false;
        if (tickCount >= until) {
            unreachableEntities.remove(entity.getUUID());
            return false;
        }
        return true;
    }

    public void markEntityUnreachable(Entity entity, int durationTicks) {
        if (unreachableEntities.size() >= 64) {
            unreachableEntities.entrySet().removeIf(e -> e.getValue() <= tickCount);
            if (unreachableEntities.size() >= 64) {
                unreachableEntities.clear();
            }
        }
        unreachableEntities.put(entity.getUUID(), tickCount + Math.max(20, durationTicks));
    }

    /** 碰撞箱级射线检测：判断两点间是否没有实心墙、玻璃、栅栏或关着的门遮挡。 */
    public boolean hasClearColliderLine(Vec3 from, Vec3 to, @Nullable BlockPos allowedTargetBlock) {
        BlockHitResult hit = level().clip(new ClipContext(
                from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        if (hit.getType() == HitResult.Type.MISS) {
            return true;
        }
        return allowedTargetBlock != null && hit.getBlockPos().equals(allowedTargetBlock);
    }

    public boolean hasDirectSightTo(Vec3 target) {
        return hasClearColliderLine(getEyePosition(), target, null);
    }

    /** 检查是否适合直接向目标发起保龄球冲撞（避免撞高墙、撞玻璃、或滚下悬崖）。 */
    public boolean isDirectRollPathClear(Vec3 targetPos) {
        Vec3 diff = targetPos.subtract(this.position());
        double horizDist = diff.horizontalDistance();
        if (horizDist < 0.25) return false;
        if (Math.abs(targetPos.y - this.getY()) > 1.15) return false;
        if (!hasDirectSightTo(targetPos.add(0, 0.45, 0))) return false;

        Vec3 norm = new Vec3(diff.x / horizDist, 0.0, diff.z / horizDist);
        double maxCheck = Math.min(horizDist, 2.4);
        for (double step = 0.7; step <= maxCheck; step += 0.7) {
            BlockPos ahead = BlockPos.containing(getX() + norm.x * step, getY() + 0.1, getZ() + norm.z * step);
            VoxelShape lowShape = level().getBlockState(ahead).getCollisionShape(level(), ahead);
            boolean lowBlocked = !lowShape.isEmpty();
            boolean upperBlocked = !level().getBlockState(ahead.above()).getCollisionShape(level(), ahead.above()).isEmpty();
            if (lowBlocked && (upperBlocked || lowShape.max(net.minecraft.core.Direction.Axis.Y) > 1.05)) {
                return false;
            }
            if (!lowBlocked) {
                boolean floorBelow = !level().getBlockState(ahead.below()).getCollisionShape(level(), ahead.below()).isEmpty();
                boolean floorTwoBelow = !level().getBlockState(ahead.below(2)).getCollisionShape(level(), ahead.below(2)).isEmpty();
                if (!floorBelow && !floorTwoBelow) {
                    return false;
                }
            }
        }
        return true;
    }

    public boolean isEntityDirectlyReachable(Entity target, double reachRadius, double maxVerticalDelta) {
        if (this.distanceToSqr(target) > reachRadius * reachRadius) return false;
        if (Math.abs(target.getY() - this.getY()) > maxVerticalDelta) return false;
        Vec3 center = target.getBoundingBox().getCenter();
        return hasClearColliderLine(getEyePosition(), center, null)
                || hasClearColliderLine(getEyePosition(), target.position().add(0, 0.25, 0), null);
    }

    /** 校验是否能真正走到目标实体身旁且不被墙体/玻璃/栅栏/高度差隔绝。 */
    @Nullable
    public Path createReachablePathToEntity(Entity target, double reachRadius, double maxVerticalDelta) {
        if (isEntityUnreachable(target)) return null;
        Path path = this.getNavigation().createPath(target, 1);
        if (path == null) return null;
        Node end = path.getEndNode();
        if (end == null) return null;
        double dx = (end.x + 0.5) - target.getX();
        double dz = (end.z + 0.5) - target.getZ();
        if (dx * dx + dz * dz > reachRadius * reachRadius) return null;
        if (Math.abs(end.y - target.getY()) > maxVerticalDelta) return null;
        Vec3 endEye = new Vec3(end.x + 0.5, end.y + 0.55, end.z + 0.5);
        Vec3 targetCenter = target.getBoundingBox().getCenter();
        if (!hasClearColliderLine(endEye, targetCenter, null)
                && !hasClearColliderLine(endEye, target.position().add(0, 0.25, 0), null)) {
            return null;
        }
        return path;
    }

    public boolean isEntityReachable(Entity target, double reachRadius, double maxVerticalDelta) {
        return isEntityDirectlyReachable(target, reachRadius, maxVerticalDelta)
                || createReachablePathToEntity(target, reachRadius, maxVerticalDelta) != null;
    }

    public boolean isBlockDirectlyReachable(BlockPos targetPos, double maxHorizDist, double maxVertDist) {
        double dx = this.getX() - (targetPos.getX() + 0.5);
        double dz = this.getZ() - (targetPos.getZ() + 0.5);
        if (dx * dx + dz * dz > maxHorizDist * maxHorizDist) return false;
        if (Math.abs(this.getY() - targetPos.getY()) > maxVertDist) return false;
        return hasClearColliderLine(getEyePosition(), Vec3.atCenterOf(targetPos), targetPos);
    }

    private boolean isPathEndValidForBlock(@Nullable Path path, BlockPos targetPos, double maxHorizDist, double maxVertDist) {
        if (path == null) return false;
        Node end = path.getEndNode();
        if (end == null) return false;
        double dx = (end.x + 0.5) - (targetPos.getX() + 0.5);
        double dz = (end.z + 0.5) - (targetPos.getZ() + 0.5);
        if (dx * dx + dz * dz > maxHorizDist * maxHorizDist) return false;
        if (Math.abs(end.y - targetPos.getY()) > maxVertDist) return false;
        Vec3 endEye = new Vec3(end.x + 0.5, end.y + 0.55, end.z + 0.5);
        return hasClearColliderLine(endEye, Vec3.atCenterOf(targetPos), targetPos);
    }

    /** 校验是否能真正走到目标方块旁（支持直接寻路与四周可站立邻格回退，过滤墙后/悬空/高架上的不可达方块）。 */
    @Nullable
    public Path createReachablePathToBlock(BlockPos targetPos, double maxHorizDist, double maxVertDist) {
        if (isBlockUnreachable(targetPos)) return null;
        Path direct = this.getNavigation().createPath(targetPos, 1);
        if (isPathEndValidForBlock(direct, targetPos, maxHorizDist, maxVertDist)) {
            return direct;
        }
        // 对于实心容器或放在桌子上的蛋糕，额外检查四周可站立邻格
        BlockPos[] offsets = {
                targetPos.north(), targetPos.south(), targetPos.east(), targetPos.west(),
                targetPos.north().below(), targetPos.south().below(), targetPos.east().below(), targetPos.west().below()
        };
        Path best = null;
        int bestNodes = Integer.MAX_VALUE;
        for (BlockPos stand : offsets) {
            if (Math.abs(stand.getY() - targetPos.getY()) > maxVertDist) continue;
            if (!level().getBlockState(stand).getCollisionShape(level(), stand).isEmpty()) continue;
            if (level().getBlockState(stand.below()).getCollisionShape(level(), stand.below()).isEmpty()) continue;
            Path p = this.getNavigation().createPath(stand, 0);
            if (p != null && p.canReach() && isPathEndValidForBlock(p, targetPos, maxHorizDist, maxVertDist)) {
                if (p.getNodeCount() < bestNodes) {
                    bestNodes = p.getNodeCount();
                    best = p;
                }
            }
        }
        return best;
    }

    public boolean isBlockReachable(BlockPos targetPos, double maxHorizDist, double maxVertDist) {
        return isBlockDirectlyReachable(targetPos, maxHorizDist, maxVertDist)
                || createReachablePathToBlock(targetPos, maxHorizDist, maxVertDist) != null;
    }

    /** 通用寻路防卡死看门狗：限制重寻路频率、监测靠近进度，长时间无进展立即放弃并拉黑目标。 */
    private static final class ApproachWatchdog {
        private Vec3 lastCheckPos = Vec3.ZERO;
        private double bestDistSq = Double.MAX_VALUE;
        private int approachTicks = 0;
        private int noProgressTicks = 0;
        private int repathCooldown = 0;

        void reset(Vec3 currentPos, double currentDistSq, int initialRepathDelay) {
            this.lastCheckPos = currentPos;
            this.bestDistSq = currentDistSq;
            this.approachTicks = 0;
            this.noProgressTicks = 0;
            this.repathCooldown = Math.max(0, initialRepathDelay);
        }

        boolean shouldRepath(int intervalTicks) {
            if (repathCooldown > 0) {
                repathCooldown--;
                return false;
            }
            repathCooldown = intervalTicks;
            return true;
        }

        boolean tickAndIsStuck(MaggotEntity maggot, double currentDistSq, int maxApproachTicks, int maxStuckTicks) {
            approachTicks++;
            if (approachTicks > maxApproachTicks) {
                return true;
            }
            if (currentDistSq < bestDistSq - 0.12) {
                bestDistSq = currentDistSq;
                noProgressTicks = 0;
            } else {
                noProgressTicks++;
                if (approachTicks % 15 == 0) {
                    if (maggot.position().distanceToSqr(lastCheckPos) > 0.20) {
                        noProgressTicks = Math.max(0, noProgressTicks - 8);
                        lastCheckPos = maggot.position();
                    }
                }
            }
            if (maggot.getNavigation().isStuck()) {
                return true;
            }
            if (maggot.getNavigation().isDone() && noProgressTicks >= 12) {
                return true;
            }
            return noProgressTicks >= maxStuckTicks;
        }
    }

    // ===== AI Goals =====

    /** 野生怕生 AI：未驯服且信任度低时，非潜行玩家靠太近会被吓得抱头滚跑！ */
    private static final class WildShyFleeGoal extends Goal {
        private final MaggotEntity maggot;
        @Nullable
        private Player scaryPlayer;

        private WildShyFleeGoal(MaggotEntity maggot) {
            this.maggot = maggot;
            this.setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (!maggot.isWild() || maggot.isTame() || maggot.isClinging()
                    || maggot.isMovementLocked() || maggot.isOnReactorDuty()) return false;
            if (maggot.startledCooldown > 0 || maggot.getTrust() >= 70) return false;
            Player p = maggot.level().getNearestPlayer(maggot, 4.5);
            if (p == null || p.isCreative() || p.isSpectator() || p.isCrouching() || p.isShiftKeyDown()) return false;
            if (!maggot.hasDirectSightTo(p.getEyePosition())) return false;
            this.scaryPlayer = p;
            return true;
        }

        @Override
        public void start() {
            if (scaryPlayer == null) return;
            maggot.startledCooldown = 70;
            Vec3 away = maggot.position().subtract(scaryPlayer.position()).multiply(1, 0, 1);
            if (away.lengthSqr() < 0.01) away = new Vec3(1, 0, 0);
            maggot.startBowlingRoll(away.normalize().scale(0.42), 22);
        }

        @Override
        public boolean canContinueToUse() {
            return false;
        }
    }

    /** 野生/饥饿蛆娘主动吃地上的掉落食物（支持丢腐肉/甜食在地上破冰驯服野生蛆娘，自动跳过够不到的掉落物） */
    private static final class EatDroppedFoodGoal extends Goal {
        private final MaggotEntity maggot;
        private final ApproachWatchdog watchdog = new ApproachWatchdog();
        @Nullable
        private ItemEntity targetItem;
        @Nullable
        private Path initialPath;
        private int scanCooldown = 0;

        private EatDroppedFoodGoal(MaggotEntity maggot) {
            this.maggot = maggot;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (maggot.isClinging() || maggot.isMovementLocked()
                    || maggot.isOrderedToSit() || maggot.isOnReactorDuty()) return false;
            if (++scanCooldown < 15) return false;
            scanCooldown = 0;
            List<ItemEntity> items = maggot.level().getEntitiesOfClass(ItemEntity.class, maggot.getBoundingBox().inflate(7.0),
                    it -> it.isAlive() && !it.getItem().isEmpty() && isLikedTreat(it.getItem())
                            && !maggot.isEntityUnreachable(it));
            if (items.isEmpty()) return false;
            items.sort(Comparator.comparingDouble(maggot::distanceToSqr));
            int checked = 0;
            for (ItemEntity candidate : items) {
                if (++checked > 5) break;
                if (maggot.isEntityDirectlyReachable(candidate, 1.45, 1.35)) {
                    this.targetItem = candidate;
                    this.initialPath = null;
                    return true;
                }
                if (!maggot.canEvaluateGroundPath()) continue;
                Path path = maggot.createReachablePathToEntity(candidate, 1.8, 1.35);
                if (path != null) {
                    this.targetItem = candidate;
                    this.initialPath = path;
                    return true;
                }
                maggot.markEntityUnreachable(candidate, 120);
            }
            return false;
        }

        @Override
        public void start() {
            if (targetItem != null) {
                watchdog.reset(maggot.position(), maggot.distanceToSqr(targetItem), initialPath != null ? 10 : 0);
                if (initialPath != null) {
                    maggot.getNavigation().moveTo(initialPath, 1.05);
                    initialPath = null;
                }
            }
        }

        @Override
        public boolean canContinueToUse() {
            return targetItem != null && targetItem.isAlive() && !maggot.isEntityUnreachable(targetItem)
                    && !maggot.isClinging() && !maggot.isMovementLocked() && !maggot.isOrderedToSit()
                    && maggot.distanceToSqr(targetItem) <= 64.0;
        }

        @Override
        public void stop() {
            maggot.getNavigation().stop();
            targetItem = null;
            initialPath = null;
        }

        @Override
        public void tick() {
            if (targetItem == null || !targetItem.isAlive()) return;
            double distSq = maggot.distanceToSqr(targetItem);
            maggot.getLookControl().setLookAt(targetItem, 30.0f, 30.0f);

            if (distSq <= 2.25 && Math.abs(targetItem.getY() - maggot.getY()) <= 1.35
                    && maggot.hasDirectSightTo(targetItem.getBoundingBox().getCenter())
                    && maggot.level() instanceof ServerLevel sl) {
                ItemStack st = targetItem.getItem();
                Entity thrower = targetItem.getOwner();
                st.shrink(1);
                if (st.isEmpty()) targetItem.discard();
                if (thrower instanceof Player) {
                    maggot.playMaggotVoice(MaggotVoice.FEED, 0.8f, 34);
                }
                maggot.setHunger(Math.min(100, maggot.getHunger() + 20));
                maggot.heal(3.0f);
                maggot.addTailImpulse(0.32f);
                sl.playSound(null, maggot.blockPosition(), SoundEvents.GENERIC_EAT.value(), SoundSource.NEUTRAL, 0.65f, 1.38f);
                sl.sendParticles(maggot.isWild() ? CREAM_DUST : PINK_DUST, maggot.getX(), maggot.getY() + 0.6, maggot.getZ(), 8, 0.25, 0.2, 0.25, 0.02);

                if (!maggot.isTame()) {
                    int nextTrust = Math.min(100, maggot.getTrust() + 35);
                    maggot.setTrust(nextTrust);
                    if (nextTrust >= 100 && thrower instanceof Player p) {
                        maggot.tame(p);
                        maggot.playTransientPose(MaggotPoseState.HAPPY, 48);
                        sl.sendParticles(ParticleTypes.HEART, maggot.getX(), maggot.getY() + 1.0, maggot.getZ(), 10, 0.35, 0.3, 0.35, 0.03);
                        if (p instanceof ServerPlayer sp) {
                            sp.sendSystemMessage(Component.literal("§a✦ 你丢在地上的美食彻底打动了野生蛆娘！她蹦跳着认你当主人啦~"));
                        }
                    } else if (thrower instanceof ServerPlayer sp) {
                        sp.sendOverlayMessage(Component.literal("§e野生蛆娘悄悄凑过来吃掉了地上的食物……信任度 §a" + nextTrust + "%"));
                    }
                } else {
                    maggot.playTransientPose(MaggotPoseState.HAPPY, 28);
                }
                targetItem = null;
                return;
            }

            if (watchdog.tickAndIsStuck(maggot, distSq, 110, 34)) {
                maggot.markEntityUnreachable(targetItem, 240);
                targetItem = null;
                maggot.getNavigation().stop();
                return;
            }
            if (watchdog.shouldRepath(10) && maggot.canEvaluateGroundPath()) {
                Path path = maggot.createReachablePathToEntity(targetItem, 1.8, 1.35);
                if (path != null) {
                    maggot.getNavigation().moveTo(path, 1.05);
                } else {
                    maggot.markEntityUnreachable(targetItem, 200);
                    targetItem = null;
                    maggot.getNavigation().stop();
                }
            }
        }
    }

    /** 群起围攻 AI：野生蛆娘主动扑上僵尸全身4个槽位啃食，且召唤周围同伴一起集火（先验证可达与视线，不隔墙硬撞） */
    private static final class SwarmFeastAttackGoal extends Goal {
        private final MaggotEntity maggot;
        private final ApproachWatchdog watchdog = new ApproachWatchdog();
        @Nullable
        private LivingEntity targetEnemy;
        @Nullable
        private Path initialPath;
        private int scanTicker = 0;

        private SwarmFeastAttackGoal(MaggotEntity maggot) {
            this.maggot = maggot;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (maggot.isClinging() || maggot.isOrderedToSit()
                    || maggot.isMovementLocked() || maggot.pupateTicks > 0 || maggot.isOnReactorDuty()) {
                return false;
            }
            if (!(maggot.level() instanceof ServerLevel sl)) return false;

            // 1. 被姐妹呼唤集火时（无论野生还是人工粉白都一起冲！）
            if (maggot.packAttackTicks > 0 && maggot.packAttackTargetId >= 0) {
                Entity e = sl.getEntity(maggot.packAttackTargetId);
                if (e instanceof LivingEntity living && living.isAlive() && living != maggot.getOwner()
                        && !maggot.isEntityUnreachable(living)
                        && maggot.distanceToSqr(living) <= 256.0) {
                    if (maggot.isEntityDirectlyReachable(living, 2.25, 1.6)) {
                        this.targetEnemy = living;
                        this.initialPath = null;
                        return true;
                    }
                    if (maggot.canEvaluateGroundPath()) {
                        Path p = maggot.createReachablePathToEntity(living, 2.35, 1.6);
                        if (p != null) {
                            this.targetEnemy = living;
                            this.initialPath = p;
                            return true;
                        }
                        maggot.markEntityUnreachable(living, 120);
                    }
                }
                maggot.packAttackTicks = 0;
                maggot.packAttackTargetId = -1;
            }

            if (!maggot.isWild()) return false;
            if (++scanTicker < 8) return false;
            scanTicker = 0;

            double range = maggot.isTame() ? 9.5 : (maggot.getHunger() < 90 ? 8.0 : 6.0);
            List<Zombie> zombies = sl.getEntitiesOfClass(Zombie.class, maggot.getBoundingBox().inflate(range),
                    z -> z.isAlive() && !maggot.isEntityUnreachable(z));
            if (zombies.isEmpty()) return false;
            zombies.sort(Comparator.comparingDouble(maggot::distanceToSqr));
            int checked = 0;
            for (Zombie candidate : zombies) {
                if (++checked > 4) break;
                if (maggot.isEntityDirectlyReachable(candidate, 2.25, 1.6)) {
                    this.targetEnemy = candidate;
                    this.initialPath = null;
                    return true;
                }
                if (!maggot.canEvaluateGroundPath()) continue;
                Path p = maggot.createReachablePathToEntity(candidate, 2.35, 1.6);
                if (p != null) {
                    this.targetEnemy = candidate;
                    this.initialPath = p;
                    return true;
                }
                maggot.markEntityUnreachable(candidate, 120);
            }
            return false;
        }

        @Override
        public void start() {
            if (targetEnemy != null) {
                watchdog.reset(maggot.position(), maggot.distanceToSqr(targetEnemy), initialPath != null ? 8 : 0);
                if (initialPath != null) {
                    maggot.getNavigation().moveTo(initialPath, 1.32);
                    initialPath = null;
                }
            }
        }

        @Override
        public boolean canContinueToUse() {
            if (targetEnemy == null || !targetEnemy.isAlive() || maggot.isEntityUnreachable(targetEnemy)) return false;
            if (maggot.isClinging() || maggot.isOrderedToSit()
                    || maggot.isMovementLocked() || maggot.pupateTicks > 0) return false;
            if (!maggot.isWild() && maggot.packAttackTicks <= 0) return false;
            return maggot.distanceToSqr(targetEnemy) <= 196.0;
        }

        @Override
        public void stop() {
            maggot.getNavigation().stop();
            targetEnemy = null;
            initialPath = null;
        }

        @Override
        public void tick() {
            if (targetEnemy == null || !(maggot.level() instanceof ServerLevel sl)) return;
            double distSqr = maggot.distanceToSqr(targetEnemy);
            maggot.playTransientMood(MOOD_FEAST, 20);
            maggot.getLookControl().setLookAt(targetEnemy, 30.0f, 30.0f);

            if (targetEnemy instanceof Zombie zombie) {
                int slot = findFreeZombieClingSlot(sl, zombie);
                if (slot != CLING_NONE) {
                    if (distSqr <= 5.29 && Math.abs(zombie.getY() - maggot.getY()) <= 1.6
                            && maggot.hasDirectSightTo(zombie.getBoundingBox().getCenter())) {
                        maggot.attachToZombieSlot(sl, zombie, slot);
                        targetEnemy = null;
                        return;
                    }
                    if (watchdog.tickAndIsStuck(maggot, distSqr, 140, 40)) {
                        maggot.markEntityUnreachable(zombie, 200);
                        maggot.packAttackTicks = 0;
                        maggot.packAttackTargetId = -1;
                        targetEnemy = null;
                        maggot.getNavigation().stop();
                        return;
                    }
                    if (watchdog.shouldRepath(8) && maggot.canEvaluateGroundPath()) {
                        Path p = maggot.createReachablePathToEntity(zombie, 2.35, 1.6);
                        if (p != null) {
                            maggot.getNavigation().moveTo(p, 1.32);
                        } else {
                            maggot.markEntityUnreachable(zombie, 160);
                            targetEnemy = null;
                            maggot.getNavigation().stop();
                        }
                    }
                    return;
                }
            }

            // 僵尸 4 个身位已经挂满，或者目标是非僵尸敌人：仅当路径畅通时保龄球冲撞，否则先寻路绕过障碍！
            if (distSqr <= 36.0 && maggot.isDirectRollPathClear(targetEnemy.position())) {
                Vec3 dir = targetEnemy.position().subtract(maggot.position()).multiply(1, 0, 1);
                if (dir.lengthSqr() > 0.04) {
                    maggot.startBowlingRoll(dir.normalize().scale(0.60), 22);
                    if (maggot.isWild() && maggot.flySwarmCooldown <= 0) {
                        maggot.tryWildFlySwarm(sl, targetEnemy);
                    }
                    return;
                }
            }

            if (watchdog.tickAndIsStuck(maggot, distSqr, 140, 40)) {
                maggot.markEntityUnreachable(targetEnemy, 200);
                maggot.packAttackTicks = 0;
                maggot.packAttackTargetId = -1;
                targetEnemy = null;
                maggot.getNavigation().stop();
                return;
            }
            if (watchdog.shouldRepath(8) && maggot.canEvaluateGroundPath()) {
                Path p = maggot.createReachablePathToEntity(targetEnemy, 2.35, 1.6);
                if (p != null) {
                    maggot.getNavigation().moveTo(p, 1.32);
                } else {
                    maggot.markEntityUnreachable(targetEnemy, 160);
                    targetEnemy = null;
                    maggot.getNavigation().stop();
                }
            }
        }
    }

    /** 联动身体拆卸：蛆娘会被丢在地上的断手/断脚/断头吸引，盘成枕头护食死盯！（跳过墙后/高处不可达断肢） */
    private static final class DetachedPartSnuggleGoal extends Goal {
        private final MaggotEntity maggot;
        private final ApproachWatchdog watchdog = new ApproachWatchdog();
        @Nullable
        private DetachedPartEntity targetPart;
        @Nullable
        private Path initialPath;
        private int scanTicker = 0;

        private DetachedPartSnuggleGoal(MaggotEntity maggot) {
            this.maggot = maggot;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (maggot.partBribeSuppressTicks > 0 || maggot.isClinging()
                    || maggot.isMovementLocked() || maggot.isOrderedToSit() || maggot.isOnReactorDuty()) return false;
            if (!maggot.isWild() && maggot.getHunger() >= 70) return false;
            if (++scanTicker < 45) return false;
            scanTicker = 0;
            List<DetachedPartEntity> parts = maggot.level().getEntitiesOfClass(DetachedPartEntity.class,
                    maggot.getBoundingBox().inflate(8.0),
                    e -> e.isAlive() && !maggot.isEntityUnreachable(e));
            if (parts.isEmpty()) return false;
            parts.sort(Comparator.comparingDouble(maggot::distanceToSqr));
            int checked = 0;
            for (DetachedPartEntity candidate : parts) {
                if (++checked > 4) break;
                if (maggot.isEntityDirectlyReachable(candidate, 1.15, 1.2)) {
                    this.targetPart = candidate;
                    this.initialPath = null;
                    return true;
                }
                if (!maggot.canEvaluateGroundPath()) continue;
                Path path = maggot.createReachablePathToEntity(candidate, 1.6, 1.2);
                if (path != null) {
                    this.targetPart = candidate;
                    this.initialPath = path;
                    return true;
                }
                maggot.markEntityUnreachable(candidate, 180);
            }
            return false;
        }

        @Override
        public void start() {
            if (targetPart != null) {
                watchdog.reset(maggot.position(), maggot.distanceToSqr(targetPart), initialPath != null ? 12 : 0);
                if (initialPath != null) {
                    maggot.getNavigation().moveTo(initialPath, 0.92);
                    initialPath = null;
                }
            }
        }

        @Override
        public boolean canContinueToUse() {
            return targetPart != null && targetPart.isAlive() && !maggot.isEntityUnreachable(targetPart)
                    && maggot.partBribeSuppressTicks <= 0
                    && !maggot.isClinging() && !maggot.isMovementLocked() && !maggot.isOrderedToSit()
                    && maggot.distanceToSqr(targetPart) <= 81.0;
        }

        @Override
        public void stop() {
            maggot.getNavigation().stop();
            if (maggot.getFeedingSurface() == FEED_PART) {
                maggot.setFeedingSurface(FEED_NONE);
            }
            if (maggot.getPoseState() == MaggotPoseState.CRAWL && !maggot.manualPoseHold) {
                maggot.setPoseState(MaggotPoseState.NORMAL);
            }
            targetPart = null;
            initialPath = null;
        }

        @Override
        public void tick() {
            if (targetPart == null) return;
            double distSq = maggot.distanceToSqr(targetPart);
            boolean reached = distSq <= 1.35 && Math.abs(targetPart.getY() - maggot.getY()) <= 1.2
                    && maggot.hasDirectSightTo(targetPart.getBoundingBox().getCenter());
            if (!reached) {
                if (maggot.getFeedingSurface() == FEED_PART) {
                    maggot.setFeedingSurface(FEED_NONE);
                }
                maggot.getLookControl().setLookAt(targetPart, 30.0f, 30.0f);
                if (watchdog.tickAndIsStuck(maggot, distSq, 120, 35)) {
                    maggot.markEntityUnreachable(targetPart, 300);
                    targetPart = null;
                    maggot.getNavigation().stop();
                    return;
                }
                if (watchdog.shouldRepath(12) && maggot.canEvaluateGroundPath()) {
                    Path p = maggot.createReachablePathToEntity(targetPart, 1.6, 1.2);
                    if (p != null) {
                        maggot.getNavigation().moveTo(p, 0.92);
                    } else {
                        maggot.markEntityUnreachable(targetPart, 260);
                        targetPart = null;
                        maggot.getNavigation().stop();
                    }
                }
            } else {
                maggot.getNavigation().stop();
                maggot.setPoseState(MaggotPoseState.CRAWL);
                maggot.setFeedingSurface(FEED_PART);
                maggot.playTransientMood(MOOD_FEAST, 25);
                // 断肢“湿润防腐舔舐”：趴在断肢上方俯身轻刮断面，并附带微弱暗红/粉白酶液粒子
                if (++maggot.partLickTicks >= 45 && maggot.level() instanceof ServerLevel sl) {
                    maggot.partLickTicks = 0;
                    maggot.setStomachContent(STOMACH_FLESH_RED, 200);
                    sl.playSound(null, maggot.blockPosition(), JRSounds.MAGGOT_HOOK_SCRAPE, SoundSource.NEUTRAL, 0.55f, 1.32f);
                    sl.sendParticles(FLESH_RED_DUST, targetPart.getX(), targetPart.getY() + 0.25, targetPart.getZ(), 4, 0.18, 0.12, 0.18, 0.01);
                    sl.sendParticles(PINK_DUST, targetPart.getX(), targetPart.getY() + 0.25, targetPart.getZ(), 5, 0.18, 0.12, 0.18, 0.01);
                    ServerPlayer partOwner = targetPart.owner();
                    if (partOwner != null && partOwner.distanceToSqr(targetPart) <= 49.0) {
                        partOwner.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 60, 0, true, false));
                    }
                }
                Player nearby = maggot.level().getNearestPlayer(maggot, 3.6);
                if (nearby != null && !isLikedTreat(nearby.getMainHandItem())) {
                    maggot.playTransientMood(MOOD_CREEPY_STARE, 25);
                    maggot.getLookControl().setLookAt(nearby, 30.0f, 30.0f);
                    if (maggot.partGuardCooldown <= 0 && maggot.level() instanceof ServerLevel sl) {
                        maggot.partGuardCooldown = 260;
                        Vec3 away = targetPart.position().subtract(nearby.position()).multiply(1, 0, 1);
                        if (away.lengthSqr() > 0.01 && targetPart.mode() == DetachedPartEntity.IDLE) {
                            targetPart.setDeltaMovement(away.normalize().scale(0.24).add(0, 0.16, 0));
                        }
                        sl.playSound(null, maggot.blockPosition(), JRSounds.MAGGOT_HOOK_SCRAPE, SoundSource.NEUTRAL, 0.65f, 1.15f);
                        if (nearby instanceof ServerPlayer sp) {
                            sp.sendOverlayMessage(Component.literal("§7「已经冷掉了……不能先让我尝一小口吗？」"));
                        }
                    }
                } else {
                    maggot.getLookControl().setLookAt(targetPart, 30.0f, 30.0f);
                }
            }
        }
    }

    /** 蛋糕加菜 AI：饿了/嘴馋的蛆娘发现可达蛋糕方块会直接爬上去趴在奶油表面埋头啃食（跳过墙后/高架上的不可达蛋糕） */
    private static final class CakeFeastGoal extends Goal {
        private final MaggotEntity maggot;
        private final ApproachWatchdog watchdog = new ApproachWatchdog();
        @Nullable
        private BlockPos targetCake;
        @Nullable
        private Path initialPath;
        private int scanTicker = 8;
        private int biteTimer = 0;

        private CakeFeastGoal(MaggotEntity maggot) {
            this.maggot = maggot;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        private boolean canPerchAbove(BlockPos cakePos) {
            return maggot.level().getBlockState(cakePos.above())
                    .getCollisionShape(maggot.level(), cakePos.above()).isEmpty();
        }

        @Override
        public boolean canUse() {
            if (maggot.isClinging() || maggot.isOrderedToSit()
                    || maggot.isMovementLocked() || maggot.isOnReactorDuty() || maggot.getHunger() >= 95) {
                return false;
            }
            if (++scanTicker < 10) return false;
            scanTicker = 0;
            BlockPos origin = maggot.blockPosition();
            List<BlockPos> candidates = new ArrayList<>();
            for (BlockPos p : BlockPos.betweenClosed(origin.offset(-5, -1, -5), origin.offset(5, 2, 5))) {
                if (maggot.level().getBlockState(p).is(Blocks.CAKE)
                        && !maggot.isBlockUnreachable(p)
                        && canPerchAbove(p)) {
                    candidates.add(p.immutable());
                }
            }
            if (candidates.isEmpty()) return false;
            candidates.sort(Comparator.comparingDouble(p -> maggot.distanceToSqr(Vec3.atCenterOf(p))));
            int checked = 0;
            for (BlockPos candidate : candidates) {
                if (++checked > 6) break;
                if (maggot.isBlockDirectlyReachable(candidate, 1.45, 1.25)) {
                    this.targetCake = candidate;
                    this.initialPath = null;
                    return true;
                }
                if (!maggot.canEvaluateGroundPath()) continue;
                Path path = maggot.createReachablePathToBlock(candidate, 1.75, 1.25);
                if (path != null) {
                    this.targetCake = candidate;
                    this.initialPath = path;
                    return true;
                }
                maggot.markBlockUnreachable(candidate, 240);
            }
            return false;
        }

        @Override
        public void start() {
            if (targetCake != null) {
                watchdog.reset(maggot.position(), maggot.distanceToSqr(Vec3.atCenterOf(targetCake)), initialPath != null ? 10 : 0);
                if (initialPath != null) {
                    maggot.getNavigation().moveTo(initialPath, 1.05);
                    initialPath = null;
                }
            }
        }

        @Override
        public boolean canContinueToUse() {
            return targetCake != null && !maggot.isBlockUnreachable(targetCake)
                    && maggot.level().getBlockState(targetCake).is(Blocks.CAKE)
                    && canPerchAbove(targetCake)
                    && !maggot.isClinging() && !maggot.isOrderedToSit()
                    && maggot.rollTicks <= 0 && maggot.pupateTicks <= 0 && maggot.liquefyTicks <= 0 && maggot.squashedTicks <= 0
                    && maggot.distanceToSqr(Vec3.atCenterOf(targetCake)) <= 49.0;
        }

        @Override
        public void stop() {
            maggot.getNavigation().stop();
            maggot.perchedOnCake = false;
            maggot.setNoGravity(false);
            if (maggot.getFeedingSurface() == FEED_CAKE) {
                maggot.setFeedingSurface(FEED_NONE);
            }
            if (maggot.getPoseState() == MaggotPoseState.CRAWL && !maggot.manualPoseHold) {
                maggot.setPoseState(MaggotPoseState.NORMAL);
            }
            biteTimer = 0;
            targetCake = null;
            initialPath = null;
        }

        @Override
        public void tick() {
            if (targetCake == null || !(maggot.level() instanceof ServerLevel sl)) return;
            BlockState state = sl.getBlockState(targetCake);
            if (!state.is(Blocks.CAKE)) {
                stop();
                return;
            }
            int bites = state.getValue(CakeBlock.BITES);
            // 原版蛋糕随 bites 变窄（从西向东被啃掉），把趴附点动态对齐到剩余奶油表面中心！
            double minX = (1.0 + bites * 2.0) / 16.0;
            double maxX = 15.0 / 16.0;
            double cakeSurfaceX = targetCake.getX() + (minX + maxX) * 0.5;
            double cakeSurfaceY = targetCake.getY() + 0.51;
            double cakeSurfaceZ = targetCake.getZ() + 0.5;

            if (!maggot.perchedOnCake) {
                double distSq = maggot.distanceToSqr(cakeSurfaceX, targetCake.getY() + 0.2, cakeSurfaceZ);
                boolean canReachNow = distSq <= 2.5
                        && Math.abs(maggot.getY() - targetCake.getY()) <= 1.25
                        && maggot.hasClearColliderLine(maggot.getEyePosition(), Vec3.atCenterOf(targetCake), targetCake);
                if (!canReachNow) {
                    maggot.getLookControl().setLookAt(cakeSurfaceX, cakeSurfaceY, cakeSurfaceZ);
                    if (watchdog.tickAndIsStuck(maggot, distSq, 120, 35)) {
                        maggot.markBlockUnreachable(targetCake, 300);
                        targetCake = null;
                        maggot.getNavigation().stop();
                        return;
                    }
                    if (watchdog.shouldRepath(10) && maggot.canEvaluateGroundPath()) {
                        Path p = maggot.createReachablePathToBlock(targetCake, 1.75, 1.25);
                        if (p != null) {
                            maggot.getNavigation().moveTo(p, 1.05);
                        } else {
                            maggot.markBlockUnreachable(targetCake, 300);
                            targetCake = null;
                            maggot.getNavigation().stop();
                        }
                    }
                    return;
                }
            }

            // 扑上蛋糕表面：整个人伏趴在奶油上埋头狂啃，肥尾在蛋糕后方翘起摇晃！
            maggot.perchedOnCake = true;
            maggot.getNavigation().stop();
            maggot.setNoGravity(true);
            maggot.setDeltaMovement(Vec3.ZERO);
            // 身体稍微往蛋糕一侧外沿偏 0.14 格，让头部/嘴巴精准落进剩余蛋糕中央，大尾巴翘在蛋糕外沿
            double perchX = Mth.lerp(0.35, maggot.getX(), cakeSurfaceX - 0.12);
            double perchY = Mth.lerp(0.45, maggot.getY(), cakeSurfaceY);
            double perchZ = Mth.lerp(0.35, maggot.getZ(), cakeSurfaceZ);
            maggot.setPos(perchX, perchY, perchZ);
            // 面向 +X（朝剩余蛋糕体埋头啃食）
            maggot.setYRot(-90.0f);
            maggot.yBodyRot = -90.0f;
            maggot.setYHeadRot(-90.0f);

            maggot.setPoseState(MaggotPoseState.CRAWL);
            maggot.setFeedingSurface(FEED_CAKE);
            maggot.playTransientMood(MOOD_FEAST, 25);

            // 进食中持续喷溅少量奶油碎屑粒子
            if (biteTimer % 8 == 4) {
                sl.sendParticles(CREAM_DUST, cakeSurfaceX, cakeSurfaceY + 0.08, cakeSurfaceZ, 3, 0.16, 0.06, 0.16, 0.02);
                sl.sendParticles(PINK_DUST, cakeSurfaceX, cakeSurfaceY + 0.06, cakeSurfaceZ, 2, 0.14, 0.05, 0.14, 0.01);
            }

            if (++biteTimer >= 28) {
                biteTimer = 0;
                if (bites < 6) {
                    sl.setBlock(targetCake, state.setValue(CakeBlock.BITES, bites + 1), 3);
                } else {
                    sl.removeBlock(targetCake, false);
                    maggot.perchedOnCake = false;
                    maggot.setNoGravity(false);
                    maggot.setFeedingSurface(FEED_NONE);
                    targetCake = null;
                    maggot.triggerHyperBloat(sl, 220);
                }
                maggot.setHunger(Math.min(100, maggot.getHunger() + 18));
                maggot.setStomachContent(STOMACH_SWEET_PINK, 260);
                maggot.addTailImpulse(0.45f);
                sl.playSound(null, maggot.blockPosition(), SoundEvents.GENERIC_EAT.value(), SoundSource.NEUTRAL, 0.7f, 1.35f);
                sl.sendParticles(CREAM_DUST, cakeSurfaceX, cakeSurfaceY + 0.12, cakeSurfaceZ, 10, 0.22, 0.10, 0.22, 0.03);
            }
        }
    }

    /** 见洞就钻 AI：发现可达的地面堆肥桶/木桶/箱子时倒栽葱扎进去（彻底过滤高处/墙后/卡死的容器） */
    private static final class BurrowContainerGoal extends Goal {
        private final MaggotEntity maggot;
        private final ApproachWatchdog watchdog = new ApproachWatchdog();
        @Nullable
        private BlockPos targetSpot;
        @Nullable
        private Path initialPath;
        private int scanTicker = 0;
        private int burrowTimer = 0;

        private BurrowContainerGoal(MaggotEntity maggot) {
            this.maggot = maggot;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        private boolean isBurrowBlock(BlockState st) {
            return st.is(Blocks.COMPOSTER) || st.is(Blocks.BARREL) || st.is(Blocks.CHEST) || st.is(Blocks.TRAPPED_CHEST);
        }

        /** 容器至少有一侧或顶部未被封死，才适合钻进去玩 */
        private boolean hasOpenAccess(BlockPos pos) {
            BlockPos[] sides = {pos.north(), pos.south(), pos.east(), pos.west(), pos.above()};
            for (BlockPos s : sides) {
                if (maggot.level().getBlockState(s).getCollisionShape(maggot.level(), s).isEmpty()) {
                    return true;
                }
            }
            return false;
        }

        @Override
        public boolean canUse() {
            if (maggot.burrowCooldown > 0 || maggot.isClinging()
                    || maggot.isOrderedToSit() || maggot.isMovementLocked() || maggot.isOnReactorDuty()) {
                return false;
            }
            if (++scanTicker < 65) return false;
            scanTicker = 0;
            BlockPos origin = maggot.blockPosition();
            List<BlockPos> candidates = new ArrayList<>();
            for (BlockPos p : BlockPos.betweenClosed(origin.offset(-6, -1, -6), origin.offset(6, 1, 6))) {
                if (isBurrowBlock(maggot.level().getBlockState(p))
                        && !maggot.isBlockUnreachable(p)
                        && hasOpenAccess(p)) {
                    candidates.add(p.immutable());
                }
            }
            if (candidates.isEmpty()) return false;
            candidates.sort(Comparator.comparingDouble(p -> maggot.distanceToSqr(Vec3.atCenterOf(p))));
            int checked = 0;
            for (BlockPos candidate : candidates) {
                if (++checked > 6) break;
                if (maggot.isBlockDirectlyReachable(candidate, 1.45, 0.8)) {
                    this.targetSpot = candidate;
                    this.initialPath = null;
                    this.burrowTimer = 0;
                    return true;
                }
                if (!maggot.canEvaluateGroundPath()) continue;
                Path path = maggot.createReachablePathToBlock(candidate, 1.65, 0.8);
                if (path != null) {
                    this.targetSpot = candidate;
                    this.initialPath = path;
                    this.burrowTimer = 0;
                    return true;
                }
                maggot.markBlockUnreachable(candidate, 360);
            }
            return false;
        }

        @Override
        public void start() {
            if (targetSpot != null) {
                watchdog.reset(maggot.position(), maggot.distanceToSqr(Vec3.atCenterOf(targetSpot)), initialPath != null ? 12 : 0);
                if (initialPath != null) {
                    maggot.getNavigation().moveTo(initialPath, 0.95);
                    initialPath = null;
                }
            }
        }

        @Override
        public boolean canContinueToUse() {
            if (targetSpot == null || maggot.isBlockUnreachable(targetSpot)
                    || !isBurrowBlock(maggot.level().getBlockState(targetSpot))) return false;
            if (maggot.isClinging() || maggot.isOrderedToSit() || maggot.rollTicks > 0 || maggot.pupateTicks > 0 || maggot.squashedTicks > 0) {
                return false;
            }
            return burrowTimer < 95 && maggot.distanceToSqr(Vec3.atCenterOf(targetSpot)) <= 64.0;
        }

        @Override
        public void stop() {
            maggot.getNavigation().stop();
            if (maggot.getMoodState() == MOOD_BURROW && !maggot.manualMoodHold) {
                maggot.setMoodState(MOOD_NORMAL);
            }
            if (maggot.getPoseState() == MaggotPoseState.CRAWL && !maggot.manualPoseHold) {
                maggot.setPoseState(MaggotPoseState.NORMAL);
            }
            maggot.burrowCooldown = 420;
            targetSpot = null;
            initialPath = null;
        }

        @Override
        public void tick() {
            if (targetSpot == null || !(maggot.level() instanceof ServerLevel sl)) return;
            Vec3 center = Vec3.atCenterOf(targetSpot);
            if (burrowTimer == 0) {
                double distSq = maggot.distanceToSqr(center);
                boolean arrived = distSq <= 2.3
                        && Math.abs(maggot.getY() - targetSpot.getY()) <= 0.85
                        && maggot.hasClearColliderLine(maggot.getEyePosition(), center, targetSpot);
                if (!arrived) {
                    maggot.getLookControl().setLookAt(center.x, center.y, center.z);
                    if (watchdog.tickAndIsStuck(maggot, distSq, 100, 34)) {
                        maggot.markBlockUnreachable(targetSpot, 420);
                        targetSpot = null;
                        maggot.getNavigation().stop();
                        return;
                    }
                    if (watchdog.shouldRepath(12) && maggot.canEvaluateGroundPath()) {
                        Path p = maggot.createReachablePathToBlock(targetSpot, 1.65, 0.8);
                        if (p != null) {
                            maggot.getNavigation().moveTo(p, 0.95);
                        } else {
                            maggot.markBlockUnreachable(targetSpot, 420);
                            targetSpot = null;
                            maggot.getNavigation().stop();
                        }
                    }
                    return;
                }
            }
            maggot.getNavigation().stop();
            maggot.setPoseState(MaggotPoseState.CRAWL);
            maggot.playTransientMood(MOOD_BURROW, 20);
            burrowTimer++;
            if (burrowTimer == 1) {
                sl.playSound(null, maggot.blockPosition(), JRSounds.MAGGOT_SWARM_WRIGGLE, SoundSource.NEUTRAL, 0.75f, 1.1f);
            }
            if (burrowTimer % 18 == 0) {
                sl.sendParticles(MUD_DUST, maggot.getX(), maggot.getY() + 0.35, maggot.getZ(), 3, 0.2, 0.15, 0.2, 0.02);
            }
        }
    }

    /** 密集抱团取暖 AI：3 只以上空闲且互相可达的蛆娘自动凑到一起扭来扭去叠罗汉，然后齐刷刷抬头盯着玩家！ */
    private static final class ClusterHuddleGoal extends Goal {
        private final MaggotEntity maggot;
        private final ApproachWatchdog watchdog = new ApproachWatchdog();
        @Nullable
        private MaggotEntity leader;
        @Nullable
        private Path initialPath;
        private int scanTicker = 0;
        private int huddleTicks = 0;

        private ClusterHuddleGoal(MaggotEntity maggot) {
            this.maggot = maggot;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (maggot.huddleCooldown > 0 || maggot.isClinging()
                    || maggot.isOrderedToSit() || maggot.isMovementLocked() || maggot.isOnReactorDuty()) {
                return false;
            }
            if (++scanTicker < 50) return false;
            scanTicker = 0;
            List<MaggotEntity> sisters = maggot.level().getEntitiesOfClass(MaggotEntity.class,
                    maggot.getBoundingBox().inflate(6.5),
                    m -> m != maggot && m.isAlive() && !m.isClinging() && !m.isOrderedToSit()
                            && !m.isMovementLocked() && !maggot.isEntityUnreachable(m));
            if (sisters.size() < 2) return false;
            MaggotEntity chosen = sisters.getFirst();
            // 由实体 ID 最小的姐妹充当中心，大家朝她挤过去
            for (MaggotEntity s : sisters) {
                if (s.getId() < chosen.getId()) chosen = s;
            }
            if (chosen.getId() >= maggot.getId()) return false;
            if (!maggot.isEntityDirectlyReachable(chosen, 1.15, 1.2)) {
                if (!maggot.canEvaluateGroundPath()) return false;
                Path p = maggot.createReachablePathToEntity(chosen, 1.6, 1.2);
                if (p == null) {
                    maggot.markEntityUnreachable(chosen, 200);
                    return false;
                }
                this.initialPath = p;
            } else {
                this.initialPath = null;
            }
            this.leader = chosen;
            this.huddleTicks = 0;
            return true;
        }

        @Override
        public void start() {
            if (leader != null) {
                watchdog.reset(maggot.position(), maggot.distanceToSqr(leader), initialPath != null ? 12 : 0);
                if (initialPath != null) {
                    maggot.getNavigation().moveTo(initialPath, 0.95);
                    initialPath = null;
                }
            }
        }

        @Override
        public boolean canContinueToUse() {
            return leader != null && leader.isAlive() && !leader.isClinging() && !maggot.isEntityUnreachable(leader)
                    && !maggot.isClinging() && !maggot.isOrderedToSit() && !maggot.isMovementLocked()
                    && huddleTicks < 80 && maggot.distanceToSqr(leader) <= 64.0;
        }

        @Override
        public void stop() {
            maggot.getNavigation().stop();
            maggot.huddleCooldown = 480;
            leader = null;
            initialPath = null;
        }

        @Override
        public void tick() {
            if (leader == null || !(maggot.level() instanceof ServerLevel sl)) return;
            huddleTicks++;
            double distSq = maggot.distanceToSqr(leader);
            if (distSq > 1.35) {
                maggot.getLookControl().setLookAt(leader, 30.0f, 30.0f);
                if (watchdog.tickAndIsStuck(maggot, distSq, 65, 30)) {
                    maggot.markEntityUnreachable(leader, 240);
                    leader = null;
                    maggot.getNavigation().stop();
                    return;
                }
                if (watchdog.shouldRepath(12) && maggot.canEvaluateGroundPath()) {
                    Path p = maggot.createReachablePathToEntity(leader, 1.6, 1.2);
                    if (p != null) {
                        maggot.getNavigation().moveTo(p, 0.95);
                    } else {
                        maggot.markEntityUnreachable(leader, 240);
                        leader = null;
                        maggot.getNavigation().stop();
                    }
                }
            } else {
                maggot.getNavigation().stop();
                Player near = sl.getNearestPlayer(maggot, 8.0);
                if (near != null) {
                    maggot.getLookControl().setLookAt(near, 30.0f, 30.0f);
                }
                if (huddleTicks == 20) {
                    sl.playSound(null, maggot.blockPosition(), JRSounds.MAGGOT_SWARM_WRIGGLE, SoundSource.NEUTRAL, 0.72f, 1.05f);
                    sl.playSound(null, maggot.blockPosition(), JRSounds.MAGGOT_PURE_CHIME, SoundSource.NEUTRAL, 0.45f, 1.15f);
                    sl.sendParticles(ParticleTypes.HEART, maggot.getX(), maggot.getY() + 0.7, maggot.getZ(), 2, 0.25, 0.15, 0.25, 0.01);
                }
            }
        }
    }
}
