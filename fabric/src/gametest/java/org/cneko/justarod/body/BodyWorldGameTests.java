package org.cneko.justarod.body;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.SavedDataStorage;
import org.cneko.justarod.test.MockPlayers;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.io.IOException;

public class BodyWorldGameTests {
    @GameTest(maxTicks = 20)
    public void dimensionTypeIsRegistered(GameTestHelper h) {
        var key = ResourceKey.create(Registries.DIMENSION_TYPE,
                Identifier.fromNamespaceAndPath("justarod", "inside_body"));
        h.assertTrue(h.getLevel().registryAccess().lookupOrThrow(Registries.DIMENSION_TYPE).get(key).isPresent(),
                "Body dimension type must load from the mod's data pack");
        var resource = h.getLevel().getServer().getResourceManager().getResource(
                Identifier.fromNamespaceAndPath("justarod", "dimension/inside_body.json"));
        h.assertTrue(resource.isPresent(), "Body dimension definition must remain present while disabled");
        try (var reader = resource.orElseThrow().openAsReader()) {
            var parsed = LevelStem.CODEC.parse(RegistryOps.create(JsonOps.INSTANCE, h.getLevel().registryAccess()),
                    JsonParser.parseReader(reader));
            h.assertTrue(parsed.result().isPresent(), "Body dimension JSON must parse: " + parsed.error());
        } catch (IOException e) {
            throw new AssertionError("Cannot read body dimension definition", e);
        }
        h.succeed();
    }

    @GameTest(maxTicks = 20)
    public void regionsStayUniqueAcrossSaveAndReset(GameTestHelper h) {
        BodyRegionData data = new BodyRegionData();
        Set<Long> centers = new HashSet<>();
        UUID first = UUID.randomUUID();
        long old = data.regionFor(first);
        for (int i = 0; i < 10000; i++) {
            long slot = data.regionFor(UUID.randomUUID());
            long center = (((long) BodyRegionData.centerX(slot)) << 32)
                    ^ (BodyRegionData.centerZ(slot) & 0xffffffffL);
            h.assertTrue(centers.add(center), "Each slot must have a unique center");
            h.assertTrue(BodyRegionData.contains(slot, BodyRegionData.centerX(slot), BodyRegionData.centerZ(slot)),
                    "The slot center must be inside its region");
            h.assertTrue(!BodyRegionData.contains(old, BodyRegionData.centerX(slot), BodyRegionData.centerZ(slot)),
                    "Another owner's center must not be inside the first owner's region");
        }
        long last = BodyRegionData.CAPACITY - 1;
        h.assertTrue(Math.abs(BodyRegionData.centerX(last)) + BodyRegionData.REGION_X / 2 < 30_000_000
                        && Math.abs(BodyRegionData.centerZ(last)) + BodyRegionData.REGION_Z / 2 < 30_000_000,
                "Even the last allocatable region must stay inside the coordinate limit");
        long fresh = data.reset(first);
        h.assertTrue(fresh != old, "Reset must retire the former slot");
        UUID visitor = UUID.randomUUID();
        data.putVisit(visitor, new BodyRegionData.Visit(first, fresh, "minecraft:overworld",
                12.5, 70, -8.5, 45, 10));
        BodyRegionData loaded = BodyRegionData.fromTag(data.toTag());
        h.assertTrue(loaded.regionFor(first) == fresh, "Save reload must retain current ownership");
        h.assertTrue(loaded.visit(visitor).slot() == fresh && loaded.visit(visitor).x() == 12.5,
                "Save reload must retain visitor return information");
        h.assertTrue(loaded.regionFor(UUID.randomUUID()) > fresh, "Retired slots must not be reused");
        h.succeed();
    }

    @GameTest(maxTicks = 20)
    public void worldSavedDataSurvivesDiskReload(GameTestHelper h) {
        var server = h.getLevel().getServer();
        UUID owner = UUID.randomUUID();
        BodyRegionData data = BodyRegionData.get(server);
        long slot = data.regionFor(owner);
        data.markInitialized(slot);
        data.markPlayerAnatomy(slot);
        data.markPlayerIntestines(slot);
        data.markVerticalPlayerAnatomy(slot);
        long expanded = data.regionFor(UUID.randomUUID());
        data.markInitialized(expanded);
        data.markPlayerAnatomy(expanded);
        data.markExpandedPlayerAnatomy(expanded);
        server.overworld().getDataStorage().saveAndJoin();
        // 26.x stores a dimension's SavedData under its own dimensions/<namespace>/<path>/data folder.
        var dataFolder = server.getWorldPath(LevelResource.ROOT)
                .resolve("dimensions/minecraft/overworld/data");
        try (var reloaded = new SavedDataStorage(dataFolder,
                server.getFixerUpper(), server.registryAccess())) {
            BodyRegionData fromDisk = reloaded.get(BodyRegionData.TYPE);
            h.assertTrue(fromDisk != null && fromDisk.currentRegion(owner) == slot,
                    "SavedData must reload ownership from the world data folder");
            h.assertTrue(fromDisk.hasPlayerAnatomy(slot), "The player anatomy layout must survive a server restart");
            h.assertTrue(fromDisk.hasPlayerIntestines(slot), "The intestinal expansion must survive a server restart");
            h.assertTrue(fromDisk.playerLayout(slot) == PlayerBodyAnatomy.Layout.VERTICAL,
                    "The legacy vertical layout keeps its saved coordinates");
            h.assertTrue(fromDisk.playerLayout(expanded) == PlayerBodyAnatomy.Layout.EXPANDED,
                    "The expanded layout must survive a server restart");
        }
        h.succeed();
    }

    @GameTest(maxTicks = 40)
    public void hostDeathAllocatesFreshRegion(GameTestHelper h) {
        var host = MockPlayers.serverPlayerInLevel(h);
        host.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        BodyRegionData data = BodyRegionData.get(h.getLevel().getServer());
        long old = data.regionFor(host.getUUID());
        host.die(host.damageSources().genericKill());
        h.assertTrue(data.currentRegion(host.getUUID()) != old,
                "A host death must retire the old region and assign a new one");
        h.succeed();
    }

    @GameTest(maxTicks = 40)
    public void ascarisRegionPersistsAcrossHostReentryAndRetiresOnDeath(GameTestHelper h) {
        var server = h.getLevel().getServer();
        var owner = MockPlayers.serverPlayerInLevel(h);
        owner.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);

        var ascaris = org.cneko.justarod.entity.JREntities.ASCARIS.create(
                h.getLevel(), net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        h.assertTrue(ascaris != null, "Ascaris entity must create cleanly");
        ascaris.setPos(owner.getX() + 1.5, owner.getY(), owner.getZ());
        ascaris.setTame(true, true);
        ascaris.tame(owner);
        h.getLevel().addFreshEntity(ascaris);

        BodyRegionData data = BodyRegionData.get(server);
        UUID originalRegionOwner = ascaris.getBodyRegionOwnerUuid();
        long originalSlot = data.regionFor(originalRegionOwner);

        // Round-trip HOST_ASCARIS visit through NBT
        BodyRegionData temp = new BodyRegionData();
        long tempSlot = temp.regionFor(originalRegionOwner);
        UUID visitorUuid = UUID.randomUUID();
        temp.putVisit(visitorUuid, new BodyRegionData.Visit(originalRegionOwner, tempSlot,
                "minecraft:overworld", 10.5, 80, -4.5, 90f, 5f,
                BodyRegionData.HOST_ASCARIS, ascaris.getUUID(), true));
        BodyRegionData reloaded = BodyRegionData.fromTag(temp.toTag());
        var loadedVisit = reloaded.visit(visitorUuid);
        h.assertTrue(loadedVisit != null && loadedVisit.isAscaris()
                        && loadedVisit.host().equals(originalRegionOwner)
                        && loadedVisit.hostEntityUuid().equals(ascaris.getUUID())
                        && loadedVisit.yandereCling(),
                "Ascaris visit metadata (including yandereCling) must survive NBT round-trip");

        // Enter owner's host body and summon back -> must preserve the exact same body region UUID & slot!
        h.assertTrue(org.cneko.justarod.ascaris.AscarisHostController.enterHostBody(ascaris, owner, "manual"),
                "Ascaris enters owner host body");
        var restored = org.cneko.justarod.ascaris.AscarisHostController.summonFromHostBody(owner, false, false);
        h.assertTrue(restored != null, "Ascaris summons back out of owner host body");
        h.assertTrue(restored.getBodyRegionOwnerUuid().equals(originalRegionOwner),
                "Summoned Ascaris must keep her original body region owner UUID");
        h.assertTrue(data.regionFor(restored.getBodyRegionOwnerUuid()) == originalSlot,
                "Summoned Ascaris must keep her exact same body region slot");

        // Death retires old region and assigns a fresh slot
        restored.die(restored.damageSources().genericKill());
        h.assertTrue(data.currentRegion(originalRegionOwner) != originalSlot,
                "Ascaris death must retire her former body region slot");

        // All 12 custom Ascaris anatomy blocks must register with collectible BlockItems
        net.minecraft.world.level.block.Block[] anatomyBlocks = {
                org.cneko.justarod.block.JRBlocks.ASCARIS_CUTICLE,
                org.cneko.justarod.block.JRBlocks.ASCARIS_MUSCLE,
                org.cneko.justarod.block.JRBlocks.ASCARIS_MUCOSA,
                org.cneko.justarod.block.JRBlocks.ASCARIS_MUCOSA_STAIRS,
                org.cneko.justarod.block.JRBlocks.ASCARIS_NERVE_CORD,
                org.cneko.justarod.block.JRBlocks.ASCARIS_EXCRETORY_MEMBRANE,
                org.cneko.justarod.block.JRBlocks.ASCARIS_INTESTINAL_MEMBRANE,
                org.cneko.justarod.block.JRBlocks.ASCARIS_PSEUDOCOELOM_MEMBRANE,
                org.cneko.justarod.block.JRBlocks.ASCARIS_UTERINE_WALL,
                org.cneko.justarod.block.JRBlocks.ASCARIS_EGG_SAC,
                org.cneko.justarod.block.JRBlocks.ASCARIS_OVARY_TISSUE,
                org.cneko.justarod.block.JRBlocks.ASCARIS_CHYME_BLOCK,
                org.cneko.justarod.block.JRBlocks.ASCARIS_MICROVILLI,
                org.cneko.justarod.block.JRBlocks.ASCARIS_WARM_CUSHION
        };
        for (var block : anatomyBlocks) {
            h.assertTrue(block.asItem() != net.minecraft.world.item.Items.AIR,
                    "Custom Ascaris anatomy block must have a collectible item: " + block);
        }
        h.succeed();
    }

