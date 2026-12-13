package org.cneko.justarod.fabric;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import org.cneko.justarod.ComponentBinding;
import org.cneko.justarod.Justarod;

public class JRFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        Justarod.init();
        org.cneko.justarod.fabric.energy.FabricEnergyBridge.init();

        // 26.1.2：组件绑定必须等数据包（含 #minecraft:damage_type/is_fire 等标签）加载完成，
        // 在 onInitialize 阶段标签尚未加载，DataComponentInitializers.build(...) 会抛
        // "Missing tag ...is_fire" 并留下 element == null 的半成品条目，
        // 客户端联机时会在 DataComponentInitializers$BakedEntry.apply 处 NPE 崩溃。
        // 因此改到服务器启动后绑定，并紧接着做一次资源重载，让配方管理器重新解析模组配方。
        ServerLifecycleEvents.SERVER_STARTED.register(ComponentBinding::bindAndReload);
    }
}
