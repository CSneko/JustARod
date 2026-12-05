package org.cneko.justarod.body;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.sounds.SoundEventListener;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.cneko.justarod.block.JRBlocks;
import org.cneko.justarod.block.body.DigestiveFluid;
import org.cneko.justarod.block.body.PylorusBlock;
import org.cneko.justarod.body.PlayerBodyAnatomy.Layout;
import org.cneko.justarod.client.JRKeyBindings;
import org.cneko.justarod.packet.BodyTravelPayload;
import org.cneko.justarod.scale.CuteScaleController;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

public class PlayerBodyClientGameTests implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        try (var world = context.worldBuilder().create()) {
            var server = world.getServer();
            UUID hostId = server.computeOnServer(game -> {
                var outside = game.overworld();
                var visitor = game.getPlayerList().getPlayers().getFirst();
                outside.setBlockAndUpdate(new BlockPos(0, 159, 0), Blocks.STONE.defaultBlockState());
                outside.setBlockAndUpdate(new BlockPos(0, 159, 2), Blocks.STONE.defaultBlockState());
                visitor.teleportTo(0.5, 160, 0.5);

                var profile = new GameProfile(UUID.randomUUID(), "BodyTestHost");
                var cookie = CommonListenerCookie.createInitial(profile, false);
                var host = new ServerPlayer(game, outside, profile, cookie.clientInformation());
                var connection = new Connection(PacketFlow.SERVERBOUND);
                new EmbeddedChannel(connection);
                game.getPlayerList().placeNewPlayer(connection, host, cookie);
                host.setGameMode(GameType.SURVIVAL);
                host.teleportTo(0.5, 160, 2.5);

                var data = BodyRegionData.get(game);
                long legacy = data.regionFor(host.getUUID());
                var body = game.getLevel(BodyWorld.DIMENSION);
                int cx = BodyRegionData.centerX(legacy);
                int cz = BodyRegionData.centerZ(legacy);
                var mouth = new BlockPos(cx - 18, BodyWorld.FLOOR_Y, cz);
                body.setBlockAndUpdate(mouth, Blocks.SHROOMLIGHT.defaultBlockState());
                body.setBlockAndUpdate(mouth.west(), Blocks.DIAMOND_BLOCK.defaultBlockState());
                body.setBlockAndUpdate(new BlockPos(cx, BodyWorld.FLOOR_Y - 1, cz), Blocks.BEDROCK.defaultBlockState());
                data.markInitialized(legacy);
                CuteScaleController.setCuteScaleImmediate(visitor, 0.42);
                check(BodyWorld.enter(visitor, host, BodyWorld.MOUTH), "The original mouth remains accessible");
                check(closeScale(visitor.getScale(), 1.0) && visitor.getBbHeight() >= 1.79,
                        "A shrunken visitor returns to standing size and collision height inside");
                check(visitor.getX() == mouth.getX() + 0.5 && body.getBlockState(mouth.west()).is(Blocks.DIAMOND_BLOCK),
                        "An initialized legacy room keeps its mouth position and player blocks");
                check(BodyWorld.exit(visitor), "The visitor can exit the original room");
                check(closeScale(visitor.getScale(), 0.42), "Exit restores the original shrunken size");
                CuteScaleController.setCuteScaleImmediate(visitor, 1.0);
                check(BodyWorld.reset(game, host.getUUID()), "An explicit reset allocates a fresh region");
                long upper = data.currentRegion(host.getUUID());
                BodyWorld.preparePlayerRegion(body, data, upper);
                cx = BodyRegionData.centerX(upper);
                cz = BodyRegionData.centerZ(upper);
                var obstruction = new BlockPos(cx - 10, BodyWorld.FLOOR_Y + 1, cz - 9);
                body.setBlockAndUpdate(obstruction, Blocks.DIAMOND_BLOCK.defaultBlockState());
                var scale = visitor.getAttribute(Attributes.SCALE);
                scale.setBaseValue(3.0);
                check(BodyWorld.enter(visitor, host, BodyWorld.MOUTH), "An obstructed upgrade leaves the upper tract usable");
                check(closeScale(visitor.getScale(), 1.10) && visitor.getBbHeight() < 2.0,
                        "A large visitor fits through a two-block passage inside");
                CuteScaleController.setCuteScaleImmediate(visitor, 0.25);
                check(closeScale(visitor.getScale(), 1.0) && closeScale(scale.getBaseValue(), 3.0),
                        "Changing scale inside recomputes the limit while preserving the vanilla base");
                check(!data.hasPlayerIntestines(upper) && body.getBlockState(obstruction).is(Blocks.DIAMOND_BLOCK),
                        "Expansion does not overwrite a player's block or mark an incomplete upgrade");
                check(BodyWorld.exit(visitor), "The visitor can return before clearing the obstruction");
                check(closeScale(visitor.getScale(), 0.75), "Exit restores the combined vanilla and cute scale");
                scale.setBaseValue(1.0);
                CuteScaleController.setCuteScaleImmediate(visitor, 1.0);
                body.removeBlock(obstruction, false);
                return host.getUUID();
            });
            int centerX = server.computeOnServer(game ->
                    BodyRegionData.centerX(BodyRegionData.get(game).currentRegion(hostId)));
            int centerZ = server.computeOnServer(game ->
                    BodyRegionData.centerZ(BodyRegionData.get(game).currentRegion(hostId)));
            context.waitFor(mc -> mc.player != null && mc.level != null && mc.level.dimension().equals(Level.OVERWORLD));
            context.runOnClient(mc -> ClientPlayNetworking.send(new BodyTravelPayload(hostId, BodyWorld.MOUTH)));
            context.waitFor(mc -> mc.level != null && mc.level.dimension().equals(BodyWorld.DIMENSION)
                    && mc.player.getX() == centerX + PlayerBodyAnatomy.MOUTH_ENTRY_X + 0.5);
            context.waitTicks(8);
            check(context.computeOnClient(mc -> Math.abs(mc.player.getYRot() + 90) < 1),
                    "Mouth entry faces the route toward the stomach");
            check(context.computeOnClient(mc -> {
                BlockPos floor = mc.player.blockPosition().below().east();
                int esophagusX = PlayerBodyAnatomy.PHARYNX_START_X + 1;
                return mc.level.getBlockState(floor).is(JRBlocks.BODY_ORAL_MUCOSA)
                        && floor.getY() == PlayerBodyAnatomy.MOUTH_FLOOR_Y
                        && mc.level.getBlockState(new BlockPos(centerX + esophagusX,
                                PlayerBodyAnatomy.upperFloorY(esophagusX), centerZ)).is(JRBlocks.BODY_PHARYNGEAL_MUSCLE)
                        && mc.level.getBlockState(new BlockPos(centerX + PlayerBodyAnatomy.STOMACH_ENTRY_X,
                                PlayerBodyAnatomy.STOMACH_ENTRY_Y - 1, centerZ)).is(JRBlocks.BODY_GASTRIC_FOLDS);
            }), "Each part of the route renders its own tissue blocks");

