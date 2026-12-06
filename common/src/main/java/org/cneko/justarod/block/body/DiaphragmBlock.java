package org.cneko.justarod.block.body;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.cneko.justarod.body.BodyWorld;

/**
 * 膈肌穹窿组织（分隔胸腔与腹腔的主要呼吸肌）：
 * - 吸气时收缩下移拉大胸腔容积，呼气时弹性回缩；
 * - 轻挠/右键膈肌或重踏其上会诱发「膈肌痉挛（打嗝反射 Hiccup）」！
 */
public final class DiaphragmBlock extends Block {
    public DiaphragmBlock(Properties properties) {
        super(properties);
    }

    @Override
    public void fallOn(Level level, BlockState state, BlockPos pos, Entity entity, double fallDistance) {
        entity.causeFallDamage(fallDistance, 0.5f, level.damageSources().fall());
        if (!level.isClientSide() && fallDistance >= 2.2 && level.dimension().equals(BodyWorld.DIMENSION)
                && entity instanceof ServerPlayer visitor) {
            BodyWorld.interactDiaphragm(visitor, pos);
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.dimension().equals(BodyWorld.DIMENSION)) return InteractionResult.PASS;
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        return player instanceof ServerPlayer visitor && BodyWorld.interactDiaphragm(visitor, pos)
                ? InteractionResult.SUCCESS_SERVER : InteractionResult.PASS;
    }
}
