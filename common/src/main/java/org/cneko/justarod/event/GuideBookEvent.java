package org.cneko.justarod.event;

import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.cneko.justarod.item.JRGuideBook;

/*
进服送手册，人手一本喵~
（参考 toNeko 的做法：背包里没有就补发，装了帕秋莉才发）
 */
public class GuideBookEvent {
    public static void init() {
        ServerPlayConnectionEvents.JOIN.register((handler, _, _) -> {
            ServerPlayer player = handler.player;

            // 已经拥有手册的玩家不再发放
            for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                if (JRGuideBook.isOurGuideBook(player.getInventory().getItem(i))) {
                    return;
                }
            }

            ItemStack guideBook = JRGuideBook.createGuideBookStack();
            if (!guideBook.isEmpty()) {
                player.getInventory().add(guideBook);
            }
        });
    }
}
