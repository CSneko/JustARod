package org.cneko.justarod.mixin.client;

import net.minecraft.client.renderer.entity.AbstractZombieRenderer;
import net.minecraft.client.renderer.entity.state.ZombieRenderState;
import org.cneko.justarod.client.maggot.ZombieErosionAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractZombieRenderer.class)
public abstract class ZombieShakingMixin {

    @Inject(method = "isShaking(Lnet/minecraft/client/renderer/entity/state/ZombieRenderState;)Z", at = @At("HEAD"), cancellable = true)
    private void justarod$shakeWhenEaten(ZombieRenderState state, CallbackInfoReturnable<Boolean> cir) {
        if (state instanceof ZombieErosionAccess access && access.justarod$getErosion() > 0.0f) {
            cir.setReturnValue(true);
        }
    }
}
