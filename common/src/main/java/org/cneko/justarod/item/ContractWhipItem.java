package org.cneko.justarod.item;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.cneko.toneko.common.mod.entities.INeko;

import java.util.ArrayList;

public class ContractWhipItem extends WhipItem {

    public ContractWhipItem(Properties properties) {
        super(properties);
    }

    @Override
    protected void hitTarget(LivingEntity attacker, LivingEntity target, float amount) {
        if (target instanceof INeko neko) {
            if (neko.isNeko() && !neko.hasOwner(attacker.getUUID()) && target.getRandom().nextInt(3) == 0) {
                if (attacker instanceof Player attackerPlayer) {
                    attackerPlayer.sendSystemMessage(Component.literal("§a你成为了" + target.getName().getString() + "的主人喵！"));
                }
                neko.addOwner(attacker.getUUID(), new INeko.Owner(new ArrayList<>(), 0));
                if (target instanceof Player targetPlayer) {
                    targetPlayer.sendSystemMessage(Component.literal("§a" + target.getName().getString() + "成为了你的主人喵！"));
                }
            }
        }
        super.hitTarget(attacker, target, amount);
    }
}
