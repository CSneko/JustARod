package org.cneko.justarod.entity.ai;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import org.cneko.justarod.JRUtil;
import org.cneko.justarod.entity.SeeeeexNekoEntity;
import org.cneko.toneko.common.mod.entities.INeko;
import org.cneko.toneko.common.mod.entities.NekoEntity;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;

/*
和你交配，同意一下
 */
public class SexualIntercourseGoal extends Goal {
    private final SeeeeexNekoEntity neko;
    // 将目标类型改为 INeko 以兼容 Player 和 NekoEntity
    @Nullable
    private INeko target = null;

    public SexualIntercourseGoal(SeeeeexNekoEntity neko) {
        this.neko = neko;
    }

    @Override
    public boolean canUse() {
        return true;
    }

    public void slowTick() {
        if (neko.level() instanceof ServerLevel world) {
            // 如果已有目标且可以交配
            if (target != null && neko.canMate(target)) {
                if (neko.nekoMateGoal.target == null) {
                    neko.tryMating(world, target);
                }
                return;
            }

            // 如果没有目标，且欲望达标，则开始寻找新目标
            if (neko.getSexualDesire() >= 50) {
                float range = neko.getSexualDesire() * 0.09f;

                // 1. 优先寻找范围内的玩家 (默认行为)
                INeko newTarget = null;
                List<Player> players = JRUtil.getPlayerInRange(neko.level(), neko, range);
                for (Player player : players) {
                    if (neko.canMate((INeko) player)) {
                        newTarget = (INeko) player;
                        break;
                    }
                }

                // 2. 如果开启了AUTO_MATE_WITH_NEKO 且 周围没有合适的玩家，则寻找周围其他的Neko
                if (newTarget == null && SeeeeexNekoEntity.AUTO_MATE_WITH_NEKO) {
                    AABB searchBox = neko.getBoundingBox().inflate(range);
                    newTarget = neko.level().getEntitiesOfClass(
                                    NekoEntity.class,
                                    searchBox,
                                    it -> it != neko && neko.canMate(it) // 排除自己，并且满足交配条件
                            ).stream()
                            .min(Comparator.comparingDouble(it -> it.distanceTo(neko))) // 找离得最近的那个
                            .orElse(null);
                }

                target = newTarget;
            } else {
                target = null;
            }
        }
    }
}
