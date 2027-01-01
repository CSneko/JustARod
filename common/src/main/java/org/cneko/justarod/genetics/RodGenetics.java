package org.cneko.justarod.genetics;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import org.cneko.justarod.entity.RodEntity;
import org.cneko.toneko.common.mod.genetics.ToNekoLocus;
import org.cneko.toneko.common.mod.genetics.api.Allele;
import org.cneko.toneko.common.mod.genetics.api.GeneticsRegistry;
import org.cneko.toneko.common.mod.genetics.api.Locus;
import org.cneko.toneko.common.mod.genetics.api.SpeciesKaryotype;

import static org.cneko.justarod.Justarod.MODID;

/*
 * 长度、宽度、高潮强度...
 * 嗯？我在写什么怪东西？不管了，反正有人需要是吧！
 * 6号染色体管长短，7号染色体管粗细和爽感，每个基因都给一点加成，叠起来就厉害了
 */
public class RodGenetics {
    // ========== 基因座 (6号染色体 - 长度) ==========
    public static final Locus LENGTH_SLOT_0 = new Locus(Identifier.fromNamespaceAndPath(MODID, "length_slot_0"));
    public static final Locus LENGTH_SLOT_1 = new Locus(Identifier.fromNamespaceAndPath(MODID, "length_slot_1"));
    public static final Locus LENGTH_SLOT_2 = new Locus(Identifier.fromNamespaceAndPath(MODID, "length_slot_2"));

    // ========== 基因座 (7号染色体 - 宽度 & 高潮强度) ==========
    public static final Locus WIDTH_SLOT_0 = new Locus(Identifier.fromNamespaceAndPath(MODID, "width_slot_0"));
    public static final Locus WIDTH_SLOT_1 = new Locus(Identifier.fromNamespaceAndPath(MODID, "width_slot_1"));
    public static final Locus ORGASM_SLOT_0 = new Locus(Identifier.fromNamespaceAndPath(MODID, "orgasm_slot_0"));
    public static final Locus ORGASM_SLOT_1 = new Locus(Identifier.fromNamespaceAndPath(MODID, "orgasm_slot_1"));

    // ========== 等位基因 - 长度 (每人贡献一部分，多个可叠加) ==========

    // LENGTH_SLOT_0: +0.0 / +0.2 / +0.4
    public static final Allele LENGTH_0_NORMAL = new Allele(Identifier.fromNamespaceAndPath(MODID, "length_0_normal"), 10, null, null);
    public static final Allele LENGTH_0_LONGER = new Allele(Identifier.fromNamespaceAndPath(MODID, "length_0_longer"), 15,
            (entity, data) -> data.putDouble("length_0", 0.2),
            (entity, data) -> data.remove("length_0"));
    public static final Allele LENGTH_0_LONG = new Allele(Identifier.fromNamespaceAndPath(MODID, "length_0_long"), 5,
            (entity, data) -> data.putDouble("length_0", 0.4),
            (entity, data) -> data.remove("length_0"));

    // LENGTH_SLOT_1: +0.0 / +0.15 / +0.3
    public static final Allele LENGTH_1_NORMAL = new Allele(Identifier.fromNamespaceAndPath(MODID, "length_1_normal"), 10, null, null);
    public static final Allele LENGTH_1_LONGER = new Allele(Identifier.fromNamespaceAndPath(MODID, "length_1_longer"), 15,
            (entity, data) -> data.putDouble("length_1", 0.15),
            (entity, data) -> data.remove("length_1"));
    public static final Allele LENGTH_1_LONG = new Allele(Identifier.fromNamespaceAndPath(MODID, "length_1_long"), 5,
            (entity, data) -> data.putDouble("length_1", 0.3),
            (entity, data) -> data.remove("length_1"));

    // LENGTH_SLOT_2: +0.0 / +0.1 / +0.25
    public static final Allele LENGTH_2_NORMAL = new Allele(Identifier.fromNamespaceAndPath(MODID, "length_2_normal"), 10, null, null);
    public static final Allele LENGTH_2_LONGER = new Allele(Identifier.fromNamespaceAndPath(MODID, "length_2_longer"), 15,
            (entity, data) -> data.putDouble("length_2", 0.1),
            (entity, data) -> data.remove("length_2"));
    public static final Allele LENGTH_2_LONG = new Allele(Identifier.fromNamespaceAndPath(MODID, "length_2_long"), 5,
            (entity, data) -> data.putDouble("length_2", 0.25),
            (entity, data) -> data.remove("length_2"));

    // ========== 等位基因 - 宽度 (每人贡献一部分，多个可叠加) ==========

