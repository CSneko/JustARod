package org.cneko.justarod.maggot;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.cneko.justarod.block.JRBlockEntities;
import org.cneko.justarod.energy.JREnergyBridge;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * 生物凝胶蓄电舱方块：
 * <ul>
 *   <li>手持任意电动末地烛 / 随身蓄电舱 / 外部科技模组带电物品右键 → 插入顶部充电座可视化快充；</li>
 *   <li>空手右键 → 取出已插物品，或查看精确电量仪表盘；</li>
 *   <li>潜行空手摸高电量蓄电舱 → 触发酥麻静电彩蛋；</li>
 *   <li>挖掘后保留内部 FE 电量，且支持比较器输出 0~15 级电量红石信号。</li>
 * </ul>
 */
public class MaggotEnergyCellBlock extends BaseEntityBlock {

    public static final MapCodec<MaggotEnergyCellBlock> CODEC = simpleCodec(MaggotEnergyCellBlock::new);
    public static final IntegerProperty FILL_LEVEL = IntegerProperty.create("fill_level", 0, 4);

    private static final VoxelShape SHAPE = Block.box(1.5, 0.0, 1.5, 14.5, 16.0, 14.5);

    public MaggotEnergyCellBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FILL_LEVEL, 0));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FILL_LEVEL);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MaggotEnergyCellBlockEntity(JRBlockEntities.INSTANCE.getMAGGOT_ENERGY_CELL(), pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) return null;
        return createTickerHelper(type, JRBlockEntities.INSTANCE.getMAGGOT_ENERGY_CELL(), MaggotEnergyCellBlockEntity::serverTick);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof MaggotEnergyCellBlockEntity be) {
            long stored = MaggotEnergyCellBlockItem.getStoredEnergy(stack);
            if (stored > 0L) {
                be.setEnergyDirect(stored);
                be.onEnergyCommitted();
                be.syncNow();
            }
        }
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        List<ItemStack> drops = super.getDrops(state, params);
        BlockEntity be = params.getOptionalParameter(LootContextParams.BLOCK_ENTITY);
        if (be instanceof MaggotEnergyCellBlockEntity cell && cell.getEnergy() > 0L) {
            for (ItemStack drop : drops) {
                if (drop.getItem() instanceof MaggotEnergyCellBlockItem) {
                    MaggotEnergyCellBlockItem.setStoredEnergy(drop, cell.getEnergy());
                }
            }
        }
        return drops;
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, net.minecraft.core.Direction side) {
        if (level.getBlockEntity(pos) instanceof MaggotEnergyCellBlockEntity be) {
            return be.getComparatorSignal();
        }
        return 0;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                          Player player, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (player.isShiftKeyDown()) return InteractionResult.PASS;
        if (!(level.getBlockEntity(pos) instanceof MaggotEnergyCellBlockEntity be)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide()) {
            player.openMenu(be);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof MaggotEnergyCellBlockEntity be)) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide()) return InteractionResult.SUCCESS;

        // 潜行空手摸高电量蓄电舱 -> 酥麻静电小彩蛋
        if (player.isShiftKeyDown() && be.getFillPercent() >= 20 && level instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                    pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5,
                    10, 0.35, 0.35, 0.35, 0.08);
            sl.playSound(null, pos, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.BLOCKS, 0.18f, 2.0f);
            if (player instanceof ServerPlayer sp) {
                sp.sendOverlayMessage(Component.literal(
                        "§d⚡ 噼啪！指尖被生物凝胶静电轻轻麻了一下~ §b["
                                + JREnergyBridge.formatEnergy(be.getEnergy()) + " / "
                                + JREnergyBridge.formatEnergy(MaggotEnergyCellBlockEntity.CAPACITY)
                                + " FE · " + be.getFillPercent() + "%]"));
            }
            return InteractionResult.SUCCESS;
        }

        // 普通右键打开生物凝胶蓄电舱充电 UI
        player.openMenu(be);
        return InteractionResult.SUCCESS;
    }
}
