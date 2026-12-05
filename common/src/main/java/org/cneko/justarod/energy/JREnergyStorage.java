package org.cneko.justarod.energy;

import net.minecraft.core.Direction;
import org.jetbrains.annotations.Nullable;

/**
 * JustARod 跨平台统一能量存储接口（1 E == 1 FE == 1 TeamReborn E）。
 * <p>
 * 平台适配层将其透明桥接到：
 * <ul>
 *   <li>Fabric：TeamReborn Energy 5.x ({@code EnergyStorage.SIDED})</li>
 *   <li>NeoForge：26.1.2 原生 Transfer API ({@code Capabilities.Energy.BLOCK} / {@code EnergyHandler})</li>
 * </ul>
 */
public interface JREnergyStorage {

    long getEnergy();

    long getEnergyCapacity();

    long getMaxReceive();

    long getMaxExtract();

    default boolean canReceive(@Nullable Direction side) {
        return getMaxReceive() > 0;
    }

    default boolean canExtract(@Nullable Direction side) {
        return getMaxExtract() > 0;
    }

    /**
     * 尝试注入能量。
     *
     * @param maxReceive 最大注入量（>= 0）
     * @param side       注入方向（可为 null）
     * @param simulate   为 true 时仅模拟不修改状态
     * @return 实际接受的能量
     */
    default long receiveEnergy(long maxReceive, @Nullable Direction side, boolean simulate) {
        if (maxReceive <= 0 || !canReceive(side)) return 0;
        long space = Math.max(0L, getEnergyCapacity() - getEnergy());
        long accepted = Math.min(space, Math.min(maxReceive, getMaxReceive()));
        if (!simulate && accepted > 0) {
            setEnergyDirect(getEnergy() + accepted);
            onEnergyCommitted();
        }
        return accepted;
    }

    /**
     * 尝试提取能量。
     *
     * @param maxExtract 最大提取量（>= 0）
     * @param side       提取方向（可为 null）
     * @param simulate   为 true 时仅模拟不修改状态
     * @return 实际提取的能量
     */
    default long extractEnergy(long maxExtract, @Nullable Direction side, boolean simulate) {
        if (maxExtract <= 0 || !canExtract(side)) return 0;
        long available = Math.max(0L, getEnergy());
        long extracted = Math.min(available, Math.min(maxExtract, getMaxExtract()));
        if (!simulate && extracted > 0) {
            setEnergyDirect(getEnergy() - extracted);
            onEnergyCommitted();
        }
        return extracted;
    }

    /**
     * 直接设置内部能量值（供平台事务回滚/提交使用，不主动触发同步）。
     */
    void setEnergyDirect(long energy);

    /**
     * 事务最终提交或状态变更后调用（负责 {@code setChanged()} 与客户端同步）。
     */
    void onEnergyCommitted();

    /**
     * 红石比较器读数（0..15）。
     */
    default int getComparatorSignal() {
        long cap = getEnergyCapacity();
        if (cap <= 0 || getEnergy() <= 0) return 0;
        return Math.min(15, 1 + (int) ((getEnergy() * 14L) / cap));
    }
}
