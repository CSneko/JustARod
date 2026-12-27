package org.cneko.justarod.property;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.cneko.justarod.JRUtilKt;
import org.cneko.justarod.entity.BDSMable;
import org.cneko.justarod.entity.Powerable;
import org.cneko.justarod.entity.Pregnant;
import org.cneko.justarod.packet.BodyStatsEditPayload;
import org.cneko.justarod.packet.BodyStatsOpenPayload;
import org.cneko.justarod.packet.BodyStatsRequestPayload;
import org.cneko.justarod.packet.JRSyncPayload;
import org.cneko.toneko.common.mod.util.PermissionUtil;

import java.util.ArrayList;
import java.util.List;

/**
 * 身体数值可视化面板的服务端控制器：
 * 统一负责权限校验、数值快照下发、属性批量编辑与快捷预设执行。
 */
public final class BodyStatsController {
    private BodyStatsController() {}

    /**
     * 校验玩家是否有权编辑身体数值（OP 2 级及以上，或拥有 command.justarod 权限节点）。
     */
    public static boolean canEdit(ServerPlayer player) {
        if (player == null) return false;
        var source = player.createCommandSourceStack();
        return JRUtilKt.hasPermissionLevel(source, 2) || PermissionUtil.has(source, "command.justarod");
    }

    /**
     * 采集目标实体的完整身体数值列表（与 JRRegistry.PROPERTIES 顺序一致）。
     */
    @SuppressWarnings("unchecked")
    public static List<Object> collectValues(Pregnant target) {
        List<JRProperty<?>> properties = JRRegistry.INSTANCE.getPROPERTIES();
        List<Object> values = new ArrayList<>(properties.size());
        for (JRProperty<?> prop : properties) {
            Object val = ((JRProperty<Object>) prop).getGetter().invoke(target);
            values.add(val);
        }
        return values;
    }

    /**
     * 向客户端发送目标实体的完整身体数值快照。
     */
    public static boolean sendSnapshot(ServerPlayer viewer, Entity target, boolean openIfClosed) {
        if (!(target instanceof Pregnant pregnant)) {
            if (openIfClosed) {
                viewer.sendSystemMessage(Component.literal("§c目标实体不支持身体数值系统。"));
            }
            return false;
        }
        boolean editable = canEdit(viewer);
        if (target != viewer && !editable) {
            if (openIfClosed) {
                viewer.sendSystemMessage(Component.literal("§c你没有权限查看或修改其他实体的身体数值。"));
            }
            return false;
        }

        List<Object> values = collectValues(pregnant);
        String targetName = target.getDisplayName().getString();
        boolean supportsBdsm = target instanceof BDSMable;
        boolean supportsPower = target instanceof Powerable;

        ServerPlayNetworking.send(viewer, new BodyStatsOpenPayload(
                target.getId(),
                targetName,
                editable,
                supportsBdsm,
                supportsPower,
                openIfClosed,
                values
        ));
        return true;
    }

    private static Entity resolveTarget(ServerPlayer requester, int targetEntityId) {
        if (targetEntityId <= 0 || targetEntityId == requester.getId()) {
            return requester;
        }
        if (requester.level() instanceof ServerLevel level) {
            Entity entity = level.getEntity(targetEntityId);
            if (entity != null) {
                return entity;
            }
        }
        MinecraftServer server = requester.level().getServer();
        if (server != null) {
            for (ServerLevel lvl : server.getAllLevels()) {
                Entity entity = lvl.getEntity(targetEntityId);
                if (entity != null) {
                    return entity;
                }
            }
        }
        return null;
    }

    public static void registerServerReceivers() {
        ServerPlayNetworking.registerGlobalReceiver(BodyStatsRequestPayload.ID, (payload, context) -> {
            ServerPlayer player = context.player();
            MinecraftServer server = player.level().getServer();
            if (server == null) return;
            server.execute(() -> {
                Entity target = resolveTarget(player, payload.targetEntityId());
                if (target == null) {
                    if (payload.openIfClosed()) {
                        player.sendSystemMessage(Component.literal("§c未找到目标实体。"));
                    }
                    return;
                }
                sendSnapshot(player, target, payload.openIfClosed());
            });
        });

        ServerPlayNetworking.registerGlobalReceiver(BodyStatsEditPayload.ID, (payload, context) -> {
            ServerPlayer player = context.player();
            MinecraftServer server = player.level().getServer();
            if (server == null) return;
            server.execute(() -> handleEdit(player, payload));
        });
    }

