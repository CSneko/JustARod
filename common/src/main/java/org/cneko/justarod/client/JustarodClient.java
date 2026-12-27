package org.cneko.justarod.client;

import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ClientTooltipComponentCallback;
import net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderingRegistry;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import org.cneko.justarod.block.body.DigestiveFluid;
import org.cneko.justarod.client.event.ClientTickEvent;
import org.cneko.justarod.client.event.JRClientNetworkingEvents;
import org.cneko.justarod.client.event.JRHudRenderEvent;
import org.cneko.justarod.client.event.RealClientTickEvent;
import org.cneko.justarod.client.renderer.IcedTeaRenderer;
import org.cneko.justarod.client.renderer.LoliNekoRenderer;
import org.cneko.justarod.client.renderer.RodRenderer;
import org.cneko.justarod.client.screen.JRScreenBuilders;
import org.cneko.justarod.client.tooltip.ChemicalStructureTooltipComponent;
import org.cneko.justarod.entity.JREntities;
import org.cneko.justarod.item.tooltip.ChemicalStructureTooltipData;
import org.cneko.toneko.common.api.TickTasks;
import org.cneko.toneko.common.mod.client.renderers.NekoRenderer;
import org.cneko.toneko.common.mod.client.screens.NekoScreenRegistry;
import org.cneko.toneko.common.mod.entities.ToNekoEntities;
import org.cneko.toneko.common.mod.util.TickTaskQueue;

/**
 * 平台无关的客户端入口，由各加载器子项目在客户端初始化时调用。
 */
public class JustarodClient {

