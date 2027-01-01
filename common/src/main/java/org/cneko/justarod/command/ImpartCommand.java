package org.cneko.justarod.command;

import com.mojang.brigadier.context.CommandContext;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import org.cneko.justarod.api.ImpactModel;

import java.util.Objects;

import static net.minecraft.commands.Commands.literal;
import static org.cneko.toneko.common.mod.util.PermissionUtil.has;

public class ImpartCommand {
    public static void init() {
        CommandRegistrationCallback.EVENT.register((dispatcher, _, _) ->
            dispatcher.register(literal("impart")
                .requires(source -> has(source, Permissions.COMMAND_IMPART))
                .executes(ImpartCommand::execute)
            )
        );
    }

    private static int execute(CommandContext<CommandSourceStack> context) {
        Player player = Objects.requireNonNull(context.getSource().getPlayer());
        // 如果开启了银趴，则关闭
        if (ImpactModel.isEnable(player)) {
            ImpactModel.setEnable(player, false);
            context.getSource().sendSuccess(
                () -> Component.translatable("command.justarod.impart.disable"),
                false
            );
        } else {
            ImpactModel.setEnable(player, true);
            context.getSource().sendSuccess(
                () -> Component.translatable("command.justarod.impart.enable"),
                false
            );
        }
        return 1;
    }
}
