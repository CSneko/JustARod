package org.cneko.justarod.mixin.client;

import com.mojang.blaze3d.resource.CrossFrameResourcePool;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.cneko.justarod.client.maggot.MaggotClientState;
import org.cneko.justarod.client.maggot.MaggotCompoundEyeRenderer;
import org.cneko.justarod.client.slime.SlimeCaptivityClientState;
import org.joml.Matrix4fc;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Use vanilla's actual blur & real multi-angle compound-eye post-chain processing; preserve saved graphics settings. */
@Mixin(GameRenderer.class)
public abstract class SlimeDigestionBlurMixin implements MaggotCompoundEyeRenderer.LevelRenderHooks {

    @Shadow
    @Final
    private CrossFrameResourcePool resourcePool;

    @Shadow
    private void extractCamera(DeltaTracker deltaTracker, float partialTick, float cameraPartialTick) {
        throw new AssertionError();
    }

    @Shadow
    public void renderLevel(DeltaTracker deltaTracker) {
        throw new AssertionError();
    }

    @Override
    public void justarod$extractCamera(DeltaTracker deltaTracker, float partialTick, float cameraPartialTick) {
        this.extractCamera(deltaTracker, partialTick, cameraPartialTick);
    }

    @Override
    public void justarod$renderLevel(DeltaTracker deltaTracker) {
        this.renderLevel(deltaTracker);
    }

    @Override
    public CrossFrameResourcePool justarod$resourcePool() {
        return this.resourcePool;
    }

    @Inject(method = "extractOptions", at = @At("TAIL"))
    private void slimeBlurRadius(CallbackInfo ci) {
        float blur = Math.max(
                Math.max(SlimeCaptivityClientState.blur(), org.cneko.justarod.client.ascaris.AscarisClientState.blur()),
                MaggotClientState.blur());
        if (blur > 0) {
            var options = ((GameRenderer) (Object) this).getGameRenderState().optionsRenderState;
            int radius = Math.round(blur * 10);
            options.menuBackgroundBlurriness = Minecraft.getInstance().screen == null
                    ? radius : Math.max(options.menuBackgroundBlurriness, radius);
        }
    }

    @Inject(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/GameRenderer;renderLevel(Lnet/minecraft/client/DeltaTracker;)V"))
    private void justarod$captureCompoundAuxViews(DeltaTracker deltaTracker, boolean renderLevel, CallbackInfo ci) {
        MaggotCompoundEyeRenderer.captureBeforeMainLevel((GameRenderer) (Object) this, deltaTracker);
    }

    @Inject(method = "renderItemInHand", at = @At("HEAD"), cancellable = true)
    private void justarod$hideHandDuringCompoundCapture(CameraRenderState cameraState, float partialTick,
                                                        Matrix4fc viewRotMatrix, CallbackInfo ci) {
        if (MaggotCompoundEyeRenderer.isCapturingAux()
                || (MaggotClientState.hasHeadlessVision() && MaggotClientState.isPanorama360())) {
            ci.cancel();
        }
    }

    @Inject(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/LevelRenderer;doEntityOutline()V", shift = At.Shift.AFTER))
    private void justarod$applyCompoundEyeComposite(DeltaTracker deltaTracker, boolean renderLevel, CallbackInfo ci) {
        MaggotCompoundEyeRenderer.applyCompositePostEffect((GameRenderer) (Object) this);
    }

    @Inject(method = "renderLevel", at = @At("TAIL"))
    private void slimeBlurWorld(DeltaTracker deltaTracker, CallbackInfo ci) {
        if (MaggotCompoundEyeRenderer.isCapturingAux()) {
            return;
        }
        float blur = Math.max(
                Math.max(SlimeCaptivityClientState.blur(), org.cneko.justarod.client.ascaris.AscarisClientState.blur()),
                MaggotClientState.blur());
        if (blur > 0) {
            ((GameRenderer) (Object) this).processBlurEffect();
        }
    }
}