    @SuppressWarnings("unchecked")
    private static void handleEdit(ServerPlayer editor, BodyStatsEditPayload payload) {
        if (!canEdit(editor)) {
            editor.sendSystemMessage(Component.literal("§c你没有权限修改身体数值（需要管理员或 command.justarod 权限）。"));
            return;
        }
        Entity target = resolveTarget(editor, payload.targetEntityId());
        if (!(target instanceof Pregnant pregnant)) {
            editor.sendSystemMessage(Component.literal("§c目标实体不存在或不支持身体数值系统。"));
            return;
        }

        switch (payload.actionType()) {
            case APPLY_CHANGES -> {
                List<JRProperty<?>> properties = JRRegistry.INSTANCE.getPROPERTIES();
                int applied = 0;
                for (BodyStatsEditPayload.PropertyChange change : payload.changes()) {
                    int idx = change.propertyIndex();
                    if (idx < 0 || idx >= properties.size()) continue;
                    JRProperty<Object> prop = (JRProperty<Object>) properties.get(idx);
                    if (!prop.getEditable()) continue;
                    if (prop.getRequiresBdsm() && !(target instanceof BDSMable)) continue;
                    if (prop.getRequiresPower() && !(target instanceof Powerable)) continue;
                    Object clamped = prop.clampValue(change.value());
                    prop.getSetter().invoke(pregnant, clamped);
                    applied++;
                }
                if (applied > 0) {
                    editor.sendSystemMessage(Component.literal(
                            "§a已将 §f" + target.getDisplayName().getString() + " §a的 §e" + applied + " §a项身体数值应用保存。"));
                }
            }
            case CURE_ALL_DISEASES -> {
                cureAllDiseases(pregnant);
                editor.sendSystemMessage(Component.literal(
                        "§a已为 §f" + target.getDisplayName().getString() + " §a执行「一键痊愈」。"));
            }
            case CLEAR_BDSM -> {
                if (target instanceof BDSMable bdsm) {
                    clearBdsm(bdsm);
                    editor.sendSystemMessage(Component.literal(
                            "§a已解除 §f" + target.getDisplayName().getString() + " §a的全部束缚状态。"));
                }
            }
            case RELIEF_ALL -> {
                reliefAll(pregnant, target instanceof Powerable p ? p : null);
                editor.sendSystemMessage(Component.literal(
                        "§a已为 §f" + target.getDisplayName().getString() + " §a执行「一键排空与舒缓」。"));
            }
            case RESET_PHYSIOLOGY -> {
                resetAllPhysiology(pregnant, target instanceof BDSMable b ? b : null, target instanceof Powerable p ? p : null);
                editor.sendSystemMessage(Component.literal(
                        "§a已重置 §f" + target.getDisplayName().getString() + " §a的全部生理与异常状态。"));
            }
        }

        // 同步最新数据到编辑者面板（以及目标玩家自身 HUD）
        sendSnapshot(editor, target, false);
        if (target instanceof ServerPlayer targetPlayer) {
            ServerPlayNetworking.send(targetPlayer, new JRSyncPayload(collectValues(pregnant)));
        }
    }

    private static void cureAllDiseases(Pregnant p) {
        p.setAids(0);
        p.setHPV(0);
        p.setSyphilis(0);
        p.setUterineCold(0);
        p.setUrethritis(0);
        p.setProstatitis(0);
        p.setHemorrhoids(0);
        p.setParonychia(0);
        p.setNailRemoved(false);
        p.setNailRegrowTime(0);
        p.setCataract(0);
        p.setOvarianCancer(0);
        p.setBreastCancer(0);
        p.setCorpusLuteumRupture(0);
        p.setSevereCorpusLuteumRupture(false);
        p.setVaginalAtrophy(0);
        p.setAscaris(0);
        p.setMastitis(0);
        p.setUrinaryIncontinence(0);
        p.setPCOS(false);
        p.setEctopicPregnancy(false);
        p.setHydatidiformMole(false);
        p.setImperforateHymen(false);
    }

    private static void clearBdsm(BDSMable b) {
        b.setBallMouth(0);
        b.setElectricShock(0);
        b.setBundled(0);
        b.setEyePatch(0);
        b.setEarplug(0);
        b.setHandcuffed(0);
        b.setShackled(0);
        b.setNoMatingPlz(0);
    }

    private static void reliefAll(Pregnant p, Powerable powerable) {
        p.setExcretion(0);
        p.setUrination(0);
        p.setFatigue(0);
        if (powerable != null && powerable.getPower() < 100.0) {
            powerable.setPower(100.0);
        }
    }

    private static void resetAllPhysiology(Pregnant p, BDSMable bdsm, Powerable powerable) {
        cureAllDiseases(p);
        if (bdsm != null) {
            clearBdsm(bdsm);
        }
        reliefAll(p, powerable);
        p.setPregnant(0);
        p.setBabyCount(0);
        p.setChildrenType(null);
        p.setOvarianClock(0);
        p.setUterineThickness(0f);
        p.setMenstruationComfort(0);
        p.setBrithControlling(0);
        p.setSterilization(false);
        p.setAmputated(false);
        p.setOrchiectomy(false);
        p.setExoE2(0f);
        p.setExoP(0f);
        p.setExoT(0f);
        p.setExoBlocker(0f);
        p.setHrtMtfProgress(0);
        p.setHrtFtmProgress(0);
        p.setMilk(0f);
        p.setLactationStimulation(0);
        p.setUndergoingProtogyny(false);
        p.setProtogynyProgress(0);
    }
}
