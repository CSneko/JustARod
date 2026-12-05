package org.cneko.justarod.client.maggot;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.cneko.justarod.client.JRKeyBindings;
import org.cneko.justarod.maggot.MaggotClingController;
import org.cneko.justarod.maggot.MaggotEntity;
import org.cneko.justarod.packet.MaggotActionPayload;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * 蛆娘贴贴与背包管理界面：
 * <ul>
 *   <li>潜行空手右键已驯服蛆娘，或在有蛆娘贴在身上时按 B 键打开；</li>
 *   <li>直接选择 4 个贴贴槽位（头顶 / 后背 / 左大腿 / 右大腿），支持一键换位、开 18 格小背包、单只放下或全部放下。</li>
 * </ul>
 */
public final class MaggotClingScreen extends Screen {
    private static final int[] SLOTS = {
            MaggotEntity.CLING_HEAD,
            MaggotEntity.CLING_BACK,
            MaggotEntity.CLING_LEFT_THIGH,
            MaggotEntity.CLING_RIGHT_THIGH
    };

    private final int focusEntityId;
    private int left, top, panelWidth, panelHeight;
    private int refreshTicks = 0;

    public MaggotClingScreen(int focusEntityId) {
        super(Component.translatable("justarod.maggot.cling_menu.title"));
        this.focusEntityId = focusEntityId;
    }

    private static void send(int action, int entityId, int param) {
        if (ClientPlayNetworking.canSend(MaggotActionPayload.ID)) {
            ClientPlayNetworking.send(new MaggotActionPayload(action, entityId, param));
        }
    }

    @Nullable
    private MaggotEntity findFocusGroundMaggot() {
        if (minecraft == null || minecraft.level == null || minecraft.player == null || focusEntityId < 0) return null;
        Entity e = minecraft.level.getEntity(focusEntityId);
        if (!(e instanceof MaggotEntity m) || !m.isAlive()) return null;
        if (m.isClinging() && m.getClingHostId() == minecraft.player.getId()) return null;
        return m;
    }

    @Nullable
    private MaggotEntity findOccupant(int slot) {
        if (minecraft == null || minecraft.level == null || minecraft.player == null) return null;
        Player p = minecraft.player;
        List<MaggotEntity> list = minecraft.level.getEntitiesOfClass(MaggotEntity.class, p.getBoundingBox().inflate(4.5),
                m -> m.isAlive() && m.isClinging() && m.getClingHostId() == p.getId());
        for (MaggotEntity m : list) {
            if (MaggotClingController.normalizeSlot(m.getClingSlot()) == slot) {
                return m;
            }
        }
        return null;
    }

    private int countClinging() {
        int c = 0;
        for (int s : SLOTS) {
            if (findOccupant(s) != null) c++;
        }
        return c;
    }

