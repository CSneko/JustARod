package org.cneko.justarod.command;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.GameProfileArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.entity.Entity;
import org.cneko.justarod.ascaris.AscarisEntity;
import org.cneko.justarod.body.BodyWorld;

import java.util.UUID;

public final class BodyCommand {
    private BodyCommand() { }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("body")
                .then(Commands.literal("exit").executes(context ->
                        BodyWorld.requestHotkeyExit(context.getSource().getPlayerOrException()) ? 1 : 0))
                .then(Commands.literal("birth").executes(context -> {
                    ServerPlayer host = context.getSource().getPlayerOrException();
                    int count = BodyWorld.triggerHostBirth(host);
                    if (count == 0) {
                        context.getSource().sendSuccess(() -> Component.translatable("body.birth.none"), false);
                    }
                    return count;
                }))
                .then(Commands.literal("grab")
                        .then(Commands.argument("target", EntityArgument.player()).executes(context -> {
                            ServerPlayer host = context.getSource().getPlayerOrException();
                            ServerPlayer target = EntityArgument.getPlayer(context, "target");
                            return org.cneko.justarod.body.BodyEntrySequenceController.startGrabIn(host, target) ? 1 : 0;
                        })))
                .then(Commands.literal("pat").executes(context -> {
                    ServerPlayer host = context.getSource().getPlayerOrException();
                    int count = BodyWorld.patHostBelly(host);
                    if (count == 0) {
                        context.getSource().sendSuccess(() -> Component.translatable("body.birth.none"), false);
                    }
                    return count;
                }))
                .then(Commands.literal("hold").executes(context -> {
                    ServerPlayer host = context.getSource().getPlayerOrException();
                    BodyWorld.toggleHostHold(host);
                    return 1;
                }))
                .then(Commands.literal("belly").executes(context ->
                        BodyWorld.inspectHostBelly(context.getSource().getPlayerOrException())))
                .then(Commands.literal("cough").executes(context -> {
                    ServerPlayer host = context.getSource().getPlayerOrException();
                    int count = BodyWorld.triggerHostCough(host);
                    if (count == 0) {
                        context.getSource().sendSuccess(() -> Component.translatable("body.cough.none"), false);
                    }
                    return count;
                }))
                .then(Commands.literal("breath").executes(context ->
                        BodyWorld.inspectHostBreath(context.getSource().getPlayerOrException())))
                .then(Commands.literal("pee").executes(context -> {
                    ServerPlayer host = context.getSource().getPlayerOrException();
                    return BodyWorld.triggerHostPee(host) ? 1 : 0;
                }))
                .then(Commands.literal("bladder").executes(context ->
                        BodyWorld.inspectHostBladder(context.getSource().getPlayerOrException())))
                .then(Commands.literal("peek").executes(context ->
                        org.cneko.justarod.body.PlayerWombPeekController.togglePeek(context.getSource().getPlayerOrException()) ? 1 : 0))
                .then(Commands.literal("bless").executes(context ->
                        BodyWorld.blessHostFromWomb(context.getSource().getPlayerOrException()) ? 1 : 0))
                .then(Commands.literal("grow").executes(context -> {
                    ServerPlayer player = context.getSource().getPlayerOrException();
                    boolean cleared = org.cneko.justarod.scale.CuteScaleController.clearNewbornScale(player);
                    context.getSource().sendSuccess(() -> Component.literal(cleared
                            ? "§a已解除临时「新生体型」，恢复原本的身高啦~"
                            : "§7你目前没有处于临时「新生体型」状态。"), false);
                    return cleared ? 1 : 0;
                }))
                .then(Commands.literal("reset-player")
                        .requires(source -> source.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER))
                        .then(Commands.argument("player", GameProfileArgument.gameProfile()).executes(context -> {
                            var profiles = GameProfileArgument.getGameProfiles(context, "player");
                            if (profiles.size() != 1) throw EntityArgument.ERROR_NOT_SINGLE_PLAYER.create();
                            var profile = profiles.iterator().next();
                            return resetRegion(context.getSource(), profile.id(), Component.literal(profile.name()));
                        })))
                .then(Commands.literal("reset")
                        .requires(source -> source.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER))
                        .then(Commands.argument("host", EntityArgument.entity()).executes(context -> {
                            Entity target = EntityArgument.getEntity(context, "host");
                            UUID ownerUuid;
                            Component displayName;
                            if (target instanceof ServerPlayer sp) {
                                ownerUuid = sp.getUUID();
                                displayName = sp.getName();
                            } else if (target instanceof AscarisEntity ascaris) {
                                ownerUuid = ascaris.getBodyRegionOwnerUuid();
                                displayName = ascaris.getDisplayName();
                            } else {
                                context.getSource().sendSuccess(() -> Component.translatable(
                                        "body.reset.none", target.getDisplayName()), false);
                                return 0;
                            }
                            return resetRegion(context.getSource(), ownerUuid, displayName);
                        }))));
    }

    private static int resetRegion(CommandSourceStack source, UUID ownerUuid, Component displayName) {
        boolean reset = BodyWorld.reset(source.getServer(), ownerUuid);
        source.sendSuccess(() -> Component.translatable(
                reset ? "body.reset.success" : "body.reset.none", displayName), false);
        return reset ? 1 : 0;
    }
}
