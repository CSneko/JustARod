package org.cneko.justarod.api;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.cneko.toneko.common.mod.entities.INeko;
import org.cneko.toneko.common.mod.entities.NekoEntity;
import org.cneko.toneko.common.mod.util.EntityUtil;

import java.util.HashMap;
import java.util.List;

// 你也想来和我一起开银趴吗~ 嘿嘿~~
public class ImpactModel {
    private static final HashMap<Player, Boolean> using = new HashMap<>();
    private static final HashMap<Player, Integer> tickCounter = new HashMap<>();

    public static boolean isEnable(Player player) {
        return using.getOrDefault(player, false);
    }

    public static void setEnable(Player player, boolean enable) {
        using.put(player, enable);
        if (!enable) {
            tickCounter.remove(player); // 清理计数器
        }
    }

    public static void tick(Player player) {
        if (isEnable(player)) {
            int currentTick = tickCounter.getOrDefault(player, 0);
            if (currentTick >= 20) { // 每20个tick触发
                // 获取附近所有的NekoEntity
                List<LivingEntity> entities = EntityUtil.getLivingEntitiesInRange(player, player.level(), 16.0f);
                for (LivingEntity e : entities) {
                    if (e instanceof NekoEntity neko) {
                        if (canMate(neko, player)) {
                            tryMating(neko, player);
                        }
                    }
                }
                tickCounter.put(player, 0); // 重置计数器
            } else {
                tickCounter.put(player, currentTick + 1);
            }
        }
    }

    public static boolean isEnableImpact(Player player) {
        return isEnable(player);
    }

    private static boolean canMate(NekoEntity neko, Player player) {
        return neko.canMate((INeko) player);
    }

    private static void tryMating(NekoEntity neko, Player player) {
        if (player instanceof ServerPlayer) {
            // 26.x：ServerPlayer#serverLevel() 移除，改用 level() 强转
            if (player.level() instanceof ServerLevel lvl) {
                neko.tryMating(lvl, (INeko) player);
            }
        }
    }
}
