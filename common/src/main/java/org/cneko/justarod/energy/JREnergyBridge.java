package org.cneko.justarod.energy;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.cneko.justarod.block.ascaris.AscarisNerveCordBlock;
import org.cneko.justarod.item.electric.ElectricRodItem;
import org.cneko.justarod.maggot.MaggotEnergyCellBlockEntity;
import org.cneko.justarod.maggot.MaggotEnergyCellBlockItem;
import org.cneko.justarod.maggot.MaggotIncubatorBlockEntity;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Queue;
import java.util.Set;

/**
 * 跨平台能量桥接与能量分发器：
 * <ul>
 *   <li>优先与模组内的 {@link JREnergyStorage}、{@link MaggotIncubatorBlockEntity}（恒温加速）、
 *       {@link AscarisNerveCordBlock}（蛔虫神经索生物导线）直连；</li>
 *   <li>通过平台注册的 {@link ExternalBlockPusher} 与 {@link ExternalItemCharger}，
 *       自动对接 Fabric TeamReborn Energy 5.x 与 NeoForge 26.1.2 原生 FE ({@code Capabilities.Energy})。</li>
 * </ul>
 */
public final class JREnergyBridge {

    public static final int MAX_BIO_WIRE_LENGTH = 16;

    @FunctionalInterface
    public interface ExternalBlockPusher {
        long push(Level level, BlockPos targetPos, Direction targetSide, long maxAmount);
    }

    public interface ExternalItemCharger {
        boolean isChargeable(ItemStack stack);

        long charge(ItemStack stack, long maxAmount);

        long getStored(ItemStack stack);

        long getCapacity(ItemStack stack);
    }

    private static volatile ExternalBlockPusher externalBlockPusher = (level, pos, side, max) -> 0L;
    private static volatile ExternalItemCharger externalItemCharger = new ExternalItemCharger() {
        @Override
        public boolean isChargeable(ItemStack stack) {
            return false;
        }

        @Override
        public long charge(ItemStack stack, long maxAmount) {
            return 0L;
        }

        @Override
        public long getStored(ItemStack stack) {
            return 0L;
        }

        @Override
        public long getCapacity(ItemStack stack) {
            return 0L;
        }
    };

    private JREnergyBridge() {
    }

    public static void registerPlatformBridge(ExternalBlockPusher pusher, ExternalItemCharger charger) {
        if (pusher != null) externalBlockPusher = pusher;
        if (charger != null) externalItemCharger = charger;
    }

    public static long pushToExternalBlock(Level level, BlockPos targetPos, Direction targetSide, long maxAmount) {
        if (maxAmount <= 0) return 0L;
        return Math.max(0L, externalBlockPusher.push(level, targetPos, targetSide, maxAmount));
    }

    /** 判断物品是否可在蓄电舱充电（电动末地烛 / 随身蓄电舱 / 外部科技模组带电物品）。 */
    public static boolean isChargeableItem(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (stack.getItem() instanceof ElectricRodItem) return true;
        if (stack.getItem() instanceof MaggotEnergyCellBlockItem) return true;
        return externalItemCharger.isChargeable(stack);
    }

    public static long getItemEnergy(ItemStack stack) {
        if (stack.isEmpty()) return 0L;
        if (stack.getItem() instanceof ElectricRodItem rod) {
            return rod.getStoredEnergy(stack);
        }
        if (stack.getItem() instanceof MaggotEnergyCellBlockItem) {
            return MaggotEnergyCellBlockItem.getStoredEnergy(stack);
        }
        return externalItemCharger.getStored(stack);
    }

    public static long getItemCapacity(ItemStack stack) {
        if (stack.isEmpty()) return 0L;
        if (stack.getItem() instanceof ElectricRodItem rod) {
            return rod.getEnergyCapacity(stack);
        }
        if (stack.getItem() instanceof MaggotEnergyCellBlockItem) {
            return MaggotEnergyCellBlockEntity.CAPACITY;
        }
        return externalItemCharger.getCapacity(stack);
    }

    /**
     * 为充电槽中的物品注入能量，返回实际充入量。
     */
    public static long chargeItem(ItemStack stack, long maxAmount) {
        if (stack.isEmpty() || maxAmount <= 0) return 0L;

        if (stack.getItem() instanceof ElectricRodItem rod) {
            long cur = rod.getStoredEnergy(stack);
            long cap = rod.getEnergyCapacity(stack);
            if (cur >= cap) return 0L;
            // 充电座高速快充：至少允许每 tick 充入容量的 0.5%（工业棒 10M 约 10 秒充满）
            long fastRate = Math.max(rod.getEnergyMaxInput(stack), cap / 200L);
            long accept = Math.min(cap - cur, Math.min(maxAmount, fastRate));
            if (accept > 0) {
                rod.setStoredEnergy(stack, cur + accept);
            }
            return accept;
        }

        if (stack.getItem() instanceof MaggotEnergyCellBlockItem) {
            long cur = MaggotEnergyCellBlockItem.getStoredEnergy(stack);
            long cap = MaggotEnergyCellBlockEntity.CAPACITY;
            if (cur >= cap) return 0L;
            long accept = Math.min(cap - cur, maxAmount);
            if (accept > 0) {
                MaggotEnergyCellBlockItem.setStoredEnergy(stack, cur + accept);
            }
            return accept;
        }

        return Math.max(0L, externalItemCharger.charge(stack, maxAmount));
    }

