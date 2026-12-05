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
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.cneko.justarod.block.JRBlockEntities;
import org.cneko.justarod.entity.JREntities;
import org.cneko.justarod.item.JRItems;
import org.cneko.justarod.sound.JRSounds;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * 多方块蛆团温差反应堆核心方块：
 * <ul>
 *   <li>作为 3×3 小型舱或 5×5 大型巨缸的底部中心控制器；</li>
 *   <li>手持「活体碗装蛆娘」或「无菌粉白蛆卵」右键 → 直接在玻璃反应舱内部释放真实活体 {@link MaggotEntity}！</li>
 *   <li>手持腐肉 / 甜食 / 营养凝胶 / 发光浆果右键 → 投入代谢底物（也支持直接把食物丢进玻璃舱或漏斗自动投料）；</li>
 *   <li>空手右键 → 立即检测多方块结构（未成型时亮起 3D 粒子搭建轮廓，成型后显示完整热力学与 FE/t 仪表盘）。</li>
 * </ul>
 */
public class MaggotThermoReactorBlock extends BaseEntityBlock {

    public static final MapCodec<MaggotThermoReactorBlock> CODEC = simpleCodec(MaggotThermoReactorBlock::new);
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");
    public static final BooleanProperty OVERHEATING = BooleanProperty.create("overheating");

    private static final VoxelShape SHAPE = Block.box(1.0, 0.0, 1.0, 15.0, 16.0, 15.0);

    public MaggotThermoReactorBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any()
                .setValue(ACTIVE, false)
                .setValue(OVERHEATING, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ACTIVE, OVERHEATING);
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
        return new MaggotThermoReactorBlockEntity(JRBlockEntities.INSTANCE.getMAGGOT_THERMO_REACTOR(), pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) return null;
        return createTickerHelper(type, JRBlockEntities.INSTANCE.getMAGGOT_THERMO_REACTOR(), MaggotThermoReactorBlockEntity::serverTick);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction side) {
        if (level.getBlockEntity(pos) instanceof MaggotThermoReactorBlockEntity be && be.isMultiblockFormed()) {
            return Math.min(15, (int) Math.round(be.getDeltaT() / 4.0f));
        }
        return 0;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                          Player player, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (!(level.getBlockEntity(pos) instanceof MaggotThermoReactorBlockEntity be)) {
            return InteractionResult.PASS;
        }

        // 0. 手持「蛆娘群收纳罐」：交给物品逻辑处理（空罐整缸打包收走 / 有货批量倒进反应舱并锁定防传送）
        if (stack.getItem() instanceof MaggotSwarmJarItem) {
            return InteractionResult.PASS;
        }

        // 1. 活体碗装蛆娘 -> 直接把真实活体 MaggotEntity 放进玻璃反应舱！
        if (stack.is(JRItems.Companion.getLIVE_MAGGOT_BOWL())) {
            if (!level.isClientSide() && level instanceof ServerLevel sl) {
                be.revalidateStructure(sl);
                double[] spawnPos = be.getSpawnTargetCoords();
                MaggotEntity spawned = LiveMaggotBowlItem.spawnFromBowl(
                        sl, stack, spawnPos[0], spawnPos[1], spawnPos[2], player);
                if (spawned != null) {
                    if (be.isMultiblockFormed()) {
                        spawned.markReactorDuty(60);
                    }
                    if (!player.getAbilities().instabuild) {
                        stack.shrink(1);
                        ItemStack bowl = new ItemStack(Items.BOWL);
                        if (!player.getInventory().add(bowl)) {
                            player.drop(bowl, false);
                        }
                    }
                    sl.playSound(null, pos, JRSounds.MAGGOT_SWARM_WRIGGLE, SoundSource.BLOCKS, 0.75f, 1.15f);
                    if (player instanceof ServerPlayer sp) {
                        sp.sendOverlayMessage(Component.literal("§d✦ 扑通！已将真实的活体蛆娘放进温差反应舱！"));
                    }
                }
            }
            return InteractionResult.SUCCESS;
        }

        // 2. 无菌粉白蛆卵 -> 直接在反应舱中孵出一只真实活体粉白蛆娘！
        if (stack.is(JRItems.Companion.getMAGGOT_EGG())) {
            if (!level.isClientSide() && level instanceof ServerLevel sl) {
                be.revalidateStructure(sl);
                double[] spawnPos = be.getSpawnTargetCoords();
                MaggotEntity maggot = JREntities.MAGGOT.create(sl, EntitySpawnReason.SPAWN_ITEM_USE);
                if (maggot != null) {
                    maggot.configureAsArtificial();
                    maggot.tame(player);
                    maggot.setTrust(100);
                    maggot.setPos(spawnPos[0], spawnPos[1], spawnPos[2]);
                    maggot.playTransientPose(MaggotPoseState.HAPPY, 40);
                    if (be.isMultiblockFormed()) {
                        maggot.markReactorDuty(60);
                    }
                    sl.addFreshEntity(maggot);
                    if (!player.getAbilities().instabuild) {
                        stack.shrink(1);
                    }
                    sl.playSound(null, pos, JRSounds.MAGGOT_PURE_CHIME, SoundSource.BLOCKS, 0.7f, 1.3f);
                    if (player instanceof ServerPlayer sp) {
                        sp.sendOverlayMessage(Component.literal("§d✦ 咔哒！无菌粉白蛆卵直接在反应舱中孵出了一只活体粉白蛆娘~"));
                    }
                }
            }
            return InteractionResult.SUCCESS;
        }

        // 3. 投入代谢底物（腐肉 / 甜食 / 营养凝胶 / 发光浆果等）
        int substrateVal = MaggotThermoReactorBlockEntity.substrateValueFor(stack);
        if (substrateVal > 0) {
            if (!level.isClientSide()) {
                if (be.feedSubstrate(stack)) {
                    boolean honey = stack.is(Items.HONEY_BOTTLE);
                    if (!player.getAbilities().instabuild) {
                        stack.shrink(1);
                        if (honey) {
                            ItemStack bottle = new ItemStack(Items.GLASS_BOTTLE);
                            if (!player.getInventory().add(bottle)) {
                                player.drop(bottle, false);
                            }
                        }
                    }
                    level.playSound(null, pos, SoundEvents.GENERIC_EAT.value(), SoundSource.BLOCKS, 0.65f, 1.2f);
                    if (level instanceof ServerLevel sl) {
                        sl.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                                pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5,
                                5, 0.3, 0.2, 0.3, 0.02);
                    }
                    if (player instanceof ServerPlayer sp) {
                        sp.sendOverlayMessage(Component.literal(
                                "§a向反应舱投喂了 §f" + stack.getHoverName().getString()
                                        + " §a！底物储备 §e" + be.getSubstratePercent() + "% §7| §c热端 "
                                        + String.format(Locale.ROOT, "%.1f°C", be.getHotTemp())));
                    }
                } else if (player instanceof ServerPlayer sp) {
                    sp.sendOverlayMessage(Component.literal("§e发酵舱底物已经装满啦（100%）！"));
                }
            }
            return InteractionResult.SUCCESS;
        }

        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof MaggotThermoReactorBlockEntity be)) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide()) return InteractionResult.SUCCESS;

        if (level instanceof ServerLevel sl) {
            if (!be.revalidateStructure(sl)) {
                be.showBlueprintParticles(sl);
            }
            if (player instanceof ServerPlayer sp) {
                sp.sendOverlayMessage(Component.literal(be.formatStatusLine()));
            }
        }
        return InteractionResult.SUCCESS;
    }
}
