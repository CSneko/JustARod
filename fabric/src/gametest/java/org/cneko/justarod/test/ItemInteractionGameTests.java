package org.cneko.justarod.test;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.GameType;
import org.cneko.justarod.JREnchantments;
import org.cneko.justarod.effect.JREffects;
import org.cneko.justarod.entity.BDSMable;
import org.cneko.justarod.entity.Insertable;
import org.cneko.justarod.entity.Pregnant;
import org.cneko.justarod.item.InsertionPedestalItem;
import org.cneko.justarod.item.JRComponents;
import org.cneko.justarod.item.JRItems;
import org.cneko.justarod.item.bio.ClonerDevice;
import org.cneko.justarod.item.electric.AdvancedElectricRodItem;
import org.cneko.justarod.item.electric.MultiModeSelfUsedElectricRodItem;
import org.cneko.justarod.item.electric.RemoteControlItem;
import org.cneko.justarod.item.rod.EndRodItemKt;
import org.cneko.toneko.common.mod.entities.INeko;

import java.util.UUID;

/** Regression tests for InsertionPedestal, electric rods, RemoteControl, and interaction fixes. */
public class ItemInteractionGameTests {

    private static ServerPlayer createPlayer(GameTestHelper h, String name, GameType mode) {
        GameProfile profile = new GameProfile(UUID.randomUUID(), name);
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(profile, false);
        ServerPlayer player = new ServerPlayer(
                h.getLevel().getServer(),
                h.getLevel(),
                cookie.gameProfile(),
                cookie.clientInformation()) {
            @Override
            public GameType gameMode() {
                return mode;
            }
        };
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        h.getLevel().getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(mode);
        player.getAbilities().instabuild = (mode == GameType.CREATIVE);
        return player;
    }

    private static ServerPlayer survivalPlayer(GameTestHelper h, String name) {
        return createPlayer(h, name, GameType.SURVIVAL);
    }

    private static ServerPlayer creativePlayer(GameTestHelper h, String name) {
        return createPlayer(h, name, GameType.CREATIVE);
    }

