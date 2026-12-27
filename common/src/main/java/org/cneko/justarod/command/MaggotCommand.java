package org.cneko.justarod.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.phys.Vec3;
import org.cneko.justarod.block.JRBlocks;
import org.cneko.justarod.entity.JREntities;
import org.cneko.justarod.item.JRItems;
import org.cneko.justarod.maggot.MaggotBackpackContainer;
import org.cneko.justarod.maggot.MaggotCookingController;
import org.cneko.justarod.maggot.MaggotCookingPotBlockEntity;
import org.cneko.justarod.maggot.MaggotCulinaryGacha;
import org.cneko.justarod.maggot.MaggotDishItem;
import org.cneko.justarod.maggot.MaggotEcologyController;
import org.cneko.justarod.maggot.MaggotEntity;
import org.cneko.justarod.maggot.MaggotPoseState;
import org.cneko.justarod.packet.MaggotVisualEventPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

import java.util.Comparator;
import java.util.List;

/**
 * /maggot 调试与拍片演出命令：一键召唤人工/野生蛆娘、全身 4 槽位贴贴叠叠乐、姿态切换、保龄球打滚与洗香香对照。
 */
public final class MaggotCommand {

    private MaggotCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        var root = Commands.literal("maggot");

        // /maggot spawn [artificial|wild|tamed_artificial|tamed_wild]
        root.then(Commands.literal("spawn")
                .executes(ctx -> spawnOne(ctx.getSource().getPlayerOrException(), false, true))
                .then(Commands.literal("artificial").executes(ctx -> spawnOne(ctx.getSource().getPlayerOrException(), false, false)))
                .then(Commands.literal("wild").executes(ctx -> spawnOne(ctx.getSource().getPlayerOrException(), true, false)))
                .then(Commands.literal("tamed_artificial").executes(ctx -> spawnOne(ctx.getSource().getPlayerOrException(), false, true)))
                .then(Commands.literal("tamed_wild").executes(ctx -> spawnOne(ctx.getSource().getPlayerOrException(), true, true))));

        // /maggot pair —— 并排召唤人工粉白 + 野生灰白双形态对比！
        root.then(Commands.literal("pair")
                .executes(ctx -> spawnPair(ctx.getSource().getPlayerOrException())));

        root.then(Commands.literal("dance")
                .executes(ctx -> dance(ctx.getSource().getPlayerOrException())));

        // /maggot cling <head|back|left_thigh|right_thigh|lap|clear|all4>
        root.then(Commands.literal("cling")
                .then(Commands.literal("head").executes(ctx -> clingNearest(ctx.getSource().getPlayerOrException(), MaggotEntity.CLING_HEAD)))
                .then(Commands.literal("back").executes(ctx -> clingNearest(ctx.getSource().getPlayerOrException(), MaggotEntity.CLING_BACK)))
                .then(Commands.literal("left_thigh").executes(ctx -> clingNearest(ctx.getSource().getPlayerOrException(), MaggotEntity.CLING_LEFT_THIGH)))
                .then(Commands.literal("right_thigh").executes(ctx -> clingNearest(ctx.getSource().getPlayerOrException(), MaggotEntity.CLING_RIGHT_THIGH)))
                .then(Commands.literal("lap").executes(ctx -> clingNearest(ctx.getSource().getPlayerOrException(), MaggotEntity.CLING_LAP)))
                .then(Commands.literal("clear").executes(ctx -> clearAllCling(ctx.getSource().getPlayerOrException())))
                .then(Commands.literal("all4").executes(ctx -> attachAllFour(ctx.getSource().getPlayerOrException()))));

        // /maggot pose <name>
        root.then(Commands.literal("pose")
                .then(Commands.argument("pose", StringArgumentType.word())
                        .suggests((ctx, builder) -> {
                            for (MaggotPoseState p : MaggotPoseState.values()) {
                                builder.suggest(p.key());
                            }
                            return builder.buildFuture();
                        })
                        .executes(ctx -> setNearestPose(ctx.getSource().getPlayerOrException(), StringArgumentType.getString(ctx, "pose")))));

