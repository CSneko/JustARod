package org.cneko.justarod.property

/**
 * 身体属性分组（用于可视化面板的折叠分类展示）。
 */
enum class JRPropertyCategory(
    val id: String,
    val displayName: String,
    val description: String,
    val requiresBdsm: Boolean = false
) {
    BASIC("basic", "基础与性别", "体力、基础性别特征与生殖结构"),
    PREGNANCY_CYCLE("pregnancy_cycle", "怀孕与生理周期", "孕期、胎儿、卵巢时钟、内膜厚度与避孕"),
    HORMONES("hormones", "内分泌与激素", "内外源雌二醇/孕酮/睾酮、阻断剂与 HRT 进度"),
    EXCRETION_LACTATION("excretion_lactation", "排泄与泌乳", "排泄、排尿括约肌、储奶量与泌乳刺激"),
    DISEASES("diseases", "疾病与病理", "感染性疾病、慢性病、肿瘤、疲劳与急症"),
    SURGERY("surgery", "外科与体质改造", "免疫状态、手术改造、雌转雄机制等"),
    BDSM("bdsm", "束缚与 BDSM", "各类束缚道具与禁交等状态剩余时间", requiresBdsm = true)
}

/**
 * 时间类属性的默认显示与编辑单位。
 * 注：MC 中 1 秒 = 20 tick，1 现实分钟 = 1200 tick，1 游戏天 = 24000 tick (20 现实分钟)。
 */
enum class JRTimeUnit(
    val ticksPerUnit: Double,
    val shortLabel: String,
    val quickStepAmount: Double,
    val quickStepLabel: String
) {
    SECONDS(20.0, "秒", 30.0, "+30秒"),
    MINUTES(1200.0, "分", 10.0, "+10分"),
    DAYS(24000.0, "天", 1.0, "+1天"),
    TICKS(1.0, "tick", 100.0, "+100t")
}
