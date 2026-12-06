package org.cneko.justarod.block.body;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.cneko.justarod.body.BodyWorld;

/**
 * 膀胱逼尿肌与膀胱三角组织（三层交错平滑肌）：
 * - 普通右键：轻抚安抚逼尿肌，缓解急迫性痉挛与宿主尿道/前列腺不适；
 * - 潜行右键：刺激膀胱三角牵张感受器，诱发「排尿反射」（若膀胱内已有足够尿量，将直接启动动态排尿收缩波！）。
 */
public final class DetrusorMuscleBlock extends Block {
    public DetrusorMuscleBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.dimension().equals(BodyWorld.DIMENSION)) return InteractionResult.PASS;
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        return player instanceof ServerPlayer visitor && BodyWorld.interactDetrusor(visitor, pos)
                ? InteractionResult.SUCCESS_SERVER : InteractionResult.PASS;
    }
}