    @GameTest
    public void insertionPedestalElectricRodAndCreativeIsolation(GameTestHelper h) {
        ServerPlayer player = creativePlayer(h, "pedestal-creative");
        Sheep sheep = h.spawn(EntityType.SHEEP, new BlockPos(1, 2, 1));
        Insertable sheepIns = (Insertable) sheep;

        InsertionPedestalItem pedestalItem = JRItems.Companion.getINSERTION_PEDESTAL();
        AdvancedElectricRodItem electricRod = JRItems.Companion.getADVANCED_ELECTRIC_ROD();

        ItemStack emptyPedestal = new ItemStack(pedestalItem);
        ItemStack offhandRod = new ItemStack(electricRod);
        electricRod.setStoredEnergy(offhandRod, electricRod.getEnergyCapacity(offhandRod));

        // Empty pedestal in main hand suppresses offhand auto self-use.
        player.setItemInHand(InteractionHand.MAIN_HAND, emptyPedestal);
        player.setItemInHand(InteractionHand.OFF_HAND, offhandRod);
        h.assertFalse(EndRodItemKt.isHeldInOffhand(player, offhandRod),
                "Offhand self-use must be suppressed while holding an empty pedestal");

        // Load rod from offhand into pedestal.
        h.assertTrue(pedestalItem.use(h.getLevel(), player, InteractionHand.MAIN_HAND) == InteractionResult.SUCCESS,
                "Loading from offhand should succeed");
        h.assertTrue(emptyPedestal.has(JRComponents.Companion.getROD_INSIDE()), "Pedestal should contain rod");
        h.assertTrue(pedestalItem.isFoil(emptyPedestal), "Loaded pedestal should show foil");

        // Insert into sheep in creative mode — must copy ItemStack rather than share reference.
        h.assertTrue(pedestalItem.interactLivingEntity(emptyPedestal, player, sheep, InteractionHand.MAIN_HAND)
                        == InteractionResult.SUCCESS,
                "Creative insertion should succeed");
        h.assertTrue(sheepIns.hasRodInside(), "Sheep should now have rod inside");
        h.assertTrue(emptyPedestal.has(JRComponents.Companion.getROD_INSIDE()),
                "Creative player pedestal keeps its loaded rod");
        ItemStack sheepRod = sheepIns.getRodInside();
        ItemStack pedestalRod = emptyPedestal.get(JRComponents.Companion.getROD_INSIDE());
        h.assertTrue(sheepRod != pedestalRod, "Inserted rod must be a separate copy from pedestal rod");

        long energyBefore = electricRod.getStoredEnergy(sheepRod);
        long pedestalEnergyBefore = electricRod.getStoredEnergy(pedestalRod);
        sheepIns.tickInside(sheep);
        h.assertTrue(electricRod.getStoredEnergy(sheepRod) < energyBefore,
                "Inserted electric rod must consume energy on tickInserted");
        h.assertTrue(electricRod.getStoredEnergy(pedestalRod) == pedestalEnergyBefore,
                "Creative pedestal rod energy must remain untouched");
        h.assertTrue(sheep.hasEffect(JREffects.Companion.getORGASM_EFFECT()),
                "Inserted electric rod must apply orgasm effect");

        // Sneak-use inserts into self (survival player consumes rod from pedestal).
        ServerPlayer selfUser = survivalPlayer(h, "pedestal-self");
        ItemStack selfPedestal = new ItemStack(pedestalItem);
        ItemStack selfRod = new ItemStack(electricRod);
        electricRod.setStoredEnergy(selfRod, electricRod.getEnergyCapacity(selfRod));
        selfPedestal.set(JRComponents.Companion.getROD_INSIDE(), selfRod);
        selfUser.setItemInHand(InteractionHand.MAIN_HAND, selfPedestal);
        selfUser.setShiftKeyDown(true);
        h.assertTrue(pedestalItem.use(h.getLevel(), selfUser, InteractionHand.MAIN_HAND) == InteractionResult.SUCCESS,
                "Sneak-use with loaded pedestal should insert into self");
        h.assertTrue(((Insertable) selfUser).hasRodInside(), "Player should have rod inside after sneak-use");
        h.assertFalse(selfPedestal.has(JRComponents.Companion.getROD_INSIDE()),
                "Survival pedestal should be emptied after inserting into self");
        h.succeed();
    }

    @GameTest
    public void remoteControlSyncsInsertedAndOffhandToPresetAndOffModeStopsTick(GameTestHelper h) {
        ServerPlayer operator = survivalPlayer(h, "remote-op");
        ServerPlayer wearer = survivalPlayer(h, "remote-wearer");
        Sheep sheep = h.spawn(EntityType.SHEEP, new BlockPos(2, 2, 2));
        operator.setPos(sheep.getX(), sheep.getY(), sheep.getZ());
        wearer.setPos(sheep.getX() + 1, sheep.getY(), sheep.getZ());

        AdvancedElectricRodItem electricRod = JRItems.Companion.getADVANCED_ELECTRIC_ROD();
        RemoteControlItem remoteItem = JRItems.Companion.getREMOTE_CONTROL();

        ItemStack insertedRod = new ItemStack(electricRod);
        electricRod.setStoredEnergy(insertedRod, electricRod.getEnergyCapacity(insertedRod));
        electricRod.setMode(insertedRod, "normal");
        ((Insertable) sheep).setRodInside(insertedRod);

        ItemStack offhandRod = new ItemStack(electricRod);
        electricRod.setStoredEnergy(offhandRod, electricRod.getEnergyCapacity(offhandRod));
        electricRod.setMode(offhandRod, "quick");
        wearer.setItemInHand(InteractionHand.OFF_HAND, offhandRod);

        // Bind remote and set preset to MODE_OFF.
        ItemStack remote = new ItemStack(remoteItem);
        remote.set(JRComponents.Companion.getBOUND_ITEM_ID(), BuiltInRegistries.ITEM.getKey(electricRod));
        remote.set(JRComponents.Companion.getMODE(), MultiModeSelfUsedElectricRodItem.MODE_OFF);
        operator.setItemInHand(InteractionHand.MAIN_HAND, remote);

        // Remote trigger syncs both inserted rod on sheep and offhand rod on wearer to MODE_OFF.
        h.assertTrue(remoteItem.use(h.getLevel(), operator, InteractionHand.MAIN_HAND) == InteractionResult.SUCCESS,
                "Remote trigger should succeed");
        h.assertTrue(MultiModeSelfUsedElectricRodItem.MODE_OFF.equals(electricRod.getMode(insertedRod)),
                "Inserted rod should sync to off mode, got " + electricRod.getMode(insertedRod));
        h.assertTrue(MultiModeSelfUsedElectricRodItem.MODE_OFF.equals(electricRod.getMode(offhandRod)),
                "Offhand rod should sync to off mode, got " + electricRod.getMode(offhandRod));

        // While in MODE_OFF, neither tickInserted nor inventoryTick should consume energy.
        long insertedEnergy = electricRod.getStoredEnergy(insertedRod);
        long offhandEnergy = electricRod.getStoredEnergy(offhandRod);
        ((Insertable) sheep).tickInside(sheep);
        offhandRod.getItem().inventoryTick(offhandRod, h.getLevel(), wearer, null);
        h.assertTrue(electricRod.getStoredEnergy(insertedRod) == insertedEnergy,
                "MODE_OFF must stop inserted rod ticking");
        h.assertTrue(electricRod.getStoredEnergy(offhandRod) == offhandEnergy,
                "MODE_OFF must stop offhand rod ticking");

        // Sync to "quick" resumes ticking.
        remote.set(JRComponents.Companion.getMODE(), "quick");
        remoteItem.use(h.getLevel(), operator, InteractionHand.MAIN_HAND);
        h.assertTrue("quick".equals(electricRod.getMode(insertedRod)), "Inserted rod synced to quick");
        h.assertTrue("quick".equals(electricRod.getMode(offhandRod)), "Offhand rod synced to quick");
        ((Insertable) sheep).tickInside(sheep);
        h.assertTrue(electricRod.getStoredEnergy(insertedRod) < insertedEnergy,
                "Quick mode resumes tickInserted");
        h.succeed();
    }

