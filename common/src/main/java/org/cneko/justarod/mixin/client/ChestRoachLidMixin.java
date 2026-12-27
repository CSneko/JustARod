package org.cneko.justarod.mixin.client;

import net.minecraft.world.level.block.entity.ChestBlockEntity;
import org.cneko.justarod.client.roach.CockroachClientState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 藏有蟑螂娘的箱子保持一条微开黑缝露出触角，开箱瞬间猛弹回落。
 */
@Mixin(ChestBlockEntity.class)
public abstract class ChestRoachLidMixin {

    @Inject(method = "getOpenNess", at = @At("RETURN"), cancellable = true)
    private void justarod$roachChestLidOpenness(float partialTicks, CallbackInfoReturnable<Float> cir) {
        ChestBlockEntity self = (ChestBlockEntity) (Object) this;
        float override = CockroachClientState.getChestLidOpennessOverride(self.getLevel(), self.getBlockPos(), partialTicks);
        if (override > cir.getReturnValue()) {
            cir.setReturnValue(override);
        }
    }
}
