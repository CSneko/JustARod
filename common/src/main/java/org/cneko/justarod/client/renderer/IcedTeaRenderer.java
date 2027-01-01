package org.cneko.justarod.client.renderer;

import com.geckolib.model.GeoModel;
import com.geckolib.renderer.GeoEntityRenderer;
import com.geckolib.renderer.base.GeoRenderState;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.Identifier;
import org.cneko.justarod.JRUtil;
import org.cneko.justarod.entity.IcedTeaProjectileEntity;

// Man! What can I say?
// 26.x：GeoEntityRenderer 需要 2 个类型参数（实体 + 渲染状态），模型资源方法参数改为 GeoRenderState
public class IcedTeaRenderer extends GeoEntityRenderer<IcedTeaProjectileEntity, JREntityGeoState> {
    public IcedTeaRenderer(EntityRendererProvider.Context renderManager) {
        super(renderManager, new RodModel());
    }

    public static class RodModel extends GeoModel<IcedTeaProjectileEntity> {
        @Override
        public Identifier getModelResource(GeoRenderState renderState) {
            return JRUtil.rodId("geo/entity/iced_tea.geo.json");
        }

        @Override
        public Identifier getTextureResource(GeoRenderState renderState) {
            return JRUtil.rodId("textures/entity/iced_tea.png");
        }

        @Override
        public Identifier getAnimationResource(IcedTeaProjectileEntity animatable) {
            return JRUtil.rodId("animations/entity/rod.animation.json");
        }
    }
}
