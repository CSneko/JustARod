package org.cneko.justarod.client.event;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.cneko.justarod.client.JRKeyBindings;
import org.cneko.justarod.client.maggot.MaggotClientState;
import org.cneko.justarod.client.maggot.MaggotClingScreen;
import org.cneko.justarod.client.slime.SlimeDevourClientState;
import org.cneko.justarod.entity.slime.TamedSlimeEntity;
import org.cneko.justarod.packet.SlimeContainerActionPayload;

/**
 * 26.1.2 迁移说明（原 ~530 行 HUD 覆盖层已被移除）：
 *
 * 原实现依赖 1.21.1 的旧 HUD 渲染管线：
 *   - Fabric `HudRenderCallback`（fabric-rendering-v1 23.x 中已删除，新 API 是
 *     net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry + HudElement，
 *     回调签名变为 extractRenderState(GuiGraphicsExtractor, DeltaTracker)）
 *   - net.minecraft.client.gui.GuiGraphics（26.x 已被 GuiGraphicsExtractor 取代）
 *   - RenderSystem.enableBlend/setShaderColor/setShaderTexture 等即时渲染调用（已删除）
 *   - GameRenderer.loadEffect 后处理着色器（白内障模糊，已删除）
 *
 * 如需恢复视觉效果，请基于 HudElementRegistry.addLast(Identifier, HudElement) 重写，
 * 并使用 GuiGraphicsExtractor 的新抽取式渲染 API（参考 toNeko 的 HUD/screen 实现）。
 * 现状：HUD 覆盖层（粉嫩GUI、高潮抖动、电击波纹、体力条、白内障模糊等）为 no-op。
 */
public class ClientTickEvent {
    public static void init() {
        // 保留 tick 钩子（当前无逻辑），原有的 END_CLIENT_TICK 白内障着色器
        // 更新逻辑因 GameRenderer#loadEffect 在 26.x 中被移除而一并禁用。
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            Player player = client.player;
            if (player == null) {
                return;
            }
            Entity vehicle = player.getVehicle();

            // 没骑史莱姆时清掉技能状态镜像：下马/换乘后右侧提示要立刻消失，
            // 而不是拿着上一头史莱姆的冷却与目标数继续显示。
            if (!(vehicle instanceof TamedSlimeEntity)) {
                SlimeDevourClientState.reset();
            }

            // 界面打开时不发技能包：否则在背包里整理东西时按 G 会隔着界面把技能放掉
            boolean noScreen = client.screen == null;

            // 被史莱姆吞入体内时，连点挣扎键积累逃脱进度
            while (JRKeyBindings.SLIME_STRUGGLE_KEY.consumeClick()) {
                if (vehicle instanceof TamedSlimeEntity) {
                    ClientPlayNetworking.send(SlimeContainerActionPayload.of(
                        -1,
                        SlimeContainerActionPayload.ACTION_STRUGGLE,
                        0, 0
                    ));
                }
            }

            // 按背包键（B）：骑着史莱姆时打开史莱姆背包；否则若身上贴着蛆娘，打开蛆娘贴贴/背包管理面板
            while (JRKeyBindings.SLIME_BAG_KEY.consumeClick()) {
                if (vehicle instanceof TamedSlimeEntity) {
                    ClientPlayNetworking.send(SlimeContainerActionPayload.of(
                        -1,
                        SlimeContainerActionPayload.ACTION_OPEN_BAG,
                        0, 0
                    ));
                } else if (noScreen && MaggotClientState.countLocalClinging(player) > 0) {
                    client.setScreen(new MaggotClingScreen(-1));
                }
            }

            while (JRKeyBindings.SLIME_ABILITY_KEY.consumeClick()) {
                if (noScreen && vehicle instanceof TamedSlimeEntity) {
                    ClientPlayNetworking.send(SlimeContainerActionPayload.of(
                        -1, SlimeContainerActionPayload.ACTION_ABILITY, 0, 0
                    ));
                }
            }

            // 骑着史莱姆按吞噬键：请求发动手动「吞噬」技能。
            // 同样不做 isOwner 自查：冷却/等级/目标/空间/归属全部由服务端裁决。
            while (JRKeyBindings.SLIME_DEVOUR_KEY.consumeClick()) {
                if (noScreen && vehicle instanceof TamedSlimeEntity) {
                    ClientPlayNetworking.send(SlimeContainerActionPayload.of(
                        -1,
                        SlimeContainerActionPayload.ACTION_DEVOUR,
                        0, 0
                    ));
                }
            }
        });
    }
}
