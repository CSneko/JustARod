package org.cneko.justarod.block.body;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.cneko.justarod.body.BodyWorld;

/**
 * 会厌软骨动态闸门（位于喉咽分叉处，分隔消化道食道入口与呼吸道喉口）：
 * - 平常自然开放（OPEN = true）以保持连续呼吸通气；
 * - 宿主吞咽进食瞬间会反射性迅速盖合（OPEN = false），防止食团误入气管引起呛咳。
 */
public final class EpiglottisBlock extends Block {
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
    private static final VoxelShape Z_FLAP = Block.box(0, 0, 6, 16, 16, 10);
    private static final VoxelShape X_FLAP = Block.box(6, 0, 0, 10, 16, 16);

    public EpiglottisBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(OPEN, true).setValue(AXIS, Direction.Axis.Z));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(OPEN, AXIS);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (state.getValue(OPEN)) return Shapes.empty();
        return state.getValue(AXIS) == Direction.Axis.X ? X_FLAP : Z_FLAP;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.dimension().equals(BodyWorld.DIMENSION)) return InteractionResult.PASS;
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        return player instanceof ServerPlayer visitor && BodyWorld.inspectEpiglottis(visitor, pos)
                ? InteractionResult.SUCCESS_SERVER : InteractionResult.PASS;
    }
}
