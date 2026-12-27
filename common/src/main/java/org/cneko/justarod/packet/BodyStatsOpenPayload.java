package org.cneko.justarod.packet;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import org.cneko.justarod.property.JRProperty;
import org.cneko.justarod.property.JRRegistry;

import java.util.ArrayList;
import java.util.List;

import static org.cneko.justarod.Justarod.MODID;

/**
 * S2C: 服务端下发指定实体的完整身体数值快照与编辑权限，用于打开或刷新可视化身体数值面板。
 */
public record BodyStatsOpenPayload(
        int targetEntityId,
        String targetName,
        boolean canEdit,
        boolean supportsBdsm,
        boolean supportsPower,
        boolean openIfClosed,
        List<Object> values
) implements CustomPacketPayload {

    public static final Type<BodyStatsOpenPayload> ID =
            new Type<>(Identifier.fromNamespaceAndPath(MODID, "body_stats_open"));

    public static final StreamCodec<RegistryFriendlyByteBuf, BodyStatsOpenPayload> CODEC =
            StreamCodec.ofMember(BodyStatsOpenPayload::write, BodyStatsOpenPayload::read);

    @SuppressWarnings("unchecked")
    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(targetEntityId);
        buf.writeUtf(targetName, 128);
        buf.writeBoolean(canEdit);
        buf.writeBoolean(supportsBdsm);
        buf.writeBoolean(supportsPower);
        buf.writeBoolean(openIfClosed);
        List<JRProperty<?>> properties = JRRegistry.INSTANCE.getPROPERTIES();
        for (int i = 0; i < properties.size(); i++) {
            JRProperty<Object> prop = (JRProperty<Object>) properties.get(i);
            prop.writeToBuf(buf, values.get(i));
        }
    }

    private static BodyStatsOpenPayload read(RegistryFriendlyByteBuf buf) {
        int entityId = buf.readVarInt();
        String name = buf.readUtf(128);
        boolean canEdit = buf.readBoolean();
        boolean supportsBdsm = buf.readBoolean();
        boolean supportsPower = buf.readBoolean();
        boolean openIfClosed = buf.readBoolean();
        List<Object> decoded = new ArrayList<>();
        for (JRProperty<?> prop : JRRegistry.INSTANCE.getPROPERTIES()) {
            decoded.add(prop.readFromBuf(buf));
        }
        return new BodyStatsOpenPayload(entityId, name, canEdit, supportsBdsm, supportsPower, openIfClosed, decoded);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }
}
