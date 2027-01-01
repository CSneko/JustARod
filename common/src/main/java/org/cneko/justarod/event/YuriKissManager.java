package org.cneko.justarod.event;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.cneko.justarod.effect.JREffects;
import org.cneko.justarod.entity.Pregnant;
import org.cneko.toneko.common.mod.entities.NekoEntity;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class YuriKissManager {
    // 记录实体上一次触发亲亲的时间戳，防止每 tick 都在疯狂冒爱心（冷却设为 1 秒）
    private static final ConcurrentHashMap<UUID, Long> LAST_KISS_TIME = new ConcurrentHashMap<>();

    private YuriKissManager() {}

    public static void onWorldTick(ServerLevel world) {
        // 每 10 tick (0.5秒) 检查一次，大幅节省服务器性能
        if (world.getGameTime() % 10L != 0L) {
            return;
        }

        // 遍历世界中的玩家，以玩家为中心搜索附近 32 格的实体。
        // 这样既能实现 玩家x玩家、玩家x猫娘，也能实现玩家视距内的 猫娘x猫娘。
        for (ServerPlayer player : world.players()) {
            AABB box = player.getBoundingBox().inflate(32.0);

            // 找出所有正在潜行（蹲下）且符合百合条件的实体
            List<LivingEntity> candidates = world.getEntitiesOfClass(LivingEntity.class, box, YuriKissManager::isReadyYuriKiss);

            // 遍历并两两匹配
            for (int i = 0; i < candidates.size(); i++) {
                LivingEntity e1 = candidates.get(i);

                // 检查 e1 的冷却 (5秒内不重复触发)
                long time1 = LAST_KISS_TIME.getOrDefault(e1.getUUID(), 0L);
                if (world.getGameTime() - time1 < 20L) {
                    continue;
                }

                for (int j = i + 1; j < candidates.size(); j++) {
                    LivingEntity e2 = candidates.get(j);

                    // 检查 e2 的冷却
                    long time2 = LAST_KISS_TIME.getOrDefault(e2.getUUID(), 0L);
                    if (world.getGameTime() - time2 < 20L) {
                        continue;
                    }

                    // 1. 距离判定 (距离平方 < 2.25，即实际距离 < 1.5格)
                    if (e1.distanceToSqr(e2) > 2.25) {
                        continue;
                    }

                    // 2. 面朝向判定 (互相看着对方)
                    if (isFaceToFace(e1, e2)) {
                        // 触发贴贴！重置冷却时间
                        LAST_KISS_TIME.put(e1.getUUID(), world.getGameTime());
                        LAST_KISS_TIME.put(e2.getUUID(), world.getGameTime());

                        applyKissEffect(e1, e2, world);
                        break; // e1 已经匹配成功，跳出内层循环，不再同时和第三个人亲
                    }
                }
            }
        }
    }

    /**
     * 判断是否是百合
     */
    private static boolean isReadyYuriKiss(LivingEntity entity) {
        // 1. 对于 NekoEntity，判断是否带有 yuri 标签
        if (entity instanceof NekoEntity neko) {
            return neko.getMoeTags().contains("yuri");
        }

        // 2. 对于玩家或其他实体，判断是否实现了 Pregnant 接口且是百合
        if (!(entity instanceof Pregnant pregnant)) {
            return false;
        }

        // 如果是玩家，还要蹲下
        boolean sneaking = true;
        if (entity instanceof Player && !entity.isShiftKeyDown()) {
            sneaking = false;
        }
        return pregnant.isYuri() && sneaking;
    }

    /**
     * 判断两个实体是否面对面
     */
    private static boolean isFaceToFace(LivingEntity e1, LivingEntity e2) {
        // 获取两者的视线方向向量
        Vec3 look1 = e1.getViewVector(1.0f).normalize();
        Vec3 look2 = e2.getViewVector(1.0f).normalize();

        // 计算 e1 指向 e2 的位置方向向量
        Vec3 vec1To2 = e2.getEyePosition().subtract(e1.getEyePosition()).normalize();
        Vec3 vec2To1 = vec1To2.scale(-1.0); // 反过来就是 e2 指向 e1

        // 计算点乘（判断视线和位置方向是否基本一致）
        // 点乘结果 > 0.6 大约表示视角偏差在 50 度以内，容错率比较舒适
        double dot1 = look1.dot(vec1To2);
        double dot2 = look2.dot(vec2To1);

        return dot1 > 0.6 && dot2 > 0.6;
    }

    /**
     * 应用亲亲效果（纯粒子和药水，无提示）
     */
    private static void applyKissEffect(LivingEntity e1, LivingEntity e2, ServerLevel world) {
        // 在两者正中间偏上的位置（大概在头部高度）生成爱心粒子
        double midX = (e1.getX() + e2.getX()) / 2.0;
        double midY = (e1.getY() + e2.getY()) / 2.0 + 1.2;
        double midZ = (e1.getZ() + e2.getZ()) / 2.0;

        // 参数：粒子类型，X，Y，Z，数量，X偏移，Y偏移，Z偏移，速度
        world.sendParticles(ParticleTypes.HEART, midX, midY, midZ, 8, 0.3, 0.3, 0.3, 0.05);

        // 赋予百合花香效果 (持续 5 秒 = 100 tick)
        e1.addEffect(new MobEffectInstance(JREffects.LILY_PHEROMONE_EFFECT, 20 * 5, 0));
        e2.addEffect(new MobEffectInstance(JREffects.LILY_PHEROMONE_EFFECT, 20 * 5, 0));
    }
}