    @GameTest(maxTicks = 40)
    public void customAscarisAnatomyBlocksHaveWorkingGameplayFeatures(GameTestHelper h) {
        var level = h.getLevel();
        var player = MockPlayers.serverPlayerInLevel(h);
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);

        // 1. 甜味食糜团：4 口可食用 + 3 种甜食风味（粉蜜 / 发光浆果夜视 / 蜂蜜金苹伤害吸收）
        var chymePos = h.absolutePos(new net.minecraft.core.BlockPos(2, 2, 2));
        level.setBlockAndUpdate(chymePos, org.cneko.justarod.block.JRBlocks.ASCARIS_CHYME_BLOCK.defaultBlockState());
        player.getFoodData().setFoodLevel(6);
        var hitChyme = new net.minecraft.world.phys.BlockHitResult(
                net.minecraft.world.phys.Vec3.atCenterOf(chymePos), net.minecraft.core.Direction.UP, chymePos, false);
        level.getBlockState(chymePos).useWithoutItem(level, player, hitChyme);
        h.assertTrue(player.getFoodData().getFoodLevel() == 10, "Eating chyme restores 4 food");
        h.assertTrue(level.getBlockState(chymePos).getValue(org.cneko.justarod.block.ascaris.AscarisChymeBlock.BITES) == 1,
                "First bite increments chyme bites to 1");
        for (int i = 0; i < 3; i++) {
            player.getFoodData().setFoodLevel(6);
            level.getBlockState(chymePos).useWithoutItem(level, player, hitChyme);
        }
        h.assertTrue(level.getBlockState(chymePos).isAir(), "4th bite finishes the chyme block cleanly");

        // 1b. 发光浆果风味食糜 -> 夜视 & 亮度 12；蜂蜜金苹风味食糜 -> 伤害吸收 & 6 饱食
        var glowState = org.cneko.justarod.block.JRBlocks.ASCARIS_CHYME_BLOCK.defaultBlockState()
                .setValue(org.cneko.justarod.block.ascaris.AscarisChymeBlock.FLAVOR,
                        org.cneko.justarod.block.ascaris.AscarisChymeBlock.FLAVOR_GLOW);
        h.assertTrue(glowState.getLightEmission() == 12, "Glow-berry chyme emits light level 12");
        level.setBlockAndUpdate(chymePos, glowState);
        level.getBlockState(chymePos).useWithoutItem(level, player, hitChyme);
        h.assertTrue(player.hasEffect(net.minecraft.world.effect.MobEffects.NIGHT_VISION),
                "Glow-berry chyme grants Night Vision");

        var honeyState = org.cneko.justarod.block.JRBlocks.ASCARIS_CHYME_BLOCK.defaultBlockState()
                .setValue(org.cneko.justarod.block.ascaris.AscarisChymeBlock.FLAVOR,
                        org.cneko.justarod.block.ascaris.AscarisChymeBlock.FLAVOR_HONEY_GOLD);
        h.assertTrue(honeyState.getLightEmission() == 10, "Honey-gold chyme emits light level 10");
        level.setBlockAndUpdate(chymePos, honeyState);
        player.getFoodData().setFoodLevel(10);
        level.getBlockState(chymePos).useWithoutItem(level, player, hitChyme);
        h.assertTrue(player.getFoodData().getFoodLevel() == 16
                        && player.hasEffect(net.minecraft.world.effect.MobEffects.ABSORPTION),
                "Honey-gold chyme restores 6 food and grants Absorption");

