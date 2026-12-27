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
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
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
import org.cneko.justarod.roach.CockroachEntity;
import org.cneko.justarod.roach.CockroachPoseState;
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
        h.assertTrue("animation.roach_ribbon.wing_flutter".equals(ribbon.resolveActiveAnimationName(false)),
                "Ribbon plays wing_flutter animation during jumpscare");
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
        cookie.setPos(player.getX() - 1.5, player.getY(), player.getZ());
        ribbon.setPos(player.getX() + 1.5, player.getY(), player.getZ());
        h.getLevel().addFreshEntity(cookie);
        h.getLevel().addFreshEntity(ribbon);

        h.assertTrue(!cookie.startFlying(player.position().add(0, 3, 0), 40) && !cookie.isFlying(),
                "Cookie cannot enter true flight");
        h.assertTrue(ribbon.startFlying(player.position().add(0, 3.0, 0), 30) && ribbon.isFlying() && ribbon.isNoGravity(),
                "Ribbon enters true flight with no gravity");
        h.assertTrue("animation.roach_ribbon.wing_flutter".equals(ribbon.resolveActiveAnimationName(false)),
                "Ribbon plays wing_flutter while flying");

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
}
