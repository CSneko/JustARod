package org.cneko.justarod.client.event;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import org.cneko.justarod.client.JRKeyBindings;
import org.cneko.justarod.packet.BodyStatsRequestPayload;

public class RealClientTickEvent {
    public static void init() {
        ClientTickEvents.START_CLIENT_TICK.register(client -> {
            while (JRKeyBindings.EXCREMENT_KEY.consumeClick()) {
                if (client.player != null) {
                    client.player.connection.sendCommand("jr excretion release");
                }
            }
            while (JRKeyBindings.URINATE_KEY.consumeClick()) {
                if (client.player != null) {
                    client.player.connection.sendCommand("jr urination release");
                }
            }
            while (JRKeyBindings.STATUS_KEY.consumeClick()) {
                if (client.player != null) {
                    ClientPlayNetworking.send(new BodyStatsRequestPayload(-1, true));
                }
            }
        });
    }
}