        // 1c. 「暖腹余温」增益可完全阻断生食野生蛔虫感染
        player.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                org.cneko.justarod.effect.JREffects.Companion.getWARM_BELLY_EFFECT(), 400, 0));
        ((org.cneko.justarod.entity.Pregnant) (Object) player).setAscaris(0);
        for (int i = 0; i < 20; i++) {
            org.cneko.justarod.ascaris.AscarisInfectionController.onFinishConsuming(
                    player, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ROTTEN_FLESH));
        }
        h.assertTrue(((org.cneko.justarod.entity.Pregnant) (Object) player).getAscaris() == 0,
                "Warm Belly effect blocks wild raw-food Ascaris infection");

        // 2. 蛔虫神经索：右键触发兴奋态，输出强度 10 的红石脉冲并在 16 tick 后恢复
        var nervePos = h.absolutePos(new net.minecraft.core.BlockPos(3, 2, 2));
        level.setBlockAndUpdate(nervePos, org.cneko.justarod.block.JRBlocks.ASCARIS_NERVE_CORD.defaultBlockState());
        var hitNerve = new net.minecraft.world.phys.BlockHitResult(
                net.minecraft.world.phys.Vec3.atCenterOf(nervePos), net.minecraft.core.Direction.UP, nervePos, false);
        level.getBlockState(nervePos).useWithoutItem(level, player, hitNerve);
        h.assertTrue(level.getBlockState(nervePos).getValue(org.cneko.justarod.block.ascaris.AscarisNerveCordBlock.EXCITED),
                "Right-clicking nerve cord excites it");
        h.assertTrue(level.getBlockState(nervePos).getSignal(level, nervePos, net.minecraft.core.Direction.NORTH) == 10,
                "Excited nerve cord emits bio-electric redstone signal 10");

        // 3. 蛔虫排泄管膜：右键清除中毒等负面效果
        var excPos = h.absolutePos(new net.minecraft.core.BlockPos(4, 2, 2));
        level.setBlockAndUpdate(excPos, org.cneko.justarod.block.JRBlocks.ASCARIS_EXCRETORY_MEMBRANE.defaultBlockState());
        org.cneko.justarod.block.ascaris.AscarisExcretoryMembraneBlock.clearCooldown(player.getUUID());
        player.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.POISON, 200, 0));
        var hitExc = new net.minecraft.world.phys.BlockHitResult(
                net.minecraft.world.phys.Vec3.atCenterOf(excPos), net.minecraft.core.Direction.UP, excPos, false);
        level.getBlockState(excPos).useWithoutItem(level, player, hitExc);
        h.assertTrue(!player.hasEffect(net.minecraft.world.effect.MobEffects.POISON),
                "Excretory membrane detoxes harmful Poison effect");

        // 4. 蛔虫卵囊块：空手右键剥离产出蛔虫卵胶囊
        var eggPos = h.absolutePos(new net.minecraft.core.BlockPos(5, 2, 2));
        level.setBlockAndUpdate(eggPos, org.cneko.justarod.block.JRBlocks.ASCARIS_EGG_SAC.defaultBlockState());
        var hitEgg = new net.minecraft.world.phys.BlockHitResult(
                net.minecraft.world.phys.Vec3.atCenterOf(eggPos), net.minecraft.core.Direction.UP, eggPos, false);
        level.getBlockState(eggPos).useWithoutItem(level, player, hitEgg);
        h.assertTrue(level.getBlockState(eggPos).isAir(), "Harvesting egg sac consumes block");
        h.assertTrue(player.getInventory().countItem(org.cneko.justarod.item.JRItems.Companion.getASCARIS_EGG_CAPSULE()) >= 1,
                "Harvesting egg sac yields Ascaris Egg Capsule");

        // 4.5 柔暖体腔软垫：右键依偎回血并清除疲劳与宫寒
        var cushionPos = h.absolutePos(new net.minecraft.core.BlockPos(6, 2, 2));
        level.setBlockAndUpdate(cushionPos, org.cneko.justarod.block.JRBlocks.ASCARIS_WARM_CUSHION.defaultBlockState());
        org.cneko.justarod.block.ascaris.AscarisWarmCushionBlock.clearCooldown(player.getUUID());
        player.setHealth(12.0f);
        ((org.cneko.justarod.entity.Pregnant) (Object) player).setFatigue(5000);
        ((org.cneko.justarod.entity.Pregnant) (Object) player).setUterineCold(5000);
        var hitCushion = new net.minecraft.world.phys.BlockHitResult(
                net.minecraft.world.phys.Vec3.atCenterOf(cushionPos), net.minecraft.core.Direction.UP, cushionPos, false);
        level.getBlockState(cushionPos).useWithoutItem(level, player, hitCushion);
        h.assertTrue(player.getHealth() > 12.0f, "Snuggling on warm body cushion heals player");
        h.assertTrue(((org.cneko.justarod.entity.Pregnant) (Object) player).getFatigue() == 0
                        && ((org.cneko.justarod.entity.Pregnant) (Object) player).getUterineCold() == 0,
                "Snuggling on warm body cushion clears fatigue and uterine cold");

        // 5. 解剖区域识别覆盖全部器官（含体温暖窝）
        long slot = 0L;
        int cx = BodyRegionData.centerX(slot);
        int cz = BodyRegionData.centerZ(slot);
        h.assertTrue(AscarisBodyInteractions.detectZone(slot, cx + 2, AscarisAnatomyBuilder.FLOOR_Y + 1, cz)
                == AscarisBodyInteractions.OrganZone.WARM_NOOK, "Detects Cozy Warm Nook");
        h.assertTrue(AscarisBodyInteractions.detectZone(slot, cx + AscarisAnatomyBuilder.NERVE_RING_X, AscarisAnatomyBuilder.GUT_FLOOR_Y + 1, cz)
                == AscarisBodyInteractions.OrganZone.NERVE_RING, "Detects Circumenteric Nerve Ring");
        h.assertTrue(AscarisBodyInteractions.detectZone(slot, cx, AscarisAnatomyBuilder.GUT_FLOOR_Y + 1, cz)
                == AscarisBodyInteractions.OrganZone.INTESTINE, "Detects Straight Intestine");
        h.assertTrue(AscarisBodyInteractions.detectZone(slot, cx + AscarisAnatomyBuilder.EXCRETORY_BRIDGE_X, AscarisAnatomyBuilder.FLOOR_Y + 1, cz)
                == AscarisBodyInteractions.OrganZone.EXCRETORY, "Detects H-Shaped Excretory Bridge");
        h.assertTrue(AscarisBodyInteractions.detectZone(slot, cx, AscarisAnatomyBuilder.FLOOR_Y + 1, cz + 9)
                == AscarisBodyInteractions.OrganZone.UTERUS, "Detects Paired Uterus");
        h.assertTrue(AscarisBodyInteractions.detectZone(slot, cx + 26, AscarisAnatomyBuilder.FLOOR_Y + 1, cz + 8)
                == AscarisBodyInteractions.OrganZone.OVARY, "Detects Coiled Ovaries");

        h.runAfterDelay(20, () -> {
            h.assertTrue(!level.getBlockState(nervePos).getValue(org.cneko.justarod.block.ascaris.AscarisNerveCordBlock.EXCITED),
                    "Nerve cord bio-electric pulse relaxes after 16 ticks");
            h.succeed();
        });
    }

    @GameTest(maxTicks = 40)
    public void hardcorePhysiologyPersistenceAndBitPackingRoundTrip(GameTestHelper h) {
        BodyRegionData data = new BodyRegionData();
        UUID owner = UUID.randomUUID();
        long slot = data.regionFor(owner);
        AscarisPhysiologyState st = data.physiologyFor(slot);
        st.hydrostaticPressure = 82.0f;
        st.glycogen = 41.0f;
        st.metabolicWaste = 74.0f;
        st.temperatureC = 39.1f;
        st.ovaryProgress = 66.0f;
        st.uterineLoad = 88.0f;
        st.rectalLoad = 52.0f;
        st.drugType = AscarisPhysiologyState.DRUG_ALBENDAZOLE;
        st.drugTicks = 640;
        st.addBolus(-12.5, 1, org.cneko.justarod.block.ascaris.AscarisChymeBlock.FLAVOR_HONEY_GOLD, 72.0f);
        st.recordBreach(3, AscarisAnatomyBuilder.GUT_FLOOR_Y + 2, 4,
                AscarisPhysiologyState.ORGAN_GUT, "justarod:ascaris_intestinal_membrane");

        // 校验位打包编码与客户端解包精确一致
        int vitals = st.packVitalsInt();
        h.assertTrue((vitals & 0x7F) == 82, "Packed pressure matches 82");
        h.assertTrue(((vitals >> 7) & 0x7F) == 41, "Packed glycogen matches 41");
        h.assertTrue(((vitals >> 14) & 0x7F) == 74, "Packed waste matches 74");
        h.assertTrue(Math.abs(((300 + ((vitals >> 21) & 0x7F)) / 10.0f) - 39.1f) < 0.05f, "Packed temperature matches 39.1C");

        int organs = st.packOrgansInt();
        h.assertTrue((organs & 0x7F) == 88, "Packed uterine load matches 88");
        h.assertTrue(((organs >> 7) & 0x7F) == 52, "Packed rectal load matches 52");
        h.assertTrue(((organs >> 21) & 0x3) == AscarisPhysiologyState.DRUG_ALBENDAZOLE, "Packed drug type matches Albendazole");

        // 校验完整 NBT 存档往返与重置清理
        BodyRegionData reloaded = BodyRegionData.fromTag(data.toTag());
        h.assertTrue(reloaded.hasPhysiology(slot), "Reloaded BodyRegionData must retain physiology entry");
        AscarisPhysiologyState rs = reloaded.physiologyFor(slot);
        h.assertTrue(Math.abs(rs.hydrostaticPressure - 82.0f) < 0.1f && Math.abs(rs.glycogen - 41.0f) < 0.1f
                        && Math.abs(rs.metabolicWaste - 74.0f) < 0.1f && Math.abs(rs.temperatureC - 39.1f) < 0.1f,
                "Core physiological vitals survive NBT round-trip");
        h.assertTrue(rs.drugType == AscarisPhysiologyState.DRUG_ALBENDAZOLE && rs.drugTicks == 640,
                "Active pharmacology state survives NBT round-trip");
        h.assertTrue(rs.boluses.size() == 1 && rs.boluses.getFirst().flavor == org.cneko.justarod.block.ascaris.AscarisChymeBlock.FLAVOR_HONEY_GOLD,
                "Moving chyme boluses survive NBT round-trip");
        h.assertTrue(rs.breaches.size() == 1 && "justarod:ascaris_intestinal_membrane".equals(rs.breaches.getFirst().blockId),
                "Tissue breaches survive NBT round-trip");

        long fresh = reloaded.reset(owner);
        h.assertTrue(!reloaded.hasPhysiology(slot) && fresh != slot, "Resetting host clears retired slot physiology");
        h.succeed();
    }

    @GameTest(maxTicks = 60)
    public void hardcorePhysiologyOrgansPharmacologyAndRepairWork(GameTestHelper h) {
        var level = h.getLevel();
        var server = level.getServer();
        var player = MockPlayers.serverPlayerInLevel(h);
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);

        var ascaris = org.cneko.justarod.entity.JREntities.ASCARIS.create(
                level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        h.assertTrue(ascaris != null, "Ascaris entity created");
        ascaris.setPos(player.getX() + 1.5, player.getY(), player.getZ());
        ascaris.setTame(true, true);
        ascaris.tame(player);
        level.addFreshEntity(ascaris);

        BodyRegionData data = BodyRegionData.get(server);
        long slot = data.regionFor(ascaris.getBodyRegionOwnerUuid());
        AscarisAnatomyBuilder.build(level, slot);
        int cx = BodyRegionData.centerX(slot);
        int cz = BodyRegionData.centerZ(slot);

        // 1. 排泄横桥与肠绒毛完整度测量：破坏实体结构会真实降低生理效率！
        float fullExcEff = AscarisPhysiologyEngine.measureExcretoryBridgeEfficiency(level, slot);
        float fullVilliEff = AscarisPhysiologyEngine.measureLocalMicrovilliEfficiency(level, slot, 0);
        h.assertTrue(fullExcEff >= 0.99f && fullVilliEff >= 0.99f,
                "Intact H-shaped excretory bridge and intestinal microvilli report 100% efficiency");

        var brokenExcPos = new net.minecraft.core.BlockPos(cx + AscarisAnatomyBuilder.EXCRETORY_BRIDGE_X, AscarisAnatomyBuilder.FLOOR_Y, cz);
        level.setBlockAndUpdate(brokenExcPos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
        h.assertTrue(AscarisPhysiologyEngine.measureExcretoryBridgeEfficiency(level, slot) < fullExcEff,
                "Damaging excretory bridge reduces osmoregulation/detox efficiency");
        level.setBlockAndUpdate(brokenExcPos, org.cneko.justarod.block.JRBlocks.ASCARIS_EXCRETORY_MEMBRANE.defaultBlockState());

        // 2. 消化流水线：吞食触发咽部抽吸泵 + 生成食糜团 + 发出运动神经脉冲
        AscarisPhysiologyState st = data.physiologyFor(slot);
        st.boluses.clear();
        st.impulses.clear();
        AscarisPhysiologyEngine.onFoodSwallowed(level, slot, ascaris,
                org.cneko.justarod.block.ascaris.AscarisChymeBlock.FLAVOR_HONEY_GOLD);
        h.assertTrue(st.boluses.size() == 1 && st.boluses.getFirst().rx <= -35.0,
                "Swallowing food spawns moving chyme bolus inside pharynx");
        h.assertTrue(st.pharynxSuctionTicks > 0 && !st.impulses.isEmpty(),
                "Swallowing activates pharynx negative-pressure suction and motor nerve wave");

        // 3. 体壁破口漏压 + 体腔小细胞自主修补（且绝不覆盖玩家箱子！）
        var wallPos = new net.minecraft.core.BlockPos(cx + 2, AscarisAnatomyBuilder.GUT_FLOOR_Y + 2, cz + 4);
        var origState = level.getBlockState(wallPos);
        float pBefore = st.hydrostaticPressure;
        level.setBlockAndUpdate(wallPos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
        AscarisPhysiologyEngine.onTissueBreached(level, slot, wallPos, origState);
        h.assertTrue(st.breaches.size() == 1 && st.hydrostaticPressure < pBefore,
                "Tissue breach drops hydrostatic pressure and records repair target");

        var breach = st.breaches.getFirst();
        boolean repaired = false;
        for (int i = 0; i < 6 && !repaired; i++) {
            repaired = AscarisPhysiologyEngine.advanceCoelomocyteRepair(level, slot, breach, 20);
        }
        h.assertTrue(repaired && st.breaches.isEmpty()
                        && level.getBlockState(wallPos).is(org.cneko.justarod.block.JRBlocks.ASCARIS_INTESTINAL_MEMBRANE),
                "Coelomocyte repair autonomously restores breached tissue block");

        // 校验箱子保护：若破口处已被玩家放置箱子，修复会移除破口记录而绝不覆盖箱子！
        level.setBlockAndUpdate(wallPos, net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState());
        st.recordBreach(2, AscarisAnatomyBuilder.GUT_FLOOR_Y + 2, 4,
                AscarisPhysiologyState.ORGAN_GUT, "justarod:ascaris_intestinal_membrane");
        AscarisPhysiologyEngine.advanceCoelomocyteRepair(level, slot, st.breaches.getFirst(), 100);
        h.assertTrue(level.getBlockState(wallPos).is(net.minecraft.world.level.block.Blocks.CHEST) && st.breaches.isEmpty(),
                "Coelomocyte repair never overwrites player-placed chests");

        // 4. 双药硬核药理反差：哌嗪阻滞神经+松弛括约肌 vs 阿苯达唑断糖发热+排泄管抢救
        AscarisPhysiologyEngine.administerInternalDrug(level, slot, ascaris, AscarisPhysiologyState.DRUG_PIPERAZINE, 900);
        h.assertTrue(st.isParalyzedByPiperazine() && st.isSphincterRelaxed() && st.hydrostaticPressure <= 30.0f,
                "Piperazine causes flaccid paralysis, hydrostatic drop and sphincter relaxation");
        st.launchImpulse(0, -1, AscarisPhysiologyState.NerveImpulse.KIND_SENSORY, "");
        h.assertTrue(st.impulses.isEmpty(), "Piperazine blocks bio-electric nerve impulse propagation");

        AscarisPhysiologyEngine.administerInternalDrug(level, slot, ascaris, AscarisPhysiologyState.DRUG_ALBENDAZOLE, 400);
        h.assertTrue(st.isBlockedByAlbendazole() && st.hasFever()
                        && ascaris.getExpelledStage() == org.cneko.justarod.ascaris.AscarisEntity.EXPELLED_ALBENDAZOLE_CRITICAL,
                "Albendazole induces fever, glucose-uptake blockade and critical toxicity");
        float wasteBeforeFlush = st.metabolicWaste;
        st.glycogen = 60.0f;
        AscarisPhysiologyEngine.onExcretoryFlushed(level, slot, ascaris, player);
        h.assertTrue(st.metabolicWaste < wasteBeforeFlush && st.drugType == AscarisPhysiologyState.DRUG_NONE
                        && ascaris.getExpelledStage() == org.cneko.justarod.ascaris.AscarisEntity.EXPELLED_NONE,
                "Flushing H-shaped excretory bridge clears waste/Albendazole and rescues critical Ascaris-chan");

        // 5. 双管生殖流水线：按真实解剖从后段(x=+12)向阴门前段(x=-4)生长卵囊
        var postEgg = new net.minecraft.core.BlockPos(cx + 12, AscarisAnatomyBuilder.FLOOR_Y + 1, cz - 11);
        var antEgg = new net.minecraft.core.BlockPos(cx - 4, AscarisAnatomyBuilder.FLOOR_Y + 1, cz - 11);
        level.setBlockAndUpdate(postEgg, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(antEgg, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
        float uBefore = st.uterineLoad;
        AscarisPhysiologyEngine.triggerOviductTransfer(level, slot, st);
        h.assertTrue(st.uterineLoad > uBefore
                        && level.getBlockState(postEgg).is(org.cneko.justarod.block.JRBlocks.ASCARIS_EGG_SAC)
                        && level.getBlockState(antEgg).isAir(),
                "Oviduct transfer fills paired uterus anatomically from posterior (x=+12) toward anterior (x=-4)");

        h.succeed();
    }

    @GameTest(maxTicks = 40)
    public void playerReproductiveAnatomyAndPhysiologyWork(GameTestHelper h) {
        var server = h.getLevel().getServer();
        var level = h.getLevel();
        var host = MockPlayers.serverPlayerInLevel(h);
        var visitor = MockPlayers.serverPlayerInLevel(h);
        var hostP = (org.cneko.justarod.entity.Pregnant) (Object) host;
        hostP.setFemale(true);
        hostP.setHasUterus(true);
        hostP.setPregnant(0);
        hostP.setSterilization(false);
        hostP.setUterineCold(2000);

        BodyRegionData data = BodyRegionData.get(server);
        long slot = data.regionFor(host.getUUID());
        int cx = BodyRegionData.centerX(slot);
        int cz = BodyRegionData.centerZ(slot);

        // 1. 构建南侧生殖道（不冲突）并校验解剖结构与 SavedData 往返
        h.assertTrue(PlayerBodyReproductive.build(level, slot, hostP),
                "Reproductive tract must build cleanly in an unoccupied region");
        data.markInitialized(slot);
        data.markPlayerReproductive(slot);
        BodyRegionData roundTrip = BodyRegionData.fromTag(data.toTag());
        h.assertTrue(roundTrip.hasPlayerReproductive(slot),
                "player_reproductive flag must survive NBT round-trip");

        var valvePos = PlayerBodyReproductive.valvePos(slot);
        var cervixPos = PlayerBodyReproductive.cervixCenter(slot);
        var vaginaFluidPos = new net.minecraft.core.BlockPos(cx, BodyWorld.FLOOR_Y + 1, cz + 44);
        var uterusFloorPos = new net.minecraft.core.BlockPos(cx, BodyWorld.FLOOR_Y - 1, cz + PlayerBodyReproductive.UTERUS_CENTER_Z);
        var amnioticPos = new net.minecraft.core.BlockPos(cx, BodyWorld.FLOOR_Y, cz + PlayerBodyReproductive.UTERUS_CENTER_Z);
        var tubeLigationPos = new net.minecraft.core.BlockPos(cx + PlayerBodyReproductive.TUBE_LIGATION_ABS_X,
                PlayerBodyReproductive.TUBE_CORNUA_Y + 1, cz + 71);
        var elasticWallPos = new net.minecraft.core.BlockPos(cx - 1, BodyWorld.FLOOR_Y + 2, cz + PlayerBodyReproductive.G_SPOT_Z);

        h.assertTrue(level.getBlockState(valvePos).is(org.cneko.justarod.block.JRBlocks.BODY_VAGINAL_VALVE),
                "Vestibule must place a glowing vaginal exit valve");
        h.assertTrue(level.getFluidState(vaginaFluidPos).is(org.cneko.justarod.block.body.DigestiveFluid.VAGINAL_FLUID),
                "Mid-vagina must contain shallow vaginal secretion fluid");
        h.assertTrue(level.getBlockState(elasticWallPos).is(org.cneko.justarod.block.JRBlocks.BODY_ELASTIC_MUCOSA)
                        && level.getBlockState(elasticWallPos).getValue(org.cneko.justarod.block.body.ElasticMucosaBlock.THICKNESS) >= 3,
                "Vaginal canal must be lined with tight deformable elastic mucosa walls");
        h.assertTrue(level.getBlockState(cervixPos).is(org.cneko.justarod.block.JRBlocks.BODY_CERVIX)
                        && !level.getBlockState(cervixPos).getValue(org.cneko.justarod.block.body.CervixBlock.OPEN),
                "Cervix gate must be built closed by default");
        h.assertTrue(level.getBlockState(uterusFloorPos).is(org.cneko.justarod.block.JRBlocks.BODY_LUMINOUS_TISSUE)
                        || level.getBlockState(uterusFloorPos).is(org.cneko.justarod.block.JRBlocks.BODY_ENDOMETRIUM),
                "Uterus center basin floor must be warm endometrium/luminous lining");
        h.assertTrue(level.getBlockState(amnioticPos).isAir(),
                "Non-pregnant uterus basin must not contain amniotic fluid");
        h.assertTrue(level.getBlockState(tubeLigationPos).isAir(),
                "Unsterilized fallopian isthmus must stay open");

        // 2. 动态生理同步：孕期注满多层羊水海（淹没 4 层） + 结扎环实时闭合/复通 + 原版 #minecraft:water 标签校验
        var upperAmnioticPos = amnioticPos.above(2);
        hostP.setPregnant(20 * 60 * 20 * 3);
        hostP.setSterilization(true);
        PlayerBodyReproductive.syncDynamicAnatomy(level, slot, hostP);
        h.assertTrue(level.getFluidState(amnioticPos).is(org.cneko.justarod.block.body.DigestiveFluid.AMNIOTIC_FLUID)
                        && level.getFluidState(upperAmnioticPos).is(org.cneko.justarod.block.body.DigestiveFluid.AMNIOTIC_FLUID)
                        && level.getFluidState(amnioticPos).is(net.minecraft.tags.FluidTags.WATER),
                "Pregnant uterus must dynamically fill multi-layer swimming amniotic sea tagged as WATER");
        h.assertTrue(level.getBlockState(tubeLigationPos).is(org.cneko.justarod.block.JRBlocks.BODY_CONNECTIVE_TISSUE),
                "Sterilized fallopian tube must dynamically form a ligation ring");

        hostP.setPregnant(0);
        hostP.setSterilization(false);
        PlayerBodyReproductive.syncDynamicAnatomy(level, slot, hostP);
        h.assertTrue(level.getBlockState(amnioticPos).isAir() && level.getBlockState(upperAmnioticPos).isAir()
                        && level.getBlockState(tubeLigationPos).isAir(),
                "Clearing pregnancy and sterilization drains multi-layer amniotic sea and reopens tubes");

        // 3. 弹性软壁真实挤开/扩张形变 + 敏感区（G 点 / A 点）、前庭大腺动态分泌液涨落、末地烛加成与巅峰浪潮
        var gSpotPos = new net.minecraft.core.BlockPos(cx, PlayerBodyReproductive.canalFloorY(PlayerBodyReproductive.G_SPOT_Z) + 3,
                cz + PlayerBodyReproductive.G_SPOT_Z);
        var aSpotPos = new net.minecraft.core.BlockPos(cx, PlayerBodyReproductive.canalFloorY(PlayerBodyReproductive.A_SPOT_Z) + 4,
                cz + PlayerBodyReproductive.A_SPOT_Z);
        var glandPos = new net.minecraft.core.BlockPos(cx - 1, BodyWorld.FLOOR_Y + 2, cz + PlayerBodyReproductive.BARTHOLIN_Z);
        var fornixFluidPos = new net.minecraft.core.BlockPos(cx + 1, PlayerBodyReproductive.canalFloorY(PlayerBodyReproductive.A_SPOT_Z) + 1,
                cz + PlayerBodyReproductive.A_SPOT_Z);
        h.assertTrue(level.getBlockState(gSpotPos).is(org.cneko.justarod.block.JRBlocks.BODY_SENSITIVE_SPOT)
                        && level.getBlockState(aSpotPos).is(org.cneko.justarod.block.JRBlocks.BODY_SENSITIVE_SPOT)
                        && level.getBlockState(glandPos).is(org.cneko.justarod.block.JRBlocks.BODY_SECRETION_GLAND),
                "G-spot, A-spot, and Bartholin's glands must be placed in anatomical landmarks");

        // 测试紧致弹性壁实时扩张：用末地烛撑开后厚度显著变薄（从紧闭 3..4 撑开到 <= 1），3D 宫缩波扫过时又瞬间箍紧！
        visitor.teleportTo(cx + 0.5, BodyWorld.FLOOR_Y + 1, cz + PlayerBodyReproductive.G_SPOT_Z + 0.5);
        h.assertTrue(PlayerBodyUterusTick.interactElasticWall(visitor, host, slot, elasticWallPos,
                        new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.END_ROD)),
                "Stretching elastic wall with End Rod must succeed");
        int stretchedThickness = level.getBlockState(elasticWallPos).getValue(org.cneko.justarod.block.body.ElasticMucosaBlock.THICKNESS);
        h.assertTrue(stretchedThickness <= 1 && PlayerBodyUterusTick.getLocalStretchPercent(slot, elasticWallPos.getZ()) >= 50,
                "Stretching elastic wall visibly thins the soft wall and raises local stretch percentage");

        // 干燥态清除液体 -> 轻触前庭大腺后湿润度骤升、腺口点亮且通道实时涨出分泌液
        PlayerBodyReproductive.syncLiveSecretionAndSpots(level, slot, 0, 5, false);
        h.assertTrue(level.getBlockState(vaginaFluidPos).isAir()
                        && !level.getBlockState(glandPos).getValue(org.cneko.justarod.block.body.SecretionGlandBlock.ACTIVE),
                "Dry state clears vaginal fluid and keeps glands idle");

        visitor.teleportTo(cx + 0.5, BodyWorld.FLOOR_Y + 1, cz + PlayerBodyReproductive.BARTHOLIN_Z + 0.5);
        PlayerBodyUterusTick.clearVisitor(visitor.getUUID(), level);
        h.assertTrue(PlayerBodyUterusTick.interactSecretionGland(visitor, host, slot, glandPos,
                        new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.END_ROD)),
                "Touching Bartholin's gland with End Rod must trigger active secretion");
        h.assertTrue(PlayerBodyUterusTick.getMoisture(slot) >= 60
                        && level.getBlockState(glandPos).getValue(org.cneko.justarod.block.body.SecretionGlandBlock.ACTIVE)
                        && level.getFluidState(fornixFluidPos).is(org.cneko.justarod.block.body.DigestiveFluid.VAGINAL_FLUID)
                        && host.hasEffect(org.cneko.justarod.effect.JREffects.Companion.getLUBRICATING_EFFECT()),
                "Active gland secretion raises fluid level live and applies LubricatingEffect to host");

        // 持续刺激 G 点推至 100% 触发巅峰律动浪潮：点亮最高充血等级、同步宿主 OrgasmEffect 并自动打开宫颈
        visitor.teleportTo(cx + 0.5, BodyWorld.FLOOR_Y + 1, cz + PlayerBodyReproductive.G_SPOT_Z + 0.5);
        var st = PlayerBodyUterusTick.stateFor(slot, host);
        st.arousal = 85f;
        PlayerBodyUterusTick.clearVisitor(visitor.getUUID());
        h.assertTrue(PlayerBodyUterusTick.interactSensitiveSpot(visitor, host, slot, gSpotPos,
                        new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.END_ROD)),
                "Stimulating G-spot must succeed");
        h.assertTrue(PlayerBodyUterusTick.isSurging(slot)
                        && level.getBlockState(gSpotPos).getValue(org.cneko.justarod.block.body.SensitiveSpotBlock.AROUSAL) == 3
                        && level.getFluidState(vaginaFluidPos.above()).is(org.cneko.justarod.block.body.DigestiveFluid.VAGINAL_FLUID)
                        && level.getFluidState(vaginaFluidPos).is(net.minecraft.tags.FluidTags.WATER)
                        && PlayerBodyUterusTick.isCervixOpen(level, slot)
                        && host.hasEffect(org.cneko.justarod.effect.JREffects.Companion.getORGASM_EFFECT()),
                "Reaching 100% arousal triggers climax surge, eye-submerging 2-layer flood, max G-spot glow, cervix dilation, and host OrgasmEffect");

        // 4. 宫颈扩张交互 + 子宫内膜轻抚温养驱宫寒
        visitor.teleportTo(cx + 0.5, BodyWorld.FLOOR_Y + 2, cz + PlayerBodyReproductive.CERVIX_Z - 1.5);
        PlayerBodyUterusTick.setCervixOpen(level, slot, false);
        for (int i = 0; i < 3 && !PlayerBodyUterusTick.isCervixOpen(level, slot); i++) {
            h.assertTrue(PlayerBodyUterusTick.interactCervix(visitor, host, slot, cervixPos, net.minecraft.world.item.ItemStack.EMPTY),
                    "Cervix interaction within range must succeed");
        }
        h.assertTrue(PlayerBodyUterusTick.isCervixOpen(level, slot),
                "Gentle dilation touches must open the cervix gate");

        visitor.teleportTo(cx + 0.5, BodyWorld.FLOOR_Y + 1, cz + PlayerBodyReproductive.UTERUS_CENTER_Z + 0.5);
        int coldBefore = hostP.getUterineCold();
        h.assertTrue(PlayerBodyUterusTick.interactEndometrium(visitor, host, slot, uterusFloorPos, net.minecraft.world.item.ItemStack.EMPTY),
                "Stroking endometrium inside uterus must succeed");
        h.assertTrue(hostP.getUterineCold() < coldBefore,
                "Stroking endometrium warms the host and reduces uterine cold");

        // 5. Unbirth 核心闭环：三段式回胎演化 + 隔肚轻抚 + 腹中守护 + 挽留模式拉扯 + 再分娩新生迷你体型与恢复
        PlayerBodyUterusTick.addRegression(visitor.getUUID(), 30f);
        PlayerBodyUterusTick.patHostBelly(level, slot, host, java.util.List.of(visitor));
        h.assertTrue(PlayerBodyUterusTick.getRegressionStage(visitor.getUUID()) >= 1,
                "Belly pat must advance visitor into Stage 1 amniotic cocoon regression");

        PlayerBodyUterusTick.addRegression(visitor.getUUID(), 45f);
        h.assertTrue(PlayerBodyUterusTick.getRegressionStage(visitor.getUUID()) == 2,
                "Deep regression must reach Stage 2");

        host.setHealth(10.0f);
        visitor.getFoodData().setFoodLevel(20);
        h.assertTrue(PlayerBodyUterusTick.blessHostFromWomb(visitor, host, slot),
                "Blessing host from inside uterus must succeed");
        h.assertTrue(host.getHealth() > 10.0f
                        && host.hasEffect(net.minecraft.world.effect.MobEffects.ABSORPTION),
                "Womb blessing heals host and grants golden absorption hearts");

        // 挽留与自然夹紧模式：需要连顶 5 次才能顶开出口挤出，每次顶还会撑开前庭软壁
        st.surgeTicks = 0;
        st.afterglowTicks = 0;
        h.assertTrue(PlayerBodyUterusTick.toggleHoldMode(level, slot, host)
                        && PlayerBodyUterusTick.isHoldActivelyLocked(slot),
                "Hold mode must actively lock when not surging");
        visitor.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        for (int i = 0; i < 4; i++) {
            h.assertTrue(!PlayerBodyUterusTick.tryStruggleVaginalExit(visitor, host, slot),
                    "First 4 struggles under hold/clench must bounce back and ease open the exit");
        }
        h.assertTrue(PlayerBodyUterusTick.tryStruggleVaginalExit(visitor, host, slot),
                "5th struggle under hold/clench must finally squeeze out");

        // 深度回胎再分娩 -> 迷你新生体型 (0.55x) 且可随时通过 clearNewbornScale 恢复原身高
        PlayerBodyUterusTick.applyNewbornRebirthRewards(visitor, level, 2);
        h.assertTrue(org.cneko.justarod.scale.CuteScaleController.hasNewbornScale(visitor.getUUID())
                        && visitor.getScale() < 0.65f,
                "Deep regression rebirth must grant mini newborn scale");
        h.assertTrue(org.cneko.justarod.scale.CuteScaleController.clearNewbornScale(visitor)
                        && !org.cneko.justarod.scale.CuteScaleController.hasNewbornScale(visitor.getUUID())
                        && Math.abs(visitor.getScale() - 1.0f) < 0.05f,
                "Clearing newborn scale must restore normal stature cleanly");

        // 6. 校验退出位置：即便宿主站在草丛/半砖/悬空，findExitBesideHost 也必须精准落到宿主身边 2 格内（绝不乱传出生点！）
        var exitBeside = BodyWorld.findExitBesideHost(level, host, 1.0);
        h.assertTrue(exitBeside.distanceTo(host.position()) <= 2.2,
                "Exit position must always stay right beside the host player");

        // 7. 校验主世界 3D 进入动画（主动钻入 & 宿主抓入）启动、无重力姿态切换与取消后瞬态缩放干净还原
        visitor.teleportTo(host.getX() + 1.2, host.getY(), host.getZ());
        h.assertTrue(BodyEntrySequenceController.startCrawlIn(visitor, host)
                        && BodyEntrySequenceController.isInSequence(visitor.getUUID())
                        && visitor.isNoGravity(),
                "Crawl-in sequence must start cleanly and enable smooth levitating crawl");
        BodyEntrySequenceController.cancelForPlayer(server, visitor.getUUID());
        h.assertTrue(!BodyEntrySequenceController.isInSequence(visitor.getUUID())
                        && !visitor.isNoGravity()
                        && Math.abs(visitor.getScale() - 1.0f) < 0.05f,
                "Canceling crawl-in sequence must cleanly restore gravity and scale");

        h.assertTrue(BodyEntrySequenceController.startGrabIn(host, visitor)
                        && BodyEntrySequenceController.isInSequence(visitor.getUUID()),
                "Host grab-in sequence must start cleanly for nearby player");
        var airPt = BodyEntrySequenceController.computeTrajectory(
                host.position(), host.getEyeHeight(), host.getYRot(), false, false,
                visitor.position(), BodyEntrySequenceController.MODE_GRAB_IN, 0.22f);
        double airEyeY = airPt.pos().y + 1.62 * airPt.scale();
        h.assertTrue(airEyeY >= host.getY() + host.getEyeHeight() * 0.95,
                "Grabbed visitor's eyes in mid-air must reach host face/hand level instead of sinking low");
        BodyEntrySequenceController.cancelForPlayer(server, host.getUUID());
        h.assertTrue(!BodyEntrySequenceController.isInSequence(visitor.getUUID()),
                "Canceling by host UUID must also clean up grab-in sequence");

        PlayerBodyUterusTick.clearVisitor(visitor.getUUID(), level);
        PlayerBodyUterusTick.clearSlot(slot);
        h.succeed();
    }

    @GameTest(maxTicks = 80)
    public void playerLungsAnatomyPhysiologyAndInteractionsWork(GameTestHelper h) {
        var level = h.getLevel();
        var server = level.getServer();
        var host = MockPlayers.serverPlayerInLevel(h);
        var visitor = MockPlayers.serverPlayerInLevel(h);
        host.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        visitor.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);

        // 1. 所有 7 种可采集呼吸系统组织方块必须拥有完整物品形态
        net.minecraft.world.level.block.Block[] collectibleLungBlocks = {
                org.cneko.justarod.block.JRBlocks.BODY_TRACHEAL_CARTILAGE,
                org.cneko.justarod.block.JRBlocks.BODY_BRONCHIAL_MUCOSA,
                org.cneko.justarod.block.JRBlocks.BODY_VOCAL_CORD,
                org.cneko.justarod.block.JRBlocks.BODY_RESPIRATORY_CILIA,
                org.cneko.justarod.block.JRBlocks.BODY_ALVEOLAR_MEMBRANE,
                org.cneko.justarod.block.JRBlocks.BODY_CAPILLARY_NETWORK,
                org.cneko.justarod.block.JRBlocks.BODY_DIAPHRAGM
        };
        for (var block : collectibleLungBlocks) {
            h.assertTrue(block.asItem() != net.minecraft.world.item.Items.AIR,
                    "Collectible respiratory block must have an item: " + block);
        }

        // 2. 在同一槽位依次构建消化道、小肠、生殖道与双肺呼吸系统，验证零冲突且不破坏口腔→食道中线！
        BodyRegionData data = BodyRegionData.get(server);
        long slot = data.regionFor(host.getUUID());
        int cx = BodyRegionData.centerX(slot);
        int cz = BodyRegionData.centerZ(slot);

        PlayerBodyAnatomy.build(level, slot);
        data.markInitialized(slot);
        data.markPlayerAnatomy(slot);
        data.markExpandedPlayerAnatomy(slot);
        h.assertTrue(PlayerBodyIntestines.build(level, slot, PlayerBodyAnatomy.Layout.EXPANDED),
                "Intestines must build cleanly");
        data.markPlayerIntestines(slot);
        h.assertTrue(PlayerBodyReproductive.build(level, slot, (org.cneko.justarod.entity.Pregnant) (Object) host),
                "Reproductive tract must build cleanly");
        data.markPlayerReproductive(slot);
        h.assertTrue(PlayerBodyLungs.build(level, slot),
                "Respiratory tract and lungs must build cleanly from the pharynx without colliding with any other organ");
        data.markPlayerLungs(slot);

        // 验证口腔/食道中线与中心基点 100% 完好
        h.assertTrue(level.getBlockState(new net.minecraft.core.BlockPos(cx - 63, PlayerBodyAnatomy.MOUTH_FLOOR_Y, cz))
                        .is(org.cneko.justarod.block.JRBlocks.BODY_ORAL_MUCOSA),
                "Mouth centerline floor must remain intact");
        h.assertTrue(level.getBlockState(new net.minecraft.core.BlockPos(cx - 55, PlayerBodyAnatomy.upperFloorY(-55), cz))
                        .is(org.cneko.justarod.block.JRBlocks.BODY_PHARYNGEAL_MUSCLE),
                "Esophagus centerline floor must remain intact");
        h.assertTrue(level.getBlockState(new net.minecraft.core.BlockPos(cx, BodyWorld.FLOOR_Y, cz)).isAir(),
                "Center origin (cx, FLOOR_Y, cz) must remain air");

        // 验证 NBT 持久化保留 player_lungs 标记
        BodyRegionData reloaded = BodyRegionData.fromTag(data.toTag());
        h.assertTrue(reloaded.hasPlayerLungs(slot), "player_lungs flag must survive NBT round-trip");

        // 3. 验证关键解剖器官与可通行性：会厌常态开放、成对声带、气管隆突、右三叶+左二叶、膈肌穹窿、心切迹视窗
        var epiCenter = PlayerBodyLungs.epiglottisCenter(slot);
        var epiState = level.getBlockState(epiCenter);
        h.assertTrue(epiState.is(org.cneko.justarod.block.JRBlocks.BODY_EPIGLOTTIS)
                        && epiState.getValue(org.cneko.justarod.block.body.EpiglottisBlock.OPEN),
                "Epiglottis must start open for continuous breathing");

        for (var vcPos : PlayerBodyLungs.vocalCordPositions(slot)) {
            h.assertTrue(level.getBlockState(vcPos).is(org.cneko.justarod.block.JRBlocks.BODY_VOCAL_CORD),
                    "Paired true vocal cords must be present at larynx: " + vcPos);
        }

        h.assertTrue(PlayerBodyLungs.LOBES.size() == 5, "Human lungs must model 3 right lobes + 2 left lobes");
        int diaphragmLobes = 0;
        for (var lobe : PlayerBodyLungs.LOBES) {
            var feet = new net.minecraft.core.BlockPos(cx + lobe.cx(), lobe.floorY() + 1, cz + lobe.cz());
            h.assertTrue(level.getBlockState(feet).isAir() && level.getBlockState(feet.above()).isAir(),
                    "Each lung lobe alveolar chamber must be traversable: " + lobe.zone());
            if (lobe.hasDiaphragm()) {
                diaphragmLobes++;
                var diagFloor = new net.minecraft.core.BlockPos(cx + lobe.cx() + 1, lobe.floorY(), cz + lobe.cz());
                h.assertTrue(level.getBlockState(diagFloor).is(org.cneko.justarod.block.JRBlocks.BODY_DIAPHRAGM),
                        "Inferior lobes must rest on the diaphragm dome: " + lobe.zone());
            }
        }
        h.assertTrue(diaphragmLobes == 2, "Both left and right inferior lobes must rest on the diaphragm");

        var cardiacWin = PlayerBodyLungs.cardiacWindowPos(slot);
        h.assertTrue(level.getBlockState(cardiacWin.west()).isAir(),
                "Cardiac notch viewing alcove must be open next to the pulsing pericardial wall");

        var capillaries = PlayerBodyLungs.capillarySamplePositions(slot).stream()
                .filter(p -> level.getBlockState(p).is(org.cneko.justarod.block.JRBlocks.BODY_CAPILLARY_NETWORK))
                .toList();
        h.assertTrue(capillaries.size() >= 30, "Alveolar chambers must embed rich pulmonary capillary network blocks");
        var sampleCap = capillaries.getFirst();
        h.assertTrue(capillaries.stream().allMatch(p ->
                        level.getBlockState(p).getValue(org.cneko.justarod.block.body.CapillaryNetworkBlock.OXYGENATED) == 3),
                "Healthy arterialized capillary blocks start at oxygenation level 3");

        // 4. 吞咽反射：宿主进食瞬间自动闭合会厌软骨阀，吞咽结束后重新开放
        PlayerBodyLungsTick.onHostSwallowed(level, slot);
        h.assertTrue(!level.getBlockState(epiCenter).getValue(org.cneko.justarod.block.body.EpiglottisBlock.OPEN)
                        && PlayerBodyLungsTick.isEpiglottisClosed(slot, level.getGameTime()),
                "Host swallowing reflex must snap the epiglottis closed to prevent aspiration");
        PlayerBodyLungsTick.syncEpiglottisBlocks(level, slot, true, false);
        h.assertTrue(level.getBlockState(epiCenter).getValue(org.cneko.justarod.block.body.EpiglottisBlock.OPEN),
                "Epiglottis must reopen cleanly after swallowing finishes");

        // 5. 低氧色变与肺泡气体交换双向交互
        PlayerBodyLungsTick.syncCapillaryBlocks(level, slot, 0);
        h.assertTrue(level.getBlockState(sampleCap).getValue(org.cneko.justarod.block.body.CapillaryNetworkBlock.OXYGENATED) == 0,
                "Hypoxic state must darken capillary network blocks to deoxyhemoglobin level 0");

        host.setAirSupply(40);
        visitor.setAirSupply(30);
        visitor.teleportTo(sampleCap.getX() + 0.5, sampleCap.getY(), sampleCap.getZ() + 0.5);
        h.assertTrue(PlayerBodyLungsTick.interactAlveolarCapillary(visitor, host, slot, sampleCap),
                "Alveolar capillary gas-exchange interaction must succeed");
        h.assertTrue(host.getAirSupply() > 40
                        && visitor.getAirSupply() == visitor.getMaxAirSupply()
                        && visitor.hasEffect(net.minecraft.world.effect.MobEffects.WATER_BREATHING),
                "Alveolar gas-exchange interaction must re-oxygenate both visitor and underwater host");

        // 6. 声带共鸣振动、纤毛清除与膈肌打嗝反射
        var vcPos = PlayerBodyLungs.vocalCordPositions(slot).getFirst();
        h.assertTrue(PlayerBodyLungsTick.interactVocalCord(visitor, host, slot, vcPos),
                "Plucking vocal cords must succeed");
        h.assertTrue(level.getBlockState(vcPos).getValue(org.cneko.justarod.block.body.VocalCordBlock.VIBRATING),
                "Plucked vocal cords must enter VIBRATING state");

        var carina = PlayerBodyLungs.carinaPos(slot);
        h.assertTrue(PlayerBodyLungsTick.interactRespiratoryCilia(visitor, host, slot, carina.below()),
                "Mucociliary clearance interaction must succeed");
        h.assertTrue(visitor.hasEffect(net.minecraft.world.effect.MobEffects.SPEED),
                "Mucociliary clearance grants a brief fresh-air speed boost");

        var diagPos = new net.minecraft.core.BlockPos(cx - 57, 78, cz + 95);
        visitor.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        h.assertTrue(PlayerBodyLungsTick.interactDiaphragm(visitor, host, slot, diagPos),
                "Diaphragm hiccup reflex interaction must succeed");
        h.assertTrue(visitor.getDeltaMovement().y > 0.2,
                "Diaphragm hiccup spasm must gently bounce the visitor upward");

        // 7. 呼吸频率随宿主运动动态加快
        host.setSprinting(false);
        int restBpm = PlayerBodyLungsTick.computeHostRespiratoryRate(host);
        host.setSprinting(true);
        int sprintBpm = PlayerBodyLungsTick.computeHostRespiratoryRate(host);
        h.assertTrue(sprintBpm > restBpm, "Host sprinting must accelerate respiratory rate (tachypnea)");

        PlayerBodyLungsTick.clearVisitor(visitor.getUUID());
        PlayerBodyLungsTick.clearSlot(slot);
        PlayerBodyUterusTick.clearSlot(slot);
        h.succeed();
    }

    @GameTest(maxTicks = 80)
    public void playerBladderAnatomyContractionFluidAndFlushWork(GameTestHelper h) {
        var level = h.getLevel();
        var server = level.getServer();
        var host = MockPlayers.serverPlayerInLevel(h);
        var visitor = MockPlayers.serverPlayerInLevel(h);
        host.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        visitor.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        var hostP = (org.cneko.justarod.entity.Pregnant) (Object) host;

        // 1. 验证可采集组织方块与真实流体 URINE 注册完整
        h.assertTrue(org.cneko.justarod.block.JRBlocks.BODY_DETRUSOR_MUSCLE.asItem() != net.minecraft.world.item.Items.AIR
                        && org.cneko.justarod.block.JRBlocks.BODY_URETER_ORIFICE.asItem() != net.minecraft.world.item.Items.AIR,
                "Collectible bladder blocks must have items");

        // 2. 与消化道、小肠、生殖道、双肺共存于同一槽位：零冲突构建 + NBT 持久化
        BodyRegionData data = BodyRegionData.get(server);
        long slot = data.regionFor(host.getUUID());
        int cx = BodyRegionData.centerX(slot);
        int cz = BodyRegionData.centerZ(slot);

        PlayerBodyAnatomy.build(level, slot);
        data.markInitialized(slot);
        data.markPlayerAnatomy(slot);
        data.markExpandedPlayerAnatomy(slot);
        h.assertTrue(PlayerBodyIntestines.build(level, slot, PlayerBodyAnatomy.Layout.EXPANDED), "Intestines build");
        data.markPlayerIntestines(slot);
        h.assertTrue(PlayerBodyReproductive.build(level, slot, hostP), "Reproductive build");
        data.markPlayerReproductive(slot);
        h.assertTrue(PlayerBodyLungs.build(level, slot), "Lungs build");
        data.markPlayerLungs(slot);

        hostP.setUrination(0);
        h.assertTrue(PlayerBodyBladder.build(level, slot, hostP),
                "Bladder & urethra must build cleanly in the SE quadrant with zero collisions");
        data.markPlayerBladder(slot);

        BodyRegionData reloaded = BodyRegionData.fromTag(data.toTag());
        h.assertTrue(reloaded.hasPlayerBladder(slot), "player_bladder flag must survive NBT round-trip");

        // 验证尿道外口、内括约肌、输尿管口与空膀胱零液位
        var valvePos = PlayerBodyBladder.valvePos(slot);
        var sphincterPos = PlayerBodyBladder.sphincterCenter(slot);
        var bladderFloorFluid = new net.minecraft.core.BlockPos(cx + PlayerBodyBladder.BASE_X, BodyWorld.FLOOR_Y + 1, cz + PlayerBodyBladder.BLADDER_CENTER_Z);
        h.assertTrue(level.getBlockState(valvePos).is(org.cneko.justarod.block.JRBlocks.BODY_URETHRAL_VALVE),
                "External urethral exit valve must be installed");
        h.assertTrue(level.getBlockState(sphincterPos).is(org.cneko.justarod.block.JRBlocks.BODY_URETHRAL_SPHINCTER)
                        && !level.getBlockState(sphincterPos).getValue(org.cneko.justarod.block.body.UrethralSphincterBlock.OPEN),
                "Internal urethral sphincter starts closed during storage phase");
        for (var uPos : PlayerBodyBladder.ureterOrificePositions(slot)) {
            h.assertTrue(level.getBlockState(uPos).is(org.cneko.justarod.block.JRBlocks.BODY_URETER_ORIFICE),
                    "Dual ureteral orifices must be embedded in the posterior bladder wall: " + uPos);
        }
        h.assertTrue(level.getFluidState(bladderFloorFluid).isEmpty(),
                "Empty bladder (0% urination) must have 0 layers of urine");

        // 2b. 严格 6 邻域密闭性校验：膀胱与尿道全部内腔体素的所有外侧邻居都必须是实心方块，绝不允许存在任何漏空破洞！
        var lumenSet = PlayerBodyBladder.localLumenForTest();
        for (var lp : lumenSet) {
            for (var dir : net.minecraft.core.Direction.values()) {
                var nb = lp.relative(dir);
                if (lumenSet.contains(nb)) continue;
                var worldNb = new net.minecraft.core.BlockPos(
                        cx + PlayerBodyBladder.BASE_X + nb.getX(),
                        BodyWorld.FLOOR_Y + nb.getY(),
                        cz + nb.getZ());
                var st = level.getBlockState(worldNb);
                h.assertTrue(!st.isAir()
                                && !st.is(org.cneko.justarod.block.JRBlocks.BODY_ELASTIC_UROTHELIUM)
                                && !st.is(org.cneko.justarod.block.JRBlocks.BODY_URINE),
                        "Bladder/urethra shell must be 100% airtight with zero holes at local " + nb + " (got " + st + ")");
            }
        }

        // 3. 动态液位与尿动力学压力曲线 + 移行上皮随充盈舒展
        int p50 = PlayerBodyBladderTick.computePressureCmH2O(50f, false, false, false);
        int p95 = PlayerBodyBladderTick.computePressureCmH2O(95f, false, false, false);
        int pVoid = PlayerBodyBladderTick.computePressureCmH2O(80f, true, false, false);
        h.assertTrue(p50 <= 16 && p95 >= 30 && pVoid >= 50,
                "Urodynamic pressure must show compliant storage plateau, steep urge rise, and high voiding spike");

        hostP.setUrination((int) (PlayerBodyBladderTick.FULL_URINATION_TICKS * 0.96));
        PlayerBodyBladder.syncBladderFluidLevel(level, slot, PlayerBodyBladderTick.fluidLayersForFill(96), false, false);
        h.assertTrue(level.getFluidState(bladderFloorFluid).is(org.cneko.justarod.block.body.DigestiveFluid.URINE)
                        && level.getFluidState(bladderFloorFluid).is(net.minecraft.tags.FluidTags.WATER)
                        && level.getFluidState(bladderFloorFluid.above(5)).is(org.cneko.justarod.block.body.DigestiveFluid.URINE),
                "Distended bladder (96% fill) must fill up to 6 layers of real swimmable URINE fluid");

        // 验证输尿管口交互与逼尿肌安抚缓解炎症
        hostP.setUrethritis(2000);
        int urineBefore = hostP.getUrination();
        var ureterPos = PlayerBodyBladder.ureterOrificePositions(slot).getFirst();
        visitor.teleportTo(cx + PlayerBodyBladder.BASE_X + 0.5, BodyWorld.FLOOR_Y + 1, cz + PlayerBodyBladder.BLADDER_CENTER_Z + 0.5);
        h.assertTrue(PlayerBodyBladderTick.interactUreterOrifice(visitor, host, slot, ureterPos),
                "Interacting with ureteral orifice must succeed");
        h.assertTrue(hostP.getUrination() > urineBefore, "Stimulating ureteral orifice adds fresh urine inflow");

        var wallPos = new net.minecraft.core.BlockPos(cx + PlayerBodyBladder.BASE_X, BodyWorld.FLOOR_Y, cz + PlayerBodyBladder.BLADDER_CENTER_Z);
        visitor.setShiftKeyDown(false);
        h.assertTrue(PlayerBodyBladderTick.interactDetrusor(visitor, host, slot, wallPos),
                "Soothing detrusor wall must succeed");
        h.assertTrue(hostP.getUrethritis() < 2000, "Soothing detrusor relieves host urethritis discomfort");

        // 4. 动态排尿过程：内括约肌协同大开、尿道奔涌金黄急流、逼尿肌穹窿波浪式向内收缩、水流将访客推向出口！
        h.assertTrue(PlayerBodyBladderTick.startVoiding(level, slot, host, hostP.getUrination(), false, false),
                "Starting dynamic voiding cycle must succeed");
        h.assertTrue(PlayerBodyBladderTick.isVoiding(slot)
                        && PlayerBodyBladderTick.isSphincterOpen(level, slot),
                "Voiding must snap internal urethral sphincter wide open");

        var urethraFluidPos = new net.minecraft.core.BlockPos(cx + PlayerBodyBladder.BASE_X, BodyWorld.FLOOR_Y + 1, cz + 44);
        h.assertTrue(level.getFluidState(urethraFluidPos).is(org.cneko.justarod.block.body.DigestiveFluid.URINE),
                "Active voiding must flood the urethral canal with rushing urine stream");

        // 将访客置于膀胱内并推进动态收缩与漩涡推力
        visitor.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        visitor.setShiftKeyDown(false);
        // 模拟排尿推进到中后段：逼尿肌弹性壁厚应由 0 明显向内收缩（>= 2），并且访客受到指向出口（-Z）的水流推力
        var bladderState = PlayerBodyBladderTick.stateOf(slot);
        bladderState.voidTicksRemaining = bladderState.voidTotalTicks / 3;
        bladderState.lastTickTime = -1;
        PlayerBodyBladderTick.tickVisitor(level, visitor, host, slot);
        // 强制偶数 tick 刷一次动态壁厚与推力
        boolean anyContractedWall = PlayerBodyBladder.elasticSlicePositions(slot, PlayerBodyBladder.BLADDER_END_Z - 2).stream()
                .map(level::getBlockState)
                .filter(s -> s.is(org.cneko.justarod.block.JRBlocks.BODY_ELASTIC_UROTHELIUM))
                .anyMatch(s -> s.getValue(org.cneko.justarod.block.body.ElasticUrotheliumBlock.THICKNESS) >= 2);
        h.assertTrue(anyContractedWall || bladderState.fillPct < bladderState.voidStartFillPct,
                "Voiding must dynamically drain bladder volume and contract detrusor walls inward");

        // 验证处于膀胱与尿道急流中的访客（包含非飞行创造模式）均受到强劲的 -Z 向外冲刷速度
        visitor.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
        visitor.getAbilities().flying = false;
        visitor.teleportTo(cx + PlayerBodyBladder.BASE_X + 0.5, BodyWorld.FLOOR_Y + 1, cz + PlayerBodyBladder.BLADDER_CENTER_Z + 0.5);
        visitor.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        bladderState.lastTickTime = level.getGameTime();
        PlayerBodyBladderTick.tickVisitor(level, visitor, host, slot);
        h.assertTrue(visitor.getDeltaMovement().z < -0.25 && visitor.hurtMarked,
                "Voiding vortex inside bladder must push visitors strongly toward the bladder neck (-Z), got " + visitor.getDeltaMovement());

        visitor.teleportTo(cx + PlayerBodyBladder.BASE_X + 0.5, BodyWorld.FLOOR_Y + 1, cz + 46.5);
        visitor.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        PlayerBodyBladderTick.tickVisitor(level, visitor, host, slot);
        h.assertTrue(visitor.getDeltaMovement().z < -0.45 && visitor.hurtMarked,
                "Venturi jet inside urethra must blast visitors strongly toward the exit (-Z), got " + visitor.getDeltaMovement());

        h.assertTrue(PlayerBodyBladderTick.fluidLayersForFill(0) == 0
                        && PlayerBodyBladderTick.baseDomeThicknessForFill(0) == 4
                        && PlayerBodyBladderTick.baseDomeThicknessForFill(95) == 0,
                "Bladder dome thickness must contract to 4 when empty and stretch flat to 0 when full");

        PlayerBodyBladderTick.clearVisitor(visitor.getUUID());
        PlayerBodyBladderTick.clearSlot(slot);
        PlayerBodyLungsTick.clearSlot(slot);
        PlayerBodyUterusTick.clearSlot(slot);
        h.succeed();
    }
}
