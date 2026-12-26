package org.cneko.justarod.client.event;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import org.cneko.justarod.effect.JREffects;

/**
 * 客户端高潮效果平滑状态机：
 * 为全屏粉色滤镜与镜头震动提供基于 tick + partialTick 的平滑淡入/淡出包络与独立时间基准，
 * 避免效果开始/结束瞬间闪烁跳切或受帧率影响。
 */
public final class OrgasmClientEffect {

    private static float prevWeight;
    private static float currWeight;
    private static int cachedAmplifier;
    private static float shakeSeed;

    private OrgasmClientEffect() {
    }

    public static void init() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.level == null || client.player == null) {
                prevWeight = 0f;
                currWeight = 0f;
                cachedAmplifier = 0;
                return;
            }
            prevWeight = currWeight;
            MobEffectInstance inst = client.player.getEffect(JREffects.Companion.getORGASM_EFFECT());
            if (inst != null) {
                if (currWeight <= 0.004f) {
                    shakeSeed = client.player.getRandom().nextFloat() * 100.0f;
                }
                cachedAmplifier = Math.min(inst.getAmplifier(), 4);
                int dur = inst.getDuration();
                // 无限持续时间（dur == -1）保持满强度，不要误判为 < 15
                float fadeOut = (dur >= 0 && dur < 15) ? Mth.clamp(dur / 15.0f, 0.0f, 1.0f) : 1.0f;
                currWeight += (fadeOut - currWeight) * (fadeOut > currWeight ? 0.35f : 0.25f);
            } else {
                currWeight *= 0.72f;
                if (currWeight < 0.004f) {
                    currWeight = 0f;
                }
            }
        });
    }

    public static float intensity(float partialTick) {
        return Mth.clamp(Mth.lerp(partialTick, prevWeight, currWeight), 0.0f, 1.0f);
    }

    public static float ampScale() {
        return 1.0f + cachedAmplifier * 0.18f;
    }

    public static float renderTime(Player player, float partialTick) {
        return (player.tickCount + partialTick) / 20.0f + shakeSeed;
    }
}
