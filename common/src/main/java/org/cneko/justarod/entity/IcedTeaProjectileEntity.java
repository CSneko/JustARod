package org.cneko.justarod.entity;

import com.geckolib.animatable.GeoEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.util.GeckoLibUtil;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.animal.allay.Allay;
import net.minecraft.world.entity.animal.bee.Bee;
import net.minecraft.world.entity.animal.parrot.Parrot;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.enderdragon.EnderDragonPart;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.Ghast;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.cneko.justarod.item.JRItems;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

/*
So let the light guide your way~ Hold every memory as you go~
And every road you take will always lead you home~
 */
public class IcedTeaProjectileEntity extends ThrowableItemProjectile implements GeoEntity {
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    // 忽略初始碰撞的计时器
    private int ignoreCollisionTicks = 2;

    // 实体所有者构造器
    public IcedTeaProjectileEntity(EntityType<? extends ThrowableItemProjectile> entityType, Level world) {
        super(entityType, world);
    }

    // 26.x：ThrowableItemProjectile 需要显式 ItemStack 参数
    public IcedTeaProjectileEntity(Level world, @Nullable LivingEntity owner) {
        super(JREntities.ICED_TEA_PROJECTILE, Objects.requireNonNull(owner), world, ItemStack.EMPTY);
        // 将实体生成在玩家前方
        Vec3 lookVec = owner.getLookAngle();
        double offset = 0.5; // 向前偏移0.5格
        setPos(
                owner.getX() + lookVec.x * offset,
                owner.getEyeY() + lookVec.y * offset,
                owner.getZ() + lookVec.z * offset
        );
    }

    public AnimatableInstanceCache getCache() {
        return cache;
    }

    @Override
    protected Item getDefaultItem() {
        return JRItems.ICED_TEA;
    }

    // tick方法处理初始碰撞忽略
    @Override
    public void tick() {
        super.tick();
        if (ignoreCollisionTicks > 0) {
            ignoreCollisionTicks--;
        }
    }

    /**
     * 处理所有类型的碰撞（方块、实体等）。
     */
    @Override
    protected void onHit(HitResult hitResult) {
        // 忽略初始碰撞
        if (ignoreCollisionTicks > 0) return;

        super.onHit(hitResult);
        if (!level().isClientSide()) {
            // 在服务器端生成粒子效果和声音
            level().broadcastEntityEvent(this, (byte) 3);
            discard();
        }
    }

    /**
     * 处理与实体的碰撞。
     */
    @Override
    protected void onHitEntity(EntityHitResult entityHitResult) {
        // 忽略初始碰撞
        if (ignoreCollisionTicks > 0) return;

        Entity entity = entityHitResult.getEntity();
        // 兼容末影龙部件
        if (entity instanceof EnderDragonPart part) {
            entity = part.parentMob;
        }
        // 忽略投掷者
        if (Objects.equals(entity, getOwner())) return;

        // 26.x：Entity#hurt 拆分为 hurtServer/hurtClient；owner 字段为 EntityReference，用 getOwner() 拿实体
        if (level() instanceof ServerLevel serverLevel) {
            entity.hurtServer(
                    serverLevel,
                    entity.damageSources().thrown(this, this.getOwner()),
                    0.5f
            );
        }
        // 移除飞行相关效果
        if (entity instanceof LivingEntity living) {
            living.removeEffect(MobEffects.SLOW_FALLING);
            living.removeEffect(MobEffects.LEVITATION);
        }

        // 强制实体坠机
        entity.setDeltaMovement(entity.getDeltaMovement().multiply(1.0, 0.0, 1.0));
        entity.addDeltaMovement(new Vec3(0.0, -4.0, 0.0));

        // EntityMixin 使 Entity 实现 Fallible
        ((Fallible) entity).justARod$setFallenBy(this.getOwner());
    }

    @Override
    public void handleEntityEvent(byte status) {
        if (status == 3) {
            ItemParticleOption particleEffect = new ItemParticleOption(ParticleTypes.ITEM, this.getItem().getItem());
            for (int i = 0; i <= 7; i++) {
                this.level().addParticle(particleEffect, this.getX(), this.getY(), this.getZ(), 0.0, 0.0, 0.0);
            }
            this.level().playLocalSound(this.getX(), this.getY(), this.getZ(), SoundEvents.GENERIC_SPLASH, this.getSoundSource(), 1.0f, 1.0f, false);
        }
    }

    private boolean isFlying(Entity entity) {
        return switch (entity) {
            case Player player -> player.getAbilities().flying || player.isFallFlying();
            case Bat ignored -> true;
            case Parrot parrot -> !parrot.onGround();
            case Phantom ignored -> true;
            case Ghast ignored -> true;
            case Bee bee -> bee.isFlying();
            case Allay allay -> !allay.onGround();
            case EnderDragon ignored -> true;
            case WitherBoss ignored -> true;
            case Mob mob -> !mob.onGround();
            default -> false;
        };
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
