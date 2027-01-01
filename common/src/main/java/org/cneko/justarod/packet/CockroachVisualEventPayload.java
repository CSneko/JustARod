package org.cneko.justarod.packet;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import org.cneko.justarod.Justarod;

/**
 * S2C 蟑螂娘箱缝露触角与跳脸视觉事件包：
 * <ul>
 *   <li>{@link #EVENT_WING_JUMPSCARE}: 绯缎开箱展翅跳脸（相机短震 + 边缘暗金羽翼残影）；</li>
 *   <li>{@link #EVENT_CHEST_BURST}: 箱盖猛弹回落曲线；</li>
 *   <li>{@link #EVENT_CHEST_SHIVER}: 箱内啃食/缩回/拉盖轻微抖动；</li>
 *   <li>{@link #EVENT_YANDERE_PULSE}: 病娇心跳重击脉冲 + 柔和视线牵引；</li>
 *   <li>{@link #EVENT_YANDERE_MELT}: 温柔哄好后暗红融化为暖粉甜光。</li>
 * </ul>
 */
public record CockroachVisualEventPayload(int eventType, int entityId, int x, int y, int z, int param)
        implements CustomPacketPayload {
    public static final int EVENT_WING_JUMPSCARE = 0;
    public static final int EVENT_CHEST_BURST = 1;
    public static final int EVENT_CHEST_SHIVER = 2;
    public static final int EVENT_YANDERE_PULSE = 3;
    public static final int EVENT_YANDERE_MELT = 4;

    public static final Type<CockroachVisualEventPayload> ID =
            new Type<>(Identifier.fromNamespaceAndPath(Justarod.MODID, "cockroach_visual_event"));

    public static final StreamCodec<RegistryFriendlyByteBuf, CockroachVisualEventPayload> CODEC =
            StreamCodec.ofMember(
                    (p, b) -> {
                        b.writeVarInt(p.eventType);
                        b.writeVarInt(p.entityId);
                        b.writeInt(p.x);
                        b.writeInt(p.y);
                        b.writeInt(p.z);
                        b.writeVarInt(p.param);
                    },
                    b -> new CockroachVisualEventPayload(
                            b.readVarInt(),
                            b.readVarInt(),
                            b.readInt(),
                            b.readInt(),
                            b.readInt(),
                            b.readVarInt()
                    )
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }
}
