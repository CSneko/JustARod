package org.cneko.justarod.item;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/*
啊~♡ 主人别打了喵~
 */
public class WhipItem extends Item {

    public WhipItem(Properties properties) {
        super(properties.stacksTo(1).durability(1000));
    }

    // 26.x：hurtEnemy 返回 void
    @Override
    public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        // 左键普通攻击：主目标满伤（4点），其他目标半伤（2点）
        applyWhipEffect(attacker, 4.0, 0.4, 40, 1, 2.0f, false);
        super.hurtEnemy(stack, target, attacker);
    }

    @Override
    public void inventoryTick(
            ItemStack stack,
            ServerLevel world,
            Entity entity,
            EquipmentSlot slot
    ) {
        super.inventoryTick(stack, world, entity, slot);
        boolean selected = slot == EquipmentSlot.MAINHAND;

        if (selected && entity instanceof Player player
                && player.isUsingItem() && player.getUseItem() == stack) {
            int useTicks = player.getUseItemRemainingTicks();
            double chargeRatio = Math.min((double) (getUseDuration(stack, player) - useTicks) / getUseDuration(stack, player), 1.0);

            int particleCount = (int) (2 + 4 * chargeRatio);
            double yawRad = Math.toRadians(player.getYRot());

            for (int i = 0; i < particleCount; i++) {
                double offsetX = (-0.5 + Math.random()) * 0.3;
                double offsetY = (-0.5 + Math.random()) * 0.3;
                double offsetZ = (-0.5 + Math.random()) * 0.3;

                double x = player.getX() - Math.sin(yawRad) * 0.5 + offsetX;
                double y = player.getEyeY() - 0.3 + offsetY;
                double z = player.getZ() + Math.cos(yawRad) * 0.5 + offsetZ;

                // 26.x：DustParticleOptions 改用打包 int 颜色（ARGB）
                float r = 0.2f * (float) (1 - chargeRatio);
                float g = 0.6f * (float) (1 - chargeRatio);
                float b = (float) (0.5 + 0.5 * chargeRatio);
                float size = 0.1f + 0.2f * (float) chargeRatio;
                int color = (255 << 24) | ((int) (r * 255) << 16) | ((int) (g * 255) << 8) | (int) (b * 255);

                world.sendParticles(
                        new DustParticleOptions(color, size),
                        x, y, z,
                        1,
                        0.0, 0.02, 0.0,
                        0.0
                );
            }
        }
    }

    @Override
    public InteractionResult use(Level world, Player user, InteractionHand hand) {
        user.startUsingItem(hand);
        return InteractionResult.CONSUME;
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level world, LivingEntity user) {
        return stack;
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return ItemUseAnimation.BOW;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) {
        return 30;
    }

    @Override
    public boolean releaseUsing(ItemStack stack, Level world, LivingEntity user, int remainingUseTicks) {
        if (!(user instanceof Player player)) return false;

        int chargedTicks = getUseDuration(stack, player) - remainingUseTicks;
        double chargeRatio = Math.min(chargedTicks / (double) getUseDuration(stack, player), 1.0);

        double range = 4.0 + 4.0 * chargeRatio;
        double knockback = 0.4 + 0.6 * chargeRatio;
        int duration = 40 + (int) (20 * chargeRatio);

        // 伤害随蓄力增加：4.0 ~ 8.0
        float damage = (float) (4.0 + 4.0 * chargeRatio);

        applyWhipEffect(player, range, knockback, duration, 2, damage, true);

        world.playSound(null, player.blockPosition(), SoundEvents.FISHING_BOBBER_RETRIEVE, SoundSource.PLAYERS, 1.0f, 0.8f + 0.4f * (float) chargeRatio);
        world.playSound(null, player.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.8f, 1.0f);

        stack.hurtAndBreak(2 + (int) (chargeRatio * 2), player, EquipmentSlot.MAINHAND);
        return true;
    }

    private void applyWhipEffect(
            LivingEntity attacker,
            double range,
            double knockbackStrength,
            int slownessDuration,
            int slownessLevel,
            float damage,
            boolean charged
    ) {
        Level world = attacker.level();
        double angleRange = Math.toRadians(60.0);
        double attackerYaw = Math.toRadians(attacker.getYRot());

        ParticleOptions arcParticle = charged ? ParticleTypes.ELECTRIC_SPARK : ParticleTypes.SWEEP_ATTACK;
        spawnWhipArcParticles(world, attacker, range, angleRange, arcParticle);

        List<LivingEntity> entities = world.getEntitiesOfClass(
                LivingEntity.class,
                attacker.getBoundingBox().inflate(range),
                it -> it != attacker && attacker.closerThan(it, range)
        );

        for (LivingEntity entity : entities) {
            Vec3 directionToEntity = entity.position().subtract(attacker.position()).normalize();
            Vec3 attackerLookVec = new Vec3(-Math.sin(attackerYaw), 0.0, Math.cos(attackerYaw));
            double dot = attackerLookVec.dot(directionToEntity);
            double angle = Math.acos(Math.clamp(dot, -1.0, 1.0));

            if (angle <= angleRange / 2) {
                world.addParticle(ParticleTypes.CRIT, entity.getX(), entity.getEyeY(), entity.getZ(), 0.0, 0.0, 0.0);

                entity.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, slownessDuration, slownessLevel));
                entity.addDeltaMovement(new Vec3(-Math.sin(attackerYaw) * knockbackStrength, 0.1, Math.cos(attackerYaw) * knockbackStrength));

                hitTarget(attacker, entity, damage);
            }
        }
    }

    protected void hitTarget(LivingEntity attacker, LivingEntity target, float amount) {
        DamageSource damageSource = attacker.damageSources().mobAttack(attacker);
        target.hurt(damageSource, amount);
    }

    private void spawnWhipArcParticles(Level world, LivingEntity attacker, double range, double angleRange, ParticleOptions particle) {
        double yawRad = Math.toRadians(attacker.getYRot());
        int steps = 10;
        int arcSteps = 6;

        for (int r = 1; r <= steps; r++) {
            double radius = (r / (double) steps) * range;
            for (int a = -arcSteps; a <= arcSteps; a++) {
                double angleOffset = (a / (double) arcSteps) * (angleRange / 2);
                double x = attacker.getX() - Math.sin(yawRad + angleOffset) * radius;
                double z = attacker.getZ() + Math.cos(yawRad + angleOffset) * radius;
                double y = attacker.getEyeY() - 0.3;

                world.addParticle(particle, x, y, z, 0.0, 0.0, 0.0);
            }
        }
    }
}
