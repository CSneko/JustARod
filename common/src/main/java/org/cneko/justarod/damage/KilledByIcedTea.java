package org.cneko.justarod.damage;

import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

// 哦哦哦哦~~~哦哦哦哦哦哦哦~~~~~
public class KilledByIcedTea extends DamageSource {
    private final @Nullable Entity attacker;

    public KilledByIcedTea(Holder<DamageType> type, @Nullable Entity attacker) {
        super(type, attacker);
        this.attacker = attacker;
    }

    public @Nullable Entity getAttacker() {
        return attacker;
    }

    @Override
    public Component getLocalizedDeathMessage(LivingEntity killed) {
        return killed.getDisplayName().copy().append("坠机了");
    }
}
