package org.cneko.justarod.roach;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.cneko.justarod.entity.JREntities;
import org.cneko.justarod.item.JRItems;

/**
 * 飞掷出的蓝白人字拖投掷物：拍扁蟑螂娘并掉落在地面供玩家捡回。
 */
public class ThrownSlipperEntity extends ThrowableItemProjectile {

    private boolean creativeThrow = false;

    public ThrownSlipperEntity(EntityType<? extends ThrowableItemProjectile> type, Level level) {
        super(type, level);
    }

    public ThrownSlipperEntity(Level level, LivingEntity owner, ItemStack stack) {
        super(JREntities.THROWN_SLIPPER, owner, level, stack.copy());
        if (owner instanceof Player p && p.getAbilities().instabuild) {
            this.creativeThrow = true;
        }
    }

    @Override
    protected Item getDefaultItem() {
        return JRItems.Companion.getBLUE_WHITE_SLIPPER();
    }

    @Override
    public void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        if (level().isClientSide() || !(level() instanceof ServerLevel sl)) {
            return;
        }
        Entity target = result.getEntity();
        Player ownerPlayer = this.getOwner() instanceof Player p ? p : null;
        if (target instanceof CockroachEntity roach) {
            roach.onSlappedBySlipper(ownerPlayer);
        } else if (target instanceof LivingEntity living && target != this.getOwner()) {
            living.hurtServer(sl, this.damageSources().thrown(this, this.getOwner()), 2.0f);
            Vec3 knock = this.getDeltaMovement().normalize();
            living.push(knock.x * 0.45, 0.22, knock.z * 0.45);
            sl.playSound(null, living.blockPosition(), SoundEvents.SLIME_SQUISH, SoundSource.NEUTRAL, 0.9f, 1.15f);
        }
        dropRecoverableSlipper(sl, target.getX(), target.getY() + 0.35, target.getZ());
        this.discard();
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);
        if (level().isClientSide() || !(level() instanceof ServerLevel sl)) {
            return;
        }
        sl.playSound(null, blockPosition(), SoundEvents.SLIME_SQUISH, SoundSource.NEUTRAL, 0.65f, 1.25f);
        Vec3 hit = result.getLocation();
        dropRecoverableSlipper(sl, hit.x, hit.y + 0.15, hit.z);
        this.discard();
    }

    private void dropRecoverableSlipper(ServerLevel sl, double x, double y, double z) {
        if (creativeThrow) {
            return;
        }
        ItemStack dropped = this.getItem().copy();
        if (dropped.isEmpty()) {
            dropped = new ItemStack(JRItems.Companion.getBLUE_WHITE_SLIPPER());
        }
        if (dropped.isDamageableItem()) {
            dropped.setDamageValue(dropped.getDamageValue() + 1);
            if (dropped.getDamageValue() >= dropped.getMaxDamage()) {
                return;
            }
        }
        ItemEntity itemEntity = new ItemEntity(sl, x, y, z, dropped);
        itemEntity.setDefaultPickUpDelay();
        sl.addFreshEntity(itemEntity);
    }
}
