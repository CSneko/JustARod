package org.cneko.justarod.test;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.feline.Cat;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.cneko.justarod.block.JRBlocks;
import org.cneko.justarod.entity.JREntities;
import org.cneko.justarod.item.JRItems;
import org.cneko.justarod.roach.ChestRoachController;
import org.cneko.justarod.roach.CockroachEmote;
import org.cneko.justarod.roach.CockroachEntity;
import org.cneko.justarod.roach.CockroachExpression;
import org.cneko.justarod.roach.CockroachPoseState;
import org.cneko.justarod.roach.RoachDialogue;
import org.cneko.justarod.roach.RoachFamilyController;
import org.cneko.justarod.roach.RoachGlueTrapBlock;
import org.cneko.justarod.roach.ThrownSlipperEntity;

import java.util.List;

/**
 * 蟑螂娘（曲奇 × 绯缎）箱缝露触角与开箱多结局演出 GameTest 回归测试。
 */
public class CockroachGameTests {

    private static ServerPlayer survivalPlayer(GameTestHelper h, double x, double z) {
        ServerPlayer p = MockPlayers.serverPlayerInLevel(h);
        for (int dx = 0; dx <= 8; dx++) {
            for (int dz = 0; dz <= 8; dz++) {
                h.getLevel().setBlockAndUpdate(h.absolutePos(new BlockPos(dx, 1, dz)), Blocks.STONE.defaultBlockState());
            }
        }
        Vec3 pos = h.absoluteVec(new Vec3(x, 2, z));
        p.teleportTo(pos.x, pos.y, pos.z);
        p.setGameMode(GameType.SURVIVAL);
        p.setShiftKeyDown(false);
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        p.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        return p;
    }

    private static boolean playerWantsToStopRiding(ServerPlayer player) {
        try {
            var m = net.minecraft.world.entity.player.Player.class.getDeclaredMethod("wantsToStopRiding");
            m.setAccessible(true);
            return (boolean) m.invoke(player);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("Failed to invoke Player#wantsToStopRiding", e);
        }
    }

    private static BlockHitResult hitChest(BlockPos chestPos) {
        return new BlockHitResult(Vec3.atCenterOf(chestPos), Direction.SOUTH, chestPos, false);
    }

    @GameTest(maxTicks = 40)
    public void variantsAndAnimationsResolveProperly(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 4.5, 4.5);
        BlockPos chestPos = h.absolutePos(new BlockPos(4, 2, 2));
        h.getLevel().setBlockAndUpdate(chestPos, Blocks.CHEST.defaultBlockState()
                .setValue(ChestBlock.FACING, Direction.SOUTH)
                .setValue(ChestBlock.TYPE, ChestType.SINGLE));

        CockroachEntity cookie = JREntities.COCKROACH.create(h.getLevel(), EntitySpawnReason.COMMAND);
        CockroachEntity ribbon = JREntities.COCKROACH.create(h.getLevel(), EntitySpawnReason.COMMAND);
        h.assertTrue(cookie != null && ribbon != null, "Both cockroach entities instantiate cleanly");

        cookie.configureAsCookie();
        ribbon.configureAsRibbon();
        h.assertTrue(ribbon.getVisualScale() >= 1.49f && ribbon.getVisualHeight() > 2.2f && ribbon.getBbHeight() <= 1.96f,
                "Ribbon defaults to taller 1.50x visual scale with doorway-safe hitbox");
        h.assertTrue(Math.abs(cookie.getVisualScale() - 1.0f) < 0.01f,
                "Cookie keeps 1.0x default visual scale");
        cookie.setPos(player.getX() - 1.0, player.getY(), player.getZ());
        ribbon.setPos(player.getX() + 1.0, player.getY(), player.getZ());
        h.getLevel().addFreshEntity(cookie);
        h.getLevel().addFreshEntity(ribbon);

        h.assertTrue(cookie.isCookie() && ribbon.isRibbon(), "Variant flags set accurately");
        h.assertTrue(ribbon.getMaxHealth() > cookie.getMaxHealth(), "Ribbon has higher max health than Cookie");
        h.assertTrue(ribbon.getVisualHeight() > cookie.getVisualHeight(), "Ribbon is taller than Cookie");
        h.assertTrue("animation.roach_cookie.idle".equals(cookie.resolveActiveAnimationName(false)), "Cookie idle anim");
        h.assertTrue("animation.roach_cookie.walk".equals(cookie.resolveActiveAnimationName(true)), "Cookie walk anim");
        h.assertTrue("animation.roach_ribbon.idle".equals(ribbon.resolveActiveAnimationName(false)), "Ribbon idle anim");

