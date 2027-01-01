package org.cneko.justarod.client.renderer;

import com.geckolib.model.GeoModel;
import com.geckolib.renderer.base.GeoRenderState;
import net.minecraft.resources.Identifier;
import org.cneko.justarod.JRUtil;
import org.cneko.justarod.entity.RodEntity;

public class RodModel extends GeoModel<RodEntity> {
    // 26.x：getModelResource/getTextureResource 的参数改为 GeoRenderState
    @Override
    public Identifier getModelResource(GeoRenderState renderState) {
        return JRUtil.rodId("entity/rod");
    }

    @Override
    public Identifier getTextureResource(GeoRenderState renderState) {
        return JRUtil.rodId("textures/entity/rod.png");
    }

    @Override
    public Identifier getAnimationResource(RodEntity animatable) {
        // Rod has only bb_main; the old neko animations target unrelated bones.
        // Keep the existing static poses in a local resource loaded by GeckoLib 5.5.
        return JRUtil.rodId("entity/rod");
    }
}
