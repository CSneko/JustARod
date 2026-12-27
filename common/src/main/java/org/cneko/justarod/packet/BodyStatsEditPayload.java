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
 * C2S: 客户端在可视化编辑面板中提交身体数值修改或执行快捷预设操作。
 * 服务端会严格校验权限与数值合法范围。
 */
public record BodyStatsEditPayload(
        int targetEntityId,
        ActionType actionType,
        List<PropertyChange> changes
) implements CustomPacketPayload {

    public enum ActionType {
        APPLY_CHANGES,
        CURE_ALL_DISEASES,
        CLEAR_BDSM,
        RELIEF_ALL,
        RESET_PHYSIOLOGY
    }

    public record PropertyChange(int propertyIndex, Object value) {}

    public static final Type<BodyStatsEditPayload> ID =
            new Type<>(Identifier.fromNamespaceAndPath(MODID, "body_stats_edit"));

    public static final StreamCodec<RegistryFriendlyByteBuf, BodyStatsEditPayload> CODEC =
            StreamCodec.ofMember(BodyStatsEditPayload::write, BodyStatsEditPayload::read);

    @SuppressWarnings("unchecked")
    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(targetEntityId);
        buf.writeEnum(actionType);
        if (actionType == ActionType.APPLY_CHANGES) {
            List<JRProperty<?>> properties = JRRegistry.INSTANCE.getPROPERTIES();
            buf.writeVarInt(changes.size());
            for (PropertyChange change : changes) {
                buf.writeVarInt(change.propertyIndex());
                JRProperty<Object> prop = (JRProperty<Object>) properties.get(change.propertyIndex());
                prop.writeToBuf(buf, change.value());
            }
        }
    }

    private static BodyStatsEditPayload read(RegistryFriendlyByteBuf buf) {
        int entityId = buf.readVarInt();
        ActionType action = buf.readEnum(ActionType.class);
        List<PropertyChange> changes = new ArrayList<>();
        if (action == ActionType.APPLY_CHANGES) {
            List<JRProperty<?>> properties = JRRegistry.INSTANCE.getPROPERTIES();
            int count = Math.min(buf.readVarInt(), properties.size() + 16);
            for (int i = 0; i < count; i++) {
                int idx = buf.readVarInt();
                if (idx < 0 || idx >= properties.size()) {
                    throw new IllegalArgumentException("Invalid JRProperty index: " + idx);
                }
                Object val = properties.get(idx).readFromBuf(buf);
                changes.add(new PropertyChange(idx, val));
            }
        }
        return new BodyStatsEditPayload(entityId, action, changes);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }
}
