package org.cneko.justarod.damage;

import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

// 奇怪の名字
public class KilledByGrass extends DamageSource {
    private final @Nullable Entity attacker;

    public KilledByGrass(Holder<DamageType> type, @Nullable Entity attacker) {
        super(type, attacker);
        this.attacker = attacker;
    }

    public @Nullable Entity getAttacker() {
        return attacker;
    }

    // 26.x：getLocalizedDeathMessage 参数非空
    @Override
    public Component getLocalizedDeathMessage(LivingEntity killed) {
        return Component.translatable("death.attack.grass", killed.getDisplayName(), attacker != null ? attacker.getDisplayName() : Component.empty());
    }
}
