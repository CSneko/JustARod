package org.cneko.justarod.client.renderer;

import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.renderer.base.GeoRenderState;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import org.cneko.justarod.entity.RodEntity;

import java.util.Map;

/**
 * 26.x GeckoLib 5.5：渲染改为提交式管线，实体渲染器必须提供
 * "R extends EntityRenderState" 且 "R implements GeoRenderState" 的状态类型。
 */
public class JREntityGeoState extends EntityRenderState implements GeoRenderState {
    /** capture 阶段写入实体引用，供模型/预渲染阶段读取 */
    public static final DataTicket<RodEntity> ROD_ENTITY = DataTicket.create("justarod:rod_entity", RodEntity.class);

    private final Map<DataTicket<?>, Object> data = new Reference2ObjectOpenHashMap<>();

    // EntityRenderState's GeckoLib mixin supplies concrete write/has methods backed by its own map.
    // Override both as well as getDataMap so controller data is written and read from the same map.
    @Override
    public <D> void addGeckolibData(DataTicket<D> dataTicket, D data) {
        this.data.put(dataTicket, data);
    }

    @Override
    public boolean hasGeckolibData(DataTicket<?> dataTicket) {
        return this.data.containsKey(dataTicket);
    }

    @Override
    public Map<DataTicket<?>, Object> getDataMap() {
        return this.data;
    }
}
