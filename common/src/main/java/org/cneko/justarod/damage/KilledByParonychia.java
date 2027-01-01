package org.cneko.justarod.damage;

import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

public class KilledByParonychia extends DamageSource {
    public KilledByParonychia(Holder<DamageType> type, @Nullable Entity entity) {
        super(type, entity);
    }

    @Override
    public Component getLocalizedDeathMessage(LivingEntity killed) {
        return Component.translatable("death.attack.paronychia", killed.getDisplayName());
    }
}
