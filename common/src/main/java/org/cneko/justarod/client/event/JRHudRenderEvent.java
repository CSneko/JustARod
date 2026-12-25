package org.cneko.justarod.client.event;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import org.cneko.justarod.Justarod;

/**
 * 26.x HUD：原 HudRenderCallback / GameRenderer 后处理已在 26.1.2 移除，
 * 这里用 HudElementRegistry + GuiGraphicsExtractor 绘制全屏半透明脉冲粉色滤镜。
 */
public class JRHudRenderEvent {

    public static void init() {
        OrgasmClientEffect.init();

        HudElementRegistry.addLast(
                Identifier.fromNamespaceAndPath(Justarod.MODID, "orgasm_overlay"),
                (HudElement) (guiGraphics, deltaTracker) -> {
                    Player player = Minecraft.getInstance().player;
                    if (player == null) {
                        return;
                    }
                    float partialTick = deltaTracker.getGameTimeDeltaPartialTick(false);
                    float weight = OrgasmClientEffect.intensity(partialTick);
                    if (weight <= 0.004f) {
                        return;
                    }
                    renderOrgasmOverlay(guiGraphics, player, partialTick, weight);
                }
        );

        // 注入式末地烛：喷入流体后的全屏滤镜（水蓝 / 岩浆红 / 牛奶白）
        HudElementRegistry.addLast(
                Identifier.fromNamespaceAndPath(Justarod.MODID, "injection_overlay"),
                (HudElement) (guiGraphics, deltaTracker) -> {
                    int color = InjectionOverlay.currentColor();
                    if (color != 0) {
                        guiGraphics.fill(0, 0, guiGraphics.guiWidth(), guiGraphics.guiHeight(), color);
                    }
                }
        );
    }

    private static void renderOrgasmOverlay(GuiGraphicsExtractor g, Player player, float partialTick, float weight) {
        int width = g.guiWidth();
        int height = g.guiHeight();

        float time = OrgasmClientEffect.renderTime(player, partialTick);
        float amp = Mth.clamp(OrgasmClientEffect.ampScale(), 1.0f, 1.25f);
        float pulse = 0.5f + 0.5f * Mth.sin(time * 9.5f);
        float flutter = 0.5f + 0.5f * Mth.sin(time * 23.0f);

        // 第 1 层：全屏均匀半透明粉色滤镜（随心跳/高频微微脉动）
        int baseAlpha = Mth.clamp(Math.round((78f + 22f * pulse + 8f * flutter) * weight * amp), 0, 128);
        g.fill(0, 0, width, height, (baseAlpha << 24) | 0xFF8EC5);

        // 第 2 层：上下柔和同色系粉光晕影（同 RGB 零 alpha 渐变避免发白断层）
        int edgeAlpha = Mth.clamp(Math.round((42f + 26f * pulse) * weight), 0, 80);
        int bandH = Math.max(16, height / 5);
        int edgeColor = (edgeAlpha << 24) | 0xFF5FA8;
        int edgeClear = 0x00FF5FA8;
        g.fillGradient(0, 0, width, bandH, edgeColor, edgeClear);
        g.fillGradient(0, height - bandH, width, height, edgeClear, edgeColor);
    }
}
