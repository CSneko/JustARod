package org.cneko.justarod.event;

import net.minecraft.world.entity.player.Player;
import org.cneko.justarod.api.ImpactModel;
import org.cneko.justarod.effect.JREffects;
import org.cneko.toneko.common.mod.api.events.ChatEvents;

public class MessagingEvent {
    public static void init() {
        ChatEvents.CREATE_CHAT_PREFIXES.register((player, prefixes) -> {
            if (player != null) {
                Player mcPlayer = (Player) player;
                if (mcPlayer.hasEffect(JREffects.ORGASM_EFFECT)) {
                    prefixes.add("§4高潮");
                }
                if (mcPlayer.hasEffect(JREffects.ESTRUS_EFFECT)) {
                    prefixes.add("§6发情");
                }
                if (mcPlayer.hasEffect(JREffects.STRONG_EFFECT)) {
                    prefixes.add("§b强壮");
                }
                if (ImpactModel.isEnable(mcPlayer)) {
                    prefixes.add("§4淫趴");
                }
                if (player.getNekoLevel() >= 100) {
                    // 一看这等级就不正经
                    prefixes.add("§4淫乱猫猫");
                }
            }
        });
    }
}
