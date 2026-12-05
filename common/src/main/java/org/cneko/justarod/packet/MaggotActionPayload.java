package org.cneko.justarod.packet;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import org.cneko.justarod.Justarod;

/**
 * C2S 蛆娘贴贴/背包快捷操作包：
 * <ul>
 *   <li>{@link #ACTION_ATTACH_SLOT}: 将指定蛆娘贴到玩家指定槽位（1=头顶, 2=后背, 3=左大腿, 4=右大腿），目标槽位被占时自动互换或轻放；</li>
 *   <li>{@link #ACTION_DETACH_ONE}: 温柔放下指定贴贴中的蛆娘；</li>
 *   <li>{@link #ACTION_DETACH_ALL}: 一键放下身上所有贴贴中的蛆娘；</li>
 *   <li>{@link #ACTION_OPEN_BAG}: 打开指定蛆娘的 18 格小背包（无需瞄准头顶/后背碰撞箱）；</li>
 *   <li>{@link #ACTION_TOGGLE_SIT}: 切换指定蛆娘坐下/跟随（贴贴中先轻放再坐下）。</li>
 * </ul>
 */
public record MaggotActionPayload(int action, int entityId, int param) implements CustomPacketPayload {
    public static final int ACTION_ATTACH_SLOT = 1;
    public static final int ACTION_DETACH_ONE = 2;
    public static final int ACTION_DETACH_ALL = 3;
    public static final int ACTION_OPEN_BAG = 4;
    public static final int ACTION_TOGGLE_SIT = 5;

    public static final Type<MaggotActionPayload> ID =
            new Type<>(Identifier.fromNamespaceAndPath(Justarod.MODID, "maggot_action"));

    public static final StreamCodec<RegistryFriendlyByteBuf, MaggotActionPayload> CODEC = StreamCodec.ofMember(
            (p, b) -> {
                b.writeVarInt(p.action);
                b.writeVarInt(p.entityId);
                b.writeVarInt(p.param);
            },
            b -> new MaggotActionPayload(b.readVarInt(), b.readVarInt(), b.readVarInt())
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }
}
