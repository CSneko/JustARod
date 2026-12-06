package org.cneko.justarod.block.body;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.cneko.justarod.body.BodyWorld;

/**
 * 肺泡毛细血管网（实时映射肺循环血氧饱和度 OXYGENATED 0..3）：
 * - 0 = 缺氧暗紫红（脱氧血红蛋白 Deoxyhemoglobin）
 * - 1 = 偏低氧梅红
 * - 2 = 部分氧合玫红
 * - 3 = 充分动脉化鲜红（氧合血红蛋白 Oxyhemoglobin）
 * 右键可轻抚促进肺泡-毛细血管气体交换（O₂ 弥散 / CO₂ 排出），同步恢复访客与外界宿主的氧气与精力！
 */
public final class CapillaryNetworkBlock extends Block {
    public static final IntegerProperty OXYGENATED = IntegerProperty.create("oxygenated", 0, 3);

    public CapillaryNetworkBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(OXYGENATED, 3));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(OXYGENATED);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.dimension().equals(BodyWorld.DIMENSION)) return InteractionResult.PASS;
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        return player instanceof ServerPlayer visitor && BodyWorld.interactAlveolarCapillary(visitor, pos)
                ? InteractionResult.SUCCESS_SERVER : InteractionResult.PASS;
    }
}
