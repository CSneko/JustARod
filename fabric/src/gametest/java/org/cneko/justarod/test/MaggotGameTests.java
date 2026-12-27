package org.cneko.justarod.test;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.cneko.justarod.block.JRBlocks;
import org.cneko.justarod.disassembly.BodyPart;
import org.cneko.justarod.disassembly.DisassemblyState;
import org.cneko.justarod.entity.JREntities;
import org.cneko.justarod.item.JRItems;
import org.cneko.justarod.maggot.LiveMaggotBowlItem;
import org.cneko.justarod.maggot.MaggotBackpackContainer;
import org.cneko.justarod.maggot.MaggotCookingController;
import org.cneko.justarod.maggot.MaggotCookingPotBlockEntity;
import org.cneko.justarod.maggot.MaggotCulinaryGacha;
import org.cneko.justarod.maggot.MaggotDishItem;
import org.cneko.justarod.maggot.MaggotEcologyController;
import org.cneko.justarod.maggot.MaggotEntity;
import org.cneko.justarod.maggot.MaggotFeastPlatterBlock;
import org.cneko.justarod.maggot.MaggotIncubatorBlock;
import org.cneko.justarod.maggot.MaggotIncubatorBlockEntity;
import org.cneko.justarod.maggot.MaggotEnergyCellBlock;
import org.cneko.justarod.maggot.MaggotEnergyCellBlockEntity;
import org.cneko.justarod.maggot.MaggotEnergyCellBlockItem;
import org.cneko.justarod.maggot.MaggotEnergyCellMenu;
import org.cneko.justarod.maggot.MaggotPoseState;
import org.cneko.justarod.maggot.MaggotReactorPortBlock;
import org.cneko.justarod.maggot.MaggotReactorPortBlockEntity;
import org.cneko.justarod.maggot.MaggotSwarmJarItem;
import org.cneko.justarod.maggot.MaggotThermoReactorBlock;
import org.cneko.justarod.maggot.MaggotThermoReactorBlockEntity;
import org.cneko.justarod.item.electric.ElectricRodItem;
import net.fabricmc.fabric.api.transfer.v1.context.ContainerItemContext;
import net.fabricmc.fabric.api.transfer.v1.item.base.SingleStackStorage;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import team.reborn.energy.api.EnergyStorage;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import org.cneko.justarod.effect.JREffects;

import java.util.List;
import java.util.UUID;

/**
 * 人工粉白蛆娘 × 野生灰白蛆娘双形态实机回归测试：
 * <ul>
 *   <li>双形态动画解析、属性差异、野生免疫中毒与洗香香除飞虫 + 蝴蝶结换装；</li>
 *   <li>全身 4 槽位活体贴贴（头顶/背后/左大腿/右大腿）+ 联动身体拆卸无头替身高度偏移；</li>
 *   <li>无菌医用清创（舔掉中毒并回血）+ 背后自动消化背包腐肉产出营养凝胶/蛆娘丝；</li>
 *   <li>恒温生态培养箱放卵投喂加速孵化出已驯服人工粉白蛆娘；</li>
 *   <li>保龄球打滚击飞僵尸与野生护卫飞虫反击。</li>
 * </ul>
 */
