package org.cneko.justarod.fabric.energy;

import net.fabricmc.fabric.api.transfer.v1.context.ContainerItemContext;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.item.base.SingleStackStorage;
import net.fabricmc.fabric.api.transfer.v1.storage.StoragePreconditions;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext;
import net.fabricmc.fabric.api.transfer.v1.transaction.base.SnapshotParticipant;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.cneko.justarod.block.JRBlockEntities;
import org.cneko.justarod.block.JRBlocks;
import org.cneko.justarod.energy.JREnergyBridge;
import org.cneko.justarod.energy.JREnergyStorage;
import org.cneko.justarod.item.JRItems;
import org.cneko.justarod.item.electric.ElectricRodItem;
import org.cneko.justarod.maggot.MaggotEnergyCellBlockEntity;
import org.cneko.justarod.maggot.MaggotEnergyCellBlockItem;
import org.jetbrains.annotations.Nullable;
import team.reborn.energy.api.EnergyStorage;

/**
 * Fabric 侧 TeamReborn Energy 5.x (26.1) 能量桥接：
 * <ul>
 *   <li>将蛆团温差反应堆与生物凝胶蓄电舱注册为标准 {@link EnergyStorage#SIDED} 方块能量端；</li>
 *   <li>将电动末地烛与便携生物凝胶蓄电舱注册为标准 {@link EnergyStorage#ITEM} 物品能量端；</li>
 *   <li>接入 {@link JREnergyBridge}，支持向任意 Fabric 科技模组的线缆/机器输电及为外部带电物品充电。</li>
 * </ul>
 */
public final class FabricEnergyBridge {

    private FabricEnergyBridge() {
    }

    public static void init() {
        // 1. 注册方块能量端（蛆团温差反应堆核心 + 匠魂式边缘端口 + 生物凝胶蓄电舱）
        EnergyStorage.SIDED.registerForBlockEntity(
                (be, side) -> new BlockEnergyAdapter(be, side),
                JRBlockEntities.INSTANCE.getMAGGOT_THERMO_REACTOR()
        );
        EnergyStorage.SIDED.registerForBlockEntity(
                (be, side) -> new BlockEnergyAdapter(be, side),
                JRBlockEntities.INSTANCE.getMAGGOT_REACTOR_PORT()
        );
        EnergyStorage.SIDED.registerForBlockEntity(
                (be, side) -> new BlockEnergyAdapter(be, side),
                JRBlockEntities.INSTANCE.getMAGGOT_ENERGY_CELL()
        );

        // 2. 注册物品能量端（三档电动末地烛 + 便携蓄电舱）
        EnergyStorage.ITEM.registerForItems(
                (stack, ctx) -> stack.getItem() instanceof ElectricRodItem rod
                        ? new ElectricRodEnergyAdapter(rod, ctx) : null,
                JRItems.Companion.getBASIC_ELECTRIC_ROD(),
                JRItems.Companion.getADVANCED_ELECTRIC_ROD(),
                JRItems.Companion.getINDUSTRIAL_ROD()
        );
        EnergyStorage.ITEM.registerForItems(
                (stack, ctx) -> new PortableCellEnergyAdapter(ctx),
                JRBlocks.MAGGOT_ENERGY_CELL.asItem()
        );

        // 3. 向 common 注册外部 Fabric 科技模组桥接
        JREnergyBridge.registerPlatformBridge(
                FabricEnergyBridge::pushToExternalBlock,
                new ExternalFabricItemCharger()
        );
    }

    private static long pushToExternalBlock(Level level, BlockPos targetPos, Direction targetSide, long maxAmount) {
        EnergyStorage target = EnergyStorage.SIDED.find(level, targetPos, targetSide);
        if (target == null || !target.supportsInsertion()) return 0L;
        try (Transaction tx = Transaction.openOuter()) {
            long inserted = target.insert(maxAmount, tx);
            if (inserted > 0L) {
                tx.commit();
            }
            return inserted;
        }
    }

