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
 * 膀胱颈尿道内括约肌动态闸门：
 * - 储尿期受交感神经支配紧闭（OPEN = false），防止漏尿；
 * - 排尿反射或失禁时随逼尿肌收缩协同完全舒张大开（OPEN = true）；
 * - 访客空手右键可轻柔推开通行（在膀胱侧潜行右键可直接尝试诱发排尿冲出！）。
 */
public final class UrethralSphincterBlock extends Block {
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
    private static final VoxelShape Z_MEMBRANE = Block.box(0, 0, 5, 16, 16, 11);
    private static final VoxelShape X_MEMBRANE = Block.box(5, 0, 0, 11, 16, 16);

    public UrethralSphincterBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(OPEN, false).setValue(AXIS, Direction.Axis.Z));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(OPEN, AXIS);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (state.getValue(OPEN)) return Shapes.empty();
        return state.getValue(AXIS) == Direction.Axis.X ? X_MEMBRANE : Z_MEMBRANE;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.dimension().equals(BodyWorld.DIMENSION)) return InteractionResult.PASS;
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        return player instanceof ServerPlayer visitor && BodyWorld.interactUrethralSphincter(visitor, pos)
                ? InteractionResult.SUCCESS_SERVER : InteractionResult.PASS;
    }
}
