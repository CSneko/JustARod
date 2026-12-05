package org.cneko.justarod.maggot;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Player;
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
import org.jetbrains.annotations.Nullable;

/**
 * 匠魂风格「蛆团反应堆端口」方块实体：
 * <ul>
 *   <li>可嵌在多方块反应堆底盘边缘或任意高度的外壁上，自动绑定到主反应堆核心；</li>
 *   <li><b>能量输出端</b>：代理主核心的 {@link JREnergyStorage}，接入 Fabric TeamReborn Energy / NeoForge FE，并自动向紧邻蓄电舱、科技电线、培养箱、蛔虫神经索推电；</li>
 *   <li><b>食物注入端</b>：代理主核心的 {@link WorldlyContainer}，任意方向接漏斗或物流管道都能自动往反应舱注入腐肉/甜食底物！</li>
 * </ul>
 */
public class MaggotReactorPortBlockEntity extends BlockEntity implements JREnergyStorage, WorldlyContainer {

    private static final int[] HOPPER_SLOTS = new int[]{0};

    @Nullable
    private BlockPos masterPos = null;

    public MaggotReactorPortBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public void setMasterPos(@Nullable BlockPos masterPos) {
        if ((this.masterPos == null && masterPos == null)
                || (this.masterPos != null && this.masterPos.equals(masterPos))) {
            return;
        }
        this.masterPos = masterPos != null ? masterPos.immutable() : null;
        setChanged();
        if (level instanceof ServerLevel sl) {
            BlockState cur = getBlockState();
            boolean linked = this.masterPos != null;
            if (cur.getBlock() instanceof MaggotReactorPortBlock
                    && cur.getValue(MaggotReactorPortBlock.LINKED) != linked) {
                sl.setBlock(worldPosition, cur.setValue(MaggotReactorPortBlock.LINKED, linked), Block.UPDATE_ALL);
            } else {
                sl.sendBlockUpdated(worldPosition, cur, cur, Block.UPDATE_ALL);
            }
        }
    }

    @Nullable
    public BlockPos getMasterPos() {
        return masterPos;
    }

    @Nullable
    public MaggotThermoReactorBlockEntity resolveMaster() {
        if (level == null || masterPos == null) return null;
        if (!level.isLoaded(masterPos)) return null;
        if (level.getBlockEntity(masterPos) instanceof MaggotThermoReactorBlockEntity reactor
                && reactor.isMultiblockFormed()
                && reactor.containsBlockInStructure(worldPosition)) {
            return reactor;
        }
        return null;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, MaggotReactorPortBlockEntity be) {
        if (!(level instanceof ServerLevel sl)) return;
        MaggotThermoReactorBlockEntity master = be.resolveMaster();
        if (master == null) {
            if (be.masterPos != null && (sl.getGameTime() % 20L == 0L)) {
                be.setMasterPos(null);
            }
            return;
        }

        // 从端口六面自动向外部蓄电舱 / 科技电线 / 培养箱 / 蛔虫神经索推电
        if (master.getEnergy() > 0L) {
            JREnergyBridge.distributeEnergy(sl, pos, be, MaggotThermoReactorBlockEntity.MAX_EXTRACT, false);
        }
    }

    // ===== JREnergyStorage（透明代理主反应堆核心） =====

    @Override
    public long getEnergy() {
        MaggotThermoReactorBlockEntity m = resolveMaster();
        return m != null ? m.getEnergy() : 0L;
    }

    @Override
    public long getEnergyCapacity() {
        MaggotThermoReactorBlockEntity m = resolveMaster();
        return m != null ? m.getEnergyCapacity() : MaggotThermoReactorBlockEntity.BUFFER_CAPACITY;
    }

    @Override
    public long getMaxReceive() {
        return 0L;
    }

    @Override
    public long getMaxExtract() {
        MaggotThermoReactorBlockEntity m = resolveMaster();
        return m != null ? m.getMaxExtract() : 0L;
    }

    @Override
    public boolean canReceive(@Nullable Direction side) {
        return false;
    }

    @Override
    public boolean canExtract(@Nullable Direction side) {
        return resolveMaster() != null;
    }

    @Override
    public void setEnergyDirect(long energy) {
        MaggotThermoReactorBlockEntity m = resolveMaster();
        if (m != null) {
            m.setEnergyDirect(energy);
        }
    }

    @Override
    public void onEnergyCommitted() {
        MaggotThermoReactorBlockEntity m = resolveMaster();
        if (m != null) {
            m.onEnergyCommitted();
        }
    }

    // ===== WorldlyContainer（透明代理主反应堆核心底物注入槽，支持漏斗/管道） =====

    @Override
    public int[] getSlotsForFace(Direction side) {
        return HOPPER_SLOTS;
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction dir) {
        MaggotThermoReactorBlockEntity m = resolveMaster();
        return m != null && m.canPlaceItemThroughFace(slot, stack, dir);
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction dir) {
        return false;
    }

    @Override
    public int getContainerSize() {
        return 1;
    }

    @Override
    public boolean isEmpty() {
        MaggotThermoReactorBlockEntity m = resolveMaster();
        return m == null || m.isEmpty();
    }

    @Override
    public ItemStack getItem(int slot) {
        MaggotThermoReactorBlockEntity m = resolveMaster();
        return m != null ? m.getItem(slot) : ItemStack.EMPTY;
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        MaggotThermoReactorBlockEntity m = resolveMaster();
        return m != null ? m.removeItem(slot, amount) : ItemStack.EMPTY;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        MaggotThermoReactorBlockEntity m = resolveMaster();
        return m != null ? m.removeItemNoUpdate(slot) : ItemStack.EMPTY;
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        MaggotThermoReactorBlockEntity m = resolveMaster();
        if (m != null) {
            m.setItem(slot, stack);
        }
    }

    @Override
    public boolean stillValid(Player player) {
        return resolveMaster() != null;
    }

    @Override
    public void clearContent() {
        MaggotThermoReactorBlockEntity m = resolveMaster();
        if (m != null) {
            m.clearContent();
        }
    }

    // ===== 序列化与同步 =====

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        if (masterPos != null) {
            out.putInt("MasterX", masterPos.getX());
            out.putInt("MasterY", masterPos.getY());
            out.putInt("MasterZ", masterPos.getZ());
            out.putBoolean("HasMaster", true);
        }
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        if (in.getBooleanOr("HasMaster", false)) {
            masterPos = new BlockPos(
                    in.getIntOr("MasterX", 0),
                    in.getIntOr("MasterY", 0),
                    in.getIntOr("MasterZ", 0)
            );
        } else {
            masterPos = null;
        }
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
