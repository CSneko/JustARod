package org.cneko.justarod.roach;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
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
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import org.cneko.justarod.entity.JREntities;
import org.cneko.justarod.item.JRItems;
import org.cneko.justarod.packet.CockroachVisualEventPayload;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * 「箱缝露触角 ↔ 蟑螂娘」服务端事件与暗箱自然滋生控制器。
 */
public final class ChestRoachController {

    private static int spawnTickCounter = 0;

    private ChestRoachController() {
    }

    public static void init() {
        UseBlockCallback.EVENT.register(ChestRoachController::onUseBlock);
        ServerTickEvents.END_SERVER_TICK.register(ChestRoachController::onServerTick);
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
            return InteractionResult.PASS;
        }

        boolean hasWild = residents.stream().anyMatch(e -> !e.isTame());
        if (!hasWild) {
            // 已驯服：轻盈跳到箱盖上方坐好，允许正常打开箱子 GUI
            if (!level.isClientSide() && level instanceof ServerLevel serverLevel) {
                for (CockroachEntity r : residents) {
                    r.popOutFromChest(player instanceof ServerPlayer sp ? sp : null, CockroachEntity.PopReason.TAMED_HOP_OUT);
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
            boolean locked = false;
            for (CockroachEntity r : residents) {
                if (!r.isTame() && r.consumeChestSlipperLock()) {
                    locked = true;
                }
            }
            if (locked) {
                broadcastChestEvent(serverLevel, pos, CockroachVisualEventPayload.EVENT_CHEST_SHIVER, residents.getFirst().getId(), 14);
                serverLevel.playSound(null, pos, SoundEvents.CHEST_CLOSE, SoundSource.BLOCKS, 1.0f, 0.72f);
                sp.sendSystemMessage(Component.literal("§c箱盖只弹开一条缝就被里面一只手死死按回去了！（再硬点一次试试？）"));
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
        return roach;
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
            int nearbyRoaches = level.getEntitiesOfClass(CockroachEntity.class, player.getBoundingBox().inflate(28.0)).size();
            if (nearbyRoaches >= 4) {
                continue;
            }
            BlockPos center = player.blockPosition();
            for (int attempt = 0; attempt < 24; attempt++) {
                int dx = level.getRandom().nextInt(29) - 14;
                int dy = level.getRandom().nextInt(9) - 4;
                int dz = level.getRandom().nextInt(29) - 14;
                BlockPos pos = center.offset(dx, dy, dz);
                if (!level.isLoaded(pos)) continue;
                BlockState state = level.getBlockState(pos);
                if (!(state.getBlock() instanceof ChestBlock)) continue;
                if (level.getMaxLocalRawBrightness(pos.above()) > 3) continue;
                if (ChestBlock.isChestBlockedAt(level, pos)) continue;
                if (!(level.getBlockEntity(pos) instanceof ChestBlockEntity cbe)) continue;
                if (!cbe.getEntitiesWithContainerOpen().isEmpty()) continue;
                if (!findRoachesInChest(level, pos).isEmpty()) continue;

                float chance = hasBaitInContainer(cbe) ? 0.22f : 0.06f;
                if (level.getRandom().nextFloat() >= chance) continue;

                if (state.hasProperty(ChestBlock.TYPE) && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE
                        && level.getRandom().nextFloat() < 0.45f) {
                    // 双箱 45% 概率姐妹俩一起挤里面开茶话会！
                    BlockPos other = ChestBlock.getConnectedBlockPos(pos, state);
                    hideInChest(level, pos, CockroachEntity.VARIANT_COOKIE, false, null);
                    hideInChest(level, other, CockroachEntity.VARIANT_RIBBON, false, null);
                } else {
                    int variant = level.getRandom().nextFloat() < 0.30f ? CockroachEntity.VARIANT_RIBBON : CockroachEntity.VARIANT_COOKIE;
                    hideInChest(level, pos, variant, false, null);
                }
                break;
            }
        }
    }
}
