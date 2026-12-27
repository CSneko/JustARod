package org.cneko.justarod.roach;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.Endermite;
import net.minecraft.world.entity.monster.Silverfish;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/**
 * 拟除虫菊酯杀虫喷雾：锥形毒雾呛出箱内蟑螂娘并触发 0→3 级抗药基因进化！满级彻底免疫当香水回血。
 */
public class InsecticideSprayItem extends Item {

    private static final DustParticleOptions MIST = new DustParticleOptions(0xB8E05C, 1.0f);

    public InsecticideSprayItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.BREWING_STAND_BREW, SoundSource.PLAYERS, 0.9f, 1.65f);

        if (!level.isClientSide() && level instanceof ServerLevel sl) {
            Vec3 eye = player.getEyePosition();
            Vec3 look = player.getLookAngle().normalize();

            for (int i = 1; i <= 4; i++) {
                Vec3 pt = eye.add(look.scale(i * 1.05));
                sl.sendParticles(MIST, pt.x, pt.y, pt.z, 8, 0.35 + i * 0.12, 0.28 + i * 0.08, 0.35 + i * 0.12, 0.02);
            }

            AABB coneBox = player.getBoundingBox().expandTowards(look.scale(5.0)).inflate(1.8);
            Set<CockroachEntity> affected = new HashSet<>();

            for (CockroachEntity r : sl.getEntitiesOfClass(CockroachEntity.class, coneBox, CockroachEntity::isAlive)) {
                Vec3 toTarget = r.getBoundingBox().getCenter().subtract(eye);
                if (toTarget.lengthSqr() <= 4.8 * 4.8 && (toTarget.lengthSqr() < 0.8 || toTarget.normalize().dot(look) >= 0.52)) {
                    affected.add(r);
                }
            }

            // 也能把锥形范围内藏在箱子里的蟑螂娘呛出来！
            for (int d = 1; d <= 4; d++) {
                BlockPos bp = BlockPos.containing(eye.add(look.scale(d)));
                if (sl.getBlockState(bp).getBlock() instanceof ChestBlock) {
                    affected.addAll(ChestRoachController.findRoachesInChest(sl, bp));
                }
            }

            for (CockroachEntity r : affected) {
                r.onSprayedByInsecticide(player);
            }

            // 对蠹虫与末影螨也有效
            List<Silverfish> fish = sl.getEntitiesOfClass(Silverfish.class, coneBox, e -> {
                Vec3 t = e.getBoundingBox().getCenter().subtract(eye);
                return t.lengthSqr() <= 4.8 * 4.8 && (t.lengthSqr() < 0.8 || t.normalize().dot(look) >= 0.52);
            });
            for (Silverfish s : fish) {
                s.hurtServer(sl, sl.damageSources().magic(), 4.0f);
            }
            List<Endermite> mites = sl.getEntitiesOfClass(Endermite.class, coneBox, e -> {
                Vec3 t = e.getBoundingBox().getCenter().subtract(eye);
                return t.lengthSqr() <= 4.8 * 4.8 && (t.lengthSqr() < 0.8 || t.normalize().dot(look) >= 0.52);
            });
            for (Endermite m : mites) {
                m.hurtServer(sl, sl.damageSources().magic(), 4.0f);
            }

            EquipmentSlot slot = hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND;
            stack.hurtAndBreak(1, player, slot);
        }

        player.getCooldowns().addCooldown(stack, 16);
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> adder, TooltipFlag flag) {
        adder.accept(Component.translatable("item.justarod.insecticide_spray.hint").withStyle(ChatFormatting.GRAY));
        super.appendHoverText(stack, context, display, adder, flag);
    }
}
