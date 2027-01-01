package org.cneko.justarod.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.block.model.BlockDisplayContext;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.cneko.justarod.block.EndRodTrapBlockEntity;

/**
 * 伪装方块渲染：
 * 27.x 的渲染管线里没有 `renderSingleBlock` 了，这里用 {@link BlockModelResolver} 把伪装方块的
 * 模型解析进 {@link net.minecraft.client.renderer.block.BlockModelRenderState}，再提交给 {@link SubmitNodeCollector}。
 * 没伪装时什么都不画——本体用朝上的发射器模型。
 */
public class EndRodTrapRenderer implements BlockEntityRenderer<EndRodTrapBlockEntity, EndRodTrapRenderState> {
    private final BlockModelResolver blockModelResolver;

    public EndRodTrapRenderer(BlockEntityRendererProvider.Context context) {
        this.blockModelResolver = context.blockModelResolver();
    }

    @Override
    public EndRodTrapRenderState createRenderState() {
        return new EndRodTrapRenderState();
    }

    @Override
    public void extractRenderState(
        EndRodTrapBlockEntity blockEntity,
        EndRodTrapRenderState renderState,
        float partialTick,
        Vec3 cameraPos,
        ModelFeatureRenderer.CrumblingOverlay crumblingOverlay
    ) {
        BlockEntityRenderState.extractBase(blockEntity, renderState, crumblingOverlay);
        BlockState disguise = blockEntity.getDisguise();
        renderState.disguise = disguise;
        // 陷阱本体是完整的实心方块，自身位置的亮度恒为 0（光进不来）。
        // 直接用它会让伪装方块全黑，所以取六个邻居里最亮的那一份。
        Level level = blockEntity.getLevel();
        if (level == null || disguise == null) {
            renderState.lightCoords = LightCoordsUtil.FULL_BRIGHT;
        } else {
            renderState.lightCoords = neighbourLight(level, blockEntity.getBlockPos(), disguise.getLightEmission());
        }
    }

    /** 六个邻居里最亮的天空光 / 方块光，再叠上伪装方块自身的发光。 */
    private int neighbourLight(Level level, BlockPos pos, int emission) {
        int blockLight = emission;
        int skyLight = 0;
        for (Direction direction : Direction.values()) {
            BlockPos neighbour = pos.relative(direction);
            blockLight = Math.max(blockLight, level.getBrightness(LightLayer.BLOCK, neighbour));
            skyLight = Math.max(skyLight, level.getBrightness(LightLayer.SKY, neighbour));
        }
        return LightCoordsUtil.pack(blockLight, skyLight);
    }

    @Override
    public void submit(
        EndRodTrapRenderState renderState,
        PoseStack poseStack,
        SubmitNodeCollector collector,
        CameraRenderState cameraRenderState
    ) {
        BlockState disguise = renderState.disguise;
        if (disguise == null) {
            return;
        }
        blockModelResolver.update(renderState.model, disguise, BlockDisplayContext.create());
        renderState.model.submit(
            poseStack,
            collector,
            renderState.lightCoords,
            OverlayTexture.NO_OVERLAY,
            0
        );
    }
}
