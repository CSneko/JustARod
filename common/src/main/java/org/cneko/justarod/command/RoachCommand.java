package org.cneko.justarod.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.cneko.justarod.entity.JREntities;
import org.cneko.justarod.item.JRItems;
import org.cneko.justarod.roach.ChestRoachController;
import org.cneko.justarod.roach.CockroachEmote;
import org.cneko.justarod.roach.CockroachEntity;
import org.cneko.justarod.roach.CockroachExpression;
import org.cneko.justarod.roach.RoachFamilyController;

import java.util.Comparator;
import java.util.List;

/**
 * /roach 调试与拍片指令：快速召唤曲奇/绯缎、并排双人站姿、将蟑螂娘藏进箱子测试露触角与开箱分镜。
 */
public final class RoachCommand {

    private RoachCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        var root = Commands.literal("roach");

        root.then(Commands.literal("spawn")
                .executes(ctx -> spawnPair(ctx.getSource().getPlayerOrException()))
                .then(Commands.literal("cookie").executes(ctx -> spawnOne(ctx.getSource().getPlayerOrException(), CockroachEntity.VARIANT_COOKIE)))
                .then(Commands.literal("ribbon").executes(ctx -> spawnOne(ctx.getSource().getPlayerOrException(), CockroachEntity.VARIANT_RIBBON)))
                .then(Commands.literal("pair").executes(ctx -> spawnPair(ctx.getSource().getPlayerOrException()))));

        root.then(Commands.literal("chest")
                .executes(ctx -> placeInChest(ctx.getSource().getPlayerOrException(), "cookie"))
                .then(Commands.literal("cookie").executes(ctx -> placeInChest(ctx.getSource().getPlayerOrException(), "cookie")))
                .then(Commands.literal("ribbon").executes(ctx -> placeInChest(ctx.getSource().getPlayerOrException(), "ribbon")))
                .then(Commands.literal("both").executes(ctx -> placeInChest(ctx.getSource().getPlayerOrException(), "both"))));

        root.then(Commands.literal("clear")
                .executes(ctx -> clearNearby(ctx.getSource().getPlayerOrException())));

        root.then(Commands.literal("fly")
                .executes(ctx -> toggleRibbonFlight(ctx.getSource().getPlayerOrException())));

        root.then(Commands.literal("carry")
                .executes(ctx -> triggerCarry(ctx.getSource().getPlayerOrException())));

        root.then(Commands.literal("lap")
                .executes(ctx -> triggerLapPillow(ctx.getSource().getPlayerOrException(), "auto"))
                .then(Commands.literal("cookie").executes(ctx -> triggerLapPillow(ctx.getSource().getPlayerOrException(), "cookie")))
                .then(Commands.literal("ribbon").executes(ctx -> triggerLapPillow(ctx.getSource().getPlayerOrException(), "ribbon"))));

        root.then(Commands.literal("crossover")
                .executes(ctx -> triggerCrossover(ctx.getSource().getPlayerOrException())));

        root.then(Commands.literal("yandere")
                .executes(ctx -> triggerYandere(ctx.getSource().getPlayerOrException(), "lock"))
                .then(Commands.literal("lock").executes(ctx -> triggerYandere(ctx.getSource().getPlayerOrException(), "lock")))
                .then(Commands.literal("behind").executes(ctx -> triggerYandere(ctx.getSource().getPlayerOrException(), "behind")))
                .then(Commands.literal("chest").executes(ctx -> triggerYandere(ctx.getSource().getPlayerOrException(), "chest")))
                .then(Commands.literal("drop").executes(ctx -> triggerYandere(ctx.getSource().getPlayerOrException(), "drop")))
                .then(Commands.literal("calm").executes(ctx -> triggerYandere(ctx.getSource().getPlayerOrException(), "calm"))));

        root.then(Commands.literal("scale")
                .then(Commands.literal("reset")
                        .executes(ctx -> resetScale(ctx.getSource().getPlayerOrException())))
                .then(Commands.argument("value", FloatArgumentType.floatArg(0.5f, 2.2f))
                        .executes(ctx -> setScale(ctx.getSource().getPlayerOrException(),
                                FloatArgumentType.getFloat(ctx, "value")))));

        root.then(Commands.literal("rescue")
                .executes(ctx -> triggerRescue(ctx.getSource().getPlayerOrException())));

        root.then(Commands.literal("kit")
                .executes(ctx -> giveKit(ctx.getSource().getPlayerOrException())));

        root.then(Commands.literal("bond")
                .then(Commands.argument("affection", IntegerArgumentType.integer(0, 200))
                        .executes(ctx -> setBond(ctx.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(ctx, "affection")))));