    // WIDTH_SLOT_0: +0.0 / +0.2 / +0.35
    public static final Allele WIDTH_0_NORMAL = new Allele(Identifier.fromNamespaceAndPath(MODID, "width_0_normal"), 10, null, null);
    public static final Allele WIDTH_0_WIDER = new Allele(Identifier.fromNamespaceAndPath(MODID, "width_0_wider"), 15,
            (entity, data) -> data.putDouble("width_0", 0.2),
            (entity, data) -> data.remove("width_0"));
    public static final Allele WIDTH_0_THICK = new Allele(Identifier.fromNamespaceAndPath(MODID, "width_0_thick"), 5,
            (entity, data) -> data.putDouble("width_0", 0.35),
            (entity, data) -> data.remove("width_0"));

    // WIDTH_SLOT_1: +0.0 / +0.15 / +0.25
    public static final Allele WIDTH_1_NORMAL = new Allele(Identifier.fromNamespaceAndPath(MODID, "width_1_normal"), 10, null, null);
    public static final Allele WIDTH_1_WIDER = new Allele(Identifier.fromNamespaceAndPath(MODID, "width_1_wider"), 15,
            (entity, data) -> data.putDouble("width_1", 0.15),
            (entity, data) -> data.remove("width_1"));
    public static final Allele WIDTH_1_THICK = new Allele(Identifier.fromNamespaceAndPath(MODID, "width_1_thick"), 5,
            (entity, data) -> data.putDouble("width_1", 0.25),
            (entity, data) -> data.remove("width_1"));

    // ========== 等位基因 - 高潮强度 (每人贡献一部分，多个可叠加) ==========

    // ORGASM_SLOT_0: 基础 +0.0 / +0.5 / +1.0
    public static final Allele ORGASM_0_NORMAL = new Allele(Identifier.fromNamespaceAndPath(MODID, "orgasm_0_normal"), 10, null, null);
    public static final Allele ORGASM_0_STRONG = new Allele(Identifier.fromNamespaceAndPath(MODID, "orgasm_0_strong"), 15,
            (entity, data) -> data.putDouble("orgasm_0", 0.5),
            (entity, data) -> data.remove("orgasm_0"));
    public static final Allele ORGASM_0_INTENSE = new Allele(Identifier.fromNamespaceAndPath(MODID, "orgasm_0_intense"), 5,
            (entity, data) -> data.putDouble("orgasm_0", 1.0),
            (entity, data) -> data.remove("orgasm_0"));

    // ORGASM_SLOT_1: 基础 +0.0 / +0.3 / +0.6
    public static final Allele ORGASM_1_NORMAL = new Allele(Identifier.fromNamespaceAndPath(MODID, "orgasm_1_normal"), 10, null, null);
    public static final Allele ORGASM_1_SENSITIVE = new Allele(Identifier.fromNamespaceAndPath(MODID, "orgasm_1_sensitive"), 15,
            (entity, data) -> data.putDouble("orgasm_1", 0.3),
            (entity, data) -> data.remove("orgasm_1"));
    public static final Allele ORGASM_1_HYPER = new Allele(Identifier.fromNamespaceAndPath(MODID, "orgasm_1_hyper"), 5,
            (entity, data) -> data.putDouble("orgasm_1", 0.6),
            (entity, data) -> data.remove("orgasm_1"));

    // ========== 核型 ==========
    // 一共7对染色体，6号上挂3个长度基因，7号上挂2个宽度+2个高潮强度基因
    public static final SpeciesKaryotype KARYOTYPE = new SpeciesKaryotype(ToNekoLocus.BASE_MOB_KARYOTYPE, 2)
            .bindLocus(6, LENGTH_SLOT_0)
            .bindLocus(6, LENGTH_SLOT_1)
            .bindLocus(6, LENGTH_SLOT_2)
            .bindLocus(7, WIDTH_SLOT_0)
            .bindLocus(7, WIDTH_SLOT_1)
            .bindLocus(7, ORGASM_SLOT_0)
            .bindLocus(7, ORGASM_SLOT_1);

