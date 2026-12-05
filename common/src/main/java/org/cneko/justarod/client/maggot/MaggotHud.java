package org.cneko.justarod.client.maggot;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import org.cneko.justarod.Justarod;
import org.cneko.justarod.client.JRKeyBindings;
import org.cneko.justarod.maggot.MaggotEntity;
import org.cneko.justarod.packet.MaggotVisualEventPayload;
import org.joml.Matrix4f;
import org.joml.Vector4f;

import java.util.List;

/**
 * 蛆娘第一人称感官入侵 HUD 引擎：
 * <ol>
 *   <li>创口寄居清创 · 活体血条：粉白半透明分节小蛆虫在红心条上拱爬、啃食发暗坏死组织并溅出暗红/粉白微粒；</li>
 *   <li>无头替身 · 复眼/腐胺视觉接管：四角半透明粉白肉膜纤毛滤镜 + 嗅觉新鲜度读数 + 侵入式少女低语；</li>
 *   <li>强制反刍投喂 · 温热黏稠糊屏与慢滑液滴；</li>
 *   <li>越界试吃死皮 · 暗红针刺微闪；</li>
 *   <li>满身 3~4 只贴贴 · 视口角落探出软糯扭动的粉白尾尖。</li>
 * </ol>
 */
public final class MaggotHud {

    private static final int ART_CREAM = 0xFFF7ECEF;
    private static final int ART_PINK = 0xFFFF9EC0;
    private static final int WILD_ASH = 0xFFD9D3C7;
    private static final int WILD_OLIVE = 0xFF8C9468;
    private static final int WOUND_CRIMSON = 0xFFA81C32;
    private static final int ROT_GREEN = 0xFF6B9446;

    private MaggotHud() {
    }

    public static void init() {
        HudElementRegistry.attachElementAfter(
                VanillaHudElements.SUBTITLES,
                Identifier.fromNamespaceAndPath(Justarod.MODID, "maggot_visual_hud"),
                (HudElement) (graphics, deltaTracker) -> render(graphics)
        );
    }

    private static void render(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || mc.options.hideGui) return;

        int w = g.guiWidth();
        int h = g.guiHeight();
        float time = (player.tickCount + mc.getDeltaTracker().getGameTimeDeltaPartialTick(false)) / 20.0f;

        if (MaggotClientState.hasHeadlessVision()) {
            renderHeadlessCompoundVision(g, mc.font, w, h, time);
        }

        if (MaggotClientState.hasClingCornerVisual()) {
            renderClingCornerTails(g, w, h, time);
        }

        if (MaggotClientState.hasWoundVisual()) {
            renderWoundDebridementOverlay(g, mc.font, player, w, h, time);
        }

        float reg = MaggotClientState.regurgitateIntensity();
        if (reg > 0.01f) {
            renderRegurgitateFilm(g, w, h, time, reg);
        }

        float bite = MaggotClientState.tasteBiteIntensity();
        if (bite > 0.01f) {
            renderTasteBiteFlash(g, w, h, bite);
        }

