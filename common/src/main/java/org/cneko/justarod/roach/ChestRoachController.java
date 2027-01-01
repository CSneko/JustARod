package org.cneko.justarod.roach;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.cneko.justarod.entity.JREntities;
import org.cneko.justarod.item.JRItems;
import org.cneko.justarod.packet.CockroachVisualEventPayload;
import org.cneko.justarod.sound.JRSounds;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 「箱缝露触角 ↔ 蟑螂娘」服务端事件与暗箱自然滋生控制器。
 */
public final class ChestRoachController {

    private static final DustParticleOptions YANDERE_AMBUSH_DUST = new DustParticleOptions(0xB8184A, 0.95f);
    private static int spawnTickCounter = 0;
    private static final Map<ResourceKey<Level>, Set<BlockPos>> occupiedChests = new HashMap<>();

    private ChestRoachController() {
    }

    public static void init() {
        UseBlockCallback.EVENT.register(ChestRoachController::onUseBlock);
        PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, blockEntity) -> {
            if (world instanceof ServerLevel sl) {
                Set<BlockPos> set = occupiedChests.get(sl.dimension());
                if (set != null) {
                    set.remove(pos);
                }
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(ChestRoachController::onServerTick);
    }

    /** 标记箱子（及其大箱子另一半）已被蟑螂娘占有，后续不再在其中刷出新的野生蟑螂娘。 */
    public static void markChestOccupied(ServerLevel level, BlockPos pos) {
        if (pos == null) return;
        Set<BlockPos> set = occupiedChests.computeIfAbsent(level.dimension(), k -> new HashSet<>());
        set.add(pos.immutable());
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof ChestBlock && state.hasProperty(ChestBlock.TYPE)
                && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
            set.add(ChestBlock.getConnectedBlockPos(pos, state).immutable());
        }
    }