    /** 基于 Fabric Transaction SnapshotParticipant 的无复制安全方块能量适配器。 */
    private static final class BlockEnergyAdapter extends SnapshotParticipant<Long> implements EnergyStorage {
        private final JREnergyStorage delegate;
        @Nullable
        private final Direction side;

        private BlockEnergyAdapter(JREnergyStorage delegate, @Nullable Direction side) {
            this.delegate = delegate;
            this.side = side;
        }

        @Override
        protected Long createSnapshot() {
            return delegate.getEnergy();
        }

        @Override
        protected void readSnapshot(Long snapshot) {
            delegate.setEnergyDirect(snapshot);
        }

        @Override
        protected void onFinalCommit() {
            delegate.onEnergyCommitted();
        }

        @Override
        public boolean supportsInsertion() {
            return delegate.canReceive(side);
        }

        @Override
        public long insert(long maxAmount, TransactionContext transaction) {
            StoragePreconditions.notNegative(maxAmount);
            if (!supportsInsertion() || maxAmount == 0L) return 0L;
            long space = Math.max(0L, delegate.getEnergyCapacity() - delegate.getEnergy());
            long accepted = Math.min(space, Math.min(maxAmount, delegate.getMaxReceive()));
            if (accepted > 0L) {
                updateSnapshots(transaction);
                delegate.setEnergyDirect(delegate.getEnergy() + accepted);
            }
            return accepted;
        }

        @Override
        public boolean supportsExtraction() {
            return delegate.canExtract(side);
        }

        @Override
        public long extract(long maxAmount, TransactionContext transaction) {
            StoragePreconditions.notNegative(maxAmount);
            if (!supportsExtraction() || maxAmount == 0L) return 0L;
            long extracted = Math.min(delegate.getEnergy(), Math.min(maxAmount, delegate.getMaxExtract()));
            if (extracted > 0L) {
                updateSnapshots(transaction);
                delegate.setEnergyDirect(delegate.getEnergy() - extracted);
            }
            return extracted;
        }

        @Override
        public long getAmount() {
            return delegate.getEnergy();
        }

        @Override
        public long getCapacity() {
            return delegate.getEnergyCapacity();
        }
    }

    /** 电动末地烛物品的 TeamReborn Energy 适配器。 */
    private static final class ElectricRodEnergyAdapter implements EnergyStorage {
        private final ElectricRodItem rod;
        private final ContainerItemContext ctx;

        private ElectricRodEnergyAdapter(ElectricRodItem rod, ContainerItemContext ctx) {
            this.rod = rod;
            this.ctx = ctx;
        }

        private ItemStack currentStack() {
            return ctx.getItemVariant().toStack();
        }

        @Override
        public boolean supportsInsertion() {
            return true;
        }

        @Override
        public long insert(long maxAmount, TransactionContext tx) {
            StoragePreconditions.notNegative(maxAmount);
            if (ctx.getAmount() != 1 || maxAmount == 0L) return 0L;
            ItemStack copy = currentStack();
            long cur = rod.getStoredEnergy(copy);
            long cap = rod.getEnergyCapacity(copy);
            long rate = Math.max(rod.getEnergyMaxInput(copy), cap / 200L);
            long accepted = Math.min(cap - cur, Math.min(maxAmount, rate));
            if (accepted <= 0L) return 0L;
            rod.setStoredEnergy(copy, cur + accepted);
            return ctx.exchange(ItemVariant.of(copy), 1, tx) == 1 ? accepted : 0L;
        }

        @Override
        public boolean supportsExtraction() {
            return false;
        }

        @Override
        public long extract(long maxAmount, TransactionContext tx) {
            return 0L;
        }

        @Override
        public long getAmount() {
            return rod.getStoredEnergy(currentStack());
        }

        @Override
        public long getCapacity() {
            return rod.getEnergyCapacity(currentStack());
        }
    }

    /** 便携生物凝胶蓄电舱物品的 TeamReborn Energy 适配器（支持外部科技充电台双向充放电）。 */
    private static final class PortableCellEnergyAdapter implements EnergyStorage {
        private final ContainerItemContext ctx;

        private PortableCellEnergyAdapter(ContainerItemContext ctx) {
            this.ctx = ctx;
        }

