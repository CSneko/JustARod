package org.cneko.justarod.item.electric;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.cneko.justarod.packet.FrictionPayload;

public class TribochargingRod extends Item {
    public TribochargingRod(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level world, Player user, InteractionHand hand) {
        // 打开屏幕
        if (user instanceof ServerPlayer serverPlayer) {
            ServerPlayNetworking.send(serverPlayer, new FrictionPayload("a"));
        }
        return super.use(world, user, hand);
    }
}
