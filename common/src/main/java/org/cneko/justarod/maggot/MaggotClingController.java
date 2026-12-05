package org.cneko.justarod.maggot;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import org.cneko.justarod.packet.MaggotActionPayload;
import org.cneko.justarod.sound.JRSounds;

import java.util.List;

/**
 * 服务端处理蛆娘贴贴管理面板与快捷键（B 键管理 / X 键一键放下）指令。
 */
public final class MaggotClingController {
    private MaggotClingController() {
    }

    public static void init() {
        ServerPlayNetworking.registerGlobalReceiver(MaggotActionPayload.ID, (payload, ctx) ->
                ctx.server().execute(() -> handle(ctx.player(), payload)));
    }

    private static void handle(ServerPlayer player, MaggotActionPayload payload) {
        if (player == null || !player.isAlive() || player.isSpectator()) return;
        if (!(player.level() instanceof ServerLevel level)) return;

        switch (payload.action()) {
            case MaggotActionPayload.ACTION_DETACH_ALL -> detachAll(level, player);
            case MaggotActionPayload.ACTION_DETACH_ONE -> {
                MaggotEntity m = findOwnedMaggot(level, player, payload.entityId());
                if (m != null && m.isClinging() && m.getClingHostId() == player.getId()) {
                    m.detachFromHost(true);
                    level.playSound(null, player.blockPosition(), JRSounds.MAGGOT_PURE_CHIME, SoundSource.PLAYERS, 0.55f, 1.15f);
                    player.sendOverlayMessage(Component.translatable("justarod.maggot.cling.detached_one", m.getDisplayName())
                            .withStyle(ChatFormatting.LIGHT_PURPLE));
                }
            }
            case MaggotActionPayload.ACTION_ATTACH_SLOT -> {
                int targetSlot = payload.param();
                if (!isValidPlayerSlot(targetSlot)) return;
                MaggotEntity m = findOwnedMaggot(level, player, payload.entityId());
                if (m == null || m.isBeingCooked()) return;
                attachOrSwapSlot(level, player, m, targetSlot);
            }
            case MaggotActionPayload.ACTION_OPEN_BAG -> {
                MaggotEntity m = findOwnedMaggot(level, player, payload.entityId());
                if (m != null) {
                    m.openBackpack(player);
                }
            }
            case MaggotActionPayload.ACTION_TOGGLE_SIT -> {
                MaggotEntity m = findOwnedMaggot(level, player, payload.entityId());
                if (m == null || m.isBeingCooked()) return;
                if (m.isClinging() && m.getClingHostId() == player.getId()) {
                    m.detachFromHost(true);
                    m.setOrderedToSit(true);
                    m.setPoseState(MaggotPoseState.SIT);
                } else if (!m.isClinging()) {
                    boolean nextSit = !m.isOrderedToSit();
                    m.setOrderedToSit(nextSit);
                    m.setPoseState(nextSit ? MaggotPoseState.SIT : MaggotPoseState.HAPPY);
                }
            }
            default -> {
            }
        }
    }

    private static void detachAll(ServerLevel level, ServerPlayer player) {
        List<MaggotEntity> clinging = level.getEntitiesOfClass(MaggotEntity.class, player.getBoundingBox().inflate(4.0),
                m -> m.isAlive() && m.isClinging() && m.getClingHostId() == player.getId());
        if (clinging.isEmpty()) return;
        for (MaggotEntity m : clinging) {
            m.detachFromHost(true);
        }
        level.playSound(null, player.blockPosition(), JRSounds.MAGGOT_PURE_CHIME, SoundSource.PLAYERS, 0.6f, 1.1f);
        player.sendOverlayMessage(Component.translatable("justarod.maggot.cling.detached_all", clinging.size())
                .withStyle(ChatFormatting.LIGHT_PURPLE));
    }

    private static void attachOrSwapSlot(ServerLevel level, ServerPlayer player, MaggotEntity target, int targetSlot) {
        int previousSlot = (target.isClinging() && target.getClingHostId() == player.getId())
                ? normalizeSlot(target.getClingSlot())
                : MaggotEntity.CLING_NONE;
        if (previousSlot == targetSlot) return;

        // 若目标槽位已有其他蛆娘：原槽位有效则互换，否则帮原占坑蛆娘挪到空位或轻放
        MaggotEntity occupant = findOccupant(level, player, targetSlot, target);
        if (occupant != null) {
            if (isValidPlayerSlot(previousSlot)) {
                occupant.attachToHost(player, previousSlot);
            } else {
                int free = MaggotEntity.findFirstFreeClingSlot(level, player);
                if (isValidPlayerSlot(free) && free != targetSlot) {
                    occupant.attachToHost(player, free);
                } else {
                    occupant.detachFromHost(true);
                }
            }
        }

        if (target.isClinging() && target.getClingHostId() != player.getId()) {
            target.detachFromHost(false);
        }
        target.attachToHost(player, targetSlot);
        player.sendOverlayMessage(Component.translatable(
                "justarod.maggot.cling.attached",
                target.getDisplayName(),
                slotLabel(targetSlot)
        ).withStyle(ChatFormatting.LIGHT_PURPLE));
    }

    private static MaggotEntity findOccupant(ServerLevel level, ServerPlayer player, int slot, MaggotEntity exclude) {
        List<MaggotEntity> clinging = level.getEntitiesOfClass(MaggotEntity.class, player.getBoundingBox().inflate(4.0),
                m -> m != exclude && m.isAlive() && m.isClinging() && m.getClingHostId() == player.getId());
        for (MaggotEntity m : clinging) {
            if (normalizeSlot(m.getClingSlot()) == slot) {
                return m;
            }
        }
        return null;
    }

    private static MaggotEntity findOwnedMaggot(ServerLevel level, ServerPlayer player, int entityId) {
        if (entityId < 0) return null;
        Entity e = level.getEntity(entityId);
        if (!(e instanceof MaggotEntity m) || !m.isAlive()) return null;
        if (!m.isTame() || !m.isOwnedBy(player)) return null;
        boolean clingingOnOwner = m.isClinging() && m.getClingHostId() == player.getId();
        if (!clingingOnOwner && m.distanceToSqr(player) > 100.0) return null;
        return m;
    }

    private static boolean isValidPlayerSlot(int slot) {
        return slot == MaggotEntity.CLING_HEAD
                || slot == MaggotEntity.CLING_BACK
                || slot == MaggotEntity.CLING_LEFT_THIGH
                || slot == MaggotEntity.CLING_RIGHT_THIGH;
    }

    public static int normalizeSlot(int slot) {
        return slot == MaggotEntity.CLING_LAP ? MaggotEntity.CLING_LEFT_THIGH : slot;
    }

    public static Component slotLabel(int slot) {
        return switch (normalizeSlot(slot)) {
            case MaggotEntity.CLING_HEAD -> Component.translatable("justarod.maggot.slot.head");
            case MaggotEntity.CLING_BACK -> Component.translatable("justarod.maggot.slot.back");
            case MaggotEntity.CLING_LEFT_THIGH -> Component.translatable("justarod.maggot.slot.left_thigh");
            case MaggotEntity.CLING_RIGHT_THIGH -> Component.translatable("justarod.maggot.slot.right_thigh");
            default -> Component.translatable("justarod.maggot.slot.none");
        };
    }
}
