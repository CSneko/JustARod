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
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * 匠魂风格「蛆团反应堆端口」方块：
 * <ul>
 *   <li>可嵌在多方块反应堆的底盘边缘或玻璃外壁任意位置；</li>
 *   <li>自动输出标准 FE/E（接蓄电舱 / 科技电线 / 蛔虫神经索 / 培养箱）；</li>
 *   <li>自动接收漏斗/管道或手持右键注入的食物底物；</li>
 *   <li>空手右键即可直接查看所连接反应堆的热力学与功率仪表盘。</li>
 * </ul>
 */
public class MaggotReactorPortBlock extends BaseEntityBlock {

    public static final MapCodec<MaggotReactorPortBlock> CODEC = simpleCodec(MaggotReactorPortBlock::new);
    public static final BooleanProperty LINKED = BooleanProperty.create("linked");

    public MaggotReactorPortBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(LINKED, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LINKED);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MaggotReactorPortBlockEntity(JRBlockEntities.INSTANCE.getMAGGOT_REACTOR_PORT(), pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) return null;
        return createTickerHelper(type, JRBlockEntities.INSTANCE.getMAGGOT_REACTOR_PORT(), MaggotReactorPortBlockEntity::serverTick);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction side) {
        if (level.getBlockEntity(pos) instanceof MaggotReactorPortBlockEntity port) {
            MaggotThermoReactorBlockEntity master = port.resolveMaster();
            if (master != null) {
                return Math.min(15, (int) Math.round(master.getDeltaT() / 4.0f));
            }
        }
        return 0;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                          Player player, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (!(level.getBlockEntity(pos) instanceof MaggotReactorPortBlockEntity port)) {
            return InteractionResult.PASS;
        }
        if (stack.getItem() instanceof MaggotSwarmJarItem) {
            return InteractionResult.PASS;
        }

        int val = MaggotThermoReactorBlockEntity.substrateValueFor(stack);
        if (val > 0) {
            if (!level.isClientSide()) {
                MaggotThermoReactorBlockEntity master = port.resolveMaster();
                if (master == null) {
                    if (player instanceof ServerPlayer sp) {
                        sp.sendOverlayMessage(Component.literal("§e该反应堆端口尚未连接到成型多方块反应堆！"));
                    }
                    return InteractionResult.SUCCESS;
                }
                if (master.feedSubstrate(stack)) {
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
                    level.playSound(null, pos, SoundEvents.GENERIC_EAT.value(), SoundSource.BLOCKS, 0.65f, 1.25f);
                    if (level instanceof ServerLevel sl) {
                        sl.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                                pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5,
                                5, 0.25, 0.2, 0.25, 0.02);
                    }
                    if (player instanceof ServerPlayer sp) {
                        sp.sendOverlayMessage(Component.literal(
                                "§a已通过反应堆端口注入 §f" + stack.getHoverName().getString()
                                        + " §a（底物 §e" + master.getSubstratePercent() + "% §7| §c热端 "
                                        + String.format(Locale.ROOT, "%.1f°C", master.getHotTemp()) + "§a）"));
                    }
                } else if (player instanceof ServerPlayer sp) {
                    sp.sendOverlayMessage(Component.literal("§e反应堆底物已满（100%）！"));
                }
            }
            return InteractionResult.SUCCESS;
        }

        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof MaggotReactorPortBlockEntity port)) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide()) return InteractionResult.SUCCESS;

        MaggotThermoReactorBlockEntity master = port.resolveMaster();
        if (player instanceof ServerPlayer sp) {
            if (master != null) {
                sp.sendOverlayMessage(Component.literal("§b[端口直连] " + master.formatStatusLine()));
            } else {
                sp.sendOverlayMessage(Component.literal("§7[蛆团反应堆端口 · 未连接] 嵌在多方块反应堆底盘边缘或外壁即可自动出电与注入食物！"));
            }
        }
        return InteractionResult.SUCCESS;
    }
}
