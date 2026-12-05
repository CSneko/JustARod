package org.cneko.justarod.block.body;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.cneko.justarod.body.BodyWorld;

/**
 * 阴道敏感区组织方块（前壁 1/3 处 G 点海绵体隆起 & 前穹窿 A 点）：
 * 具有 0..3 级充血发光状态（AROUSAL），支持空手或手持末地烛/道具右键互动。
 */
public final class SensitiveSpotBlock extends Block {
    public static final IntegerProperty AROUSAL = IntegerProperty.create("arousal", 0, 3);

    public SensitiveSpotBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(AROUSAL, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AROUSAL);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.dimension().equals(BodyWorld.DIMENSION)) return InteractionResult.PASS;
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        return player instanceof ServerPlayer visitor && BodyWorld.interactSensitiveSpot(visitor, pos, ItemStack.EMPTY)
                ? InteractionResult.SUCCESS_SERVER : InteractionResult.PASS;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                          Player player, InteractionHand hand, BlockHitResult hit) {
        if (!level.dimension().equals(BodyWorld.DIMENSION)) return InteractionResult.PASS;
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        return player instanceof ServerPlayer visitor && BodyWorld.interactSensitiveSpot(visitor, pos, stack)
                ? InteractionResult.SUCCESS_SERVER : InteractionResult.PASS;
    }
}
