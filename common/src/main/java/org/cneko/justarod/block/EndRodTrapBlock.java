package org.cneko.justarod.block;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.cneko.justarod.JRIds;
import org.cneko.justarod.item.rod.EndRodItem;
import org.cneko.justarod.item.rod.GiantRodItem;
import org.jetbrains.annotations.Nullable;

/**
 * 末地烛陷阱：
 * - 主手拿任意末地烛（巨型除外）右键：把烛装进去（已有一根则把旧的掉出来）。
 * - 主手拿任意完整方块右键：伪装成那个方块（类似机械动力的伪装方块）。
 * - 空手右键：取出里面的末地烛；潜行 + 空手右键：取下伪装。
 * - 装着烛的时候被玩家踩到顶面（Block#stepOn，站在它的上面而不是飞在上方）：
 *   把烛塞进玩家副手——副手空就直接放；副手有东西就先把副手物品挪到背包空位；
 *   背包也满了就把副手物品丢在玩家脚下，再把烛放进副手。
 */
public class EndRodTrapBlock extends Block implements EntityBlock {
    /** 是否伪装中；true 时本体模型隐藏，交给渲染器画伪装方块。 */
    public static final BooleanProperty MIMICKED = BooleanProperty.create("mimicked");

    /**
     * 两次触发之间至少间隔的 tick 数（1 秒）：一脚踩下去只会拿走一根。
     * 也能挡住「一边站在上面一边右键补装」这种短时间连续触发。
     */
    public static final long TRIGGER_COOLDOWN_TICKS = 20L;

    public EndRodTrapBlock() {
        super(JRIds.blockProps("end_rod_trap")
                .strength(3.5f)
                .requiresCorrectToolForDrops()
                .sound(SoundType.STONE));
        registerDefaultState(this.stateDefinition.any().setValue(MIMICKED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(MIMICKED);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new EndRodTrapBlockEntity(JRBlockEntities.END_ROD_TRAP, pos, state);
    }

    // ===== 右键交互 =====

    @Override
    public InteractionResult useItemOn(
            ItemStack stack,
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            InteractionHand hand,
            BlockHitResult hit
    ) {
        // 只处理主手，副手的同一次右键不重复执行
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        // 潜行时把手上的方块交还给原版：这样才能在陷阱上面继续叠方块
        if (player.isSecondaryUseActive()) return InteractionResult.PASS;
        if (!(level.getBlockEntity(pos) instanceof EndRodTrapBlockEntity be)) return InteractionResult.PASS;

        // 1. 巨型末地烛太大，明确提示无法装入
        if (stack.getItem() instanceof GiantRodItem) {
            if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer) {
                serverPlayer.sendOverlayMessage(Component.translatable("block.justarod.end_rod_trap.giant_rejected")
                        .withStyle(ChatFormatting.RED));
            }
            return InteractionResult.FAIL;
        }

        // 2. 装填末地烛
        if (isAllowedRod(stack)) {
            if (level.isClientSide()) return InteractionResult.SUCCESS;
            // 已经有一根：旧的掉在方块位置（不吞东西）
            if (!be.getRod().isEmpty()) {
                Block.popResource(level, pos, be.getRod().copy());
            }
            ItemStack loaded = stack.copyWithCount(1);
            be.setRod(loaded);
            // 陷阱是个容器：装填永远从手上扣一根，创造模式也一样。
            // 否则「空手取出 → 右键装回（不扣）」就能无限刷烛。
            stack.shrink(1);
            level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.8f, 1.2f);
            if (player instanceof ServerPlayer serverPlayer) {
                serverPlayer.sendOverlayMessage(Component.translatable("block.justarod.end_rod_trap.loaded", loaded.getHoverName())
                        .withStyle(ChatFormatting.LIGHT_PURPLE));
            }
            return InteractionResult.SUCCESS;
        }

        // 3. 伪装成手上的完整方块
        if (stack.getItem() instanceof BlockItem blockItem) {
            BlockState disguise = blockItem.getBlock().defaultBlockState();
            if (!canMimic(disguise, level, pos)) return InteractionResult.PASS;
            if (level.isClientSide()) return InteractionResult.SUCCESS;
            be.setDisguise(disguise);
            // 同理：伪装用的方块也算存进容器，创造模式一样扣
            stack.shrink(1);
            level.playSound(null, pos, SoundEvents.STONE_PLACE, SoundSource.BLOCKS, 0.9f, 1.1f);
            if (player instanceof ServerPlayer serverPlayer) {
                serverPlayer.sendOverlayMessage(Component.translatable("block.justarod.end_rod_trap.disguised", disguise.getBlock().getName())
                        .withStyle(ChatFormatting.GREEN));
            }
            return InteractionResult.SUCCESS;
        }

        return InteractionResult.PASS;
    }

