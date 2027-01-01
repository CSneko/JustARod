package org.cneko.justarod.client.roach;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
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
        int w = g.guiWidth();
        int h = g.guiHeight();

        // 绯缎膝枕温柔暖粉呼吸光晕暗角（完全不遮挡正中央姐姐的脸）
        float lapFade = CockroachClientState.lapPillowFade(partialTick);
        if (lapFade > 0.01f) {
            float pulse = 0.85f + 0.15f * Mth.sin((mc.player.tickCount + partialTick) * 0.08f);
            int layers = 6;
            for (int i = 0; i < layers; i++) {
                float k = 1.0f - (i / (float) layers);
                int a = Mth.clamp((int) (lapFade * pulse * (10 + 38 * k * k) * 0.45f), 0, 48);
                int warm = (a << 24) | 0xFFD0DC;
                int t = Math.max(4, (int) (Math.min(w, h) * 0.025f));
                int off = i * t;
                g.fill(off, off, w - off, off + t, warm);
                g.fill(off, h - off - t, w - off, h - off, warm);
                g.fill(off, off + t, off + t, h - off - t, warm);
                g.fill(w - off - t, off + t, w - off, h - off - t, warm);
            }
        }

        // 曲奇反向膝枕暖蜜金呼吸光晕暗角
        float cookieLapFade = CockroachClientState.cookieLapFade(partialTick);
        if (cookieLapFade > 0.01f) {
            float pulse = 0.85f + 0.15f * Mth.sin((mc.player.tickCount + partialTick) * 0.08f);
            int layers = 6;
            for (int i = 0; i < layers; i++) {
                float k = 1.0f - (i / (float) layers);
                int a = Mth.clamp((int) (cookieLapFade * pulse * (10 + 36 * k * k) * 0.42f), 0, 44);
                int honey = (a << 24) | 0xFFE4B5;
                int t = Math.max(4, (int) (Math.min(w, h) * 0.025f));
                int off = i * t;
                g.fill(off, off, w - off, off + t, honey);
                g.fill(off, h - off - t, w - off, h - off, honey);
                g.fill(off, off + t, off + t, h - off - t, honey);
                g.fill(w - off - t, off + t, w - off, h - off - t, honey);
            }
        }

        // 病娇暗酒红双搏心跳（lub-dub）暗角
        float yandere = CockroachClientState.yandereIntensity(partialTick);
        float yPulse = CockroachClientState.yanderePulse(partialTick);
        float yPower = Math.max(yandere, yPulse * 0.95f);
        if (yPower > 0.02f) {
            float timeSec = (mc.player.tickCount + partialTick) / 20.0f;
            float freq = CockroachClientState.isYandereLockActive() ? 1.45f : 0.95f;
            float cycle = (timeSec * freq) % 1.0f;
            float beat1 = Math.max(0f, 1.0f - Math.abs(cycle - 0.12f) / 0.09f);
            float beat2 = Math.max(0f, 1.0f - Math.abs(cycle - 0.28f) / 0.08f) * 0.72f;
            float beat = Math.max(beat1, beat2);
            int maxA = Mth.clamp((int) ((24 + 54 * yPower + 38 * beat * yPower + 40 * yPulse)), 0, 128);
            int rgb = 0x9E123C;
            int steps = 6;
            int band = Math.max(10, Math.min(w, h) / 26);
            for (int i = 0; i < steps; i++) {
                float k = 1.0f - (i / (float) steps);
                int a = Mth.clamp(Math.round(maxA * k * k * 0.72f), 0, 128);
                if (a <= 1) continue;
                int col = (a << 24) | rgb;
                int off = i * band;
                g.fill(off, off, w - off, off + band, col);
                g.fill(off, h - off - band, w - off, h - off, col);
                g.fill(off, off + band, off + band, h - off - band, col);
                g.fill(w - off - band, off + band, w - off, h - off - band, col);
            }
        }

        // 温柔哄好瞬间：暗红心跳融化成暖粉甜光
        float melt = CockroachClientState.yandereMelt(partialTick);
        if (melt > 0.01f) {
            int ma = Mth.clamp((int) (melt * 82.0f), 0, 90);
            int pink = (ma << 24) | 0xFFA8C8;
            int edge = Math.max(8, Math.min(w, h) / 14);
            g.fill(0, 0, w, edge, pink);
            g.fill(0, h - edge, w, h, pink);
            g.fill(0, edge, edge, h - edge, pink);
            g.fill(w - edge, edge, w, h - edge, pink);
        }

        // 双翼锁怀第一人称黑金暗酒红双翼包夹视框（对标蛔虫娘尾环缠绕的视觉张力！）
        float lockW = CockroachClientState.yandereLockWeight(partialTick);
        if (lockW > 0.02f) {
            renderYandereWingCageOverlay(g, mc.font, w, h, (mc.player.tickCount + partialTick) / 20.0f, lockW, yPulse, melt);
        }

        float intensity = CockroachClientState.jumpscareIntensity(partialTick);
        if (intensity <= 0.01f) {
            return;
        }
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

    /** 双翼锁怀第一人称演出：左右对称黑金暗酒红羽翼随心跳收紧包夹 + 极简安抚/挣扎双进度条。 */
    private static void renderYandereWingCageOverlay(GuiGraphicsExtractor g, Font font, int w, int h,
                                                     float time, float ramp, float pulse, float melt) {
        float cycle = (time * 1.45f) % 1.0f;
        float beat = Math.max(0f, 1.0f - Math.abs(cycle - 0.12f) / 0.09f);
        float squeeze = (1.0f + beat * 0.08f + pulse * 0.28f) * (1.0f + (1.0f - ramp) * 0.0f);
        float spreadOut = melt > 0.05f ? (1.0f - melt * 0.45f) : 1.0f;
        float reach = w * 0.26f * squeeze * spreadOut * ramp;

        int wingBaseRgb = melt > 0.15f ? 0xD86A92 : 0x3E091A;
        int wingRimRgb = melt > 0.15f ? 0xFFE0EC : 0xD9962B;
        int featherRgb = melt > 0.15f ? 0xFFAEC8 : 0x7A1634;
        int baseAlpha = Mth.clamp((int) ((158 + pulse * 48) * ramp), 0, 212);
        int rimAlpha = Mth.clamp((int) ((142 + pulse * 60) * ramp), 0, 220);

        // 上下压暗渐变强化窒息包裹感
        int edgeCol = (Mth.clamp((int) ((88 + pulse * 58) * ramp), 0, 155) << 24) | (melt > 0.15f ? 0xD86A92 : 0x5E0824);
        g.fillGradient(0, 0, w, h / 4, edgeCol, 0x00000000);
        g.fillGradient(0, h - h / 3, w, h, 0x00000000, edgeCol);

        // 左右对称 4 层扇形弧翅羽片
        int feathers = 16;
        for (int side = -1; side <= 1; side += 2) {
            for (int f = 0; f < 4; f++) {
                float fFrac = f / 3.0f;
                float fReach = reach * (1.16f - fFrac * 0.24f);
                float yBase = h * (0.20f + fFrac * 0.19f);
                for (int i = 0; i < feathers; i++) {
                    float t = i / (float) (feathers - 1);
                    float flutter = Mth.sin(time * (5.2f + pulse * 6.0f) + i * 0.48f + f * 1.1f) * (4.0f + pulse * 5.0f);
                    float spanX = t * fReach;
                    float x = side < 0 ? (spanX - 8f) : (w - spanX + 8f);
                    float y = yBase + Mth.sin(t * Mth.PI * 0.85f) * (h * (0.14f - fFrac * 0.02f)) + t * (h * 0.07f) + flutter;
                    int halfW = Math.max(5, (int) ((18 - t * 9) * ramp));
                    int halfH = Math.max(4, (int) ((12 - t * 5) * ramp));
                    int ix = Math.round(x);
                    int iy = Math.round(y);
                    int colFill = (baseAlpha << 24) | ((i % 2 == 0) ? wingBaseRgb : featherRgb);
                    int colRim = (rimAlpha << 24) | wingRimRgb;
                    g.fill(ix - halfW - 1, iy - halfH - 1, ix + halfW + 1, iy + halfH + 1, colRim);
                    g.fill(ix - halfW, iy - halfH, ix + halfW, iy + halfH, colFill);
                }
            }
        }

        if (!CockroachClientState.isYandereLockActive()) {
            return;
        }
        int keyAlpha = Mth.clamp((int) (235 * ramp), 0, 255);
        if (keyAlpha <= 12) {
            return;
        }
        int cy = h - 68;
        g.centeredText(font, Component.literal("按 [空格] / 摸头 温柔哄好   |   [Shift] 挣扎"),
                w / 2, cy - 10, (keyAlpha << 24) | 0xFFE4EE);

        // 左粉：温柔安抚进度（0..2）；右红：挣扎进度（0..4）
        int halfBar = 58;
        int gap = 8;
        int bgCol = (Mth.clamp((int) (145 * ramp), 0, 200) << 24) | 0x1A060E;
        float calmProg = Mth.clamp(CockroachClientState.yandereLockCalms() / 2.0f, 0f, 1f);
        float strProg = Mth.clamp(CockroachClientState.yandereLockStruggles() / 4.0f, 0f, 1f);

        int lx0 = w / 2 - gap / 2 - halfBar;
        g.fill(lx0, cy + 3, lx0 + halfBar, cy + 7, bgCol);
        g.fill(lx0, cy + 3, lx0 + Math.round(halfBar * calmProg), cy + 7, (keyAlpha << 24) | 0xFF9AC2);

        int rx0 = w / 2 + gap / 2;
        g.fill(rx0, cy + 3, rx0 + halfBar, cy + 7, bgCol);
        g.fill(rx0, cy + 3, rx0 + Math.round(halfBar * strProg), cy + 7, (keyAlpha << 24) | 0xE62E5C);
    }
}
