package org.cneko.justarod.block.body;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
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
 * 弹性可形变活体黏膜/内膜软壁方块：
 * - FACING 表示软壁朝腔内凸出的方向（例如东侧壁向 WEST 凸出，顶壁向 DOWN 下垂）；
 * - THICKNESS (0..4) 表示实时向腔内鼓起的厚度：0=完全扩张贴壁(2px)，4=紧致几乎合拢(15px)；
 * - 视觉模型完整饱满，碰撞箱则呈柔韧让步（避免 MC 窄缝卡顿/窒息），当玩家挤入时通过 entityInside 提供柔软阻滞并实时向两侧撑开！
 */
public final class ElasticMucosaBlock extends Block {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.FACING;
    public static final IntegerProperty THICKNESS = IntegerProperty.create("thickness", 0, 4);

    /** 0..4 档向腔内凸出的像素厚度（16px = 1 格） */
    private static final double[] DEPTH_PX = {2.0, 5.0, 9.0, 12.0, 15.0};

    private static final VoxelShape[][] VISUAL_SHAPES = new VoxelShape[6][5];
    private static final VoxelShape[][] COLLISION_SHAPES = new VoxelShape[6][5];

    static {
        for (Direction dir : Direction.values()) {
            int di = dir.get3DDataValue();
            for (int t = 0; t <= 4; t++) {
                VISUAL_SHAPES[di][t] = boxFacing(dir, DEPTH_PX[t]);
                // 柔韧软碰撞：低扩张档完全无硬卡顿，极紧档仅保留最外缘 3px 柔韧底托，让身体可以丝滑“挤开”软壁而绝不卡死
                COLLISION_SHAPES[di][t] = (t >= 4) ? boxFacing(dir, 3.0) : Shapes.empty();
            }
        }
    }

    private final boolean uterine;

    public ElasticMucosaBlock(Properties properties, boolean uterine) {
        super(properties);
        this.uterine = uterine;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.EAST).setValue(THICKNESS, 3));
    }

    public boolean isUterine() {
        return uterine;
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
            // 软肉包裹阻力：越紧(thickness越大)阻力越有贴身挤压感；真正被撑开后阻力迅速消失
            double drag = switch (thickness) {
                case 4 -> 0.52;
                case 3 -> 0.68;
                default -> 0.84;
            };
            entity.makeStuckInBlock(state, new Vec3(drag, 0.88, drag));
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.dimension().equals(BodyWorld.DIMENSION)) return InteractionResult.PASS;
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer visitor)) return InteractionResult.PASS;
        return (uterine
                ? BodyWorld.interactEndometrium(visitor, pos, ItemStack.EMPTY)
                : BodyWorld.interactElasticWall(visitor, pos, ItemStack.EMPTY))
                ? InteractionResult.SUCCESS_SERVER : InteractionResult.PASS;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                          Player player, InteractionHand hand, BlockHitResult hit) {
        if (!level.dimension().equals(BodyWorld.DIMENSION)) return InteractionResult.PASS;
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer visitor)) return InteractionResult.PASS;
        return (uterine
                ? BodyWorld.interactEndometrium(visitor, pos, stack)
                : BodyWorld.interactElasticWall(visitor, pos, stack))
                ? InteractionResult.SUCCESS_SERVER : InteractionResult.PASS;
    }

    private static VoxelShape boxFacing(Direction dir, double px) {
        return switch (dir) {
            // 向东凸出 -> 贴在西侧面 (0..px)
            case EAST -> Block.box(0, 0, 0, px, 16, 16);
            // 向西凸出 -> 贴在东侧面 (16-px..16)
            case WEST -> Block.box(16 - px, 0, 0, 16, 16, 16);
            // 向南凸出 -> 贴在北侧面 (0..px)
            case SOUTH -> Block.box(0, 0, 0, 16, 16, px);
            // 向北凸出 -> 贴在南侧面 (16-px..16)
            case NORTH -> Block.box(0, 0, 16 - px, 16, 16, 16);
            // 向下下垂 -> 贴在顶面 (16-px..16)
            case DOWN -> Block.box(0, 16 - px, 0, 16, 16, 16);
            // 向上托起 -> 贴在底面 (0..px)
            case UP -> Block.box(0, 0, 0, 16, px, 16);
        };
    }
}
