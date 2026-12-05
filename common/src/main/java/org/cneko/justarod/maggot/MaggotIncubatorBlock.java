package org.cneko.justarod.maggot;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.cneko.justarod.block.JRBlockEntities;
import org.cneko.justarod.item.JRItems;
import org.jetbrains.annotations.Nullable;

/**
 * 蛆娘恒温生态培养箱方块：透明暖灯饲养箱，放入「无菌粉白蛆卵」即可培育干干净净的人工粉白蛆娘。
 */
public class MaggotIncubatorBlock extends BaseEntityBlock {

    public static final MapCodec<MaggotIncubatorBlock> CODEC = simpleCodec(MaggotIncubatorBlock::new);
    public static final BooleanProperty INCUBATING = BooleanProperty.create("incubating");

    public MaggotIncubatorBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(INCUBATING, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(INCUBATING);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MaggotIncubatorBlockEntity(JRBlockEntities.INSTANCE.getMAGGOT_INCUBATOR(), pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) return null;
        return createTickerHelper(type, JRBlockEntities.INSTANCE.getMAGGOT_INCUBATOR(), MaggotIncubatorBlockEntity::serverTick);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                          Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof MaggotIncubatorBlockEntity be)) {
            return InteractionResult.PASS;
        }

        // 1. 放入无菌粉白蛆卵
        if (stack.is(JRItems.Companion.getMAGGOT_EGG())) {
            if (!level.isClientSide()) {
                if (be.insertEgg(player)) {
                    if (!player.getAbilities().instabuild) stack.shrink(1);
                    level.playSound(null, pos, SoundEvents.SLIME_SQUISH_SMALL, SoundSource.BLOCKS, 0.7f, 1.3f);
                    if (player instanceof ServerPlayer sp) {
                        sp.sendOverlayMessage(Component.literal("§d已放入无菌粉白蛆卵！恒温暖灯已开启，投喂糖/蜂蜜/营养凝胶可加速孵化~"));
                    }
                } else if (player instanceof ServerPlayer sp) {
                    sp.sendOverlayMessage(Component.literal("§e培养箱里已经有一颗正在孵化的粉白蛆卵啦（当前进度 §a" + be.getProgressPercent() + "%§e）"));
                }
            }
            return InteractionResult.SUCCESS;
        }

        // 2. 投喂营养物加速孵化
        int boost = nutrientBoostFor(stack);
        if (boost > 0 && be.hasEgg()) {
            if (!level.isClientSide()) {
                if (!player.getAbilities().instabuild) {
                    boolean honey = stack.is(Items.HONEY_BOTTLE);
                    stack.shrink(1);
                    if (honey) {
                        ItemStack bottle = new ItemStack(Items.GLASS_BOTTLE);
                        if (!player.getInventory().add(bottle)) {
                            player.drop(bottle, false);
                        }
                    }
                }
                level.playSound(null, pos, SoundEvents.GENERIC_EAT.value(), SoundSource.BLOCKS, 0.6f, 1.4f);
                boolean isRotten = stack.is(Items.ROTTEN_FLESH);
                if (isRotten) {
                    be.markContaminated();
                }
                be.boostIncubation(boost, player);
                if (be.hasEgg() && player instanceof ServerPlayer sp) {
                    sp.sendOverlayMessage(Component.literal(isRotten
                            ? "§e你偷偷往无菌培养箱塞进腐肉……培养基滋生了杂菌，但蛆卵兴奋得直冒粉泡（进度 §a" + be.getProgressPercent() + "%§e）！"
                            : "§d向培养箱投入了营养甜食，孵化进度提升至 §a" + be.getProgressPercent() + "%§d！"));
                }
            }
            return InteractionResult.SUCCESS;
        }

        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof MaggotIncubatorBlockEntity be
                && player instanceof ServerPlayer sp) {
            if (be.hasEgg()) {
                sp.sendOverlayMessage(Component.literal("§d恒温培养箱正在孵化人工粉白蛆娘……当前进度 §a" + be.getProgressPercent() + "%"));
            } else {
                sp.sendOverlayMessage(Component.literal("§7恒温培养箱空置中：右键放入「无菌粉白蛆卵」即可培育粉白蛆娘~"));
            }
        }
        return InteractionResult.SUCCESS;
    }

    private static int nutrientBoostFor(ItemStack stack) {
        if (stack.is(JRItems.Companion.getMAGGOT_NUTRIENT_GEL())) return 260;
        if (stack.is(Items.ROTTEN_FLESH)) return 240;
        if (stack.is(Items.HONEY_BOTTLE)) return 220;
        if (stack.is(Items.SUGAR) || stack.is(Items.SWEET_BERRIES) || stack.is(Items.GLOW_BERRIES)) return 140;
        return 0;
    }
}
