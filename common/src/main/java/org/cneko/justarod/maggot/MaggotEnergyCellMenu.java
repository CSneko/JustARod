package org.cneko.justarod.maggot;

import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.cneko.justarod.energy.JREnergyBridge;
import org.cneko.justarod.entity.slime.JRMenus;

/**
 * 生物凝胶蓄电舱容器菜单：
 * <ul>
 *   <li>槽位 0：充电座槽位（仅接收可充电物品：电动末地烛 / 便携蓄电舱 / 外部科技模组带电物品，单格上限 1）；</li>
 *   <li>槽位 1..36：玩家背包与快捷栏，支持 Shift 一键快捷放入/取出充电物品；</li>
 *   <li>通过 {@link ContainerData} 实时同步蓄电舱精确 FE、当前充入功率与槽内物品电量百分比。</li>
 * </ul>
 */
public class MaggotEnergyCellMenu extends AbstractContainerMenu {

    public static final int CHARGE_SLOT_X = 96;
    public static final int CHARGE_SLOT_Y = 34;

    private static final int CHARGE_SLOT_INDEX = 0;
    private static final int PLAYER_INV_START = 1;
    private static final int PLAYER_INV_END = 28;
    private static final int HOTBAR_END = 37;

    private final Container container;
    private final ContainerData data;

    /** 客户端构造器（由 {@link JRMenus#MAGGOT_ENERGY_CELL_MENU} 工厂调用）。 */
    public MaggotEnergyCellMenu(int containerId, Inventory playerInventory) {
        this(containerId, playerInventory, new SimpleContainer(1), new SimpleContainerData(MaggotEnergyCellBlockEntity.DATA_COUNT));
    }

    /** 服务端构造器（直接绑定方块实体容器与同步数据）。 */
    public MaggotEnergyCellMenu(int containerId, Inventory playerInventory, Container container, ContainerData data) {
        super(JRMenus.MAGGOT_ENERGY_CELL_MENU, containerId);
        checkContainerSize(container, 1);
        checkContainerDataCount(data, MaggotEnergyCellBlockEntity.DATA_COUNT);
        this.container = container;
        this.data = data;

        // 0: 顶部充电槽
        this.addSlot(new Slot(container, 0, CHARGE_SLOT_X, CHARGE_SLOT_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return JREnergyBridge.isChargeableItem(stack);
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }
        });

        // 1..27: 玩家主背包
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));
            }
        }

        // 28..36: 玩家快捷栏
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInventory, col, 8 + col * 18, 142));
        }

        this.addDataSlots(data);
    }

    public long getEnergy() {
        long lo = data.get(MaggotEnergyCellBlockEntity.DATA_ENERGY_LOW) & 0xFFFFL;
        long hi = data.get(MaggotEnergyCellBlockEntity.DATA_ENERGY_HIGH) & 0xFFFFL;
        return Math.min(MaggotEnergyCellBlockEntity.CAPACITY, (hi << 16) | lo);
    }

    public long getCapacity() {
        return MaggotEnergyCellBlockEntity.CAPACITY;
    }

    public float getFillRatio() {
        return (float) ((double) getEnergy() / (double) MaggotEnergyCellBlockEntity.CAPACITY);
    }

    public int getFillPercent() {
        return (int) ((getEnergy() * 100L) / MaggotEnergyCellBlockEntity.CAPACITY);
    }

    public long getChargeRate() {
        long lo = data.get(MaggotEnergyCellBlockEntity.DATA_RATE_LOW) & 0xFFFFL;
        long hi = data.get(MaggotEnergyCellBlockEntity.DATA_RATE_HIGH) & 0xFFFFL;
        return (hi << 16) | lo;
    }

    public int getItemChargePercent() {
        return data.get(MaggotEnergyCellBlockEntity.DATA_ITEM_PERCENT);
    }

    public ItemStack getChargingStack() {
        return this.slots.get(CHARGE_SLOT_INDEX).getItem();
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack result = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot != null && slot.hasItem()) {
            ItemStack stack = slot.getItem();
            result = stack.copy();

            if (index == CHARGE_SLOT_INDEX) {
                if (!this.moveItemStackTo(stack, PLAYER_INV_START, HOTBAR_END, true)) {
                    return ItemStack.EMPTY;
                }
            } else {
                if (JREnergyBridge.isChargeableItem(stack) && !this.slots.get(CHARGE_SLOT_INDEX).hasItem()) {
                    if (!this.moveItemStackTo(stack, CHARGE_SLOT_INDEX, CHARGE_SLOT_INDEX + 1, false)) {
                        return ItemStack.EMPTY;
                    }
                } else if (index < PLAYER_INV_END) {
                    if (!this.moveItemStackTo(stack, PLAYER_INV_END, HOTBAR_END, false)) {
                        return ItemStack.EMPTY;
                    }
                } else if (!this.moveItemStackTo(stack, PLAYER_INV_START, PLAYER_INV_END, false)) {
                    return ItemStack.EMPTY;
                }
            }

            if (stack.isEmpty()) {
                slot.setByPlayer(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }

            if (stack.getCount() == result.getCount()) {
                return ItemStack.EMPTY;
            }
            slot.onTake(player, stack);
        }
        return result;
    }

    @Override
    public boolean stillValid(Player player) {
        return container.stillValid(player);
    }
}
