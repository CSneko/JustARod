package org.cneko.justarod.client.maggot;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.cneko.justarod.Justarod;
import org.cneko.justarod.maggot.MaggotEnergyCellBlockEntity;
import org.jetbrains.annotations.Nullable;

/**
 * 生物凝胶蓄电舱 BlockEntityRenderer：
 * <ul>
 *   <li>在透明电池舱中央渲染随电量平滑涨落的发光生物电解液凝胶柱（低电暖琥珀 → 中电粉白 → 满电荧光青）；</li>
 *   <li>顶部充电座插着电动末地烛或其他科技带电物品时，实时渲染 3D 悬浮旋转充电动画！</li>
 * </ul>
 */
public final class MaggotEnergyCellRenderer
        implements BlockEntityRenderer<MaggotEnergyCellBlockEntity, MaggotEnergyCellRenderer.State> {

    private static final Identifier TEX_GEL_CORE =
            Identifier.fromNamespaceAndPath(Justarod.MODID, "textures/block/maggot_energy_gel_core.png");

    private final ItemModelResolver itemModelResolver;
    private final ModelPart gelColumnPart;

    public static final class State extends BlockEntityRenderState {
        public final ItemStackRenderState chargingItem = new ItemStackRenderState();
        public boolean hasChargingItem;
        public float fillRatio;
        public float animTime;
        public boolean activelyCharging;
    }

    public MaggotEnergyCellRenderer(BlockEntityRendererProvider.Context context) {
        this.itemModelResolver = context.itemModelResolver();

        MeshDefinition mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("gel_core",
                CubeListBuilder.create().texOffs(0, 0).addBox(-4.5f, 0.0f, -4.5f, 9.0f, 10.0f, 9.0f),
                PartPose.ZERO);
        this.gelColumnPart = LayerDefinition.create(mesh, 16, 16).bakeRoot();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(MaggotEnergyCellBlockEntity be, State state, float partialTick,
                                   Vec3 cameraPos, @Nullable ModelFeatureRenderer.CrumblingOverlay crumblingOverlay) {
        BlockEntityRenderState.extractBase(be, state, crumblingOverlay);
        state.fillRatio = be.getFillRatio();
        state.activelyCharging = be.getLastChargeRate() > 0L;
        long gameTime = be.getLevel() != null ? (be.getLevel().getGameTime() % 24000L) : 0L;
        state.animTime = gameTime + partialTick;

        ItemStack stack = be.getChargingItem();
        state.hasChargingItem = !stack.isEmpty();
        if (state.hasChargingItem) {
            itemModelResolver.updateForTopItem(
                    state.chargingItem,
                    stack,
                    ItemDisplayContext.FIXED,
                    be.getLevel(),
                    null,
                    (int) be.getBlockPos().asLong()
            );
        } else {
            state.chargingItem.clear();
        }
    }

    @Override
    public void submit(State state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
        // 1. 内部发光生物电解凝胶液柱（根据电量 0..1 平滑升降并变色）
        if (state.fillRatio > 0.002f) {
            float pulse = 1.0f + Mth.sin(state.animTime * (state.activelyCharging ? 0.25f : 0.08f)) * 0.025f;
            float heightScale = Mth.clamp(state.fillRatio, 0.04f, 1.0f);
            int color = computeGelColor(state.fillRatio);

            poses.pushPose();
            poses.translate(0.5, 0.16, 0.5);
            poses.scale(pulse, heightScale, pulse);
            collector.submitModelPart(
                    gelColumnPart,
                    poses,
                    RenderTypes.entityTranslucentEmissive(TEX_GEL_CORE),
                    LightCoordsUtil.FULL_BRIGHT,
                    OverlayTexture.NO_OVERLAY,
                    null,
                    false,
                    false,
                    color,
                    null,
                    0
            );
            poses.popPose();
        }

        // 2. 顶部充电座上插着的电动末地烛 / 带电物品
        if (state.hasChargingItem) {
            float bob = Mth.sin(state.animTime * 0.14f) * 0.035f;
            float spin = state.animTime * (state.activelyCharging ? 3.2f : 0.9f);
            poses.pushPose();
            poses.translate(0.5, 1.24 + bob, 0.5);
            poses.mulPose(Axis.YP.rotationDegrees(spin));
            poses.scale(0.65f, 0.65f, 0.65f);
            state.chargingItem.submit(poses, collector, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
            poses.popPose();
        }
    }

    private static int computeGelColor(float ratio) {
        int r;
        int g;
        int b;
        if (ratio < 0.5f) {
            float k = ratio * 2.0f;
            // 暖琥珀 (255, 185, 95) -> 粉白生物凝胶 (255, 148, 206)
            r = 255;
            g = Math.round(Mth.lerp(k, 185, 148));
            b = Math.round(Mth.lerp(k, 95, 206));
        } else {
            float k = (ratio - 0.5f) * 2.0f;
            // 粉白生物凝胶 (255, 148, 206) -> 满电荧光青 (102, 248, 232)
            r = Math.round(Mth.lerp(k, 255, 102));
            g = Math.round(Mth.lerp(k, 148, 248));
            b = Math.round(Mth.lerp(k, 206, 232));
        }
        return (0xCC << 24) | (r << 16) | (g << 8) | b;
    }
}
