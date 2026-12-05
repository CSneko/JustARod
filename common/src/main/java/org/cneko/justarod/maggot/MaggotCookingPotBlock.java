package org.cneko.justarod.maggot;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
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
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.cneko.justarod.block.JRBlockEntities;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * 田园铜边活烹炖锅（敞口农夫乐事风）：
 * <ul>
 *   <li>放在营火 / 火焰 / 岩浆 / 燃烧熔炉 / 农夫乐事炉灶上方即可沸腾冒热气；</li>
 *   <li>敞口无盖设计：把活体蛆娘直接推/掉/扔进去，或潜行空手右键把身上贴着的她丢进锅里，全程可清晰看到她在热汤里发抖挣扎！</li>
 *   <li>支持右键投入最多 4 种配菜/调味料改变汤底色泽与风味（牛奶+蜂蜜可触发温馨「温泉泡澡」反转彩蛋！）。</li>
 * </ul>
 */
public class MaggotCookingPotBlock extends BaseEntityBlock {

    public static final MapCodec<MaggotCookingPotBlock> CODEC = simpleCodec(MaggotCookingPotBlock::new);

    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty HEATED = BooleanProperty.create("heated");
    public static final BooleanProperty HAS_DISH = BooleanProperty.create("has_dish");
    public static final IntegerProperty BROTH = IntegerProperty.create("broth", 0, 4);

    public static final int BROTH_CLEAR = 0;
    public static final int BROTH_MILK = 1;
    public static final int BROTH_HONEY = 2;
    public static final int BROTH_ROT = 3;
    public static final int BROTH_RICH = 4;

    private static final VoxelShape SHAPE = Block.box(2.0, 0.0, 2.0, 14.0, 10.0, 14.0);

