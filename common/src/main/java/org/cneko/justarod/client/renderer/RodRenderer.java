package org.cneko.justarod.client.renderer;

import com.geckolib.renderer.GeoEntityRenderer;
import com.geckolib.renderer.base.RenderPassInfo;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import org.cneko.justarod.entity.RodEntity;

public class RodRenderer extends GeoEntityRenderer<RodEntity, JREntityGeoState> {
    public RodRenderer(EntityRendererProvider.Context renderManager) {
        super(renderManager, new RodModel());
    }

    @Override
    public JREntityGeoState createRenderState(RodEntity animatable, Void unused) {
        return new JREntityGeoState();
    }

    @Override
    public void captureDefaultRenderState(RodEntity animatable, Void unused, JREntityGeoState state, float partialTick) {
        super.captureDefaultRenderState(animatable, unused, state, partialTick);
        // 实体引用入渲染状态，供预渲染缩放读取
        state.addGeckolibData(JREntityGeoState.ROD_ENTITY, animatable);
    }

    // 26.x GeckoLib 5.5：旧 preRender(PoseStack,...) 改为 firePreRenderEvent(RenderPassInfo, collector)
    @Override
    public boolean firePreRenderEvent(RenderPassInfo<JREntityGeoState> info, SubmitNodeCollector collector) {
        boolean result = super.firePreRenderEvent(info, collector);
        RodEntity entity = info.renderState().getGeckolibData(JREntityGeoState.ROD_ENTITY);
        if (entity != null) {
            // 应用遗传学大小：长度影响Y轴，宽度影响X/Z轴
            float lengthScale = 1.0f + entity.getLengthBonus();
            float widthScale = 1.0f + entity.getWidthBonus();
            info.poseStack().scale(widthScale, lengthScale, widthScale);
            if (entity.isBaby()) {
                info.poseStack().scale(0.5f, 0.5f, 0.5f);
            }
        }
        return result;
    }
}