    public static void init() {
        registerDigestiveFluid(DigestiveFluid.SALIVA, "saliva");
        registerDigestiveFluid(DigestiveFluid.GASTRIC_JUICE, "gastric_juice");
        registerDigestiveFluid(DigestiveFluid.INTESTINAL_FLUID, "intestinal_fluid");
        registerDigestiveFluid(DigestiveFluid.VAGINAL_FLUID, "vaginal_fluid");
        registerDigestiveFluid(DigestiveFluid.AMNIOTIC_FLUID, "amniotic_fluid");
        registerDigestiveFluid(DigestiveFluid.URINE, "urine");
        EntityRendererRegistry.register(JREntities.DETACHED_PART, org.cneko.justarod.client.disassembly.DetachedPartRenderer::new);
        EntityRendererRegistry.register(JREntities.PET_OWNER_NEKO, org.cneko.justarod.client.pet.PetOwnerNekoRenderer::new);
        EntityRendererRegistry.register(JREntities.SEEEEEX_NEKO, NekoRenderer::new);
        EntityRendererRegistry.register(JREntities.LOLI_NEKO, LoliNekoRenderer::new);
        EntityRendererRegistry.register(JREntities.ROD, RodRenderer::new);
        EntityRendererRegistry.register(JREntities.ICED_TEA_PROJECTILE, IcedTeaRenderer::new);
        EntityRendererRegistry.register(JREntities.END_ROD_PROJECTILE, org.cneko.justarod.client.renderer.EndRodProjectileRenderer::new);
        EntityRendererRegistry.register(JREntities.EMPATHY_DOLL, org.cneko.justarod.client.renderer.empathy.FumoDollRenderer::new);
        EntityRendererRegistry.register(JREntities.ASCARIS, org.cneko.justarod.client.ascaris.AscarisRenderer::new);
        EntityRendererRegistry.register(JREntities.ASCARIS_COELOMOCYTE, org.cneko.justarod.client.renderer.AscarisCoelomocyteRenderer::new);
        EntityRendererRegistry.register(JREntities.MAGGOT, org.cneko.justarod.client.maggot.MaggotRenderer::new);
        EntityRendererRegistry.register(JREntities.COCKROACH, org.cneko.justarod.client.roach.CockroachRenderer::new);
        EntityRendererRegistry.register(JREntities.THROWN_SLIPPER, net.minecraft.client.renderer.entity.ThrownItemRenderer::new);
        // 末地烛陷阱：伪装方块渲染
        net.minecraft.client.renderer.blockentity.BlockEntityRenderers.register(
                org.cneko.justarod.block.JRBlockEntities.INSTANCE.getEND_ROD_TRAP(),
                org.cneko.justarod.client.renderer.EndRodTrapRenderer::new);
        // 生物凝胶蓄电舱 3D 动态方块实体渲染与充电界面（温差反应堆直接使用真实活体蛆娘，无需假模型渲染）
        net.minecraft.client.renderer.blockentity.BlockEntityRenderers.register(
                org.cneko.justarod.block.JRBlockEntities.INSTANCE.getMAGGOT_ENERGY_CELL(),
                org.cneko.justarod.client.maggot.MaggotEnergyCellRenderer::new);
        net.minecraft.client.gui.screens.MenuScreens.register(
                org.cneko.justarod.entity.slime.JRMenus.MAGGOT_ENERGY_CELL_MENU,
                org.cneko.justarod.client.maggot.MaggotEnergyCellScreen::new);
        org.cneko.justarod.client.renderer.empathy.EmpathyAnimation.init();
        JRClientNetworkingEvents.init();
        org.cneko.justarod.client.renderer.EndRodGunAnimation.init();
        // 驯服史莱姆：模型层 / 渲染器 / 体内容器界面
        org.cneko.justarod.client.event.JRSlimeClientEvents.init();
        // 诊断命令 /jrslime（排查容器两端不一致用）
        org.cneko.justarod.client.command.SlimeDebugClientCommand.init();
        JRKeyBindings.init();
        org.cneko.justarod.client.disassembly.DisassemblyClient.init();
        org.cneko.justarod.client.disassembly.DisassemblyHud.init();
        org.cneko.justarod.client.pet.PetClient.init();
        org.cneko.justarod.client.event.BodyClientEvents.init();
        ClientTickEvent.Companion.init();
        RealClientTickEvent.Companion.init();
        JRHudRenderEvent.init();
        // 骑着史莱姆时屏幕右侧的「按 G 吞噬 / 按 B 打开背包」提示
        org.cneko.justarod.client.event.JRSlimeHud.init();
        // 蛔虫感染 & 粉白蛔虫娘视觉状态机与活体 HUD
        org.cneko.justarod.client.ascaris.AscarisClientState.init();
        org.cneko.justarod.client.ascaris.AscarisHud.init();
        // 蛆娘第一人称感官入侵状态机与活体血条 / 复眼 HUD
        org.cneko.justarod.client.maggot.MaggotClientState.init();
        org.cneko.justarod.client.maggot.MaggotHud.init();
        // 蟑螂娘箱缝露触角与跳脸视觉状态机 / HUD
        org.cneko.justarod.client.roach.CockroachClientState.init();
        org.cneko.justarod.client.roach.CockroachHud.init();
        NekoScreenRegistry.register(JREntities.SEEEEEX_NEKO_ID, JRScreenBuilders.SEEEEEX_NEKO_INTERACTIVE_SCREEN);
        NekoScreenRegistry.register(JREntities.LOLI_NEKO_ID, JRScreenBuilders.LOLI_NEKO_INTERACTIVE_SCREEN);
        var queen = new TickTaskQueue();
        Runnable task = ()-> {
            try {
                NekoScreenRegistry.get(ToNekoEntities.RAVENN_ID).addButton(JRScreenBuilders.JRButtonFactories.RAVENN_BREED_BUTTON);
            } catch (Exception ignored) {
            }
        };
        queen.addTask(20,task);
        TickTasks.addClient(queen);

        ClientTooltipComponentCallback.EVENT.register(data ->{
            if (data instanceof ChemicalStructureTooltipData) {
                return new ChemicalStructureTooltipComponent((ChemicalStructureTooltipData) data);
            }
            return null;
        });
    }

    private static void registerDigestiveFluid(DigestiveFluid fluid, String name) {
        var material = new Material(Identifier.fromNamespaceAndPath("justarod", "block/" + name), true);
        FluidRenderingRegistry.register(fluid, new FluidModel.Unbaked(material, material, null, null));
    }

    public static Player getClientPlayer() {
        return net.minecraft.client.Minecraft.getInstance().player;
    }
}
