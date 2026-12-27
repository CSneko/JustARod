package org.cneko.justarod.client.roach;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.cneko.justarod.Justarod;

/**
 * 绯缎开箱展翅跳脸 HUD：屏幕四周闪现暗酒红 + 琥珀金羽翼残影暗角，不遮挡中心视线。
 */
public final class CockroachHud {

    private CockroachHud() {
    }

    public static void init() {
        HudElementRegistry.attachElementAfter(
                VanillaHudElements.SUBTITLES,
                Identifier.fromNamespaceAndPath(Justarod.MODID, "cockroach_visual_hud"),
                (HudElement) (graphics, deltaTracker) -> render(graphics, deltaTracker.getGameTimeDeltaPartialTick(false))
        );
    }

    private static void render(GuiGraphicsExtractor g, float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) {
            return;
        }
        float intensity = CockroachClientState.jumpscareIntensity(partialTick);
        if (intensity <= 0.01f) {
            return;
        }

        int w = g.guiWidth();
        int h = g.guiHeight();
        int alpha = Mth.clamp((int) (intensity * 130.0f), 0, 145);
        int amberAlpha = Mth.clamp((int) (intensity * 95.0f), 0, 110);
        int edge = Math.max(12, (int) (Math.min(w, h) * 0.16f * (0.4f + 0.6f * intensity)));

        int crimsonEdge = (alpha << 24) | 0x4A0C1B;
        int goldSlash = (amberAlpha << 24) | 0xD9962B;

        // 四周暗酒红暗角边框
        g.fill(0, 0, w, edge / 2, crimsonEdge);
        g.fill(0, h - edge / 2, w, h, crimsonEdge);
        g.fill(0, 0, edge, h, crimsonEdge);
        g.fill(w - edge, 0, w, h, crimsonEdge);

        // 左右斜向琥珀金羽翼掠影
        int bands = 5;
        for (int i = 0; i < bands; i++) {
            float f = i / (float) bands;
            int barW = (int) (edge * (1.25f - f * 0.7f));
            int yTop = (int) (h * (0.12f + f * 0.14f));
            int bandH = Math.max(3, (int) (h * 0.045f));
            g.fill(0, yTop, barW, yTop + bandH, goldSlash);
            g.fill(w - barW, yTop, w, yTop + bandH, goldSlash);
        }
    }
}
