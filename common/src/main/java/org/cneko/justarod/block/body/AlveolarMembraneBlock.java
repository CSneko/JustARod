package org.cneko.justarod.block.body;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * 肺泡上皮膜（由 I 型/II 型肺泡上皮细胞与表面活性物质构成的海绵状弹性薄膜）：
 * - 表面活性物质降低表面张力并赋予肺泡柔软顺应性：踩落可减免 75% 摔落伤害，并带有柔和呼吸弹性轻弹（潜行时吸收冲击不弹起）。
 */
public final class AlveolarMembraneBlock extends Block {
    public AlveolarMembraneBlock(Properties properties) {
        super(properties);
    }

    @Override
    public void fallOn(Level level, BlockState state, BlockPos pos, Entity entity, double fallDistance) {
        entity.causeFallDamage(fallDistance, 0.25f, level.damageSources().fall());
    }

    @Override
    public void updateEntityMovementAfterFallOn(BlockGetter level, Entity entity) {
        if (entity.isSuppressingBounce()) {
            super.updateEntityMovementAfterFallOn(level, entity);
            return;
        }
        Vec3 motion = entity.getDeltaMovement();
        if (motion.y < -0.20) {
            double bounce = Math.min(0.46, -motion.y * 0.42);
            entity.setDeltaMovement(motion.x, bounce, motion.z);
        } else {
            super.updateEntityMovementAfterFallOn(level, entity);
        }
    }
}