        cookie.enterChest(chestPos, Direction.SOUTH);
        h.assertTrue(cookie.isInChest() && !cookie.isPickable(), "Roach in chest is unpickable so chest receives clicks");
        h.assertTrue(cookie.getPoseState() == CockroachPoseState.IN_CHEST, "In-chest pose set");
        h.succeed();
    }

    @GameTest(maxTicks = 40)
    public void chestWildCookiePopOutAndSecondClickOpens(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 4.5, 4.5);
        BlockPos chestPos = h.absolutePos(new BlockPos(4, 2, 2));
        h.getLevel().setBlockAndUpdate(chestPos, Blocks.CHEST.defaultBlockState()
                .setValue(ChestBlock.FACING, Direction.SOUTH)
                .setValue(ChestBlock.TYPE, ChestType.SINGLE));

        CockroachEntity cookie = ChestRoachController.hideInChest(h.getLevel(), chestPos, CockroachEntity.VARIANT_COOKIE, false, null);
        h.assertTrue(cookie != null && cookie.isInChest(), "Cookie placed inside chest");

        InteractionResult first = ChestRoachController.onUseBlock(player, h.getLevel(), InteractionHand.MAIN_HAND, hitChest(chestPos));
        h.assertTrue(first == InteractionResult.SUCCESS, "First click intercepted for pop-out演出");
        h.assertTrue(!cookie.isInChest(), "Cookie popped out of chest on first click");
        h.assertTrue(cookie.isFleeing(), "Wild cookie starts fleeing after discovery");

        InteractionResult second = ChestRoachController.onUseBlock(player, h.getLevel(), InteractionHand.MAIN_HAND, hitChest(chestPos));
        h.assertTrue(second == InteractionResult.PASS, "Second click passes through to open chest GUI");
        h.succeed();
    }

    @GameTest(maxTicks = 40)
    public void doubleChestDuoBuyOneGetOnePopOut(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 4.5, 5.5);
        BlockPos leftPos = h.absolutePos(new BlockPos(4, 2, 2));
        BlockPos rightPos = h.absolutePos(new BlockPos(3, 2, 2));
        h.getLevel().setBlockAndUpdate(leftPos, Blocks.CHEST.defaultBlockState()
                .setValue(ChestBlock.FACING, Direction.SOUTH)
                .setValue(ChestBlock.TYPE, ChestType.LEFT));
        h.getLevel().setBlockAndUpdate(rightPos, Blocks.CHEST.defaultBlockState()
                .setValue(ChestBlock.FACING, Direction.SOUTH)
                .setValue(ChestBlock.TYPE, ChestType.RIGHT));

        CockroachEntity cookie = ChestRoachController.hideInChest(h.getLevel(), leftPos, CockroachEntity.VARIANT_COOKIE, false, null);
        CockroachEntity ribbon = ChestRoachController.hideInChest(h.getLevel(), rightPos, CockroachEntity.VARIANT_RIBBON, false, null);
        h.assertTrue(cookie != null && ribbon != null, "Both Cookie and Ribbon tucked inside double chest");
        h.assertTrue(ChestRoachController.findRoachesInChest(h.getLevel(), leftPos).size() == 2,
                "Querying either half finds both sisters");

        InteractionResult res = ChestRoachController.onUseBlock(player, h.getLevel(), InteractionHand.MAIN_HAND, hitChest(leftPos));
        h.assertTrue(res == InteractionResult.SUCCESS, "Double chest click intercepted for duo burst");
        h.assertTrue(!cookie.isInChest() && !ribbon.isInChest(), "Both sisters popped out together");
        h.assertTrue((ribbon.getPoseState() == CockroachPoseState.FLYING || ribbon.getPoseState() == CockroachPoseState.FLUTTER_GLIDE)
                        && (ribbon.isFlying() || ribbon.isFlutting()),
                "Ribbon enters airborne flutter/flight jumpscare");
        h.assertTrue("animation.roach_ribbon.fly".equals(ribbon.resolveActiveAnimationName(false)),
                "Ribbon plays fly animation during airborne jumpscare");
        h.assertTrue(ribbon.getDeltaMovement().horizontalDistanceSqr() > 0.01,
                "Ribbon lunges outward toward opener");
        h.succeed();
    }

    @GameTest(maxTicks = 40)
    public void chestTorchFlashbangAndCrouchFeedTamingAndTamedOpen(GameTestHelper h) {
        // 1. 强光火把惊吓翻肚皮装死
        ServerPlayer torchPlayer = survivalPlayer(h, 4.5, 4.5);
        BlockPos torchChest = h.absolutePos(new BlockPos(4, 2, 2));
        h.getLevel().setBlockAndUpdate(torchChest, Blocks.CHEST.defaultBlockState()
                .setValue(ChestBlock.FACING, Direction.SOUTH)
                .setValue(ChestBlock.TYPE, ChestType.SINGLE));
        CockroachEntity stunned = ChestRoachController.hideInChest(h.getLevel(), torchChest, CockroachEntity.VARIANT_COOKIE, false, null);
        torchPlayer.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.TORCH));
        InteractionResult torchRes = ChestRoachController.onUseBlock(torchPlayer, h.getLevel(), InteractionHand.MAIN_HAND, hitChest(torchChest));
        h.assertTrue(torchRes == InteractionResult.SUCCESS, "Torch open intercepted");
        h.assertTrue(stunned != null && !stunned.isInChest() && stunned.isStunnedOrDead(),
                "Torch flashbang pops roach into play-dead state");

        // 2. 蹲姿喂曲奇探头加信任，喂满驯服
        ServerPlayer feedPlayer = survivalPlayer(h, 4.5, 6.5);
        BlockPos feedChest = h.absolutePos(new BlockPos(2, 2, 2));
        h.getLevel().setBlockAndUpdate(feedChest, Blocks.CHEST.defaultBlockState()
                .setValue(ChestBlock.FACING, Direction.SOUTH)
                .setValue(ChestBlock.TYPE, ChestType.SINGLE));
        CockroachEntity shy = ChestRoachController.hideInChest(h.getLevel(), feedChest, CockroachEntity.VARIANT_COOKIE, false, null);
        h.assertTrue(shy != null, "Shy cookie placed in chest");
        feedPlayer.setShiftKeyDown(true);
        feedPlayer.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.COOKIE, 5));

        InteractionResult feed1 = ChestRoachController.onUseBlock(feedPlayer, h.getLevel(), InteractionHand.MAIN_HAND, hitChest(feedChest));
        h.assertTrue(feed1 == InteractionResult.SUCCESS, "First crouch-feed intercepted");
        h.assertTrue(shy.isInChest() && shy.isChestPeeking() && shy.getTrust() > 20,
                "Shy cookie stays inside and peeks out while gaining trust");

        ChestRoachController.onUseBlock(feedPlayer, h.getLevel(), InteractionHand.MAIN_HAND, hitChest(feedChest));
        ChestRoachController.onUseBlock(feedPlayer, h.getLevel(), InteractionHand.MAIN_HAND, hitChest(feedChest));
        h.assertTrue(shy.isTame() && !shy.isInChest(), "Cookie tames and hops out after reaching 100 trust");

        // 3. 已驯服曲奇藏箱 → 右键放行打开 GUI 且跳上箱盖
        shy.enterChest(feedChest, Direction.SOUTH);
        feedPlayer.setShiftKeyDown(false);
        feedPlayer.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        InteractionResult tamedRes = ChestRoachController.onUseBlock(feedPlayer, h.getLevel(), InteractionHand.MAIN_HAND, hitChest(feedChest));
        h.assertTrue(tamedRes == InteractionResult.PASS, "Tamed roach allows chest GUI to open");
        h.assertTrue(!shy.isInChest() && shy.getY() >= feedChest.getY() + 0.9,
                "Tamed roach hops onto chest lid");
        h.succeed();
    }

    @GameTest(maxTicks = 40)
    public void breakingInfestedChestEjectsRoachSafely(GameTestHelper h) {
        survivalPlayer(h, 4.5, 4.5);
        BlockPos chestPos = h.absolutePos(new BlockPos(4, 2, 2));
        h.getLevel().setBlockAndUpdate(chestPos, Blocks.CHEST.defaultBlockState()
                .setValue(ChestBlock.FACING, Direction.SOUTH)
                .setValue(ChestBlock.TYPE, ChestType.SINGLE));

        CockroachEntity roach = ChestRoachController.hideInChest(h.getLevel(), chestPos, CockroachEntity.VARIANT_RIBBON, false, null);
        h.assertTrue(roach != null && roach.isInChest(), "Ribbon placed in chest");
        h.getLevel().setBlockAndUpdate(chestPos, Blocks.AIR.defaultBlockState());

        h.runAfterDelay(4, () -> {
            h.assertTrue(roach.isAlive() && !roach.isInChest(), "Breaking chest safely ejects roach");
            h.succeed();
        });
    }

    @GameTest(maxTicks = 60)
    public void ribbonFlightAndCookieCannotFly(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 4.5, 4.5);
        CockroachEntity cookie = JREntities.COCKROACH.create(h.getLevel(), EntitySpawnReason.COMMAND);
        CockroachEntity ribbon = JREntities.COCKROACH.create(h.getLevel(), EntitySpawnReason.COMMAND);
        h.assertTrue(cookie != null && ribbon != null, "Cockroaches created");
        cookie.configureAsCookie();
        ribbon.configureAsRibbon();
        h.assertTrue(ribbon.getVisualScale() >= 1.49f && ribbon.getVisualHeight() > 2.2f && ribbon.getBbHeight() <= 1.96f,
                "Ribbon defaults to taller 1.50x visual scale with doorway-safe hitbox");
        h.assertTrue(Math.abs(cookie.getVisualScale() - 1.0f) < 0.01f,
                "Cookie keeps 1.0x default visual scale");
        cookie.setPos(player.getX() - 1.5, player.getY(), player.getZ());
        ribbon.setPos(player.getX() + 1.5, player.getY(), player.getZ());
        h.getLevel().addFreshEntity(cookie);
        h.getLevel().addFreshEntity(ribbon);

        h.assertTrue(!cookie.startFlying(player.position().add(0, 3, 0), 40) && !cookie.isFlying(),
                "Cookie cannot enter true flight");
        h.assertTrue(ribbon.startFlying(player.position().add(0, 3.0, 0), 30) && ribbon.isFlying() && ribbon.isNoGravity(),
                "Ribbon enters true flight with no gravity");
        h.assertTrue("animation.roach_ribbon.fly".equals(ribbon.resolveActiveAnimationName(false)),
                "Ribbon plays fly while flying");

        h.runAfterDelay(10, () -> {
            h.assertTrue(ribbon.isFlying() && ribbon.getY() > player.getY() + 0.5,
                    "Ribbon actively ascends into the air");
            ribbon.stopFlying();
            h.assertTrue(!ribbon.isFlying() && !ribbon.isNoGravity(),
                    "Ribbon lands cleanly when stopFlying is called");
            h.succeed();
        });
    }

    @GameTest(maxTicks = 40)
    public void slipperSlapsSquashWithoutKillingAndChestLockPress(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 4.5, 4.5);
        CockroachEntity cookie = JREntities.COCKROACH.create(h.getLevel(), EntitySpawnReason.COMMAND);
        CockroachEntity ribbon = JREntities.COCKROACH.create(h.getLevel(), EntitySpawnReason.COMMAND);
        h.assertTrue(cookie != null && ribbon != null, "Cockroaches created");
        cookie.configureAsCookie();
        ribbon.configureAsRibbon();
        h.assertTrue(ribbon.getVisualScale() >= 1.49f && ribbon.getVisualHeight() > 2.2f && ribbon.getBbHeight() <= 1.96f,
                "Ribbon defaults to taller 1.50x visual scale with doorway-safe hitbox");
        h.assertTrue(Math.abs(cookie.getVisualScale() - 1.0f) < 0.01f,
                "Cookie keeps 1.0x default visual scale");
        cookie.setPos(player.getX() + 1.0, player.getY(), player.getZ());
        ribbon.setPos(player.getX() + 4.0, player.getY(), player.getZ());
        cookie.setHealth(2.0f);
        h.getLevel().addFreshEntity(cookie);
        h.getLevel().addFreshEntity(ribbon);

        ItemStack slipper = new ItemStack(JRItems.Companion.getBLUE_WHITE_SLIPPER());
        player.setItemInHand(InteractionHand.MAIN_HAND, slipper);
        slipper.getItem().hurtEnemy(slipper, cookie, player);
        h.assertTrue(cookie.isAlive() && cookie.getHealth() >= 1.0f && cookie.isSquashed(),
                "Slipper squashes cookie flat without killing her");
        h.assertTrue(ribbon.isFlying(), "Nearby Ribbon takes off to defend Cookie");
        List<ItemEntity> chitin = h.getLevel().getEntitiesOfClass(ItemEntity.class,
                cookie.getBoundingBox().inflate(2.0), e -> e.getItem().is(JRItems.Companion.getAMBER_CHITIN_PLATE()));
        h.assertTrue(!chitin.isEmpty(), "Slapping shakes loose an Amber Chitin Plate");

        // 拿拖鞋点露触角的箱子：首次死按盖子，二次才炸毛飞出
        BlockPos chestPos = h.absolutePos(new BlockPos(4, 2, 2));
        h.getLevel().setBlockAndUpdate(chestPos, Blocks.CHEST.defaultBlockState()
                .setValue(ChestBlock.FACING, Direction.SOUTH)
                .setValue(ChestBlock.TYPE, ChestType.SINGLE));
        CockroachEntity hidden = ChestRoachController.hideInChest(h.getLevel(), chestPos, CockroachEntity.VARIANT_RIBBON, false, null);
        h.assertTrue(hidden != null && hidden.isInChest(), "Hidden ribbon placed");

        InteractionResult lock1 = ChestRoachController.onUseBlock(player, h.getLevel(), InteractionHand.MAIN_HAND, hitChest(chestPos));
        h.assertTrue(lock1 == InteractionResult.SUCCESS && hidden.isInChest(),
                "First slipper click is slammed shut from inside the chest");

        InteractionResult lock2 = ChestRoachController.onUseBlock(player, h.getLevel(), InteractionHand.MAIN_HAND, hitChest(chestPos));
        h.assertTrue(lock2 == InteractionResult.SUCCESS && !hidden.isInChest() && hidden.isFlying(),
                "Second slipper click forces Ribbon to burst out flying");
        h.succeed();
    }

    @GameTest(maxTicks = 40)
    public void thrownSlipperSquashesAndDropsRecoverableSlipper(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 4.5, 4.5);
        CockroachEntity cookie = JREntities.COCKROACH.create(h.getLevel(), EntitySpawnReason.COMMAND);
        h.assertTrue(cookie != null, "Cookie created");
        cookie.configureAsCookie();
        cookie.setPos(player.getX() + 2.0, player.getY(), player.getZ());
        h.getLevel().addFreshEntity(cookie);

        ItemStack stack = new ItemStack(JRItems.Companion.getBLUE_WHITE_SLIPPER());
        ThrownSlipperEntity proj = new ThrownSlipperEntity(h.getLevel(), player, stack);
        proj.setPos(cookie.getX(), cookie.getY() + 0.5, cookie.getZ());
        h.getLevel().addFreshEntity(proj);
        proj.onHitEntity(new EntityHitResult(cookie));

        h.assertTrue(cookie.isSquashed() && cookie.isAlive(), "Thrown slipper squashes cockroach");
        List<ItemEntity> dropped = h.getLevel().getEntitiesOfClass(ItemEntity.class,
                cookie.getBoundingBox().inflate(2.0), e -> e.getItem().is(JRItems.Companion.getBLUE_WHITE_SLIPPER()));
        h.assertTrue(!dropped.isEmpty(), "Thrown slipper drops back onto the ground for pickup");
        h.succeed();
    }

    @GameTest(maxTicks = 40)
    public void insecticideSprayEvolvesResistanceToImmunity(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 4.5, 4.5);
        CockroachEntity ribbon = JREntities.COCKROACH.create(h.getLevel(), EntitySpawnReason.COMMAND);
        h.assertTrue(ribbon != null, "Ribbon created");
        ribbon.configureAsRibbon();
        ribbon.setPos(player.getX(), player.getY(), player.getZ() + 2.0);
        h.getLevel().addFreshEntity(ribbon);

        h.assertTrue(ribbon.getPesticideResistance() == 0, "Starts with resistance 0");
        ribbon.onSprayedByInsecticide(player);
        h.assertTrue(ribbon.getPesticideResistance() == 1 && ribbon.isStunnedOrDead(), "First spray stuns and evolves to Lv.1");

        ribbon.onSprayedByInsecticide(player);
        h.assertTrue(ribbon.getPesticideResistance() == 2, "Second spray evolves to Lv.2");

        ribbon.onSprayedByInsecticide(player);
        h.assertTrue(ribbon.getPesticideResistance() == 3, "Third spray evolves to Lv.3 max");

        ribbon.setHealth(20.0f);
        ribbon.onSprayedByInsecticide(player);
        h.assertTrue(ribbon.getHealth() > 20.0f && ribbon.isFlying(),
                "At Lv.3 max resistance, spray heals Ribbon and lets her soar proudly");
        h.succeed();
    }

    @GameTest(maxTicks = 160)
    public void glueTrapCapturesCookieAndRibbonFliesToRescue(GameTestHelper h) {
        survivalPlayer(h, 4.5, 4.5);
        BlockPos trapPos = h.absolutePos(new BlockPos(2, 2, 2));
        h.getLevel().setBlockAndUpdate(trapPos, JRBlocks.ROACH_GLUE_TRAP.defaultBlockState()
                .setValue(RoachGlueTrapBlock.BAITED, true));

        CockroachEntity cookie = JREntities.COCKROACH.create(h.getLevel(), EntitySpawnReason.COMMAND);
        CockroachEntity ribbon = JREntities.COCKROACH.create(h.getLevel(), EntitySpawnReason.COMMAND);
        h.assertTrue(cookie != null && ribbon != null, "Sisters created");
        cookie.configureAsCookie();
        ribbon.configureAsRibbon();
        h.assertTrue(ribbon.getVisualScale() >= 1.49f && ribbon.getVisualHeight() > 2.2f && ribbon.getBbHeight() <= 1.96f,
                "Ribbon defaults to taller 1.50x visual scale with doorway-safe hitbox");
        h.assertTrue(Math.abs(cookie.getVisualScale() - 1.0f) < 0.01f,
                "Cookie keeps 1.0x default visual scale");
        cookie.setPos(trapPos.getX() + 0.5, trapPos.getY() + 0.1, trapPos.getZ() + 0.5);
        ribbon.setPos(trapPos.getX() + 5.0, trapPos.getY(), trapPos.getZ() + 0.5);
        h.getLevel().addFreshEntity(cookie);
        h.getLevel().addFreshEntity(ribbon);

        cookie.trapOnGlueBoard(trapPos);
        h.assertTrue(cookie.isTrapped() && trapPos.equals(cookie.getTrappedPos()), "Cookie stuck on baited glue trap");

        h.runAfterDelay(120, () -> {
            h.assertTrue(!cookie.isTrapped() && !h.getLevel().getBlockState(trapPos).is(JRBlocks.ROACH_GLUE_TRAP),
                    "Ribbon flies over and tears the glue trap to rescue Cookie");
            h.succeed();
        });
    }

    @GameTest(maxTicks = 40)
    public void rescuingTrappedCookieSoftensNearbyRibbon(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 4.5, 4.5);
        BlockPos trapPos = h.absolutePos(new BlockPos(4, 2, 3));
        h.getLevel().setBlockAndUpdate(trapPos, JRBlocks.ROACH_GLUE_TRAP.defaultBlockState()
                .setValue(RoachGlueTrapBlock.BAITED, true));

        CockroachEntity cookie = JREntities.COCKROACH.create(h.getLevel(), EntitySpawnReason.COMMAND);
        CockroachEntity ribbon = JREntities.COCKROACH.create(h.getLevel(), EntitySpawnReason.COMMAND);
        h.assertTrue(cookie != null && ribbon != null, "Sisters created");
        cookie.configureAsCookie();
        ribbon.configureAsRibbon();
        h.assertTrue(ribbon.getVisualScale() >= 1.49f && ribbon.getVisualHeight() > 2.2f && ribbon.getBbHeight() <= 1.96f,
                "Ribbon defaults to taller 1.50x visual scale with doorway-safe hitbox");
        h.assertTrue(Math.abs(cookie.getVisualScale() - 1.0f) < 0.01f,
                "Cookie keeps 1.0x default visual scale");
        cookie.setPos(trapPos.getX() + 0.5, trapPos.getY() + 0.1, trapPos.getZ() + 0.5);
        ribbon.setPos(trapPos.getX() + 3.0, trapPos.getY(), trapPos.getZ() + 0.5);
        h.getLevel().addFreshEntity(cookie);
        h.getLevel().addFreshEntity(ribbon);

        cookie.trapOnGlueBoard(trapPos);
        int oldRibbonTrust = ribbon.getTrust();
        int oldRibbonAffection = ribbon.getAffection();

        player.setShiftKeyDown(true);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        cookie.mobInteract(player, InteractionHand.MAIN_HAND);

        h.assertTrue(!cookie.isTrapped() && cookie.getTrust() > 20, "Cookie gently rescued from glue trap");
        h.assertTrue(ribbon.getTrust() > oldRibbonTrust && ribbon.getAffection() > oldRibbonAffection,
                "Rescuing Cookie softens nearby wild Ribbon's trust and affection");
        h.succeed();
    }

    @GameTest(maxTicks = 40)
    public void familyCareLeavesNamedFoodInHomeChest(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 4.5, 4.5);
        BlockPos home = h.absolutePos(new BlockPos(4, 2, 4));
        BlockPos chestPos = h.absolutePos(new BlockPos(4, 2, 2));
        BlockPos furnacePos = h.absolutePos(new BlockPos(6, 2, 2));
        h.getLevel().setBlockAndUpdate(chestPos, Blocks.CHEST.defaultBlockState());
        h.getLevel().setBlockAndUpdate(furnacePos, Blocks.FURNACE.defaultBlockState());

        FurnaceBlockEntity furnace = (FurnaceBlockEntity) h.getLevel().getBlockEntity(furnacePos);
        h.assertTrue(furnace != null, "Furnace exists");
        furnace.setItem(0, new ItemStack(Items.POTATO, 3));
        furnace.setItem(1, ItemStack.EMPTY);

        CockroachEntity cookie = JREntities.COCKROACH.create(h.getLevel(), EntitySpawnReason.COMMAND);
        CockroachEntity ribbon = JREntities.COCKROACH.create(h.getLevel(), EntitySpawnReason.COMMAND);
        h.assertTrue(cookie != null && ribbon != null, "Sisters created");
        cookie.configureAsCookie();
        ribbon.configureAsRibbon();
        h.assertTrue(ribbon.getVisualScale() >= 1.49f && ribbon.getVisualHeight() > 2.2f && ribbon.getBbHeight() <= 1.96f,
                "Ribbon defaults to taller 1.50x visual scale with doorway-safe hitbox");
        h.assertTrue(Math.abs(cookie.getVisualScale() - 1.0f) < 0.01f,
                "Cookie keeps 1.0x default visual scale");
        cookie.tame(player);
        ribbon.tame(player);
        cookie.setHomePos(home);
        ribbon.setHomePos(home);
        cookie.setPos(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);
        ribbon.setPos(home.getX() + 1.5, home.getY(), home.getZ() + 0.5);
        h.getLevel().addFreshEntity(cookie);
        h.getLevel().addFreshEntity(ribbon);

        h.assertTrue(RoachFamilyController.tryLeaveFamilyCare(h.getLevel(), cookie), "Cookie leaves snack in chest");
        h.assertTrue(RoachFamilyController.tryLeaveFamilyCare(h.getLevel(), ribbon), "Ribbon fuels empty furnace");
        h.assertTrue(furnace.getItem(1).is(Items.COAL), "Furnace fuel slot now has coal from Ribbon");

        ChestBlockEntity chest = (ChestBlockEntity) h.getLevel().getBlockEntity(chestPos);
        h.assertTrue(chest != null && chest.getItem(0).is(Items.COOKIE)
                && chest.getItem(0).has(DataComponents.CUSTOM_NAME),
                "Chest contains Cookie's custom-named gift cookie");
        h.succeed();
    }

    @GameTest(maxTicks = 40)
    public void homecomingGreetsPlayerAndCaresWhenInjured(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 4.5, 4.5);
        player.setHealth(8.0f); // 残血状态

        CockroachEntity cookie = JREntities.COCKROACH.create(h.getLevel(), EntitySpawnReason.COMMAND);
        CockroachEntity ribbon = JREntities.COCKROACH.create(h.getLevel(), EntitySpawnReason.COMMAND);
        h.assertTrue(cookie != null && ribbon != null, "Sisters created");
        cookie.configureAsCookie();
        ribbon.configureAsRibbon();
        h.assertTrue(ribbon.getVisualScale() >= 1.49f && ribbon.getVisualHeight() > 2.2f && ribbon.getBbHeight() <= 1.96f,
                "Ribbon defaults to taller 1.50x visual scale with doorway-safe hitbox");
        h.assertTrue(Math.abs(cookie.getVisualScale() - 1.0f) < 0.01f,
                "Cookie keeps 1.0x default visual scale");
        cookie.tame(player);
        ribbon.tame(player);
        cookie.setHomePos(player.blockPosition());
        ribbon.setHomePos(player.blockPosition());
        cookie.setPos(player.getX() - 2.0, player.getY(), player.getZ());
        ribbon.setPos(player.getX() + 2.0, player.getY(), player.getZ());
        h.getLevel().addFreshEntity(cookie);
        h.getLevel().addFreshEntity(ribbon);

        int greeted = RoachFamilyController.triggerHomecoming(player);
        h.assertTrue(greeted == 2, "Both sisters greet the returning player");
        h.assertTrue(cookie.getAffection() >= 10 && ribbon.getAffection() >= 10, "Affection increases on homecoming");
        h.assertTrue(player.hasEffect(MobEffects.REGENERATION), "Ribbon applies regeneration when player is hurt");
        List<ItemEntity> cookies = h.getLevel().getEntitiesOfClass(ItemEntity.class,
                player.getBoundingBox().inflate(3.0), e -> e.getItem().is(Items.COOKIE));
        h.assertTrue(!cookies.isEmpty(), "Cookie drops a comforting cookie when player is injured");
        h.succeed();
    }

    @GameTest(maxTicks = 40)
    public void sleepingTogetherTriggersCuddleBedBickerAndMorningCookie(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 4.5, 4.5);
        BlockPos bedPos = h.absolutePos(new BlockPos(4, 2, 4));

        CockroachEntity cookie = JREntities.COCKROACH.create(h.getLevel(), EntitySpawnReason.COMMAND);
        CockroachEntity ribbon = JREntities.COCKROACH.create(h.getLevel(), EntitySpawnReason.COMMAND);
        h.assertTrue(cookie != null && ribbon != null, "Sisters created");
        cookie.configureAsCookie();
        ribbon.configureAsRibbon();
        h.assertTrue(ribbon.getVisualScale() >= 1.49f && ribbon.getVisualHeight() > 2.2f && ribbon.getBbHeight() <= 1.96f,
                "Ribbon defaults to taller 1.50x visual scale with doorway-safe hitbox");
        h.assertTrue(Math.abs(cookie.getVisualScale() - 1.0f) < 0.01f,
                "Cookie keeps 1.0x default visual scale");
        cookie.tame(player);
        ribbon.tame(player);
        cookie.setPos(bedPos.getX() - 1.5, bedPos.getY(), bedPos.getZ() + 0.5);
        ribbon.setPos(bedPos.getX() + 1.5, bedPos.getY(), bedPos.getZ() + 0.5);
        h.getLevel().addFreshEntity(cookie);
        h.getLevel().addFreshEntity(ribbon);

        int cuddlers = RoachFamilyController.handlePlayerStartSleeping(player, bedPos);
        h.assertTrue(cuddlers == 2, "Both sisters climb onto bed sides");
        h.assertTrue(cookie.isCuddlingBed() && ribbon.isCuddlingBed(), "Both enter CUDDLE_BED pose");
        h.assertTrue(cookie.getBickerTicks() > 0 && ribbon.getBickerTicks() > 0, "Sisters bicker over sleeping spots");
        h.assertTrue(cookie.getAffection() >= 15 && ribbon.getAffection() >= 15, "Bedtime increases affection");

        boolean gifted = RoachFamilyController.handlePlayerStopSleeping(player, bedPos);
        h.assertTrue(gifted, "Morning wake-up triggers family gift");
        h.assertTrue(!cookie.isCuddlingBed() && !ribbon.isCuddlingBed(), "Both exit CUDDLE_BED upon waking");
        h.assertTrue(player.getInventory().countItem(Items.COOKIE) >= 1, "Player receives warm morning cookie");
        h.assertTrue(player.hasEffect(MobEffects.REGENERATION), "Player wakes up with Regeneration comfort buff");
        h.succeed();
    }

    @GameTest(maxTicks = 40)
    public void familyStageSlipperDoesNotAlarmOrHarmFamily(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 4.5, 4.5);
        CockroachEntity cookie = JREntities.COCKROACH.create(h.getLevel(), EntitySpawnReason.COMMAND);
        CockroachEntity ribbon = JREntities.COCKROACH.create(h.getLevel(), EntitySpawnReason.COMMAND);
        h.assertTrue(cookie != null && ribbon != null, "Sisters created");
        cookie.configureAsCookie();
        ribbon.configureAsRibbon();
        h.assertTrue(ribbon.getVisualScale() >= 1.49f && ribbon.getVisualHeight() > 2.2f && ribbon.getBbHeight() <= 1.96f,
                "Ribbon defaults to taller 1.50x visual scale with doorway-safe hitbox");
        h.assertTrue(Math.abs(cookie.getVisualScale() - 1.0f) < 0.01f,
                "Cookie keeps 1.0x default visual scale");
        cookie.tame(player);
        ribbon.tame(player);
        cookie.setAffection(120);
        ribbon.setAffection(120);
        cookie.setHealth(cookie.getMaxHealth());
        cookie.setPos(player.getX() + 1.0, player.getY(), player.getZ());
        ribbon.setPos(player.getX() + 3.0, player.getY(), player.getZ());
        h.getLevel().addFreshEntity(cookie);
        h.getLevel().addFreshEntity(ribbon);

        h.assertTrue(cookie.isFamily() && ribbon.isFamily(), "Both sisters reached BOND_FAMILY stage");
        float initialHp = cookie.getHealth();
        ItemStack slipper = new ItemStack(JRItems.Companion.getBLUE_WHITE_SLIPPER());
        player.setItemInHand(InteractionHand.MAIN_HAND, slipper);
        slipper.getItem().hurtEnemy(slipper, cookie, player);
        h.assertTrue(cookie.getHealth() == initialHp && !cookie.isSquashed(),
                "Family cookie is neither harmed nor scared flat by owner's playful slipper");
        h.assertTrue(!ribbon.isFlying(), "Family ribbon does not turn hostile against owner");
        h.succeed();
    }

    @GameTest(maxTicks = 40)
    public void newV9PoseAnimationsResolveProperly(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 4.5, 4.5);
        BlockPos trapPos = h.absolutePos(new BlockPos(2, 2, 2));
        BlockPos bedPos = h.absolutePos(new BlockPos(6, 2, 4));
        h.getLevel().setBlockAndUpdate(trapPos, JRBlocks.ROACH_GLUE_TRAP.defaultBlockState()
                .setValue(RoachGlueTrapBlock.BAITED, true));

        CockroachEntity cookie = JREntities.COCKROACH.create(h.getLevel(), EntitySpawnReason.COMMAND);
        CockroachEntity ribbon = JREntities.COCKROACH.create(h.getLevel(), EntitySpawnReason.COMMAND);
        h.assertTrue(cookie != null && ribbon != null, "Cockroaches created");
        cookie.configureAsCookie();
        ribbon.configureAsRibbon();
        h.assertTrue(ribbon.getVisualScale() >= 1.49f && ribbon.getVisualHeight() > 2.2f && ribbon.getBbHeight() <= 1.96f,
                "Ribbon defaults to taller 1.50x visual scale with doorway-safe hitbox");
        h.assertTrue(Math.abs(cookie.getVisualScale() - 1.0f) < 0.01f,
                "Cookie keeps 1.0x default visual scale");
        cookie.setPos(player.getX() - 1.0, player.getY(), player.getZ());
        ribbon.setPos(player.getX() + 1.0, player.getY(), player.getZ());
        h.getLevel().addFreshEntity(cookie);
        h.getLevel().addFreshEntity(ribbon);

        // sit
        cookie.setOrderedToSit(true);
        h.assertTrue("animation.roach_cookie.sit".equals(cookie.resolveActiveAnimationName(false)),
                "Ordered sit resolves to sit animation");
        cookie.setOrderedToSit(false);

        // cuddle_sleep
        cookie.enterCuddleBed(bedPos, -1, 0);
        h.assertTrue("animation.roach_cookie.cuddle_sleep".equals(cookie.resolveActiveAnimationName(false)),
                "Cuddle bed resolves to cuddle_sleep animation");
        cookie.exitCuddleBed();

        // trapped_struggle
        cookie.trapOnGlueBoard(trapPos);
        h.assertTrue("animation.roach_cookie.trapped_struggle".equals(cookie.resolveActiveAnimationName(false)),
                "Trapped resolves to trapped_struggle animation");
        cookie.releaseFromGlueBoard();

        // glide
        cookie.setPoseState(CockroachPoseState.FLUTTER_GLIDE);
        h.assertTrue("animation.roach_cookie.glide".equals(cookie.resolveActiveAnimationName(false)),
                "Flutter glide resolves to glide animation");
        cookie.setPoseState(CockroachPoseState.NORMAL);

        // startle
        cookie.setPoseState(CockroachPoseState.CHEST_POP);
        h.assertTrue("animation.roach_cookie.startle".equals(cookie.resolveActiveAnimationName(false)),
                "Chest pop resolves to startle animation");
        cookie.setPoseState(CockroachPoseState.NORMAL);

        // run (via fleeing via chest pop-out)
        BlockPos chestPos = h.absolutePos(new BlockPos(4, 2, 2));
        h.getLevel().setBlockAndUpdate(chestPos, Blocks.CHEST.defaultBlockState()
                .setValue(ChestBlock.FACING, Direction.SOUTH)
                .setValue(ChestBlock.TYPE, ChestType.SINGLE));
        CockroachEntity runner = ChestRoachController.hideInChest(h.getLevel(), chestPos, CockroachEntity.VARIANT_COOKIE, false, null);
        h.assertTrue(runner != null, "Chest cookie created");
        runner.popOutFromChest(player, CockroachEntity.PopReason.SCURRY_COOKIE);
        h.assertTrue("animation.roach_cookie.startle".equals(runner.resolveActiveAnimationName(true)),
                "Cookie starts pop-out with startle animation");
        runner.clearEmote();
        runner.setPoseState(CockroachPoseState.NORMAL);
        h.assertTrue("animation.roach_cookie.run".equals(runner.resolveActiveAnimationName(true)),
                "Fleeing cookie resolves to run animation");

        // fly
        ribbon.startFlying(player.position().add(0, 3, 0), 40);
        h.assertTrue("animation.roach_ribbon.fly".equals(ribbon.resolveActiveAnimationName(false)),
                "Flying ribbon resolves to fly animation");
        ribbon.stopFlying();
        h.succeed();
    }

    @GameTest(maxTicks = 40)
    public void pettingFeedingRescueAndCareTriggerEmotes(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 4.5, 4.5);
        BlockPos home = h.absolutePos(new BlockPos(4, 2, 4));
        BlockPos chestPos = h.absolutePos(new BlockPos(7, 2, 7)); // 远离摸头位置 (>2格)
        BlockPos trapPos = h.absolutePos(new BlockPos(2, 2, 2));
        h.getLevel().setBlockAndUpdate(chestPos, Blocks.CHEST.defaultBlockState());
        h.getLevel().setBlockAndUpdate(trapPos, JRBlocks.ROACH_GLUE_TRAP.defaultBlockState()
                .setValue(RoachGlueTrapBlock.BAITED, true));

        CockroachEntity cookie = JREntities.COCKROACH.create(h.getLevel(), EntitySpawnReason.COMMAND);
        CockroachEntity ribbon = JREntities.COCKROACH.create(h.getLevel(), EntitySpawnReason.COMMAND);
        h.assertTrue(cookie != null && ribbon != null, "Cockroaches created");
        cookie.configureAsCookie();
        ribbon.configureAsRibbon();
        h.assertTrue(ribbon.getVisualScale() >= 1.49f && ribbon.getVisualHeight() > 2.2f && ribbon.getBbHeight() <= 1.96f,
                "Ribbon defaults to taller 1.50x visual scale with doorway-safe hitbox");
        h.assertTrue(Math.abs(cookie.getVisualScale() - 1.0f) < 0.01f,
                "Cookie keeps 1.0x default visual scale");
        cookie.setPos(player.getX() - 1.0, player.getY(), player.getZ());
        ribbon.setPos(player.getX() + 1.0, player.getY(), player.getZ());
        h.getLevel().addFreshEntity(cookie);
        h.getLevel().addFreshEntity(ribbon);

        // 1. 喂野生曲奇 -> eat; 喂满驯服 -> hop
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.COOKIE, 6));
        cookie.mobInteract(player, InteractionHand.MAIN_HAND);
        h.assertTrue("animation.roach_cookie.eat".equals(cookie.resolveActiveAnimationName(false)),
                "Feeding wild cookie plays eat animation");
        cookie.mobInteract(player, InteractionHand.MAIN_HAND);
        cookie.mobInteract(player, InteractionHand.MAIN_HAND);
        h.assertTrue(cookie.isTame() && "animation.roach_cookie.hop".equals(cookie.resolveActiveAnimationName(false)),
                "Taming cookie plays hop animation");

        // 2. 潜行空手温柔解救粘虫板 -> bow
        cookie.trapOnGlueBoard(trapPos);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.setShiftKeyDown(true);
        cookie.mobInteract(player, InteractionHand.MAIN_HAND);
        h.assertTrue(!cookie.isTrapped() && "animation.roach_cookie.bow".equals(cookie.resolveActiveAnimationName(false)),
                "Gentle rescue plays bow animation");

        // 3. 潜行空手摸头（附近无箱子） -> pet_nuzzle + 好感上升
        ribbon.tame(player);
        ribbon.setTrust(100);
        ribbon.setAffection(60);
        ribbon.setHomePos(home);
        cookie.setHomePos(home);
        int beforePet = ribbon.getAffection();
        player.setShiftKeyDown(true);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        ribbon.mobInteract(player, InteractionHand.MAIN_HAND);
        h.assertTrue("animation.roach_ribbon.pet_nuzzle".equals(ribbon.resolveActiveAnimationName(false)),
                "Gentle head-pat triggers pet_nuzzle animation");
        h.assertTrue(ribbon.getAffection() > beforePet, "Head-pat increases affection");

        // 4. 偷偷留吃的 -> give_care
        cookie.clearEmote();
        h.assertTrue(RoachFamilyController.tryLeaveFamilyCare(h.getLevel(), cookie), "Family care succeeds");
        h.assertTrue("animation.roach_cookie.give_care".equals(cookie.resolveActiveAnimationName(false)),
                "Leaving family care plays give_care animation");

        // 5. 羁绊突破 100 -> dance
        cookie.clearEmote();
        cookie.setAffection(95);
        cookie.addAffection(10);
        h.assertTrue("animation.roach_cookie.dance".equals(cookie.resolveActiveAnimationName(false)),
                "Crossing affection 100 triggers celebratory dance animation");

        // 6. 短时表情倒计时结束自动回到 idle
        cookie.playEmote(CockroachEmote.WAVE, 3);
        h.assertTrue("animation.roach_cookie.wave".equals(cookie.resolveActiveAnimationName(false)),
                "Short emote activates immediately");
        h.runAfterDelay(5, () -> {
            h.assertTrue(!cookie.hasActiveEmote()
                    && "animation.roach_cookie.idle".equals(cookie.resolveActiveAnimationName(false)),
                    "Emote clears automatically back to idle after duration");
            h.succeed();
        });
    }

    @GameTest(maxTicks = 60)
    public void yandereDefenseProtectsOwnerFromHostileMob(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 4.5, 4.5);
        RoachFamilyController.resetCooldowns(player);

        CockroachEntity cookie = JREntities.COCKROACH.create(h.getLevel(), EntitySpawnReason.COMMAND);
        CockroachEntity ribbon = JREntities.COCKROACH.create(h.getLevel(), EntitySpawnReason.COMMAND);
        Wolf wolf = EntityType.WOLF.create(h.getLevel(), EntitySpawnReason.COMMAND);
        Zombie zombie = EntityType.ZOMBIE.create(h.getLevel(), EntitySpawnReason.COMMAND);
        h.assertTrue(cookie != null && ribbon != null && wolf != null && zombie != null, "Entities created");

        cookie.configureAsCookie();
        ribbon.configureAsRibbon();
        h.assertTrue(ribbon.getVisualScale() >= 1.49f && ribbon.getVisualHeight() > 2.2f && ribbon.getBbHeight() <= 1.96f,
                "Ribbon defaults to taller 1.50x visual scale with doorway-safe hitbox");
        h.assertTrue(Math.abs(cookie.getVisualScale() - 1.0f) < 0.01f,
                "Cookie keeps 1.0x default visual scale");
        cookie.tame(player);
        ribbon.tame(player);
        cookie.setAffection(120);
        ribbon.setAffection(120);
        cookie.setPos(player.getX() - 1.0, player.getY(), player.getZ());
        ribbon.setPos(player.getX() + 1.0, player.getY(), player.getZ());

        wolf.tame(player);
        wolf.setPos(player.getX() + 2.0, player.getY(), player.getZ());

        zombie.setPos(player.getX() + 3.0, player.getY(), player.getZ());

        h.getLevel().addFreshEntity(cookie);
        h.getLevel().addFreshEntity(ribbon);
        h.getLevel().addFreshEntity(wolf);
        h.getLevel().addFreshEntity(zombie);

        // 绝不反击玩家自己的驯服宠物
        int wolfResp = RoachFamilyController.handleOwnerDamaged(player, wolf);
        h.assertTrue(wolfResp == 0 && wolf.getHealth() == wolf.getMaxHealth(),
                "Never retaliates against owner's own pet");

        // 敌对生物伤主：绯缎起飞护主，曲奇塞暖心曲奇
        float zombieInitialHp = zombie.getHealth();
        int zombieResp = RoachFamilyController.handleOwnerDamaged(player, zombie);
        h.assertTrue(zombieResp == 2, "Both sisters react to hostile attacker");
        h.assertTrue(ribbon.isFlying(), "Ribbon takes off to dive-attack attacker");
        h.assertTrue("animation.roach_cookie.give_care".equals(cookie.resolveActiveAnimationName(false)),
                "Cookie rushes over playing give_care");
        List<ItemEntity> cookies = h.getLevel().getEntitiesOfClass(ItemEntity.class,
                player.getBoundingBox().inflate(3.0), e -> e.getItem().is(Items.COOKIE));
        h.assertTrue(!cookies.isEmpty(), "Cookie drops a protective cookie");

        h.runAfterDelay(35, () -> {
            h.assertTrue(zombie.getHealth() < zombieInitialHp,
                    "Ribbon actively dive-struck and damaged the hostile zombie");
            h.succeed();
        });
    }

    @GameTest(maxTicks = 40)
    public void jealousyTriggersOnOtherMobAndSoothesOnHeadPat(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 4.5, 4.5);
        RoachFamilyController.resetCooldowns(player);

        CockroachEntity cookie = JREntities.COCKROACH.create(h.getLevel(), EntitySpawnReason.COMMAND);
        CockroachEntity ribbon = JREntities.COCKROACH.create(h.getLevel(), EntitySpawnReason.COMMAND);
        Cat cat = EntityType.CAT.create(h.getLevel(), EntitySpawnReason.COMMAND);
        h.assertTrue(cookie != null && ribbon != null && cat != null, "Entities created");

        cookie.configureAsCookie();
        ribbon.configureAsRibbon();
        h.assertTrue(ribbon.getVisualScale() >= 1.49f && ribbon.getVisualHeight() > 2.2f && ribbon.getBbHeight() <= 1.96f,
                "Ribbon defaults to taller 1.50x visual scale with doorway-safe hitbox");
        h.assertTrue(Math.abs(cookie.getVisualScale() - 1.0f) < 0.01f,
                "Cookie keeps 1.0x default visual scale");
        cookie.tame(player);
        ribbon.tame(player);
        cookie.setAffection(120);
        ribbon.setAffection(120);
        cookie.setPos(player.getX() - 1.5, player.getY(), player.getZ());
        ribbon.setPos(player.getX() + 1.5, player.getY(), player.getZ());
        cat.setPos(player.getX(), player.getY(), player.getZ() + 2.0);
        h.getLevel().addFreshEntity(cookie);
        h.getLevel().addFreshEntity(ribbon);
        h.getLevel().addFreshEntity(cat);

        int count = RoachFamilyController.handleJealousyOnOtherEntity(player, cat);
        h.assertTrue(count == 2, "Both family sisters get jealous when player pets another mob");
        h.assertTrue(cookie.getJealousy() >= 25 && ribbon.getJealousy() >= 25, "Jealousy increased for both sisters");
        h.assertTrue(cat.getHealth() == cat.getMaxHealth(), "Jealous sisters never harm the other pet");
        h.assertTrue("animation.roach_cookie.scout".equals(cookie.resolveActiveAnimationName(false)),
                "Jealous cookie triggers scout emote");
        h.assertTrue("animation.roach_ribbon.wing_flutter".equals(ribbon.resolveActiveAnimationName(false)),
                "Jealous ribbon triggers wing_flutter emote");

        // 温柔摸头哄好醋意
        ribbon.setJealousy(50);
        h.assertTrue(ribbon.isJealous(), "Ribbon is jealous at 50");
        player.setShiftKeyDown(true);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        ribbon.mobInteract(player, InteractionHand.MAIN_HAND);
        h.assertTrue(ribbon.getJealousy() < 50 && "animation.roach_ribbon.pet_nuzzle".equals(ribbon.resolveActiveAnimationName(false)),
                "Head-pat soothes jealousy and plays pet_nuzzle");
        h.succeed();
    }

    @GameTest(maxTicks = 40)
    public void strangerBedScentAndLongAwayHomecomingRaiseJealousy(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 4.5, 4.5);
        RoachFamilyController.resetCooldowns(player);
        BlockPos home = h.absolutePos(new BlockPos(2, 2, 2));

        CockroachEntity cookie = JREntities.COCKROACH.create(h.getLevel(), EntitySpawnReason.COMMAND);
        CockroachEntity ribbon = JREntities.COCKROACH.create(h.getLevel(), EntitySpawnReason.COMMAND);
        h.assertTrue(cookie != null && ribbon != null, "Sisters created");
        cookie.configureAsCookie();
        ribbon.configureAsRibbon();
        h.assertTrue(ribbon.getVisualScale() >= 1.49f && ribbon.getVisualHeight() > 2.2f && ribbon.getBbHeight() <= 1.96f,
                "Ribbon defaults to taller 1.50x visual scale with doorway-safe hitbox");
        h.assertTrue(Math.abs(cookie.getVisualScale() - 1.0f) < 0.01f,
                "Cookie keeps 1.0x default visual scale");
        cookie.tame(player);
        ribbon.tame(player);
        cookie.setAffection(120);
        ribbon.setAffection(120);
        cookie.setHomePos(home);
        ribbon.setHomePos(home);
        cookie.setPos(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);
        ribbon.setPos(home.getX() + 1.5, home.getY(), home.getZ() + 0.5);
        h.getLevel().addFreshEntity(cookie);
        h.getLevel().addFreshEntity(ribbon);

        // 在远离家 40 格的陌生床铺睡觉
        int cuddlers = RoachFamilyController.handlePlayerStartSleeping(player, home.offset(40, 0, 0));
        h.assertTrue(cuddlers == 0, "Far bed has no local cuddlers");

        // 回家闻出陌生床铺味道 -> 醋意上升 + scout 嗅探动画
        int greeted = RoachFamilyController.triggerHomecoming(player);
        h.assertTrue(greeted == 2, "Both sisters greet returning player");
        h.assertTrue(cookie.getJealousy() >= 25 && ribbon.getJealousy() >= 25,
                "Stranger bed scent raises jealousy for both sisters");
        h.assertTrue("animation.roach_cookie.scout".equals(cookie.resolveActiveAnimationName(false))
                        && "animation.roach_ribbon.scout".equals(ribbon.resolveActiveAnimationName(false)),
                "Both sisters play scout sniffing animation on stranger bed scent");
        h.succeed();
    }

    @GameTest(maxTicks = 40)
    public void familyJealousCareAndMaxInsecticideWorkSafely(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 4.5, 4.5);
        BlockPos home = h.absolutePos(new BlockPos(4, 2, 4));
        BlockPos chestPos = h.absolutePos(new BlockPos(4, 2, 2));
        h.getLevel().setBlockAndUpdate(chestPos, Blocks.CHEST.defaultBlockState());

        CockroachEntity cookie = JREntities.COCKROACH.create(h.getLevel(), EntitySpawnReason.COMMAND);
        CockroachEntity ribbon = JREntities.COCKROACH.create(h.getLevel(), EntitySpawnReason.COMMAND);
        h.assertTrue(cookie != null && ribbon != null, "Sisters created");
        cookie.configureAsCookie();
        ribbon.configureAsRibbon();
        h.assertTrue(ribbon.getVisualScale() >= 1.49f && ribbon.getVisualHeight() > 2.2f && ribbon.getBbHeight() <= 1.96f,
                "Ribbon defaults to taller 1.50x visual scale with doorway-safe hitbox");
        h.assertTrue(Math.abs(cookie.getVisualScale() - 1.0f) < 0.01f,
                "Cookie keeps 1.0x default visual scale");
        cookie.tame(player);
        ribbon.tame(player);
        cookie.setAffection(120);
        ribbon.setAffection(120);
        cookie.setJealousy(50);
        ribbon.setJealousy(50);
        ribbon.setPesticideResistance(3);
        ribbon.setHealth(20.0f);
        cookie.setHomePos(home);
        ribbon.setHomePos(home);
        cookie.setPos(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);
        ribbon.setPos(home.getX() + 1.5, home.getY(), home.getZ() + 0.5);
        h.getLevel().addFreshEntity(cookie);
        h.getLevel().addFreshEntity(ribbon);

        // 满羁绊满抗药：杀虫剂反回血起飞
        ribbon.onSprayedByInsecticide(player);
        h.assertTrue(ribbon.getHealth() > 20.0f && ribbon.isFlying(),
                "Family max-resistance Ribbon heals and flies on insecticide spray");

        // 吃醋家人留食：带占有欲命名饼干
        h.assertTrue(RoachFamilyController.tryLeaveFamilyCare(h.getLevel(), cookie), "Jealous family care succeeds");
        ChestBlockEntity chest = (ChestBlockEntity) h.getLevel().getBlockEntity(chestPos);
        h.assertTrue(chest != null && chest.getItem(0).is(Items.COOKIE)
                && chest.getItem(0).has(DataComponents.CUSTOM_NAME)
                && chest.getItem(0).get(DataComponents.CUSTOM_NAME).getString().contains("只准吃曲奇做的饼干"),
                "Jealous family Cookie leaves possessive-named cookie in chest");
        h.succeed();
    }

    @GameTest(maxTicks = 40)
    public void naturalDarkDoubleChestWithCookiesSpawnsRoachPair(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 4.5, 4.5);

        // 在测试场搭建封闭暗室（箱子上方保持空气以便开箱，顶部与四周石块遮光确保亮度 <= 7）
        for (int x = 1; x <= 6; x++) {
            for (int z = 1; z <= 5; z++) {
                h.getLevel().setBlockAndUpdate(h.absolutePos(new BlockPos(x, 1, z)), Blocks.STONE.defaultBlockState());
                h.getLevel().setBlockAndUpdate(h.absolutePos(new BlockPos(x, 5, z)), Blocks.STONE.defaultBlockState());
                boolean wall = (x == 1 || x == 6 || z == 1 || z == 5);
                for (int y = 2; y <= 4; y++) {
                    h.getLevel().setBlockAndUpdate(h.absolutePos(new BlockPos(x, y, z)),
                            wall ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState());
                }
            }
        }

        BlockPos leftPos = h.absolutePos(new BlockPos(4, 2, 3));
        BlockPos rightPos = h.absolutePos(new BlockPos(3, 2, 3));
        h.getLevel().setBlockAndUpdate(leftPos, Blocks.CHEST.defaultBlockState()
                .setValue(ChestBlock.FACING, Direction.SOUTH)
                .setValue(ChestBlock.TYPE, ChestType.LEFT));
        h.getLevel().setBlockAndUpdate(rightPos, Blocks.CHEST.defaultBlockState()
                .setValue(ChestBlock.FACING, Direction.SOUTH)
                .setValue(ChestBlock.TYPE, ChestType.RIGHT));

        // 仅在右侧箱子放入曲奇，验证双箱两侧都能识别诱饵
        ChestBlockEntity rightChest = (ChestBlockEntity) h.getLevel().getBlockEntity(rightPos);
        h.assertTrue(rightChest != null, "Right half of double chest exists");
        rightChest.setItem(0, new ItemStack(Items.COOKIE, 4));
        rightChest.setChanged();

        Vec3 stand = h.absoluteVec(new Vec3(2.5, 2.0, 2.5));
        player.teleportTo(stand.x, stand.y, stand.z);

        h.runAfterDelay(6, () -> {
            int light = h.getLevel().getMaxLocalRawBrightness(leftPos.above());
            boolean spawned = ChestRoachController.tryNaturalSpawnNear(h.getLevel(), player, true, 4);
            h.assertTrue(spawned, "Dark double chest with cookies should trigger natural spawn (light=" + light + ")");
            h.assertTrue(ChestRoachController.findRoachesInChest(h.getLevel(), leftPos).size() == 2,
                    "Natural spawn in double chest should place both Cookie and Ribbon inside");
            h.succeed();
        });
    }

    @GameTest(maxTicks = 60)
    public void speechBubbleTriggersVariedLinesAndQueuedBanter(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 4.5, 4.5);
        BlockPos bedPos = h.absolutePos(new BlockPos(4, 2, 4));

        CockroachEntity cookie = JREntities.COCKROACH.create(h.getLevel(), EntitySpawnReason.COMMAND);
        CockroachEntity ribbon = JREntities.COCKROACH.create(h.getLevel(), EntitySpawnReason.COMMAND);
        h.assertTrue(cookie != null && ribbon != null, "Sisters created");
        cookie.configureAsCookie();
        ribbon.configureAsRibbon();
        h.assertTrue(ribbon.getVisualScale() >= 1.49f && ribbon.getVisualHeight() > 2.2f && ribbon.getBbHeight() <= 1.96f,
                "Ribbon defaults to taller 1.50x visual scale with doorway-safe hitbox");
        h.assertTrue(Math.abs(cookie.getVisualScale() - 1.0f) < 0.01f,
                "Cookie keeps 1.0x default visual scale");
        cookie.tame(player);
        ribbon.tame(player);
        cookie.setPos(bedPos.getX() - 1.0, bedPos.getY(), bedPos.getZ() + 0.5);
        ribbon.setPos(bedPos.getX() + 1.0, bedPos.getY(), bedPos.getZ() + 0.5);
        h.getLevel().addFreshEntity(cookie);
        h.getLevel().addFreshEntity(ribbon);

        // 1. 喂食触发非空头顶气泡
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.COOKIE, 2));
        cookie.mobInteract(player, InteractionHand.MAIN_HAND);
        h.assertTrue(cookie.isSpeaking() && !cookie.getSpeechText().isEmpty(),
                "Feeding triggers overhead speech bubble on Cookie");

        // 2. 多变体去重：连续抽句不与上一句相同
        String prev = null;
        for (int i = 0; i < 10; i++) {
            String next = RoachDialogue.pick(cookie, RoachDialogue.PET_NORMAL_COOKIE, RoachDialogue.PET_NORMAL_RIBBON);
            h.assertTrue(!next.equals(prev), "Dialogue picker avoids repeating the immediately previous line");
            cookie.say(next);
            prev = next;
        }

        // 3. 钻被窝拌嘴：曲奇立刻说话，绯缎 25 tick 后接话
        cookie.clearSpeech();
        ribbon.clearSpeech();
        RoachFamilyController.handlePlayerStartSleeping(player, bedPos);
        h.assertTrue(cookie.isSpeaking(), "Cookie starts bedtime banter bubble immediately");

        h.runAfterDelay(30, () -> {
            h.assertTrue(ribbon.isSpeaking(), "Ribbon replies via queued overhead speech bubble after delay");
            // 4. 短气泡到期自动清除
            cookie.say("测试气泡", 3);
            h.assertTrue(cookie.isSpeaking(), "Short speech bubble active");
            h.runAfterDelay(5, () -> {
                h.assertTrue(!cookie.isSpeaking() && cookie.getSpeechText().isEmpty(),
                        "Overhead speech bubble expires cleanly back to empty");
                h.succeed();
            });
        });
    }

    @GameTest(maxTicks = 40)
    public void sisterPairNoJealousyButThirdRoachTriggersJealousy(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 4.5, 4.5);
        RoachFamilyController.resetCooldowns(player);

        CockroachEntity cookie1 = JREntities.COCKROACH.create(h.getLevel(), EntitySpawnReason.COMMAND);
        CockroachEntity ribbon1 = JREntities.COCKROACH.create(h.getLevel(), EntitySpawnReason.COMMAND);
        CockroachEntity cookie2 = JREntities.COCKROACH.create(h.getLevel(), EntitySpawnReason.COMMAND);
        Cat cat = EntityType.CAT.create(h.getLevel(), EntitySpawnReason.COMMAND);
        h.assertTrue(cookie1 != null && ribbon1 != null && cookie2 != null && cat != null, "Entities created");

        cookie1.configureAsCookie();
        ribbon1.configureAsRibbon();
        cookie2.configureAsCookie();
        cookie1.tame(player);
        cookie1.setTrust(100);
        cookie1.setAffection(20); // 仅刚驯服，未满 100 家人阶段！

        cookie1.setPos(player.getX() - 1.5, player.getY(), player.getZ());
        ribbon1.setPos(player.getX() + 1.5, player.getY(), player.getZ());
        cookie2.setPos(player.getX(), player.getY(), player.getZ() + 2.0);
        cat.setPos(player.getX() + 1.0, player.getY(), player.getZ() + 2.0);

        h.getLevel().addFreshEntity(cookie1);
        h.getLevel().addFreshEntity(ribbon1);
        h.getLevel().addFreshEntity(cookie2);
        h.getLevel().addFreshEntity(cat);

        // 1. 已有曲奇的情况下与绯缎建立关系：不吃醋！
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.COOKIE, 10));
        ribbon1.mobInteract(player, InteractionHand.MAIN_HAND);
        h.assertTrue(cookie1.getJealousy() == 0, "Bonding with sister Ribbon does not make Cookie jealous");
        ribbon1.mobInteract(player, InteractionHand.MAIN_HAND);
        ribbon1.mobInteract(player, InteractionHand.MAIN_HAND);
        h.assertTrue(ribbon1.isTame() && cookie1.getJealousy() == 0 && ribbon1.getJealousy() == 0,
                "Having both 1 Cookie and 1 Ribbon causes zero jealousy");

        // 2. 与第 2 只曲奇（第三者）互动：姐妹俩双双吃醋并冒泡！
        float cookie2InitialHp = cookie2.getHealth();
        cookie2.mobInteract(player, InteractionHand.MAIN_HAND);
        h.assertTrue(cookie1.getJealousy() >= 30 && ribbon1.getJealousy() >= 30,
                "Interacting with a second Cookie makes both owned sisters jealous");
        h.assertTrue(cookie1.isSpeaking() && ribbon1.isSpeaking(),
                "Both jealous sisters express jealousy via overhead speech bubbles");
        h.assertTrue(cookie2.getHealth() == cookie2InitialHp,
                "Jealous sisters never harm the rival cockroach");

        // 3. 刚建立关系（affection < 100）时宠其他生物也会吃醋！
        RoachFamilyController.resetCooldowns(player);
        cookie1.setJealousy(0);
        ribbon1.setJealousy(0);
        int mobJealous = RoachFamilyController.handleJealousyOnOtherEntity(player, cat);
        h.assertTrue(mobJealous == 2 && cookie1.getJealousy() >= 25 && ribbon1.getJealousy() >= 25,
                "Tamed sisters get jealous on other mobs even before affection reaches 100");
        h.succeed();
    }

    @GameTest(maxTicks = 40)
    public void occupiedChestNeverSpawnsNewRoachesEvenAfterRoachLeaves(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 4.5, 4.5);

        for (int x = 1; x <= 6; x++) {
            for (int z = 1; z <= 5; z++) {
                h.getLevel().setBlockAndUpdate(h.absolutePos(new BlockPos(x, 1, z)), Blocks.STONE.defaultBlockState());
                h.getLevel().setBlockAndUpdate(h.absolutePos(new BlockPos(x, 5, z)), Blocks.STONE.defaultBlockState());
                boolean wall = (x == 1 || x == 6 || z == 1 || z == 5);
                for (int y = 2; y <= 4; y++) {
                    h.getLevel().setBlockAndUpdate(h.absolutePos(new BlockPos(x, y, z)),
                            wall ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState());
                }
            }
        }

        BlockPos leftPos = h.absolutePos(new BlockPos(4, 2, 3));
        BlockPos rightPos = h.absolutePos(new BlockPos(3, 2, 3));
        h.getLevel().setBlockAndUpdate(leftPos, Blocks.CHEST.defaultBlockState()
                .setValue(ChestBlock.FACING, Direction.SOUTH)
                .setValue(ChestBlock.TYPE, ChestType.LEFT));
        h.getLevel().setBlockAndUpdate(rightPos, Blocks.CHEST.defaultBlockState()
                .setValue(ChestBlock.FACING, Direction.SOUTH)
                .setValue(ChestBlock.TYPE, ChestType.RIGHT));
        ChestBlockEntity rightChest = (ChestBlockEntity) h.getLevel().getBlockEntity(rightPos);
        h.assertTrue(rightChest != null, "Right half of double chest exists");
        rightChest.setItem(0, new ItemStack(Items.COOKIE, 4));
        rightChest.setChanged();

        Vec3 stand = h.absoluteVec(new Vec3(2.5, 2.0, 2.5));
        player.teleportTo(stand.x, stand.y, stand.z);

        h.runAfterDelay(6, () -> {
            boolean first = ChestRoachController.tryNaturalSpawnNear(h.getLevel(), player, true, 4);
            h.assertTrue(first, "First spawn fills the unoccupied dark double chest");
            List<CockroachEntity> residents = ChestRoachController.findRoachesInChest(h.getLevel(), leftPos);
            h.assertTrue(residents.size() == 2, "Both sisters spawned inside");

            // 让两只蟑螂离开箱子并走远，箱子内变空
            for (CockroachEntity r : residents) {
                r.exitChest();
                r.setPos(player.getX() + 10.0, player.getY(), player.getZ());
            }
            h.assertTrue(ChestRoachController.findRoachesInChest(h.getLevel(), leftPos).isEmpty(),
                    "Chest is currently empty");

            // 已被占有的箱子绝不再刷新新的蟑螂娘！
            boolean second = ChestRoachController.tryNaturalSpawnNear(h.getLevel(), player, true, 4);
            h.assertTrue(!second && ChestRoachController.findRoachesInChest(h.getLevel(), leftPos).isEmpty(),
                    "Previously occupied chest must never spawn new wild cockroaches");
            h.succeed();
        });
    }

    @GameTest(maxTicks = 60)
    public void ribbonCarryFlightGlideAndMidAirRescue(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 4.5, 4.5);
        RoachFamilyController.resetCooldowns(player);

        CockroachEntity cookie = JREntities.COCKROACH.create(h.getLevel(), EntitySpawnReason.COMMAND);
        CockroachEntity ribbon = JREntities.COCKROACH.create(h.getLevel(), EntitySpawnReason.COMMAND);
        h.assertTrue(cookie != null && ribbon != null, "Sisters created");
        cookie.configureAsCookie();
        ribbon.configureAsRibbon();
        h.assertTrue(ribbon.getVisualScale() >= 1.49f && ribbon.getVisualHeight() > 2.2f && ribbon.getBbHeight() <= 1.96f,
                "Ribbon defaults to taller 1.50x visual scale with doorway-safe hitbox");
        h.assertTrue(Math.abs(cookie.getVisualScale() - 1.0f) < 0.01f,
                "Cookie keeps 1.0x default visual scale");
        cookie.tame(player);
        ribbon.tame(player);
        cookie.setTrust(100);
        ribbon.setTrust(100);
        cookie.setAffection(80);
        ribbon.setAffection(80);
        cookie.setPos(player.getX() - 1.2, player.getY(), player.getZ());
        ribbon.setPos(player.getX() + 0.8, player.getY(), player.getZ());
        h.getLevel().addFreshEntity(cookie);
        h.getLevel().addFreshEntity(ribbon);

        // 1. 曲奇不能抱飞
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.FEATHER));
        cookie.mobInteract(player, InteractionHand.MAIN_HAND);
        h.assertTrue(!cookie.isCarryingPlayer() && !player.isPassenger(),
                "Cookie must not start carry-flight on feather interact");

        // 2. 绯缎手持羽毛右键抱起玩家（不消耗羽毛）
        ribbon.mobInteract(player, InteractionHand.MAIN_HAND);
        h.assertTrue(ribbon.isCarryingPlayer() && player.getVehicle() == ribbon,
                "Tamed Ribbon starts carry-flight on feather right-click");
        h.assertTrue(player.getItemInHand(InteractionHand.MAIN_HAND).is(Items.FEATHER),
                "Feather is not consumed when starting carry-flight");
        h.assertTrue("animation.roach_ribbon.carry_fly".equals(ribbon.resolveActiveAnimationName(false)),
                "Carry-flight resolves to animation.roach_ribbon.carry_fly");
        h.assertTrue(ribbon.isSpeaking(), "Ribbon speaks carry start overhead bubble");

        double startY = ribbon.getY();
        player.setLastClientInput(new Input(true, false, false, false, true, false, false));

        h.runAfterDelay(6, () -> {
            h.assertTrue(ribbon.getY() > startY + 0.5 && !ribbon.isCarryGliding(),
                    "Holding Space climbs upward (startY=" + startY + ", nowY=" + ribbon.getY() + ")");

            // 3. 松开空格进入空中滑翔
            player.setLastClientInput(new Input(true, false, false, false, false, false, false));
            h.runAfterDelay(6, () -> {
                h.assertTrue(ribbon.isCarryGliding(), "Releasing Space in mid-air switches to carry-glide");
                double vy = ribbon.getDeltaMovement().y;
                h.assertTrue(vy < 0.0 && vy > -0.15, "Carry-glide descent velocity is gentle (vy=" + vy + ")");
                h.assertTrue(player.fallDistance == 0.0, "Passenger fall distance stays 0 during carry-glide");

                // 4. 空中下车：清除输入并获得缓降保护 + 气泡台词
                player.setLastClientInput(Input.EMPTY);
                ribbon.clearSpeech();
                player.stopRiding();
                h.assertTrue(!ribbon.isCarryingPlayer(), "Dismount ends carry-flight");
                h.assertTrue(player.hasEffect(MobEffects.SLOW_FALLING),
                        "Mid-air dismount grants SLOW_FALLING safety effect");
                h.assertTrue(ribbon.isSpeaking(), "Ribbon speaks dismount overhead bubble");

                // 5. 高空坠落自动救援
                player.removeEffect(MobEffects.SLOW_FALLING);
                RoachFamilyController.resetCooldowns(player);
                ribbon.setOrderedToSit(false);
                player.teleportTo(player.getX(), startY + 10.0, player.getZ());
                player.setOnGround(false);
                player.fallDistance = 6.0f;
                player.setDeltaMovement(0.0, -0.65, 0.0);
                ribbon.setPos(player.getX() + 3.0, startY + 10.0, player.getZ());
                ribbon.clearSpeech();

                boolean rescued = RoachFamilyController.tryMidAirRescue(player);
                h.assertTrue(rescued && ribbon.isCarryingPlayer() && player.getVehicle() == ribbon,
                        "Ribbon automatically catches falling player mid-air");
                h.assertTrue(player.fallDistance == 0.0, "Rescue resets player fall distance to 0");
                h.assertTrue(ribbon.isSpeaking(), "Ribbon speaks rescue overhead bubble");
                h.succeed();
            });
        });
    }

    @GameTest(maxTicks = 120)
    public void ribbonDesperateRescueSprintLavaLiftAftermathAndComfort(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 4.5, 4.5);
        RoachFamilyController.resetCooldowns(player);

        // 在 (7, 1, 7) 放一格被石头围住的岩浆
        BlockPos lavaPos = h.absolutePos(new BlockPos(7, 1, 7));
        h.getLevel().setBlockAndUpdate(lavaPos, Blocks.LAVA.defaultBlockState());

        // 在 (1, 2, 1) 放一个箱子并把已驯服绯缎藏在里面午睡
        BlockPos chestPos = h.absolutePos(new BlockPos(1, 2, 1));
        h.getLevel().setBlockAndUpdate(chestPos, Blocks.CHEST.defaultBlockState());
        CockroachEntity ribbon = ChestRoachController.hideInChest(
                h.getLevel(), chestPos, CockroachEntity.VARIANT_RIBBON, true, player);
        h.assertTrue(ribbon != null && ribbon.isInChest(), "Tamed Ribbon hidden inside chest");

        // 曲奇在附近 (3, 2, 2)
        CockroachEntity cookie = JREntities.COCKROACH.create(h.getLevel(), EntitySpawnReason.COMMAND);
        h.assertTrue(cookie != null, "Cookie created");
        cookie.configureAsCookie();
        cookie.tame(player);
        cookie.setTrust(100);
        cookie.setAffection(80);
        cookie.setPos(h.absolutePos(new BlockPos(3, 2, 2)).getX() + 0.5,
                h.absolutePos(new BlockPos(3, 2, 2)).getY(),
                h.absolutePos(new BlockPos(3, 2, 2)).getZ() + 0.5);
        h.getLevel().addFreshEntity(cookie);

        // 把玩家放到岩浆正上方高空急速下坠（保持在测试场空域内，距离箱中绯缎约 9.9 格）
        Vec3 dropPos = h.absoluteVec(new Vec3(7.5, 8.0, 7.5));
        player.teleportTo(dropPos.x, dropPos.y, dropPos.z);
        player.setOnGround(false);
        player.fallDistance = 5.0f;
        player.setDeltaMovement(0.0, -0.55, 0.0);

        // 阶段一：破防掀盖全速俯冲冲刺
        boolean triggered = RoachFamilyController.tryMidAirRescue(player);
        h.assertTrue(triggered, "Desperate rescue triggers from chest over lava");
        h.assertTrue(!ribbon.isInChest(), "Ribbon bursts out of chest immediately");
        h.assertTrue(ribbon.isRescueSprinting(), "Ribbon enters high-speed rescue dive sprint");
        h.assertTrue(ribbon.isSpeaking(), "Ribbon shouts panicked overhead bubble");

        // 阶段二：等待俯冲追上并极限兜住 + 绝境抗火拉升
        h.runAfterDelay(12, () -> {
            h.assertTrue(ribbon.isCarryingPlayer() && player.getVehicle() == ribbon,
                    "Ribbon dove across arena and caught player mid-air");
            h.assertTrue(player.fallDistance == 0.0, "Rescue catch resets player fall distance");
            h.assertTrue(player.hasEffect(MobEffects.FIRE_RESISTANCE),
                    "Lava danger rescue grants Fire Resistance shield");

            // 阶段三：落地后进入后怕喘气状态 + 曲奇奔来塞压惊曲奇
            ribbon.clearSpeech();
            player.stopRiding();
            h.assertTrue(ribbon.isRescueAftermath(), "Ribbon enters shaken post-rescue aftermath");
            h.assertTrue(ribbon.isSpeaking(), "Ribbon speaks shaken aftermath bubble");
            List<ItemEntity> drops = h.getLevel().getEntitiesOfClass(ItemEntity.class,
                    player.getBoundingBox().inflate(12.0),
                    e -> e.getItem().is(Items.COOKIE)
                            && e.getItem().has(DataComponents.CUSTOM_NAME)
                            && e.getItem().get(DataComponents.CUSTOM_NAME).getString().contains("压惊曲奇"));
            h.assertTrue(!drops.isEmpty(), "Cookie drops calming cookie after rescue");

            // 阶段四：蹲下空手摸头安抚绯缎
            ribbon.clearSpeech();
            player.setShiftKeyDown(true);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            ribbon.mobInteract(player, InteractionHand.MAIN_HAND);
            h.assertTrue(!ribbon.isRescueAftermath(), "Head-pat clears shaken aftermath state");
            h.assertTrue("animation.roach_ribbon.pet_nuzzle".equals(ribbon.resolveActiveAnimationName(false)),
                    "Comfort head-pat triggers pet_nuzzle animation");
            h.assertTrue(ribbon.isSpeaking(), "Ribbon speaks dedicated comfort overhead bubble");
            h.succeed();
        });
    }

    @GameTest(maxTicks = 40)
    public void facialExpressionsSwitchAutomaticallyAcrossRescueJealousyAndStun(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 4.5, 4.5);
        CockroachEntity ribbon = JREntities.COCKROACH.create(h.getLevel(), EntitySpawnReason.COMMAND);
        h.assertTrue(ribbon != null, "Ribbon created");
        ribbon.configureAsRibbon();
        ribbon.tame(player);
        ribbon.setTrust(100);
        ribbon.setAffection(80);
        ribbon.setPos(player.getX() + 0.8, player.getY(), player.getZ());
        h.getLevel().addFreshEntity(ribbon);

        // 1. 默认 NORMAL
        h.assertTrue(ribbon.resolveActiveExpression() == CockroachExpression.NORMAL,
                "Default expression is NORMAL");

        // 2. 吃醋 -> YANDERE
        ribbon.setJealousy(50);
        h.assertTrue(ribbon.resolveActiveExpression() == CockroachExpression.YANDERE,
                "Jealous Ribbon shows YANDERE expression");
        ribbon.setJealousy(0);

        // 3. 摸头 / 抱飞 -> BLUSH
        ribbon.playEmote(CockroachEmote.PET_NUZZLE, 40);
        h.assertTrue(ribbon.resolveActiveExpression() == CockroachExpression.BLUSH,
                "Petting Ribbon shows BLUSH expression");
        ribbon.clearEmote();

        // 4. 惊吓 / 粘板 -> PANIC
        ribbon.playEmote(CockroachEmote.STARTLE, 40);
        h.assertTrue(ribbon.resolveActiveExpression() == CockroachExpression.PANIC,
                "Startled Ribbon shows PANIC expression");
        ribbon.clearEmote();

        // 5. 绝境救援落地后怕 -> TEARY
        h.assertTrue(ribbon.catchPlayerInMidAirRescue(h.getLevel(), player, false),
                "Rescue catch succeeds");
        player.stopRiding();
        h.assertTrue(ribbon.isRescueAftermath() && ribbon.resolveActiveExpression() == CockroachExpression.TEARY,
                "Post-rescue aftermath shows TEARY expression");

        // 6. 手动覆盖 & 恢复自动
        ribbon.setExpressionOverride(CockroachExpression.YANDERE, -1);
        h.assertTrue(ribbon.resolveActiveExpression() == CockroachExpression.YANDERE,
                "Manual expression override locks YANDERE");
        ribbon.clearExpressionOverride();
        h.assertTrue(ribbon.resolveActiveExpression() == CockroachExpression.TEARY,
                "Clearing override returns to automatic TEARY expression");

        // 7. 拍扁 / 晕眩 -> DIZZY
        ribbon.onSlappedBySlipper(player);
        h.assertTrue(ribbon.resolveActiveExpression() == CockroachExpression.DIZZY,
                "Squashed Ribbon shows DIZZY expression");
        h.succeed();
    }

    @GameTest(maxTicks = 60)
    public void ribbonLapPillowHealsBlushesAndTriggersCookiePout(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 4.5, 4.5);
        RoachFamilyController.resetCooldowns(player);

        CockroachEntity cookie = JREntities.COCKROACH.create(h.getLevel(), EntitySpawnReason.COMMAND);
        CockroachEntity ribbon = JREntities.COCKROACH.create(h.getLevel(), EntitySpawnReason.COMMAND);
        h.assertTrue(cookie != null && ribbon != null, "Sisters created");
        cookie.configureAsCookie();
        ribbon.configureAsRibbon();
        h.assertTrue(ribbon.getVisualScale() >= 1.49f && ribbon.getVisualHeight() > 2.2f && ribbon.getBbHeight() <= 1.96f,
                "Ribbon defaults to taller 1.50x visual scale with doorway-safe hitbox");
        h.assertTrue(Math.abs(cookie.getVisualScale() - 1.0f) < 0.01f,
                "Cookie keeps 1.0x default visual scale");
        cookie.tame(player);
        ribbon.tame(player);
        cookie.setTrust(100);
        ribbon.setTrust(100);
        cookie.setAffection(80);
        ribbon.setAffection(80);
        cookie.setPos(player.getX() - 1.5, player.getY(), player.getZ());
        ribbon.setPos(player.getX() + 0.8, player.getY(), player.getZ());
        h.getLevel().addFreshEntity(cookie);
        h.getLevel().addFreshEntity(ribbon);

        // 1. 曲奇拿着羊毛会触发曲奇反向膝枕（非绯缎膝枕），先下车后再测绯缎
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WHITE_WOOL));
        cookie.mobInteract(player, InteractionHand.MAIN_HAND);
        h.assertTrue(cookie.isRestingOnOwnerLap() && !cookie.isLapPillowActive() && player.getVehicle() == cookie,
                "Cookie starts reverse lap pillow on wool right-click");
        h.assertTrue(player.getItemInHand(InteractionHand.MAIN_HAND).is(Items.WHITE_WOOL),
                "Wool is not consumed when starting Cookie reverse lap pillow");
        player.stopRiding();
        ribbon.clearSpeech();
        cookie.clearSpeech();

        // 2. 绯缎拿着羊毛触发膝枕（不消耗羊毛）
        ribbon.mobInteract(player, InteractionHand.MAIN_HAND);
        h.assertTrue(ribbon.isLapPillowActive() && !ribbon.isCarryingPlayer() && player.getVehicle() == ribbon,
                "Tamed Ribbon starts lap pillow on wool right-click without carry-flight mode");
        h.assertTrue(player.getItemInHand(InteractionHand.MAIN_HAND).is(Items.WHITE_WOOL),
                "Wool is not consumed when starting lap pillow");
        h.assertTrue("animation.roach_ribbon.lap_pillow".equals(ribbon.resolveActiveAnimationName(false)),
                "Lap pillow resolves to animation.roach_ribbon.lap_pillow");
        h.assertTrue(ribbon.resolveActiveExpression() == CockroachExpression.BLUSH,
                "Ribbon blushes during lap pillow");
        h.assertTrue(ribbon.isSpeaking(), "Ribbon speaks lap pillow start bubble");

        // 3. 等待 42 tick 验证回血 + 生命恢复 + 曲奇跑来嘟嘴冒泡 + 空格撒娇蹭蹭
        player.setHealth(12.0f);
        h.runAfterDelay(42, () -> {
            h.assertTrue(player.getHealth() > 12.0f && player.hasEffect(MobEffects.REGENERATION),
                    "Lap pillow heals player and applies Regeneration");
            h.assertTrue(cookie.isSpeaking(), "Cookie speaks cute pouting bubble next to Ribbon");

            // 空格撒娇蹭蹭
            float hpBeforeSnuggle = player.getHealth();
            ribbon.clearSpeech();
            player.setLastClientInput(new Input(false, false, false, false, true, false, false));
            h.runAfterDelay(2, () -> {
                player.setLastClientInput(Input.EMPTY);
                h.assertTrue(player.getHealth() > hpBeforeSnuggle || player.getHealth() >= player.getMaxHealth(),
                        "Snuggling on lap heals player");
                h.assertTrue(ribbon.isSpeaking(), "Ribbon reacts with flustered snuggle bubble");

                // 4. 起身退出：绯缎保持坐姿并说告别气泡
                ribbon.clearSpeech();
                player.stopRiding();
                h.assertTrue(!ribbon.isLapPillowActive() && ribbon.isOrderedToSit(),
                        "Dismount ends lap pillow and leaves Ribbon seated");
                h.assertTrue(ribbon.isSpeaking(), "Ribbon speaks lap pillow end bubble");

                // 5. 坐姿二次蹲摸进入膝枕
                player.setShiftKeyDown(true);
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                ribbon.mobInteract(player, InteractionHand.MAIN_HAND);
                h.assertTrue(ribbon.getEmote() == CockroachEmote.PET_NUZZLE && !ribbon.isLapPillowActive(),
                        "First sneak-pat triggers PET_NUZZLE");
                ribbon.mobInteract(player, InteractionHand.MAIN_HAND);
                h.assertTrue(ribbon.isLapPillowActive(),
                        "Second sneak-pat on sitting Ribbon invites player onto lap pillow");
                h.succeed();
            });
        });
    }

    @GameTest(maxTicks = 60)
    public void cookieReverseLapPillowPetsHealsAndTriggersRibbonBlush(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 4.5, 4.5);
        RoachFamilyController.resetCooldowns(player);

        CockroachEntity cookie = JREntities.COCKROACH.create(h.getLevel(), EntitySpawnReason.COMMAND);
        CockroachEntity ribbon = JREntities.COCKROACH.create(h.getLevel(), EntitySpawnReason.COMMAND);
        h.assertTrue(cookie != null && ribbon != null, "Sisters created");
        cookie.configureAsCookie();
        ribbon.configureAsRibbon();
        cookie.tame(player);
        ribbon.tame(player);
        cookie.setTrust(100);
        ribbon.setTrust(100);
        cookie.setAffection(80);
        ribbon.setAffection(80);
        cookie.setPos(player.getX() - 0.8, player.getY(), player.getZ());
        ribbon.setPos(player.getX() + 1.5, player.getY(), player.getZ());
        h.getLevel().addFreshEntity(cookie);
        h.getLevel().addFreshEntity(ribbon);

        // 1. 羊毛右键曲奇 -> 反向膝枕（不消耗羊毛 + BLUSH + 气泡）
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WHITE_WOOL));
        cookie.mobInteract(player, InteractionHand.MAIN_HAND);
        h.assertTrue(cookie.isRestingOnOwnerLap() && !cookie.isCarryingPlayer() && player.getVehicle() == cookie,
                "Tamed Cookie rests on player's lap on wool right-click");
        h.assertTrue(player.getItemInHand(InteractionHand.MAIN_HAND).is(Items.WHITE_WOOL),
                "Wool is not consumed");
        h.assertTrue(cookie.resolveActiveExpression() == CockroachExpression.BLUSH,
                "Cookie blushes while resting on player's lap");
        h.assertTrue(cookie.isSpeaking(), "Cookie speaks reverse lap start bubble");

        // 2. 等待 42 tick 验证回血 + 绯缎脸红傲娇联动 + 空格摸头顺毛
        player.setHealth(12.0f);
        h.runAfterDelay(42, () -> {
            h.assertTrue(player.getHealth() > 12.0f && player.hasEffect(MobEffects.REGENERATION),
                    "Cookie reverse lap heals player and applies Regeneration");
            h.assertTrue(ribbon.isSpeaking() && ribbon.resolveActiveExpression() == CockroachExpression.BLUSH,
                    "Ribbon blushes and speaks tsundere reaction next to Cookie");

            float hpBeforePet = player.getHealth();
            cookie.clearSpeech();
            player.setLastClientInput(new Input(false, false, false, false, true, false, false));
            h.runAfterDelay(2, () -> {
                player.setLastClientInput(Input.EMPTY);
                h.assertTrue(cookie.getLapPetTicks() > 0, "Spacebar triggers gentle lap head-pat animation window");
                h.assertTrue(player.getHealth() > hpBeforePet || player.getHealth() >= player.getMaxHealth(),
                        "Petting Cookie on lap heals player");
                h.assertTrue(cookie.isSpeaking(), "Cookie purrs with overhead bubble when patted");

                // 3. 下车恢复坐姿，并测试坐姿二连摸头重新进入曲奇反向膝枕
                cookie.clearSpeech();
                player.stopRiding();
                h.assertTrue(!cookie.isRestingOnOwnerLap() && cookie.isOrderedToSit(),
                        "Dismount ends Cookie reverse lap and leaves Cookie seated");
                h.assertTrue(cookie.isSpeaking(), "Cookie speaks end bubble");

                player.setShiftKeyDown(true);
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                cookie.mobInteract(player, InteractionHand.MAIN_HAND);
                h.assertTrue(cookie.getEmote() == CockroachEmote.PET_NUZZLE && !cookie.isRestingOnOwnerLap(),
                        "First sneak-pat triggers PET_NUZZLE on Cookie");
                cookie.mobInteract(player, InteractionHand.MAIN_HAND);
                h.assertTrue(cookie.isRestingOnOwnerLap(),
                        "Second sneak-pat on sitting Cookie starts reverse lap pillow");
                h.succeed();
            });
        });
    }

    @GameTest(maxTicks = 40)
    public void cuddleBedRespectsEastWestFacing(GameTestHelper h) {
        BlockPos bedPos = h.absolutePos(new BlockPos(4, 2, 4));
        h.getLevel().setBlockAndUpdate(bedPos, Blocks.RED_BED.defaultBlockState()
                .setValue(BedBlock.FACING, Direction.EAST));

        CockroachEntity cookie = JREntities.COCKROACH.create(h.getLevel(), EntitySpawnReason.COMMAND);
        CockroachEntity ribbon = JREntities.COCKROACH.create(h.getLevel(), EntitySpawnReason.COMMAND);
        h.assertTrue(cookie != null && ribbon != null, "Sisters created");
        cookie.configureAsCookie();
        ribbon.configureAsRibbon();
        h.getLevel().addFreshEntity(cookie);
        h.getLevel().addFreshEntity(ribbon);

        cookie.enterCuddleBed(bedPos, -1, 40);
        ribbon.enterCuddleBed(bedPos, 1, 40);

        // EAST 床的左右法向量是 Z 轴（NORTH/SOUTH），姐妹俩应当分布在床两侧的 Z 轴上且 X 坐标一致
        h.assertTrue(Math.abs(cookie.getZ() - ribbon.getZ()) > 1.2,
                "East-facing bed places sisters on opposite Z sides");
        h.assertTrue(Math.abs(cookie.getX() - ribbon.getX()) < 0.05,
                "East-facing bed aligns both sisters along the same X coordinate");
        h.assertTrue(Math.abs(cookie.getYRot() - Direction.WEST.toYRot()) < 1.0f,
                "East-facing bed aligns sister yaw with bed occupant");
        h.succeed();
    }

    @GameTest(maxTicks = 40)
    public void sneakHeadPatDoesNotHideInAdjacentChestAndChestInviteWorks(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 4.5, 4.5);
        BlockPos chestPos = h.absolutePos(new BlockPos(5, 2, 4));
        h.getLevel().setBlockAndUpdate(chestPos, Blocks.CHEST.defaultBlockState()
                .setValue(ChestBlock.FACING, Direction.WEST)
                .setValue(ChestBlock.TYPE, ChestType.SINGLE));

        CockroachEntity cookie = JREntities.COCKROACH.create(h.getLevel(), EntitySpawnReason.COMMAND);
        h.assertTrue(cookie != null, "Cookie created");
        cookie.configureAsCookie();
        cookie.tame(player);
        cookie.setTrust(100);
        cookie.setAffection(80);
        cookie.setPos(chestPos.getX() - 0.5, chestPos.getY(), chestPos.getZ() + 0.5);
        h.getLevel().addFreshEntity(cookie);

        // 1. 紧挨着箱子潜行空手摸头 -> 只触发 PET_NUZZLE，绝不误钻进箱子！
        player.setShiftKeyDown(true);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        cookie.mobInteract(player, InteractionHand.MAIN_HAND);
        h.assertTrue(!cookie.isInChest() && cookie.getEmote() == CockroachEmote.PET_NUZZLE,
                "Sneak empty-hand pat next to a chest must pat instead of stuffing roach into chest");

        // 2. 潜行空手右键空箱子 -> 主动邀请站立的驯服蟑螂娘钻入箱子猫窝
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(chestPos), Direction.WEST, chestPos, false);
        InteractionResult res = ChestRoachController.onUseBlock(player, h.getLevel(), InteractionHand.MAIN_HAND, hit);
        h.assertTrue(res == InteractionResult.SUCCESS && cookie.isInChest(),
                "Sneak empty-hand right-click on empty chest invites nearby tamed Cookie inside");
        h.succeed();
    }

    @GameTest(maxTicks = 40)
    public void flowerGiftEatCareSnackFeedHungryAndAscarisCrossover(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 4.5, 4.5);
        RoachFamilyController.resetCooldowns(player);

        CockroachEntity cookie = JREntities.COCKROACH.create(h.getLevel(), EntitySpawnReason.COMMAND);
        CockroachEntity ribbon = JREntities.COCKROACH.create(h.getLevel(), EntitySpawnReason.COMMAND);
        h.assertTrue(cookie != null && ribbon != null, "Sisters created");
        cookie.configureAsCookie();
        ribbon.configureAsRibbon();
        cookie.tame(player);
        ribbon.tame(player);
        cookie.setTrust(100);
        ribbon.setTrust(100);
        cookie.setAffection(80);
        ribbon.setAffection(80);
        cookie.setPos(player.getX() - 1.0, player.getY(), player.getZ());
        ribbon.setPos(player.getX() + 1.0, player.getY(), player.getZ());
        h.getLevel().addFreshEntity(cookie);
        h.getLevel().addFreshEntity(ribbon);

        // 1. 送花双向奔赴
        int affBefore = cookie.getAffection();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.POPPY, 1));
        cookie.mobInteract(player, InteractionHand.MAIN_HAND);
        h.assertTrue(player.getItemInHand(InteractionHand.MAIN_HAND).isEmpty(), "Flower is consumed in survival");
        h.assertTrue(cookie.getAffection() >= affBefore + 15 && cookie.resolveActiveExpression() == CockroachExpression.BLUSH,
                "Flower gift raises affection and makes Cookie blush");
        h.assertTrue(cookie.isSpeaking(), "Cookie speaks flower gift bubble");

        // 2. 吃掉姐妹专属命名食物双向闭环
        cookie.clearSpeech();
        ribbon.clearSpeech();
        ItemStack namedCookie = new ItemStack(Items.COOKIE);
        namedCookie.set(DataComponents.CUSTOM_NAME, Component.literal("§6曲奇偷偷留给你的饼干"));
        RoachFamilyController.onPlayerFinishedEating(player, namedCookie);
        h.assertTrue(cookie.isSpeaking() && player.hasEffect(MobEffects.REGENERATION),
                "Eating Cookie's named snack makes Cookie react happily and grants Regeneration");

        ItemStack namedPotato = new ItemStack(Items.BAKED_POTATO);
        namedPotato.set(DataComponents.CUSTOM_NAME, Component.literal("§d绯缎嘴硬留下的烤土豆"));
        RoachFamilyController.onPlayerFinishedEating(player, namedPotato);
        h.assertTrue(ribbon.isSpeaking() && ribbon.resolveActiveExpression() == CockroachExpression.BLUSH,
                "Eating Ribbon's named snack makes Ribbon blush and react");

        // 3. 饥饿主人主动投喂
        cookie.clearSpeech();
        player.getFoodData().setFoodLevel(10);
        boolean fed = RoachFamilyController.tryFeedHungryOwner(player);
        h.assertTrue(fed && player.getFoodData().getFoodLevel() > 10 && cookie.isSpeaking(),
                "Cookie rushes to feed hungry owner");

        // 4. 《病娇蛔虫娘》跨界吃醋彩蛋
        cookie.clearSpeech();
        ribbon.clearSpeech();
        int jealousyBefore = cookie.getJealousy();
        int crossCount = RoachFamilyController.tryAscarisCrossover(player, true);
        h.assertTrue(crossCount == 2 && cookie.getJealousy() > jealousyBefore && cookie.isSpeaking(),
                "Ascaris crossover triggers jealousy dialogue across both sisters");
        h.succeed();
    }

    @GameTest(maxTicks = 40)
    public void yandereWingLockTightensOnStruggleAndMeltsOnGentleCalm(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 4.5, 4.5);
        RoachFamilyController.resetCooldowns(player);

        CockroachEntity cookie = JREntities.COCKROACH.create(h.getLevel(), EntitySpawnReason.COMMAND);
        CockroachEntity ribbon = JREntities.COCKROACH.create(h.getLevel(), EntitySpawnReason.COMMAND);
        h.assertTrue(cookie != null && ribbon != null, "Sisters created");
        cookie.configureAsCookie();
        ribbon.configureAsRibbon();
        cookie.tame(player);
        ribbon.tame(player);
        cookie.setTrust(100);
        ribbon.setTrust(100);
        cookie.setAffection(120);
        ribbon.setAffection(120);
        cookie.setJealousy(80);
        ribbon.setJealousy(80);
        cookie.setPos(player.getX() - 1.5, player.getY(), player.getZ());
        ribbon.setPos(player.getX() + 1.5, player.getY(), player.getZ());
        h.getLevel().addFreshEntity(cookie);
        h.getLevel().addFreshEntity(ribbon);

        // 1. 启动绯缎双翼锁怀 + 曲奇左右夹击
        h.assertTrue(ribbon.startYandereLock(h.getLevel(), player), "Wing lock starts");
        h.assertTrue(ribbon.isYandereLocking(player) && ribbon.resolveActiveExpression() == CockroachExpression.YANDERE,
                "Ribbon locks player with YANDERE expression");
        h.assertTrue("animation.roach_ribbon.yandere_pounce".equals(ribbon.resolveActiveAnimationName(false)),
                "Ribbon opens wing lock with explosive yandere_pounce animation");
        h.assertTrue(cookie.resolveActiveExpression() == CockroachExpression.YANDERE
                        && "animation.roach_cookie.yandere_pounce".equals(cookie.resolveActiveAnimationName(false)),
                "Cookie pincer joins with YANDERE expression and yandere_pounce animation");

        // 2. 挣扎 2 次：越抱越紧，仍未挣脱
        ribbon.struggleYandereLockStep(h.getLevel(), player);
        ribbon.struggleYandereLockStep(h.getLevel(), player);
        h.assertTrue(ribbon.isYandereLocking(player) && ribbon.getYandereLockStruggles() == 2,
                "First struggles tighten the lock instead of freeing player");

        // 3. 温柔安抚 2 次：融化成泪眼并大幅降醋意 + 回血
        player.setHealth(14.0f);
        int jealousBefore = ribbon.getJealousy();
        ribbon.calmYandereLockStep(h.getLevel(), player, false);
        h.assertTrue(ribbon.isYandereLocking(player) && ribbon.getYandereLockCalms() == 1,
                "First calm softens lock without instant release");
        h.assertTrue("animation.roach_ribbon.yandere_lock_idle".equals(ribbon.resolveActiveAnimationName(false)),
                "Softened lock plays pulsing yandere_lock_idle animation");
        ribbon.calmYandereLockStep(h.getLevel(), player, false);
        h.assertTrue(!ribbon.isYandereLocking(player), "Second calm melts and releases lock");
        h.assertTrue(ribbon.getJealousy() < jealousBefore && ribbon.resolveActiveExpression() == CockroachExpression.TEARY,
                "Melting drops jealousy and switches Ribbon to TEARY expression");
        h.assertTrue("animation.roach_ribbon.yandere_melt".equals(ribbon.resolveActiveAnimationName(false)),
                "Melting plays yandere_melt animation");
        h.assertTrue(player.getHealth() > 14.0f && player.hasEffect(MobEffects.REGENERATION),
                "Gentle calm heals player");

        // 4. 另测硬挣扎 4 次触发暴走高空抛下（室内净空不足时也会安全脱身）
        ribbon.resetYandereCooldowns();
        h.assertTrue(ribbon.startYandereLock(h.getLevel(), player), "Wing lock restarts for struggle test");
        for (int i = 0; i < 4; i++) {
            ribbon.struggleYandereLockStep(h.getLevel(), player);
        }
        h.assertTrue(!ribbon.isYandereLocking(player), "4th struggle guarantees safe release");
        if (ribbon.isYandereSkyDropping(player)) {
            player.stopRiding();
        }
        h.succeed();
    }

    @GameTest(maxTicks = 200)
    public void yandereSkyDropClimbsDropsAndCatchesBeforeImpact(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 4.5, 4.5);
        RoachFamilyController.resetCooldowns(player);
        // 清空头顶 3×3 垂直净空确保室外无障碍
        for (int dx = 3; dx <= 5; dx++) {
            for (int dz = 3; dz <= 5; dz++) {
                for (int dy = 2; dy <= 46; dy++) {
                    h.getLevel().setBlockAndUpdate(h.absolutePos(new BlockPos(dx, dy, dz)), Blocks.AIR.defaultBlockState());
                }
            }
        }

        CockroachEntity ribbon = JREntities.COCKROACH.create(h.getLevel(), EntitySpawnReason.COMMAND);
        h.assertTrue(ribbon != null, "Ribbon created");
        ribbon.configureAsRibbon();
        ribbon.tame(player);
        ribbon.setTrust(100);
        ribbon.setAffection(120);
        ribbon.setJealousy(85);
        ribbon.setPos(player.getX() + 0.8, player.getY(), player.getZ());
        h.getLevel().addFreshEntity(ribbon);

        h.assertTrue(ribbon.startYandereLock(h.getLevel(), player), "Wing lock starts");
        for (int i = 0; i < 3; i++) {
            ribbon.struggleYandereLockStep(h.getLevel(), player);
        }
        // 模拟真实玩家在第 4 次按住 [Shift] 挣扎的同时被强行抱起升空
        player.setShiftKeyDown(true);
        player.setLastClientInput(new Input(false, false, false, false, false, true, false));
        ribbon.struggleYandereLockStep(h.getLevel(), player);
        h.assertTrue(!ribbon.isYandereLocking(player)
                        && ribbon.getYandereSkyDropStage() == CockroachEntity.SKY_DROP_ASCENDING
                        && player.getVehicle() == ribbon,
                "4th struggle launches sky-drop ascent with player carried");
        h.assertTrue(ribbon.isYandereSkyDropAscending() && player.getVehicle() == ribbon,
                "Sky-drop ascent locks riding state");
        h.assertTrue(!playerWantsToStopRiding(player),
                "Sky-drop ascent blocks vanilla Shift dismount");
        h.assertTrue(ribbon.resolveActiveExpression() == CockroachExpression.YANDERE,
                "Ascending sky-drop shows YANDERE expression");

        // 等待拉升松手 -> 悬停 -> 俯冲反悔接住 -> 落地崩溃道歉
        double startY = player.getY();
        float startHp = player.getHealth();
        int[] flags = new int[3]; // [sawDropped, sawCatch, done]
        for (int t = 1; t <= 185; t++) {
            final int tick = t;
            h.runAfterDelay(tick, () -> {
                if (flags[2] != 0) return;
                int stage = ribbon.getYandereSkyDropStage();
                if (stage == CockroachEntity.SKY_DROP_ASCENDING && (tick == 4 || tick == 6 || tick == 8)) {
                    player.setShiftKeyDown(true);
                    player.setLastClientInput(new Input(false, false, false, false, false, true, false));
                    h.assertTrue(player.getVehicle() == ribbon && !playerWantsToStopRiding(player),
                            "Holding or tapping Shift early during ascent cannot escape sky-drop");
                } else if (stage == CockroachEntity.SKY_DROP_ASCENDING && (tick == 5 || tick == 7)) {
                    player.setShiftKeyDown(false);
                    player.setLastClientInput(Input.EMPTY);
                } else if (stage == CockroachEntity.SKY_DROP_ASCENDING && tick == 9) {
                    player.setShiftKeyDown(false);
                    player.setLastClientInput(Input.EMPTY);
                }
                if (stage == CockroachEntity.SKY_DROP_DROPPED) {
                    flags[0] = 1;
                    h.assertTrue(!player.isPassenger() && player.getY() > startY + 24.0,
                            "Ribbon releases player high in the air");
                    h.assertTrue(!player.hasEffect(MobEffects.SLOW_FALLING),
                            "Dropped player enters true free-fall without SLOW_FALLING");
                } else if (stage == CockroachEntity.SKY_DROP_DIVING_CATCH) {
                    flags[1] = 1;
                    h.assertTrue(ribbon.resolveActiveExpression() == CockroachExpression.PANIC,
                            "Ribbon panics when regretting drop");
                } else if (flags[0] == 1 && stage == CockroachEntity.SKY_DROP_NONE && ribbon.isCarryingPlayer()) {
                    h.assertTrue(flags[1] == 1, "SKY_DROP_DIVING_CATCH ran before catch completion");
                    h.assertTrue(player.getHealth() >= startHp, "Player caught with zero fall damage");
                    player.setLastClientInput(Input.EMPTY);
                    player.setShiftKeyDown(false);
                    player.stopRiding();
                    h.assertTrue(ribbon.isRescueAftermath() && ribbon.getJealousy() < 85,
                            "Landing enters apologetic trembling aftermath with lower jealousy");
                    h.assertTrue(ribbon.isSpeaking() && ribbon.getSpeechText().contains("对不起"),
                            "Ribbon speaks tearful apology line after catch");
                    flags[2] = 1;
                    h.succeed();
                } else if (tick == 180) {
                    h.fail("Sky-drop did not complete expected drop -> catch sequence (sawDropped="
                            + flags[0] + ", sawCatch=" + flags[1] + ", stage=" + stage + ")");
                }
            });
        }
    }

    @GameTest(maxTicks = 40)
    public void yandereAnywhereChestAmbushPopsCookieFromEmptyChest(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 4.5, 4.5);
        BlockPos emptyChest = h.absolutePos(new BlockPos(6, 2, 4));
        h.getLevel().setBlockAndUpdate(emptyChest, Blocks.CHEST.defaultBlockState()
                .setValue(ChestBlock.FACING, Direction.WEST)
                .setValue(ChestBlock.TYPE, ChestType.SINGLE));

        CockroachEntity cookie = JREntities.COCKROACH.create(h.getLevel(), EntitySpawnReason.COMMAND);
        h.assertTrue(cookie != null, "Cookie created");
        cookie.configureAsCookie();
        cookie.tame(player);
        cookie.setTrust(100);
        cookie.setAffection(120);
        cookie.setJealousy(70);
        cookie.setPos(player.getX() - 3.0, player.getY(), player.getZ());
        h.getLevel().addFreshEntity(cookie);

        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(emptyChest), Direction.WEST, emptyChest, false);
        InteractionResult first = ChestRoachController.onUseBlock(player, h.getLevel(), InteractionHand.MAIN_HAND, hit);
        h.assertTrue(first == InteractionResult.SUCCESS && cookie.resolveActiveExpression() == CockroachExpression.YANDERE,
                "High-jealousy Cookie ambushes player from empty chest");
        h.assertTrue(cookie.isSpeaking() && cookie.distanceToSqr(Vec3.atCenterOf(emptyChest)) < 3.0,
                "Ambushing Cookie teleports to the opened chest and speaks");

        // 第二次开箱受冷却保护正常放行
        InteractionResult second = ChestRoachController.onUseBlock(player, h.getLevel(), InteractionHand.MAIN_HAND, hit);
        h.assertTrue(second == InteractionResult.PASS, "Second click opens chest normally during ambush cooldown");
        h.succeed();
    }

    @GameTest(maxTicks = 60)
    public void yandereBehindStareSnapsToInnocentWhenPlayerTurnsAround(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 4.5, 4.5);
        player.setYRot(0.0f);
        player.setXRot(0.0f);

        CockroachEntity cookie = JREntities.COCKROACH.create(h.getLevel(), EntitySpawnReason.COMMAND);
        h.assertTrue(cookie != null, "Cookie created");
        cookie.configureAsCookie();
        cookie.tame(player);
        cookie.setTrust(100);
        cookie.setAffection(120);
        cookie.setJealousy(75);
        cookie.setPos(player.getX() - 2.5, player.getY(), player.getZ() - 2.5);
        h.getLevel().addFreshEntity(cookie);

        h.assertTrue(cookie.startBehindStare(h.getLevel(), player), "Behind stare activates");
        h.assertTrue(cookie.isBehindStaring() && cookie.resolveActiveExpression() == CockroachExpression.YANDERE,
                "Behind-staring Cookie displays YANDERE expression");
        h.assertTrue("animation.roach_cookie.yandere_stare".equals(cookie.resolveActiveAnimationName(false)),
                "Behind-staring Cookie plays eerie yandere_stare animation");

        // 等待 10 tick 后转头直视背后曲奇 -> 16 tick 黑化停留后秒切 BLUSH 装乖！
        h.runAfterDelay(10, () -> {
            player.setYRot(180.0f);
            player.setXRot(0.0f);
            h.runAfterDelay(22, () -> {
                h.assertTrue(!cookie.isBehindStaring() && cookie.resolveActiveExpression() == CockroachExpression.BLUSH,
                        "Cookie snaps to BLUSH innocent smile after being caught staring");
                h.assertTrue(cookie.isSpeaking(), "Cookie speaks innocent excuse bubble");
                h.succeed();
            });
        });
    }

    @GameTest(maxTicks = 40)
    public void yandereBedsideStareSnapsInnocentOnWakeAndShovesRivalHard(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 4.5, 4.5);
        RoachFamilyController.resetCooldowns(player);
        BlockPos bedPos = h.absolutePos(new BlockPos(4, 2, 4));
        h.getLevel().setBlockAndUpdate(bedPos, Blocks.RED_BED.defaultBlockState()
                .setValue(BedBlock.FACING, Direction.SOUTH));

        CockroachEntity cookie = JREntities.COCKROACH.create(h.getLevel(), EntitySpawnReason.COMMAND);
        CockroachEntity ribbon = JREntities.COCKROACH.create(h.getLevel(), EntitySpawnReason.COMMAND);
        Cat cat = EntityType.CAT.create(h.getLevel(), EntitySpawnReason.COMMAND);
        h.assertTrue(cookie != null && ribbon != null && cat != null, "Entities created");
        cookie.configureAsCookie();
        ribbon.configureAsRibbon();
        cookie.tame(player);
        ribbon.tame(player);
        cookie.setTrust(100);
        ribbon.setTrust(100);
        cookie.setAffection(120);
        ribbon.setAffection(120);
        cookie.setJealousy(50);
        ribbon.setJealousy(50);
        cookie.setHomePos(bedPos);
        ribbon.setHomePos(bedPos);
        cookie.setPos(player.getX() - 1.0, player.getY(), player.getZ());
        ribbon.setPos(player.getX() + 1.0, player.getY(), player.getZ());
        cat.setPos(player.getX(), player.getY(), player.getZ() + 2.0);
        h.getLevel().addFreshEntity(cookie);
        h.getLevel().addFreshEntity(ribbon);
        h.getLevel().addFreshEntity(cat);

        // 1. 高醋意睡觉 -> 进入病娇床边凝视（保持 YANDERE 不扣醋意）
        int cuddlers = RoachFamilyController.handlePlayerStartSleeping(player, bedPos);
        h.assertTrue(cuddlers == 2 && cookie.isBedYandereStaring() && ribbon.isBedYandereStaring(),
                "Jealous sisters enter yandere bedside stare mode");
        h.assertTrue(cookie.resolveActiveExpression() == CockroachExpression.YANDERE
                        && ribbon.resolveActiveExpression() == CockroachExpression.YANDERE,
                "Bedside stare overrides cuddle BLUSH with YANDERE expression");
        h.assertTrue(cookie.getJealousy() == 50 && ribbon.getJealousy() == 50,
                "Bedside stare preserves jealousy instead of clearing it");

        // 2. 醒来 -> 秒装乖递早安曲奇并降醋意
        h.assertTrue(RoachFamilyController.handlePlayerStopSleeping(player, bedPos), "Waking exits bedside stare");
        h.assertTrue(!cookie.isBedYandereStaring() && cookie.getJealousy() < 50 && cookie.isSpeaking(),
                "Waking snaps back to innocent morning greeting and lowers jealousy");

        // 3. 强力驱赶情敌：0 伤害 + 大幅击退
        float catHp = cat.getHealth();
        RoachFamilyController.resetCooldowns(player);
        ribbon.setJealousy(20);
        cookie.setJealousy(20);
        int jCount = RoachFamilyController.handleJealousyOnOtherEntity(player, cat);
        h.assertTrue(jCount == 2 && cat.getHealth() == catHp, "Hard shove deals zero damage to other pet");
        h.assertTrue(cat.getDeltaMovement().horizontalDistance() > 0.8,
                "Ribbon forcefully shoves rival mob away instead of tiny nudge");
        h.succeed();
    }
}
