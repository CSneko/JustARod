package org.cneko.justarod.roach;

import net.fabricmc.fabric.api.entity.event.v1.EntitySleepEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.cneko.justarod.ascaris.AscarisEntity;
import org.cneko.justarod.ascaris.AscarisHostController;
import org.cneko.justarod.packet.CockroachVisualEventPayload;
import org.cneko.justarod.sound.JRSounds;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 蟑螂娘家人羁绊控制器：
 * <ul>
 *   <li>「钻被窝 & 争着挨你睡吵架」：联动 {@link EntitySleepEvents}，雌小鬼曲奇与傲娇毒舌绯缎抢床位，清晨醒来送暖心早安曲奇；</li>
 *   <li>「偷偷留吃的 & 嘴硬添炭」：曲奇往家里箱子偷偷塞命名曲奇，绯缎往空燃料熔炉塞煤炭或留烤土豆；</li>
 *   <li>「等你回家」：远离家门后再回来（尤其雨夜或残血时），姐妹俩迎上来关心回血。</li>
 * </ul>
 */
public final class RoachFamilyController {

    private static final DustParticleOptions YANDERE_DUST = new DustParticleOptions(0xB8184A, 0.95f);

    private static final class AwayTracker {
        int awayTicks = 0;
        boolean wasAway = false;
        boolean longAway = false;
        boolean sleptOutsideHome = false;
        @Nullable
        BlockPos lastKnownHomePos = null;
        int homecomingCooldown = 0;
        int jealousyCooldown = 0;
        int guardCooldown = 0;
        int carryRescueCooldown = 0;
        int feedOwnerCooldown = 0;
        int idleCareCooldown = 0;
        int caughtCareCooldown = 0;
        int ascarisCrossoverCooldown = 0;
        int idleTicks = 0;
        int backTurnTicks = 0;
        @Nullable
        Vec3 lastPos = null;
    }

    private static final Map<UUID, AwayTracker> trackers = new HashMap<>();
    private static int tickCounter = 0;
    private static int careTickCounter = 0;
    private static int rescueTickCounter = 0;

    private RoachFamilyController() {
    }