public class MaggotGameTests {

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
        return p;
    }

    @GameTest(maxTicks = 210)
    public void danceSpawnsTwoTemporaryPerformers(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 4.5, 2.5);
        player.setYRot(0);
        player.setXRot(90);
        var level = h.getLevel();
        var commands = level.getServer().getCommands();
        commands.performPrefixedCommand(player.createCommandSourceStack(), "maggot dance");
        var stage = player.getBoundingBox().inflate(4);
        List<MaggotEntity> pair = level.getEntitiesOfClass(MaggotEntity.class, stage, MaggotEntity::isDancing);
        h.assertTrue(pair.size() == 2 && pair.getFirst().isWild() != pair.getLast().isWild(),
                "Dance summons one of each variant");
        Vec3 a = pair.getFirst().position();
        Vec3 b = pair.getLast().position();
        h.assertTrue(Math.abs(a.z - b.z) < 0.01 && a.z > player.getZ() && Math.abs(a.x - b.x) > 1,
                "Dancers stand side by side in front even when looking straight down");
        commands.performPrefixedCommand(player.createCommandSourceStack(), "maggot dance");
        h.assertTrue(level.getEntitiesOfClass(MaggotEntity.class, stage, MaggotEntity::isDancing).size() == 2,
                "Repeated command cannot stack dancers");
        h.runAfterDelay(155, () -> {
            for (MaggotEntity dancer : pair) {
                h.assertTrue(dancer.isAlive() && !dancer.shouldBeSaved() && !dancer.isPushable(),
                        "Performers stay temporary and cannot be pushed");
                h.assertTrue(dancer.isSilent(), "Performers stay quiet for recording");
                h.assertTrue("animation.maggot.dance".equals(dancer.resolveActiveAnimationName(true)),
                        "Dance overrides locomotion for both models");
                h.assertTrue(dancer.getLookAngle().z < -0.99, "Both still face the camera");
            }
            h.assertTrue(a.distanceTo(pair.getFirst().position()) < 0.01 && b.distanceTo(pair.getLast().position()) < 0.01,
                    "Neither performer wandered off");
        });
        h.runAfterDelay(185, () -> {
            h.assertTrue(pair.stream().allMatch(MaggotEntity::isRemoved), "Both performers leave after the final pose");
            h.succeed();
        });
    }

    @GameTest(maxTicks = 80)
    public void wildTamingWashBeautyBowAndAnimationResolutionWork(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 4.5, 4.5);
        MaggotEntity wild = JREntities.MAGGOT.create(h.getLevel(), EntitySpawnReason.COMMAND);
        h.assertTrue(wild != null, "Maggot entity creates cleanly");
        wild.configureAsWild();
        wild.setPos(player.getX() + 1.5, player.getY(), player.getZ());
        h.getLevel().addFreshEntity(wild);

        h.assertTrue(wild.isWild(), "Configured as wild variant");
        h.assertTrue(wild.hasActiveFlies(), "Unwashed wild maggot has orbiting flies");
        h.assertTrue(wild.getMaxHealth() > 30.0f, "Wild maggot is tougher than artificial");
        h.assertTrue(wild.resolveActiveAnimationName(false).startsWith("animation.maggot_wild."),
                "Wild variant resolves maggot_wild animation namespace");

        // 潜行喂食建立信任直到驯服
        player.setShiftKeyDown(true);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.ROTTEN_FLESH, 5));
        wild.mobInteract(player, InteractionHand.MAIN_HAND);
        h.assertTrue(!wild.isTame() && wild.getTrust() > 0, "First treat builds trust gradually");
        wild.mobInteract(player, InteractionHand.MAIN_HAND);
        wild.mobInteract(player, InteractionHand.MAIN_HAND);
        h.assertTrue(wild.isTame() && wild.isOwnedBy(player), "Sneaky feeding tames wild maggot");

        // 海绵洗香香 -> 清洁度 100 且隐藏飞虫
        player.setShiftKeyDown(false);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SPONGE, 1));
        wild.mobInteract(player, InteractionHand.MAIN_HAND);
        h.assertTrue(wild.getCleanliness() == 100 && !wild.hasActiveFlies(), "Washing clears dirt and hides flies");

        // 戴上粉红蝴蝶结铃铛 -> 换装为人工粉白蛆娘并切换动画命名空间
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(JRItems.Companion.getMAGGOT_BEAUTY_BOW(), 1));
        wild.mobInteract(player, InteractionHand.MAIN_HAND);
        h.assertTrue(!wild.isWild(), "Beauty bow transforms washed wild maggot to artificial look");
        h.assertTrue(wild.resolveActiveAnimationName(false).startsWith("animation.maggot."),
                "Artificial variant resolves maggot animation namespace");
        h.succeed();
    }

    @GameTest(maxTicks = 80)
    public void fourSlotClingHeadlessOffsetMedicalDebridementAndGarbageDigestWork(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 4.5, 4.5);

        MaggotEntity[] maggots = new MaggotEntity[4];
        for (int i = 0; i < 4; i++) {
            MaggotEntity m = JREntities.MAGGOT.create(h.getLevel(), EntitySpawnReason.COMMAND);
            h.assertTrue(m != null, "Maggot #" + i + " created");
            m.configureAsArtificial();
            m.tame(player);
            m.setTrust(100);
            m.setPos(player.getX() + 1.0, player.getY(), player.getZ());
            h.getLevel().addFreshEntity(m);
            m.cycleClingOnOwner(h.getLevel(), player);
            maggots[i] = m;
        }

        h.assertTrue(maggots[0].getClingSlot() == MaggotEntity.CLING_HEAD, "1st maggot clings to head");
        h.assertTrue(maggots[1].getClingSlot() == MaggotEntity.CLING_BACK, "2nd maggot clings to back");
        h.assertTrue(maggots[2].getClingSlot() == MaggotEntity.CLING_LEFT_THIGH, "3rd maggot clings to left thigh");
        h.assertTrue(maggots[3].getClingSlot() == MaggotEntity.CLING_RIGHT_THIGH, "4th maggot clings to right thigh");
        h.assertTrue(MaggotEntity.findFirstFreeClingSlot(h.getLevel(), player) == MaggotEntity.CLING_NONE,
                "All 4 cling slots occupied");

        // 联动身体拆卸：无头状态时头顶蛆娘位置明显下沉坐到脖子上
        double normalHeadY = maggots[0].computeClingTransform(player, 1.0f).y();
        DisassemblyState.of(player).detached.put(BodyPart.HEAD, UUID.randomUUID());
        double headlessY = maggots[0].computeClingTransform(player, 1.0f).y();
        DisassemblyState.of(player).detached.remove(BodyPart.HEAD);
        h.assertTrue(headlessY < normalHeadY - 0.35, "Head cling lowers onto neck when player head is detached");

        // 无菌医用清创疗法：舔掉中毒效果并恢复生命
        player.addEffect(new MobEffectInstance(MobEffects.POISON, 200, 0));
        player.setHealth(10.0f);
        h.assertTrue(maggots[0].tryMedicalDebridement(h.getLevel(), player), "Medical debridement runs");
        h.assertTrue(!player.hasEffect(MobEffects.POISON), "Poison cleared by maggot therapy");
        h.assertTrue(player.getHealth() > 10.0f, "Health restored by maggot therapy");

        // 背后自动消化背包腐肉并产出凝胶或蛆娘丝（优先收进蛆娘自己的小背包，不再乱丢）
        player.getInventory().add(new ItemStack(Items.ROTTEN_FLESH, 4));
        maggots[1].tickAutoGarbageDigester(h.getLevel(), player);
        maggots[1].tickAutoGarbageDigester(h.getLevel(), player);
        maggots[1].tickAutoGarbageDigester(h.getLevel(), player);
        boolean produced = maggots[1].countBackpackItem(JRItems.Companion.getMAGGOT_NUTRIENT_GEL()) > 0
                || maggots[1].countBackpackItem(JRItems.Companion.getMAGGOT_SILK()) > 0;
        h.assertTrue(produced, "Back-clinging maggot digests rotten flesh into her small backpack");
        h.succeed();
    }

    @GameTest(maxTicks = 80)
    public void incubatorHatchesTamedArtificialMaggotAndBowlingRollKnocksZombie(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 2.5, 4.5);
        BlockPos incPos = h.absolutePos(new BlockPos(4, 2, 4));
        h.getLevel().setBlockAndUpdate(incPos, JRBlocks.MAGGOT_INCUBATOR.defaultBlockState());
        var be = h.getLevel().getBlockEntity(incPos);
        h.assertTrue(be instanceof MaggotIncubatorBlockEntity, "Incubator block entity exists");
        MaggotIncubatorBlockEntity incubator = (MaggotIncubatorBlockEntity) be;

        h.assertTrue(incubator.insertEgg(player), "Egg inserted into incubator");
        h.assertTrue(h.getLevel().getBlockState(incPos).getValue(MaggotIncubatorBlock.INCUBATING),
                "BlockState reflects incubating=true");
        incubator.boostIncubation(MaggotIncubatorBlockEntity.MAX_PROGRESS, player);

        List<MaggotEntity> hatched = h.getLevel().getEntitiesOfClass(MaggotEntity.class,
                player.getBoundingBox().inflate(8.0));
        h.assertTrue(!hatched.isEmpty(), "Incubator hatches a living Maggot-chan");
        MaggotEntity baby = hatched.getFirst();
        h.assertTrue(!baby.isWild() && baby.isTame() && baby.isOwnedBy(player),
                "Hatched artificial maggot is clean and pre-tamed to incubator owner");

        // 测试保龄球打滚击飞僵尸
        Zombie zombie = EntityType.ZOMBIE.create(h.getLevel(), EntitySpawnReason.COMMAND);
        h.assertTrue(zombie != null, "Zombie spawned");
        zombie.setPos(baby.getX() + 1.0, baby.getY(), baby.getZ());
        float hpBefore = zombie.getHealth();
        h.getLevel().addFreshEntity(zombie);
        baby.startBowlingRoll(new Vec3(0.6, 0, 0), 20);
        h.assertTrue(baby.getPoseState() == MaggotPoseState.ROLL, "Bowling roll enters ROLL pose");

        h.runAfterDelay(15, () -> {
            h.assertTrue(zombie.getHealth() < hpBefore, "Bowling roll damages undead zombie in its path");
            h.succeed();
        });
    }

    @GameTest(maxTicks = 80)
    public void bowlingRollClimbsOneBlockStepToHitHigherZombie(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 2.5, 4.5);
        // 在 x = 4..6 搭一个 1 格高的台阶平台，把僵尸放在台阶上
        for (int dx = 4; dx <= 6; dx++) {
            for (int dz = 3; dz <= 5; dz++) {
                h.getLevel().setBlockAndUpdate(h.absolutePos(new BlockPos(dx, 2, dz)), Blocks.STONE.defaultBlockState());
            }
        }
        MaggotEntity wild = JREntities.MAGGOT.create(h.getLevel(), EntitySpawnReason.COMMAND);
        h.assertTrue(wild != null, "Wild maggot created");
        wild.configureAsWild();
        wild.tame(player);
        wild.setTrust(100);
        Vec3 startPos = h.absoluteVec(new Vec3(3.1, 2.0, 4.5));
        wild.setPos(startPos.x, startPos.y, startPos.z);
        h.getLevel().addFreshEntity(wild);

        Zombie zombie = EntityType.ZOMBIE.create(h.getLevel(), EntitySpawnReason.COMMAND);
        h.assertTrue(zombie != null, "Zombie spawned on ledge");
        Vec3 ledgePos = h.absoluteVec(new Vec3(5.2, 3.0, 4.5));
        zombie.setPos(ledgePos.x, ledgePos.y, ledgePos.z);
        zombie.setNoAi(true);
        float hpBefore = zombie.getHealth();
        h.getLevel().addFreshEntity(zombie);

        // 向台阶方向发射保龄球翻滚，验证能顺利爬上 1 格台阶并撞到高处僵尸
        wild.startBowlingRoll(new Vec3(0.55, 0, 0), 26);

        h.runAfterDelay(24, () -> {
            h.assertTrue(wild.getY() >= startPos.y + 0.85,
                    "Maggot climbed up the 1-block step during attack roll (y=" + wild.getY() + ", start=" + startPos.y + ")");
            h.assertTrue(zombie.getHealth() < hpBefore,
                    "Maggot hit the zombie on the 1-block ledge without getting stuck");
            h.succeed();
        });
    }

    @GameTest(maxTicks = 160)
    public void zombieKillConversionAndPseudoPupationContrastWork(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 2.5, 4.5);
        MaggotEntity wild = JREntities.MAGGOT.create(h.getLevel(), EntitySpawnReason.COMMAND);
        h.assertTrue(wild != null, "Wild maggot created");
        wild.configureAsWild();
        wild.tame(player);
        wild.setTrust(100);
        wild.setHunger(30);
        Vec3 mPos = h.absoluteVec(new Vec3(3.0, 2.0, 4.5));
        wild.setPos(mPos.x, mPos.y, mPos.z);
        h.getLevel().addFreshEntity(wild);

        // 放一只残血僵尸，保龄球啃死后应直接转化为骷髅且蛆娘饱食度拉满
        Zombie zombie = EntityType.ZOMBIE.create(h.getLevel(), EntitySpawnReason.COMMAND);
        h.assertTrue(zombie != null, "Zombie created");
        zombie.setNoAi(true);
        zombie.setHealth(3.0f);
        zombie.setPos(mPos.x + 1.2, mPos.y, mPos.z);
        h.getLevel().addFreshEntity(zombie);

        wild.startBowlingRoll(new Vec3(0.6, 0, 0), 18);

        h.runAfterDelay(15, () -> {
            List<Skeleton> skels = h.getLevel().getEntitiesOfClass(Skeleton.class, wild.getBoundingBox().inflate(5.0));
            h.assertTrue(!skels.isEmpty(), "Lethal maggot roll strips zombie meat into a trembling skeleton");
            h.assertTrue(wild.getHunger() == 100, "Devouring zombie fills maggot hunger to 100");

            // 验证假结茧 -> 破茧扑腾翅膀 -> 摔倒收尾三段演出
            wild.startPseudoPupation(h.getLevel());
            h.assertTrue(wild.getMoodState() == MaggotEntity.MOOD_PUPATING, "Pupation starts in MOOD_PUPATING");
        });

        h.runAfterDelay(75, () -> {
            h.assertTrue(wild.getMoodState() == MaggotEntity.MOOD_WING_FAIL,
                    "Mid-pupation switches to MOOD_WING_FAIL wing delusion");
        });

        h.runAfterDelay(138, () -> {
            h.assertTrue(wild.getMoodState() == MaggotEntity.MOOD_NORMAL,
                    "Pupation finishes cleanly back to MOOD_NORMAL");
            h.succeed();
        });
    }

    @GameTest(maxTicks = 120)
    public void wildMaggotLatchesOntoZombieBackInvulnerablyAndStripsItToSkeleton(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 2.0, 4.5);
        // 围一圈 2 格高护栏防止转化后的骷髅掉出空岛平台
        for (int i = 0; i <= 8; i++) {
            for (int y = 2; y <= 3; y++) {
                h.getLevel().setBlockAndUpdate(h.absolutePos(new BlockPos(0, y, i)), Blocks.STONE.defaultBlockState());
                h.getLevel().setBlockAndUpdate(h.absolutePos(new BlockPos(8, y, i)), Blocks.STONE.defaultBlockState());
                h.getLevel().setBlockAndUpdate(h.absolutePos(new BlockPos(i, y, 0)), Blocks.STONE.defaultBlockState());
                h.getLevel().setBlockAndUpdate(h.absolutePos(new BlockPos(i, y, 8)), Blocks.STONE.defaultBlockState());
            }
        }
        MaggotEntity wild = JREntities.MAGGOT.create(h.getLevel(), EntitySpawnReason.COMMAND);
        h.assertTrue(wild != null, "Wild maggot created");
        wild.configureAsWild();
        wild.tame(player);
        wild.setTrust(100);
        wild.setHunger(25);
        Vec3 mPos = h.absoluteVec(new Vec3(3.5, 2.0, 4.5));
        wild.setPos(mPos.x, mPos.y, mPos.z);
        h.getLevel().addFreshEntity(wild);

        Zombie zombie = EntityType.ZOMBIE.create(h.getLevel(), EntitySpawnReason.COMMAND);
        h.assertTrue(zombie != null, "Zombie created");
        zombie.setNoAi(true);
        zombie.setHealth(9.0f); // 留出飞虫+第一口后到 tick 20 仍存活，第二/三口啃光转化为骷髅
        zombie.setPos(mPos.x + 1.4, mPos.y, mPos.z);
        h.getLevel().addFreshEntity(zombie);

        h.runAfterDelay(20, () -> {
            h.assertTrue(wild.isClinging()
                            && wild.getClingHostId() == zombie.getId()
                            && wild.getClingSlot() == MaggotEntity.CLING_BACK,
                    "Wild maggot latches onto the zombie's back automatically (clinging=" + wild.isClinging()
                            + ", host=" + wild.getClingHostId() + ", zAlive=" + zombie.isAlive()
                            + ", zHp=" + zombie.getHealth() + ", dist=" + wild.distanceTo(zombie) + ")");
            h.assertTrue(!wild.canBeSeenAsEnemy(),
                    "Maggot clinging on zombie back cannot be targeted as enemy");
            float hpBefore = wild.getHealth();
            boolean damaged = wild.hurtServer(h.getLevel(), h.getLevel().damageSources().mobAttack(zombie), 6.0f);
            h.assertTrue(!damaged && wild.getHealth() == hpBefore,
                    "Zombie cannot hit the maggot clinging to its back");
        });

        h.runAfterDelay(65, () -> {
            List<Skeleton> skels = h.getLevel().getEntitiesOfClass(Skeleton.class, wild.getBoundingBox().inflate(12.0));
            h.assertTrue(!skels.isEmpty(), "Back-clinging maggot chews zombie into a skeleton (zombieAlive="
                    + zombie.isAlive() + ", zombieHp=" + zombie.getHealth()
                    + ", clinging=" + wild.isClinging() + ", hunger=" + wild.getHunger() + ")");
            h.assertTrue(!wild.isClinging(), "Maggot detaches cleanly after stripping zombie");
            h.assertTrue(wild.getHunger() == 100, "Maggot is full after eating zombie off its back");
            h.succeed();
        });
    }

    @GameTest(maxTicks = 140)
    public void swarmPackAttackLatchesFourMaggotsAndExtrasRollToErodeZombie(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 1.8, 4.5);
        for (int i = 0; i <= 8; i++) {
            for (int y = 2; y <= 3; y++) {
                h.getLevel().setBlockAndUpdate(h.absolutePos(new BlockPos(0, y, i)), Blocks.STONE.defaultBlockState());
                h.getLevel().setBlockAndUpdate(h.absolutePos(new BlockPos(8, y, i)), Blocks.STONE.defaultBlockState());
                h.getLevel().setBlockAndUpdate(h.absolutePos(new BlockPos(i, y, 0)), Blocks.STONE.defaultBlockState());
                h.getLevel().setBlockAndUpdate(h.absolutePos(new BlockPos(i, y, 8)), Blocks.STONE.defaultBlockState());
            }
        }

        Vec3 center = h.absoluteVec(new Vec3(4.8, 2.0, 4.5));
        Zombie zombie = EntityType.ZOMBIE.create(h.getLevel(), EntitySpawnReason.COMMAND);
        h.assertTrue(zombie != null, "Full HP zombie created");
        zombie.setNoAi(true);
        zombie.setPos(center.x, center.y, center.z);
        h.getLevel().addFreshEntity(zombie);

        // 6 只蛆娘（4 野生 + 2 人工），其中 4 只会各自挂上僵尸全身 4 个槽位，另外 2 只会响应集火用保龄球围攻
        MaggotEntity[] pack = new MaggotEntity[6];
        for (int i = 0; i < 6; i++) {
            MaggotEntity m = JREntities.MAGGOT.create(h.getLevel(), EntitySpawnReason.COMMAND);
            h.assertTrue(m != null, "Pack maggot #" + i + " created");
            if (i < 4) {
                m.configureAsWild();
            } else {
                m.configureAsArtificial();
            }
            m.tame(player);
            m.setTrust(100);
            m.setHunger(25);
            double ang = (Math.PI * 2.0 * i) / 6.0;
            m.setPos(center.x + Math.cos(ang) * 1.4, center.y, center.z + Math.sin(ang) * 1.4);
            h.getLevel().addFreshEntity(m);
            pack[i] = m;
        }
        pack[0].rallySwarmToTarget(h.getLevel(), zombie);

        h.runAfterDelay(10, () -> {
            int attached = MaggotEntity.getClingingMaggotsOn(h.getLevel(), zombie).size();
            h.assertTrue(attached >= 2 && attached <= 4,
                    "Multiple maggots simultaneously cling onto the zombie (attached=" + attached
                            + ", zAlive=" + zombie.isAlive() + ", zHp=" + zombie.getHealth() + ")");
        });

        h.runAfterDelay(55, () -> {
            List<Skeleton> skels = h.getLevel().getEntitiesOfClass(Skeleton.class, zombie.getBoundingBox().inflate(12.0));
            h.assertTrue(!skels.isEmpty(), "Pack swarm devours full-HP zombie into a trembling skeleton");
            for (MaggotEntity m : pack) {
                h.assertTrue(!m.isClinging(), "All pack maggots detach cleanly when zombie turns to skeleton");
            }
            h.succeed();
        });
    }

    @GameTest(maxTicks = 80)
    public void scientificContaminatedIncubatorMdtDiapauseAndMaggotMassThawWork(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 4.5, 4.5);
        BlockPos incPos = h.absolutePos(new BlockPos(2, 2, 4));
        h.getLevel().setBlockAndUpdate(incPos, JRBlocks.MAGGOT_INCUBATOR.defaultBlockState());
        MaggotIncubatorBlockEntity incubator = (MaggotIncubatorBlockEntity) h.getLevel().getBlockEntity(incPos);
        h.assertTrue(incubator != null, "Incubator exists");

        // 1. 培养箱被塞入腐肉污染 -> 孵出的粉白蛆娘携带杂菌（cleanliness < 60），MDT 清创仍有效但会附带轻微反胃
        h.assertTrue(incubator.insertEgg(player), "Egg inserted");
        incubator.markContaminated();
        incubator.boostIncubation(MaggotIncubatorBlockEntity.MAX_PROGRESS, player);

        List<MaggotEntity> list = h.getLevel().getEntitiesOfClass(MaggotEntity.class, player.getBoundingBox().inflate(8.0));
        h.assertTrue(!list.isEmpty(), "Contaminated incubator still hatches maggot");
        MaggotEntity dirtyBaby = list.getFirst();
        h.assertTrue(dirtyBaby.getCleanliness() < 60, "Contaminated incubator hatches non-sterile maggot");

        player.addEffect(new MobEffectInstance(MobEffects.POISON, 120, 0));
        h.assertTrue(dirtyBaby.tryMedicalDebridement(h.getLevel(), player), "MDT debridement executes");
        h.assertTrue(!player.hasEffect(MobEffects.POISON), "MDT clears poison");
        h.assertTrue(player.hasEffect(MobEffects.NAUSEA), "Non-sterile maggot causes mild nausea warning");

        // 2. 滞育激素稳态：假结茧期间喂糖可打断羽化，安全退回三龄期
        dirtyBaby.startPseudoPupation(h.getLevel());
        h.assertTrue(dirtyBaby.getMoodState() == MaggotEntity.MOOD_PUPATING, "Pupation active before sugar");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SUGAR, 1));
        dirtyBaby.mobInteract(player, InteractionHand.MAIN_HAND);
        h.assertTrue(dirtyBaby.getMoodState() == MaggotEntity.MOOD_NORMAL,
                "Sugar stabilizes juvenile hormone and interrupts pupation");

        // 3. 蛆团发热效应（3只挂满僵尸）可融化附近玩家的细雪冻伤
        Zombie zombie = EntityType.ZOMBIE.create(h.getLevel(), EntitySpawnReason.COMMAND);
        h.assertTrue(zombie != null, "Zombie created for Maggot Mass");
        zombie.setNoAi(true);
        zombie.setPos(player.getX() + 1.5, player.getY(), player.getZ());
        h.getLevel().addFreshEntity(zombie);
        for (int i = 0; i < 3; i++) {
            MaggotEntity m = JREntities.MAGGOT.create(h.getLevel(), EntitySpawnReason.COMMAND);
            h.assertTrue(m != null, "Mass maggot #" + i + " created");
            m.configureAsWild();
            m.setPos(zombie.getX(), zombie.getY(), zombie.getZ());
            h.getLevel().addFreshEntity(m);
            h.assertTrue(m.attachToZombieBack(h.getLevel(), zombie), "Attached maggot #" + i + " to zombie");
        }
        player.setTicksFrozen(120);
        h.runAfterDelay(20, () -> {
            h.assertTrue(player.getTicksFrozen() == 0, "42C Maggot Mass heat thaws nearby frozen player");
            h.succeed();
        });
    }

    @GameTest(maxTicks = 90)
    public void stereotypeGagsSquashStinkCloudBowlAndBloatedTailWork(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 4.5, 4.5);
        MaggotEntity wild = JREntities.MAGGOT.create(h.getLevel(), EntitySpawnReason.COMMAND);
        h.assertTrue(wild != null, "Wild maggot created");
        wild.configureAsWild();
        wild.tame(player);
        wild.setTrust(100);
        wild.setHunger(100);
        wild.setPos(player.getX() + 1.5, player.getY(), player.getZ());
        h.getLevel().addFreshEntity(wild);

        // 1. 平时饱食度 100 仍维持精致软萌比例（<= 1.25x），仅在触发撑爆消化期时膨胀至 >= 1.80x
        h.assertTrue(wild.getTailPlumpScale() <= 1.25f,
                "Normal full maggot keeps balanced tail scale (scale=" + wild.getTailPlumpScale() + ")");
        wild.triggerHyperBloat(h.getLevel(), 200);
        h.assertTrue(wild.isHyperBloated() && wild.getTailPlumpScale() >= 1.80f,
                "Hyper-bloat event swells exaggerated bloated tail (scale=" + wild.getTailPlumpScale() + ")");

        // 2. 老板加菜互动：拿蘑菇煲右键 -> 进入 HAPPY + MOOD_FEAST
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.MUSHROOM_STEW, 1));
        wild.mobInteract(player, InteractionHand.MAIN_HAND);
        h.assertTrue(wild.getMoodState() == MaggotEntity.MOOD_FEAST, "Bowl gag triggers MOOD_FEAST");

        // 3. 应激腐胺臭气弹：让附近敌人获得反胃与失明
        Zombie zombie = EntityType.ZOMBIE.create(h.getLevel(), EntitySpawnReason.COMMAND);
        h.assertTrue(zombie != null, "Zombie created for stink test");
        zombie.setNoAi(true);
        zombie.setPos(wild.getX() + 1.5, wild.getY(), wild.getZ());
        h.getLevel().addFreshEntity(zombie);
        wild.releaseStinkCloud(h.getLevel());
        h.assertTrue(zombie.hasEffect(MobEffects.NAUSEA) && zombie.hasEffect(MobEffects.BLINDNESS),
                "Putrescine stink cloud afflicts nearby enemy with nausea and blindness");

        // 4. 假爆浆压扁成薄饼 -> 45 ticks 后啵地弹回 NORMAL
        wild.triggerPancakeSquash(h.getLevel());
        h.assertTrue(wild.getMoodState() == MaggotEntity.MOOD_SQUASHED, "Squash enters MOOD_SQUASHED");
        h.runAfterDelay(50, () -> {
            h.assertTrue(wild.getMoodState() == MaggotEntity.MOOD_NORMAL,
                    "Squashed pancake maggot bounces back cleanly to MOOD_NORMAL");
            h.succeed();
        });
    }

    @GameTest(maxTicks = 120)
    public void regurgitationFeedOwnerNibbleAndPostBloatEggLayingWork(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 4.5, 4.5);
        MaggotEntity maggot = JREntities.MAGGOT.create(h.getLevel(), EntitySpawnReason.COMMAND);
        h.assertTrue(maggot != null, "Maggot created");
        maggot.configureAsArtificial();
        maggot.tame(player);
        maggot.setTrust(100);
        maggot.setHunger(80);
        maggot.setPos(player.getX() + 1.2, player.getY(), player.getZ());
        h.getLevel().addFreshEntity(maggot);

        // 1. 强制反刍喂食：饿肚子的主人恢复饱食并短暂反胃
        player.getFoodData().setFoodLevel(4);
        h.assertTrue(maggot.tryRegurgitationFeed(h.getLevel(), player, false), "Regurgitation feed triggers");
        h.assertTrue(player.getFoodData().getFoodLevel() == 10, "Player food restored by +6");
        h.assertTrue(player.hasEffect(MobEffects.NAUSEA), "Regurgitation causes brief nausea");

        // 等待新手出生无敌期（60 ticks）过后再试吃与排卵
        h.runAfterDelay(62, () -> {
            // 2. 越界试吃死皮：先扣 1.0f 微伤并进入诡异歪头凝视，8 ticks 后奶回 2.0f
            player.setHealth(12.0f);
            h.assertTrue(maggot.tryTasteOwner(h.getLevel(), player), "Owner taste nibble runs");
            h.assertTrue(player.getHealth() < 12.0f, "Nibble deals tiny 1.0f bite damage");
            h.assertTrue(maggot.getMoodState() == MaggotEntity.MOOD_CREEPY_STARE, "Nibble enters creepy stare");

            // 3. 巨型肥尾消化结束 -> 啵叽排出一颗无菌粉白蛆卵
            maggot.triggerHyperBloat(h.getLevel(), 6);
        });

        h.runAfterDelay(78, () -> {
            h.assertTrue(player.getHealth() > 12.0f, "Delayed heal restores owner health above initial");
            h.assertTrue(!maggot.isHyperBloated(), "Hyper-bloat finishes");
            h.assertTrue(maggot.countBackpackItem(JRItems.Companion.getMAGGOT_EGG()) > 0,
                    "Post-bloat digestion stores laid maggot egg into small backpack");
            var groundEggs = h.getLevel().getEntitiesOfClass(ItemEntity.class,
                    maggot.getBoundingBox().inflate(4.0),
                    it -> it.getItem().is(JRItems.Companion.getMAGGOT_EGG()));
            h.assertTrue(groundEggs.isEmpty(), "Laid maggot egg does not litter ground when backpack has space");
            h.succeed();
        });
    }

    @GameTest(maxTicks = 120)
    public void liquefactionCrisisHandRescueWoundSessionStomachAndDeathVigilWork(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 4.5, 4.5);
        MaggotEntity maggot = JREntities.MAGGOT.create(h.getLevel(), EntitySpawnReason.COMMAND);
        h.assertTrue(maggot != null, "Maggot created");
        maggot.configureAsArtificial();
        maggot.tame(player);
        maggot.setTrust(70);
        maggot.setPos(player.getX() + 1.2, player.getY(), player.getZ());
        h.getLevel().addFreshEntity(maggot);

        // 1. 真·液化围蛹危机 -> 空手右键亲手破茧掏出营救（恢复 NORMAL、提升信任、掉落蛆娘丝）
        maggot.startLiquefactionCrisis(h.getLevel());
        h.assertTrue(maggot.isLiquefying() && maggot.getMoodState() == MaggotEntity.MOOD_LIQUEFYING,
                "Liquefaction crisis enters MOOD_LIQUEFYING");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        maggot.mobInteract(player, InteractionHand.MAIN_HAND);
        h.assertTrue(!maggot.isLiquefying() && maggot.getMoodState() == MaggotEntity.MOOD_NORMAL,
                "Empty-hand interaction peels open pupal shell and rescues maggot");
        h.assertTrue(maggot.getTrust() >= 90, "Rescuing from liquefaction deepens trust");
        h.assertTrue(maggot.countBackpackItem(JRItems.Companion.getMAGGOT_SILK()) >= 2,
                "Peeling pupal shell stores maggot silk cleanly in small backpack");

        // 2. 创口寄居清创会话 + 胃内容物可视化状态
        player.setHealth(10.0f);
        player.addEffect(new MobEffectInstance(MobEffects.POISON, 120, 0));
        h.assertTrue(maggot.tryMedicalDebridement(h.getLevel(), player), "Medical debridement starts wound session");
        h.assertTrue(maggot.isWoundDebriding(), "Wound debridement session remains active for HUD live health bar");
        h.assertTrue(maggot.getStomachContent() == MaggotEntity.STOMACH_FLESH_RED,
                "Debridement sets translucent tail stomach content to STOMACH_FLESH_RED");
        float hpAfterInitial = player.getHealth();

        // 3. 尸体裂殖涌出：2 只迷你野生幼体钻出并进入诡异歪头凝视
        int brood = MaggotEcologyController.spawnCorpseBrood(h.getLevel(), h.absoluteVec(new Vec3(6.5, 2.0, 4.5)));
        h.assertTrue(brood == 2, "Corpse brood spawns 2 miniature wild maggotlings");
        List<MaggotEntity> babies = h.getLevel().getEntitiesOfClass(MaggotEntity.class,
                maggot.getBoundingBox().inflate(10.0),
                m -> m != maggot && m.isWild() && m.getVisualScale() < 0.7f);
        h.assertTrue(babies.size() == 2, "Miniature wild maggotlings have reduced scale");
        h.assertTrue(babies.getFirst().getMoodState() == MaggotEntity.MOOD_CREEPY_STARE,
                "Brood maggotlings immediately snap into MOOD_CREEPY_STARE");

        // 4. 死亡点守尸 -> 主人回到附近触发重逢演出并清理守尸状态
        maggot.beginOwnerDeathVigil(player.blockPosition());
        h.assertTrue(maggot.isOnDeathVigil(), "Owner death activates quiet vigil");

        h.runAfterDelay(36, () -> {
            h.assertTrue(player.getHealth() > hpAfterInitial,
                    "Sustained wound debridement session heals additional health during nibbling pulses");
            h.assertTrue(!maggot.isOnDeathVigil(), "Returning to death spot triggers vigil reunion cleanly");
            h.succeed();
        });
    }

    @GameTest(maxTicks = 130)
    public void perchOnCakeAndLatchOnPlayerChestDuringWoundDebridementWork(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 2.5, 4.5);

        // 1. 地面蛆娘触发伤口清创 -> 主动扑上玩家胸口（CLING_WOUND + FEED_WOUND），结束后自动跳回地面
        MaggotEntity medic = JREntities.MAGGOT.create(h.getLevel(), EntitySpawnReason.COMMAND);
        h.assertTrue(medic != null, "Medic maggot created");
        medic.configureAsArtificial();
        medic.tame(player);
        medic.setTrust(100);
        medic.setPos(player.getX() + 1.0, player.getY(), player.getZ());
        h.getLevel().addFreshEntity(medic);

        player.setHealth(10.0f);
        player.addEffect(new MobEffectInstance(MobEffects.POISON, 120, 0));
        h.assertTrue(medic.tryMedicalDebridement(h.getLevel(), player), "Debridement triggers");
        h.assertTrue(medic.isClinging() && medic.getClingSlot() == MaggotEntity.CLING_WOUND
                        && medic.getFeedingSurface() == MaggotEntity.FEED_WOUND,
                "Ground maggot latches onto player chest in CLING_WOUND during debridement");

        // 2. 饥饿蛆娘靠近地面蛋糕 -> 直接爬上蛋糕表面伏趴埋头啃食（isPerchedOnCake + FEED_CAKE）
        BlockPos cakePos = h.absolutePos(new BlockPos(6, 2, 4));
        h.getLevel().setBlockAndUpdate(cakePos, Blocks.CAKE.defaultBlockState());
        MaggotEntity eater = JREntities.MAGGOT.create(h.getLevel(), EntitySpawnReason.COMMAND);
        h.assertTrue(eater != null, "Cake eater maggot created");
        eater.configureAsArtificial();
        eater.setHunger(40);
        eater.setPos(cakePos.getX() + 0.5, cakePos.getY(), cakePos.getZ() - 1.1);
        h.getLevel().addFreshEntity(eater);

        h.runAfterDelay(55, () -> {
            h.assertTrue(eater.isPerchedOnCake()
                            && eater.getFeedingSurface() == MaggotEntity.FEED_CAKE
                            && eater.getY() >= cakePos.getY() + 0.35,
                    "Maggot perches on top of the cake surface to eat (y=" + eater.getY()
                            + ", cakeY=" + cakePos.getY() + ", feed=" + eater.getFeedingSurface() + ")");
        });

        h.runAfterDelay(96, () -> {
            h.assertTrue(!medic.isClinging() && medic.getFeedingSurface() == MaggotEntity.FEED_NONE,
                    "Medic maggot detaches cleanly back to ground after wound debridement completes");
            int bites = h.getLevel().getBlockState(cakePos).is(Blocks.CAKE)
                    ? h.getLevel().getBlockState(cakePos).getValue(net.minecraft.world.level.block.CakeBlock.BITES)
                    : 7;
            h.assertTrue(bites > 0, "Perched maggot bites into the cake while lying on top of it");
            h.succeed();
        });
    }

    @GameTest(maxTicks = 80)
    public void maggotSmallBackpackStoresOutputsOpensAndDropsOnDeath(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 4.5, 4.5);
        MaggotEntity maggot = JREntities.MAGGOT.create(h.getLevel(), EntitySpawnReason.COMMAND);
        h.assertTrue(maggot != null, "Maggot created");
        maggot.configureAsArtificial();
        maggot.tame(player);
        maggot.setTrust(100);
        maggot.setPos(player.getX() + 1.2, player.getY(), player.getZ());
        h.getLevel().addFreshEntity(maggot);

        // 1. 连续喂腐肉产出凝胶/蛆娘丝：应直接收进小背包，地上不留杂物
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.ROTTEN_FLESH, 4));
        maggot.mobInteract(player, InteractionHand.MAIN_HAND);
        maggot.mobInteract(player, InteractionHand.MAIN_HAND);
        int storedRewards = maggot.countBackpackItem(JRItems.Companion.getMAGGOT_NUTRIENT_GEL())
                + maggot.countBackpackItem(JRItems.Companion.getMAGGOT_SILK());
        h.assertTrue(storedRewards >= 1, "Feeding garbage stores digestion output in maggot backpack");
        List<ItemEntity> groundBefore = h.getLevel().getEntitiesOfClass(ItemEntity.class,
                maggot.getBoundingBox().inflate(4.0));
        h.assertTrue(groundBefore.isEmpty(), "No loose output items dropped on the ground");

        // 2. 手持箱子右键打开小背包（2×9 = 18 格）
        player.setShiftKeyDown(false);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.CHEST, 1));
        maggot.mobInteract(player, InteractionHand.MAIN_HAND);
        h.assertTrue(player.containerMenu instanceof ChestMenu cm && cm.getRowCount() == MaggotBackpackContainer.ROWS,
                "Right-clicking with chest opens 2-row small backpack menu");
        player.closeContainer();

        // 3. 潜行手持普通工具（如铁镐）右键也可打开小背包
        player.setShiftKeyDown(true);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE, 1));
        maggot.mobInteract(player, InteractionHand.MAIN_HAND);
        h.assertTrue(player.containerMenu instanceof ChestMenu,
                "Sneak-right-clicking with ordinary tool opens small backpack menu");
        player.closeContainer();

        // 4. 背包满时不往地上乱丢拾荒杂物（dropOverflow=false）
        maggot.getBackpack().clearContent();
        for (int i = 0; i < MaggotBackpackContainer.SIZE; i++) {
            maggot.getBackpack().setItem(i, new ItemStack(Items.DIAMOND, 1));
        }
        ItemStack leftover = maggot.storeInBackpack(h.getLevel(), new ItemStack(Items.OAK_LEAVES, 1), false);
        h.assertTrue(!leftover.isEmpty(), "Full backpack returns leftover item");
        List<ItemEntity> groundWhenFull = h.getLevel().getEntitiesOfClass(ItemEntity.class,
                maggot.getBoundingBox().inflate(4.0));
        h.assertTrue(groundWhenFull.isEmpty(), "Non-overflow store does not litter ground when backpack is full");

        // 5. 蛆娘死亡时小背包物品安全掉落
        maggot.hurtServer(h.getLevel(), h.getLevel().damageSources().genericKill(), 1000.0f);
        List<ItemEntity> droppedDiamonds = h.getLevel().getEntitiesOfClass(ItemEntity.class,
                maggot.getBoundingBox().inflate(4.0),
                it -> it.getItem().is(Items.DIAMOND));
        h.assertTrue(!droppedDiamonds.isEmpty(), "Backpack contents drop safely when maggot dies");
        h.succeed();
    }

    @GameTest(maxTicks = 80)
    public void maggotSkipsUnreachableTargetsBehindWallAndHighShelf(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 1.5, 4.5);
        // 在 x = 4 砌一堵 3 格高的石墙把平台完全隔成左右两半（x=0..3 与 x=5..8）
        for (int dz = 0; dz <= 8; dz++) {
            for (int dy = 2; dy <= 4; dy++) {
                h.getLevel().setBlockAndUpdate(h.absolutePos(new BlockPos(4, dy, dz)), Blocks.STONE.defaultBlockState());
            }
        }
        // 在左侧造一个 2 格高架放箱子（高度差超限）
        h.getLevel().setBlockAndUpdate(h.absolutePos(new BlockPos(2, 2, 2)), Blocks.STONE.defaultBlockState());
        h.getLevel().setBlockAndUpdate(h.absolutePos(new BlockPos(2, 3, 2)), Blocks.STONE.defaultBlockState());
        BlockPos highChest = h.absolutePos(new BlockPos(2, 4, 2));
        h.getLevel().setBlockAndUpdate(highChest, Blocks.CHEST.defaultBlockState());

        // 在墙后放蛋糕、掉落腐肉和僵尸
        BlockPos walledCake = h.absolutePos(new BlockPos(6, 2, 4));
        h.getLevel().setBlockAndUpdate(walledCake, Blocks.CAKE.defaultBlockState());

        Vec3 walledItemPos = h.absoluteVec(new Vec3(6.5, 2.2, 5.5));
        ItemEntity walledFood = new ItemEntity(h.getLevel(), walledItemPos.x, walledItemPos.y, walledItemPos.z,
                new ItemStack(Items.ROTTEN_FLESH, 1));
        h.getLevel().addFreshEntity(walledFood);

        Zombie walledZombie = EntityType.ZOMBIE.create(h.getLevel(), EntitySpawnReason.COMMAND);
        h.assertTrue(walledZombie != null, "Walled zombie created");
        walledZombie.setNoAi(true);
        Vec3 walledZombiePos = h.absoluteVec(new Vec3(6.5, 2.0, 3.0));
        walledZombie.setPos(walledZombiePos.x, walledZombiePos.y, walledZombiePos.z);
        h.getLevel().addFreshEntity(walledZombie);

        // 在同一侧空地放一个可达的甜浆果掉落物
        Vec3 reachableFoodPos = h.absoluteVec(new Vec3(2.2, 2.2, 6.5));
        ItemEntity reachableFood = new ItemEntity(h.getLevel(), reachableFoodPos.x, reachableFoodPos.y, reachableFoodPos.z,
                new ItemStack(Items.SWEET_BERRIES, 1));
        h.getLevel().addFreshEntity(reachableFood);

        MaggotEntity wild = JREntities.MAGGOT.create(h.getLevel(), EntitySpawnReason.COMMAND);
        h.assertTrue(wild != null, "Wild maggot created");
        wild.configureAsWild();
        wild.tame(player);
        wild.setTrust(100);
        wild.setHunger(40);
        Vec3 startPos = h.absoluteVec(new Vec3(2.2, 2.0, 4.5));
        wild.setPos(startPos.x, startPos.y, startPos.z);
        h.getLevel().addFreshEntity(wild);

        // 等待 2 tick 落地稳定后校验可达性判定：墙后蛋糕/腐肉/僵尸与 2 格高架箱子全部判定不可达；同侧甜浆果判定可达
        h.runAfterDelay(2, () -> {
            h.assertTrue(!wild.isBlockReachable(walledCake, 1.75, 1.25),
                    "Cake behind solid wall is detected as unreachable");
            h.assertTrue(!wild.isBlockReachable(highChest, 1.65, 0.8),
                    "Chest on 2-block high shelf is detected as unreachable");
            h.assertTrue(!wild.isEntityReachable(walledFood, 1.8, 1.35),
                    "Dropped food behind solid wall is detected as unreachable");
            h.assertTrue(!wild.isEntityReachable(walledZombie, 2.35, 1.6),
                    "Zombie behind solid wall is detected as unreachable");
            h.assertTrue(wild.isEntityReachable(reachableFood, 1.8, 1.35),
                    "Dropped food on same open floor is detected as reachable");
        });

        // 放开跑 55 ticks：应吃掉同侧甜浆果，同时没有卡在墙后僵尸/腐肉上
        h.runAfterDelay(55, () -> {
            h.assertTrue(!reachableFood.isAlive(), "Maggot eats the reachable food instead of getting stuck on walled targets");
            h.assertTrue(walledFood.isAlive(), "Walled-off food remains untouched");
            h.assertTrue(!wild.isClinging(), "Maggot never clips through wall to latch onto walled zombie");
            h.succeed();
        });
    }

    @GameTest(maxTicks = 100)
    public void liveCookingStruggleRescueDishAndOnsenWork(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 4.5, 4.5);
        BlockPos firePos = h.absolutePos(new BlockPos(4, 2, 2));
        BlockPos potPos = firePos.above();
        h.getLevel().setBlockAndUpdate(firePos, Blocks.CAMPFIRE.defaultBlockState());
        h.getLevel().setBlockAndUpdate(potPos, JRBlocks.MAGGOT_COOKING_POT.defaultBlockState());

        // 1. 直接把活体蛆娘丢进热炖锅 -> 进入发抖挣扎状态
        MaggotEntity m1 = JREntities.MAGGOT.create(h.getLevel(), EntitySpawnReason.COMMAND);
        h.assertTrue(m1 != null, "Maggot #1 created");
        m1.configureAsArtificial();
        m1.setCustomName(Component.literal("小粉"));
        m1.setFlavorType(MaggotEntity.FLAVOR_HONEY);
        m1.setPos(potPos.getX() + 0.5, potPos.getY() + 0.4, potPos.getZ() + 0.5);
        h.getLevel().addFreshEntity(m1);

        h.assertTrue(MaggotCookingController.tryStartCooking(h.getLevel(), m1, potPos, player),
                "Live maggot enters heated cooking pot");
        h.assertTrue(m1.isBeingCooked() && m1.getMoodState() == MaggotEntity.MOOD_COOKING_STRUGGLE,
                "Live maggot enters shivering & struggling cooking mood");

        // 2. 空手右键可紧急捞出营救
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        m1.mobInteract(player, InteractionHand.MAIN_HAND);
        h.assertTrue(!m1.isBeingCooked() && m1.isAlive(), "Empty-hand interact rescues live maggot from pot");

        // 3. 重新下锅并加速煮到 100% -> 锅内产出保留宠名与高星级的定制浓汤
        m1.setCookingEscapeCooldown(0);
        h.assertTrue(MaggotCookingController.tryStartCooking(h.getLevel(), m1, potPos, player),
                "Maggot re-enters pot");
        m1.setCookingTicks(m1.getCookingDuration() - 1);
        MaggotCookingController.tickCookingMaggot(h.getLevel(), m1);
        h.assertTrue(m1.isRemoved(), "Finished cooking consumes live entity into dish");
        MaggotCookingPotBlockEntity potBe = (MaggotCookingPotBlockEntity) h.getLevel().getBlockEntity(potPos);
        h.assertTrue(potBe != null && !potBe.getFinishedDish().isEmpty(), "Pot stores finished dish");
        ItemStack dish = potBe.takeFinishedDish();
        h.assertTrue(dish.is(JRItems.Companion.getMAGGOT_SIMMER_SOUP()), "Produces simmered maggot soup");
        h.assertTrue(dish.getHoverName().getString().contains("小粉"), "Dish preserves pet custom name");
        h.assertTrue(MaggotDishItem.getStarRating(dish) >= 4, "Clean honey-flavored artificial maggot earns high stars");

        // 4. 牛奶 + 蜂蜜 + 已驯服粉白蛆娘 -> 触发无伤温泉泡澡反转彩蛋
        potBe.addSeasoning("milk");
        potBe.addSeasoning("honey");
        MaggotEntity m2 = JREntities.MAGGOT.create(h.getLevel(), EntitySpawnReason.COMMAND);
        h.assertTrue(m2 != null, "Maggot #2 created");
        m2.configureAsArtificial();
        m2.tame(player);
        m2.setPos(potPos.getX() + 0.5, potPos.getY() + 0.4, potPos.getZ() + 0.5);
        h.getLevel().addFreshEntity(m2);
        h.assertTrue(MaggotCookingController.tryStartCooking(h.getLevel(), m2, potPos, player),
                "Tamed maggot enters milk+honey pot");
        h.assertTrue(m2.getCookMode() == MaggotEntity.COOK_MODE_ONSEN, "Milk+honey activates onsen bath mode");
        m2.setCookingTicks(m2.getCookingDuration() - 1);
        MaggotCookingController.tickCookingMaggot(h.getLevel(), m2);
        h.assertTrue(m2.isAlive() && !m2.isBeingCooked(), "Onsen maggot survives happily and hops out");
        h.assertTrue(potBe.takeFinishedDish().is(JRItems.Companion.getMAGGOT_ONSEN_PUDDING()),
                "Onsen bath yields onsen milk pudding");

        // 5. 潜行 + 空碗活捉 -> LiveMaggotBowlItem 保留属性并可重新放回
        player.setShiftKeyDown(true);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BOWL, 1));
        m2.mobInteract(player, InteractionHand.MAIN_HAND);
        h.assertTrue(m2.isRemoved(), "Live bowl capture stores entity");
        ItemStack held = player.getItemInHand(InteractionHand.MAIN_HAND);
        h.assertTrue(held.is(JRItems.Companion.getLIVE_MAGGOT_BOWL()), "Player receives live maggot bowl");
        MaggotEntity spawned = LiveMaggotBowlItem.spawnFromBowl(h.getLevel(), held, player.getX(), player.getY(), player.getZ(), player);
        h.assertTrue(spawned != null && spawned.isAlive() && spawned.isTame(), "Live bowl spawns back tamed maggot");

        // 6. 抽卡品质、附魔流光、长效 Buff（>=3 分钟起）与盲盒词条验证
        MaggotEntity m3 = JREntities.MAGGOT.create(h.getLevel(), EntitySpawnReason.COMMAND);
        h.assertTrue(m3 != null, "Maggot #3 created");
        m3.configureAsArtificial();
        m3.setFlavorType(MaggotEntity.FLAVOR_HONEY);
        m3.setCookingChefUuid(player.getUUID());
        ItemStack urDish = MaggotDishItem.createDish(JRItems.Companion.getMAGGOT_SIMMER_SOUP(), m3,
                MaggotDishItem.METHOD_SIMMER, MaggotCulinaryGacha.Rarity.UR);
        h.assertTrue(MaggotCulinaryGacha.readRarity(urDish) == MaggotCulinaryGacha.Rarity.UR, "UR rarity persisted");
        h.assertTrue(Boolean.TRUE.equals(urDish.get(DataComponents.ENCHANTMENT_GLINT_OVERRIDE)), "UR dish has glint");
        h.assertTrue(MaggotCulinaryGacha.readTraits(urDish).size() == 3, "UR dish rolls 3 distinct gacha traits");

        urDish.finishUsingItem(h.getLevel(), player);
        MobEffectInstance warm = player.getEffect(JREffects.Companion.getWARM_BELLY_EFFECT());
        h.assertTrue(warm != null && warm.getDuration() >= 10000, "UR soup grants very long warm belly duration");
        MobEffectInstance abs = player.getEffect(MobEffects.ABSORPTION);
        h.assertTrue(abs != null && abs.getDuration() >= 20000, "UR soup grants 20-min mega absorption");

        // 7. 隐性保底验证：连续 8 抽内必定至少出一次 SSR 或 UR
        UUID pityChef = UUID.randomUUID();
        boolean hitGold = false;
        for (int i = 0; i < 8; i++) {
            MaggotCulinaryGacha.Rarity rolled = MaggotCulinaryGacha.rollRarity(h.getLevel().getRandom(), pityChef,
                    false, 100, MaggotEntity.FLAVOR_NONE, MaggotEntity.STOMACH_EMPTY, List.of(), MaggotDishItem.METHOD_SIMMER);
            if (rolled == MaggotCulinaryGacha.Rarity.SSR || rolled == MaggotCulinaryGacha.Rarity.UR) {
                hitGold = true;
                break;
            }
        }
        h.assertTrue(hitGold, "Soft pity guarantees SSR or UR within 8 pulls");

        // 8. 餐桌盛宴 4 连抽方块验证
        BlockPos platterPos = h.absolutePos(new BlockPos(2, 2, 2));
        h.getLevel().setBlockAndUpdate(platterPos, JRBlocks.MAGGOT_FEAST_PLATTER.defaultBlockState());
        h.getLevel().getBlockState(platterPos).useWithoutItem(h.getLevel(), player,
                new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(platterPos), net.minecraft.core.Direction.UP, platterPos, false));
        h.assertTrue(h.getLevel().getBlockState(platterPos).getValue(MaggotFeastPlatterBlock.SERVINGS) == 3,
                "Feast platter scoop reduces servings to 3 and runs tabletop gacha pull");
        h.succeed();
    }

    @GameTest(maxTicks = 120)
    public void maggotThermoReactorBlueIceAndEnergyApiWork(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 1.5, 1.5);
        BlockPos corePos = h.absolutePos(new BlockPos(4, 2, 4));

        // 1. 先单独放核心：未成型状态不发电
        h.getLevel().setBlockAndUpdate(corePos, JRBlocks.MAGGOT_THERMO_REACTOR.defaultBlockState());
        MaggotThermoReactorBlockEntity reactor =
                (MaggotThermoReactorBlockEntity) h.getLevel().getBlockEntity(corePos);
        h.assertTrue(reactor != null, "Reactor block entity exists");
        h.assertTrue(!reactor.revalidateStructure(h.getLevel()),
                "Bare reactor core is unformed before building multiblock");

        // 2. 搭建真实 3×3×3 多方块温差反应舱（铜块底盘 + 2 层玻璃墙 + 蓝冰冷端夹套）
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                // 下方铺一层蓝冰冷端夹套
                h.getLevel().setBlockAndUpdate(corePos.offset(dx, -1, dz), Blocks.BLUE_ICE.defaultBlockState());
                if (dx == 0 && dz == 0) continue;
                h.getLevel().setBlockAndUpdate(corePos.offset(dx, 0, dz), Blocks.COPPER_BLOCK.defaultBlockState());
                h.getLevel().setBlockAndUpdate(corePos.offset(dx, 1, dz), Blocks.GLASS.defaultBlockState());
                h.getLevel().setBlockAndUpdate(corePos.offset(dx, 2, dz), Blocks.GLASS.defaultBlockState());
            }
        }
        // 在铜底盘外侧紧贴放一台 1M 生物凝胶蓄电舱
        BlockPos cellPos = corePos.offset(2, 0, 0);
        h.getLevel().setBlockAndUpdate(cellPos, JRBlocks.MAGGOT_ENERGY_CELL.defaultBlockState());
        MaggotEnergyCellBlockEntity cell =
                (MaggotEnergyCellBlockEntity) h.getLevel().getBlockEntity(cellPos);
        h.assertTrue(cell != null, "Energy cell block entity exists");
        h.assertTrue(cell.getEnergyCapacity() == 1_000_000L, "Energy cell capacity is 1M FE");

        h.assertTrue(reactor.revalidateStructure(h.getLevel()) && reactor.getBounds() != null
                        && reactor.getBounds().outerWidth() == 3 && reactor.getBounds().outerDepth() == 3
                        && reactor.getBounds().outerHeight() == 3,
                "3x3x3 copper+glass multiblock forms cleanly");
        h.assertTrue(reactor.getBounds().conductionEfficiency() >= 0.99f,
                "Compact 3x3x3 chamber has ~100% conduction efficiency");

        // 3. 直接把 10 只真实活体 MaggotEntity（5 人工 + 5 野生）丢进玻璃反应舱！
        for (int i = 0; i < 10; i++) {
            MaggotEntity m = JREntities.MAGGOT.create(h.getLevel(), EntitySpawnReason.COMMAND);
            h.assertTrue(m != null, "Live maggot created");
            if (i < 5) {
                m.configureAsArtificial();
            } else {
                m.configureAsWild();
            }
            m.setPos(corePos.getX() + 0.5, corePos.getY() + 1.15, corePos.getZ() + 0.5);
            h.getLevel().addFreshEntity(m);
        }

        // 4. 直接往玻璃舱里丢腐肉 + 发光浆果掉落物（验证舱内蛆团吃掉落物补充底物！）
        ItemEntity glowDrop = new ItemEntity(h.getLevel(),
                corePos.getX() + 0.5, corePos.getY() + 1.4, corePos.getZ() + 0.5,
                new ItemStack(Items.GLOW_BERRIES, 1));
        ItemEntity rotDrop = new ItemEntity(h.getLevel(),
                corePos.getX() + 0.5, corePos.getY() + 1.4, corePos.getZ() + 0.5,
                new ItemStack(Items.ROTTEN_FLESH, 6));
        h.getLevel().addFreshEntity(glowDrop);
        h.getLevel().addFreshEntity(rotDrop);

        // 模拟运行 60 ticks
        for (int t = 0; t < 60; t++) {
            MaggotThermoReactorBlockEntity.serverTick(h.getLevel(), corePos, h.getLevel().getBlockState(corePos), reactor);
            MaggotEnergyCellBlockEntity.serverTick(h.getLevel(), cellPos, h.getLevel().getBlockState(cellPos), cell);
        }

        h.assertTrue(reactor.getLiveMaggotCount() == 10, "Reactor tracks all 10 live MaggotEntity inside chamber");
        h.assertTrue(reactor.getSubstrateFuel() > 0, "Dropped food inside chamber was consumed as substrate");
        h.assertTrue(reactor.getGlowMaggotCount() >= 1, "Glow berry imbued a live maggot with bio-glow");
        h.assertTrue(reactor.getHotTemp() > 30.0f, "Live maggot mass raises hot-side temperature above 30C");
        h.assertTrue(reactor.getColdTemp() < -15.0f, "Blue ice cooling jacket drops cold-side below -15C");
        h.assertTrue(reactor.getDeltaT() > 45.0f, "Seebeck delta-T exceeds 45C");
        h.assertTrue(reactor.getLastOutputFe() > 250L, "High Seebeck output (>250 FE/t) achieved");
        h.assertTrue(cell.getEnergy() > 5000L, "Generated FE flows through copper base ring into 1M energy cell");

        // 5. 验证 TeamReborn Energy 5.x 方块 API 与事务回滚/提交
        EnergyStorage cellApi = EnergyStorage.SIDED.find(h.getLevel(), cellPos, net.minecraft.core.Direction.UP);
        h.assertTrue(cellApi != null && cellApi.getCapacity() == 1_000_000L && cellApi.getAmount() == cell.getEnergy(),
                "Fabric TeamReborn Energy SIDED lookup resolves 1M energy cell");
        long before = cellApi.getAmount();
        try (Transaction aborted = Transaction.openOuter()) {
            long extracted = cellApi.extract(1000L, aborted);
            h.assertTrue(extracted == 1000L, "Simulated extract returns 1000 E");
        }
        h.assertTrue(cell.getEnergy() == before, "Aborted transaction cleanly rolls back energy");

        try (Transaction committed = Transaction.openOuter()) {
            long extracted = cellApi.extract(1000L, committed);
            h.assertTrue(extracted == 1000L, "Committed extract returns 1000 E");
            committed.commit();
        }
        h.assertTrue(cell.getEnergy() == before - 1000L, "Committed transaction deducts energy");

        // 验证反应堆在标准 API 上只出不进
        EnergyStorage reactorApi = EnergyStorage.SIDED.find(h.getLevel(), corePos, net.minecraft.core.Direction.UP);
        h.assertTrue(reactorApi != null && !reactorApi.supportsInsertion() && reactorApi.supportsExtraction(),
                "Reactor exposes output-only TeamReborn EnergyStorage");

        h.succeed();
    }

    @GameTest(maxTicks = 120)
    public void freeformAsymmetricMultiblockAndDistanceAttenuationWork(GameTestHelper h) {
        // 搭一座非对称 6×4×4（外径 X=6, Z=4, 总高 4 = 内部高 3）且核心嵌在底盘前缘的自由多方块反应堆！
        BlockPos origin = h.absolutePos(new BlockPos(1, 2, 1));
        BlockPos corePos = origin.offset(0, 0, 1); // 放在 X=minX 前边缘！

        for (int dx = 0; dx < 6; dx++) {
            for (int dz = 0; dz < 4; dz++) {
                BlockPos fp = origin.offset(dx, 0, dz);
                h.getLevel().setBlockAndUpdate(fp, fp.equals(corePos)
                        ? JRBlocks.MAGGOT_THERMO_REACTOR.defaultBlockState()
                        : Blocks.COPPER_BLOCK.defaultBlockState());
                boolean edge = (dx == 0 || dx == 5 || dz == 0 || dz == 3);
                for (int dy = 1; dy <= 3; dy++) {
                    BlockPos wp = origin.offset(dx, dy, dz);
                    if (edge) {
                        h.getLevel().setBlockAndUpdate(wp, Blocks.GLASS.defaultBlockState());
                    } else {
                        h.getLevel().setBlockAndUpdate(wp, Blocks.AIR.defaultBlockState());
                    }
                }
            }
        }

        MaggotThermoReactorBlockEntity reactor =
                (MaggotThermoReactorBlockEntity) h.getLevel().getBlockEntity(corePos);
        h.assertTrue(reactor != null, "Edge-mounted freeform reactor created");
        h.assertTrue(reactor.revalidateStructure(h.getLevel()) && reactor.getBounds() != null,
                "Asymmetric 6x4x4 multiblock with edge-mounted core forms cleanly");
        h.assertTrue(reactor.getBounds().outerWidth() == 6
                        && reactor.getBounds().outerDepth() == 4
                        && reactor.getBounds().outerHeight() == 4,
                "Detected exact 6x4x4 dimensions");
        h.assertTrue(reactor.getBounds().conductionEfficiency() < 0.95f
                        && reactor.getBounds().conductionEfficiency() > 0.50f,
                "Larger freeform chamber incurs measurable conduction loss (<95%)");

        // 距离衰减验证：近核心蛆娘 vs 远端角落蛆娘
        MaggotEntity nearMaggot = JREntities.MAGGOT.create(h.getLevel(), EntitySpawnReason.COMMAND);
        h.assertTrue(nearMaggot != null, "Near maggot created");
        nearMaggot.configureAsArtificial();
        nearMaggot.setPos(origin.getX() + 1.5, origin.getY() + 1.1, origin.getZ() + 1.5); // 距核心 ~1.0 格
        h.getLevel().addFreshEntity(nearMaggot);
        for (int t = 0; t < 11; t++) {
            MaggotThermoReactorBlockEntity.serverTick(h.getLevel(), corePos, h.getLevel().getBlockState(corePos), reactor);
        }
        float nearEffMass = reactor.getEffectiveMaggotMass();
        nearMaggot.discard();

        MaggotEntity farMaggot = JREntities.MAGGOT.create(h.getLevel(), EntitySpawnReason.COMMAND);
        h.assertTrue(farMaggot != null, "Far maggot created");
        farMaggot.configureAsArtificial();
        farMaggot.setPos(origin.getX() + 4.5, origin.getY() + 1.1, origin.getZ() + 2.5); // 距核心 ~4.1 格
        h.getLevel().addFreshEntity(farMaggot);
        for (int t = 0; t < 11; t++) {
            MaggotThermoReactorBlockEntity.serverTick(h.getLevel(), corePos, h.getLevel().getBlockState(corePos), reactor);
        }
        float farEffMass = reactor.getEffectiveMaggotMass();

        h.assertTrue(nearEffMass > farEffMass + 0.25f,
                "Maggot closer to core has significantly higher thermal efficiency than far-corner maggot");
        h.assertTrue(MaggotThermoReactorBlockEntity.distanceEfficiency(1.0)
                        > MaggotThermoReactorBlockEntity.distanceEfficiency(5.0),
                "Distance efficiency monotonically decreases outward");

        h.succeed();
    }

    @GameTest(maxTicks = 120)
    public void reactorDisablesOwnerTeleportAndSwarmJarBatchManagesMaggots(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 1.5, 1.5);
        BlockPos corePos = h.absolutePos(new BlockPos(4, 2, 4));

        // 搭建 3×3×3 多方块温差反应堆
        h.getLevel().setBlockAndUpdate(corePos, JRBlocks.MAGGOT_THERMO_REACTOR.defaultBlockState());
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) continue;
                h.getLevel().setBlockAndUpdate(corePos.offset(dx, 0, dz), Blocks.COPPER_BLOCK.defaultBlockState());
                h.getLevel().setBlockAndUpdate(corePos.offset(dx, 1, dz), Blocks.GLASS.defaultBlockState());
                h.getLevel().setBlockAndUpdate(corePos.offset(dx, 2, dz), Blocks.GLASS.defaultBlockState());
            }
        }
        MaggotThermoReactorBlockEntity reactor =
                (MaggotThermoReactorBlockEntity) h.getLevel().getBlockEntity(corePos);
        h.assertTrue(reactor != null && reactor.revalidateStructure(h.getLevel()), "3x3x3 reactor formed");

        // 1. 测试反应堆内发电时禁止向远方主人传送 & 禁止自然消失
        MaggotEntity worker = JREntities.MAGGOT.create(h.getLevel(), EntitySpawnReason.COMMAND);
        h.assertTrue(worker != null, "Worker maggot created");
        worker.configureAsArtificial();
        worker.tame(player);
        worker.setPos(corePos.getX() + 0.5, corePos.getY() + 1.15, corePos.getZ() + 0.5);
        h.getLevel().addFreshEntity(worker);

        for (int t = 0; t < 15; t++) {
            MaggotThermoReactorBlockEntity.serverTick(h.getLevel(), corePos, h.getLevel().getBlockState(corePos), reactor);
        }
        // 把主人瞬移到 40 格外，确认蛆娘被锁定值班且不会传送出来
        player.teleportTo(corePos.getX() + 40.5, corePos.getY() + 1.0, corePos.getZ() + 0.5);
        h.assertTrue(worker.isOnReactorDuty(), "Maggot inside formed reactor enters reactor duty");
        h.assertTrue(!worker.shouldTryTeleportToOwner(), "Reactor duty disables owner teleport");
        h.assertTrue(!worker.removeWhenFarAway(5000.0), "Reactor duty prevents despawn");
        h.assertTrue(!worker.isPushable(), "Reactor duty disables O(N^2) entity pushing for TPS optimization");
        for (int t = 0; t < 20; t++) {
            MaggotThermoReactorBlockEntity.serverTick(h.getLevel(), corePos, h.getLevel().getBlockState(corePos), reactor);
            worker.tick();
        }
        h.assertTrue(worker.distanceToSqr(corePos.getX() + 0.5, corePos.getY() + 1.15, corePos.getZ() + 0.5) < 4.0,
                "Worker maggot stays safely inside reactor when owner moves 40 blocks away");
        // 移出反应堆后超过 60 tick 自动恢复正常可推动与可传送状态
        worker.setPos(corePos.getX() + 10.5, corePos.getY() + 1.0, corePos.getZ() + 0.5);
        for (int t = 0; t < 65; t++) {
            worker.tick();
        }
        h.assertTrue(!worker.isOnReactorDuty() && worker.isPushable(),
                "Leaving reactor restores normal entity pushing and AI once duty expires");
        worker.discard();

        // 2. 测试「蛆娘群收纳罐」一键群吸、单只放出与整罐倒入反应堆（无损保留属性 + 自动防传送）
        Vec3 clusterPos = h.absoluteVec(new Vec3(2.5, 2.1, 2.5));
        for (int i = 0; i < 6; i++) {
            MaggotEntity m = JREntities.MAGGOT.create(h.getLevel(), EntitySpawnReason.COMMAND);
            h.assertTrue(m != null, "Swarm maggot created");
            if (i < 3) {
                m.configureAsArtificial();
                m.tame(player);
                if (i == 0) {
                    m.setFlavorType(MaggotEntity.FLAVOR_GLOW);
                    m.setCustomName(Component.literal("发电小队长"));
                }
            } else {
                m.configureAsWild();
            }
            m.setPos(clusterPos.x + (i % 3) * 0.4, clusterPos.y, clusterPos.z + (i / 3) * 0.4);
            h.getLevel().addFreshEntity(m);
        }

        ItemStack jar = new ItemStack(JRItems.Companion.getMAGGOT_SWARM_JAR());
        int scooped = MaggotSwarmJarItem.scoopNearby(h.getLevel(), jar, clusterPos, player);
        h.assertTrue(scooped == 6 && MaggotSwarmJarItem.getCount(jar) == 6,
                "Swarm jar scoops all 6 nearby maggots in one click");

        // 精准放出 1 只
        int oneOut = MaggotSwarmJarItem.releaseFromJar(h.getLevel(), jar,
                clusterPos.x, clusterPos.y, clusterPos.z, player, false, false);
        h.assertTrue(oneOut == 1 && MaggotSwarmJarItem.getCount(jar) == 5,
                "Sneak-release drops exactly 1 maggot leaving 5 in jar");

        // 其余 5 只一次性全部倒进反应堆并自动锁定防传送
        double[] target = reactor.getSpawnTargetCoords();
        int poured = MaggotSwarmJarItem.releaseFromJar(h.getLevel(), jar,
                target[0], target[1], target[2], player, true, true);
        h.assertTrue(poured == 5 && MaggotSwarmJarItem.getCount(jar) == 0,
                "Bulk pour empties remaining 5 maggots into reactor");

        List<MaggotEntity> inside = h.getLevel().getEntitiesOfClass(MaggotEntity.class,
                reactor.getBounds().innerBox(corePos.getY()));
        h.assertTrue(inside.size() == 5, "All 5 poured maggots are inside reactor chamber");
        boolean foundLeader = false;
        for (MaggotEntity m : inside) {
            h.assertTrue(m.isOnReactorDuty(), "Poured maggots immediately get reactor anti-teleport duty");
            if (m.hasCustomName() && "发电小队长".equals(m.getCustomName().getString())
                    && m.getFlavorType() == MaggotEntity.FLAVOR_GLOW && m.isTame()) {
                foundLeader = true;
            }
        }
        h.assertTrue(foundLeader, "Swarm jar preserves custom name, glow flavor, and tamed state losslessly");

        h.succeed();
    }

    @GameTest(maxTicks = 120)
    public void reactorPortCryoCoolerAndOverheatDamageWork(GameTestHelper h) {
        BlockPos corePos = h.absolutePos(new BlockPos(4, 2, 4));
        BlockPos wallPortPos = corePos.offset(1, 1, 0);   // 嵌在玻璃壁上的匠魂式端口
        BlockPos cellPos = corePos.offset(2, 1, 0);       // 紧贴墙壁端口接蓄电舱

        h.getLevel().setBlockAndUpdate(corePos, JRBlocks.MAGGOT_THERMO_REACTOR.defaultBlockState());
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                // 下方铺一层「极寒超导散热块」
                h.getLevel().setBlockAndUpdate(corePos.offset(dx, -1, dz), JRBlocks.MAGGOT_CRYO_COOLER.defaultBlockState());
                if (dx == 0 && dz == 0) continue;
                h.getLevel().setBlockAndUpdate(corePos.offset(dx, 0, dz), Blocks.COPPER_BLOCK.defaultBlockState());
                h.getLevel().setBlockAndUpdate(corePos.offset(dx, 1, dz), Blocks.GLASS.defaultBlockState());
                h.getLevel().setBlockAndUpdate(corePos.offset(dx, 2, dz), Blocks.GLASS.defaultBlockState());
            }
        }
        // 把东面玻璃壁中央换成「蛆团反应堆端口」，外接 1M 蓄电舱
        h.getLevel().setBlockAndUpdate(wallPortPos, JRBlocks.MAGGOT_REACTOR_PORT.defaultBlockState());
        h.getLevel().setBlockAndUpdate(cellPos, JRBlocks.MAGGOT_ENERGY_CELL.defaultBlockState());

        MaggotThermoReactorBlockEntity reactor =
                (MaggotThermoReactorBlockEntity) h.getLevel().getBlockEntity(corePos);
        MaggotReactorPortBlockEntity port =
                (MaggotReactorPortBlockEntity) h.getLevel().getBlockEntity(wallPortPos);
        MaggotEnergyCellBlockEntity cell =
                (MaggotEnergyCellBlockEntity) h.getLevel().getBlockEntity(cellPos);
        h.assertTrue(reactor != null && port != null && cell != null, "Reactor, port, and cell exist");

        h.assertTrue(reactor.revalidateStructure(h.getLevel()), "Multiblock forms cleanly with wall port");
        h.assertTrue(port.resolveMaster() == reactor, "Wall port automatically binds to master reactor");
        h.assertTrue(h.getLevel().getBlockState(wallPortPos).getValue(MaggotReactorPortBlock.LINKED),
                "Wall port enters LINKED visual state");

        // 通过墙壁端口（模拟漏斗）注入腐肉底物！
        h.assertTrue(port.canPlaceItemThroughFace(0, new ItemStack(Items.ROTTEN_FLESH), net.minecraft.core.Direction.EAST),
                "Port accepts food substrate via hopper interface");
        port.setItem(0, new ItemStack(Items.ROTTEN_FLESH, 6));

        // 放入 10 只真实活体蛆娘
        for (int i = 0; i < 10; i++) {
            MaggotEntity m = JREntities.MAGGOT.create(h.getLevel(), EntitySpawnReason.COMMAND);
            h.assertTrue(m != null, "Maggot created");
            m.configureAsArtificial();
            m.setPos(corePos.getX() + 0.5, corePos.getY() + 1.15, corePos.getZ() + 0.5);
            h.getLevel().addFreshEntity(m);
        }

        // 运行 50 ticks，验证：极寒散热块把冷端压到 -45°C 以下 + 端口向蓄电舱出电 + TeamReborn Energy 暴露
        for (int t = 0; t < 50; t++) {
            MaggotThermoReactorBlockEntity.serverTick(h.getLevel(), corePos, h.getLevel().getBlockState(corePos), reactor);
            MaggotReactorPortBlockEntity.serverTick(h.getLevel(), wallPortPos, h.getLevel().getBlockState(wallPortPos), port);
            MaggotEnergyCellBlockEntity.serverTick(h.getLevel(), cellPos, h.getLevel().getBlockState(cellPos), cell);
        }

        h.assertTrue(reactor.getSubstrateFuel() > 0, "Reactor consumed food injected through wall port");
        h.assertTrue(reactor.getColdTemp() < -45.0f, "Cryo superconducting cooler cools far below blue ice (<-45C)");
        h.assertTrue(reactor.getHotTemp() < 46.0f, "Cryo cooler holds hot-side safely below overheating threshold");
        h.assertTrue(reactor.getLastOutputFe() > 500L, "Cryo delta-T drives massive FE/t output");
        h.assertTrue(cell.getEnergy() > 10_000L, "Energy outputs cleanly through wall port into adjacent cell");
        EnergyStorage portApi = EnergyStorage.SIDED.find(h.getLevel(), wallPortPos, net.minecraft.core.Direction.EAST);
        h.assertTrue(portApi != null && portApi.supportsExtraction() && !portApi.supportsInsertion(),
                "Wall port exposes output-only TeamReborn Energy API");

        // 高温灼伤 & 热死惩罚测试：把下方极寒散热块全部换成岩浆块并放入残血人工蛆娘，确认过热会造成真实伤害并致死
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                h.getLevel().setBlockAndUpdate(corePos.offset(dx, -1, dz), Blocks.MAGMA_BLOCK.defaultBlockState());
            }
        }
        // 把先前 10 只蛆娘都设为 3 点血，方便在短时间内观测真实热伤与热死
        List<MaggotEntity> workers = h.getLevel().getEntitiesOfClass(MaggotEntity.class,
                reactor.getBounds().innerBox(corePos.getY()));
        for (MaggotEntity m : workers) {
            m.setHealth(3.0f);
        }
        int aliveBefore = workers.size();

        for (int t = 0; t < 90; t++) {
            MaggotThermoReactorBlockEntity.serverTick(h.getLevel(), corePos, h.getLevel().getBlockState(corePos), reactor);
        }

        int aliveAfter = h.getLevel().getEntitiesOfClass(MaggotEntity.class,
                reactor.getBounds().innerBox(corePos.getY()), MaggotEntity::isAlive).size();
        h.assertTrue(reactor.getHotTemp() >= 48.0f, "Uncooled magma-heated reactor reaches overheating threshold");
        h.assertTrue(aliveAfter < aliveBefore, "Severe overheating injures and kills maggots inside as penalty");

        h.succeed();
    }

    @GameTest(maxTicks = 120)
    public void energyCellRodChargingBioWireAndIncubatorBoostWork(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, 4.5, 4.5);
        BlockPos cellA = h.absolutePos(new BlockPos(2, 2, 4));
        BlockPos wire1 = h.absolutePos(new BlockPos(3, 2, 4));
        BlockPos wire2 = h.absolutePos(new BlockPos(4, 2, 4));
        BlockPos cellB = h.absolutePos(new BlockPos(5, 2, 4));
        BlockPos incPos = h.absolutePos(new BlockPos(4, 2, 3));

        h.getLevel().setBlockAndUpdate(cellA, JRBlocks.MAGGOT_ENERGY_CELL.defaultBlockState());
        h.getLevel().setBlockAndUpdate(wire1, JRBlocks.ASCARIS_NERVE_CORD.defaultBlockState());
        h.getLevel().setBlockAndUpdate(wire2, JRBlocks.ASCARIS_NERVE_CORD.defaultBlockState());
        h.getLevel().setBlockAndUpdate(cellB, JRBlocks.MAGGOT_ENERGY_CELL.defaultBlockState());
        h.getLevel().setBlockAndUpdate(incPos, JRBlocks.MAGGOT_INCUBATOR.defaultBlockState());

        MaggotEnergyCellBlockEntity beA = (MaggotEnergyCellBlockEntity) h.getLevel().getBlockEntity(cellA);
        MaggotEnergyCellBlockEntity beB = (MaggotEnergyCellBlockEntity) h.getLevel().getBlockEntity(cellB);
        MaggotIncubatorBlockEntity inc = (MaggotIncubatorBlockEntity) h.getLevel().getBlockEntity(incPos);
        h.assertTrue(beA != null && beB != null && inc != null, "All test block entities exist");

        // 给 A 蓄电舱充 500,000 FE（容量 1M），并通过充电 UI 菜单放入一根没电的基础电动末地烛
        beA.setEnergyDirect(500_000L);
        beA.onEnergyCommitted();

        MaggotEnergyCellMenu menu = (MaggotEnergyCellMenu) beA.createMenu(1, player.getInventory(), player);
        h.assertTrue(menu != null && menu.getEnergy() == 500_000L && menu.getCapacity() == 1_000_000L,
                "Energy cell UI menu opens and syncs exact 1M FE data");

        ItemStack emptyRod = new ItemStack(JRItems.Companion.getBASIC_ELECTRIC_ROD());
        ElectricRodItem rodItem = (ElectricRodItem) emptyRod.getItem();
        rodItem.setStoredEnergy(emptyRod, 0L);
        h.assertTrue(menu.getSlot(0).mayPlace(emptyRod), "Charging UI slot accepts ElectricRodItem");
        h.assertTrue(!menu.getSlot(0).mayPlace(new ItemStack(Items.COBBLESTONE)),
                "Charging UI slot rejects non-chargeable items");
        menu.getSlot(0).set(emptyRod);

        // 培养箱放入无菌粉白蛆卵
        h.assertTrue(inc.insertEgg(player), "Incubator accepts egg");
        int initialProgress = inc.getProgress();

        // 运行 25 ticks
        for (int t = 0; t < 25; t++) {
            MaggotEnergyCellBlockEntity.serverTick(h.getLevel(), cellA, h.getLevel().getBlockState(cellA), beA);
            MaggotEnergyCellBlockEntity.serverTick(h.getLevel(), cellB, h.getLevel().getBlockState(cellB), beB);
        }

        ItemStack chargedRod = beA.takeChargingItem();
        h.assertTrue(rodItem.getStoredEnergy(chargedRod) == rodItem.getEnergyCapacity(chargedRod),
                "Electric rod reaches 100% charge via energy cell UI slot");
        h.assertTrue(beB.getEnergy() > 10_000L,
                "Ascaris nerve cord conducts bio-electricity from cell A to cell B");
        h.assertTrue(inc.getProgress() > initialProgress + 10,
                "Bio-wire power accelerates incubator egg hatching");

        // 验证便携蓄电舱物品能量保存 + TeamReborn Energy ITEM API 充放电（1M 上限）
        ItemStack portableCell = new ItemStack(JRBlocks.MAGGOT_ENERGY_CELL.asItem());
        MaggotEnergyCellBlockItem.setStoredEnergy(portableCell, 123_456L);
        h.assertTrue(MaggotEnergyCellBlockItem.getStoredEnergy(portableCell) == 123_456L,
                "Portable energy cell retains exact stored energy");

        ItemStack[] ref = new ItemStack[]{portableCell};
        EnergyStorage itemApi = ContainerItemContext.ofSingleSlot(new SingleStackStorage() {
            @Override
            protected ItemStack getStack() {
                return ref[0];
            }

            @Override
            protected void setStack(ItemStack stack) {
                ref[0] = stack;
            }
        }).find(EnergyStorage.ITEM);
        h.assertTrue(itemApi != null && itemApi.getAmount() == 123_456L && itemApi.getCapacity() == 1_000_000L,
                "TeamReborn Energy ITEM API reads 1M portable cell energy");
        try (Transaction tx = Transaction.openOuter()) {
            long added = itemApi.insert(10_000L, tx);
            h.assertTrue(added == 10_000L, "TeamReborn Energy ITEM API inserts into portable cell");
            tx.commit();
        }
        h.assertTrue(MaggotEnergyCellBlockItem.getStoredEnergy(ref[0]) == 133_456L,
                "Portable cell stack updated after committed item energy insert");

        h.succeed();
    }
}