            var swallows = new AtomicInteger();
            var arrivals = new AtomicInteger();
            SoundEventListener listener = (sound, event, range) -> {
                if (sound.getSource() != SoundSource.AMBIENT) return;
                if (sound.getIdentifier().equals(SoundEvents.GENERIC_DRINK.value().location())) swallows.incrementAndGet();
                if (sound.getIdentifier().equals(SoundEvents.BUBBLE_COLUMN_BUBBLE_POP.location())) arrivals.incrementAndGet();
            };
            context.runOnClient(mc -> mc.getSoundManager().addListener(listener));
            try {
                server.runOnServer(game -> finishMeal(game.getPlayerList().getPlayer(hostId)));
                context.waitFor(mc -> swallows.get() == 1, 100);
                check(server.computeOnServer(game -> game.getPlayerList().getPlayer(hostId).getMainHandItem().isEmpty()),
                        "The host actually finished the last item in the stack");
                context.waitFor(mc -> Integer.parseInt(mc.particleEngine.countParticles()) >= 12, 30);
                context.takeScreenshot("player-body-mouth-chyme");

                context.getInput().holdKey(options -> options.keyUp);
                try {
                    context.waitFor(mc -> mc.player.getX() >= centerX + PlayerBodyAnatomy.STOMACH_START_X + 3
                            && mc.player.getY() < PlayerBodyAnatomy.MOUTH_FLOOR_Y - 8, 220);
                } catch (AssertionError e) {
                    throw new AssertionError("The esophagus route stalled at "
                            + context.computeOnClient(mc -> mc.player.position()), e);
                } finally {
                    context.getInput().releaseKey(options -> options.keyUp);
                }
                int previousArrivals = arrivals.get();
                server.runOnServer(game -> finishMeal(game.getPlayerList().getPlayer(hostId)));
                context.waitFor(mc -> swallows.get() == 2, 100);
                context.waitFor(mc -> arrivals.get() > previousArrivals, 90);
                context.takeScreenshot("player-body-deep-stomach");

                server.runOnServer(game -> {
                    var data = BodyRegionData.get(game);
                    long slot = data.currentRegion(hostId);
                    check(data.hasPlayerIntestines(slot), "Re-entry upgrades the existing upper tract once its footprint is clear");
                    var body = game.getLevel(BodyWorld.DIMENSION);
                    int cx = BodyRegionData.centerX(slot);
                    int cz = BodyRegionData.centerZ(slot);
                    int floorY = BodyWorld.FLOOR_Y;
                    check(body.getBlockState(new BlockPos(cx, floorY, cz)).isAir(),
                            "New regions omit the old open platform");
                    var saliva = new BlockPos(cx - 64, PlayerBodyAnatomy.MOUTH_FLOOR_Y + 1, cz + 2);
                    var acid = new BlockPos(cx - 40, floorY - 5, cz + 3);
                    var bile = new BlockPos(cx - 11, floorY + 1, cz - 9);
                    check(body.getFluidState(saliva).is(DigestiveFluid.SALIVA)
                                    && body.getFluidState(acid).is(DigestiveFluid.GASTRIC_JUICE)
                                    && body.getFluidState(acid.above(4)).is(DigestiveFluid.GASTRIC_JUICE)
                                    && body.getFluidState(bile).is(DigestiveFluid.INTESTINAL_FLUID),
                            "Saliva, gastric juice, and intestinal fluid are real fluid states");
                    for (var segment : PlayerBodyIntestines.tract(Layout.EXPANDED)) {
                        int steps = 2 * (int) Math.ceil(Math.hypot(segment.x1() - segment.x0(), segment.z1() - segment.z0()));
                        for (int i = 0; i <= steps; i++) {
                            double progress = i / (double) steps;
                            int x = (int) Math.floor(0.5 + segment.xAt(progress));
                            int z = (int) Math.floor(0.5 + segment.zAt(progress));
                            if (x == PlayerBodyAnatomy.PYLORUS_X && z == PlayerBodyAnatomy.PYLORUS_Z) continue;
                            var column = PlayerBodyIntestines.closestSegment(Layout.EXPANDED, x, z);
                            check(column != null, "A tract waypoint is missing its tunnel");
                            int localFloor = column.floorAt(column.progress(x, z));
                            var feet = new BlockPos(cx + x, floorY + localFloor + 1, cz + z);
                            check(body.getBlockState(feet).getCollisionShape(body, feet).isEmpty()
                                            && body.getBlockState(feet.above()).getCollisionShape(body, feet.above()).isEmpty()
                                            && body.getBlockState(feet.below()).isCollisionShapeFullBlock(body, feet.below()),
                                    "The intestinal centerline is traversable at " + feet);
                        }
                    }
                    var visitor = game.getPlayerList().getPlayers().getFirst();
                    var gate = PlayerBodyPylorus.center(slot, Layout.EXPANDED);
                    var gateState = body.getBlockState(gate);
                    check(gateState.is(JRBlocks.BODY_PYLORUS) && gateState.getValue(PylorusBlock.AXIS) == Direction.Axis.X,
                            "The pylorus faces along the outlet into the duodenal bulb");
                    long phase = Math.floorMod(body.getGameTime() + slot, PlayerBodyPylorus.PERIOD_TICKS);
                    long openTime = body.getGameTime() + PlayerBodyPylorus.PERIOD_TICKS - phase;
                    long closedTime = openTime + PlayerBodyPylorus.PERIOD_TICKS - 1;
                    PlayerBodyPylorus.synchronize(body, slot, Layout.EXPANDED, closedTime);
                    check(body.getBlockState(gate).is(JRBlocks.BODY_PYLORUS)
                                    && !body.getBlockState(gate).getCollisionShape(body, gate).isEmpty(),
                            "The contracted pylorus blocks passage");
                    PlayerBodyPylorus.synchronize(body, slot, Layout.EXPANDED, openTime);
                    check(body.getBlockState(gate).getCollisionShape(body, gate).isEmpty(),
                            "The relaxed pylorus is a walkable opening");
                    visitor.teleportTo(gate.getX() + 0.5, gate.getY() - 1, gate.getZ() + 0.5);
                    PlayerBodyPylorus.synchronize(body, slot, Layout.EXPANDED, closedTime);
                    check(body.getBlockState(gate).getValue(PylorusBlock.OPEN),
                            "The pylorus defers contraction while a player occupies the opening");
                    visitor.setGameMode(GameType.SURVIVAL);
                    visitor.setHealth(visitor.getMaxHealth());
                    visitor.teleportTo(acid.getX() + 0.5, acid.getY() + 0.05, acid.getZ() + 0.5);
                });
                context.waitFor(mc -> mc.player.isInWater() && mc.player.getHealth() < mc.player.getMaxHealth(), 100);
                context.takeScreenshot("player-body-gastric-juice");

                server.runOnServer(game -> {
                    game.getPlayerList().getPlayers().getFirst().teleportTo(
                            centerX - 9.5, BodyWorld.FLOOR_Y + 1, centerZ - 8.5);
                });
                context.waitFor(mc -> mc.player.getZ() < centerZ - 8, 60);
                context.getInput().lookAt(180, 5);
                context.runOnClient(mc -> mc.particleEngine.clearParticles());
                context.waitFor(mc -> Integer.parseInt(mc.particleEngine.countParticles()) >= 4, 310);
                context.takeScreenshot("player-body-duodenum");

                context.getInput().holdKey(options -> options.keyShift);
                try {
                    server.runOnServer(game -> {
                        var visitor = game.getPlayerList().getPlayers().getFirst();
                        visitor.setHealth(visitor.getMaxHealth());
                        visitor.teleportTo(centerX - 51.5, BodyWorld.FLOOR_Y, centerZ - 25.5);
                    });
                    context.waitFor(mc -> mc.player.getX() == centerX - 51.5, 60);
                    context.waitTicks(155);
                    check(context.computeOnClient(mc -> !mc.player.isInWater()
                                    && mc.player.getHealth() == mc.player.getMaxHealth()),
                            "The dry side of the jejunum is safe through an entire wave");
                    server.runOnServer(game -> {
                        var visitor = game.getPlayerList().getPlayers().getFirst();
                        var pool = new BlockPos(centerX - 52, BodyWorld.FLOOR_Y, centerZ - 24);
                        check(visitor.level().getFluidState(pool).is(DigestiveFluid.INTESTINAL_FLUID),
                                "The other side of the jejunum contains a visible pool");
                        visitor.teleportTo(pool.getX() + 0.5, pool.getY(), pool.getZ() + 0.5);
                    });
                    context.waitFor(mc -> mc.player.isInWater() && mc.player.getHealth() < mc.player.getMaxHealth(), 180);
                    context.takeScreenshot("player-body-small-intestine");
                } finally {
                    context.getInput().releaseKey(options -> options.keyShift);
                }

                context.getInput().pressKey(JRKeyBindings.BODY_EXIT_KEY);
                context.waitFor(mc -> mc.level != null && mc.level.dimension().equals(Level.OVERWORLD)
                        && mc.player.getY() == 160, 100);

                context.runOnClient(mc -> ClientPlayNetworking.send(new BodyTravelPayload(hostId, BodyWorld.ANUS)));
                context.waitFor(mc -> mc.level.dimension().equals(BodyWorld.DIMENSION)
                        && mc.player.getX() == centerX + PlayerBodyIntestines.RECTUM_X + 0.5);
                int exitZ = centerZ + PlayerBodyIntestines.rectum(Layout.EXPANDED).z1();
                context.getInput().lookAt(0, 5);
                context.getInput().holdKey(options -> options.keyUp);
                try {
                    context.waitFor(mc -> mc.player.getZ() >= exitZ - 2.5, 70);
                } finally {
                    context.getInput().releaseKey(options -> options.keyUp);
                }
                server.runOnServer(game -> {
                    var visitor = game.getPlayerList().getPlayers().getFirst();
                    var valve = new BlockPos(centerX + PlayerBodyIntestines.RECTUM_X, BodyWorld.FLOOR_Y, exitZ);
                    var level = visitor.level();
                    check(level.getBlockState(valve).is(JRBlocks.BODY_RECTAL_VALVE), "The rectum has a dedicated exit");
                    level.getBlockState(valve).useWithoutItem(level, visitor,
                            new BlockHitResult(Vec3.atCenterOf(valve), Direction.UP, valve, false));
                    check(visitor.level().dimension().equals(Level.OVERWORLD), "The rectal valve returns the visitor");
                });
            } finally {
                context.runOnClient(mc -> mc.getSoundManager().removeListener(listener));
            }
        }
    }

    private static void finishMeal(ServerPlayer player) {
        player.getFoodData().setFoodLevel(10);
        player.setItemInHand(InteractionHand.MAIN_HAND,
                new ItemStack(Items.APPLE).finishUsingItem(player.level(), player));
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static boolean closeScale(double actual, double expected) {
        return Math.abs(actual - expected) < 0.001;
    }
}
