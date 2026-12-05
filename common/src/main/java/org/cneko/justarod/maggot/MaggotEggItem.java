package org.cneko.justarod.maggot;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import org.cneko.justarod.entity.JREntities;
import org.cneko.justarod.sound.JRSounds;

/**
 * 无菌粉白蛆卵：
 * <ul>
 *   <li>右键「蛆娘恒温培养箱」放入温箱孵化（推荐，出生即驯服且自带全套仪式感）；</li>
 *   <li>潜行对着普通地面右键也可直接就地孵出一只干净的人工粉白蛆娘。</li>
 * </ul>
 */
public class MaggotEggItem extends Item {

    private static final DustParticleOptions PINK_DUST = new DustParticleOptions(0xFFA8CC, 0.9f);

    public MaggotEggItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        BlockPos clicked = ctx.getClickedPos();
        if (level.getBlockState(clicked).getBlock() instanceof MaggotIncubatorBlock) {
            return InteractionResult.PASS; // 交给培养箱 useItemOn 处理
        }
        var player = ctx.getPlayer();
        if (player == null) return InteractionResult.PASS;
        if (!player.isCrouching()) {
            if (!level.isClientSide() && player instanceof ServerPlayer sp) {
                sp.sendOverlayMessage(Component.literal("§d提示：放入「蛆娘恒温培养箱」可培育已驯服粉白蛆娘；潜行右键地面可直接就地孵化~"));
            }
            return InteractionResult.SUCCESS;
        }
        if (level instanceof ServerLevel sl) {
            BlockPos spawnPos = clicked.relative(ctx.getClickedFace());
            MaggotEntity maggot = JREntities.MAGGOT.create(sl, EntitySpawnReason.SPAWN_ITEM_USE);
            if (maggot != null) {
                maggot.configureAsArtificial();
                maggot.setPos(spawnPos.getX() + 0.5, spawnPos.getY() + 0.05, spawnPos.getZ() + 0.5);
                maggot.playTransientPose(MaggotPoseState.HAPPY, 44);
                sl.addFreshEntity(maggot);
                if (!player.getAbilities().instabuild) {
                    ctx.getItemInHand().shrink(1);
                }
                sl.playSound(null, spawnPos, JRSounds.MAGGOT_PURE_CHIME, SoundSource.NEUTRAL, 0.7f, 1.3f);
                sl.playSound(null, spawnPos, SoundEvents.SLIME_SQUISH_SMALL, SoundSource.NEUTRAL, 0.7f, 1.3f);
                sl.sendParticles(PINK_DUST, spawnPos.getX() + 0.5, spawnPos.getY() + 0.6, spawnPos.getZ() + 0.5,
                        16, 0.35, 0.3, 0.35, 0.03);
                if (player instanceof ServerPlayer sp) {
                    sp.sendOverlayMessage(Component.literal("§d啵！一颗无菌粉白蛆卵就地孵出了粉白蛆娘~ 喂点甜食即可驯服！"));
                }
            }
        }
        return InteractionResult.SUCCESS;
    }
}