    @Override
    public InteractionResult useWithoutItem(
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            BlockHitResult hit
    ) {
        if (!(level.getBlockEntity(pos) instanceof EndRodTrapBlockEntity be)) return InteractionResult.PASS;

        // 潜行 + 空手：取下伪装，方块还到主手（此时主手本来就是空的）
        if (player.isShiftKeyDown() && be.getDisguise() != null) {
            BlockState disguise = be.getDisguise();
            if (level.isClientSide()) return InteractionResult.SUCCESS;
            be.setDisguise(null);
            Item item = disguise.getBlock().asItem();
            if (item != Items.AIR) {
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
            }
            level.playSound(null, pos, SoundEvents.STONE_BREAK, SoundSource.BLOCKS, 0.7f, 1.3f);
            if (player instanceof ServerPlayer serverPlayer) {
                serverPlayer.sendOverlayMessage(Component.translatable("block.justarod.end_rod_trap.removed_disguise")
                        .withStyle(ChatFormatting.GRAY));
            }
            return InteractionResult.SUCCESS;
        }

        // 空手：取出里面的末地烛
        if (!be.getRod().isEmpty()) {
            if (level.isClientSide()) return InteractionResult.SUCCESS;
            ItemStack rod = be.takeRod();
            player.setItemInHand(InteractionHand.MAIN_HAND, rod);
            level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.9f, 1.0f);
            if (player instanceof ServerPlayer serverPlayer) {
                serverPlayer.sendOverlayMessage(Component.translatable("block.justarod.end_rod_trap.retrieved_rod", rod.getHoverName())
                        .withStyle(ChatFormatting.AQUA));
            }
            return InteractionResult.SUCCESS;
        }

        return InteractionResult.PASS;
    }

    // ===== 踩上去触发 =====

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        if (level.isClientSide()) return;
        if (!(entity instanceof ServerPlayer player)) return;
        if (!(level.getBlockEntity(pos) instanceof EndRodTrapBlockEntity be)) return;
        if (be.getRod().isEmpty()) return;
        // 同一脚只触发一次：相邻触发间隔太近就直接忽略（防止同一 tick 链式取走多根）
        long now = level.getGameTime();
        if (now - be.getLastTriggerTick() < TRIGGER_COOLDOWN_TICKS) return;
        be.setLastTriggerTick(now);

        ItemStack rod = be.takeRod();
        giveToOffhand(player, rod);
        level.playSound(null, pos, SoundEvents.DISPENSER_DISPENSE, SoundSource.BLOCKS, 1.0f, 0.8f);
    }

    /**
     * 把 {@code rod} 放进玩家副手：
     * 副手空 → 直接放；副手有东西 → 先挪到背包空位；背包满了 → 把副手物品丢在玩家脚下。
     */
    private void giveToOffhand(ServerPlayer player, ItemStack rod) {
        ItemStack offhand = player.getItemInHand(InteractionHand.OFF_HAND);
        if (!offhand.isEmpty()) {
            Inventory inventory = player.getInventory();
            int free = inventory.getFreeSlot();
            if (free >= 0) {
                inventory.setItem(free, offhand.copy());
            } else {
                player.drop(offhand.copy(), false);
            }
        }
        player.setItemInHand(InteractionHand.OFF_HAND, rod);
        player.getInventory().setChanged();
    }

    // ===== 掉落 =====

    @Override
    public void playerDestroy(
            Level level,
            Player player,
            BlockPos pos,
            BlockState state,
            @Nullable BlockEntity blockEntity,
            ItemStack tool
    ) {
        if (level.isClientSide()) return;
        // 创造模式不掉落（和原版一致）
        if (player.hasInfiniteMaterials()) return;
        // 没带正确的工具就不掉（像石头一样）
        if (!player.hasCorrectToolForDrops(state)) return;

        EndRodTrapBlockEntity be = blockEntity instanceof EndRodTrapBlockEntity trapBe ? trapBe : null;
        // 陷阱本体
        Block.popResource(level, pos, new ItemStack(JRBlocks.END_ROD_TRAP.asItem()));
        // 里面装着的末地烛（保留组件）
        if (be != null && !be.getRod().isEmpty()) {
            Block.popResource(level, pos, be.getRod().copy());
        }
        // 伪装用的方块
        if (be != null && be.getDisguise() != null) {
            Item item = be.getDisguise().getBlock().asItem();
            if (item != Items.AIR) {
                Block.popResource(level, pos, new ItemStack(item));
            }
        }
        if (be != null) {
            be.clearContents();
        }
    }

    /** 能不能装进来：任意末地烛，巨型末地烛除外。 */
    public static boolean isAllowedRod(ItemStack stack) {
        Item item = stack.getItem();
        return item instanceof EndRodItem && !(item instanceof GiantRodItem);
    }

    /** 能不能当伪装：必须是完整立方体方块，且不能是陷阱自己。 */
    public static boolean canMimic(BlockState disguise, Level level, BlockPos pos) {
        if (disguise.getBlock() instanceof EndRodTrapBlock) return false;
        if (disguise.isAir()) return false;
        return disguise.isCollisionShapeFullBlock(level, pos);
    }
}
