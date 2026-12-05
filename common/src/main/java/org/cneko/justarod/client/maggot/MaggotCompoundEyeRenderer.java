package org.cneko.justarod.client.maggot;

import com.mojang.blaze3d.framegraph.FrameGraphBuilder;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.resource.CrossFrameResourcePool;
import com.mojang.blaze3d.resource.ResourceHandle;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.cneko.justarod.Justarod;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * 蛆娘「真实 360° 昆虫复眼」多视角离屏渲染管线：
 * <ul>
 *   <li>模式 1（默认·日常可玩）：柔和广角主视野 + 隔帧实时捕获左后（-130°）/ 右后（+130°）离屏画面，经 GLSL 合成左上/右上六边形蜂窝后视副眼；</li>
 *   <li>模式 2（真·360° 苍蝇全景）：实时捕获 正前(0°) / 正左(-90°) / 正右(+90°) / 正后(+180°) 四张精确 90° 水平视场画面，无缝柱面拼接为整幅 360° 复眼全景！</li>
 * </ul>
 */
public final class MaggotCompoundEyeRenderer {

    public static final Identifier AUX_COPY_CHAIN =
            Identifier.fromNamespaceAndPath(Justarod.MODID, "maggot_aux_copy");
    public static final Identifier REAR_EYE_CHAIN =
            Identifier.fromNamespaceAndPath(Justarod.MODID, "maggot_compound_eye");
    public static final Identifier PANORAMA_360_CHAIN =
            Identifier.fromNamespaceAndPath(Justarod.MODID, "maggot_compound_eye_360");

    public static final Identifier TARGET_AUX_OUT =
            Identifier.fromNamespaceAndPath(Justarod.MODID, "aux_out");
    public static final Identifier TARGET_AUX_LEFT =
            Identifier.fromNamespaceAndPath(Justarod.MODID, "aux_left");
    public static final Identifier TARGET_AUX_RIGHT =
            Identifier.fromNamespaceAndPath(Justarod.MODID, "aux_right");
    public static final Identifier TARGET_AUX_BACK =
            Identifier.fromNamespaceAndPath(Justarod.MODID, "aux_back");

    private static final Set<Identifier> AUX_COPY_TARGETS =
            Set.of(PostChain.MAIN_TARGET_ID, TARGET_AUX_OUT);
    private static final Set<Identifier> REAR_EYE_TARGETS =
            Set.of(PostChain.MAIN_TARGET_ID, TARGET_AUX_LEFT, TARGET_AUX_RIGHT);
    private static final Set<Identifier> PANORAMA_360_TARGETS =
            Set.of(PostChain.MAIN_TARGET_ID, TARGET_AUX_LEFT, TARGET_AUX_RIGHT, TARGET_AUX_BACK);

    private static final int AUX_W = 320;
    private static final int AUX_H = 240;

    @Nullable
    private static TextureTarget auxLeft = null;
    @Nullable
    private static TextureTarget auxRight = null;
    @Nullable
    private static TextureTarget auxBack = null;

    private static boolean capturingAux = false;
    private static boolean auxReadyLeft = false;
    private static boolean auxReadyRight = false;
    private static boolean auxReadyBack = false;
    private static int frameCounter = 0;

    // 相机覆写状态（由 MaggotCompoundEyeCameraMixin 读取）
    private static float overrideYawOffset = 0f;
    private static boolean overridePitchLevel = false;
    private static float overridePitchScale = 1.0f;
    private static boolean overrideExact90HFov = false;
    private static float overrideFixedFov = 0f;

    public interface LevelRenderHooks {
        void justarod$extractCamera(DeltaTracker deltaTracker, float partialTick, float cameraPartialTick);
        void justarod$renderLevel(DeltaTracker deltaTracker);
        CrossFrameResourcePool justarod$resourcePool();
    }

    private MaggotCompoundEyeRenderer() {
    }

    public static boolean isCapturingAux() {
        return capturingAux;
    }

    public static boolean isCameraOverrideActive() {
        if (capturingAux) return true;
        return MaggotClientState.hasHeadlessVision() && MaggotClientState.isPanorama360();
    }

    public static boolean isFovOverrideActive() {
        if (capturingAux) return true;
        return MaggotClientState.hasHeadlessVision();
    }

    public static float yawOffset() {
        return capturingAux ? overrideYawOffset : 0f;
    }

    public static float resolvePitch(float basePitch) {
        if (capturingAux) {
            if (overridePitchLevel) return 0.0f;
            return Mth.clamp(basePitch * overridePitchScale, -16.0f, 16.0f);
        }
        // 真·360° 全景模式的主前视也保持水平地平线（或极轻倾角），保证前/左/右/后四张无缝衔接！
        if (MaggotClientState.hasHeadlessVision() && MaggotClientState.isPanorama360()) {
            return 0.0f;
        }
        return basePitch;
    }

