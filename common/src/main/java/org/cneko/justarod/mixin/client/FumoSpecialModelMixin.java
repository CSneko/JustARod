package org.cneko.justarod.mixin.client;

import com.mojang.serialization.MapCodec;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.client.renderer.special.SpecialModelRenderers;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ExtraCodecs;
import org.cneko.justarod.client.renderer.empathy.FumoDollSpecialRenderer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SpecialModelRenderers.class)
public abstract class FumoSpecialModelMixin {
    @Shadow @Final private static ExtraCodecs.LateBoundIdMapper<Identifier, MapCodec<? extends SpecialModelRenderer.Unbaked<?>>> ID_MAPPER;

    @Inject(method = "bootstrap", at = @At("TAIL"))
    private static void justarod$registerFumo(CallbackInfo ci) {
        ID_MAPPER.put(FumoDollSpecialRenderer.ID, FumoDollSpecialRenderer.Unbaked.CODEC);
        ID_MAPPER.put(org.cneko.justarod.client.disassembly.DetachedPartSpecialRenderer.ID,
                org.cneko.justarod.client.disassembly.DetachedPartSpecialRenderer.Unbaked.CODEC);
        ID_MAPPER.put(org.cneko.justarod.client.maggot.MaggotDishSpecialRenderer.ID,
                org.cneko.justarod.client.maggot.MaggotDishSpecialRenderer.Unbaked.CODEC);
    }
}
