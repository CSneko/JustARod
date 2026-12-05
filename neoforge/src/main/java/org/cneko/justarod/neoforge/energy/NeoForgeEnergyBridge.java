package org.cneko.justarod.neoforge.energy;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.cneko.justarod.block.JRBlockEntities;
import org.cneko.justarod.block.JRBlocks;
import org.cneko.justarod.energy.JREnergyBridge;
import org.cneko.justarod.energy.JREnergyStorage;
import org.cneko.justarod.item.JRItems;
import org.cneko.justarod.item.electric.ElectricRodItem;
import org.cneko.justarod.maggot.MaggotEnergyCellBlockEntity;
import org.cneko.justarod.maggot.MaggotEnergyCellBlockItem;
import org.jetbrains.annotations.Nullable;

/**
 * NeoForge 26.1.2 原生 Transfer API ({@link Capabilities.Energy} / {@link EnergyHandler}) 能量桥接：
 * <ul>
 *   <li>将蛆团温差反应堆与生物凝胶蓄电舱注册为原生 FE 方块能力；</li>
 *   <li>将三档电动末地烛与便携生物凝胶蓄电舱注册为原生 FE 物品能力；</li>
 *   <li>接入 {@link JREnergyBridge}，支持直接向任意 NeoForge 科技模组（Mekanism / AE2 / Create 等）输电与充电。</li>
 * </ul>
 */
public final class NeoForgeEnergyBridge {

    private NeoForgeEnergyBridge() {
    }

    public static void initPlatformBridge() {
        JREnergyBridge.registerPlatformBridge(
                NeoForgeEnergyBridge::pushToExternalBlock,
                new ExternalNeoForgeItemCharger()
        );
    }

    public static void onRegisterCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(
                Capabilities.Energy.BLOCK,
                JRBlockEntities.INSTANCE.getMAGGOT_THERMO_REACTOR(),
                BlockEnergyHandler::new
        );
        event.registerBlockEntity(
                Capabilities.Energy.BLOCK,
                JRBlockEntities.INSTANCE.getMAGGOT_REACTOR_PORT(),
                BlockEnergyHandler::new
        );
        event.registerBlockEntity(
                Capabilities.Energy.BLOCK,
                JRBlockEntities.INSTANCE.getMAGGOT_ENERGY_CELL(),
                BlockEnergyHandler::new
        );

        event.registerItem(
                Capabilities.Energy.ITEM,
                (stack, access) -> stack.getItem() instanceof ElectricRodItem rod
                        ? new ElectricRodEnergyHandler(rod, access) : null,
                JRItems.Companion.getBASIC_ELECTRIC_ROD(),
                JRItems.Companion.getADVANCED_ELECTRIC_ROD(),
                JRItems.Companion.getINDUSTRIAL_ROD()
        );