        // /maggot variant <artificial|wild>
        root.then(Commands.literal("variant")
                .then(Commands.literal("artificial").executes(ctx -> setNearestVariant(ctx.getSource().getPlayerOrException(), MaggotEntity.VARIANT_ARTIFICIAL)))
                .then(Commands.literal("wild").executes(ctx -> setNearestVariant(ctx.getSource().getPlayerOrException(), MaggotEntity.VARIANT_WILD))));

        // /maggot wash / dirty / roll / pupate / feast / squash / stink / swarm [count]
        root.then(Commands.literal("wash").executes(ctx -> washNearest(ctx.getSource().getPlayerOrException())));
        root.then(Commands.literal("dirty").executes(ctx -> dirtyNearest(ctx.getSource().getPlayerOrException())));
        root.then(Commands.literal("roll").executes(ctx -> rollNearest(ctx.getSource().getPlayerOrException())));
        root.then(Commands.literal("pupate").executes(ctx -> pupateNearest(ctx.getSource().getPlayerOrException())));
        root.then(Commands.literal("feast").executes(ctx -> feastNearest(ctx.getSource().getPlayerOrException())));
        root.then(Commands.literal("squash").executes(ctx -> squashNearest(ctx.getSource().getPlayerOrException())));
        root.then(Commands.literal("stink").executes(ctx -> stinkNearest(ctx.getSource().getPlayerOrException())));
        root.then(Commands.literal("bloat").executes(ctx -> bloatNearest(ctx.getSource().getPlayerOrException())));
        root.then(Commands.literal("regurgitate").executes(ctx -> regurgitateNearest(ctx.getSource().getPlayerOrException())));
        root.then(Commands.literal("nibble").executes(ctx -> nibbleNearest(ctx.getSource().getPlayerOrException())));
        root.then(Commands.literal("egg").executes(ctx -> eggNearest(ctx.getSource().getPlayerOrException())));
        root.then(Commands.literal("liquefy").executes(ctx -> liquefyNearest(ctx.getSource().getPlayerOrException())));
        root.then(Commands.literal("wound").executes(ctx -> woundNearest(ctx.getSource().getPlayerOrException())));
        root.then(Commands.literal("vigil").executes(ctx -> vigilNearest(ctx.getSource().getPlayerOrException())));
        root.then(Commands.literal("brood").executes(ctx -> broodAtPlayer(ctx.getSource().getPlayerOrException())));
        root.then(Commands.literal("eye")
                .executes(ctx -> setCompoundEyePreview(ctx.getSource().getPlayerOrException(), 2,
                        "§b已切换「宽视野 + 左右真实后视六边形副眼 + 3D 生熟度标注」复眼模式（/maggot eye 360 可切换真·360°全景）"))
                .then(Commands.literal("rear").executes(ctx -> setCompoundEyePreview(ctx.getSource().getPlayerOrException(), 2,
                        "§b已切换「宽视野 + 左右真实后视六边形副眼」复眼模式")))
                .then(Commands.literal("360").executes(ctx -> setCompoundEyePreview(ctx.getSource().getPlayerOrException(), 3,
                        "§b✦ 已切换「真·360° 四向无缝苍蝇全景复眼」模式！（再次输入 /maggot eye off 关闭）")))
                .then(Commands.literal("off").executes(ctx -> setCompoundEyePreview(ctx.getSource().getPlayerOrException(), 4,
                        "§7已关闭复眼预览"))));
        root.then(Commands.literal("stomach")
                .then(Commands.literal("empty").executes(ctx -> setNearestStomach(ctx.getSource().getPlayerOrException(), MaggotEntity.STOMACH_EMPTY, "empty")))
                .then(Commands.literal("flesh").executes(ctx -> setNearestStomach(ctx.getSource().getPlayerOrException(), MaggotEntity.STOMACH_FLESH_RED, "flesh")))
                .then(Commands.literal("rot").executes(ctx -> setNearestStomach(ctx.getSource().getPlayerOrException(), MaggotEntity.STOMACH_ROT_GREEN, "rot")))
                .then(Commands.literal("sweet").executes(ctx -> setNearestStomach(ctx.getSource().getPlayerOrException(), MaggotEntity.STOMACH_SWEET_PINK, "sweet")))
                .then(Commands.literal("egg").executes(ctx -> setNearestStomach(ctx.getSource().getPlayerOrException(), MaggotEntity.STOMACH_EGG_PULSE, "egg"))));
        root.then(Commands.literal("swarm")
                .executes(ctx -> spawnSwarm(ctx.getSource().getPlayerOrException(), 5))
                .then(Commands.argument("count", IntegerArgumentType.integer(2, 10))
                        .executes(ctx -> spawnSwarm(ctx.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(ctx, "count")))));