    public static void init() {
        // 注册基因座
        GeneticsRegistry.registerLocus(LENGTH_SLOT_0);
        GeneticsRegistry.registerLocus(LENGTH_SLOT_1);
        GeneticsRegistry.registerLocus(LENGTH_SLOT_2);
        GeneticsRegistry.registerLocus(WIDTH_SLOT_0);
        GeneticsRegistry.registerLocus(WIDTH_SLOT_1);
        GeneticsRegistry.registerLocus(ORGASM_SLOT_0);
        GeneticsRegistry.registerLocus(ORGASM_SLOT_1);

        // 注册等位基因 - 长度
        GeneticsRegistry.registerAllele(LENGTH_0_NORMAL);
        GeneticsRegistry.registerAllele(LENGTH_0_LONGER);
        GeneticsRegistry.registerAllele(LENGTH_0_LONG);
        GeneticsRegistry.registerAllele(LENGTH_1_NORMAL);
        GeneticsRegistry.registerAllele(LENGTH_1_LONGER);
        GeneticsRegistry.registerAllele(LENGTH_1_LONG);
        GeneticsRegistry.registerAllele(LENGTH_2_NORMAL);
        GeneticsRegistry.registerAllele(LENGTH_2_LONGER);
        GeneticsRegistry.registerAllele(LENGTH_2_LONG);

        // 注册等位基因 - 宽度
        GeneticsRegistry.registerAllele(WIDTH_0_NORMAL);
        GeneticsRegistry.registerAllele(WIDTH_0_WIDER);
        GeneticsRegistry.registerAllele(WIDTH_0_THICK);
        GeneticsRegistry.registerAllele(WIDTH_1_NORMAL);
        GeneticsRegistry.registerAllele(WIDTH_1_WIDER);
        GeneticsRegistry.registerAllele(WIDTH_1_THICK);

        // 注册等位基因 - 高潮强度
        GeneticsRegistry.registerAllele(ORGASM_0_NORMAL);
        GeneticsRegistry.registerAllele(ORGASM_0_STRONG);
        GeneticsRegistry.registerAllele(ORGASM_0_INTENSE);
        GeneticsRegistry.registerAllele(ORGASM_1_NORMAL);
        GeneticsRegistry.registerAllele(ORGASM_1_SENSITIVE);
        GeneticsRegistry.registerAllele(ORGASM_1_HYPER);

        // 注册核型
        GeneticsRegistry.registerKaryotype(RodEntity.class, KARYOTYPE);

        // 野生基因池 - 长度槽位 (权值: 普通60% / 较长25% / 长15%)
        addWild(LENGTH_SLOT_0.id(), LENGTH_0_NORMAL.getId(), 60);
        addWild(LENGTH_SLOT_0.id(), LENGTH_0_LONGER.getId(), 25);
        addWild(LENGTH_SLOT_0.id(), LENGTH_0_LONG.getId(), 15);

        addWild(LENGTH_SLOT_1.id(), LENGTH_1_NORMAL.getId(), 60);
        addWild(LENGTH_SLOT_1.id(), LENGTH_1_LONGER.getId(), 25);
        addWild(LENGTH_SLOT_1.id(), LENGTH_1_LONG.getId(), 15);

        addWild(LENGTH_SLOT_2.id(), LENGTH_2_NORMAL.getId(), 60);
        addWild(LENGTH_SLOT_2.id(), LENGTH_2_LONGER.getId(), 25);
        addWild(LENGTH_SLOT_2.id(), LENGTH_2_LONG.getId(), 15);

        // 野生基因池 - 宽度槽位
        addWild(WIDTH_SLOT_0.id(), WIDTH_0_NORMAL.getId(), 60);
        addWild(WIDTH_SLOT_0.id(), WIDTH_0_WIDER.getId(), 25);
        addWild(WIDTH_SLOT_0.id(), WIDTH_0_THICK.getId(), 15);

        addWild(WIDTH_SLOT_1.id(), WIDTH_1_NORMAL.getId(), 60);
        addWild(WIDTH_SLOT_1.id(), WIDTH_1_WIDER.getId(), 25);
        addWild(WIDTH_SLOT_1.id(), WIDTH_1_THICK.getId(), 15);

        // 野生基因池 - 高潮强度槽位
        addWild(ORGASM_SLOT_0.id(), ORGASM_0_NORMAL.getId(), 60);
        addWild(ORGASM_SLOT_0.id(), ORGASM_0_STRONG.getId(), 25);
        addWild(ORGASM_SLOT_0.id(), ORGASM_0_INTENSE.getId(), 15);

        addWild(ORGASM_SLOT_1.id(), ORGASM_1_NORMAL.getId(), 60);
        addWild(ORGASM_SLOT_1.id(), ORGASM_1_SENSITIVE.getId(), 25);
        addWild(ORGASM_SLOT_1.id(), ORGASM_1_HYPER.getId(), 15);
    }

    // ========== 工具方法：从遗传数据计算合成加成 ==========

    /** 计算总长度加成 */
    public static double getTotalLengthBonus(CompoundTag data) {
        // 26.x：CompoundTag#getDouble 返回 Optional<Double>，用 getDoubleOr
        return data.getDoubleOr("length_0", 0.0)
                + data.getDoubleOr("length_1", 0.0)
                + data.getDoubleOr("length_2", 0.0);
    }

    /** 计算总宽度加成 */
    public static double getTotalWidthBonus(CompoundTag data) {
        return data.getDoubleOr("width_0", 0.0)
                + data.getDoubleOr("width_1", 0.0);
    }

    /** 计算高潮强度倍率 (基础 1.0 + 各基因贡献) */
    public static double getOrgasmMultiplier(CompoundTag data) {
        return 1.0 + data.getDoubleOr("orgasm_0", 0.0)
                + data.getDoubleOr("orgasm_1", 0.0);
    }

    // ========== 私有辅助 ==========

    private static void addWild(Identifier locusId, Identifier alleleId, int weight) {
        GeneticsRegistry.addWildAllele(locusId, alleleId, weight);
    }
}
