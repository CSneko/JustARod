package org.cneko.justarod.mixin.client;

import net.minecraft.client.renderer.entity.state.ZombieRenderState;
import org.cneko.justarod.client.maggot.ZombieErosionAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(ZombieRenderState.class)
public abstract class ZombieRenderStateMixin implements ZombieErosionAccess {

    @Unique
    private float justarod$erosion = 0.0f;

    @Unique
    private int justarod$maggotCount = 0;

    @Override
    public float justarod$getErosion() {
        return justarod$erosion;
    }

    @Override
    public void justarod$setErosion(float erosion) {
        this.justarod$erosion = erosion;
    }

    @Override
    public int justarod$getMaggotCount() {
        return justarod$maggotCount;
    }

    @Override
    public void justarod$setMaggotCount(int count) {
        this.justarod$maggotCount = count;
    }
}
