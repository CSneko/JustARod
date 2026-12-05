package org.cneko.justarod.maggot;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.cneko.justarod.effect.JREffects;
import org.cneko.justarod.item.JRItems;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * 豪华蛆娘盛宴拼盘方块（农夫乐事风可放置餐桌大菜 · 联机「开桌四连抽」）：
 * <ul>
 *   <li>摆在餐桌上供多人联机一起挖着吃，共 4 份，每挖一勺现场独立抽卡一次（R / SR / SSR / UR / 暗黑歪卡）；</li>
 *   <li>每份赋予 4~15 分钟长效盛宴增益，并当场触发随机盲盒词条与光柱播报；</li>
 *   <li>吃光后剩下空木盘，右键即可收回木碗。</li>
 * </ul>
 */
public class MaggotFeastPlatterBlock extends Block {

    public static final MapCodec<MaggotFeastPlatterBlock> CODEC = simpleCodec(MaggotFeastPlatterBlock::new);
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final IntegerProperty SERVINGS = IntegerProperty.create("servings", 0, 4);

    private static final VoxelShape SHAPE_EMPTY = Block.box(1.0, 0.0, 1.0, 15.0, 2.0, 15.0);
    private static final VoxelShape SHAPE_FULL = Block.box(1.0, 0.0, 1.0, 15.0, 8.0, 15.0);

    public MaggotFeastPlatterBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(SERVINGS, 4));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, SERVINGS);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState()
                .setValue(FACING, ctx.getHorizontalDirection().getOpposite())
                .setValue(SERVINGS, 4);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(SERVINGS) == 0 ? SHAPE_EMPTY : SHAPE_FULL;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hit) {
        int servings = state.getValue(SERVINGS);
        if (servings <= 0) {
            if (!level.isClientSide()) {
                level.removeBlock(pos, false);
                ItemStack bowl = new ItemStack(Items.BOWL);
                if (!player.getInventory().add(bowl)) {
                    player.drop(bowl, false);
                }
                level.playSound(null, pos, SoundEvents.WOOD_BREAK, SoundSource.BLOCKS, 0.6f, 1.2f);
            }
            return InteractionResult.SUCCESS;
        }

        if (!level.isClientSide() && level instanceof ServerLevel sl) {
            // 始终允许参与「开桌四连抽」（即使饱食度已满也能挖一勺盲盒！）
            player.getFoodData().eat(10, 1.0f);

            // 现场单抽一次盲盒品质与趣味词条！
            MaggotCulinaryGacha.Rarity rarity = MaggotCulinaryGacha.rollRarity(
                    sl.getRandom(), player.getUUID(), false, 100,
                    MaggotEntity.FLAVOR_HONEY, MaggotEntity.STOMACH_SWEET_PINK,
                    List.of("honey", "milk"), MaggotDishItem.METHOD_SIMMER);
            List<MaggotCulinaryGacha.Trait> traits = MaggotCulinaryGacha.rollTraits(
                    sl.getRandom(), rarity, MaggotEntity.FLAVOR_HONEY, MaggotDishItem.METHOD_SIMMER, false);

            int baseDur = Math.round(4800 * rarity.durationMultiplier); // 4~15 分钟长效盛宴 Buff
            int amp = (rarity == MaggotCulinaryGacha.Rarity.UR) ? 2 : (rarity == MaggotCulinaryGacha.Rarity.SSR ? 1 : 0);
            player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, Math.round(1600 * rarity.durationMultiplier), Math.min(2, amp + 1)));
            player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, baseDur, Math.min(3, amp + 1)));
            player.addEffect(new MobEffectInstance(MobEffects.STRENGTH, baseDur, amp));
            player.addEffect(new MobEffectInstance(JREffects.Companion.getWARM_BELLY_EFFECT(), baseDur, 0));

            ItemStack previewDish = new ItemStack(JRItems.Companion.getMAGGOT_SIMMER_SOUP());
            MaggotCulinaryGacha.applyGachaToDish(previewDish, rarity, traits);
            MaggotCulinaryGacha.playOpenPotReveal(sl, pos, rarity, previewDish, player);
            String traitNotes = MaggotCulinaryGacha.applyTraitsOnConsume(sl, player, traits);

            int next = servings - 1;
            sl.setBlock(pos, state.setValue(SERVINGS, next), Block.UPDATE_ALL);
            sl.playSound(null, pos, SoundEvents.GENERIC_EAT.value(), SoundSource.PLAYERS, 0.85f, 1.15f);

            if (player instanceof ServerPlayer sp) {
                String remain = next > 0 ? "（盘中剩余 " + next + "/4 份）" : "（光盘行动！空盘右键收回木碗）";
                sp.sendOverlayMessage(Component.literal("§6🍽 餐桌盲盒单抽：" + rarity.formattedTag() + " §f" + remain));
                if (!traitNotes.isEmpty()) {
                    sp.sendSystemMessage(Component.literal("§6[豪华蛆娘盛宴] " + rarity.formattedTag() + " §f词条触发：" + traitNotes));
                }
            }
        }
        return InteractionResult.SUCCESS;
    }
}