        int localCling = MaggotClientState.countLocalClinging(player);
        if (localCling > 0 && mc.screen == null) {
            renderClingControlsHint(g, mc.font, w, h, localCling);
        }
    }

    /** 身上贴着蛆娘时右下角极简操作提示（读取玩家实际键位，避免忘记如何换位/开背包/放下） */
    private static void renderClingControlsHint(GuiGraphicsExtractor g, Font font, int w, int h, int count) {
        Component hint = Component.translatable(
                "justarod.maggot.hud.cling_hint",
                count,
                JRKeyBindings.SLIME_BAG_KEY.getTranslatedKeyMessage(),
                JRKeyBindings.PET_CANCEL_KEY.getTranslatedKeyMessage()
        );
        int textW = font.width(hint);
        int padX = 6;
        int boxW = textW + padX * 2;
        int boxH = 16;
        int x = w - boxW - 8;
        int y = h - boxH - 28;
        g.fill(x, y, x + boxW, y + boxH, 0xAA241E28);
        g.fill(x, y, x + 2, y + boxH, 0xFFFF9EC0);
        g.text(font, hint, x + padX, y + 4, 0xFFFFDCEB);
    }

    /** 创口寄居清创：湿润粉红/暗红边缘微晕 + 红心血条上的活体分节小蛆娘逐格啃食坏死红心 */
    private static void renderWoundDebridementOverlay(GuiGraphicsExtractor g, Font font, Player player,
                                                      int w, int h, float time) {
        float weight = MaggotClientState.woundWeight();
        boolean wild = MaggotClientState.isWoundWild();
        boolean dirty = MaggotClientState.isWoundNonSterile();
        boolean biting = MaggotClientState.isWoundBiting();
        float biteP = MaggotClientState.woundBiteProgress();

        // 1. 屏幕边缘湿润酶液微晕（不刺眼，像伤口表面渗出一层半透明温热液体）
        float pulse = 0.65f + 0.35f * Mth.sin(time * 4.8f);
        int tint = dirty ? ROT_GREEN : (biting ? WOUND_CRIMSON : ART_PINK);
        int edgeA = Math.min(120, Math.round((26f + (biting ? 34f : 10f)) * weight * pulse));
        int edgeCol = (edgeA << 24) | (tint & 0x00FFFFFF);
        int clear = tint & 0x00FFFFFF;
        int band = h / 7;
        g.fillGradient(0, 0, w, band, edgeCol, clear);
        g.fillGradient(0, h - band, w, h, clear, edgeCol);

        // 2. 活体血条（仅生存/冒险模式）
        if (!player.isCreative() && !player.isSpectator()) {
            int barLeft = w / 2 - 91;
            int barY = h - 39;
            float hpFrac = Mth.clamp(player.getHealth() / Math.max(1.0f, player.getMaxHealth()), 0f, 1f);
            // 定位到当前刚受伤/正在愈合的那颗心附近
            float woundCenter = barLeft + Mth.clamp(hpFrac * 78f, 6f, 74f);

            // 血条下方轻微湿润暗红微光
            for (int i = 0; i < 10; i++) {
                float wave = Mth.sin(time * 5.6f + i * 0.8f);
                if (wave > 0.2f) {
                    int a = Math.round((wave - 0.2f) * 95f * weight);
                    int ix = barLeft + i * 8;
                    int col = (a << 24) | (((i % 2 == 0) ? ART_PINK : WOUND_CRIMSON) & 0x00FFFFFF);
                    g.fill(ix, barY + 7, ix + 7, barY + 9, col);
                }
            }

            // 画出 2 只半透明分节肥嘟嘟小蛆虫在血条伤口处拱爬、低头啃咬！
            drawHealthBarMaggot(g, woundCenter, barY + 4, time, 0, wild, biting, biteP, weight);
            drawHealthBarMaggot(g, Mth.clamp(woundCenter - 18f, barLeft + 4f, barLeft + 66f), barY + 3,
                    time + 1.4f, 1, wild, biting, biteP, weight * 0.85f);

            // 啃咬爆发瞬间：溅出极小暗红碎肉与粉白消化液微粒
            if (biting && biteP > 0.1f && biteP < 0.88f) {
                float burst = (biteP - 0.1f) / 0.78f;
                int pa = Math.round((1.0f - burst) * 215f * weight);
                if (pa > 12) {
                    for (int k = 0; k < 6; k++) {
                        float ang = k * (Mth.TWO_PI / 6f) + 0.35f;
                        int px = Math.round(woundCenter + Mth.cos(ang) * (3f + burst * 11f));
                        int py = Math.round(barY + 3 + Mth.sin(ang) * (2.5f + burst * 8f) - burst * 4f);
                        int rgb = (k % 2 == 0) ? WOUND_CRIMSON : (dirty ? ROT_GREEN : ART_CREAM);
                        g.fill(px - 1, py - 1, px + 1, py + 1, (pa << 24) | (rgb & 0x00FFFFFF));
                    }
                }
            }
        }

        // 3. 血条上方极轻的低语，不抢视线但直接戳进心里
        int textA = Math.round(210 * weight);
        if (textA > 18) {
            Component whisper = Component.literal(dirty
                    ? "§7……杂菌混进伤口里了，有点发烫呢"
                    : (biting ? "§d……别动哦，人家只啃掉坏死的那一层" : "§d……软软湿湿的，伤口正在合拢呢"));
            g.text(font, whisper, w / 2 - 91, h - 52, (textA << 24) | 0xFFEAF2);
        }
    }

    private static void drawHealthBarMaggot(GuiGraphicsExtractor g, float anchorX, float anchorY,
                                            float time, int idx, boolean wild, boolean biting,
                                            float biteP, float weight) {
        int segs = 7;
        float crawlX = Mth.sin(time * (idx == 0 ? 2.4f : 1.9f) + idx * 2.1f) * 8.5f;
        float lunge = biting ? Mth.sin(biteP * Mth.PI) * 3.8f : 0f;
        int alpha = Math.round(225 * weight);
        if (alpha <= 10) return;

        int mainRgb = (wild ? WILD_ASH : ART_CREAM) & 0x00FFFFFF;
        int stripeRgb = (wild ? WILD_OLIVE : ART_PINK) & 0x00FFFFFF;
        int coreRgb = (biting ? WOUND_CRIMSON : (wild ? ROT_GREEN : ART_PINK)) & 0x00FFFFFF;

        for (int i = segs - 1; i >= 0; i--) {
            float frac = i / (float) (segs - 1); // 0 = 口钩头部，1 = 肥嘟嘟尾尖
            // 真实的波浪式蠕动推进：体节前后周期压缩舒张
            float wave = Mth.sin(time * (biting ? 11.0f : 6.2f) - frac * 4.4f + idx);
            float sx = anchorX + crawlX + (idx == 0 ? 1 : -1) * (frac * 14.0f - lunge * (1f - frac));
            float sy = anchorY + wave * (biting ? 2.1f : 1.5f) - (i == 0 && biting ? 1.5f : 0f);
            int rx = (i == 0) ? 1 : (i >= 4 ? 2 : 2);
            int ry = (i == 0) ? 1 : (i == 4 || i == 5 ? 2 : 1);
            int ix = Math.round(sx);
            int iy = Math.round(sy);

            int outlineCol = ((alpha * 2 / 3) << 24) | 0x6B2C42;
            int bodyRgb = (i == 3 || i == 4) ? coreRgb : ((i % 2 == 0) ? mainRgb : stripeRgb);
            int fillCol = (alpha << 24) | bodyRgb;
            g.fill(ix - rx - 1, iy - ry, ix + rx + 1, iy + ry, outlineCol);
            g.fill(ix - rx, iy - ry, ix + rx, iy + ry, fillCol);

            // 最前端极小一对黑色口钩点！
            if (i == 0) {
                int hookCol = (alpha << 24) | 0x1E0A10;
                int dir = idx == 0 ? -1 : 1;
                g.fill(ix + dir * 2, iy - 1, ix + dir * 3, iy, hookCol);
                g.fill(ix + dir * 2, iy + 1, ix + dir * 3, iy + 2, hookCol);
            }
        }
    }

    /**
     * 真实 360° 昆虫复眼叠加 HUD：
     * <ul>
     *   <li>模式 1（默认·后视副眼）：左上/右上副眼微标签 + 300° 背后/侧翼运动捕捉六边形警戒脉冲 + 3D 视野内生物“生熟度”投影标注；</li>
     *   <li>模式 2（真·360° 全景）：顶部 360° 方位角引导条（后 ← 左 · 正前 · 右 → 后），方便玩家在全景中瞬间辨向。</li>
     * </ul>
     */
    private static void renderHeadlessCompoundVision(GuiGraphicsExtractor g, Font font, int w, int h, float time) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || mc.level == null) return;

        float weight = MaggotClientState.headlessWeight();
        if (weight <= 0.02f) return;

        if (MaggotClientState.isPanorama360()) {
            renderPanorama360Compass(g, font, w, h, weight);
            return;
        }

        // 1. 左上/右上后视六边形副眼微标签（紧贴两个真实后视镜下方）
        int labelA = Math.round(165 * weight);
        if (labelA > 18) {
            int padX = Math.round(h * 0.245f);
            int labelY = Math.round(h * 0.395f);
            g.centeredText(font, Component.literal("§b左后 -130°"), padX, labelY, (labelA << 24) | 0xBCEEFF);
            g.centeredText(font, Component.literal("§b右后 +130°"), w - padX, labelY, (labelA << 24) | 0xBCEEFF);
        }

        // 2. 360° 背后/侧翼运动捕捉警戒六边形脉冲 + 3D 生物生熟度直觉投影标注
        CameraRenderState camState = mc.gameRenderer.getGameRenderState().levelRenderState.cameraRenderState;
        Vec3 camPos = camState.pos;
        Matrix4f vp = new Matrix4f(camState.projectionMatrix).mul(camState.viewRotationMatrix);
        float playerYaw = player.getYRot();

        List<Entity> nearby = mc.level.getEntities(player, player.getBoundingBox().inflate(22.0),
                e -> e.isAlive() && !(e instanceof MaggotEntity)
                        && (e instanceof LivingEntity || (e instanceof Projectile proj && proj.getDeltaMovement().lengthSqr() > 0.04)));

        int tagBudget = 0;
        for (Entity e : nearby) {
            Vec3 delta = e.position().add(0, e.getBbHeight() * 0.55, 0).subtract(camPos);
            double distSq = delta.lengthSqr();
            if (distSq < 0.64) continue;
            double dist = Math.sqrt(distSq);

            // 相对玩家朝向的水平夹角（0°=正前, +90°=正右, -90°=正左, ±180°=正后）
            float targetYaw = (float) (Mth.atan2(-delta.x, delta.z) * Mth.RAD_TO_DEG);
            float relYaw = Mth.wrapDegrees(targetYaw - playerYaw);

            // A) 360° 背后/侧翼运动预警脉冲（针对敌对生物、亡灵、以及任意方向高速飞来的弹射物！）
            boolean isIncomingProj = e instanceof Projectile proj
                    && proj.getDeltaMovement().dot(camPos.subtract(e.position())) > 0.05;
            boolean isHostile = e instanceof Enemy;
            boolean isUndead = e instanceof LivingEntity lv && lv.is(EntityTypeTags.UNDEAD);

            if (isIncomingProj || ((isHostile || isUndead) && Math.abs(relYaw) > 48.0f)) {
                int alertRgb = isIncomingProj ? 0xFFD952 : (isHostile ? 0xFF4C68 : 0x76E064);
                float proximity = Mth.clamp(1.0f - (float) (dist / 22.0), 0.25f, 1.0f);
                float pulse = 0.65f + 0.35f * Mth.sin(time * (isIncomingProj ? 14.0f : 7.0f) + e.getId());
                int alpha = Math.round(215 * weight * proximity * pulse);
                if (alpha > 18) {
                    int ax;
                    int ay;
                    if (Math.abs(relYaw) > 138.0f) {
                        // 正后方盲区：显示在屏幕底部偏左/偏右
                        float backFrac = Mth.clamp((relYaw > 0 ? (180.0f - relYaw) : (-180.0f - relYaw)) / 45.0f, -1f, 1f);
                        ax = Math.round(w * 0.5f + backFrac * (w * 0.28f));
                        ay = h - 12;
                    } else if (relYaw < 0) {
                        // 左侧 / 左后
                        ax = 10;
                        ay = Math.round(h * (0.46f + (Math.abs(relYaw) - 48.0f) / 110.0f * 0.36f));
                    } else {
                        // 右侧 / 右后
                        ax = w - 10;
                        ay = Math.round(h * (0.46f + (Math.abs(relYaw) - 48.0f) / 110.0f * 0.36f));
                    }
                    int r = isIncomingProj ? 5 : 4;
                    int fill = (alpha << 24) | alertRgb;
                    int border = ((alpha / 2) << 24) | 0x0B1519;
                    g.fill(ax - r - 1, ay - r, ax + r + 1, ay + r, border);
                    g.fill(ax - r, ay - r + 1, ax + r, ay + r - 1, fill);
                    g.fill(ax - r + 1, ay - r - 1, ax + r - 1, ay + r + 1, fill);
                }
            }

            // B) 3D 世界投影「蛆娘食谱生熟度」极简标注（仅视野前方 16 格内，最多显示 4 个防杂乱）
            if (tagBudget >= 4 || dist > 16.0 || !(e instanceof LivingEntity living) || Math.abs(relYaw) > 46.0f) {
                continue;
            }
            Vec3 worldHead = living.position().add(0, living.getBbHeight() + 0.22, 0).subtract(camPos);
            Vector4f clip = new Vector4f((float) worldHead.x, (float) worldHead.y, (float) worldHead.z, 1.0f);
            vp.transform(clip);
            if (clip.w <= 0.1f) continue;
            float ndcX = clip.x / clip.w;
            float ndcY = clip.y / clip.w;
            if (Math.abs(ndcX) > 0.72f || Math.abs(ndcY) > 0.72f) continue;

            int sx = Math.round((ndcX * 0.5f + 0.5f) * w);
            int sy = Math.round((0.5f - ndcY * 0.5f) * h);

            var et = living.getType();
            String label;
            int colorRgb;
            if (et == EntityType.SKELETON || et == EntityType.WITHER_SKELETON || et == EntityType.STRAY) {
                label = "◇ 空壳";
                colorRgb = 0xB8C4CC;
            } else if (living.is(EntityTypeTags.UNDEAD)) {
                label = "◇ 熟透了";
                colorRgb = 0x8CF078;
            } else if (living.getHealth() <= living.getMaxHealth() * 0.55f) {
                label = "◇ 变软了";
                colorRgb = 0xFF8CA4;
            } else {
                label = "◇ 36.8°C · 还太生";
                colorRgb = 0xC6ECFF;
            }

            int ta = Math.round(195 * weight * Mth.clamp(1.15f - (float) (dist / 18.0), 0.35f, 1.0f));
            if (ta > 20) {
                Component comp = Component.literal(label);
                int tw = font.width(comp);
                int bx = sx - tw / 2 - 3;
                int by = sy - 10;
                g.fill(bx, by - 1, bx + tw + 6, by + font.lineHeight + 1, ((ta * 2 / 5) << 24) | 0x0A151B);
                g.text(font, comp, bx + 3, by, (ta << 24) | colorRgb);
                tagBudget++;
            }
        }
    }

    /** 真·360° 苍蝇全景模式顶部方位引导条 */
    private static void renderPanorama360Compass(GuiGraphicsExtractor g, Font font, int w, int h, float weight) {
        int a = Math.round(190 * weight);
        if (a <= 18) return;
        int y = 8;
        int bgCol = (Math.round(95 * weight) << 24) | 0x091318;
        g.fill(0, y - 2, w, y + font.lineHeight + 2, bgCol);
        int textCol = (a << 24) | 0xD2F4FF;
        int rearCol = (a << 24) | 0x9AD2E6;
        g.centeredText(font, Component.literal("§b◆ 正前 0° ◆"), w / 2, y, textCol);
        g.centeredText(font, Component.literal("§7左 -90°"), w / 4, y, rearCol);
        g.centeredText(font, Component.literal("§7右 +90°"), (w * 3) / 4, y, rearCol);
        g.text(font, Component.literal("§3正后 -180°"), 6, y, rearCol);
        Component rightBack = Component.literal("§3正后 +180°");
        g.text(font, rightBack, w - font.width(rightBack) - 6, y, rearCol);
    }

    /** 强制反刍投喂：温热黏稠的粉白糊屏膜 + 缓慢下滑的粘液微滴 */
    private static void renderRegurgitateFilm(GuiGraphicsExtractor g, int w, int h, float time, float intensity) {
        boolean wild = MaggotClientState.isRegurgitateWild();
        int rgb = (wild ? 0xC8BE9E : ART_PINK) & 0x00FFFFFF;
        int edgeA = Math.min(165, Math.round(intensity * 135f));
        int edgeCol = (edgeA << 24) | rgb;
        int clear = rgb;
        int band = Math.round(h * (0.20f + intensity * 0.14f));
        g.fillGradient(0, 0, w, band, edgeCol, clear);
        g.fillGradient(0, h - band, w, h, clear, edgeCol);

        // 顶部缓慢下垂的粘稠半透明液滴
        float progress = 1.0f - intensity;
        int dropA = Math.round(intensity * 175f);
        if (dropA > 14) {
            int dropCol = (dropA << 24) | (ART_CREAM & 0x00FFFFFF);
            int coreCol = (dropA << 24) | rgb;
            for (int i = 0; i < 7; i++) {
                int x = Math.round((i + 0.5f) * (w / 7.0f) + Mth.sin(i * 2.3f) * 18f);
                int dropLen = Math.round(10 + ((i * 17) % 19) + progress * (34 + (i % 3) * 14));
                g.fill(x - 2, 0, x + 2, dropLen, coreCol);
                g.fill(x - 3, dropLen - 4, x + 3, dropLen + 2, dropCol);
            }
        }
    }

    /** 越界试吃死皮：极克制的一瞬暗红针刺微闪 */
    private static void renderTasteBiteFlash(GuiGraphicsExtractor g, int w, int h, float intensity) {
        int a = Math.round(intensity * intensity * 125f);
        if (a <= 8) return;
        int col = (a << 24) | (WOUND_CRIMSON & 0x00FFFFFF);
        int clear = WOUND_CRIMSON & 0x00FFFFFF;
        int band = h / 6;
        g.fillGradient(0, 0, w, band, col, clear);
        g.fillGradient(0, h - band, w, h, clear, col);
    }

    /** 满身挂着 3~4 只蛆娘：屏幕左右最底角探出软糯扭动的粉白尾尖（不遮挡核心视野） */
    private static void renderClingCornerTails(GuiGraphicsExtractor g, int w, int h, float time) {
        float weight = MaggotClientState.clingCornerWeight();
        boolean mostlyWild = MaggotClientState.clingWildCount() * 2 >= Math.max(1, MaggotClientState.clingCount());
        int alpha = Math.round(165 * weight);
        if (alpha <= 12) return;

        int mainRgb = (mostlyWild ? WILD_ASH : ART_CREAM) & 0x00FFFFFF;
        int stripeRgb = (mostlyWild ? WILD_OLIVE : ART_PINK) & 0x00FFFFFF;
        int borderCol = ((alpha / 2) << 24) | 0x7A3852;

        for (int side = -1; side <= 1; side += 2) {
            int segs = 8;
            for (int i = 0; i < segs; i++) {
                float frac = i / (float) (segs - 1);
                float wiggle = Mth.sin(time * 3.8f + i * 0.65f + side) * (3.2f * (1f - frac * 0.35f));
                float x = (side < 0)
                        ? (-4f + frac * 42f * weight)
                        : (w + 4f - frac * 42f * weight);
                float y = h - 8f - Mth.sin(frac * Mth.HALF_PI) * 26f * weight + wiggle;
                int r = Math.max(3, Math.round((9 - frac * 4.5f) * weight));
                int ix = Math.round(x);
                int iy = Math.round(y);
                int fill = (alpha << 24) | ((i % 2 == 0) ? mainRgb : stripeRgb);
                g.fill(ix - r - 1, iy - r / 2 - 1, ix + r + 1, iy + r / 2 + 1, borderCol);
                g.fill(ix - r, iy - r / 2, ix + r, iy + r / 2, fill);
            }
        }
    }
}
