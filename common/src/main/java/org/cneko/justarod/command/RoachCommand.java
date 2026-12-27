package org.cneko.justarod.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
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
import org.cneko.justarod.roach.CockroachEntity;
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

        root.then(Commands.literal("kit")
                .executes(ctx -> giveKit(ctx.getSource().getPlayerOrException())));

        root.then(Commands.literal("bond")
                .then(Commands.argument("affection", IntegerArgumentType.integer(0, 200))
                        .executes(ctx -> setBond(ctx.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(ctx, "affection")))));

        root.then(Commands.literal("homecoming")
                .executes(ctx -> triggerHomecoming(ctx.getSource().getPlayerOrException())));

        root.then(Commands.literal("cuddle")
                .executes(ctx -> triggerCuddle(ctx.getSource().getPlayerOrException())));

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
        // 11.2 模型单位 = 11.2 / 16 = 0.7 格间距
        double halfGap = (11.2 / 16.0) * 0.5;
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
}