        // /maggot mood <normal|feast|stare|pupating|wing_fail|burrow|squashed>
        root.then(Commands.literal("mood")
                .then(Commands.literal("normal").executes(ctx -> setNearestMood(ctx.getSource().getPlayerOrException(), MaggotEntity.MOOD_NORMAL, "normal")))
                .then(Commands.literal("feast").executes(ctx -> setNearestMood(ctx.getSource().getPlayerOrException(), MaggotEntity.MOOD_FEAST, "feast")))
                .then(Commands.literal("stare").executes(ctx -> setNearestMood(ctx.getSource().getPlayerOrException(), MaggotEntity.MOOD_CREEPY_STARE, "stare")))
                .then(Commands.literal("pupating").executes(ctx -> setNearestMood(ctx.getSource().getPlayerOrException(), MaggotEntity.MOOD_PUPATING, "pupating")))
                .then(Commands.literal("wing_fail").executes(ctx -> setNearestMood(ctx.getSource().getPlayerOrException(), MaggotEntity.MOOD_WING_FAIL, "wing_fail")))
                .then(Commands.literal("burrow").executes(ctx -> setNearestMood(ctx.getSource().getPlayerOrException(), MaggotEntity.MOOD_BURROW, "burrow")))
                .then(Commands.literal("squashed").executes(ctx -> setNearestMood(ctx.getSource().getPlayerOrException(), MaggotEntity.MOOD_SQUASHED, "squashed")))
                .then(Commands.literal("liquefying").executes(ctx -> setNearestMood(ctx.getSource().getPlayerOrException(), MaggotEntity.MOOD_LIQUEFYING, "liquefying"))));

        // /maggot hunger <0..100> / trust <0..100>
        root.then(Commands.literal("hunger")
                .then(Commands.argument("value", IntegerArgumentType.integer(0, 100))
                        .executes(ctx -> setNearestHunger(ctx.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(ctx, "value")))));
        root.then(Commands.literal("trust")
                .then(Commands.argument("value", IntegerArgumentType.integer(0, 100))
                        .executes(ctx -> setNearestTrust(ctx.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(ctx, "value")))));

        // /maggot status / bag / cook [pot|wild|onsen|campfire]
        root.then(Commands.literal("status").executes(ctx -> showNearestStatus(ctx.getSource().getPlayerOrException())));
        root.then(Commands.literal("bag").executes(ctx -> openNearestBag(ctx.getSource().getPlayerOrException())));
        root.then(Commands.literal("cook")
                .executes(ctx -> showcaseCook(ctx.getSource().getPlayerOrException(), false, false, false))
                .then(Commands.literal("pot").executes(ctx -> showcaseCook(ctx.getSource().getPlayerOrException(), false, false, false)))
                .then(Commands.literal("wild").executes(ctx -> showcaseCook(ctx.getSource().getPlayerOrException(), true, false, false)))
                .then(Commands.literal("onsen").executes(ctx -> showcaseCook(ctx.getSource().getPlayerOrException(), false, true, false)))
                .then(Commands.literal("campfire").executes(ctx -> showcaseCook(ctx.getSource().getPlayerOrException(), false, false, true)))
                .then(Commands.literal("gacha")
                        .executes(ctx -> showcaseCookGacha(ctx.getSource().getPlayerOrException(), MaggotCulinaryGacha.Rarity.UR))
                        .then(Commands.literal("r").executes(ctx -> showcaseCookGacha(ctx.getSource().getPlayerOrException(), MaggotCulinaryGacha.Rarity.R)))
                        .then(Commands.literal("sr").executes(ctx -> showcaseCookGacha(ctx.getSource().getPlayerOrException(), MaggotCulinaryGacha.Rarity.SR)))
                        .then(Commands.literal("ssr").executes(ctx -> showcaseCookGacha(ctx.getSource().getPlayerOrException(), MaggotCulinaryGacha.Rarity.SSR)))
                        .then(Commands.literal("ur").executes(ctx -> showcaseCookGacha(ctx.getSource().getPlayerOrException(), MaggotCulinaryGacha.Rarity.UR)))
                        .then(Commands.literal("cursed").executes(ctx -> showcaseCookGacha(ctx.getSource().getPlayerOrException(), MaggotCulinaryGacha.Rarity.CURSED)))));