        private ItemStack currentStack() {
            return ctx.getItemVariant().toStack();
        }

        @Override
        public boolean supportsInsertion() {
            return true;
        }

        @Override
        public long insert(long maxAmount, TransactionContext tx) {
            StoragePreconditions.notNegative(maxAmount);
            if (ctx.getAmount() != 1 || maxAmount == 0L) return 0L;
            ItemStack copy = currentStack();
            long cur = MaggotEnergyCellBlockItem.getStoredEnergy(copy);
            long accepted = Math.min(MaggotEnergyCellBlockEntity.CAPACITY - cur,
                    Math.min(maxAmount, MaggotEnergyCellBlockEntity.MAX_TRANSFER));
            if (accepted <= 0L) return 0L;
            MaggotEnergyCellBlockItem.setStoredEnergy(copy, cur + accepted);
            return ctx.exchange(ItemVariant.of(copy), 1, tx) == 1 ? accepted : 0L;
        }

        @Override
        public boolean supportsExtraction() {
            return true;
        }

        @Override
        public long extract(long maxAmount, TransactionContext tx) {
            StoragePreconditions.notNegative(maxAmount);
            if (ctx.getAmount() != 1 || maxAmount == 0L) return 0L;
            ItemStack copy = currentStack();
            long cur = MaggotEnergyCellBlockItem.getStoredEnergy(copy);
            long extracted = Math.min(cur, Math.min(maxAmount, MaggotEnergyCellBlockEntity.MAX_TRANSFER));
            if (extracted <= 0L) return 0L;
            MaggotEnergyCellBlockItem.setStoredEnergy(copy, cur - extracted);
            return ctx.exchange(ItemVariant.of(copy), 1, tx) == 1 ? extracted : 0L;
        }

        @Override
        public long getAmount() {
            return MaggotEnergyCellBlockItem.getStoredEnergy(currentStack());
        }

        @Override
        public long getCapacity() {
            return MaggotEnergyCellBlockEntity.CAPACITY;
        }
    }

    /** 为蓄电舱充电座提供外部 Fabric 科技模组物品充电支持。 */
    private static final class ExternalFabricItemCharger implements JREnergyBridge.ExternalItemCharger {

        private static ContainerItemContext singleStackContext(ItemStack[] ref) {
            SingleStackStorage storage = new SingleStackStorage() {
                @Override
                protected ItemStack getStack() {
                    return ref[0];
                }

                @Override
                protected void setStack(ItemStack stack) {
                    ref[0] = stack;
                }
            };
            return ContainerItemContext.ofSingleSlot(storage);
        }

        @Override
        public boolean isChargeable(ItemStack stack) {
            ItemStack[] ref = new ItemStack[]{stack};
            EnergyStorage es = ContainerItemContext.withConstant(stack).find(EnergyStorage.ITEM);
            return es != null && es.supportsInsertion() && es.getCapacity() > 0L;
        }

        @Override
        public long charge(ItemStack stack, long maxAmount) {
            ItemStack[] ref = new ItemStack[]{stack.copy()};
            EnergyStorage es = singleStackContext(ref).find(EnergyStorage.ITEM);
            if (es == null || !es.supportsInsertion()) return 0L;
            try (Transaction tx = Transaction.openOuter()) {
                long inserted = es.insert(maxAmount, tx);
                if (inserted > 0L) {
                    tx.commit();
                    // 将更新后的组件同步回原 ItemStack（保证同物品引用组件更新）
                    if (ItemStack.isSameItem(stack, ref[0])) {
                        stack.applyComponents(ref[0].getComponentsPatch());
                    }
                }
                return inserted;
            }
        }

        @Override
        public long getStored(ItemStack stack) {
            EnergyStorage es = ContainerItemContext.withConstant(stack).find(EnergyStorage.ITEM);
            return es != null ? es.getAmount() : 0L;
        }

        @Override
        public long getCapacity(ItemStack stack) {
            EnergyStorage es = ContainerItemContext.withConstant(stack).find(EnergyStorage.ITEM);
            return es != null ? es.getCapacity() : 0L;
        }
    }
}
