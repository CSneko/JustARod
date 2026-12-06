package org.cneko.justarod.block.body;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.cneko.justarod.body.BodyWorld;

/**
 * 膀胱与尿道「弹性移行上皮皱襞（Elastic Urothelium）」动态可形变方块：
 * - FACING 表示皱襞朝腔内凸出的方向；
 * - THICKNESS (0..4) 实时映射膀胱充盈舒展与逼尿肌收缩厚度：
 *   - 0 = 高度充盈平坦舒展 / 排尿时尿道大开 (2px)
 *   - 4 = 空虚折叠或强力逼尿肌挤压收缩态 (15px)
 * 视觉上完整呈现皱襞折叠与动态收缩挤压，碰撞箱柔和让步防卡顿窒息。
 */
public final class ElasticUrotheliumBlock extends Block {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.FACING;
    public static final IntegerProperty THICKNESS = IntegerProperty.create("thickness", 0, 4);

    private static final double[] DEPTH_PX = {2.0, 5.0, 9.0, 12.0, 15.0};
    private static final VoxelShape[][] VISUAL_SHAPES = new VoxelShape[6][5];
    private static final VoxelShape[][] COLLISION_SHAPES = new VoxelShape[6][5];

    static {
        for (Direction dir : Direction.values()) {
            int di = dir.get3DDataValue();
            for (int t = 0; t <= 4; t++) {
                VISUAL_SHAPES[di][t] = boxFacing(dir, DEPTH_PX[t]);
                COLLISION_SHAPES[di][t] = (t >= 4) ? boxFacing(dir, 3.0) : Shapes.empty();
            }
        }
    }

    public ElasticUrotheliumBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.EAST).setValue(THICKNESS, 3));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, THICKNESS);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return VISUAL_SHAPES[state.getValue(FACING).get3DDataValue()][state.getValue(THICKNESS)];
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return COLLISION_SHAPES[state.getValue(FACING).get3DDataValue()][state.getValue(THICKNESS)];
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity,
                                InsideBlockEffectApplier effectApplier, boolean isPrecise) {
        int thickness = state.getValue(THICKNESS);
        if (thickness >= 2) {
            double drag = switch (thickness) {
                case 4 -> 0.56;
                case 3 -> 0.72;
                default -> 0.86;
            };
            entity.makeStuckInBlock(state, new Vec3(drag, 0.90, drag));
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.dimension().equals(BodyWorld.DIMENSION)) return InteractionResult.PASS;
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        return player instanceof ServerPlayer visitor && BodyWorld.interactDetrusor(visitor, pos)
                ? InteractionResult.SUCCESS_SERVER : InteractionResult.PASS;
    }

    private static VoxelShape boxFacing(Direction dir, double px) {
        return switch (dir) {
            case EAST -> Block.box(0, 0, 0, px, 16, 16);
            case WEST -> Block.box(16 - px, 0, 0, 16, 16, 16);
            case SOUTH -> Block.box(0, 0, 0, 16, 16, px);
            case NORTH -> Block.box(0, 0, 16 - px, 16, 16, 16);
            case DOWN -> Block.box(0, 16 - px, 0, 16, 16, 16);
            case UP -> Block.box(0, 0, 0, 16, px, 16);
        };
    }
}