    @Override
    protected void init() {
        MaggotEntity focus = findFocusGroundMaggot();
        boolean hasFocusCard = focus != null;

        panelWidth = Math.min(372, width - 16);
        panelHeight = hasFocusCard ? 236 : 176;
        left = (width - panelWidth) / 2;
        top = Math.max(8, (height - panelHeight) / 2);

        int y = top + 30;
        if (hasFocusCard) {
            int fid = focus.getId();
            int slotW = (panelWidth - 20 - 12) / 4;
            for (int i = 0; i < SLOTS.length; i++) {
                int slot = SLOTS[i];
                addRenderableWidget(Button.builder(shortSlotLabel(slot), b -> {
                    send(MaggotActionPayload.ACTION_ATTACH_SLOT, fid, slot);
                    refreshTicks = 2;
                }).bounds(left + 10 + i * (slotW + 4), y + 14, slotW, 18).build());
            }
            int halfW = (panelWidth - 24) / 2;
            addRenderableWidget(Button.builder(Component.translatable("justarod.maggot.cling_menu.open_bag"), b -> {
                send(MaggotActionPayload.ACTION_OPEN_BAG, fid, 0);
                onClose();
            }).bounds(left + 10, y + 36, halfW, 18).build());
            addRenderableWidget(Button.builder(Component.translatable(
                    focus.isOrderedToSit() ? "justarod.maggot.cling_menu.stand" : "justarod.maggot.cling_menu.sit"), b -> {
                send(MaggotActionPayload.ACTION_TOGGLE_SIT, fid, 0);
                refreshTicks = 2;
            }).bounds(left + 14 + halfW, y + 36, halfW, 18).build());
            y += 62;
        }

        // 4 个身体槽位行
        int rowH = 24;
        int btnYStart = y + 14;
        for (int i = 0; i < SLOTS.length; i++) {
            int slot = SLOTS[i];
            int rowY = btnYStart + i * rowH;
            MaggotEntity occ = findOccupant(slot);
            if (occ != null) {
                int oid = occ.getId();
                // 3 个快捷换位按钮 + 背包 + 放下
                int rightEdge = left + panelWidth - 10;
                int detachW = 36;
                int bagW = 38;
                int moveW = 24;
                addRenderableWidget(Button.builder(Component.translatable("justarod.maggot.cling_menu.detach"), b -> {
                    send(MaggotActionPayload.ACTION_DETACH_ONE, oid, 0);
                    refreshTicks = 2;
                }).bounds(rightEdge - detachW, rowY, detachW, 18).build());
                addRenderableWidget(Button.builder(Component.translatable("justarod.maggot.cling_menu.bag_short"), b -> {
                    send(MaggotActionPayload.ACTION_OPEN_BAG, oid, 0);
                    onClose();
                }).bounds(rightEdge - detachW - bagW - 3, rowY, bagW, 18).build());

                int moveRight = rightEdge - detachW - bagW - 8;
                int otherIdx = 0;
                for (int targetSlot : SLOTS) {
                    if (targetSlot == slot) continue;
                    int bx = moveRight - (3 - otherIdx) * (moveW + 2);
                    addRenderableWidget(Button.builder(tinySlotLabel(targetSlot), b -> {
                        send(MaggotActionPayload.ACTION_ATTACH_SLOT, oid, targetSlot);
                        refreshTicks = 2;
                    }).bounds(bx, rowY, moveW, 18).build());
                    otherIdx++;
                }
            }
        }

        // 底部按钮：全部放下 / 关闭
        int bottomY = top + panelHeight - 36;
        int bw = (panelWidth - 26) / 2;
        Button detachAllBtn = addRenderableWidget(Button.builder(Component.translatable("justarod.maggot.cling_menu.detach_all"), b -> {
            send(MaggotActionPayload.ACTION_DETACH_ALL, -1, 0);
            refreshTicks = 2;
        }).bounds(left + 10, bottomY, bw, 18).build());
        detachAllBtn.active = countClinging() > 0;

        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
                .bounds(left + 16 + bw, bottomY, bw, 18).build());
    }

    @Override
    public void tick() {
        super.tick();
        if (refreshTicks > 0) {
            refreshTicks--;
            if (refreshTicks == 0) {
                rebuildWidgets();
            }
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        g.fill(left, top, left + panelWidth, top + panelHeight, 0xEE28232E);
        g.fill(left, top, left + panelWidth, top + 3, 0xFFFF9EC0);
        g.centeredText(font, title, width / 2, top + 10, 0xFFFFC9E0);

        int y = top + 30;
        MaggotEntity focus = findFocusGroundMaggot();
        if (focus != null) {
            g.text(font, Component.translatable("justarod.maggot.cling_menu.focus", focus.getDisplayName()),
                    left + 10, y + 2, 0xFFFFD8E8);
            y += 62;
        }

        g.text(font, Component.translatable("justarod.maggot.cling_menu.body_slots"),
                left + 10, y + 2, 0xFFD9C6D2);

        int rowH = 24;
        int rowStart = y + 14;
        for (int i = 0; i < SLOTS.length; i++) {
            int slot = SLOTS[i];
            int rowY = rowStart + i * rowH;
            MaggotEntity occ = findOccupant(slot);
            Component line = occ != null
                    ? Component.translatable("justarod.maggot.cling_menu.slot_occupied",
                    MaggotClingController.slotLabel(slot), occ.getDisplayName())
                    : Component.translatable("justarod.maggot.cling_menu.slot_empty",
                    MaggotClingController.slotLabel(slot));
            int maxW = occ != null ? Math.max(80, panelWidth - 186) : panelWidth - 20;
            g.text(font, font.plainSubstrByWidth(line.getString(), maxW),
                    left + 10, rowY + 5, occ != null ? 0xFFFFFFFF : 0xFF9E96A4);
        }

        g.centeredText(font, Component.translatable("justarod.maggot.cling_menu.footer",
                        JRKeyBindings.SLIME_BAG_KEY.getTranslatedKeyMessage(),
                        JRKeyBindings.PET_CANCEL_KEY.getTranslatedKeyMessage()),
                width / 2, top + panelHeight - 13, 0xFFBFB5C4);

        super.extractRenderState(g, mouseX, mouseY, partialTick);
    }

    private static Component shortSlotLabel(int slot) {
        return switch (slot) {
            case MaggotEntity.CLING_HEAD -> Component.translatable("justarod.maggot.slot.head_short");
            case MaggotEntity.CLING_BACK -> Component.translatable("justarod.maggot.slot.back_short");
            case MaggotEntity.CLING_LEFT_THIGH -> Component.translatable("justarod.maggot.slot.left_thigh_short");
            case MaggotEntity.CLING_RIGHT_THIGH -> Component.translatable("justarod.maggot.slot.right_thigh_short");
            default -> Component.empty();
        };
    }

    private static Component tinySlotLabel(int slot) {
        return switch (slot) {
            case MaggotEntity.CLING_HEAD -> Component.translatable("justarod.maggot.slot.head_tiny");
            case MaggotEntity.CLING_BACK -> Component.translatable("justarod.maggot.slot.back_tiny");
            case MaggotEntity.CLING_LEFT_THIGH -> Component.translatable("justarod.maggot.slot.left_thigh_tiny");
            case MaggotEntity.CLING_RIGHT_THIGH -> Component.translatable("justarod.maggot.slot.right_thigh_tiny");
            default -> Component.empty();
        };
    }
}