    /** 判断箱子是否已被驯服蟑螂娘占有/绑定为家或猫窝。 */
    public static boolean isChestClaimedByTamed(Level level, BlockPos pos) {
        List<BlockPos> targets = new ArrayList<>(2);
        targets.add(pos.immutable());
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof ChestBlock && state.hasProperty(ChestBlock.TYPE)
                && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
            targets.add(ChestBlock.getConnectedBlockPos(pos, state).immutable());
        }
        List<CockroachEntity> nearby = level.getEntitiesOfClass(CockroachEntity.class,
                new AABB(pos).inflate(48.0),
                e -> e.isAlive() && e.isTame());
        for (CockroachEntity r : nearby) {
            for (BlockPos t : targets) {
                if (t.equals(r.getChestPos()) || t.equals(r.getClaimedChestPos()) || t.equals(r.getHomePos())) {
                    return true;
                }
            }
        }
        return false;
    }

    /** 判断箱子是否曾经被占有或当前仍被蟑螂娘（野生或驯服）关联。 */
    public static boolean isChestOccupiedOrClaimed(ServerLevel level, BlockPos pos, BlockState state) {
        List<BlockPos> targets = new ArrayList<>(2);
        targets.add(pos.immutable());
        if (state.getBlock() instanceof ChestBlock && state.hasProperty(ChestBlock.TYPE)
                && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
            targets.add(ChestBlock.getConnectedBlockPos(pos, state).immutable());
        }
        Set<BlockPos> set = occupiedChests.get(level.dimension());
        if (set != null) {
            for (BlockPos t : targets) {
                if (set.contains(t)) {
                    return true;
                }
            }
        }
        if (!findRoachesInChest(level, pos).isEmpty()) {
            return true;
        }
        List<CockroachEntity> nearby = level.getEntitiesOfClass(CockroachEntity.class,
                new AABB(pos).inflate(48.0),
                CockroachEntity::isAlive);
        for (CockroachEntity r : nearby) {
            for (BlockPos t : targets) {
                if (t.equals(r.getChestPos()) || t.equals(r.getClaimedChestPos())
                        || t.equals(r.getHomePos()) || t.equals(r.getLastChestPos())) {
                    return true;
                }
            }
        }
        return false;
    }

    public static boolean isSweetTreat(ItemStack stack) {
        return stack.is(Items.COOKIE)
                || stack.is(Items.CAKE)
                || stack.is(Items.HONEY_BOTTLE)
                || stack.is(Items.HONEYCOMB)
                || stack.is(Items.COCOA_BEANS)
                || stack.is(Items.SWEET_BERRIES)
                || stack.is(Items.SUGAR);
    }

    public static boolean isFlashlightItem(ItemStack stack) {
        return stack.is(Items.TORCH)
                || stack.is(Items.SOUL_TORCH)
                || stack.is(Items.REDSTONE_TORCH)
                || stack.is(Items.LANTERN)
                || stack.is(Items.SOUL_LANTERN)
                || stack.is(Items.GLOWSTONE);
    }

    public static boolean isSlipperItem(ItemStack stack) {
        return stack.is(JRItems.Companion.getBLUE_WHITE_SLIPPER());
    }

    private static boolean hasBaitInContainer(Container container) {
        for (int i = 0; i < container.getContainerSize(); i++) {
            ItemStack s = container.getItem(i);
            if (s.isEmpty()) continue;
            if (isSweetTreat(s) || s.is(Items.BREAD) || s.is(Items.PAPER) || s.is(Items.BOOK)) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasBaitInChest(Level level, BlockPos pos, BlockState state) {
        if (level.getBlockEntity(pos) instanceof ChestBlockEntity cbe && hasBaitInContainer(cbe)) {
            return true;
        }
        if (state.hasProperty(ChestBlock.TYPE) && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
            BlockPos other = ChestBlock.getConnectedBlockPos(pos, state);
            if (level.getBlockEntity(other) instanceof ChestBlockEntity otherCbe && hasBaitInContainer(otherCbe)) {
                return true;
            }
        }
        return false;
    }

    /** 查找占据此箱子（或大箱子另一半）的所有藏箱蟑螂娘。 */
    public static List<CockroachEntity> findRoachesInChest(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof ChestBlock)) {
            return List.of();
        }
        List<BlockPos> targets = new ArrayList<>(2);
        targets.add(pos.immutable());
        if (state.hasProperty(ChestBlock.TYPE) && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
            targets.add(ChestBlock.getConnectedBlockPos(pos, state).immutable());
        }
        List<CockroachEntity> found = new ArrayList<>();
        for (BlockPos t : targets) {
            List<CockroachEntity> inHalf = level.getEntitiesOfClass(CockroachEntity.class,
                    new AABB(t).inflate(0.65),
                    e -> e.isAlive() && e.isInChest() && t.equals(e.getChestPos()));
            found.addAll(inHalf);
        }
        return found;
    }

    public static InteractionResult onUseBlock(Player player, Level level, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND || player.isSpectator()) {
            return InteractionResult.PASS;
        }
        BlockPos pos = hit.getBlockPos();
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof ChestBlock)) {
            return InteractionResult.PASS;
        }
        List<CockroachEntity> residents = findRoachesInChest(level, pos);
        if (residents.isEmpty()) {
            // 潜行空手右键空箱子：主动邀请附近站立的已驯服蟑螂娘钻进去当猫窝！
            if (player.isShiftKeyDown() && player.getMainHandItem().isEmpty() && player.getOffhandItem().isEmpty()) {
                CockroachEntity candidate = level.getEntitiesOfClass(CockroachEntity.class,
                                new AABB(pos).inflate(4.5),
                                e -> e.isAlive() && e.isTame() && e.isOwnedBy(player)
                                        && !e.isOrderedToSit() && !e.isBusyLocked())
                        .stream()
                        .min(Comparator.comparingDouble(e -> e.distanceToSqr(Vec3.atCenterOf(pos))))
                        .orElse(null);
                if (candidate != null) {
                    if (!level.isClientSide()) {
                        Direction facing = state.hasProperty(ChestBlock.FACING) ? state.getValue(ChestBlock.FACING) : Direction.SOUTH;
                        candidate.enterChest(pos, facing);
                        candidate.say(RoachDialogue.pick(candidate,
                                RoachDialogue.CHEST_ENTER_CATBED_COOKIE,
                                RoachDialogue.CHEST_ENTER_CATBED_RIBBON));
                    }
                    return InteractionResult.SUCCESS;
                }
            }
            // 「每个箱子都是她」：高醋意 / 满羁绊病娇态下普通开空箱子触发瞬移贴脸伏击！
            if (!player.isShiftKeyDown() && level instanceof ServerLevel sl && player instanceof ServerPlayer sp) {
                CockroachEntity stalker = sl.getEntitiesOfClass(CockroachEntity.class,
                                new AABB(pos).inflate(64.0),
                                e -> e.isAlive() && e.isTame() && e.isOwnedBy(sp)
                                        && !e.isBusyLocked() && e.canChestStalk()
                                        && (e.getJealousy() >= 50 || (e.isFamily() && e.isJealous())))
                        .stream()
                        .min(Comparator.comparingInt(CockroachEntity::getVariant)
                                .thenComparingDouble(e -> e.distanceToSqr(Vec3.atCenterOf(pos))))
                        .orElse(null);
                if (stalker != null) {
                    Direction facing = state.hasProperty(ChestBlock.FACING) ? state.getValue(ChestBlock.FACING) : Direction.SOUTH;
                    stalker.setOrderedToSit(false);
                    stalker.getNavigation().stop();
                    stalker.setPos(
                            pos.getX() + 0.5 + facing.getStepX() * 0.78,
                            pos.getY() + 0.25,
                            pos.getZ() + 0.5 + facing.getStepZ() * 0.78);
                    float yaw = (float) (Math.atan2(-(sp.getX() - stalker.getX()), sp.getZ() - stalker.getZ()) * (180.0 / Math.PI));
                    stalker.setYRot(yaw);
                    stalker.yRotO = yaw;
                    stalker.setYBodyRot(yaw);
                    stalker.setYHeadRot(yaw);
                    stalker.setDeltaMovement(facing.getStepX() * 0.16, 0.22, facing.getStepZ() * 0.16);
                    stalker.setExpressionOverride(CockroachExpression.YANDERE, 70);
                    stalker.triggerYanderePounce(22);
                    stalker.consumeChestStalkCooldown(400);
                    stalker.say(RoachDialogue.pick(stalker,
                            RoachDialogue.YANDERE_CHEST_AMBUSH_COOKIE,
                            RoachDialogue.YANDERE_CHEST_AMBUSH_RIBBON), 95);
                    sl.sendParticles(YANDERE_AMBUSH_DUST, stalker.getX(), stalker.getY() + 0.85, stalker.getZ(),
                            14, 0.3, 0.25, 0.3, 0.03);
                    sl.playSound(null, pos, SoundEvents.CHEST_OPEN, SoundSource.BLOCKS, 1.0f, 1.25f);
                    sl.playSound(null, pos, JRSounds.ASCARIS_HEARTBEAT, SoundSource.NEUTRAL, 0.90f, 1.06f);
                    broadcastChestEvent(sl, pos, CockroachVisualEventPayload.EVENT_CHEST_BURST, stalker.getId(), 20);
                    ServerPlayNetworking.send(sp, new CockroachVisualEventPayload(
                            CockroachVisualEventPayload.EVENT_YANDERE_PULSE, stalker.getId(),
                            pos.getX(), pos.getY(), pos.getZ(), 24));
                    return InteractionResult.SUCCESS;
                }
            }
            return InteractionResult.PASS;
        }

        boolean hasWild = residents.stream().anyMatch(e -> !e.isTame());
        if (!hasWild) {
            // 已驯服：轻盈跳到箱盖上方坐好，允许正常打开箱子 GUI（满羁绊偶发甜蜜微病娇小惊喜）
            if (!level.isClientSide() && level instanceof ServerLevel serverLevel) {
                CockroachEntity surprise = null;
                ServerPlayer sp = player instanceof ServerPlayer s ? s : null;
                for (CockroachEntity r : residents) {
                    r.popOutFromChest(sp, CockroachEntity.PopReason.TAMED_HOP_OUT);
                    if (surprise == null && sp != null && r.isFamily() && r.isOwnedBy(sp)
                            && (r.isJealous() || serverLevel.getRandom().nextFloat() < 0.35f)) {
                        surprise = r;
                    }
                }
                if (surprise != null) {
                    surprise.say(RoachDialogue.pick(surprise,
                            RoachDialogue.CHEST_TAMED_SURPRISE_COOKIE,
                            RoachDialogue.CHEST_TAMED_SURPRISE_RIBBON));
                }
                broadcastChestEvent(serverLevel, pos, CockroachVisualEventPayload.EVENT_CHEST_BURST, residents.getFirst().getId(), 18);
            }
            return InteractionResult.PASS;
        }

        // 含野生蟑螂娘：客户端直接拦截，避免提前预测打开 GUI
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (!(level instanceof ServerLevel serverLevel) || !(player instanceof ServerPlayer sp)) {
            return InteractionResult.SUCCESS;
        }

        ItemStack main = sp.getMainHandItem();
        ItemStack off = sp.getOffhandItem();
        boolean holdingSlipper = isSlipperItem(main) || isSlipperItem(off);
        boolean holdingFlashlight = isFlashlightItem(main) || isFlashlightItem(off);
        boolean crouchFeeding = (sp.isShiftKeyDown() || sp.isCrouching()) && (isSweetTreat(main) || isSweetTreat(off));

        // 手持蓝白人字拖点露触角箱子：首次被里面一只手死死按回盖紧并剧烈抖动！
        if (holdingSlipper) {
            CockroachEntity lockedRoach = null;
            for (CockroachEntity r : residents) {
                if (!r.isTame() && r.consumeChestSlipperLock()) {
                    if (lockedRoach == null) lockedRoach = r;
                }
            }
            if (lockedRoach != null) {
                broadcastChestEvent(serverLevel, pos, CockroachVisualEventPayload.EVENT_CHEST_SHIVER, residents.getFirst().getId(), 14);
                serverLevel.playSound(null, pos, SoundEvents.CHEST_CLOSE, SoundSource.BLOCKS, 1.0f, 0.72f);
                lockedRoach.say(RoachDialogue.pick(lockedRoach,
                        RoachDialogue.CHEST_SLIPPER_LOCK_COOKIE,
                        RoachDialogue.CHEST_SLIPPER_LOCK_RIBBON));
                lockedRoach.playCue(lockedRoach.isRibbon() ? JRSounds.ROACH_RIBBON_HMPH : JRSounds.ROACH_COOKIE_HMPH, 36);
                return InteractionResult.SUCCESS;
            }
        }

        if (holdingFlashlight) {
            for (CockroachEntity r : residents) {
                if (!r.isTame()) {
                    r.popOutFromChest(sp, CockroachEntity.PopReason.FLASHBANG_TORCH);
                } else {
                    r.popOutFromChest(sp, CockroachEntity.PopReason.TAMED_HOP_OUT);
                }
            }
            broadcastChestEvent(serverLevel, pos, CockroachVisualEventPayload.EVENT_CHEST_BURST, residents.getFirst().getId(), 20);
            serverLevel.playSound(null, pos, SoundEvents.CHEST_OPEN, SoundSource.BLOCKS, 0.9f, 1.15f);
            return InteractionResult.SUCCESS;
        }

        if (crouchFeeding) {
            // 优先让曲奇探头接零食，不会惊动另一半的绯缎
            CockroachEntity target = residents.stream()
                    .filter(e -> !e.isTame())
                    .min(Comparator.comparingInt(CockroachEntity::getVariant))
                    .orElse(null);
            if (target != null) {
                target.popOutFromChest(sp, CockroachEntity.PopReason.GENTLE_PEEK_FEED);
            }
            return InteractionResult.SUCCESS;
        }

        // 普通开箱：大箱子姐妹俩同时“买一送一”弹出！
        for (CockroachEntity r : residents) {
            if (r.isTame()) {
                r.popOutFromChest(sp, CockroachEntity.PopReason.TAMED_HOP_OUT);
            } else if (r.isRibbon()) {
                r.popOutFromChest(sp, CockroachEntity.PopReason.JUMPSCARE_RIBBON);
            } else {
                r.popOutFromChest(sp, CockroachEntity.PopReason.SCURRY_COOKIE);
            }
        }
        broadcastChestEvent(serverLevel, pos, CockroachVisualEventPayload.EVENT_CHEST_BURST, residents.getFirst().getId(), 18);
        serverLevel.playSound(null, pos, SoundEvents.CHEST_OPEN, SoundSource.BLOCKS, 1.0f, 1.25f);
        return InteractionResult.SUCCESS;
    }

    public static void broadcastChestEvent(ServerLevel level, BlockPos pos, int eventType, int entityId, int param) {
        CockroachVisualEventPayload payload = new CockroachVisualEventPayload(
                eventType, entityId, pos.getX(), pos.getY(), pos.getZ(), param);
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 24.0 * 24.0) {
                ServerPlayNetworking.send(player, payload);
            }
        }
    }

    /** 在指定箱子位置直接生成一只藏箱蟑螂娘（供指令、生态刷新与测试共用）。 */
    @Nullable
    public static CockroachEntity hideInChest(ServerLevel level, BlockPos chestPos, int variant, boolean tamed, @Nullable Player owner) {
        BlockState state = level.getBlockState(chestPos);
        if (!(state.getBlock() instanceof ChestBlock)) {
            return null;
        }
        if (!findRoachesInChest(level, chestPos).isEmpty()) {
            // 若是单格被占，检查传入的确切坐标是否已占用
            List<CockroachEntity> exact = level.getEntitiesOfClass(CockroachEntity.class,
                    new AABB(chestPos).inflate(0.65),
                    e -> e.isAlive() && e.isInChest() && chestPos.equals(e.getChestPos()));
            if (!exact.isEmpty()) {
                return null;
            }
        }
        CockroachEntity roach = JREntities.COCKROACH.create(level, EntitySpawnReason.EVENT);
        if (roach == null) {
            return null;
        }
        if (variant == CockroachEntity.VARIANT_RIBBON) {
            roach.configureAsRibbon();
        } else {
            roach.configureAsCookie();
        }
        if (tamed && owner != null) {
            roach.tame(owner);
            roach.setTrust(100);
        }
        Direction facing = state.hasProperty(ChestBlock.FACING) ? state.getValue(ChestBlock.FACING) : Direction.SOUTH;
        roach.enterChest(chestPos, facing);
        level.addFreshEntity(roach);
        markChestOccupied(level, chestPos);
        return roach;
    }

    /**
     * 扫描玩家周围 3×3 已加载区块中的真实箱子方块实体（避免随机盲抽漏箱），
     * 在暗箱（亮度 <= 7）中自然滋生蟑螂娘；大箱子两侧都会检查甜食诱饵并支持双人同时入住。
     */
    public static boolean tryNaturalSpawnNear(ServerLevel level, ServerPlayer player, boolean forceRoll) {
        return tryNaturalSpawnNear(level, player, forceRoll, 16);
    }

    public static boolean tryNaturalSpawnNear(ServerLevel level, ServerPlayer player, boolean forceRoll, int horizontalRange) {
        if (!forceRoll) {
            int nearbyRoaches = level.getEntitiesOfClass(CockroachEntity.class, player.getBoundingBox().inflate(28.0)).size();
            if (nearbyRoaches >= 4) {
                return false;
            }
        }
        BlockPos center = player.blockPosition();
        int centerChunkX = center.getX() >> 4;
        int centerChunkZ = center.getZ() >> 4;

        Set<BlockPos> visited = new HashSet<>();
        List<BlockPos> baited = new ArrayList<>();
        List<BlockPos> unbaited = new ArrayList<>();

        for (int cx = centerChunkX - 1; cx <= centerChunkX + 1; cx++) {
            for (int cz = centerChunkZ - 1; cz <= centerChunkZ + 1; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    if (!(be instanceof ChestBlockEntity cbe)) continue;
                    BlockPos pos = cbe.getBlockPos().immutable();
                    if (Math.abs(pos.getX() - center.getX()) > horizontalRange
                            || Math.abs(pos.getZ() - center.getZ()) > horizontalRange
                            || Math.abs(pos.getY() - center.getY()) > 6) {
                        continue;
                    }
                    if (!visited.add(pos)) continue;
                    BlockState state = level.getBlockState(pos);
                    if (!(state.getBlock() instanceof ChestBlock)) continue;

                    boolean isDouble = state.hasProperty(ChestBlock.TYPE) && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE;
                    BlockPos other = isDouble ? ChestBlock.getConnectedBlockPos(pos, state).immutable() : null;
                    if (other != null) {
                        visited.add(other);
                    }

                    if (level.getMaxLocalRawBrightness(pos.above()) > 7) continue;
                    if (ChestBlock.isChestBlockedAt(level, pos)) continue;
                    if (!cbe.getEntitiesWithContainerOpen().isEmpty()) continue;
                    if (isChestOccupiedOrClaimed(level, pos, state)) continue;

                    if (other != null) {
                        if (ChestBlock.isChestBlockedAt(level, other)) continue;
                        if (level.getBlockEntity(other) instanceof ChestBlockEntity otherCbe
                                && !otherCbe.getEntitiesWithContainerOpen().isEmpty()) {
                            continue;
                        }
                    }

                    if (hasBaitInChest(level, pos, state)) {
                        baited.add(pos);
                    } else {
                        unbaited.add(pos);
                    }
                }
            }
        }

        List<BlockPos> pool = !baited.isEmpty() ? baited : unbaited;
        if (pool.isEmpty()) {
            return false;
        }
        float chance = !baited.isEmpty() ? 0.35f : 0.08f;
        if (!forceRoll && level.getRandom().nextFloat() >= chance) {
            return false;
        }

        BlockPos pos = pool.get(level.getRandom().nextInt(pool.size()));
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof ChestBlock)) {
            return false;
        }

        CockroachEntity spawned;
        if (state.hasProperty(ChestBlock.TYPE) && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE
                && (forceRoll || level.getRandom().nextFloat() < 0.55f)) {
            BlockPos other = ChestBlock.getConnectedBlockPos(pos, state);
            spawned = hideInChest(level, pos, CockroachEntity.VARIANT_COOKIE, false, null);
            hideInChest(level, other, CockroachEntity.VARIANT_RIBBON, false, null);
        } else {
            int variant = level.getRandom().nextFloat() < 0.30f ? CockroachEntity.VARIANT_RIBBON : CockroachEntity.VARIANT_COOKIE;
            spawned = hideInChest(level, pos, variant, false, null);
        }
        if (spawned == null) {
            return false;
        }
        broadcastChestEvent(level, pos, CockroachVisualEventPayload.EVENT_CHEST_SHIVER, spawned.getId(), 14);
        level.playSound(null, pos, SoundEvents.CHEST_CLOSE, SoundSource.BLOCKS, 0.25f, 1.45f);
        return true;
    }

    private static void onServerTick(MinecraftServer server) {
        if (++spawnTickCounter < 100) {
            return;
        }
        spawnTickCounter = 0;

        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!(player.level() instanceof ServerLevel level)) {
                continue;
            }
            tryNaturalSpawnNear(level, player, false);
        }
    }
}
