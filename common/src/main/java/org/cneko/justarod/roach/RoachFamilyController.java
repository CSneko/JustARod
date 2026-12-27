package org.cneko.justarod.roach;

import net.fabricmc.fabric.api.entity.event.v1.EntitySleepEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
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

    private static final class AwayTracker {
        int awayTicks = 0;
        boolean wasAway = false;
        int homecomingCooldown = 0;
    }

    private static final Map<UUID, AwayTracker> trackers = new HashMap<>();
    private static int tickCounter = 0;
    private static int careTickCounter = 0;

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
        ServerTickEvents.END_SERVER_TICK.register(RoachFamilyController::onServerTick);
    }

    /** 玩家上床睡觉：姐妹俩钻进被窝两侧并触发雌小鬼 × 傲娇毒舌争位置吵架！ */
    public static int handlePlayerStartSleeping(ServerPlayer player, BlockPos bedPos) {
        if (!(player.level() instanceof ServerLevel sl)) {
            return 0;
        }
        AABB area = new AABB(bedPos).inflate(22.0);
        List<CockroachEntity> companions = sl.getEntitiesOfClass(CockroachEntity.class, area,
                e -> e.isAlive() && ((e.isTame() && e.isOwnedBy(player)) || e.isCaring()));
        if (companions.isEmpty()) {
            return 0;
        }

        CockroachEntity cookie = companions.stream()
                .filter(CockroachEntity::isCookie)
                .min(Comparator.comparingDouble(e -> e.distanceToSqr(player)))
                .orElse(null);
        CockroachEntity ribbon = companions.stream()
                .filter(CockroachEntity::isRibbon)
                .min(Comparator.comparingDouble(e -> e.distanceToSqr(player)))
                .orElse(null);

        int count = 0;
        if (cookie != null && ribbon != null) {
            cookie.addAffection(15);
            ribbon.addAffection(15);
            cookie.enterCuddleBed(bedPos, -1, 60);
            ribbon.enterCuddleBed(bedPos, 1, 60);
            player.sendSystemMessage(Component.literal(
                    "§e「喂老姐让开啦！今天轮到曲奇睡里面贴着杂鱼主人了！杂鱼主人肯定更喜欢软乎乎的曲奇吧♡」"));
            player.sendSystemMessage(Component.literal(
                    "§d「哈？你这小鬼头昨晚踢被子差点把人踹下去！我睡外侧是为了半夜挡怪——才、才不是想挨着这个笨蛋睡！」"));
            player.sendSystemMessage(Component.literal(
                    "§e「哼~ 姐姐耳朵都红透了还在嘴硬♡ 略略略~」"));
            sl.sendParticles(ParticleTypes.HEART, bedPos.getX() + 0.5, bedPos.getY() + 1.25, bedPos.getZ() + 0.5,
                    6, 0.55, 0.25, 0.55, 0.02);
            sl.playSound(null, bedPos, SoundEvents.CHEST_CLOSE, SoundSource.NEUTRAL, 0.35f, 1.4f);
            count = 2;
        } else if (cookie != null) {
            cookie.addAffection(15);
            cookie.enterCuddleBed(bedPos, -1, 0);
            player.sendSystemMessage(Component.literal(
                    "§e「嘻嘻，姐姐不在的话，杂鱼主人的被窝就归曲奇独享啦♡」"));
            sl.sendParticles(ParticleTypes.HEART, bedPos.getX() + 0.5, bedPos.getY() + 1.15, bedPos.getZ() + 0.5,
                    4, 0.35, 0.2, 0.35, 0.02);
            count = 1;
        } else if (ribbon != null) {
            ribbon.addAffection(15);
            ribbon.enterCuddleBed(bedPos, 1, 0);
            player.sendSystemMessage(Component.literal(
                    "§d「……别误会，只是晚上地板太凉了而已。你不许乱动，吵到我睡觉就踢你下去。」"));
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
        boolean hasCookie = false;
        boolean hasRibbon = false;
        for (CockroachEntity r : cuddlers) {
            if (r.isCookie()) hasCookie = true;
            if (r.isRibbon()) hasRibbon = true;
            r.exitCuddleBed();
        }

        ItemStack gift = namedItem(Items.COOKIE, "§6暖乎乎的早安曲奇");
        if (!player.getInventory().add(gift)) {
            ItemEntity drop = new ItemEntity(sl, player.getX(), player.getY() + 0.5, player.getZ(), gift);
            drop.setDefaultPickUpDelay();
            sl.addFreshEntity(drop);
        }
        player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 600, 0, false, true));

        if (hasCookie && hasRibbon) {
            player.sendSystemMessage(Component.literal(
                    "§e「早安呀懒虫杂鱼主人~ 曲奇留了暖乎乎的早安曲奇哦♡」 §d「……顺手烤热的，快点吃掉吧笨蛋。」"));
        } else if (hasCookie) {
            player.sendSystemMessage(Component.literal(
                    "§e「杂鱼主人睡得像小猪一样呢~ 枕边放了早安曲奇哦♡」"));
        } else {
            player.sendSystemMessage(Component.literal(
                    "§d「……起床了？桌上那块曲奇只是我烤多了而已，爱吃不吃。」"));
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
                                return true;
                            }
                        }
                    }
                }
            }
            // 没有空炉子时，往家里箱子偷偷塞一块绯缎嘴硬留下的烤土豆
            return insertNamedSnackIntoChest(sl, home, Items.BAKED_POTATO, "§d绯缎嘴硬留下的烤土豆");
        } else {
            return insertNamedSnackIntoChest(sl, home, Items.COOKIE, "§6曲奇偷偷留给你的饼干");
        }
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
                        } else if (!s.isEmpty() && s.is(item)) {
                            Component customName = s.get(DataComponents.CUSTOM_NAME);
                            if (customName != null && customName.getString().equals(name)) {
                                existing += s.getCount();
                            }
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

        CockroachEntity cookie = companions.stream().filter(CockroachEntity::isCookie).findFirst().orElse(null);
        CockroachEntity ribbon = companions.stream().filter(CockroachEntity::isRibbon).findFirst().orElse(null);

        int greeted = 0;
        if (cookie != null) {
            cookie.addAffection(10);
            if (cookie.isInChest()) cookie.exitChest();
            cookie.setOrderedToSit(false);
            cookie.getNavigation().moveTo(player, 1.28);
            tryLeaveFamilyCare(sl, cookie);
            sl.sendParticles(ParticleTypes.HEART, cookie.getX(), cookie.getY() + cookie.getVisualHeight(), cookie.getZ(),
                    4, 0.2, 0.15, 0.2, 0.02);
            player.sendSystemMessage(Component.literal(
                    rainyOrNight
                            ? "§e「哇！淋成落汤鸡的杂鱼主人终于回来啦~ 曲奇一直趴在门边等你好久呢♡」"
                            : "§e「欢迎回来杂鱼主人♡ 曲奇才没有想你呢……只是稍微有点无聊啦！」"));
            if (injured) {
                ItemEntity drop = new ItemEntity(sl, player.getX(), player.getY() + 0.4, player.getZ(),
                        namedItem(Items.COOKIE, "§6曲奇急忙塞给你的暖心曲奇"));
                drop.setDefaultPickUpDelay();
                sl.addFreshEntity(drop);
                player.sendSystemMessage(Component.literal("§e「笨蛋怎么受伤了呀！快吃曲奇啦！」"));
            }
            greeted++;
        }
        if (ribbon != null) {
            ribbon.addAffection(10);
            if (ribbon.isInChest()) ribbon.exitChest();
            ribbon.setOrderedToSit(false);
            if (ribbon.canFly()) {
                Vec3 perch = player.position().add(1.4, 1.2, 0.6);
                ribbon.startFlying(perch, 45);
            }
            tryLeaveFamilyCare(sl, ribbon);
            sl.sendParticles(ParticleTypes.HEART, ribbon.getX(), ribbon.getY() + ribbon.getVisualHeight(), ribbon.getZ(),
                    3, 0.2, 0.15, 0.2, 0.02);
            if (injured) {
                player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 120, 0, false, true));
                player.sendSystemMessage(Component.literal(
                        "§d「搞得浑身是伤的笨蛋……快点回屋歇着，今晚门口我来守！」"));
            } else {
                player.sendSystemMessage(Component.literal(
                        rainyOrNight
                                ? "§d「……才不是在等你。只是外面雨声太吵了而已，快去烤烤火吧，笨蛋。」"
                                : "§d「哼，舍得回来了？屋里帮你留了吃的，别饿死在外面了。」"));
            }
            greeted++;
        }
        return greeted;
    }

    private static ItemStack namedItem(net.minecraft.world.item.Item item, String name) {
        ItemStack stack = new ItemStack(item);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        return stack;
    }

    private static void onServerTick(MinecraftServer server) {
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
                tracker.homecomingCooldown -= 40;
            }
            // 找到绑定了家的最近一只驯服蟑螂娘
            List<CockroachEntity> owned = sl.getEntitiesOfClass(CockroachEntity.class,
                    player.getBoundingBox().inflate(64.0),
                    e -> e.isAlive() && e.isTame() && e.isOwnedBy(player) && e.getHomePos() != null);
            BlockPos home = owned.isEmpty() ? null : owned.getFirst().getHomePos();
            if (home == null) {
                continue;
            }
            double distSq = player.distanceToSqr(Vec3.atCenterOf(home));
            if (distSq > 24.0 * 24.0) {
                tracker.awayTicks += 40;
                if (tracker.awayTicks >= 200) {
                    tracker.wasAway = true;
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
