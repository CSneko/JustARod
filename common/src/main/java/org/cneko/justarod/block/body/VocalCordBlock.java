package org.cneko.justarod.block.body;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.cneko.justarod.body.BodyWorld;
import org.cneko.justarod.sound.JRSounds;

/**
 * 喉部真声带韧带组织（带 VIBRATING 共鸣态）：
 * - 在体内维度右键轻拨可令声带振动发声，向外界宿主传递喉间酥痒共鸣，并在过度刺激时诱发保护性咳嗽；
 * - 带回主世界后也可右键拨动发出温润的声带共鸣音阶！
 */
public final class VocalCordBlock extends Block {
    public static final BooleanProperty VIBRATING = BooleanProperty.create("vibrating");

    public VocalCordBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(VIBRATING, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(VIBRATING);
    }

    public static void vibrate(ServerLevel level, BlockPos pos, BlockState state, float pitch) {
        if (!state.is(state.getBlock())) return;
        if (!state.getValue(VIBRATING)) {
            level.setBlock(pos, state.setValue(VIBRATING, true), Block.UPDATE_ALL);
        }
        level.scheduleTick(pos, state.getBlock(), 14);
        level.playSound(null, pos, JRSounds.BODY_VOCAL_HUM, SoundSource.AMBIENT, 0.72f, pitch);
        level.sendParticles(ParticleTypes.NOTE,
                pos.getX() + 0.5, pos.getY() + 0.85, pos.getZ() + 0.5,
                2, 0.25, 0.2, 0.25, 0.15);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(VIBRATING)) {
            level.setBlock(pos, state.setValue(VIBRATING, false), Block.UPDATE_ALL);
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (level instanceof ServerLevel sl && player instanceof ServerPlayer sp) {
            if (level.dimension().equals(BodyWorld.DIMENSION) && BodyWorld.interactVocalCord(sp, pos)) {
                return InteractionResult.SUCCESS_SERVER;
            }
            float pitch = 0.80f + ((Math.floorMod(pos.getX() + pos.getY() + pos.getZ(), 7)) * 0.08f);
            vibrate(sl, pos, state, pitch);
            return InteractionResult.SUCCESS_SERVER;
        }
        return InteractionResult.PASS;
    }
}
