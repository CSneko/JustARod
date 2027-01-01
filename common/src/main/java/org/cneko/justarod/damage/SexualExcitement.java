package org.cneko.justarod.damage;

import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

/*
事实上想要被爽死其实没那么容易的，毕竟这个快感是让大脑兴奋，很难造成实际的伤害（也不排除过于兴奋的可能性）
 */

/*
 emmm 有心血管疾病的话更容易死的
 虽然你没有...对吧...?
 */
public class SexualExcitement extends DamageSource {
    public SexualExcitement(Holder<DamageType> type, @Nullable Entity attacker) {
        super(type, attacker);
    }

    @Override
    public Component getLocalizedDeathMessage(LivingEntity killed) {
        return Component.translatable("death.attack.sexual_excitement", killed.getDisplayName());
    }
}