        event.registerItem(
                Capabilities.Energy.ITEM,
                (stack, access) -> new PortableCellEnergyHandler(access),
                JRBlocks.MAGGOT_ENERGY_CELL.asItem()
        );
    }

    private static long pushToExternalBlock(Level level, BlockPos targetPos, Direction targetSide, long maxAmount) {
        EnergyHandler handler = level.getCapability(Capabilities.Energy.BLOCK, targetPos, targetSide);
        if (handler == null) return 0L;
        int amount = (int) Math.min(Integer.MAX_VALUE, maxAmount);
        if (amount <= 0) return 0L;
        try (Transaction tx = Transaction.openRoot()) {
            int inserted = handler.insert(amount, tx);
            if (inserted > 0) {
                tx.commit();
            }
            return inserted;
        }
    }

    /** 基于 NeoForge SnapshotJournal 的无复制安全方块 EnergyHandler。 */
    private static final class BlockEnergyHandler extends SnapshotJournal<Long> implements EnergyHandler {
        private final JREnergyStorage delegate;
        @Nullable
        private final Direction side;

        private BlockEnergyHandler(JREnergyStorage delegate, @Nullable Direction side) {
            this.delegate = delegate;
            this.side = side;
        }

        @Override
        protected Long createSnapshot() {
            return delegate.getEnergy();
        }

        @Override
        protected void revertToSnapshot(Long snapshot) {
            delegate.setEnergyDirect(snapshot);
        }

        @Override
        protected void onRootCommit(Long originalState) {
            delegate.onEnergyCommitted();
        }

        @Override
        public long getAmountAsLong() {
            return delegate.getEnergy();
        }

        @Override
        public long getCapacityAsLong() {
            return delegate.getEnergyCapacity();
        }

        @Override
        public int insert(int amount, TransactionContext transaction) {
            if (amount <= 0 || !delegate.canReceive(side)) return 0;
            long space = Math.max(0L, delegate.getEnergyCapacity() - delegate.getEnergy());
            int accepted = (int) Math.min(space, Math.min(amount, delegate.getMaxReceive()));
            if (accepted > 0) {
                updateSnapshots(transaction);
                delegate.setEnergyDirect(delegate.getEnergy() + accepted);
            }
            return accepted;
        }

        @Override
        public int extract(int amount, TransactionContext transaction) {
            if (amount <= 0 || !delegate.canExtract(side)) return 0;
            int extracted = (int) Math.min(delegate.getEnergy(), Math.min(amount, delegate.getMaxExtract()));
            if (extracted > 0) {
                updateSnapshots(transaction);
                delegate.setEnergyDirect(delegate.getEnergy() - extracted);
            }
            return extracted;
        }
    }

    /** 电动末地烛的 NeoForge EnergyHandler。 */
    private static final class ElectricRodEnergyHandler implements EnergyHandler {
        private final ElectricRodItem rod;
        private final ItemAccess access;

        private ElectricRodEnergyHandler(ElectricRodItem rod, ItemAccess access) {
            this.rod = rod;
            this.access = access;
        }

        @Override
        public long getAmountAsLong() {
            return rod.getStoredEnergy(access.getResource().toStack());
        }

        @Override
        public long getCapacityAsLong() {
            return rod.getEnergyCapacity(access.getResource().toStack());
        }

        @Override
        public int insert(int amount, TransactionContext transaction) {
            if (amount <= 0 || access.getAmount() != 1) return 0;
            ItemStack copy = access.getResource().toStack();
            long cur = rod.getStoredEnergy(copy);
            long cap = rod.getEnergyCapacity(copy);
            long rate = Math.max(rod.getEnergyMaxInput(copy), cap / 200L);
            int accepted = (int) Math.min(cap - cur, Math.min(amount, rate));
            if (accepted <= 0) return 0;
            rod.setStoredEnergy(copy, cur + accepted);
            return access.exchange(ItemResource.of(copy), 1, transaction) == 1 ? accepted : 0;
        }

        @Override
        public int extract(int amount, TransactionContext transaction) {
            return 0;
        }
    }

    /** 便携蓄电舱物品的 NeoForge EnergyHandler。 */
    private static final class PortableCellEnergyHandler implements EnergyHandler {
        private final ItemAccess access;

        private PortableCellEnergyHandler(ItemAccess access) {
            this.access = access;
        }

        @Override
        public long getAmountAsLong() {
            return MaggotEnergyCellBlockItem.getStoredEnergy(access.getResource().toStack());
        }

        @Override
        public long getCapacityAsLong() {
            return MaggotEnergyCellBlockEntity.CAPACITY;
        }

        @Override
        public int insert(int amount, TransactionContext transaction) {
            if (amount <= 0 || access.getAmount() != 1) return 0;
            ItemStack copy = access.getResource().toStack();
            long cur = MaggotEnergyCellBlockItem.getStoredEnergy(copy);
            int accepted = (int) Math.min(MaggotEnergyCellBlockEntity.CAPACITY - cur,
                    Math.min(amount, MaggotEnergyCellBlockEntity.MAX_TRANSFER));
            if (accepted <= 0) return 0;
            MaggotEnergyCellBlockItem.setStoredEnergy(copy, cur + accepted);
            return access.exchange(ItemResource.of(copy), 1, transaction) == 1 ? accepted : 0;
        }

        @Override
        public int extract(int amount, TransactionContext transaction) {
            if (amount <= 0 || access.getAmount() != 1) return 0;
            ItemStack copy = access.getResource().toStack();
            long cur = MaggotEnergyCellBlockItem.getStoredEnergy(copy);
            int extracted = (int) Math.min(cur, Math.min(amount, MaggotEnergyCellBlockEntity.MAX_TRANSFER));
            if (extracted <= 0) return 0;
            MaggotEnergyCellBlockItem.setStoredEnergy(copy, cur - extracted);
            return access.exchange(ItemResource.of(copy), 1, transaction) == 1 ? extracted : 0;
        }
    }

    /** 为蓄电舱充电座提供外部 NeoForge 科技模组物品充电支持。 */
    private static final class ExternalNeoForgeItemCharger implements JREnergyBridge.ExternalItemCharger {
        @Override
        public boolean isChargeable(ItemStack stack) {
            EnergyHandler handler = ItemAccess.forStack(stack).getCapability(Capabilities.Energy.ITEM);
            return handler != null && handler.getCapacityAsLong() > 0L;
        }

        @Override
        public long charge(ItemStack stack, long maxAmount) {
            ItemAccess access = ItemAccess.forStack(stack);
            EnergyHandler handler = access.getCapability(Capabilities.Energy.ITEM);
            if (handler == null) return 0L;
            int amount = (int) Math.min(Integer.MAX_VALUE, maxAmount);
            if (amount <= 0) return 0L;
            try (Transaction tx = Transaction.openRoot()) {
                int inserted = handler.insert(amount, tx);
                if (inserted > 0) {
                    tx.commit();
                    ItemStack updated = access.getResource().toStack();
                    if (ItemStack.isSameItem(stack, updated)) {
                        stack.applyComponents(updated.getComponentsPatch());
                    }
                }
                return inserted;
            }
        }

        @Override
        public long getStored(ItemStack stack) {
            EnergyHandler handler = ItemAccess.forStack(stack).getCapability(Capabilities.Energy.ITEM);
            return handler != null ? handler.getAmountAsLong() : 0L;
        }

        @Override
        public long getCapacity(ItemStack stack) {
            EnergyHandler handler = ItemAccess.forStack(stack).getCapability(Capabilities.Energy.ITEM);
            return handler != null ? handler.getCapacityAsLong() : 0L;
        }
    }
}
