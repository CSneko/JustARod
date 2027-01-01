package org.cneko.justarod.roach;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 甜点粘虫板（蟑螂屋）：手持甜食右键放置诱饵，吸引野生蟑螂娘踩上来粘住扑腾；若粘住曲奇，附近绯缎会飞过来撕碎粘板救妹妹！
 */
public class RoachGlueTrapBlock extends Block {

    public static final BooleanProperty BAITED = BooleanProperty.create("baited");
    private static final VoxelShape SHAPE = Block.box(1.0, 0.0, 1.0, 15.0, 2.0, 15.0);
    private static final DustParticleOptions CRUMB_DUST = new DustParticleOptions(0xE0A050, 0.75f);

    public RoachGlueTrapBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(BAITED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BAITED);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                          Player player, InteractionHand hand, BlockHitResult hit) {
        if (!state.getValue(BAITED) && ChestRoachController.isSweetTreat(stack)) {
            if (!level.isClientSide() && level instanceof ServerLevel sl) {
                sl.setBlockAndUpdate(pos, state.setValue(BAITED, true));
                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                }
                sl.playSound(null, pos, SoundEvents.SLIME_BLOCK_PLACE, SoundSource.BLOCKS, 0.7f, 1.3f);
                sl.sendParticles(CRUMB_DUST, pos.getX() + 0.5, pos.getY() + 0.2, pos.getZ() + 0.5,
                        8, 0.22, 0.08, 0.22, 0.02);
                player.sendOverlayMessage(Component.literal("§e已在粘虫板上放好甜点诱饵！"));
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity,
                                InsideBlockEffectApplier applier, boolean isPrecise) {
        if (level.isClientSide() || !state.getValue(BAITED)) {
            return;
        }
        if (entity instanceof CockroachEntity roach && !roach.isTame()
                && !roach.isInChest() && !roach.isFlying() && !roach.isTrapped()) {
            roach.trapOnGlueBoard(pos);
        }
    }
}