    /**
     * 从 {@code source} 向六面邻居分发能量（支持蓄电舱均衡、培养箱加速、蛔虫神经索生物导线与外部科技方块）。
     *
     * @return 本 tick 实际输出的能量总量
     */
    public static long distributeEnergy(Level level, BlockPos origin, JREnergyStorage source,
                                        long maxTotalPush, boolean equalizeSameCell) {
        if (level.isClientSide() || maxTotalPush <= 0 || source.getEnergy() <= 0) return 0L;

        long remaining = Math.min(maxTotalPush, source.getEnergy());
        long totalSent = 0L;

        for (Direction dir : Direction.values()) {
            if (remaining <= 0) break;
            if (!source.canExtract(dir)) continue;

            BlockPos neighborPos = origin.relative(dir);
            Direction intoSide = dir.getOpposite();

            long sent = tryPushDirect(level, origin, neighborPos, intoSide, source, remaining, equalizeSameCell);
            if (sent > 0) {
                remaining -= sent;
                totalSent += sent;
                continue;
            }

            // 蛔虫神经索生物导线：最多穿透 16 格神经索把生物电输送给远端用电器/蓄电舱/外部科技机器
            BlockState neighborState = level.getBlockState(neighborPos);
            if (neighborState.getBlock() instanceof AscarisNerveCordBlock) {
                long wired = pushThroughBioWire(level, origin, neighborPos, source, remaining, equalizeSameCell);
                if (wired > 0) {
                    remaining -= wired;
                    totalSent += wired;
                }
            }
        }
        return totalSent;
    }

    private static long tryPushDirect(Level level, BlockPos origin, BlockPos targetPos, Direction intoSide,
                                      JREnergyStorage source, long budget, boolean equalizeSameCell) {
        if (budget <= 0 || targetPos.equals(origin)) return 0L;
        BlockEntity be = level.getBlockEntity(targetPos);

        if (be instanceof JREnergyStorage target) {
            if (!target.canReceive(intoSide)) return 0L;
            long toSend = budget;
            if (equalizeSameCell && source instanceof MaggotEnergyCellBlockEntity && target instanceof MaggotEnergyCellBlockEntity) {
                long diff = source.getEnergy() - target.getEnergy();
                if (diff <= 1) return 0L;
                toSend = Math.min(toSend, diff / 2L);
            }
            long canExtract = source.extractEnergy(toSend, intoSide.getOpposite(), true);
            if (canExtract <= 0) return 0L;
            long accepted = target.receiveEnergy(canExtract, intoSide, false);
            if (accepted > 0) {
                source.extractEnergy(accepted, intoSide.getOpposite(), false);
            }
            return accepted;
        }

        if (be instanceof MaggotIncubatorBlockEntity incubator && incubator.hasEgg()) {
            long want = Math.min(budget, 20L);
            long canExtract = source.extractEnergy(want, intoSide.getOpposite(), true);
            if (canExtract <= 0) return 0L;
            long used = incubator.receivePowerBoost(canExtract);
            if (used > 0) {
                source.extractEnergy(used, intoSide.getOpposite(), false);
            }
            return used;
        }

        // 外部科技模组方块（Fabric TeamReborn Energy / NeoForge FE）
        long canExtract = source.extractEnergy(budget, intoSide.getOpposite(), true);
        if (canExtract <= 0) return 0L;
        long accepted = pushToExternalBlock(level, targetPos, intoSide, canExtract);
        if (accepted > 0) {
            source.extractEnergy(accepted, intoSide.getOpposite(), false);
        }
        return accepted;
    }

    private static long pushThroughBioWire(Level level, BlockPos origin, BlockPos startWire,
                                           JREnergyStorage source, long budget, boolean equalizeSameCell) {
        Set<BlockPos> visited = new HashSet<>();
        visited.add(origin);
        visited.add(startWire);

        Queue<BlockPos> queue = new ArrayDeque<>();
        queue.add(startWire);

        List<BlockPos> wires = new ArrayList<>();
        wires.add(startWire);

        long remaining = budget;
        long sentTotal = 0L;

        while (!queue.isEmpty() && remaining > 0 && wires.size() <= MAX_BIO_WIRE_LENGTH) {
            BlockPos cur = queue.poll();
            for (Direction dir : Direction.values()) {
                if (remaining <= 0) break;
                BlockPos next = cur.relative(dir);
                if (!visited.add(next)) continue;

                BlockState st = level.getBlockState(next);
                if (st.getBlock() instanceof AscarisNerveCordBlock) {
                    if (wires.size() < MAX_BIO_WIRE_LENGTH) {
                        wires.add(next);
                        queue.add(next);
                    }
                } else {
                    long sent = tryPushDirect(level, origin, next, dir.getOpposite(), source, remaining, equalizeSameCell);
                    if (sent > 0) {
                        remaining -= sent;
                        sentTotal += sent;
                    }
                }
            }
        }

        // 输电成功时让生物神经索周期性闪烁金色生物电脉冲
        if (sentTotal > 0 && (level.getGameTime() % 12L == 0L)) {
            for (BlockPos wirePos : wires) {
                BlockState ws = level.getBlockState(wirePos);
                if (ws.getBlock() instanceof AscarisNerveCordBlock cord && !ws.getValue(AscarisNerveCordBlock.EXCITED)) {
                    cord.excite(level, wirePos, ws);
                }
            }
        }
        return sentTotal;
    }

    public static String formatEnergy(long amount) {
        if (amount >= 1_000_000L) {
            return String.format(Locale.ROOT, "%.2fM", amount / 1_000_000.0);
        }
        if (amount >= 1_000L) {
            return String.format(Locale.ROOT, "%.1fk", amount / 1_000.0);
        }
        return Long.toString(amount);
    }
}