        dispatcher.register(root);
    }

    private static int spawnOne(ServerPlayer player, boolean wild, boolean tamed) {
        ServerLevel level = (ServerLevel) player.level();
        MaggotEntity maggot = JREntities.MAGGOT.create(level, EntitySpawnReason.COMMAND);
        if (maggot == null) return 0;
        if (wild) {
            maggot.configureAsWild();
        } else {
            maggot.configureAsArtificial();
        }
        if (tamed) {
            maggot.tame(player);
            maggot.setTrust(100);
        }
        Vec3 forward = player.getLookAngle().multiply(1, 0, 1);
        if (forward.lengthSqr() < 0.01) forward = new Vec3(0, 0, 1);
        Vec3 pos = player.position().add(forward.normalize().scale(1.8));
        maggot.setPos(pos.x, player.getY(), pos.z);
        maggot.setYRot(player.getYRot() + 180f);
        level.addFreshEntity(maggot);
        player.sendSystemMessage(Component.literal("§d已召唤 " + (tamed ? "已驯服" : "未驯服") + (wild ? "野生灰白蛆娘" : "人工粉白蛆娘") + "！"));
        return 1;
    }

    private static int spawnPair(ServerPlayer player) {
        ServerLevel level = (ServerLevel) player.level();
        Vec3 forward = player.getLookAngle().multiply(1, 0, 1);
        if (forward.lengthSqr() < 0.01) forward = new Vec3(0, 0, 1);
        forward = forward.normalize();
        Vec3 right = new Vec3(-forward.z, 0, forward.x);

        MaggotEntity art = JREntities.MAGGOT.create(level, EntitySpawnReason.COMMAND);
        MaggotEntity wild = JREntities.MAGGOT.create(level, EntitySpawnReason.COMMAND);
        if (art == null || wild == null) return 0;
        art.configureAsArtificial();
        art.tame(player);
        art.setTrust(100);
        Vec3 pArt = player.position().add(forward.scale(2.2)).add(right.scale(-0.85));
        art.setPos(pArt.x, player.getY(), pArt.z);
        art.setYRot(player.getYRot() + 180f);

        wild.configureAsWild();
        wild.tame(player);
        wild.setTrust(100);
        Vec3 pWild = player.position().add(forward.scale(2.2)).add(right.scale(0.85));
        wild.setPos(pWild.x, player.getY(), pWild.z);
        wild.setYRot(player.getYRot() + 180f);

        level.addFreshEntity(art);
        level.addFreshEntity(wild);
        player.sendSystemMessage(Component.literal("§d已并排召唤「人工粉白蛆娘」与「野生灰白蛆娘」双形态对照！"));
        return 1;
    }

    private static int dance(ServerPlayer player) {
        ServerLevel level = (ServerLevel) player.level();
        Vec3 forward = Vec3.directionFromRotation(0, player.getYRot());
        Vec3 center = player.position().add(forward.scale(2.6));
        Vec3 side = new Vec3(-forward.z, 0, forward.x).scale(0.7);
        MaggotEntity art = JREntities.MAGGOT.create(level, EntitySpawnReason.COMMAND);
        MaggotEntity wild = JREntities.MAGGOT.create(level, EntitySpawnReason.COMMAND);
        if (art == null || wild == null) return 0;

        art.configureAsArtificial();
        wild.configureAsWild();
        float yaw = player.getYRot() + 180f;
        long start = level.getGameTime() + 10;
        art.prepareDance(center.subtract(side), yaw, start);
        wild.prepareDance(center.add(side), yaw, start);
        if (!level.noCollision(art) || !level.noCollision(wild)
                || !level.getEntitiesOfClass(MaggotEntity.class,
                art.getBoundingBox().minmax(wild.getBoundingBox()), MaggotEntity::isDancing).isEmpty()) {
            player.sendOverlayMessage(Component.literal("§e前方舞台被占用了，请留出一片空地。"));
            return 0;
        }
        if (!level.addFreshEntity(art)) return 0;
        if (!level.addFreshEntity(wild)) {
            art.discard();
            return 0;
        }
        return 2;
    }

    private static int clingNearest(ServerPlayer player, int slot) {
        MaggotEntity m = findNearest(player);
        if (m == null) {
            player.sendSystemMessage(Component.literal("§e附近 24 格内没有蛆娘。"));
            return 0;
        }
        if (!m.isTame()) {
            m.tame(player);
            m.setTrust(100);
        }
        m.attachToHost(player, slot);
        player.sendSystemMessage(Component.literal("§d已让最近的蛆娘贴贴到槽位：" + MaggotEntity.poseForSlot(slot).key()));
        return 1;
    }

    private static int clearAllCling(ServerPlayer player) {
        ServerLevel level = (ServerLevel) player.level();
        List<MaggotEntity> list = level.getEntitiesOfClass(MaggotEntity.class, player.getBoundingBox().inflate(6.0),
                m -> m.isClinging() && m.getClingHostId() == player.getId());
        for (MaggotEntity m : list) {
            m.detachFromHost(true);
        }
        player.sendSystemMessage(Component.literal("§d已将身上 " + list.size() + " 只蛆娘轻轻放回地面。"));
        return 1;
    }

    private static int attachAllFour(ServerPlayer player) {
        ServerLevel level = (ServerLevel) player.level();
        clearAllCling(player);
        int[] slots = {
                MaggotEntity.CLING_HEAD,
                MaggotEntity.CLING_BACK,
                MaggotEntity.CLING_LEFT_THIGH,
                MaggotEntity.CLING_RIGHT_THIGH
        };
        for (int i = 0; i < slots.length; i++) {
            MaggotEntity m = JREntities.MAGGOT.create(level, EntitySpawnReason.COMMAND);
            if (m == null) continue;
            if (i % 2 == 0) {
                m.configureAsArtificial();
            } else {
                m.configureAsWild();
            }
            m.tame(player);
            m.setTrust(100);
            m.setPos(player.getX(), player.getY(), player.getZ());
            level.addFreshEntity(m);
            m.attachToHost(player, slots[i]);
        }
        player.sendSystemMessage(Component.literal("§d✦ 全身挂满！头顶 / 背后 / 左大腿 / 右大腿 4 只人工×野生蛆娘叠叠乐已就位！"));
        return 1;
    }

    private static int setNearestPose(ServerPlayer player, String poseName) {
        MaggotEntity m = findNearest(player);
        if (m == null) {
            player.sendSystemMessage(Component.literal("§e附近 24 格内没有蛆娘。"));
            return 0;
        }
        MaggotPoseState pose = MaggotPoseState.byKey(poseName);
        m.forcePoseForShowcase(pose);
        player.sendSystemMessage(Component.literal("§d已切换蛆娘姿态为：" + pose.key() + "（当前动画：" + m.resolveActiveAnimationName(false) + "）"));
        return 1;
    }

    private static int setNearestVariant(ServerPlayer player, int variant) {
        MaggotEntity m = findNearest(player);
        if (m == null) return 0;
        if (variant == MaggotEntity.VARIANT_WILD) {
            m.configureAsWild();
        } else {
            m.configureAsArtificial();
        }
        player.sendSystemMessage(Component.literal("§d已切换蛆娘形态为：" + (m.isWild() ? "野生灰白" : "人工粉白")));
        return 1;
    }

    private static int washNearest(ServerPlayer player) {
        MaggotEntity m = findNearest(player);
        if (m == null) return 0;
        m.washClean((ServerLevel) player.level(), player);
        return 1;
    }

    private static int dirtyNearest(ServerPlayer player) {
        MaggotEntity m = findNearest(player);
        if (m == null) return 0;
        m.setCleanliness(15);
        player.sendSystemMessage(Component.literal("§e已将蛆娘清洁度设为 15%（野生形态盘旋小飞虫恢复可见）。"));
        return 1;
    }

    private static int rollNearest(ServerPlayer player) {
        MaggotEntity m = findNearest(player);
        if (m == null) return 0;
        Vec3 dir = player.getLookAngle().multiply(1, 0, 1);
        if (dir.lengthSqr() < 0.01) dir = new Vec3(0, 0, 1);
        m.startBowlingRoll(dir.normalize().scale(0.65), 36);
        player.sendSystemMessage(Component.literal("§d保龄球蛆娘发射！"));
        return 1;
    }

    private static int pupateNearest(ServerPlayer player) {
        MaggotEntity m = findNearest(player);
        if (m == null) return 0;
        m.startPseudoPupation((ServerLevel) player.level());
        return 1;
    }

    private static int squashNearest(ServerPlayer player) {
        MaggotEntity m = findNearest(player);
        if (m == null) return 0;
        m.triggerPancakeSquash((ServerLevel) player.level());
        return 1;
    }

    private static int stinkNearest(ServerPlayer player) {
        MaggotEntity m = findNearest(player);
        if (m == null) return 0;
        m.releaseStinkCloud((ServerLevel) player.level());
        return 1;
    }

    private static int bloatNearest(ServerPlayer player) {
        MaggotEntity m = findNearest(player);
        if (m == null) return 0;
        m.triggerHyperBloat((ServerLevel) player.level(), 260);
        player.sendSystemMessage(Component.literal("§d噗噜噜——蛆娘尾巴吹气球般膨胀成巨型水袋（持续 13 秒消化期）！"));
        return 1;
    }

    private static int regurgitateNearest(ServerPlayer player) {
        MaggotEntity m = findNearest(player);
        if (m == null) return 0;
        m.tryRegurgitationFeed((ServerLevel) player.level(), player, true);
        return 1;
    }

    private static int nibbleNearest(ServerPlayer player) {
        MaggotEntity m = findNearest(player);
        if (m == null) return 0;
        m.tryTasteOwner((ServerLevel) player.level(), player);
        return 1;
    }

    private static int eggNearest(ServerPlayer player) {
        MaggotEntity m = findNearest(player);
        if (m == null) return 0;
        m.tryLayMaggotEgg((ServerLevel) player.level());
        return 1;
    }

    private static int liquefyNearest(ServerPlayer player) {
        MaggotEntity m = findNearest(player);
        if (m == null) return 0;
        m.startLiquefactionCrisis((ServerLevel) player.level());
        return 1;
    }

    private static int woundNearest(ServerPlayer player) {
        MaggotEntity m = findNearest(player);
        if (m == null) return 0;
        m.triggerWoundDebridementShowcase((ServerLevel) player.level(), player);
        return 1;
    }

    private static int vigilNearest(ServerPlayer player) {
        MaggotEntity m = findNearest(player);
        if (m == null) return 0;
        if (!m.isTame()) {
            m.tame(player);
            m.setTrust(100);
        }
        m.triggerVigilReunion((ServerLevel) player.level(), player);
        return 1;
    }

    private static int broodAtPlayer(ServerPlayer player) {
        Vec3 forward = player.getLookAngle().multiply(1, 0, 1);
        if (forward.lengthSqr() < 0.01) forward = new Vec3(0, 0, 1);
        Vec3 pos = player.position().add(forward.normalize().scale(2.0));
        MaggotEcologyController.spawnCorpseBrood((ServerLevel) player.level(), pos);
        return 1;
    }

    private static int setCompoundEyePreview(ServerPlayer player, int modeParam, String feedback) {
        ServerPlayNetworking.send(player, new MaggotVisualEventPayload(
                MaggotVisualEventPayload.EVENT_HEADLESS_VISION, -1, modeParam, 0));
        player.sendSystemMessage(Component.literal(feedback));
        return 1;
    }

    private static int setNearestStomach(ServerPlayer player, int content, String label) {
        MaggotEntity m = findNearest(player);
        if (m == null) return 0;
        m.setStomachContent(content, content == MaggotEntity.STOMACH_EMPTY ? 0 : 600);
        player.sendSystemMessage(Component.literal("§d已设置半透明尾囊胃内容物为：" + label));
        return 1;
    }

    private static int feastNearest(ServerPlayer player) {
        MaggotEntity m = findNearest(player);
        if (m == null) return 0;
        boolean charged = m.triggerFeastCharge((ServerLevel) player.level(), 16.0);
        player.sendSystemMessage(Component.literal(charged
                ? "§d蛆娘军团两眼放光，朝最近的亡灵一拥而上扑过去了！"
                : "§d蛆娘进入了饥渴开饭表情（附近 16 格没有亡灵可供啃食）。"));
        return 1;
    }

    private static int spawnSwarm(ServerPlayer player, int count) {
        ServerLevel level = (ServerLevel) player.level();
        Vec3 forward = player.getLookAngle().multiply(1, 0, 1);
        if (forward.lengthSqr() < 0.01) forward = new Vec3(0, 0, 1);
        forward = forward.normalize();
        Vec3 right = new Vec3(-forward.z, 0, forward.x);

        MaggotEntity leader = null;
        for (int i = 0; i < count; i++) {
            MaggotEntity m = JREntities.MAGGOT.create(level, EntitySpawnReason.COMMAND);
            if (m == null) continue;
            if (i % 4 == 3) {
                m.configureAsArtificial();
            } else {
                m.configureAsWild();
            }
            m.tame(player);
            m.setTrust(100);
            double spread = (i - (count - 1) * 0.5) * 0.75;
            Vec3 pos = player.position().add(forward.scale(2.2)).add(right.scale(spread));
            m.setPos(pos.x, player.getY(), pos.z);
            m.setYRot(player.getYRot() + 180f);
            level.addFreshEntity(m);
            if (leader == null) leader = m;
        }
        boolean charged = leader != null && leader.triggerFeastCharge(level, 20.0);
        player.sendSystemMessage(Component.literal(charged
                ? "§d✦ 已召唤 " + count + " 只蛆娘军团！前 4 只将挂满僵尸全身开啃，其余负责保龄球围撞！"
                : "§d✦ 已召唤 " + count + " 只蛆娘军团！（放一只僵尸试试看群殴啃食吧~）"));
        return 1;
    }

    private static int setNearestMood(ServerPlayer player, int mood, String label) {
        MaggotEntity m = findNearest(player);
        if (m == null) return 0;
        m.forceMoodForShowcase(mood);
        player.sendSystemMessage(Component.literal("§d已锁定蛆娘反差表情为：" + label));
        return 1;
    }

    private static int setNearestHunger(ServerPlayer player, int val) {
        MaggotEntity m = findNearest(player);
        if (m == null) return 0;
        m.setHunger(val);
        player.sendSystemMessage(Component.literal("§d已设置蛆娘饱食度为 " + val + "（尾部膨胀倍率 " + String.format("%.2fx", m.getTailPlumpScale()) + "）"));
        return 1;
    }

    private static int setNearestTrust(ServerPlayer player, int val) {
        MaggotEntity m = findNearest(player);
        if (m == null) return 0;
        m.setTrust(val);
        player.sendSystemMessage(Component.literal("§d已设置蛆娘信任度为 " + val + "%"));
        return 1;
    }

    private static int showNearestStatus(ServerPlayer player) {
        MaggotEntity m = findNearest(player);
        if (m == null) {
            player.sendSystemMessage(Component.literal("§e附近 24 格内没有蛆娘。"));
            return 0;
        }
        player.sendSystemMessage(Component.literal(
                "§d[蛆娘状态] 形态: §f" + (m.isWild() ? "野生灰白" : "人工粉白")
                        + " §d| 驯服: §f" + m.isTame()
                        + " §d| 饱食: §f" + m.getHunger() + " (" + String.format("%.2fx", m.getTailPlumpScale()) + ")"
                        + " §d| 清洁: §f" + m.getCleanliness() + "%"
                        + " §d| 信任: §f" + m.getTrust() + "%"
                        + " §d| 飞虫: §f" + m.hasActiveFlies()
                        + " §d| 姿态: §f" + m.getPoseState().key()
                        + " §d| 表情: §f" + m.getMoodState()
                        + " §d| 尾囊: §f" + m.getStomachContent()
                        + " §d| 液化: §f" + m.getLiquefyProgress() + "%"
                        + " §d| 背包: §f" + m.getBackpackUsedSlots() + "/" + MaggotBackpackContainer.SIZE));
        return 1;
    }

    private static int openNearestBag(ServerPlayer player) {
        ServerLevel level = (ServerLevel) player.level();
        List<MaggotEntity> owned = level.getEntitiesOfClass(MaggotEntity.class, player.getBoundingBox().inflate(24.0),
                m -> m.isAlive() && m.isTame() && m.isOwnedBy(player));
        if (owned.isEmpty()) {
            player.sendSystemMessage(Component.literal("§e附近 24 格内没有已驯服的蛆娘。"));
            return 0;
        }
        MaggotEntity target = owned.stream()
                .min(Comparator
                        .comparingInt((MaggotEntity m) -> (m.isClinging() && m.getClingHostId() == player.getId()) ? 0 : 1)
                        .thenComparingDouble(m -> m.distanceToSqr(player)))
                .orElse(null);
        if (target == null || !target.openBackpack(player)) {
            player.sendSystemMessage(Component.literal("§e无法打开蛆娘的小背包。"));
            return 0;
        }
        return 1;
    }

    private static int showcaseCook(ServerPlayer player, boolean wild, boolean onsen, boolean campfireOnly) {
        ServerLevel level = (ServerLevel) player.level();
        Vec3 forward = player.getLookAngle().multiply(1, 0, 1);
        if (forward.lengthSqr() < 0.01) forward = new Vec3(0, 0, 1);
        Vec3 target = player.position().add(forward.normalize().scale(2.2));
        BlockPos basePos = BlockPos.containing(target.x, player.getY(), target.z);
        BlockPos potPos = campfireOnly ? basePos : basePos.above();

        level.setBlockAndUpdate(basePos, Blocks.CAMPFIRE.defaultBlockState());
        if (!campfireOnly) {
            level.setBlockAndUpdate(potPos, JRBlocks.MAGGOT_COOKING_POT.defaultBlockState());
            if (level.getBlockEntity(potPos) instanceof MaggotCookingPotBlockEntity pot) {
                if (onsen) {
                    pot.addSeasoning("milk");
                    pot.addSeasoning("honey");
                }
                pot.syncVisualState();
            }
        }

        MaggotEntity maggot = JREntities.MAGGOT.create(level, EntitySpawnReason.COMMAND);
        if (maggot == null) return 0;
        if (wild) {
            maggot.configureAsWild();
        } else {
            maggot.configureAsArtificial();
            maggot.tame(player);
            maggot.setTrust(100);
        }
        maggot.setPos(potPos.getX() + 0.5, potPos.getY() + 0.5, potPos.getZ() + 0.5);
        level.addFreshEntity(maggot);
        MaggotCookingController.tryStartCooking(level, maggot, potPos, player);
        return 1;
    }

    private static int showcaseCookGacha(ServerPlayer player, MaggotCulinaryGacha.Rarity rarity) {
        ServerLevel level = (ServerLevel) player.level();
        MaggotEntity dummy = JREntities.MAGGOT.create(level, EntitySpawnReason.COMMAND);
        if (dummy == null) return 0;
        if (rarity == MaggotCulinaryGacha.Rarity.CURSED) {
            dummy.configureAsWild();
            dummy.getCookingSeasonings().add("rot");
        } else {
            dummy.configureAsArtificial();
            dummy.setFlavorType(MaggotEntity.FLAVOR_HONEY);
            dummy.getCookingSeasonings().add("gold");
        }
        dummy.setCookingChefUuid(player.getUUID());
        ItemStack dish = MaggotDishItem.createDish(JRItems.Companion.getMAGGOT_SIMMER_SOUP(), dummy, MaggotDishItem.METHOD_SIMMER, rarity);
        MaggotCulinaryGacha.playOpenPotReveal(level, player.blockPosition(), rarity, dish, player);
        if (!player.getInventory().add(dish)) {
            player.drop(dish, false);
        }
        return 1;
    }

    private static MaggotEntity findNearest(ServerPlayer player) {
        ServerLevel level = (ServerLevel) player.level();
        return level.getEntitiesOfClass(MaggotEntity.class, player.getBoundingBox().inflate(24.0), m -> !m.isDancing())
                .stream()
                .min(Comparator.comparingDouble(m -> m.distanceToSqr(player)))
                .orElse(null);
    }
}