    @GameTest
    public void bothUsedRodsInsertAndAttack(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, "both-used-player");
        Sheep sheep = h.spawn(EntityType.SHEEP, new BlockPos(1, 2, 1));
        Insertable sheepIns = (Insertable) sheep;

        ItemStack longRod = new ItemStack(JRItems.Companion.getLONG_ROD());
        player.setItemInHand(InteractionHand.MAIN_HAND, longRod);
        h.assertTrue(longRod.getItem().interactLivingEntity(longRod, player, sheep, InteractionHand.MAIN_HAND)
                        == InteractionResult.SUCCESS,
                "LongRod should insert into sheep");
        h.assertTrue(sheepIns.hasRodInside(), "Sheep should have LongRod inside");
        h.assertTrue(longRod.isEmpty(), "Survival LongRod should be consumed on insert");

        // Double insert must fail.
        ItemStack secondLongRod = new ItemStack(JRItems.Companion.getLONG_ROD());
        h.assertTrue(secondLongRod.getItem().interactLivingEntity(secondLongRod, player, sheep, InteractionHand.MAIN_HAND)
                        == InteractionResult.FAIL,
                "Double insert with LongRod must fail");

        // LongerRod attacks and increments USED_TIME_MARK.
        ItemStack longerRod = new ItemStack(JRItems.Companion.getLONGER_ROD());
        int usedBefore = longerRod.getOrDefault(JRComponents.Companion.getUSED_TIME_MARK(), 0);
        h.assertTrue(longerRod.getItem().interactLivingEntity(longerRod, player, sheep, InteractionHand.MAIN_HAND)
                        == InteractionResult.SUCCESS,
                "LongerRod should attack successfully");
        h.assertTrue(longerRod.getOrDefault(JRComponents.Companion.getUSED_TIME_MARK(), 0) == usedBefore + 1,
                "LongerRod should increment USED_TIME_MARK on attack");
        h.succeed();
    }

    @GameTest
    public void spermDeviceDoesNotAccidentalDrinkAndFrozenSelfCollectWorks(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, "sperm-tester");
        Pregnant pregnant = (Pregnant) player;
        pregnant.setMale(true);
        pregnant.setFemale(false);

        ItemStack device = new ItemStack(JRItems.Companion.getSPERM_RETRIEVAL_DEVICE());
        device.set(JRComponents.Companion.getENTITY_TYPE(), EntityType.SHEEP);
        device.set(JRComponents.Companion.getCOLLECTED_TIME(), 1000);
        player.setItemInHand(InteractionHand.MAIN_HAND, device);
        player.setShiftKeyDown(false);
        h.assertTrue(device.getItem().use(h.getLevel(), player, InteractionHand.MAIN_HAND) == InteractionResult.PASS,
                "Non-sneak use with semen must return PASS and not drink");
        h.assertTrue(device.has(JRComponents.Companion.getENTITY_TYPE()), "Semen must not be consumed");

        // Frozen device sneak-use while empty delegates to MedicalItem.use (not PASS).
        ItemStack frozenEmpty = new ItemStack(JRItems.Companion.getFROZEN_SPERM_RETRIEVAL_DEVICE());
        player.setItemInHand(InteractionHand.MAIN_HAND, frozenEmpty);
        player.setShiftKeyDown(true);
        InteractionResult frozenRes = frozenEmpty.getItem().use(h.getLevel(), player, InteractionHand.MAIN_HAND);
        h.assertTrue(frozenRes != InteractionResult.PASS,
                "Sneak-use on empty frozen sperm device should delegate to MedicalItem.use, got " + frozenRes);
        h.assertTrue(frozenEmpty.has(JRComponents.Companion.getENTITY_TYPE()),
                "Male player should be able to self-collect into frozen sperm device");
        h.succeed();
    }

    @GameTest
    public void clonerCollectedStateDoesNotDrainEnergy(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, "cloner-tester");
        Sheep sheep = h.spawn(EntityType.SHEEP, new BlockPos(1, 2, 1));
        INeko neko = (INeko) player;
        neko.setNekoEnergy(100);

        ItemStack cloner = new ItemStack(JRItems.Companion.getCLONER_DEVICE());
        cloner.set(JRComponents.Companion.getCLONER_STATE(), ClonerDevice.ClonerState.COLLECTED.name());
        cloner.set(JRComponents.Companion.getENTITY_TYPE(), EntityType.SHEEP);
        player.setItemInHand(InteractionHand.MAIN_HAND, cloner);

        h.assertTrue(cloner.getItem().interactLivingEntity(cloner, player, sheep, InteractionHand.MAIN_HAND)
                        == InteractionResult.FAIL,
                "Right-clicking mob in COLLECTED state should fail with hint");
        h.assertTrue(neko.getNekoEnergy() == 100,
                "COLLECTED state must not drain neko energy, got " + neko.getNekoEnergy());
        h.succeed();
    }

    @GameTest
    public void electricShockControllerShocksAllNearbyTargets(GameTestHelper h) {
        ServerPlayer user = survivalPlayer(h, "shock-user");
        ServerPlayer targetA = survivalPlayer(h, "shock-a");
        ServerPlayer targetB = survivalPlayer(h, "shock-b");
        user.setPos(10, 64, 10);
        targetA.setPos(11, 64, 10);
        targetB.setPos(12, 64, 10);

        ((BDSMable) targetA).setElectricShock(200);
        ((BDSMable) targetB).setElectricShock(200);
        double vyA = targetA.getDeltaMovement().y;
        double vyB = targetB.getDeltaMovement().y;

        ItemStack controller = new ItemStack(JRItems.Companion.getELECTRIC_SHOCK_CONTROLLER());
        user.setItemInHand(InteractionHand.MAIN_HAND, controller);
        h.assertTrue(controller.getItem().use(h.getLevel(), user, InteractionHand.MAIN_HAND) == InteractionResult.SUCCESS,
                "Electric shock controller should succeed when targets are nearby");
        h.assertTrue(targetA.getDeltaMovement().y > vyA, "First target should be shocked");
        h.assertTrue(targetB.getDeltaMovement().y > vyB, "Second target should also be shocked");
        h.succeed();
    }

    @GameTest
    public void scalpelBeheadingConsumesSingleDurability(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, "scalpel-user");
        Sheep sheep = h.spawn(EntityType.SHEEP, new BlockPos(1, 2, 1));

        ItemStack scalpel = new ItemStack(JRItems.Companion.getSCALPEL());
        Holder<Enchantment> beheading = h.getLevel().registryAccess()
                .lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(JREnchantments.BEHEADING);
        scalpel.enchant(beheading, 1);
        player.setItemInHand(InteractionHand.MAIN_HAND, scalpel);

        h.assertTrue(scalpel.getItem().interactLivingEntity(scalpel, player, sheep, InteractionHand.MAIN_HAND)
                        == InteractionResult.SUCCESS,
                "Beheading scalpel should succeed");
        h.assertTrue(scalpel.getDamageValue() == 1,
                "Beheading must consume exactly 1 durability, got " + scalpel.getDamageValue());
        h.succeed();
    }

    @GameTest
    public void syringeRequiresSneakForSelfAndRespectsCreative(GameTestHelper h) {
        ServerPlayer survival = survivalPlayer(h, "syringe-surv");
        ItemStack stack = new ItemStack(JRItems.Companion.getBREMELANOTIDE(), 2);
        survival.setItemInHand(InteractionHand.MAIN_HAND, stack);

        // Plain right-click air must NOT self-inject.
        survival.setShiftKeyDown(false);
        h.assertTrue(stack.getItem().use(h.getLevel(), survival, InteractionHand.MAIN_HAND) == InteractionResult.PASS,
                "Plain right-click air must return PASS");
        h.assertTrue(stack.getCount() == 2, "Plain right-click must not consume syringe");
        h.assertFalse(survival.hasEffect(JREffects.Companion.getESTRUS_EFFECT()),
                "Plain right-click must not apply syringe effect");

        // Sneak right-click air self-injects and consumes 1 in survival.
        survival.setShiftKeyDown(true);
        h.assertTrue(stack.getItem().use(h.getLevel(), survival, InteractionHand.MAIN_HAND) == InteractionResult.SUCCESS,
                "Sneak right-click air should self-inject");
        h.assertTrue(stack.getCount() == 1, "Survival syringe consumes 1");
        h.assertTrue(survival.hasEffect(JREffects.Companion.getESTRUS_EFFECT()),
                "Sneak right-click applies syringe effect");

        // Creative mode does not consume.
        ServerPlayer creative = creativePlayer(h, "syringe-crea");
        ItemStack creativeStack = new ItemStack(JRItems.Companion.getBREMELANOTIDE(), 1);
        creative.setItemInHand(InteractionHand.MAIN_HAND, creativeStack);
        creative.setShiftKeyDown(true);
        h.assertTrue(creativeStack.getItem().use(h.getLevel(), creative, InteractionHand.MAIN_HAND)
                        == InteractionResult.SUCCESS,
                "Creative sneak self-inject should succeed");
        h.assertTrue(creativeStack.getCount() == 1, "Creative syringe must not be consumed");
        h.succeed();
    }

    @GameTest
    public void freeMatingConsumesOffhandByt(GameTestHelper h) {
        ServerPlayer player = survivalPlayer(h, "mating-user");
        Sheep sheep = h.spawn(EntityType.SHEEP, new BlockPos(1, 2, 1));
        Pregnant pregnant = (Pregnant) player;
        pregnant.setFemale(true);
        pregnant.setMale(false);
        pregnant.setHasUterus(true);
        pregnant.setCurrentCycle(Pregnant.MenstruationCycle.OVULATION);
        pregnant.setPregnant(0);
        h.assertTrue(pregnant.canPregnant(), "Test player should be able to get pregnant");

        ItemStack mating = new ItemStack(JRItems.Companion.getFREE_MATING());
        ItemStack byt = new ItemStack(JRItems.Companion.getBYT(), 2);
        player.setItemInHand(InteractionHand.MAIN_HAND, mating);
        player.setItemInHand(InteractionHand.OFF_HAND, byt);

        h.assertTrue(mating.getItem().interactLivingEntity(mating, player, sheep, InteractionHand.MAIN_HAND)
                        == InteractionResult.SUCCESS,
                "Free mating should return SUCCESS");
        h.assertTrue(byt.getCount() == 1, "Offhand BYT should shrink by 1, got " + byt.getCount());
        h.assertFalse(pregnant.isPregnant(), "BYT protection should prevent pregnancy");
        h.succeed();
    }
}