        root.then(Commands.literal("jealousy")
                .then(Commands.argument("value", IntegerArgumentType.integer(0, 100))
                        .executes(ctx -> setJealousy(ctx.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(ctx, "value")))));

        root.then(Commands.literal("homecoming")
                .executes(ctx -> triggerHomecoming(ctx.getSource().getPlayerOrException())));

        root.then(Commands.literal("cuddle")
                .executes(ctx -> triggerCuddle(ctx.getSource().getPlayerOrException())));

        root.then(Commands.literal("emote")
                .then(Commands.argument("name", StringArgumentType.word())
                        .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(new String[]{
                                "clear", "sit", "wave", "bow", "hop", "wing_flutter", "high_five",
                                "dance", "scout", "startle", "doze", "pet_nuzzle", "give_care",
                                "eat", "flight", "carry_fly", "lap_pillow", "cuddle_sleep", "trapped_struggle", "glide", "fly", "run"
                        }, builder))
                        .executes(ctx -> triggerEmote(ctx.getSource().getPlayerOrException(),
                                StringArgumentType.getString(ctx, "name")))));

        root.then(Commands.literal("say")
                .then(Commands.argument("text", StringArgumentType.greedyString())
                        .executes(ctx -> triggerSay(ctx.getSource().getPlayerOrException(),
                                StringArgumentType.getString(ctx, "text")))));

        root.then(Commands.literal("face")
                .then(Commands.argument("expr", StringArgumentType.word())
                        .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(new String[]{
                                "auto", "normal", "panic", "teary", "blush", "yandere", "dizzy"
                        }, builder))
                        .executes(ctx -> triggerFace(ctx.getSource().getPlayerOrException(),
                                StringArgumentType.getString(ctx, "expr")))));

        dispatcher.register(root);
    }

    private static int spawnOne(ServerPlayer player, int variant) {
        ServerLevel level = (ServerLevel) player.level();
        Vec3 forward = Vec3.directionFromRotation(0, player.getYRot()).normalize();
        Vec3 pos = player.position().add(forward.scale(2.2));
        CockroachEntity roach = JREntities.COCKROACH.create(level, EntitySpawnReason.COMMAND);
        if (roach == null) return 0;
        if (variant == CockroachEntity.VARIANT_RIBBON) {
            roach.configureAsRibbon();
        } else {
            roach.configureAsCookie();
        }
        roach.setPos(pos.x, pos.y, pos.z);
        float faceYaw = player.getYRot() + 180.0f;
        roach.setYRot(faceYaw);
        roach.setYBodyRot(faceYaw);
        roach.setYHeadRot(faceYaw);
        level.addFreshEntity(roach);
        player.sendSystemMessage(Component.literal(
                variant == CockroachEntity.VARIANT_RIBBON ? "§d已召唤绯缎（roach_ribbon）" : "§e已召唤曲奇（roach_cookie）"));
        return 1;
    }

    private static int spawnPair(ServerPlayer player) {
        ServerLevel level = (ServerLevel) player.level();
        Vec3 forward = Vec3.directionFromRotation(0, player.getYRot()).normalize();
        Vec3 right = new Vec3(-forward.z, 0, forward.x).normalize();
        Vec3 center = player.position().add(forward.scale(2.6));
        // 绯缎默认 1.40x、曲奇 1.0x，略微拉宽并排间距避免肩袖穿模
        double halfGap = 0.48;
        float faceYaw = player.getYRot() + 180.0f;

        CockroachEntity cookie = JREntities.COCKROACH.create(level, EntitySpawnReason.COMMAND);
        CockroachEntity ribbon = JREntities.COCKROACH.create(level, EntitySpawnReason.COMMAND);
        if (cookie == null || ribbon == null) return 0;

        cookie.configureAsCookie();
        ribbon.configureAsRibbon();

        Vec3 cookiePos = center.add(right.scale(-halfGap));
        Vec3 ribbonPos = center.add(right.scale(halfGap));

        cookie.setPos(cookiePos.x, center.y, cookiePos.z);
        cookie.setYRot(faceYaw);
        cookie.setYBodyRot(faceYaw);
        cookie.setYHeadRot(faceYaw);

        ribbon.setPos(ribbonPos.x, center.y, ribbonPos.z);
        ribbon.setYRot(faceYaw);
        ribbon.setYBodyRot(faceYaw);
        ribbon.setYHeadRot(faceYaw);

        level.addFreshEntity(cookie);
        level.addFreshEntity(ribbon);
        player.sendSystemMessage(Component.literal("§d已并排召唤曲奇 & 绯缎（间距 11.2 模型单位）"));
        return 2;
    }

    private static int placeInChest(ServerPlayer player, String mode) {
        ServerLevel level = (ServerLevel) player.level();
        Direction facePlayer = player.getDirection().getOpposite();
        BlockPos chestPos = null;

        HitResult hit = player.pick(5.0, 0.0f, false);
        if (hit instanceof BlockHitResult bhr && level.getBlockState(bhr.getBlockPos()).getBlock() instanceof ChestBlock) {
            chestPos = bhr.getBlockPos();
        }

        if (chestPos == null) {
            // 在玩家面前 2 格自动放置箱子（both 自动放双箱）
            Vec3 ahead = Vec3.directionFromRotation(0, player.getYRot()).normalize();
            chestPos = BlockPos.containing(player.getX() + ahead.x * 2.0, player.getY(), player.getZ() + ahead.z * 2.0);
            if ("both".equals(mode)) {
                Direction rightDir = player.getDirection().getClockWise();
                BlockPos otherPos = chestPos.relative(rightDir);
                level.setBlockAndUpdate(chestPos, Blocks.CHEST.defaultBlockState()
                        .setValue(ChestBlock.FACING, facePlayer)
                        .setValue(ChestBlock.TYPE, ChestType.RIGHT));
                level.setBlockAndUpdate(otherPos, Blocks.CHEST.defaultBlockState()
                        .setValue(ChestBlock.FACING, facePlayer)
                        .setValue(ChestBlock.TYPE, ChestType.LEFT));
                ChestRoachController.hideInChest(level, chestPos, CockroachEntity.VARIANT_COOKIE, false, null);
                ChestRoachController.hideInChest(level, otherPos, CockroachEntity.VARIANT_RIBBON, false, null);
                player.sendSystemMessage(Component.literal("§d已在面前放置藏着姐妹俩的大箱子，快看箱缝里伸出的双色触角！"));
                return 2;
            } else {
                level.setBlockAndUpdate(chestPos, Blocks.CHEST.defaultBlockState()
                        .setValue(ChestBlock.FACING, facePlayer)
                        .setValue(ChestBlock.TYPE, ChestType.SINGLE));
            }
        }

        BlockState state = level.getBlockState(chestPos);
        if ("both".equals(mode) && state.hasProperty(ChestBlock.TYPE) && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
            BlockPos otherPos = ChestBlock.getConnectedBlockPos(chestPos, state);
            ChestRoachController.hideInChest(level, chestPos, CockroachEntity.VARIANT_COOKIE, false, null);
            ChestRoachController.hideInChest(level, otherPos, CockroachEntity.VARIANT_RIBBON, false, null);
            player.sendSystemMessage(Component.literal("§d曲奇和绯缎都躲进这个大箱子里啦！"));
            return 2;
        }

        int variant = "ribbon".equals(mode) ? CockroachEntity.VARIANT_RIBBON : CockroachEntity.VARIANT_COOKIE;
        CockroachEntity placed = ChestRoachController.hideInChest(level, chestPos, variant, false, null);
        if (placed == null) {
            player.sendSystemMessage(Component.literal("§7这个箱子已经被占满啦。"));
            return 0;
        }
        player.sendSystemMessage(Component.literal(
                variant == CockroachEntity.VARIANT_RIBBON
                        ? "§c绯缎已潜伏进箱子里！走近看看箱缝里的酒红触角，然后点开试试……"
                        : "§e曲奇已钻进箱子里！试试普通点开，或蹲着拿曲奇点开~"));
        return 1;
    }

    private static int clearNearby(ServerPlayer player) {
        ServerLevel level = (ServerLevel) player.level();
        List<CockroachEntity> list = level.getEntitiesOfClass(CockroachEntity.class,
                player.getBoundingBox().inflate(32.0), e -> !e.isTame());
        for (CockroachEntity r : list) {
            r.discard();
        }
        player.sendSystemMessage(Component.literal("§7已清理附近 " + list.size() + " 只野生蟑螂娘。"));
        return list.size();
    }

    private static int triggerRescue(ServerPlayer player) {
        ServerLevel level = (ServerLevel) player.level();
        List<CockroachEntity> ribbons = level.getEntitiesOfClass(CockroachEntity.class,
                player.getBoundingBox().inflate(36.0), e -> e.isAlive() && e.isRibbon());
        CockroachEntity ribbon = ribbons.stream()
                .filter(e -> e.isTame() && e.isOwnedBy(player))
                .min(Comparator.comparingDouble(e -> e.distanceToSqr(player)))
                .orElseGet(() -> ribbons.stream()
                        .min(Comparator.comparingDouble(e -> e.distanceToSqr(player)))
                        .orElse(null));
        if (ribbon == null) {
            player.sendSystemMessage(Component.literal("§7附近 36 格内没有绯缎哦。"));
            return 0;
        }
        if (!ribbon.isTame()) {
            ribbon.tame(player);
            ribbon.setTrust(100);
            ribbon.setAffection(Math.max(ribbon.getAffection(), 60));
            if (ribbon.getHomePos() == null) {
                ribbon.setHomePos(player.blockPosition());
            }
        }
        if (!ribbon.isOwnedBy(player)) {
            player.sendSystemMessage(Component.literal("§7这只绯缎不是你的伙伴哦。"));
            return 0;
        }
        RoachFamilyController.resetCooldowns(player);
        BlockPos base = player.blockPosition();
        int rise = 16;
        for (int dy = 2; dy <= 16; dy++) {
            if (!level.getBlockState(base.above(dy)).getCollisionShape(level, base.above(dy)).isEmpty()) {
                rise = Math.max(6, Math.min(10, dy - 1));
                break;
            }
        }
        player.teleportTo(player.getX(), player.getY() + rise, player.getZ());
        player.setOnGround(false);
        player.fallDistance = 4.5f;
        player.setDeltaMovement(0.0, -0.55, 0.0);
        boolean started = RoachFamilyController.tryMidAirRescue(player);
        if (!started) {
            player.sendSystemMessage(Component.literal("§7当前状态暂时无法触发绝境救援。"));
            return 0;
        }
        player.sendOverlayMessage(Component.literal("§d已触发绝境救援演出！"));
        return 1;
    }

    private static int setScale(ServerPlayer player, float value) {
        ServerLevel level = (ServerLevel) player.level();
        List<CockroachEntity> list = level.getEntitiesOfClass(CockroachEntity.class,
                player.getBoundingBox().inflate(16.0), CockroachEntity::isAlive);
        if (list.isEmpty()) {
            player.sendSystemMessage(Component.literal("§7附近没有蟑螂娘哦。"));
            return 0;
        }
        for (CockroachEntity r : list) {
            r.setVisualScale(value);
        }
        player.sendOverlayMessage(Component.literal(String.format("§d已将附近 %d 只蟑螂娘体型设为 %.2fx", list.size(), value)));
        return list.size();
    }

    private static int resetScale(ServerPlayer player) {
        ServerLevel level = (ServerLevel) player.level();
        List<CockroachEntity> list = level.getEntitiesOfClass(CockroachEntity.class,
                player.getBoundingBox().inflate(16.0), CockroachEntity::isAlive);
        if (list.isEmpty()) {
            player.sendSystemMessage(Component.literal("§7附近没有蟑螂娘哦。"));
            return 0;
        }
        for (CockroachEntity r : list) {
            r.setVisualScale(r.isRibbon() ? CockroachEntity.RIBBON_DEFAULT_SCALE : CockroachEntity.COOKIE_DEFAULT_SCALE);
        }
        player.sendOverlayMessage(Component.literal("§e已恢复默认体型（曲奇 1.00x / 绯缎 1.50x）"));
        return list.size();
    }

    private static int triggerYandere(ServerPlayer player, String mode) {
        ServerLevel level = (ServerLevel) player.level();
        List<CockroachEntity> all = level.getEntitiesOfClass(CockroachEntity.class,
                player.getBoundingBox().inflate(32.0), CockroachEntity::isAlive);
        if (all.isEmpty()) {
            player.sendSystemMessage(Component.literal("§7附近没有蟑螂娘哦（先 /roach spawn 召唤姐妹俩）。"));
            return 0;
        }
        if ("calm".equals(mode)) {
            for (CockroachEntity r : all) {
                if (r.isYandereLocking(player)) {
                    r.releaseYandereLock(level, player, false);
                }
                r.setJealousy(0);
                r.clearExpressionOverride();
            }
            player.sendOverlayMessage(Component.literal("§d已安抚附近蟑螂娘并解除双翼锁怀"));
            return all.size();
        }
        for (CockroachEntity r : all) {
            if (!r.isTame()) {
                r.tame(player);
                r.setTrust(100);
            }
            if (!r.isOwnedBy(player)) continue;
            r.setAffection(Math.max(r.getAffection(), 120));
            if (r.getHomePos() == null) {
                r.setHomePos(player.blockPosition());
            }
            r.setJealousy(Math.max(r.getJealousy(), "lock".equals(mode) ? 80 : 75));
            r.resetYandereCooldowns();
        }
        if ("behind".equals(mode)) {
            CockroachEntity stalker = all.stream()
                    .filter(e -> e.isTame() && e.isOwnedBy(player) && !e.isBusyLocked())
                    .min(Comparator.comparingInt(CockroachEntity::getVariant)
                            .thenComparingDouble(e -> e.distanceToSqr(player)))
                    .orElse(null);
            if (stalker == null || !stalker.startBehindStare(level, player)) {
                player.sendSystemMessage(Component.literal("§7当前暂时无法触发背后凝视。"));
                return 0;
            }
            player.sendOverlayMessage(Component.literal("§c她已经无声站在你身后了……转头看看吧。"));
            return 1;
        }
        if ("chest".equals(mode)) {
            player.sendOverlayMessage(Component.literal("§c已进入病娇伏击状态：现在去打开任意一个空箱子试试吧♡"));
            return all.size();
        }
        if ("drop".equals(mode)) {
            CockroachEntity ribbon = all.stream()
                    .filter(e -> e.isRibbon() && e.isTame() && e.isOwnedBy(player))
                    .min(Comparator.comparingDouble(e -> e.distanceToSqr(player)))
                    .orElse(null);
            if (ribbon == null) {
                player.sendSystemMessage(Component.literal("§7附近没有可触发高空抛下演出的绯缎哦。"));
                return 0;
            }
            if (!ribbon.startYandereSkyDrop(level, player)) {
                player.sendSystemMessage(Component.literal("§7上方净空不足 8 格，请到室外空地再试哦。"));
                return 0;
            }
            return 1;
        }
        // lock
        CockroachEntity ribbon = all.stream()
                .filter(e -> e.isRibbon() && e.isTame() && e.isOwnedBy(player))
                .min(Comparator.comparingDouble(e -> e.distanceToSqr(player)))
                .orElse(null);
        if (ribbon == null) {
            player.sendSystemMessage(Component.literal("§7附近没有可触发双翼锁怀的绯缎哦。"));
            return 0;
        }
        return ribbon.startYandereLock(level, player) ? 1 : 0;
    }

    private static int triggerCrossover(ServerPlayer player) {
        int count = RoachFamilyController.tryAscarisCrossover(player, true);
        if (count == 0) {
            player.sendSystemMessage(Component.literal("§7附近没有已驯服的蟑螂娘哦。"));
        } else {
            player.sendOverlayMessage(Component.literal("§d已触发《病娇蛔虫娘》跨界吃醋彩蛋！"));
        }
        return count;
    }

    private static int triggerLapPillow(ServerPlayer player, String mode) {
        ServerLevel level = (ServerLevel) player.level();
        boolean preferCookie = "cookie".equals(mode);
        boolean preferRibbon = "ribbon".equals(mode);
        List<CockroachEntity> all = level.getEntitiesOfClass(CockroachEntity.class,
                player.getBoundingBox().inflate(24.0), e -> e.isAlive() && !e.isInChest());

        CockroachEntity target = null;
        if (preferCookie) {
            target = all.stream().filter(CockroachEntity::isCookie)
                    .filter(e -> e.isTame() && e.isOwnedBy(player))
                    .min(Comparator.comparingDouble(e -> e.distanceToSqr(player)))
                    .orElseGet(() -> all.stream().filter(CockroachEntity::isCookie)
                            .min(Comparator.comparingDouble(e -> e.distanceToSqr(player)))
                            .orElse(null));
        } else if (preferRibbon) {
            target = all.stream().filter(CockroachEntity::isRibbon)
                    .filter(e -> e.isTame() && e.isOwnedBy(player))
                    .min(Comparator.comparingDouble(e -> e.distanceToSqr(player)))
                    .orElseGet(() -> all.stream().filter(CockroachEntity::isRibbon)
                            .min(Comparator.comparingDouble(e -> e.distanceToSqr(player)))
                            .orElse(null));
        } else {
            // auto：优先绯缎，若仅曲奇则触发曲奇反向膝枕
            target = all.stream().filter(CockroachEntity::isRibbon)
                    .filter(e -> e.isTame() && e.isOwnedBy(player))
                    .min(Comparator.comparingDouble(e -> e.distanceToSqr(player)))
                    .orElseGet(() -> all.stream().filter(CockroachEntity::isRibbon)
                            .min(Comparator.comparingDouble(e -> e.distanceToSqr(player)))
                            .orElseGet(() -> all.stream().filter(CockroachEntity::isCookie)
                                    .filter(e -> e.isTame() && e.isOwnedBy(player))
                                    .min(Comparator.comparingDouble(e -> e.distanceToSqr(player)))
                                    .orElseGet(() -> all.stream().filter(CockroachEntity::isCookie)
                                            .min(Comparator.comparingDouble(e -> e.distanceToSqr(player)))
                                            .orElse(null))));
        }

        if (target == null) {
            player.sendSystemMessage(Component.literal(
                    preferCookie ? "§7附近没有可枕过来的曲奇哦。" : (preferRibbon ? "§7附近没有可提供膝枕的绯缎哦。" : "§7附近没有可触发膝枕的蟑螂娘哦。")));
            return 0;
        }
        if (!target.isTame()) {
            target.tame(player);
            target.setTrust(100);
            target.setAffection(Math.max(target.getAffection(), 60));
            if (target.getHomePos() == null) {
                target.setHomePos(player.blockPosition());
            }
        }
        if (!target.isOwnedBy(player)) {
            player.sendSystemMessage(Component.literal("§7她还不是你的伙伴哦。"));
            return 0;
        }
        return (target.isCookie() ? target.startOwnerLapPillow(player) : target.startLapPillow(player)) ? 1 : 0;
    }

    private static int triggerCarry(ServerPlayer player) {
        ServerLevel level = (ServerLevel) player.level();
        List<CockroachEntity> ribbons = level.getEntitiesOfClass(CockroachEntity.class,
                player.getBoundingBox().inflate(24.0), e -> e.isAlive() && e.isRibbon() && !e.isInChest());
        CockroachEntity ribbon = ribbons.stream()
                .filter(e -> e.isTame() && e.isOwnedBy(player))
                .min(Comparator.comparingDouble(e -> e.distanceToSqr(player)))
                .orElseGet(() -> ribbons.stream()
                        .min(Comparator.comparingDouble(e -> e.distanceToSqr(player)))
                        .orElse(null));
        if (ribbon == null) {
            player.sendSystemMessage(Component.literal("§7附近没有可抱飞的绯缎哦。"));
            return 0;
        }
        if (!ribbon.isTame()) {
            ribbon.tame(player);
            ribbon.setTrust(100);
            ribbon.setAffection(Math.max(ribbon.getAffection(), 60));
            if (ribbon.getHomePos() == null) {
                ribbon.setHomePos(player.blockPosition());
            }
        }
        if (!ribbon.isOwnedBy(player)) {
            player.sendSystemMessage(Component.literal("§7这只绯缎不是你的伙伴哦。"));
            return 0;
        }
        return ribbon.startCarryFlight(player, false) ? 1 : 0;
    }

    private static int toggleRibbonFlight(ServerPlayer player) {
        ServerLevel level = (ServerLevel) player.level();
        CockroachEntity ribbon = level.getEntitiesOfClass(CockroachEntity.class,
                        player.getBoundingBox().inflate(24.0), e -> e.isAlive() && e.isRibbon() && !e.isInChest())
                .stream()
                .min(Comparator.comparingDouble(e -> e.distanceToSqr(player)))
                .orElse(null);
        if (ribbon == null) {
            player.sendSystemMessage(Component.literal("§7附近没有可起飞的绯缎。"));
            return 0;
        }
        if (ribbon.isFlying()) {
            ribbon.stopFlying();
            player.sendSystemMessage(Component.literal("§d绯缎收起翅膀降落了。"));
        } else {
            ribbon.startFlying(player.getEyePosition().add(0, 1.8, 0), 120);
            player.sendSystemMessage(Component.literal("§d绯缎展开黑金双翅起飞盘旋！"));
        }
        return 1;
    }

    private static int giveKit(ServerPlayer player) {
        player.addItem(new ItemStack(JRItems.Companion.getBLUE_WHITE_SLIPPER()));
        player.addItem(new ItemStack(JRItems.Companion.getINSECTICIDE_SPRAY()));
        player.addItem(new ItemStack(org.cneko.justarod.block.JRBlocks.ROACH_GLUE_TRAP.asItem(), 4));
        player.addItem(new ItemStack(Items.COOKIE, 16));
        player.sendSystemMessage(Component.literal("§e已发放人虫整活三件套（蓝白人字拖 / 杀虫喷雾 / 甜点粘虫板）+ 曲奇！"));
        return 1;
    }

    private static int setBond(ServerPlayer player, int affection) {
        ServerLevel level = (ServerLevel) player.level();
        List<CockroachEntity> list = level.getEntitiesOfClass(CockroachEntity.class,
                player.getBoundingBox().inflate(16.0), CockroachEntity::isAlive);
        for (CockroachEntity r : list) {
            if (affection >= 60 && !r.isTame()) {
                r.tame(player);
                r.setTrust(100);
            }
            r.setAffection(affection);
            r.setHomePos(player.blockPosition());
        }
        player.sendSystemMessage(Component.literal(
                "§d已将附近 " + list.size() + " 只蟑螂娘羁绊设为 " + affection + "（100 以上进入「真正的家人」阶段）"));
        return list.size();
    }

    private static int setJealousy(ServerPlayer player, int value) {
        ServerLevel level = (ServerLevel) player.level();
        List<CockroachEntity> list = level.getEntitiesOfClass(CockroachEntity.class,
                player.getBoundingBox().inflate(16.0), CockroachEntity::isAlive);
        int jealousCount = 0;
        for (CockroachEntity r : list) {
            r.setJealousy(value);
            if (r.isJealous()) jealousCount++;
        }
        player.sendSystemMessage(Component.literal(
                "§d已将附近 " + list.size() + " 只蟑螂娘醋意设为 " + value
                        + (value >= 35 && jealousCount == 0
                        ? " §7（需先驯服建立关系才会进入吃醋黏人状态）"
                        : "（当前 " + jealousCount + " 只进入吃醋黏人状态）")));
        return list.size();
    }

    private static int triggerHomecoming(ServerPlayer player) {
        int greeted = RoachFamilyController.triggerHomecoming(player);
        if (greeted == 0) {
            player.sendSystemMessage(Component.literal("§7附近没有已驯服的蟑螂娘哦。"));
        }
        return greeted;
    }

    private static int triggerCuddle(ServerPlayer player) {
        int count = RoachFamilyController.handlePlayerStartSleeping(player, player.blockPosition());
        if (count == 0) {
            player.sendSystemMessage(Component.literal("§7附近没有达到「偷偷照顾/已驯服」阶段的蟑螂娘。"));
        }
        return count;
    }

    private static int triggerEmote(ServerPlayer player, String name) {
        ServerLevel level = (ServerLevel) player.level();
        List<CockroachEntity> list = level.getEntitiesOfClass(CockroachEntity.class,
                player.getBoundingBox().inflate(16.0), e -> e.isAlive() && !e.isInChest());
        if (list.isEmpty()) {
            player.sendSystemMessage(Component.literal("§7附近没有在箱外的蟑螂娘。"));
            return 0;
        }
        String key = name.trim().toLowerCase();
        if ("clear".equals(key)) {
            for (CockroachEntity r : list) {
                r.clearEmote();
                r.clearExpressionOverride();
                r.stopFlying();
                r.exitCuddleBed();
                r.setOrderedToSit(false);
            }
            player.sendSystemMessage(Component.literal("§7已恢复附近 " + list.size() + " 只蟑螂娘的常规待机状态。"));
            return list.size();
        }
        if ("sit".equals(key)) {
            for (CockroachEntity r : list) {
                r.stopFlying();
                r.exitCuddleBed();
                r.clearEmote();
                r.setOrderedToSit(true);
                r.getNavigation().stop();
            }
            player.sendSystemMessage(Component.literal("§e已让附近 " + list.size() + " 只蟑螂娘乖乖坐下（sit）。"));
            return list.size();
        }
        if ("cuddle_sleep".equals(key)) {
            CockroachEntity cookie = list.stream().filter(CockroachEntity::isCookie).findFirst().orElse(null);
            CockroachEntity ribbon = list.stream().filter(CockroachEntity::isRibbon).findFirst().orElse(null);
            BlockPos center = player.blockPosition();
            if (cookie != null) cookie.enterCuddleBed(center, -1, 0);
            if (ribbon != null) ribbon.enterCuddleBed(center, 1, 0);
            int count = (cookie != null ? 1 : 0) + (ribbon != null ? 1 : 0);
            player.sendSystemMessage(Component.literal("§d已预览钻被窝贴贴（cuddle_sleep）。"));
            return count;
        }
        if ("fly".equals(key)) {
            int count = 0;
            for (CockroachEntity r : list) {
                if (r.isRibbon()) {
                    r.startFlying(player.getEyePosition().add(0, 1.8, 0), 120);
                    count++;
                }
            }
            player.sendSystemMessage(Component.literal(count > 0 ? "§d绯缎已起飞（fly）。" : "§7附近没有可起飞的绯缎。"));
            return count;
        }
        CockroachEmote emote = CockroachEmote.byKey(key);
        if (emote == CockroachEmote.NONE) {
            player.sendSystemMessage(Component.literal("§c未知动作: " + name + "（可用 clear / sit / wave / bow / hop / wing_flutter / high_five / dance / scout / startle / doze / pet_nuzzle / give_care / eat / flight / carry_fly / lap_pillow / cuddle_sleep / fly）"));
            return 0;
        }
        if (emote == CockroachEmote.HIGH_FIVE) {
            CockroachEntity cookie = list.stream().filter(CockroachEntity::isCookie)
                    .min(Comparator.comparingDouble(e -> e.distanceToSqr(player))).orElse(null);
            CockroachEntity ribbon = list.stream().filter(CockroachEntity::isRibbon)
                    .min(Comparator.comparingDouble(e -> e.distanceToSqr(player))).orElse(null);
            if (cookie != null && ribbon != null) {
                Vec3 forward = Vec3.directionFromRotation(0, player.getYRot()).normalize();
                Vec3 right = new Vec3(-forward.z, 0, forward.x).normalize();
                Vec3 center = player.position().add(forward.scale(2.6));
                double halfGap = (15.7 / 16.0) * 0.5;
                float faceYaw = player.getYRot() + 180.0f;
                cookie.stopFlying();
                ribbon.stopFlying();
                cookie.setOrderedToSit(false);
                ribbon.setOrderedToSit(false);
                cookie.getNavigation().stop();
                ribbon.getNavigation().stop();
                cookie.setPos(center.x - right.x * halfGap, center.y, center.z - right.z * halfGap);
                ribbon.setPos(center.x + right.x * halfGap, center.y, center.z + right.z * halfGap);
                cookie.setYRot(faceYaw);
                cookie.setYBodyRot(faceYaw);
                cookie.setYHeadRot(faceYaw);
                ribbon.setYRot(faceYaw);
                ribbon.setYBodyRot(faceYaw);
                ribbon.setYHeadRot(faceYaw);
                cookie.playEmote(CockroachEmote.HIGH_FIVE);
                ribbon.playEmote(CockroachEmote.HIGH_FIVE);
                player.sendSystemMessage(Component.literal("§d已对齐曲奇 & 绯缎（间距 15.7 模型单位）同步播放默契击掌（high_five）！"));
                return 2;
            }
        }
        for (CockroachEntity r : list) {
            r.stopFlying();
            r.exitCuddleBed();
            r.getNavigation().stop();
            r.playEmote(emote);
        }
        player.sendSystemMessage(Component.literal("§e已触发附近 " + list.size() + " 只蟑螂娘动作：" + emote.animKey()));
        return list.size();
    }

    private static int triggerSay(ServerPlayer player, String text) {
        ServerLevel level = (ServerLevel) player.level();
        List<CockroachEntity> list = level.getEntitiesOfClass(CockroachEntity.class,
                player.getBoundingBox().inflate(16.0), CockroachEntity::isAlive);
        if (list.isEmpty()) {
            player.sendSystemMessage(Component.literal("§7附近没有蟑螂娘哦。"));
            return 0;
        }
        for (CockroachEntity r : list) {
            r.say(r.isRibbon() ? "§d「" + text + "」" : "§e「" + text + "」");
        }
        player.sendOverlayMessage(Component.literal("§7已让附近 " + list.size() + " 只蟑螂娘冒出头顶气泡"));
        return list.size();
    }

    private static int triggerFace(ServerPlayer player, String name) {
        ServerLevel level = (ServerLevel) player.level();
        List<CockroachEntity> list = level.getEntitiesOfClass(CockroachEntity.class,
                player.getBoundingBox().inflate(16.0), CockroachEntity::isAlive);
        if (list.isEmpty()) {
            player.sendSystemMessage(Component.literal("§7附近没有蟑螂娘哦。"));
            return 0;
        }
        String key = name.trim().toLowerCase();
        if ("auto".equals(key)) {
            for (CockroachEntity r : list) {
                r.clearExpressionOverride();
            }
            player.sendOverlayMessage(Component.literal("§e已恢复附近 " + list.size() + " 只蟑螂娘的自动表情切换"));
            return list.size();
        }
        CockroachExpression expr = CockroachExpression.byKey(key);
        if (expr == null) {
            player.sendSystemMessage(Component.literal("§c未知表情: " + name + "（可用 auto / normal / panic / teary / blush / yandere / dizzy）"));
            return 0;
        }
        for (CockroachEntity r : list) {
            r.setExpressionOverride(expr, -1);
        }
        player.sendOverlayMessage(Component.literal("§d已锁定附近 " + list.size() + " 只蟑螂娘表情：" + expr.key()));
        return list.size();
    }
}
