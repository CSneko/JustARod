package org.cneko.justarod.client.maggot;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import org.cneko.justarod.energy.JREnergyBridge;
import org.cneko.justarod.maggot.MaggotEnergyCellMenu;

/**
 * 生物凝胶蓄电舱自定义界面（176×166）：
 * <ul>
 *   <li>左侧：竖向发光生物电解凝胶蓄电槽（低电暖琥珀 → 中电粉白 → 满电荧光青）与刻度标尺；</li>
 *   <li>中部：动态生物电传输流指示 + 铜框充电座槽位（放入电动末地烛 / 科技带电物品自动快充）；</li>
 *   <li>右侧：实时数字电量（FE / 1.00M FE）、百分比、实时充电功率与槽内物品进度条；</li>
 *   <li>底部：标准 9×3 玩家背包 + 快捷栏。</li>
 * </ul>
 */
public final class MaggotEnergyCellScreen extends AbstractContainerScreen<MaggotEnergyCellMenu> {

    // 左侧竖向蓄电液柱区域（相对 leftPos / topPos）
    private static final int TANK_X = 20;
    private static final int TANK_Y = 20;
    private static final int TANK_W = 22;
    private static final int TANK_H = 52;

    private int animTick = 0;

    public MaggotEnergyCellScreen(MaggotEnergyCellMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.titleLabelX = 8;
        this.titleLabelY = 6;
        this.inventoryLabelX = 8;
        this.inventoryLabelY = 74;
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        animTick++;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        int x = this.leftPos;
        int y = this.topPos;
        int w = this.imageWidth;
        int h = this.imageHeight;

        // 1. 外层暗钢 × 铜金边框主面板
        graphics.fill(x, y, x + w, y + h, 0xFF1F222A);
        // 顶部铜边高光 & 底部暗边
        graphics.fill(x, y, x + w, y + 2, 0xFFC47044);
        graphics.fill(x, y + h - 2, x + w, y + h, 0xFF12141A);
        graphics.fill(x, y, x + 2, y + h, 0xFF8C4A2E);
        graphics.fill(x + w - 2, y, x + w, y + h, 0xFF12141A);
        // 内层细铜框
        graphics.fill(x + 2, y + 2, x + w - 2, y + 3, 0xFFE89A66);

        // 2. 上半机器仪表区底板
        graphics.fill(x + 6, y + 16, x + w - 6, y + 73, 0xFF151820);
        graphics.fill(x + 6, y + 16, x + w - 6, y + 17, 0xFF3A4050);

        // 3. 左侧竖向生物电解凝胶蓄电槽
        int tx = x + TANK_X;
        int ty = y + TANK_Y;
        graphics.fill(tx - 2, ty - 2, tx + TANK_W + 2, ty + TANK_H + 2, 0xFF8C4A2E);
        graphics.fill(tx - 1, ty - 1, tx + TANK_W + 1, ty + TANK_H + 1, 0xFF0C0E14);

        float ratio = Mth.clamp(menu.getFillRatio(), 0.0f, 1.0f);
        int fillH = Math.round(TANK_H * ratio);
        if (fillH > 0) {
            int topColor = computeGelColor(ratio, true);
            int botColor = computeGelColor(ratio, false);
            graphics.fillGradient(tx, ty + TANK_H - fillH, tx + TANK_W, ty + TANK_H, topColor, botColor);
            // 液面顶部微亮高光条
            graphics.fill(tx, ty + TANK_H - fillH, tx + TANK_W, ty + TANK_H - fillH + 1, 0xDDFFFFFF);
        }
        // 玻璃刻度线（25% / 50% / 75%）
        for (int i = 1; i <= 3; i++) {
            int ly = ty + (TANK_H * i) / 4;
            graphics.fill(tx, ly, tx + 5, ly + 1, 0x88FFFFFF);
            graphics.fill(tx + TANK_W - 4, ly, tx + TANK_W, ly + 1, 0x66FFFFFF);
        }

        // 4. 蓄电槽 → 充电座动态生物电传导条
        int arrowX = x + 48;
        int arrowY = y + 40;
        int arrowW = 40;
        graphics.fill(arrowX, arrowY, arrowX + arrowW, arrowY + 4, 0xFF262B36);
        boolean charging = menu.getChargeRate() > 0L;
        if (charging) {
            int pulsePos = (animTick * 2) % arrowW;
            int segEnd = Math.min(arrowW, pulsePos + 12);
            graphics.fill(arrowX, arrowY + 1, arrowX + arrowW, arrowY + 3, 0xFF34A4A8);
            graphics.fill(arrowX + pulsePos, arrowY, arrowX + segEnd, arrowY + 4, 0xFF74F2E8);
        } else if (menu.getEnergy() > 0L) {
            graphics.fill(arrowX, arrowY + 1, arrowX + arrowW, arrowY + 3, 0xFF6A4860);
        }

        // 5. 充电座铜框槽位 (96, 34)
        int sx = x + MaggotEnergyCellMenu.CHARGE_SLOT_X;
        int sy = y + MaggotEnergyCellMenu.CHARGE_SLOT_Y;
        graphics.fill(sx - 3, sy - 3, sx + 19, sy + 19, charging ? 0xFF6EF2E4 : 0xFFC47044);
        graphics.fill(sx - 2, sy - 2, sx + 18, sy + 18, 0xFF2B2F3A);
        drawRecessedSlot(graphics, sx, sy);

        // 6. 充电槽下方物品充电进度条
        int itemPct = menu.getItemChargePercent();
        int barX = x + 52;
        int barY = y + 58;
        int barW = 110;
        graphics.fill(barX, barY, barX + barW, barY + 6, 0xFF0E1016);
        if (itemPct >= 0) {
            int filled = (barW * Mth.clamp(itemPct, 0, 100)) / 100;
            int cTop = itemPct >= 100 ? 0xFF66FFDD : 0xFFFF9AD2;
            int cBot = itemPct >= 100 ? 0xFF36B8B8 : 0xFFBA5690;
            if (filled > 0) {
                graphics.fillGradient(barX, barY, barX + filled, barY + 6, cTop, cBot);
            }
        }

        // 7. 玩家背包 9×3 + 快捷栏 9×1 凹陷槽位
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                drawRecessedSlot(graphics, x + 8 + col * 18, y + 84 + row * 18);
            }
        }
        for (int col = 0; col < 9; col++) {
            drawRecessedSlot(graphics, x + 8 + col * 18, y + 142);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        graphics.text(this.font, this.title, this.titleLabelX, this.titleLabelY, 0xFFFFD8EC);
        graphics.text(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, 0xFFB8C0D0);

        // 顶部数字电量读数（位于充电槽上方/右侧）
        String energyStr = JREnergyBridge.formatEnergy(menu.getEnergy())
                + " / " + JREnergyBridge.formatEnergy(menu.getCapacity()) + " FE";
        graphics.text(this.font, Component.literal(energyStr), 50, 20, 0xFF74F2E8);

        // 右侧百分比 & 实时充电功率
        graphics.text(this.font, Component.literal(menu.getFillPercent() + "%"), 122, 34, 0xFFFFB2DC);
        long rate = menu.getChargeRate();
        if (rate > 0L) {
            graphics.text(this.font, Component.literal("+" + JREnergyBridge.formatEnergy(rate) + "/t"), 120, 44, 0xFF6EF5B0);
        } else {
            int itemPct = menu.getItemChargePercent();
            String stateText = itemPct >= 100
                    ? Component.translatable("gui.justarod.maggot_energy_cell.full").getString()
                    : (itemPct >= 0
                    ? itemPct + "%"
                    : Component.translatable("gui.justarod.maggot_energy_cell.slot_hint").getString());
            graphics.text(this.font, Component.literal(stateText), 120, 44, itemPct >= 100 ? 0xFF66FFDD : 0xFF8E96A8);
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);

        // 鼠标悬停在左侧生物凝胶电量柱上时，弹出精确 FE 提示
        int tx = this.leftPos + TANK_X;
        int ty = this.topPos + TANK_Y;
        if (mouseX >= tx - 2 && mouseX <= tx + TANK_W + 2 && mouseY >= ty - 2 && mouseY <= ty + TANK_H + 2) {
            Component tip = Component.literal("⚡ " + menu.getEnergy() + " / " + menu.getCapacity()
                    + " FE (" + menu.getFillPercent() + "%)");
            graphics.setTooltipForNextFrame(this.font, tip, mouseX, mouseY);
        }
    }

    private static void drawRecessedSlot(GuiGraphicsExtractor graphics, int x, int y) {
        graphics.fill(x - 1, y - 1, x + 17, y + 17, 0xFF10131A);
        graphics.fill(x, y, x + 16, y + 16, 0xFF282D38);
        graphics.fill(x, y + 15, x + 16, y + 16, 0xFF3A4150);
        graphics.fill(x + 15, y, x + 16, y + 16, 0xFF3A4150);
    }

    private static int computeGelColor(float ratio, boolean bright) {
        int r;
        int g;
        int b;
        if (ratio < 0.5f) {
            float k = ratio * 2.0f;
            r = 255;
            g = Math.round(Mth.lerp(k, 185, 148));
            b = Math.round(Mth.lerp(k, 90, 206));
        } else {
            float k = (ratio - 0.5f) * 2.0f;
            r = Math.round(Mth.lerp(k, 255, 96));
            g = Math.round(Mth.lerp(k, 148, 246));
            b = Math.round(Mth.lerp(k, 206, 232));
        }
        if (!bright) {
            r = (r * 3) / 4;
            g = (g * 3) / 4;
            b = (b * 3) / 4;
        }
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }
}
