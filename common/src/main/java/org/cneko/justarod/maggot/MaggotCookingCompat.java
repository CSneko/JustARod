package org.cneko.justarod.maggot;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Property;
import org.cneko.justarod.item.JRItems;

import java.util.Locale;

/**
 * 活体蛆娘烹饪兼容层（零硬依赖软联动）：
 * <ul>
 *   <li>原生支持本模组「田园铜边炖锅」、原版水炼药锅（下方需有热源）、原版点燃营火/灵魂营火；</li>
 *   <li>动态软联动农夫乐事（Farmer's Delight）及同类烹饪模组的厨锅（cooking_pot）、煎锅（skillet）、炉灶（stove）、砧板（cutting_board）与厨刀；</li>
 *   <li>识别各类调味配菜并计算汤底颜色与温泉泡澡彩蛋触发条件。</li>
 * </ul>
 */
public final class MaggotCookingCompat {

    private static final TagKey<Item> FD_KNIVES = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("farmersdelight", "tools/knives"));
    private static final TagKey<Item> COMMON_KNIVES = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("c", "tools/knife"));

    public enum CookwareKind {
        NONE(MaggotEntity.COOK_MODE_NONE, false, 0.0),
        JR_POT(MaggotEntity.COOK_MODE_SIMMER, true, 0.30),
        CAULDRON(MaggotEntity.COOK_MODE_SIMMER, true, 0.28),
        CAMPFIRE(MaggotEntity.COOK_MODE_SKILLET, false, 0.44),
        MOD_POT(MaggotEntity.COOK_MODE_SIMMER, true, 0.40),
        MOD_SKILLET(MaggotEntity.COOK_MODE_SKILLET, true, 0.14),
        MOD_STOVE(MaggotEntity.COOK_MODE_SKILLET, false, 1.01),
        MOD_CUTTING_BOARD(MaggotEntity.COOK_MODE_CUTTING_BOARD, false, 0.08);

        public final int defaultCookMode;
        public final boolean requiresHeatBelow;
        public final double entityOffsetY;

        CookwareKind(int defaultCookMode, boolean requiresHeatBelow, double entityOffsetY) {
            this.defaultCookMode = defaultCookMode;
            this.requiresHeatBelow = requiresHeatBelow;
            this.entityOffsetY = entityOffsetY;
        }

        public boolean isValid() {
            return this != NONE;
        }
    }

    private MaggotCookingCompat() {
    }

    /** 识别指定方块是否是支持的活烹厨具 */
    public static CookwareKind identifyCookware(BlockState state) {
        if (state.isAir()) return CookwareKind.NONE;
        Block block = state.getBlock();
        if (block instanceof MaggotCookingPotBlock) {
            return CookwareKind.JR_POT;
        }
        if (state.is(Blocks.WATER_CAULDRON)) {
            return CookwareKind.CAULDRON;
        }
        if (state.is(Blocks.CAMPFIRE) || state.is(Blocks.SOUL_CAMPFIRE)) {
            return state.getOptionalValue(CampfireBlock.LIT).orElse(false) ? CookwareKind.CAMPFIRE : CookwareKind.NONE;
        }

        Identifier id = BuiltInRegistries.BLOCK.getKey(block);
        String ns = id.getNamespace();
        if ("minecraft".equals(ns)) {
            return CookwareKind.NONE;
        }
        String path = id.getPath().toLowerCase(Locale.ROOT);
        if (path.contains("cutting_board") || path.contains("chopping_board")) {
            return CookwareKind.MOD_CUTTING_BOARD;
        }
        if (path.contains("cooking_pot") || path.contains("soup_pot") || path.contains("stew_pot")
                || path.contains("stockpot") || path.contains("hot_pot") || path.contains("crock_pot")
                || path.equals("pot") || path.contains("cauldron")) {
            return CookwareKind.MOD_POT;
        }
        if (path.contains("skillet") || path.contains("frying_pan") || path.contains("griddle")
                || path.contains("grill") || path.equals("pan")) {
            return CookwareKind.MOD_SKILLET;
        }
        if (path.contains("stove") || path.contains("range") || path.contains("burner")) {
            return isBlockLit(state) ? CookwareKind.MOD_STOVE : CookwareKind.NONE;
        }
        return CookwareKind.NONE;
    }

    /** 判断该位置的厨具当前是否处于可进行活体烹煮的状态（满足热源条件） */
    public static CookwareKind getActiveCookware(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        CookwareKind kind = identifyCookware(state);
        if (!kind.isValid()) return CookwareKind.NONE;
        if (kind.requiresHeatBelow && !isHeatSource(level, pos.below())) {
            return CookwareKind.NONE;
        }
        return kind;
    }

    /** 判断指定位置是否为有效热源（营火、火、岩浆、岩浆块、燃烧熔炉、农夫乐事炉灶等） */
    public static boolean isHeatSource(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.is(Blocks.FIRE) || state.is(Blocks.SOUL_FIRE)
                || state.is(Blocks.LAVA) || state.is(Blocks.MAGMA_BLOCK)) {
            return true;
        }
        if (state.is(Blocks.CAMPFIRE) || state.is(Blocks.SOUL_CAMPFIRE)) {
            return state.getOptionalValue(CampfireBlock.LIT).orElse(false);
        }
        if (state.getBlock() instanceof AbstractFurnaceBlock) {
            return state.getOptionalValue(BlockStateProperties.LIT).orElse(false);
        }
        Identifier id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        if (!"minecraft".equals(id.getNamespace())) {
            String path = id.getPath().toLowerCase(Locale.ROOT);
            if (path.contains("stove") || path.contains("burner") || path.contains("brazier")
                    || path.contains("firepit") || path.contains("heater") || path.contains("campfire")) {
                return isBlockLit(state);
            }
        }
        return false;
    }

    private static boolean isBlockLit(BlockState state) {
        if (state.hasProperty(BlockStateProperties.LIT)) {
            return state.getValue(BlockStateProperties.LIT);
        }
        for (Property<?> prop : state.getProperties()) {
            if ("lit".equals(prop.getName()) || "active".equals(prop.getName()) || "heated".equals(prop.getName())) {
                Object val = state.getValue(prop);
                if (val instanceof Boolean b) return b;
            }
        }
        return true;
    }

    /** 判断物品是否为厨刀 / 手术刀 / 切片利器（支持农夫乐事刀具标签、本模组手术刀及剑类） */
    public static boolean isCulinaryKnife(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (stack.is(JRItems.Companion.getSCALPEL())) return true;
        if (stack.is(FD_KNIVES) || stack.is(COMMON_KNIVES) || stack.is(ItemTags.SWORDS)) return true;
        Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        String path = id.getPath().toLowerCase(Locale.ROOT);
        return path.contains("knife") || path.contains("cleaver") || path.contains("blade") || path.contains("dagger");
    }

    /** 将可投加的调味料/配菜映射为标准调味键；返回空串表示非调味料 */
    public static String identifySeasoning(ItemStack stack) {
        if (stack.isEmpty()) return "";
        if (stack.is(Items.HONEY_BOTTLE) || stack.is(Items.HONEYCOMB)) return "honey";
        if (stack.is(Items.MILK_BUCKET)) return "milk";
        if (stack.is(Items.SUGAR) || stack.is(Items.SWEET_BERRIES) || stack.is(Items.CAKE) || stack.is(Items.COOKIE)) return "sweet";
        if (stack.is(Items.GLOW_BERRIES) || stack.is(Items.GLOW_INK_SAC)) return "glow";
        if (stack.is(Items.CHORUS_FRUIT)) return "chorus";
        if (stack.is(Items.ROTTEN_FLESH) || stack.is(Items.SPIDER_EYE) || stack.is(Items.FERMENTED_SPIDER_EYE)) return "rot";
        if (stack.is(Items.GOLDEN_APPLE) || stack.is(Items.ENCHANTED_GOLDEN_APPLE) || stack.is(Items.GOLDEN_CARROT)) return "gold";
        if (stack.is(Items.CARROT) || stack.is(Items.POTATO) || stack.is(Items.BAKED_POTATO)
                || stack.is(Items.BEETROOT) || stack.is(Items.BROWN_MUSHROOM) || stack.is(Items.RED_MUSHROOM)
                || stack.is(Items.EGG) || stack.is(Items.KELP)) return "veggie";
        if (stack.is(JRItems.Companion.getMAGGOT_NUTRIENT_GEL())) return "gel";

        // 软兼容农夫乐事等模组的常见农作物/蔬菜/乳制品/香辛料
        Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (!"minecraft".equals(id.getNamespace())) {
            String path = id.getPath().toLowerCase(Locale.ROOT);
            if (path.contains("milk") || path.contains("cream") || path.contains("butter")) return "milk";
            if (path.contains("honey") || path.contains("syrup")) return "honey";
            if (path.contains("onion") || path.contains("tomato") || path.contains("cabbage")
                    || path.contains("rice") || path.contains("garlic") || path.contains("pepper")
                    || path.contains("chili") || path.contains("spice") || path.contains("salt")) return "veggie";
        }
        return "";
    }

    public static String seasoningDisplayName(String key) {
        return switch (key) {
            case "honey" -> "蜂蜜";
            case "milk" -> "牛奶";
            case "sweet" -> "甜糖果";
            case "glow" -> "荧光浆果";
            case "chorus" -> "紫颂果";
            case "rot" -> "暗黑腐肉";
            case "gold" -> "秘制金果";
            case "gel" -> "粉白凝胶";
            case "veggie" -> "田园鲜蔬";
            default -> key;
        };
    }

    /** 消耗调味料后是否需要返还空容器（玻璃瓶 / 铁桶） */
    public static ItemStack containerRemainderForSeasoning(ItemStack stack) {
        if (stack.is(Items.HONEY_BOTTLE)) return new ItemStack(Items.GLASS_BOTTLE);
        if (stack.is(Items.MILK_BUCKET)) return new ItemStack(Items.BUCKET);
        return ItemStack.EMPTY;
    }

    /** 判断给定调味列表是否满足「温和温泉泡澡」彩蛋（需牛奶 + 蜂蜜或甜食，且无腐肉污染） */
    public static boolean isOnsenSeasoningCombo(java.util.Collection<String> seasonings) {
        boolean hasMilk = seasonings.contains("milk");
        boolean hasSweet = seasonings.contains("honey") || seasonings.contains("sweet") || seasonings.contains("gel");
        boolean hasRot = seasonings.contains("rot");
        return hasMilk && hasSweet && !hasRot;
    }
}
