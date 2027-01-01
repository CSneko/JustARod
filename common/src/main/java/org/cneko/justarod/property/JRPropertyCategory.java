package org.cneko.justarod.property;

/**
 * 身体属性分组（用于可视化面板的折叠分类展示）。
 */
public enum JRPropertyCategory {
    BASIC("basic", "基础与性别", "体力、基础性别特征与生殖结构"),
    PREGNANCY_CYCLE("pregnancy_cycle", "怀孕与生理周期", "孕期、胎儿、卵巢时钟、内膜厚度与避孕"),
    HORMONES("hormones", "内分泌与激素", "内外源雌二醇/孕酮/睾酮、阻断剂与 HRT 进度"),
    EXCRETION_LACTATION("excretion_lactation", "排泄与泌乳", "排泄、排尿括约肌、储奶量与泌乳刺激"),
    DISEASES("diseases", "疾病与病理", "感染性疾病、慢性病、肿瘤、疲劳与急症"),
    SURGERY("surgery", "外科与体质改造", "免疫状态、手术改造、雌转雄机制等"),
    BDSM("bdsm", "束缚与 BDSM", "各类束缚道具与禁交等状态剩余时间", true);

    private final String id;
    private final String displayName;
    private final String description;
    private final boolean requiresBdsm;

    JRPropertyCategory(String id, String displayName, String description) {
        this(id, displayName, description, false);
    }

    JRPropertyCategory(String id, String displayName, String description, boolean requiresBdsm) {
        this.id = id;
        this.displayName = displayName;
        this.description = description;
        this.requiresBdsm = requiresBdsm;
    }

    public String getId() {
        return id;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getDescription() {
        return description;
    }

    public boolean getRequiresBdsm() {
        return requiresBdsm;
    }
}