    public static void init() {
        EntitySleepEvents.START_SLEEPING.register((entity, pos) -> {
            if (entity instanceof ServerPlayer sp && pos != null) {
                handlePlayerStartSleeping(sp, pos);
            }
        });
        EntitySleepEvents.STOP_SLEEPING.register((entity, pos) -> {
            if (entity instanceof ServerPlayer sp) {
                handlePlayerStopSleeping(sp, pos);
            }
        });
        UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (!level.isClientSide() && hand == InteractionHand.MAIN_HAND
                    && player instanceof ServerPlayer sp
                    && entity instanceof LivingEntity living
                    && !(entity instanceof CockroachEntity)
                    && !(entity instanceof Player)
                    && !(entity instanceof Enemy)) {
                handleJealousyOnOtherEntity(sp, living);
            }
            return InteractionResult.PASS;
        });
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, damageTaken, blocked) -> {
            if (entity instanceof ServerPlayer sp && damageTaken > 0.0f
                    && source.getEntity() instanceof LivingEntity attacker) {
                handleOwnerDamaged(sp, attacker);
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(RoachFamilyController::onServerTick);
    }

    /** 清理指定玩家的冷却状态（供测试与调试使用）。 */
    public static void resetCooldowns(ServerPlayer player) {
        AwayTracker tracker = trackers.computeIfAbsent(player.getUUID(), id -> new AwayTracker());
        tracker.homecomingCooldown = 0;
        tracker.jealousyCooldown = 0;
        tracker.guardCooldown = 0;
        tracker.carryRescueCooldown = 0;
        tracker.feedOwnerCooldown = 0;
        tracker.idleCareCooldown = 0;
        tracker.caughtCareCooldown = 0;
        tracker.ascarisCrossoverCooldown = 0;
        tracker.idleTicks = 0;
        tracker.backTurnTicks = 0;
    }

    /** 标记玩家离家超久（供测试验证执念重逢台词）。 */
    public static void markLongAway(ServerPlayer player) {
        AwayTracker tracker = trackers.computeIfAbsent(player.getUUID(), id -> new AwayTracker());
        tracker.wasAway = true;
        tracker.longAway = true;
        tracker.awayTicks = 2400;
    }

    /** 玩家当着已驯服姐妹的面宠其他生物：触发吃醋抢镜头（绝不伤害对方的宠物）。 */
    public static int handleJealousyOnOtherEntity(ServerPlayer player, LivingEntity other) {
        if (!(player.level() instanceof ServerLevel sl)
                || other == null || other == player || other instanceof Player
                || other instanceof CockroachEntity || other instanceof Enemy) {
            return 0;
        }
        AwayTracker tracker = trackers.computeIfAbsent(player.getUUID(), id -> new AwayTracker());
        if (tracker.jealousyCooldown > 0) {
            return 0;
        }
        List<CockroachEntity> companions = sl.getEntitiesOfClass(CockroachEntity.class,
                player.getBoundingBox().inflate(16.0),
                e -> e.isAlive() && e.isTame() && e.isOwnedBy(player)
                        && !e.isStunnedOrDead() && !e.isSquashed() && !e.isTrapped());
        if (companions.isEmpty()) {
            return 0;
        }
        tracker.jealousyCooldown = 200;

        CockroachEntity cookie = companions.stream()
                .filter(CockroachEntity::isCookie)
                .min(Comparator.comparingDouble(e -> e.distanceToSqr(player)))
                .orElse(null);
        CockroachEntity ribbon = companions.stream()
                .filter(CockroachEntity::isRibbon)
                .min(Comparator.comparingDouble(e -> e.distanceToSqr(player)))
                .orElse(null);

        int triggered = 0;
        if (cookie != null) {
            cookie.addJealousy(40);
            if (!cookie.isInChest() && !cookie.isCuddlingBed()) {
                cookie.setOrderedToSit(false);
                Vec3 mid = player.position().add(other.position()).scale(0.5);
                cookie.getNavigation().moveTo(mid.x, mid.y, mid.z, 1.32);
                cookie.playEmote(CockroachEmote.SCOUT, 50);
            }
            sl.sendParticles(YANDERE_DUST, cookie.getX(), cookie.getY() + cookie.getVisualHeight() * 0.8, cookie.getZ(),
                    4, 0.22, 0.18, 0.22, 0.02);
            sl.sendParticles(ParticleTypes.ANGRY_VILLAGER, cookie.getX(), cookie.getY() + cookie.getVisualHeight(), cookie.getZ(),
                    2, 0.2, 0.15, 0.2, 0.01);
            sl.sendParticles(ParticleTypes.HEART, cookie.getX(), cookie.getY() + cookie.getVisualHeight(), cookie.getZ(),
                    1, 0.15, 0.1, 0.15, 0.01);
            cookie.say(RoachDialogue.pick(cookie, RoachDialogue.JEALOUS_OTHER_MOB_COOKIE));
            triggered++;
        }
        if (ribbon != null) {
            ribbon.addJealousy(40);
            if (!ribbon.isInChest() && !ribbon.isCuddlingBed()) {
                ribbon.setOrderedToSit(false);
                Vec3 mid = player.position().add(other.position()).scale(0.5);
                ribbon.setPos(mid.x, player.getY(), mid.z);
                ribbon.playEmote(CockroachEmote.WING_FLUTTER, 36);
            }
            // 真驱赶：强力推开对方并挡住主人视线（0 伤害，绝对不伤害玩家宠物！）
            Vec3 away = other.position().subtract(player.position());
            if (away.horizontalDistanceSqr() > 0.001) {
                Vec3 nudge = new Vec3(away.x, 0, away.z).normalize().scale(1.55);
                other.push(nudge.x, 0.30, nudge.z);
                other.hurtMarked = true;
            }
            sl.playSound(null, ribbon.blockPosition(), SoundEvents.PHANTOM_FLAP, SoundSource.NEUTRAL, 0.9f, 1.25f);
            sl.sendParticles(YANDERE_DUST, ribbon.getX(), ribbon.getY() + ribbon.getVisualHeight() * 0.75, ribbon.getZ(),
                    6, 0.26, 0.2, 0.26, 0.02);
            sl.sendParticles(ParticleTypes.ANGRY_VILLAGER, ribbon.getX(), ribbon.getY() + ribbon.getVisualHeight(), ribbon.getZ(),
                    2, 0.2, 0.15, 0.2, 0.01);
            ServerPlayNetworking.send(player, new CockroachVisualEventPayload(
                    CockroachVisualEventPayload.EVENT_YANDERE_PULSE, ribbon.getId(),
                    ribbon.blockPosition().getX(), ribbon.blockPosition().getY(), ribbon.blockPosition().getZ(), 18));
            String ribbonLine = RoachDialogue.pick(ribbon, RoachDialogue.JEALOUS_OTHER_MOB_RIBBON);
            if (cookie != null) {
                ribbon.sayLater(ribbonLine, 18);
            } else {
                ribbon.say(ribbonLine);
            }
            if (ribbon.getJealousy() >= 65) {
                ribbon.startYandereLock(sl, player);
            }
            triggered++;
        }
        return triggered;
    }

    /**
     * 玩家与其他同族蟑螂娘互动建立关系：允许同时与「曲奇 + 绯缎」姐妹俩建立关系而不吃醋，
     * 但一旦已拥有同变体（如第 2 只曲奇 / 第 2 只绯缎 / 第 3 只蟑螂娘）就会触发强烈吃醋！
     */
    public static int handleJealousyOnOtherRoach(ServerPlayer player, CockroachEntity otherRoach) {
        if (!(player.level() instanceof ServerLevel sl) || otherRoach == null) {
            return 0;
        }
        List<CockroachEntity> owned = sl.getEntitiesOfClass(CockroachEntity.class,
                player.getBoundingBox().inflate(24.0),
                e -> e.isAlive() && e != otherRoach && e.isTame() && e.isOwnedBy(player)
                        && !e.isStunnedOrDead() && !e.isSquashed() && !e.isTrapped());
        if (owned.isEmpty()) {
            return 0;
        }
        // 允许同时与 1 只曲奇 + 1 只绯缎姐妹建立关系，只有遇到同变体（第三者）才吃醋！
        boolean sameVariantOwned = owned.stream().anyMatch(e -> e.getVariant() == otherRoach.getVariant());
        if (!sameVariantOwned) {
            return 0;
        }
        AwayTracker tracker = trackers.computeIfAbsent(player.getUUID(), id -> new AwayTracker());
        if (tracker.jealousyCooldown > 0) {
            return 0;
        }
        tracker.jealousyCooldown = 200;

        CockroachEntity cookie = owned.stream()
                .filter(CockroachEntity::isCookie)
                .min(Comparator.comparingDouble(e -> e.distanceToSqr(player)))
                .orElse(null);
        CockroachEntity ribbon = owned.stream()
                .filter(CockroachEntity::isRibbon)
                .min(Comparator.comparingDouble(e -> e.distanceToSqr(player)))
                .orElse(null);

        int triggered = 0;
        if (cookie != null) {
            cookie.addJealousy(45);
            if (!cookie.isBusyLocked()) {
                cookie.setOrderedToSit(false);
                Vec3 mid = player.position().add(otherRoach.position()).scale(0.5);
                cookie.getNavigation().moveTo(mid.x, mid.y, mid.z, 1.32);
                cookie.playEmote(CockroachEmote.SCOUT, 50);
            }
            sl.sendParticles(YANDERE_DUST, cookie.getX(), cookie.getY() + cookie.getVisualHeight() * 0.8, cookie.getZ(),
                    4, 0.22, 0.18, 0.22, 0.02);
            sl.sendParticles(ParticleTypes.ANGRY_VILLAGER, cookie.getX(), cookie.getY() + cookie.getVisualHeight(), cookie.getZ(),
                    2, 0.2, 0.15, 0.2, 0.01);
            sl.sendParticles(ParticleTypes.HEART, cookie.getX(), cookie.getY() + cookie.getVisualHeight(), cookie.getZ(),
                    1, 0.15, 0.1, 0.15, 0.01);
            cookie.say(RoachDialogue.pick(cookie, RoachDialogue.JEALOUS_OTHER_ROACH_COOKIE));
            triggered++;
        }
        if (ribbon != null) {
            ribbon.addJealousy(45);
            if (!ribbon.isBusyLocked()) {
                ribbon.setOrderedToSit(false);
                ribbon.playEmote(CockroachEmote.WING_FLUTTER, 36);
            }
            if (!otherRoach.isInChest() && !otherRoach.isTrapped()) {
                Vec3 away = otherRoach.position().subtract(player.position());
                if (away.horizontalDistanceSqr() > 0.001) {
                    Vec3 nudge = new Vec3(away.x, 0, away.z).normalize().scale(1.55);
                    otherRoach.push(nudge.x, 0.30, nudge.z);
                    otherRoach.hurtMarked = true;
                }
            }
            sl.sendParticles(YANDERE_DUST, ribbon.getX(), ribbon.getY() + ribbon.getVisualHeight() * 0.75, ribbon.getZ(),
                    6, 0.26, 0.2, 0.26, 0.02);
            sl.sendParticles(ParticleTypes.ANGRY_VILLAGER, ribbon.getX(), ribbon.getY() + ribbon.getVisualHeight(), ribbon.getZ(),
                    2, 0.2, 0.15, 0.2, 0.01);
            ServerPlayNetworking.send(player, new CockroachVisualEventPayload(
                    CockroachVisualEventPayload.EVENT_YANDERE_PULSE, ribbon.getId(),
                    ribbon.blockPosition().getX(), ribbon.blockPosition().getY(), ribbon.blockPosition().getZ(), 18));
            ribbon.say(RoachDialogue.pick(ribbon, RoachDialogue.JEALOUS_OTHER_ROACH_RIBBON));
            if (ribbon.getJealousy() >= 70) {
                ribbon.startYandereLock(sl, player);
            }
            triggered++;
        }
        return triggered;
    }

    /** 玩家被敌对生物打伤：绯缎立刻起飞俯冲护主，曲奇冲过来塞暖心曲奇。 */
    public static int handleOwnerDamaged(ServerPlayer player, LivingEntity attacker) {
        if (!(player.level() instanceof ServerLevel sl)
                || attacker == null || !attacker.isAlive() || attacker == player
                || attacker instanceof Player || attacker instanceof CockroachEntity
                || (attacker instanceof TamableAnimal ta && ta.isOwnedBy(player))) {
            return 0;
        }
        List<CockroachEntity> companions = sl.getEntitiesOfClass(CockroachEntity.class,
                player.getBoundingBox().inflate(20.0),
                e -> e.isAlive() && e.isTame() && e.isOwnedBy(player) && e.isCaring());
        if (companions.isEmpty()) {
            return 0;
        }

        CockroachEntity ribbon = companions.stream()
                .filter(CockroachEntity::isRibbon)
                .min(Comparator.comparingDouble(e -> e.distanceToSqr(player)))
                .orElse(null);
        CockroachEntity cookie = companions.stream()
                .filter(CockroachEntity::isCookie)
                .min(Comparator.comparingDouble(e -> e.distanceToSqr(player)))
                .orElse(null);

        int count = 0;
        boolean ribbonActed = false;
        boolean cookieActed = false;
        if (ribbon != null && ribbon.defendOwnerAgainst(sl, player, attacker)) {
            ribbonActed = true;
            count++;
        }
        if (cookie != null && cookie.defendOwnerAgainst(sl, player, attacker)) {
            cookieActed = true;
            count++;
        }
        AwayTracker tracker = trackers.computeIfAbsent(player.getUUID(), id -> new AwayTracker());
        if (count > 0 && tracker.guardCooldown <= 0) {
            tracker.guardCooldown = 160;
            if (cookieActed) {
                cookie.say(RoachDialogue.pick(cookie, RoachDialogue.GUARD_OWNER_COOKIE));
            }
            if (ribbonActed) {
                String ribbonLine = RoachDialogue.pick(ribbon, RoachDialogue.GUARD_OWNER_RIBBON);
                if (cookieActed) {
                    ribbon.sayLater(ribbonLine, 18);
                } else {
                    ribbon.say(ribbonLine);
                }
            }
        }
        return count;
    }

    /** 玩家上床睡觉：姐妹俩钻进被窝两侧并触发雌小鬼 × 傲娇毒舌争位置吵架！ */
    public static int handlePlayerStartSleeping(ServerPlayer player, BlockPos bedPos) {
        if (!(player.level() instanceof ServerLevel sl)) {
            return 0;
        }
        AABB area = new AABB(bedPos).inflate(22.0);
        List<CockroachEntity> companions = sl.getEntitiesOfClass(CockroachEntity.class, area,
                e -> e.isAlive() && ((e.isTame() && e.isOwnedBy(player)) || e.isCaring()));
        AwayTracker tracker = trackers.computeIfAbsent(player.getUUID(), id -> new AwayTracker());
        if (companions.isEmpty()) {
            // 检测是否在远离家的陌生床上睡觉
            BlockPos knownHome = tracker.lastKnownHomePos;
            if (knownHome == null) {
                List<CockroachEntity> farFamily = sl.getEntitiesOfClass(CockroachEntity.class,
                        new AABB(bedPos).inflate(128.0),
                        e -> e.isAlive() && e.isTame() && e.isOwnedBy(player) && e.isFamily() && e.getHomePos() != null);
                if (!farFamily.isEmpty()) {
                    knownHome = farFamily.getFirst().getHomePos();
                    tracker.lastKnownHomePos = knownHome.immutable();
                }
            }
            if (knownHome != null && bedPos.distSqr(knownHome) > 24.0 * 24.0) {
                tracker.sleptOutsideHome = true;
            }
            return 0;
        }
        tracker.lastKnownHomePos = bedPos.immutable();
        tracker.sleptOutsideHome = false;

        CockroachEntity cookie = companions.stream()
                .filter(CockroachEntity::isCookie)
                .min(Comparator.comparingDouble(e -> e.distanceToSqr(player)))
                .orElse(null);
        CockroachEntity ribbon = companions.stream()
                .filter(CockroachEntity::isRibbon)
                .min(Comparator.comparingDouble(e -> e.distanceToSqr(player)))
                .orElse(null);

        boolean yandereNight = (cookie != null && cookie.getJealousy() >= 40)
                || (ribbon != null && ribbon.getJealousy() >= 40);
        int count = 0;
        if (yandereNight) {
            CockroachEntity pulseSource = ribbon != null ? ribbon : cookie;
            if (cookie != null) {
                cookie.enterCuddleBed(bedPos, -1, 0, true);
                cookie.say(RoachDialogue.pick(cookie, RoachDialogue.YANDERE_BED_STARE_COOKIE), 95);
                count++;
            }
            if (ribbon != null) {
                ribbon.enterCuddleBed(bedPos, 1, 0, true);
                String line = RoachDialogue.pick(ribbon, RoachDialogue.YANDERE_BED_STARE_RIBBON);
                if (cookie != null) ribbon.sayLater(line, 22);
                else { ribbon.say(line, 95); }
                count++;
            }
            sl.sendParticles(YANDERE_DUST, bedPos.getX() + 0.5, bedPos.getY() + 1.1, bedPos.getZ() + 0.5,
                    10, 0.55, 0.25, 0.55, 0.02);
            sl.playSound(null, bedPos, JRSounds.ASCARIS_HEARTBEAT, SoundSource.NEUTRAL, 0.65f, 0.92f);
            if (pulseSource != null) {
                ServerPlayNetworking.send(player, new CockroachVisualEventPayload(
                        CockroachVisualEventPayload.EVENT_YANDERE_PULSE, pulseSource.getId(),
                        bedPos.getX(), bedPos.getY(), bedPos.getZ(), 24));
            }
        } else if (cookie != null && ribbon != null) {
            cookie.addAffection(15);
            ribbon.addAffection(15);
            cookie.addJealousy(-30);
            ribbon.addJealousy(-30);
            cookie.enterCuddleBed(bedPos, -1, 60);
            ribbon.enterCuddleBed(bedPos, 1, 60);
            String[] set = RoachDialogue.pickSleepBickerSet(cookie.getRandom());
            cookie.say(set[0], 80);
            ribbon.sayLater(set[1], 25);
            cookie.sayLater(set[2], 65);
            sl.sendParticles(ParticleTypes.HEART, bedPos.getX() + 0.5, bedPos.getY() + 1.25, bedPos.getZ() + 0.5,
                    6, 0.55, 0.25, 0.55, 0.02);
            sl.playSound(null, bedPos, SoundEvents.CHEST_CLOSE, SoundSource.NEUTRAL, 0.35f, 1.4f);
            count = 2;
        } else if (cookie != null) {
            cookie.addAffection(15);
            cookie.addJealousy(-30);
            cookie.enterCuddleBed(bedPos, -1, 0);
            cookie.say(RoachDialogue.pick(cookie, RoachDialogue.SLEEP_SOLO_COOKIE));
            sl.sendParticles(ParticleTypes.HEART, bedPos.getX() + 0.5, bedPos.getY() + 1.15, bedPos.getZ() + 0.5,
                    4, 0.35, 0.2, 0.35, 0.02);
            count = 1;
        } else if (ribbon != null) {
            ribbon.addAffection(15);
            ribbon.addJealousy(-30);
            ribbon.enterCuddleBed(bedPos, 1, 0);
            ribbon.say(RoachDialogue.pick(ribbon, RoachDialogue.SLEEP_SOLO_RIBBON));
            sl.sendParticles(ParticleTypes.HEART, bedPos.getX() + 0.5, bedPos.getY() + 1.25, bedPos.getZ() + 0.5,
                    3, 0.35, 0.2, 0.35, 0.02);
            count = 1;
        }
        return count;
    }

    /** 玩家醒来：陪睡的姐妹退出床边，并在枕边留下一块「暖乎乎的早安曲奇」+ 安心回血！ */
    public static boolean handlePlayerStopSleeping(ServerPlayer player, @Nullable BlockPos bedPos) {
        if (!(player.level() instanceof ServerLevel sl)) {
            return false;
        }
        BlockPos center = bedPos != null ? bedPos : player.blockPosition();
        List<CockroachEntity> cuddlers = sl.getEntitiesOfClass(CockroachEntity.class,
                new AABB(center).inflate(16.0),
                e -> e.isAlive() && e.isCuddlingBed());
        if (cuddlers.isEmpty()) {
            return false;
        }
        CockroachEntity cookie = null;
        CockroachEntity ribbon = null;
        boolean wasYandereNight = false;
        for (CockroachEntity r : cuddlers) {
            if (r.isCookie() && cookie == null) cookie = r;
            if (r.isRibbon() && ribbon == null) ribbon = r;
            if (r.isBedYandereStaring()) {
                wasYandereNight = true;
                r.addJealousy(-25);
            }
            r.exitCuddleBed();
            r.playEmote(CockroachEmote.GIVE_CARE);
        }

        ItemStack gift = namedItem(Items.COOKIE, "§6暖乎乎的早安曲奇");
        if (!player.getInventory().add(gift)) {
            ItemEntity drop = new ItemEntity(sl, player.getX(), player.getY() + 0.5, player.getZ(), gift);
            drop.setDefaultPickUpDelay();
            sl.addFreshEntity(drop);
        }
        player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 600, 0, false, true));

        String[] cookieWake = wasYandereNight ? RoachDialogue.YANDERE_WAKE_INNOCENT_COOKIE : RoachDialogue.WAKE_UP_COOKIE;
        String[] ribbonWake = wasYandereNight ? RoachDialogue.YANDERE_WAKE_INNOCENT_RIBBON : RoachDialogue.WAKE_UP_RIBBON;
        if (cookie != null && ribbon != null) {
            cookie.say(RoachDialogue.pick(cookie, cookieWake));
            ribbon.sayLater(RoachDialogue.pick(ribbon, ribbonWake), 20);
        } else if (cookie != null) {
            cookie.say(RoachDialogue.pick(cookie, cookieWake));
        } else if (ribbon != null) {
            ribbon.say(RoachDialogue.pick(ribbon, ribbonWake));
        }
        return true;
    }

    /** 偷偷留吃的（曲奇往箱子塞命名饼干）& 嘴硬添炭（绯缎给空炉添煤炭，或往箱子塞烤土豆）。 */
    public static boolean tryLeaveFamilyCare(ServerLevel sl, CockroachEntity roach) {
        if (!roach.isCaring()) {
            return false;
        }
        BlockPos home = roach.getHomePos() != null ? roach.getHomePos() : roach.blockPosition();
        if (roach.isRibbon()) {
            // 优先给家里有原料但没燃料的熔炉偷偷塞煤炭
            for (int dx = -8; dx <= 8; dx++) {
                for (int dy = -2; dy <= 3; dy++) {
                    for (int dz = -8; dz <= 8; dz++) {
                        BlockPos p = home.offset(dx, dy, dz);
                        BlockEntity be = sl.getBlockEntity(p);
                        if (be instanceof AbstractFurnaceBlockEntity furnace) {
                            if (!furnace.getItem(0).isEmpty() && furnace.getItem(1).isEmpty()) {
                                furnace.setItem(1, new ItemStack(Items.COAL, 1));
                                furnace.setChanged();
                                sl.sendParticles(ParticleTypes.FLAME, p.getX() + 0.5, p.getY() + 0.8, p.getZ() + 0.5,
                                        4, 0.15, 0.15, 0.15, 0.01);
                                roach.playEmote(CockroachEmote.GIVE_CARE);
                                notifyCaughtDoingCare(sl, roach, RoachDialogue.CAUGHT_COAL_RIBBON);
                                return true;
                            }
                        }
                    }
                }
            }
            // 没有空炉子时，往家里箱子偷偷塞一块绯缎嘴硬留下的烤土豆（满羁绊/吃醋时带微病娇独占命名）
            boolean possessive = roach.isFamily() && (roach.isJealous() || sl.getRandom().nextFloat() < 0.35f);
            String ribbonName = possessive ? "§d不准吃别人给的东西（绯缎留）" : "§d绯缎嘴硬留下的烤土豆";
            boolean ok = insertNamedSnackIntoChest(sl, home, Items.BAKED_POTATO, ribbonName);
            if (ok) {
                roach.playEmote(CockroachEmote.GIVE_CARE);
                notifyCaughtDoingCare(sl, roach, RoachDialogue.CAUGHT_SNACK_RIBBON);
            }
            return ok;
        } else {
            boolean possessive = roach.isFamily() && (roach.isJealous() || sl.getRandom().nextFloat() < 0.35f);
            String cookieName = possessive ? "§6只准吃曲奇做的饼干♡" : "§6曲奇偷偷留给你的饼干";
            boolean ok = insertNamedSnackIntoChest(sl, home, Items.COOKIE, cookieName);
            if (ok) {
                roach.playEmote(CockroachEmote.GIVE_CARE);
                notifyCaughtDoingCare(sl, roach, RoachDialogue.CAUGHT_SNACK_COOKIE);
            }
            return ok;
        }
    }

    /** 偷偷添煤或塞零食时恰好被主人撞见：脸红嘴硬回应！ */
    private static void notifyCaughtDoingCare(ServerLevel sl, CockroachEntity roach, String[] linePool) {
        if (!(roach.getOwner() instanceof ServerPlayer owner) || owner.level() != sl) {
            return;
        }
        if (roach.distanceToSqr(owner) > 12.0 * 12.0 || !owner.hasLineOfSight(roach)) {
            return;
        }
        AwayTracker tracker = trackers.computeIfAbsent(owner.getUUID(), id -> new AwayTracker());
        if (tracker.caughtCareCooldown > 0) {
            return;
        }
        tracker.caughtCareCooldown = 400;
        roach.setExpressionOverride(CockroachExpression.BLUSH, 50);
        roach.say(RoachDialogue.pick(roach, linePool));
    }

    /** 吃掉姐妹专属命名的食物后触发双向闭环惊喜反馈！ */
    public static void onPlayerFinishedEating(Player player, ItemStack consumed) {
        if (!(player.level() instanceof ServerLevel sl) || consumed.isEmpty()
                || !consumed.has(DataComponents.CUSTOM_NAME)) {
            return;
        }
        String customName = consumed.getHoverName().getString();
        boolean fromCookie = customName.contains("曲奇");
        boolean fromRibbon = customName.contains("绯缎");
        if (!fromCookie && !fromRibbon) {
            return;
        }
        List<CockroachEntity> sisters = sl.getEntitiesOfClass(CockroachEntity.class,
                player.getBoundingBox().inflate(16.0),
                e -> e.isAlive() && e.isTame() && e.isOwnedBy(player) && !e.isBusyLocked());
        CockroachEntity target = sisters.stream()
                .filter(e -> (fromRibbon && e.isRibbon()) || (fromCookie && e.isCookie()))
                .min(Comparator.comparingDouble(e -> e.distanceToSqr(player)))
                .orElse(null);
        if (target == null) {
            return;
        }
        player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 0, false, true));
        target.addAffection(6);
        if (target.getJealousy() > 0) {
            target.addJealousy(-15);
        }
        sl.sendParticles(ParticleTypes.HEART, target.getX(), target.getY() + target.getVisualHeight(), target.getZ(),
                5, 0.22, 0.16, 0.22, 0.02);
        if (target.isRibbon()) {
            target.playEmote(CockroachEmote.WAVE);
            target.setExpressionOverride(CockroachExpression.BLUSH, 50);
            target.say(RoachDialogue.pick(target, RoachDialogue.EAT_CARE_SNACK_RIBBON));
        } else {
            target.playEmote(target.isFamily() ? CockroachEmote.DANCE : CockroachEmote.HOP);
            target.say(RoachDialogue.pick(target, RoachDialogue.EAT_CARE_SNACK_COOKIE));
        }
    }

    /** 曲奇主动喂饥饿主人 & 绯缎嘴硬递烤土豆。 */
    public static boolean tryFeedHungryOwner(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel sl)
                || player.getFoodData().getFoodLevel() > 14
                || player.isSleeping() || player.isSpectator()) {
            return false;
        }
        AwayTracker tracker = trackers.computeIfAbsent(player.getUUID(), id -> new AwayTracker());
        if (tracker.feedOwnerCooldown > 0) {
            return false;
        }
        List<CockroachEntity> helpers = sl.getEntitiesOfClass(CockroachEntity.class,
                player.getBoundingBox().inflate(12.0),
                e -> e.isAlive() && e.isTame() && e.isOwnedBy(player)
                        && !e.isOrderedToSit() && !e.isBusyLocked());
        if (helpers.isEmpty()) {
            return false;
        }
        CockroachEntity helper = helpers.stream()
                .min(Comparator.comparingInt(CockroachEntity::getVariant)
                        .thenComparingDouble(e -> e.distanceToSqr(player)))
                .orElse(null);
        if (helper == null) {
            return false;
        }
        tracker.feedOwnerCooldown = 600;
        helper.playEmote(CockroachEmote.GIVE_CARE);
        helper.addAffection(5);
        sl.sendParticles(ParticleTypes.HEART, player.getX(), player.getY() + 1.2, player.getZ(),
                4, 0.25, 0.18, 0.25, 0.02);
        sl.playSound(null, player.blockPosition(), SoundEvents.GENERIC_EAT.value(), SoundSource.PLAYERS, 0.7f, 1.15f);
        if (helper.isCookie()) {
            helper.getNavigation().moveTo(player, 1.32);
            player.getFoodData().eat(4, 0.5f);
            if (player.getHealth() < player.getMaxHealth()) {
                player.heal(2.0f);
            }
            helper.say(RoachDialogue.pick(helper, RoachDialogue.FEED_HUNGRY_OWNER_COOKIE));
            player.sendOverlayMessage(Component.literal("§6曲奇踮起脚把一块暖呼呼的曲奇喂进你嘴里 ♡"));
        } else {
            if (helper.canFly() && helper.distanceToSqr(player) > 9.0) {
                helper.startFlying(player.position().add(1.1, 0.9, 0.6), 40);
            } else {
                helper.getNavigation().moveTo(player, 1.28);
            }
            player.getFoodData().eat(5, 0.6f);
            helper.say(RoachDialogue.pick(helper, RoachDialogue.FEED_HUNGRY_OWNER_RIBBON));
            player.sendOverlayMessage(Component.literal("§d绯缎嘴硬地把一块热烤土豆塞进了你手里"));
        }
        return true;
    }

    /** 《病娇蛔虫娘》跨界吃醋彩蛋：检测到寄居或同行蛔虫娘时触发双姐妹吃醋吐槽。 */
    public static int tryAscarisCrossover(ServerPlayer player, boolean force) {
        if (!(player.level() instanceof ServerLevel sl)) {
            return 0;
        }
        AwayTracker tracker = trackers.computeIfAbsent(player.getUUID(), id -> new AwayTracker());
        if (!force && tracker.ascarisCrossoverCooldown > 0) {
            return 0;
        }
        if (!force) {
            boolean hasHosted = AscarisHostController.hasHostedAscaris(player);
            boolean hasNearby = !hasHosted && !sl.getEntitiesOfClass(AscarisEntity.class,
                    player.getBoundingBox().inflate(10.0),
                    a -> a.isAlive() && a.isTame() && a.isOwnedBy(player)).isEmpty();
            if (!hasHosted && !hasNearby) {
                return 0;
            }
        }
        List<CockroachEntity> sisters = sl.getEntitiesOfClass(CockroachEntity.class,
                player.getBoundingBox().inflate(12.0),
                e -> e.isAlive() && e.isTame() && e.isOwnedBy(player)
                        && !e.isStunnedOrDead() && !e.isSquashed() && !e.isTrapped());
        if (sisters.isEmpty()) {
            return 0;
        }
        CockroachEntity cookie = sisters.stream()
                .filter(CockroachEntity::isCookie)
                .min(Comparator.comparingDouble(e -> e.distanceToSqr(player)))
                .orElse(null);
        CockroachEntity ribbon = sisters.stream()
                .filter(CockroachEntity::isRibbon)
                .min(Comparator.comparingDouble(e -> e.distanceToSqr(player)))
                .orElse(null);

        tracker.ascarisCrossoverCooldown = 6000;
        int triggered = 0;
        if (cookie != null) {
            cookie.addJealousy(20);
            if (!cookie.isBusyLocked()) {
                cookie.playEmote(CockroachEmote.SCOUT, 56);
            }
            cookie.say(RoachDialogue.pick(cookie, RoachDialogue.CROSSOVER_ASCARIS_COOKIE));
            sl.sendParticles(ParticleTypes.ANGRY_VILLAGER, cookie.getX(), cookie.getY() + cookie.getVisualHeight(), cookie.getZ(),
                    2, 0.2, 0.15, 0.2, 0.01);
            triggered++;
        }
        if (ribbon != null) {
            ribbon.addJealousy(20);
            if (!ribbon.isBusyLocked()) {
                ribbon.playEmote(CockroachEmote.WING_FLUTTER, 36);
            }
            String ribbonLine = RoachDialogue.pick(ribbon, RoachDialogue.CROSSOVER_ASCARIS_RIBBON);
            if (cookie != null) {
                ribbon.sayLater(ribbonLine, 26);
            } else {
                ribbon.say(ribbonLine);
            }
            sl.sendParticles(ParticleTypes.ANGRY_VILLAGER, ribbon.getX(), ribbon.getY() + ribbon.getVisualHeight(), ribbon.getZ(),
                    2, 0.2, 0.15, 0.2, 0.01);
            triggered++;
        }
        return triggered;
    }

    private static boolean insertNamedSnackIntoChest(ServerLevel sl, BlockPos home, net.minecraft.world.item.Item item, String name) {
        for (int dx = -8; dx <= 8; dx++) {
            for (int dy = -2; dy <= 3; dy++) {
                for (int dz = -8; dz <= 8; dz++) {
                    BlockPos p = home.offset(dx, dy, dz);
                    if (!(sl.getBlockEntity(p) instanceof ChestBlockEntity chest)) {
                        continue;
                    }
                    // 防止塞爆箱子：同名留食少于 3 个才放
                    int existing = 0;
                    int emptySlot = -1;
                    for (int i = 0; i < chest.getContainerSize(); i++) {
                        ItemStack s = chest.getItem(i);
                        if (s.isEmpty() && emptySlot < 0) {
                            emptySlot = i;
                        } else if (!s.isEmpty() && s.is(item) && s.has(DataComponents.CUSTOM_NAME)) {
                            existing += s.getCount();
                        }
                    }
                    if (existing >= 3 || emptySlot < 0) {
                        continue;
                    }
                    chest.setItem(emptySlot, namedItem(item, name));
                    chest.setChanged();
                    sl.sendParticles(ParticleTypes.HEART, p.getX() + 0.5, p.getY() + 1.0, p.getZ() + 0.5,
                            2, 0.2, 0.1, 0.2, 0.01);
                    return true;
                }
            }
        }
        return false;
    }

    /** 触发「等你回家」重逢演出：曲奇迎上、绯缎傲娇毒舌关心，残血时还会额外喂曲奇回血！ */
    public static int triggerHomecoming(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel sl)) {
            return 0;
        }
        List<CockroachEntity> companions = sl.getEntitiesOfClass(CockroachEntity.class,
                player.getBoundingBox().inflate(24.0),
                e -> e.isAlive() && e.isTame() && e.isOwnedBy(player));
        if (companions.isEmpty()) {
            return 0;
        }

        boolean rainyOrNight = sl.isRaining() || (sl.getOverworldClockTime() % 24000L >= 13000L);
        boolean injured = player.getHealth() < player.getMaxHealth() * 0.6f;

        AwayTracker tracker = trackers.computeIfAbsent(player.getUUID(), id -> new AwayTracker());
        boolean sleptOutside = tracker.sleptOutsideHome;
        boolean longAway = tracker.longAway;
        tracker.sleptOutsideHome = false;
        tracker.longAway = false;

        CockroachEntity cookie = companions.stream().filter(CockroachEntity::isCookie).findFirst().orElse(null);
        CockroachEntity ribbon = companions.stream().filter(CockroachEntity::isRibbon).findFirst().orElse(null);

        int greeted = 0;
        if (cookie != null) {
            cookie.addAffection(10);
            if (cookie.isInChest()) cookie.exitChest();
            cookie.setOrderedToSit(false);
            cookie.getNavigation().moveTo(player, 1.28);
            tryLeaveFamilyCare(sl, cookie);
            if (sleptOutside && cookie.isFamily()) {
                cookie.addJealousy(25);
                cookie.playEmote(CockroachEmote.SCOUT);
                cookie.say(RoachDialogue.pick(cookie, RoachDialogue.HOMECOMING_STRANGER_BED_COOKIE));
            } else if (longAway && cookie.isFamily() && !injured) {
                cookie.addJealousy(20);
                cookie.playEmote(CockroachEmote.HOP);
                cookie.say(RoachDialogue.pick(cookie, RoachDialogue.HOMECOMING_LONG_AWAY_COOKIE));
            } else if (injured) {
                cookie.playEmote(CockroachEmote.GIVE_CARE);
                cookie.say(RoachDialogue.pick(cookie, RoachDialogue.HOMECOMING_INJURED_COOKIE));
            } else {
                cookie.playEmote(CockroachEmote.HOP);
                cookie.say(RoachDialogue.pick(cookie, rainyOrNight
                        ? RoachDialogue.HOMECOMING_RAIN_NIGHT_COOKIE
                        : RoachDialogue.HOMECOMING_NORMAL_COOKIE));
            }
            sl.sendParticles(ParticleTypes.HEART, cookie.getX(), cookie.getY() + cookie.getVisualHeight(), cookie.getZ(),
                    4, 0.2, 0.15, 0.2, 0.02);
            if (injured) {
                ItemEntity drop = new ItemEntity(sl, player.getX(), player.getY() + 0.4, player.getZ(),
                        namedItem(Items.COOKIE, "§6曲奇急忙塞给你的暖心曲奇"));
                drop.setDefaultPickUpDelay();
                sl.addFreshEntity(drop);
            }
            greeted++;
        }
        if (ribbon != null) {
            ribbon.addAffection(10);
            if (ribbon.isInChest()) ribbon.exitChest();
            ribbon.setOrderedToSit(false);
            boolean ribbonSniffing = sleptOutside && ribbon.isFamily();
            if (ribbonSniffing) {
                ribbon.getNavigation().moveTo(player, 1.25);
            } else if (ribbon.canFly()) {
                Vec3 perch = player.position().add(1.4, 1.2, 0.6);
                ribbon.startFlying(perch, 45);
            }
            tryLeaveFamilyCare(sl, ribbon);
            boolean stagger = cookie != null;
            if (ribbonSniffing) {
                ribbon.addJealousy(25);
                ribbon.playEmote(CockroachEmote.SCOUT);
                String line = RoachDialogue.pick(ribbon, RoachDialogue.HOMECOMING_STRANGER_BED_RIBBON);
                if (stagger) ribbon.sayLater(line, 18);
                else { ribbon.say(line); }
            } else if (longAway && ribbon.isFamily() && !injured) {
                ribbon.addJealousy(20);
                if (!ribbon.isFlying()) {
                    ribbon.playEmote(CockroachEmote.WAVE);
                }
                String line = RoachDialogue.pick(ribbon, RoachDialogue.HOMECOMING_LONG_AWAY_RIBBON);
                if (stagger) ribbon.sayLater(line, 18);
                else { ribbon.say(line); }
            } else {
                if (injured) {
                    ribbon.playEmote(CockroachEmote.GIVE_CARE);
                    player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 120, 0, false, true));
                    String line = RoachDialogue.pick(ribbon, RoachDialogue.HOMECOMING_INJURED_RIBBON);
                    if (stagger) ribbon.sayLater(line, 18);
                    else { ribbon.say(line); }
                } else {
                    if (!ribbon.isFlying()) {
                        ribbon.playEmote(CockroachEmote.WAVE);
                    }
                    String line = RoachDialogue.pick(ribbon, rainyOrNight
                            ? RoachDialogue.HOMECOMING_RAIN_NIGHT_RIBBON
                            : RoachDialogue.HOMECOMING_NORMAL_RIBBON);
                    if (stagger) ribbon.sayLater(line, 18);
                    else { ribbon.say(line); }
                }
            }
            if (ribbonSniffing && injured) {
                player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 120, 0, false, true));
            }
            sl.sendParticles(ParticleTypes.HEART, ribbon.getX(), ribbon.getY() + ribbon.getVisualHeight(), ribbon.getZ(),
                    3, 0.2, 0.15, 0.2, 0.02);
            greeted++;
        }
        return greeted;
    }

    private static ItemStack namedItem(net.minecraft.world.item.Item item, String name) {
        ItemStack stack = new ItemStack(item);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        return stack;
    }

    public static void markCarryRescueCooldown(ServerPlayer player, int ticks) {
        AwayTracker tracker = trackers.computeIfAbsent(player.getUUID(), id -> new AwayTracker());
        tracker.carryRescueCooldown = Math.max(0, ticks);
    }

    /** 绝境救援落地后曲奇联动：从箱子/待命状态飞奔而来塞压惊曲奇。 */
    public static void triggerCookiePostRescueReaction(ServerLevel sl, ServerPlayer player, CockroachEntity ribbon) {
        CockroachEntity cookie = sl.getEntitiesOfClass(CockroachEntity.class,
                        player.getBoundingBox().inflate(24.0),
                        e -> e.isAlive() && e != ribbon && e.isCookie() && e.isTame() && e.isOwnedBy(player)
                                && !e.isTrapped() && !e.isSquashed() && !e.isStunnedOrDead() && !e.isCuddlingBed())
                .stream()
                .min(Comparator.comparingDouble(e -> e.distanceToSqr(player)))
                .orElse(null);
        if (cookie == null) {
            return;
        }
        if (cookie.isInChest()) {
            cookie.exitChest();
        }
        cookie.setOrderedToSit(false);
        cookie.getNavigation().moveTo(player, 1.38);
        cookie.playEmote(CockroachEmote.GIVE_CARE);
        ItemEntity drop = new ItemEntity(sl, player.getX(), player.getY() + 0.4, player.getZ(),
                namedItem(Items.COOKIE, "§6曲奇吓哭塞给你的压惊曲奇"));
        drop.setDefaultPickUpDelay();
        sl.addFreshEntity(drop);
        sl.sendParticles(ParticleTypes.HEART, cookie.getX(), cookie.getY() + cookie.getVisualHeight(), cookie.getZ(),
                4, 0.2, 0.15, 0.2, 0.02);
        cookie.sayLater(RoachDialogue.pick(cookie, RoachDialogue.RESCUE_AFTERMATH_COOKIE), 28);
    }

    /** 绯缎膝枕联动：曲奇发现主人枕在姐姐腿上时跑过来嘟嘴求下次轮到自己。 */
    public static void triggerCookieLapPillowReaction(ServerLevel sl, ServerPlayer player, CockroachEntity ribbon) {
        CockroachEntity cookie = sl.getEntitiesOfClass(CockroachEntity.class,
                        player.getBoundingBox().inflate(16.0),
                        e -> e.isAlive() && e != ribbon && e.isCookie() && e.isTame() && e.isOwnedBy(player)
                                && !e.isBusyLocked())
                .stream()
                .min(Comparator.comparingDouble(e -> e.distanceToSqr(player)))
                .orElse(null);
        if (cookie == null) {
            return;
        }
        cookie.setOrderedToSit(false);
        float yawRad = ribbon.yBodyRot * (float) (Math.PI / 180.0);
        double sideX = Math.cos(yawRad) * 1.15;
        double sideZ = Math.sin(yawRad) * 1.15;
        cookie.getNavigation().moveTo(ribbon.getX() + sideX, ribbon.getY(), ribbon.getZ() + sideZ, 1.25);
        cookie.playEmote(CockroachEmote.HOP, 44);
        sl.sendParticles(ParticleTypes.HEART, cookie.getX(), cookie.getY() + cookie.getVisualHeight(), cookie.getZ(),
                2, 0.16, 0.12, 0.16, 0.02);
        cookie.sayLater(RoachDialogue.pick(cookie, RoachDialogue.LAP_PILLOW_COOKIE_POUT), 24);
    }

    /** 曲奇反向膝枕联动：绯缎看见曲奇赖在主人腿上时在旁边脸红傲娇吐槽。 */
    public static void triggerRibbonCookieLapReaction(ServerLevel sl, ServerPlayer player, CockroachEntity cookie) {
        CockroachEntity ribbon = sl.getEntitiesOfClass(CockroachEntity.class,
                        player.getBoundingBox().inflate(16.0),
                        e -> e.isAlive() && e != cookie && e.isRibbon() && e.isTame() && e.isOwnedBy(player)
                                && !e.isBusyLocked())
                .stream()
                .min(Comparator.comparingDouble(e -> e.distanceToSqr(player)))
                .orElse(null);
        if (ribbon == null) {
            return;
        }
        ribbon.setOrderedToSit(false);
        float yawRad = cookie.yBodyRot * (float) (Math.PI / 180.0);
        double sideX = Math.cos(yawRad) * 1.25;
        double sideZ = Math.sin(yawRad) * 1.25;
        ribbon.getNavigation().moveTo(cookie.getX() + sideX, cookie.getY(), cookie.getZ() + sideZ, 1.22);
        ribbon.playEmote(CockroachEmote.WING_FLUTTER, 32);
        ribbon.setExpressionOverride(CockroachExpression.BLUSH, 60);
        sl.sendParticles(ParticleTypes.HEART, ribbon.getX(), ribbon.getY() + ribbon.getVisualHeight(), ribbon.getZ(),
                2, 0.16, 0.12, 0.16, 0.02);
        ribbon.sayLater(RoachDialogue.pick(ribbon, RoachDialogue.COOKIE_LAP_RIBBON_REACT), 24);
    }

    /** 高空坠落 / 岩浆绝境自动救援：36 格内已驯服绯缎无视坐下与躲箱，全速俯冲追击接住玩家。 */
    public static boolean tryMidAirRescue(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel sl)
                || player.isSpectator()
                || player.isPassenger()
                || player.getAbilities().flying
                || player.isFallFlying()) {
            return false;
        }
        boolean inLava = player.isInLava();
        boolean falling = !player.onGround() && !player.isInWater()
                && player.fallDistance >= 3.5f && player.getDeltaMovement().y < -0.38;
        if (!inLava && !falling) {
            return false;
        }
        // 病娇高空抛下演出进行中时暂缓普通自动救援，让绯缎自己演绎松手悬念与反悔极限接住
        boolean inSkyDrop = !sl.getEntitiesOfClass(CockroachEntity.class,
                player.getBoundingBox().inflate(40.0),
                e -> e.isAlive() && e.isRibbon() && e.isOwnedBy(player) && e.isYandereSkyDropping(player)).isEmpty();
        if (inSkyDrop) {
            return false;
        }
        AwayTracker tracker = trackers.computeIfAbsent(player.getUUID(), id -> new AwayTracker());
        if (tracker.carryRescueCooldown > 0) {
            return false;
        }
        CockroachEntity ribbon = sl.getEntitiesOfClass(CockroachEntity.class,
                        player.getBoundingBox().inflate(36.0),
                        e -> e.isAlive() && e.isRibbon() && e.isTame() && e.isOwnedBy(player)
                                && !e.isCarryingPlayer() && !e.isRescueSprinting()
                                && !e.isTrapped() && !e.isSquashed()
                                && !e.isStunnedOrDead() && !e.isCuddlingBed())
                .stream()
                .min(Comparator.comparingDouble(e -> e.distanceToSqr(player)))
                .orElse(null);
        if (ribbon == null) {
            return false;
        }
        double distSq = ribbon.distanceToSqr(player);
        if (distSq <= 3.2 * 3.2
                || CockroachEntity.isImminentImpact(sl, player)
                || (inLava && distSq <= 25.0)) {
            return ribbon.catchPlayerInMidAirRescue(sl, player, inLava);
        }
        return ribbon.startRescueSprint(sl, player, inLava);
    }

    private static void onServerTick(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            AwayTracker tracker = trackers.computeIfAbsent(player.getUUID(), id -> new AwayTracker());
            if (tracker.carryRescueCooldown > 0) {
                tracker.carryRescueCooldown--;
            }
            tryMidAirRescue(player);
        }

        if (++careTickCounter >= 1200) {
            careTickCounter = 0;
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                if (!(player.level() instanceof ServerLevel sl)) continue;
                List<CockroachEntity> caring = sl.getEntitiesOfClass(CockroachEntity.class,
                        player.getBoundingBox().inflate(24.0),
                        e -> e.isAlive() && e.isCaring() && !e.isInChest());
                for (CockroachEntity r : caring) {
                    tryLeaveFamilyCare(sl, r);
                }
            }
        }

        if (++tickCounter < 40) {
            return;
        }
        tickCounter = 0;

        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!(player.level() instanceof ServerLevel sl)) continue;
            AwayTracker tracker = trackers.computeIfAbsent(player.getUUID(), id -> new AwayTracker());
            if (tracker.homecomingCooldown > 0) {
                tracker.homecomingCooldown = Math.max(0, tracker.homecomingCooldown - 40);
            }
            if (tracker.jealousyCooldown > 0) {
                tracker.jealousyCooldown = Math.max(0, tracker.jealousyCooldown - 40);
            }
            if (tracker.guardCooldown > 0) {
                tracker.guardCooldown = Math.max(0, tracker.guardCooldown - 40);
            }
            if (tracker.feedOwnerCooldown > 0) {
                tracker.feedOwnerCooldown = Math.max(0, tracker.feedOwnerCooldown - 40);
            }
            if (tracker.idleCareCooldown > 0) {
                tracker.idleCareCooldown = Math.max(0, tracker.idleCareCooldown - 40);
            }
            if (tracker.caughtCareCooldown > 0) {
                tracker.caughtCareCooldown = Math.max(0, tracker.caughtCareCooldown - 40);
            }
            if (tracker.ascarisCrossoverCooldown > 0) {
                tracker.ascarisCrossoverCooldown = Math.max(0, tracker.ascarisCrossoverCooldown - 40);
            }

            // 饥饿主人主动投喂
            if (player.getFoodData().getFoodLevel() <= 14 && tracker.feedOwnerCooldown <= 0) {
                tryFeedHungryOwner(player);
            }

            // 发呆/挂机凑近贴贴 & 室外淋雨关心
            Vec3 curPos = player.position();
            if (!player.isSleeping() && !player.isPassenger()
                    && tracker.lastPos != null && curPos.distanceToSqr(tracker.lastPos) <= 0.35 * 0.35) {
                tracker.idleTicks += 40;
            } else {
                tracker.idleTicks = 0;
                tracker.lastPos = curPos;
            }
            boolean inRain = sl.isRaining() && sl.canSeeSky(player.blockPosition());
            if (tracker.idleCareCooldown <= 0 && ((inRain && tracker.idleTicks >= 120) || tracker.idleTicks >= 400)) {
                List<CockroachEntity> nearby = sl.getEntitiesOfClass(CockroachEntity.class,
                        player.getBoundingBox().inflate(10.0),
                        e -> e.isAlive() && e.isTame() && e.isOwnedBy(player) && !e.isBusyLocked());
                if (!nearby.isEmpty()) {
                    CockroachEntity carer = nearby.stream()
                            .min(Comparator.comparingDouble(e -> e.distanceToSqr(player)))
                            .orElse(null);
                    if (carer != null) {
                        tracker.idleCareCooldown = 1200;
                        tracker.idleTicks = 0;
                        carer.setOrderedToSit(false);
                        carer.getNavigation().moveTo(player, 1.18);
                        carer.playEmote(CockroachEmote.WAVE, 48);
                        if (inRain) {
                            player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 120, 0, false, true));
                            carer.say(RoachDialogue.pick(carer, RoachDialogue.RAIN_CARE_COOKIE, RoachDialogue.RAIN_CARE_RIBBON));
                        } else {
                            carer.say(RoachDialogue.pick(carer, RoachDialogue.IDLE_CARE_COOKIE, RoachDialogue.IDLE_CARE_RIBBON));
                        }
                        sl.sendParticles(ParticleTypes.HEART, carer.getX(), carer.getY() + carer.getVisualHeight(), carer.getZ(),
                                3, 0.2, 0.14, 0.2, 0.02);
                    }
                }
            }

            // 《病娇蛔虫娘》跨界吃醋彩蛋自动检测
            if (tracker.ascarisCrossoverCooldown <= 0) {
                tryAscarisCrossover(player, false);
            }

            // 背后无声凝视自动触发：玩家背对高醋意姐妹持续 4 秒 -> 无声站到你身后死盯
            CockroachEntity rearStalker = null;
            if (!player.isSleeping() && !player.isPassenger()) {
                Vec3 pLook = player.getLookAngle().normalize();
                rearStalker = sl.getEntitiesOfClass(CockroachEntity.class,
                                player.getBoundingBox().inflate(14.0),
                                e -> {
                                    if (!e.isAlive() || !e.isTame() || !e.isOwnedBy(player)
                                            || e.getJealousy() < 45 || e.isOrderedToSit() || e.isBusyLocked()) {
                                        return false;
                                    }
                                    Vec3 to = e.position().subtract(player.position());
                                    return to.horizontalDistanceSqr() > 2.2 * 2.2
                                            && pLook.dot(to.normalize()) < -0.25;
                                })
                        .stream()
                        .min(Comparator.comparingDouble(e -> e.distanceToSqr(player)))
                        .orElse(null);
            }
            if (rearStalker != null) {
                tracker.backTurnTicks += 40;
                if (tracker.backTurnTicks >= 80 && rearStalker.startBehindStare(sl, player)) {
                    tracker.backTurnTicks = 0;
                }
            } else {
                tracker.backTurnTicks = 0;
            }
            // 找到绑定了家的最近一只驯服蟑螂娘
            List<CockroachEntity> owned = sl.getEntitiesOfClass(CockroachEntity.class,
                    player.getBoundingBox().inflate(64.0),
                    e -> e.isAlive() && e.isTame() && e.isOwnedBy(player) && e.getHomePos() != null);
            BlockPos home = owned.isEmpty() ? null : owned.getFirst().getHomePos();
            if (home == null) {
                continue;
            }
            tracker.lastKnownHomePos = home.immutable();
            double distSq = player.distanceToSqr(Vec3.atCenterOf(home));
            if (distSq > 24.0 * 24.0) {
                tracker.awayTicks += 40;
                if (tracker.awayTicks >= 200) {
                    tracker.wasAway = true;
                }
                if (tracker.awayTicks >= 2400) {
                    tracker.longAway = true;
                }
            } else if (distSq <= 10.0 * 10.0 && tracker.wasAway && tracker.homecomingCooldown <= 0) {
                tracker.wasAway = false;
                tracker.awayTicks = 0;
                tracker.homecomingCooldown = 1200;
                triggerHomecoming(player);
            }
        }
    }
}
