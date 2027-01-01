package org.cneko.justarod.item;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

/*
帕秋莉手册（Patchouli）联动：
手册物品 justarod:justarod_guide 由 Patchouli 根据 book.json 自动注册，
这里只负责构造与识别它，全程不直接引用 Patchouli 的类（仅用反射探测是否安装），
因此在未安装 Patchouli 时也能安全运行。
 */
public class JRGuideBook {
    public static final String BOOK_PATH = "justarod_guide";

    /** 手册 ID：对应 data/justarod/patchouli_books/justarod_guide/book.json */
    public static final Identifier BOOK_ID = Identifier.fromNamespaceAndPath("justarod", BOOK_PATH);

    // Patchouli 通用的指南书物品与其「书」数据组件
    private static final Identifier PATCHOULI_BOOK_ITEM_ID = Identifier.fromNamespaceAndPath("patchouli", "guide_book");
    private static final Identifier PATCHOULI_BOOK_COMPONENT_ID = Identifier.fromNamespaceAndPath("patchouli", "book");

    private static volatile Boolean patchouliLoaded;

    /** 反射探测 Patchouli 是否已安装，避免类加载依赖 */
    public static boolean isPatchouliLoaded() {
        Boolean loaded = patchouliLoaded;
        if (loaded == null) {
            synchronized (JRGuideBook.class) {
                loaded = patchouliLoaded;
                if (loaded == null) {
                    try {
                        Class.forName("vazkii.patchouli.api.PatchouliAPI");
                        loaded = true;
                    } catch (ClassNotFoundException ignored) {
                        loaded = false;
                    }
                    patchouliLoaded = loaded;
                }
            }
        }
        return loaded;
    }

    @SuppressWarnings("unchecked")
    private static @Nullable DataComponentType<Identifier> patchouliBookComponent() {
        if (!isPatchouliLoaded()) {
            return null;
        }
        return (DataComponentType<Identifier>) BuiltInRegistries.DATA_COMPONENT_TYPE.getValue(PATCHOULI_BOOK_COMPONENT_ID);
    }

    /**
     * 构造一本属于本模组的指南书。
     * Patchouli 未安装时返回空物品堆。
     */
    public static ItemStack createGuideBookStack() {
        if (!isPatchouliLoaded()) {
            return ItemStack.EMPTY;
        }
        Item guideBookItem = BuiltInRegistries.ITEM.getValue(PATCHOULI_BOOK_ITEM_ID);
        if (guideBookItem == Items.AIR) {
            return ItemStack.EMPTY;
        }
        DataComponentType<Identifier> bookComponent = patchouliBookComponent();
        if (bookComponent == null) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = new ItemStack(guideBookItem);
        stack.set(bookComponent, BOOK_ID);
        return stack;
    }

    /** 判断该物品堆是否为本模组的指南书 */
    public static boolean isOurGuideBook(ItemStack stack) {
        if (!isPatchouliLoaded() || stack.isEmpty()) {
            return false;
        }
        Item guideBookItem = BuiltInRegistries.ITEM.getValue(PATCHOULI_BOOK_ITEM_ID);
        if (guideBookItem == Items.AIR) {
            return false;
        }
        if (!stack.is(guideBookItem)) {
            return false;
        }
        DataComponentType<Identifier> bookComponent = patchouliBookComponent();
        if (bookComponent == null) {
            return false;
        }
        return Objects.equals(stack.get(bookComponent), BOOK_ID);
    }
}