    public MaggotCookingPotBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(HEATED, false)
                .setValue(HAS_DISH, false)
                .setValue(BROTH, BROTH_CLEAR));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, HEATED, HAS_DISH, BROTH);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        boolean heated = MaggotCookingCompat.isHeatSource(ctx.getLevel(), ctx.getClickedPos().below());
        return defaultBlockState()
                .setValue(FACING, ctx.getHorizontalDirection().getOpposite())
                .setValue(HEATED, heated);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MaggotCookingPotBlockEntity(JRBlockEntities.INSTANCE.getMAGGOT_COOKING_POT(), pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) return null;
        return createTickerHelper(type, JRBlockEntities.INSTANCE.getMAGGOT_COOKING_POT(), MaggotCookingPotBlockEntity::serverTick);
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        if (level.getBlockEntity(pos) instanceof MaggotCookingPotBlockEntity pot && !pot.getFinishedDish().isEmpty()) {
            Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, pot.takeFinishedDish());
        }
        MaggotEntity inside = MaggotCookingController.findCookingMaggotAt(level, pos);
        if (inside != null) {
            MaggotCookingController.rescueMaggot(level, inside, null, false);
        }
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                          Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof MaggotCookingPotBlockEntity pot)) {
            return InteractionResult.PASS;
        }
        // 活体碗装蛆娘交给物品自身的 useOn 处理
        if (stack.getItem() instanceof LiveMaggotBowlItem) {
            return InteractionResult.PASS;
        }

        // 1. 若已有成品待盛出，优先盛出料理
        if (!pot.getFinishedDish().isEmpty()) {
            if (!level.isClientSide()) {
                serveFinishedDish(pot, level, pos, player);
            }
            return InteractionResult.SUCCESS;
        }

        // 2. 投加调味料 / 配菜
        String seasoning = MaggotCookingCompat.identifySeasoning(stack);
        if (!seasoning.isEmpty()) {
            if (!level.isClientSide() && level instanceof ServerLevel sl) {
                MaggotEntity inside = MaggotCookingController.findCookingMaggotAt(sl, pos);
                if (inside != null) {
                    MaggotCookingController.addSeasoningToCookingMaggot(sl, inside, player, stack, seasoning);
                } else if (pot.addSeasoning(seasoning)) {
                    if (!player.getAbilities().instabuild) {
                        ItemStack rem = MaggotCookingCompat.containerRemainderForSeasoning(stack);
                        stack.shrink(1);
                        if (!rem.isEmpty() && !player.getInventory().add(rem)) {
                            player.drop(rem, false);
                        }
                    }
                    sl.playSound(null, pos, SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.7f, 1.3f);
                    sl.sendParticles(ParticleTypes.SPLASH, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5,
                            10, 0.2, 0.1, 0.2, 0.05);
                    if (player instanceof ServerPlayer sp) {
                        String tip = MaggotCookingCompat.isOnsenSeasoningCombo(pot.getSeasonings())
                                ? " §d（已调出温润牛奶甜汤——放进已驯服粉白蛆娘会触发温泉泡澡彩蛋！）" : "";
                        sp.sendOverlayMessage(Component.literal("§a已向炖锅投入「"
                                + MaggotCookingCompat.seasoningDisplayName(seasoning) + "」（"
                                + pot.getSeasonings().size() + "/" + MaggotCookingPotBlockEntity.MAX_SEASONINGS + "）" + tip));
                    }
                } else if (player instanceof ServerPlayer sp) {
                    sp.sendOverlayMessage(Component.literal("§e炖锅里的配菜已经加满啦（4/4）！现在把活体蛆娘丢进来吧~"));
                }
            }
            return InteractionResult.SUCCESS;
        }

        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof MaggotCookingPotBlockEntity pot)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide() && level instanceof ServerLevel sl) {
            // 1. 有成品 -> 盛出料理！
            if (!pot.getFinishedDish().isEmpty()) {
                serveFinishedDish(pot, level, pos, player);
                return InteractionResult.SUCCESS;
            }
            // 2. 锅里正有活体蛆娘挣扎 -> 空手紧急捞出营救！
            MaggotEntity inside = MaggotCookingController.findCookingMaggotAt(sl, pos);
            if (inside != null) {
                MaggotCookingController.rescueMaggot(sl, inside, player, true);
                return InteractionResult.SUCCESS;
            }
            // 3. 玩家身上正贴着蛆娘（非潜行也可提示；潜行由 UseBlockCallback 已优先丢入）
            List<MaggotEntity> clinging = MaggotEntity.getClingingMaggotsOn(sl, player);
            if (!clinging.isEmpty() && MaggotCookingCompat.isHeatSource(sl, pos.below())) {
                MaggotCookingController.tryStartCooking(sl, clinging.getFirst(), pos, player);
                return InteractionResult.SUCCESS;
            }
            // 4. 展示当前锅底状态提示
            if (player instanceof ServerPlayer sp) {
                boolean heated = MaggotCookingCompat.isHeatSource(sl, pos.below());
                if (!heated) {
                    sp.sendOverlayMessage(Component.literal("§e田园炖锅尚未加热：请放在营火 / 火焰 / 燃烧熔炉 / 农夫乐事炉灶上方！"));
                } else if (pot.getSeasonings().isEmpty()) {
                    sp.sendOverlayMessage(Component.literal("§6炖锅已沸腾！可直接把活体蛆娘推/掉进来、身上贴着她右键下锅，或先加蜂蜜/牛奶/蔬果调味~"));
                } else {
                    StringBuilder sb = new StringBuilder("§6炖锅已沸腾（汤底配菜：");
                    List<String> list = pot.getSeasonings();
                    for (int i = 0; i < list.size(); i++) {
                        if (i > 0) sb.append("、");
                        sb.append(MaggotCookingCompat.seasoningDisplayName(list.get(i)));
                    }
                    sb.append("）——把活体蛆娘直接丢进来吧！");
                    sp.sendOverlayMessage(Component.literal(sb.toString()));
                }
            }
        }
        return InteractionResult.SUCCESS;
    }

    private static void serveFinishedDish(MaggotCookingPotBlockEntity pot, Level level, BlockPos pos, Player player) {
        ItemStack dish = pot.takeFinishedDish();
        if (dish.isEmpty()) return;
        if (!player.getInventory().add(dish)) {
            player.drop(dish, false);
        }
        level.playSound(null, pos, SoundEvents.ARMOR_EQUIP_GENERIC.value(), SoundSource.BLOCKS, 0.7f, 1.25f);
        if (player instanceof ServerPlayer sp) {
            sp.sendOverlayMessage(Component.literal("§6端出了热腾腾的 " + dish.getHoverName().getString() + "！"));
        }
    }
}
