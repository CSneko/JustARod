package org.cneko.justarod.packet;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import org.cneko.justarod.Justarod;

/**
 * S2C 蛆娘第一人称感官入侵与猎奇视觉事件包：
 * <ul>
 *   <li>{@link #EVENT_WOUND_DEBRIDE_PULSE}: 创口寄居清创 · 活体血条小虫蠕动啃咬 + 湿润酶液微晕；</li>
 *   <li>{@link #EVENT_HEADLESS_VISION}: 无头替身 · 复眼/腐胺视觉接管滤镜与侵入式低语；</li>
 *   <li>{@link #EVENT_REGURGITATE_SPLASH}: 强制反刍投喂 · 温热黏稠湿滑糊屏与柔焦；</li>
 *   <li>{@link #EVENT_TASTE_BITE}: 越界试吃死皮 · 暗红针刺微闪；</li>
 *   <li>{@link #EVENT_SWARM_CLING_SYNC}: 满身贴贴（3~4只）· 视口角落软体尾尖微探蠕动。</li>
 * </ul>
 */
public record MaggotVisualEventPayload(int eventType, int entityId, int param, int value) implements CustomPacketPayload {
    public static final int EVENT_WOUND_DEBRIDE_PULSE = 0;
    public static final int EVENT_HEADLESS_VISION = 1;
    public static final int EVENT_REGURGITATE_SPLASH = 2;
    public static final int EVENT_TASTE_BITE = 3;
    public static final int EVENT_SWARM_CLING_SYNC = 4;
    /** 服务端通知客户端打开蛆娘贴贴/背包管理面板（entityId 为交互的蛆娘，-1 表示仅管理身上已贴贴的） */
    public static final int EVENT_OPEN_CLING_MENU = 5;

    public static final int HEADLESS_TARGET_NONE = 0;
    public static final int HEADLESS_TARGET_FRESH = 1;
    public static final int HEADLESS_TARGET_ROTTEN = 2;
    public static final int HEADLESS_TARGET_DRY_BONE = 3;

    public static final Type<MaggotVisualEventPayload> ID =
            new Type<>(Identifier.fromNamespaceAndPath(Justarod.MODID, "maggot_visual_event"));

    public static final StreamCodec<RegistryFriendlyByteBuf, MaggotVisualEventPayload> CODEC = StreamCodec.ofMember(
            (p, b) -> {
                b.writeVarInt(p.eventType);
                b.writeVarInt(p.entityId);
                b.writeVarInt(p.param);
                b.writeVarInt(p.value);
            },
            b -> new MaggotVisualEventPayload(b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt())
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }
}
