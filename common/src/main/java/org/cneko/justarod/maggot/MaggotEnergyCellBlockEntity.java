package org.cneko.justarod.maggot;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Container;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.cneko.justarod.energy.JREnergyBridge;
import org.cneko.justarod.energy.JREnergyStorage;
import org.cneko.justarod.sound.JRSounds;
import org.jetbrains.annotations.Nullable;

/**
 * 生物凝胶蓄电舱方块实体：
 * <ul>
 *   <li>标准 FE/E 存储（容量 1,000,000 FE = 1M，支持 Fabric TeamReborn Energy 5.x 与 NeoForge 原生 EnergyHandler）；</li>
 *   <li>带可打开的充电 UI（同时顶部 3D 可视化渲染正在充电的物品）：放入电动末地烛、便携蓄电舱或外部科技模组带电物品即可快充；</li>
 *   <li>自动与相邻蓄电舱均衡电量、给培养箱供电加速、经由蛔虫神经索远距离输电、或向外部科技模组机器供电。</li>
 * </ul>
 */
public class MaggotEnergyCellBlockEntity extends BlockEntity implements JREnergyStorage, Container, MenuProvider {

    public static final long CAPACITY = 1_000_000L;
    public static final long MAX_TRANSFER = 20_000L;

    public static final int DATA_COUNT = 5;
    public static final int DATA_ENERGY_LOW = 0;
    public static final int DATA_ENERGY_HIGH = 1;
    public static final int DATA_RATE_LOW = 2;
    public static final int DATA_RATE_HIGH = 3;
    public static final int DATA_ITEM_PERCENT = 4;

    private static final DustParticleOptions GEL_CYAN_DUST = new DustParticleOptions(0x74F2E8, 0.85f);
    private static final DustParticleOptions GEL_PINK_DUST = new DustParticleOptions(0xFFA8D6, 0.85f);

    private long energy = 0L;
    private ItemStack chargingItem = ItemStack.EMPTY;
    private long lastChargeRate = 0L;
    private boolean notifiedFull = false;
    private boolean dirtySync = false;

