package org.cneko.justarod.event;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerPlayer;
import org.cneko.justarod.api.ImpactModel;
import org.cneko.justarod.body.BodyWorld;
import org.cneko.justarod.config.JRConfig;

public class TickEvent {
    public static void init() {
        // 26.x Fabric：START_WORLD_TICK/END_WORLD_TICK 更名为 START_LEVEL_TICK/END_LEVEL_TICK
        ServerTickEvents.START_LEVEL_TICK.register(world -> {
            if (world.dimension().equals(BodyWorld.DIMENSION) && !JRConfig.isInsideBodyEnabled()) {
                return;
            }
            for (ServerPlayer player : world.players()) {
                if (ImpactModel.isEnable(player)) {
                    ImpactModel.tick(player);
                }
            }
        });

        ServerTickEvents.END_LEVEL_TICK.register(world -> {
            if (world.dimension().equals(BodyWorld.DIMENSION) && !JRConfig.isInsideBodyEnabled()) {
                return;
            }
            YuriKissManager.onWorldTick(world);
        });
    }
}