    public static float resolveFov(float vanillaFov) {
        Minecraft mc = Minecraft.getInstance();
        int winW = Math.max(1, mc.getWindow().getWidth());
        int winH = Math.max(1, mc.getWindow().getHeight());
        double aspect = (double) winW / (double) winH;

        if (capturingAux) {
            if (overrideExact90HFov) {
                // 精确水平 90° FOV 对应的垂直 FOV：2 * atan(tan(45°) / aspect)
                return Mth.clamp((float) Math.toDegrees(2.0 * Math.atan(1.0 / aspect)), 35.0f, 115.0f);
            }
            return overrideFixedFov > 1.0f ? overrideFixedFov : 92.0f;
        }
        if (MaggotClientState.hasHeadlessVision()) {
            if (MaggotClientState.isPanorama360()) {
                return Mth.clamp((float) Math.toDegrees(2.0 * Math.atan(1.0 / aspect)), 35.0f, 115.0f);
            }
            // 模式 1：柔和广角前视，比人类视野更宽广但不拉伸眩晕
            return Math.min(106.0f, vanillaFov + 14.0f);
        }
        return vanillaFov;
    }

    /** 在主 renderLevel 之前捕获侧面/后方真实 3D 世界画面到离屏 TextureTarget */
    public static void captureBeforeMainLevel(GameRenderer gameRenderer, DeltaTracker deltaTracker) {
        if (capturingAux || !MaggotClientState.hasHeadlessVision()) {
            if (!MaggotClientState.hasHeadlessVision()) {
                auxReadyLeft = false;
                auxReadyRight = false;
                auxReadyBack = false;
            }
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        if (!(gameRenderer instanceof LevelRenderHooks hooks)) return;

        ensureTargets();
        if (auxLeft == null || auxRight == null || auxBack == null) return;

        boolean mode360 = MaggotClientState.isPanorama360();
        frameCounter++;

        Camera camera = gameRenderer.getMainCamera();
        float partialTick = deltaTracker.getGameTimeDeltaPartialTick(false);
        float camPartialTick = camera.getCameraEntityPartialTicks(deltaTracker);

        capturingAux = true;
        try {
            if (mode360) {
                // 真·360° 全景模式：每帧同步更新 左(-90°) / 右(+90°) / 后(+180°)，转头无缝零延迟！
                captureSingleFace(mc, camera, hooks, deltaTracker, partialTick, camPartialTick,
                        -90.0f, true, 0f, true, 90.0f, auxLeft);
                auxReadyLeft = true;
                captureSingleFace(mc, camera, hooks, deltaTracker, partialTick, camPartialTick,
                        90.0f, true, 0f, true, 90.0f, auxRight);
                auxReadyRight = true;
                captureSingleFace(mc, camera, hooks, deltaTracker, partialTick, camPartialTick,
                        180.0f, true, 0f, true, 90.0f, auxBack);
                auxReadyBack = true;
            } else {
                // 日常后视副眼模式：首次同时渲染左右两面，后续隔帧交替更新，极致流畅几乎不掉帧！
                boolean doLeft = !auxReadyLeft || (frameCounter % 2 == 0);
                boolean doRight = !auxReadyRight || (frameCounter % 2 == 1);
                if (doLeft) {
                    captureSingleFace(mc, camera, hooks, deltaTracker, partialTick, camPartialTick,
                            -130.0f, false, 0.25f, false, 94.0f, auxLeft);
                    auxReadyLeft = true;
                }
                if (doRight) {
                    captureSingleFace(mc, camera, hooks, deltaTracker, partialTick, camPartialTick,
                            130.0f, false, 0.25f, false, 94.0f, auxRight);
                    auxReadyRight = true;
                }
            }
        } finally {
            capturingAux = false;
            overrideYawOffset = 0f;
            overridePitchLevel = false;
            overridePitchScale = 1.0f;
            overrideExact90HFov = false;
            overrideFixedFov = 0f;
            // 完整恢复正前主相机与场景抽取状态，确保接下来的主渲染 100% 正常！
            camera.update(deltaTracker);
            hooks.justarod$extractCamera(deltaTracker, partialTick, camPartialTick);
            mc.levelRenderer.extractLevel(deltaTracker, camera, partialTick);
        }
    }

    private static void captureSingleFace(Minecraft mc, Camera camera, LevelRenderHooks hooks,
                                          DeltaTracker deltaTracker, float partialTick, float camPartialTick,
                                          float yawOffsetDeg, boolean levelPitch, float pitchScale,
                                          boolean exact90HFov, float fixedFov, TextureTarget dest) {
        overrideYawOffset = yawOffsetDeg;
        overridePitchLevel = levelPitch;
        overridePitchScale = pitchScale;
        overrideExact90HFov = exact90HFov;
        overrideFixedFov = fixedFov;

        camera.update(deltaTracker);
        hooks.justarod$extractCamera(deltaTracker, partialTick, camPartialTick);
        mc.levelRenderer.extractLevel(deltaTracker, camera, partialTick);
        hooks.justarod$renderLevel(deltaTracker);

        // 将刚刚渲染进 mainRenderTarget 的辅助视角硬件双线性缩放拷贝进离屏目标
        PostChain copyChain = mc.getShaderManager().getPostChain(AUX_COPY_CHAIN, AUX_COPY_TARGETS);
        if (copyChain != null) {
            FrameGraphBuilder builder = new FrameGraphBuilder();
            Map<Identifier, ResourceHandle<RenderTarget>> targets = new HashMap<>();
            targets.put(PostChain.MAIN_TARGET_ID, builder.importExternal("main", mc.getMainRenderTarget()));
            targets.put(TARGET_AUX_OUT, builder.importExternal("aux_out", dest));
            copyChain.addToFrame(builder, dest.width, dest.height, mapBundle(targets));
            builder.execute(hooks.justarod$resourcePool());
        }
    }

    /** 在主 renderLevel（及实体发光描边）完成后，合成最终的复眼后处理画面 */
    public static void applyCompositePostEffect(GameRenderer gameRenderer) {
        if (capturingAux || !MaggotClientState.hasHeadlessVision()) return;
        if (!(gameRenderer instanceof LevelRenderHooks hooks)) return;

        Minecraft mc = Minecraft.getInstance();
        RenderTarget main = mc.getMainRenderTarget();
        boolean mode360 = MaggotClientState.isPanorama360();

        if (mode360) {
            if (!auxReadyLeft || !auxReadyRight || !auxReadyBack
                    || auxLeft == null || auxRight == null || auxBack == null) {
                return;
            }
            PostChain chain = mc.getShaderManager().getPostChain(PANORAMA_360_CHAIN, PANORAMA_360_TARGETS);
            if (chain == null) return;
            FrameGraphBuilder builder = new FrameGraphBuilder();
            Map<Identifier, ResourceHandle<RenderTarget>> targets = new HashMap<>();
            targets.put(PostChain.MAIN_TARGET_ID, builder.importExternal("main", main));
            targets.put(TARGET_AUX_LEFT, builder.importExternal("aux_left", auxLeft));
            targets.put(TARGET_AUX_RIGHT, builder.importExternal("aux_right", auxRight));
            targets.put(TARGET_AUX_BACK, builder.importExternal("aux_back", auxBack));
            chain.addToFrame(builder, main.width, main.height, mapBundle(targets));
            builder.execute(hooks.justarod$resourcePool());
        } else {
            if (!auxReadyLeft || !auxReadyRight || auxLeft == null || auxRight == null) {
                return;
            }
            PostChain chain = mc.getShaderManager().getPostChain(REAR_EYE_CHAIN, REAR_EYE_TARGETS);
            if (chain == null) return;
            FrameGraphBuilder builder = new FrameGraphBuilder();
            Map<Identifier, ResourceHandle<RenderTarget>> targets = new HashMap<>();
            targets.put(PostChain.MAIN_TARGET_ID, builder.importExternal("main", main));
            targets.put(TARGET_AUX_LEFT, builder.importExternal("aux_left", auxLeft));
            targets.put(TARGET_AUX_RIGHT, builder.importExternal("aux_right", auxRight));
            chain.addToFrame(builder, main.width, main.height, mapBundle(targets));
            builder.execute(hooks.justarod$resourcePool());
        }
    }

    private static PostChain.TargetBundle mapBundle(Map<Identifier, ResourceHandle<RenderTarget>> map) {
        return new PostChain.TargetBundle() {
            @Override
            public void replace(Identifier id, ResourceHandle<RenderTarget> handle) {
                map.put(id, handle);
            }

            @Override
            public ResourceHandle<RenderTarget> get(Identifier id) {
                return map.get(id);
            }
        };
    }

    private static void ensureTargets() {
        if (auxLeft == null) {
            auxLeft = new TextureTarget("justarod_maggot_aux_left", AUX_W, AUX_H, false);
        }
        if (auxRight == null) {
            auxRight = new TextureTarget("justarod_maggot_aux_right", AUX_W, AUX_H, false);
        }
        if (auxBack == null) {
            auxBack = new TextureTarget("justarod_maggot_aux_back", AUX_W, AUX_H, false);
        }
    }

    public static void destroyTargets() {
        if (auxLeft != null) { auxLeft.destroyBuffers(); auxLeft = null; }
        if (auxRight != null) { auxRight.destroyBuffers(); auxRight = null; }
        if (auxBack != null) { auxBack.destroyBuffers(); auxBack = null; }
        auxReadyLeft = false;
        auxReadyRight = false;
        auxReadyBack = false;
    }
}
