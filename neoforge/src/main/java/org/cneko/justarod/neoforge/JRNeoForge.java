package org.cneko.justarod.neoforge;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.registries.RegisterEvent;
import org.cneko.justarod.ComponentBinding;
import org.cneko.justarod.Justarod;
import org.cneko.justarod.client.JustarodClient;

@Mod(Justarod.MODID)
public class JRNeoForge {

    private static boolean initialized = false;

    public JRNeoForge(IEventBus modEventBus) {
        // NeoForge 在 mod 构造阶段注册表已经冻结，不能直接 Registry.register；
        // RegisterEvent 派发期间注册表处于开放状态，因此在第一个 RegisterEvent 时
        // 执行通用初始化（common 里 Fabric 风格的直接注册此时全部合法）。
        // 客户端初始化依赖通用注册的产物（JREntities 等），一并放在此处之后执行。
        modEventBus.addListener(this::onRegister);
        modEventBus.addListener(org.cneko.justarod.neoforge.energy.NeoForgeEnergyBridge::onRegisterCapabilities);

        // 26.1.2：组件绑定必须等数据包标签加载完成（FMLCommonSetupEvent 早于数据加载，
        // 会抛 "Missing tag ...is_fire" 并留下 element == null 的半成品条目）。
        // 因此放在服务器启动后绑定，并紧接着做一次资源重载，让配方管理器重新解析模组配方。
        NeoForge.EVENT_BUS.addListener(ServerStartedEvent.class,
                event -> ComponentBinding.bindAndReload(event.getServer()));
    }

    private void onRegister(RegisterEvent event) {
        if (initialized) {
            return;
        }
        initialized = true;

        Justarod.init();
        org.cneko.justarod.neoforge.energy.NeoForgeEnergyBridge.initPlatformBridge();
        if (FMLEnvironment.getDist().isClient()) {
            JustarodClient.init();
        }
    }
}
