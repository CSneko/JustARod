package org.cneko.justarod.packet;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import static org.cneko.justarod.Justarod.MODID;

/**
 * C2S: 客户端请求查看/刷新指定实体的身体数值快照。
 * targetEntityId <= 0 表示请求查看玩家自己。
 */
public record BodyStatsRequestPayload(int targetEntityId, boolean openIfClosed) implements CustomPacketPayload {

    public static final Type<BodyStatsRequestPayload> ID =
            new Type<>(Identifier.fromNamespaceAndPath(MODID, "body_stats_request"));

    public static final StreamCodec<RegistryFriendlyByteBuf, BodyStatsRequestPayload> CODEC =
            StreamCodec.ofMember(BodyStatsRequestPayload::write, BodyStatsRequestPayload::read);

    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(targetEntityId);
        buf.writeBoolean(openIfClosed);
    }

    private static BodyStatsRequestPayload read(RegistryFriendlyByteBuf buf) {
        int entityId = buf.readVarInt();
        boolean open = buf.readBoolean();
        return new BodyStatsRequestPayload(entityId, open);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }
}