    private final ContainerData menuData = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case DATA_ENERGY_LOW -> (int) (energy & 0xFFFFL);
                case DATA_ENERGY_HIGH -> (int) ((energy >>> 16) & 0xFFFFL);
                case DATA_RATE_LOW -> (int) (lastChargeRate & 0xFFFFL);
                case DATA_RATE_HIGH -> (int) ((lastChargeRate >>> 16) & 0xFFFFL);
                case DATA_ITEM_PERCENT -> computeChargingItemPercent();
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            // 服务端权威，客户端由菜单 SimpleContainerData 接收
        }

        @Override
        public int getCount() {
            return DATA_COUNT;
        }
    };

    public MaggotEnergyCellBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public ContainerData getMenuData() {
        return menuData;
    }

    // ===== MenuProvider =====

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.justarod.maggot_energy_cell");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new MaggotEnergyCellMenu(containerId, playerInventory, this, this.menuData);
    }

    // ===== JREnergyStorage =====

    @Override
    public long getEnergy() {
        return energy;
    }

    @Override
    public long getEnergyCapacity() {
        return CAPACITY;
    }

    @Override
    public long getMaxReceive() {
        return MAX_TRANSFER;
    }

    @Override
    public long getMaxExtract() {
        return MAX_TRANSFER;
    }

    @Override
    public void setEnergyDirect(long energy) {
        this.energy = Math.max(0L, Math.min(CAPACITY, energy));
    }

    @Override
    public void onEnergyCommitted() {
        setChanged();
        dirtySync = true;
        updateFillLevelState();
    }

    public int getFillPercent() {
        return (int) ((energy * 100L) / CAPACITY);
    }

    public float getFillRatio() {
        return (float) ((double) energy / (double) CAPACITY);
    }

    public int computeFillLevel() {
        if (energy <= 0L) return 0;
        double ratio = (double) energy / (double) CAPACITY;
        if (ratio >= 0.85) return 4;
        if (ratio >= 0.55) return 3;
        if (ratio >= 0.25) return 2;
        return 1;
    }

    public long getLastChargeRate() {
        return lastChargeRate;
    }

    public int computeChargingItemPercent() {
        if (chargingItem.isEmpty()) return -1;
        long cap = JREnergyBridge.getItemCapacity(chargingItem);
        if (cap <= 0L) return 0;
        long cur = JREnergyBridge.getItemEnergy(chargingItem);
        return (int) Math.min(100L, (cur * 100L) / cap);
    }

    // ===== 充电槽 / Container (1 格，与顶部 3D 充电座同步) =====

    public ItemStack getChargingItem() {
        return chargingItem;
    }

    public boolean insertChargingItem(ItemStack stack) {
        if (!chargingItem.isEmpty() || !JREnergyBridge.isChargeableItem(stack)) return false;
        setItem(0, stack.copyWithCount(1));
        return true;
    }

    public ItemStack takeChargingItem() {
        if (chargingItem.isEmpty()) return ItemStack.EMPTY;
        ItemStack out = chargingItem.copy();
        setItem(0, ItemStack.EMPTY);
        return out;
    }

    @Override
    public int getContainerSize() {
        return 1;
    }

    @Override
    public boolean isEmpty() {
        return chargingItem.isEmpty();
    }

    @Override
    public ItemStack getItem(int slot) {
        return slot == 0 ? chargingItem : ItemStack.EMPTY;
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        if (slot != 0 || chargingItem.isEmpty() || amount <= 0) return ItemStack.EMPTY;
        ItemStack taken = chargingItem.split(amount);
        if (chargingItem.isEmpty()) {
            lastChargeRate = 0L;
            notifiedFull = false;
        }
        syncNow();
        return taken;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        if (slot != 0) return ItemStack.EMPTY;
        ItemStack old = chargingItem;
        chargingItem = ItemStack.EMPTY;
        lastChargeRate = 0L;
        notifiedFull = false;
        return old;
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        if (slot != 0) return;
        this.chargingItem = stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1);
        if (this.chargingItem.isEmpty()) {
            this.lastChargeRate = 0L;
            this.notifiedFull = false;
        } else {
            this.notifiedFull = JREnergyBridge.getItemEnergy(this.chargingItem) >= JREnergyBridge.getItemCapacity(this.chargingItem);
        }
        syncNow();
    }

    @Override
    public int getMaxStackSize() {
        return 1;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return slot == 0 && JREnergyBridge.isChargeableItem(stack);
    }

    @Override
    public boolean stillValid(Player player) {
        return Container.stillValidBlockEntity(this, player);
    }

    @Override
    public void clearContent() {
        chargingItem = ItemStack.EMPTY;
        lastChargeRate = 0L;
        notifiedFull = false;
        syncNow();
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level != null && !level.isClientSide() && !chargingItem.isEmpty()) {
            Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, chargingItem.copy());
            chargingItem = ItemStack.EMPTY;
        }
    }

    // ===== Server Tick =====

    public static void serverTick(Level level, BlockPos pos, BlockState state, MaggotEnergyCellBlockEntity be) {
        if (!(level instanceof ServerLevel sl)) return;
        long time = sl.getGameTime();

        // 1. 给充电槽物品快充
        be.lastChargeRate = 0L;
        if (!be.chargingItem.isEmpty() && be.energy > 0L) {
            long before = JREnergyBridge.getItemEnergy(be.chargingItem);
            long cap = JREnergyBridge.getItemCapacity(be.chargingItem);
            if (before < cap) {
                long charged = JREnergyBridge.chargeItem(be.chargingItem, Math.min(be.energy, MAX_TRANSFER));
                if (charged > 0L) {
                    be.energy = Math.max(0L, be.energy - charged);
                    be.lastChargeRate = charged;
                    be.setChanged();
                    be.dirtySync = true;

                    if (time % 6L == 0L) {
                        sl.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                                pos.getX() + 0.5, pos.getY() + 1.15, pos.getZ() + 0.5,
                                3, 0.16, 0.14, 0.16, 0.02);
                    }
                    if (time % 20L == 0L) {
                        sl.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.22f, 1.45f);
                    }

                    long after = JREnergyBridge.getItemEnergy(be.chargingItem);
                    if (after >= cap && !be.notifiedFull) {
                        be.notifiedFull = true;
                        sl.playSound(null, pos, JRSounds.MAGGOT_PURE_CHIME, SoundSource.BLOCKS, 0.7f, 1.4f);
                        sl.sendParticles(GEL_CYAN_DUST,
                                pos.getX() + 0.5, pos.getY() + 1.25, pos.getZ() + 0.5,
                                14, 0.25, 0.2, 0.25, 0.03);
                        be.syncNow();
                    }
                }
            }
        }

        // 2. 向外分发能量（相邻蓄电舱自动均衡 / 培养箱加速 / 神经索输电 / 外部科技机器）
        if (be.energy > 0L) {
            long pushed = JREnergyBridge.distributeEnergy(sl, pos, be, MAX_TRANSFER, true);
            if (pushed > 0L) {
                be.dirtySync = true;
            }
        }

        // 3. 高电量微光环境粒子
        if (be.energy > CAPACITY / 4L && time % 28L == 0L) {
            sl.sendParticles(be.energy > (CAPACITY * 3L) / 4L ? GEL_CYAN_DUST : GEL_PINK_DUST,
                    pos.getX() + 0.5, pos.getY() + 0.55, pos.getZ() + 0.5,
                    2, 0.34, 0.28, 0.34, 0.01);
        }

        // 4. 节流同步客户端（每 10 tick 一次）
        if (be.dirtySync && (time % 10L == 0L)) {
            be.updateFillLevelState();
            be.syncNow();
            be.dirtySync = false;
        }
    }

    public void updateFillLevelState() {
        if (level == null || level.isClientSide()) return;
        BlockState cur = level.getBlockState(worldPosition);
        if (cur.getBlock() instanceof MaggotEnergyCellBlock) {
            int nextLevel = computeFillLevel();
            if (cur.getValue(MaggotEnergyCellBlock.FILL_LEVEL) != nextLevel) {
                level.setBlock(worldPosition, cur.setValue(MaggotEnergyCellBlock.FILL_LEVEL, nextLevel), Block.UPDATE_ALL);
            }
        }
    }

    public void syncNow() {
        setChanged();
        if (level instanceof ServerLevel sl) {
            sl.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
        }
    }

    // ===== 序列化与同步 =====

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putLong("Energy", energy);
        out.putLong("LastChargeRate", lastChargeRate);
        if (!chargingItem.isEmpty()) {
            out.store("ChargingItem", ItemStack.OPTIONAL_CODEC, chargingItem);
        }
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        energy = Math.max(0L, Math.min(CAPACITY, in.getLongOr("Energy", 0L)));
        lastChargeRate = Math.max(0L, in.getLongOr("LastChargeRate", 0L));
        chargingItem = in.read("ChargingItem", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
        saveAdditional(out);
        return out.buildResult();
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
