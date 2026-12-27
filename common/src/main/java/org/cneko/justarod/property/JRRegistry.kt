package org.cneko.justarod.property

import net.minecraft.world.entity.EntityType
import org.cneko.justarod.entity.BDSMable
import org.cneko.justarod.entity.Powerable
import org.cneko.justarod.entity.Pregnant
import java.util.Optional

object JRRegistry {
    val PROPERTIES = mutableListOf<JRProperty<*>>()

    // ==================== 1. 基础与性别状态 ====================
    val POWER = registerDouble(
        "power", "体力",
        { if (it is Powerable) it.power else 0.0 },
        { e, v -> if (e is Powerable) e.power = v },
        minVal = 0.0, maxVal = 1000.0, quickStep = 25.0,
        category = JRPropertyCategory.BASIC,
        description = "玩家当前体力值",
        requiresPower = true
    )
    val IS_MALE = registerBool(
        "is_male", "男性特征",
        { it.isMale }, { e, v -> e.isMale = v },
        category = JRPropertyCategory.BASIC,
        description = "是否具备男性生理特征（可同时为男/女）"
    )
    val IS_FEMALE = registerBool(
        "is_female", "女性特征",
        { it.isFemale }, { e, v -> e.isFemale = v },
        category = JRPropertyCategory.BASIC,
        description = "是否具备女性生理特征（可同时为男/女）"
    )
    val HAS_UTERUS = registerBool(
        "has_uterus", "拥有子宫",
        { it.hasUterus() }, { e, v -> e.setHasUterus(v) },
        category = JRPropertyCategory.BASIC,
        description = "是否拥有子宫（决定能否怀孕与拥有生理周期）"
    )
    val STERILIZATION = registerBool(
        "sterilization", "绝育状态",
        { it.isSterilization }, { e, v -> e.isSterilization = v },
        category = JRPropertyCategory.BASIC,
        description = "开启后无法受孕"
    )
    val HAS_HYMEN = registerBool(
        "has_hymen", "处女膜完整",
        { it.hasHymen() }, { e, v -> e.setHasHymen(v) },
        trueText = "完整", falseText = "已破裂",
        category = JRPropertyCategory.BASIC
    )

    // ==================== 2. 怀孕与生理周期 ====================
    val PREGNANT = registerTime(
        "pregnant", "剩余孕期",
        { it.pregnant }, { e, v -> e.pregnant = v },
        displayUnit = JRTimeUnit.DAYS,
        category = JRPropertyCategory.PREGNANCY_CYCLE,
        description = "怀孕倒计时，归零时分娩"
    )
    val BABY_COUNT = registerInt(
        "baby_count", "胎儿数量",
        { it.babyCount }, { e, v -> e.babyCount = v },
        minVal = 0, maxVal = 64, quickStep = 1,
        category = JRPropertyCategory.PREGNANCY_CYCLE,
        unitHint = "胎"
    )
    val CHILDREN_TYPE = registerOptEntity(
        "children_type", "胚胎类型",
        { Optional.ofNullable(it.childrenType) },
        { e, v -> e.childrenType = v.orElse(null) },
        category = JRPropertyCategory.PREGNANCY_CYCLE
    )
    val OVARIAN_CLOCK = registerTime(
        "ovarian_clock", "卵巢时钟",
        { it.ovarianClock }, { e, v -> e.ovarianClock = v },
        displayUnit = JRTimeUnit.DAYS,
        minTicks = 0, maxTicks = 336000,
        category = JRPropertyCategory.PREGNANCY_CYCLE,
        description = "生理周期计时器（0~14天一循环）"
    )
    val UTERINE_THICKNESS = registerFloat(
        "uterine_thickness", "子宫内膜厚度",
        { it.uterineThickness }, { e, v -> e.uterineThickness = v },
        minVal = 0f, maxVal = 100f, quickStep = 2f,
        category = JRPropertyCategory.PREGNANCY_CYCLE,
        unitHint = "mm",
        description = "激素撤退且内膜较厚时触发经期出血"
    )
    val MENSTRUATION_COMFORT = registerTime(
        "menstruation_comfort", "卫生巾有效时间",
        { it.menstruationComfort }, { e, v -> e.menstruationComfort = v },
        displayUnit = JRTimeUnit.SECONDS,
        category = JRPropertyCategory.PREGNANCY_CYCLE
    )
    val BRITH_CONTROLLING = registerTime(
        "brith_controlling", "避孕药效",
        { it.brithControlling }, { e, v -> e.brithControlling = v },
        displayUnit = JRTimeUnit.DAYS,
        category = JRPropertyCategory.PREGNANCY_CYCLE
    )

    // ==================== 3. 内分泌与激素 ====================
    val ENDO_E2 = registerFloat(
        "endo_e2", "内源雌二醇 (E2)",
        { it.endoE2 }, { e, v -> e.endoE2 = v },
        category = JRPropertyCategory.HORMONES,
        editable = false,
        unitHint = "pg/mL",
        description = "由体内腺体实时分泌（只读）"
    )
    val EXO_E2 = registerFloat(
        "exo_e2", "外源雌二醇 (E2)",
        { it.exoE2 }, { e, v -> e.exoE2 = v },
        minVal = 0f, maxVal = 5000f, quickStep = 50f,
        category = JRPropertyCategory.HORMONES,
        unitHint = "pg/mL",
        description = "外源摄入的雌二醇浓度（会自然代谢）"
    )
    val ENDO_P = registerFloat(
        "endo_p", "内源孕酮 (P)",
        { it.endoP }, { e, v -> e.endoP = v },
        category = JRPropertyCategory.HORMONES,
        editable = false,
        unitHint = "ng/mL",
        description = "由黄体/胎盘实时分泌（只读）"
    )
    val EXO_P = registerFloat(
        "exo_p", "外源孕酮 (P)",
        { it.exoP }, { e, v -> e.exoP = v },
        minVal = 0f, maxVal = 5000f, quickStep = 20f,
        category = JRPropertyCategory.HORMONES,
        unitHint = "ng/mL"
    )
    val ENDO_T = registerFloat(
        "endo_t", "内源睾酮 (T)",
        { it.endoT }, { e, v -> e.endoT = v },
        category = JRPropertyCategory.HORMONES,
        editable = false,
        unitHint = "ng/dL",
        description = "由体内腺体实时分泌（只读）"
    )
    val EXO_T = registerFloat(
        "exo_t", "外源睾酮 (T)",
        { it.exoT }, { e, v -> e.exoT = v },
        minVal = 0f, maxVal = 5000f, quickStep = 50f,
        category = JRPropertyCategory.HORMONES,
        unitHint = "ng/dL"
    )
    val EXO_BLOCKER = registerFloat(
        "exo_blocker", "激素阻断剂",
        { it.exoBlocker }, { e, v -> e.exoBlocker = v },
        minVal = 0f, maxVal = 5000f, quickStep = 50f,
        category = JRPropertyCategory.HORMONES,
        description = "抗雄/抗雌阻断剂浓度"
    )
    val HRT_MTF_PROGRESS = registerTime(
        "hrt_mtf_progress", "男转女 (MTF) 进度",
        { it.hrtMtfProgress }, { e, v -> e.hrtMtfProgress = v },
        displayUnit = JRTimeUnit.DAYS,
        category = JRPropertyCategory.HORMONES
    )
    val HRT_FTM_PROGRESS = registerTime(
        "hrt_ftm_progress", "女转男 (FTM) 进度",
        { it.hrtFtmProgress }, { e, v -> e.hrtFtmProgress = v },
        displayUnit = JRTimeUnit.DAYS,
        category = JRPropertyCategory.HORMONES
    )

    // ==================== 4. 排泄与泌乳 ====================
    val EXCRETION = registerTime(
        "excretion", "憋粑粑时间",
        { it.excretion }, { e, v -> e.excretion = v },
        displayUnit = JRTimeUnit.MINUTES,
        category = JRPropertyCategory.EXCRETION_LACTATION
    )
    val URINATION = registerTime(
        "urination", "憋尿时间",
        { it.urination }, { e, v -> e.urination = v },
        displayUnit = JRTimeUnit.MINUTES,
        category = JRPropertyCategory.EXCRETION_LACTATION
    )
    val URINARY_INCONTINENCE = registerTime(
        "urinary_incontinence", "尿失禁病程",
        { it.urinaryIncontinence }, { e, v -> e.urinaryIncontinence = v },
        isDisease = true,
        displayUnit = JRTimeUnit.DAYS,
        category = JRPropertyCategory.EXCRETION_LACTATION,
        description = "括约肌受损积累值（>2天轻度，>6天中度，>12天重度）"
    )
    val MILK = registerFloat(
        "milk", "当前储奶量",
        { it.milk }, { e, v -> e.milk = v },
        minVal = 0f, maxVal = 10000f, quickStep = 100f,
        category = JRPropertyCategory.EXCRETION_LACTATION,
        unitHint = "mL"
    )
    val MASTITIS = registerTime(
        "mastitis", "乳腺炎病程",
        { it.mastitis }, { e, v -> e.mastitis = v },
        isDisease = true,
        displayUnit = JRTimeUnit.DAYS,
        category = JRPropertyCategory.EXCRETION_LACTATION
    )
    val LACTATION_STIMULATION = registerTime(
        "lactation_stimulation", "泌乳刺激度",
        { it.lactationStimulation }, { e, v -> e.lactationStimulation = v },
        displayUnit = JRTimeUnit.MINUTES,
        category = JRPropertyCategory.EXCRETION_LACTATION
    )

    // ==================== 5. 疾病与病理 (数值类 + 布尔类) ====================
    val FATIGUE = registerFatigue(
        "fatigue", "疲劳值",
        { it.fatigue }, { e, v -> e.fatigue = v },
        category = JRPropertyCategory.DISEASES,
        description = "熬夜积累的疲劳时间"
    )
    val AIDS = registerTime(
        "aids", "艾滋病",
        { it.aids }, { e, v -> e.aids = v },
        isDisease = true, displayUnit = JRTimeUnit.DAYS, category = JRPropertyCategory.DISEASES
    )
    val HPV = registerTime(
        "hpv", "HPV感染",
        { it.hpv }, { e, v -> e.hpv = v },
        isDisease = true, displayUnit = JRTimeUnit.DAYS, category = JRPropertyCategory.DISEASES
    )
    val SYPHILIS = registerTime(
        "syphilis", "梅毒",
        { it.syphilis }, { e, v -> e.syphilis = v },
        isDisease = true, displayUnit = JRTimeUnit.DAYS, category = JRPropertyCategory.DISEASES
    )
    val UTERINE_COLD = registerTime(
        "uterine_cold", "宫寒",
        { it.uterineCold }, { e, v -> e.uterineCold = v },
        isDisease = true, displayUnit = JRTimeUnit.DAYS, category = JRPropertyCategory.DISEASES
    )
    val URETHRITIS = registerTime(
        "urethritis", "尿道炎",
        { it.urethritis }, { e, v -> e.urethritis = v },
        isDisease = true, displayUnit = JRTimeUnit.DAYS, category = JRPropertyCategory.DISEASES
    )
    val PROSTATITIS = registerTime(
        "prostatitis", "前列腺炎",
        { it.prostatitis }, { e, v -> e.prostatitis = v },
        isDisease = true, displayUnit = JRTimeUnit.DAYS, category = JRPropertyCategory.DISEASES
    )
    val HEMORRHOIDS = registerTime(
        "hemorrhoids", "痔疮",
        { it.hemorrhoids }, { e, v -> e.hemorrhoids = v },
        isDisease = true, displayUnit = JRTimeUnit.DAYS, category = JRPropertyCategory.DISEASES
    )
    val PARONYCHIA = registerTime(
        "paronychia", "甲沟炎",
        { it.paronychia }, { e, v -> e.paronychia = v },
        isDisease = true, displayUnit = JRTimeUnit.DAYS, category = JRPropertyCategory.DISEASES,
        description = "2天红肿 / 5天化脓 / 8天重度 / 12天危险期"
    )
    val CATARACT = registerTime(
        "cataract", "白内障",
        { it.cataract }, { e, v -> e.cataract = v },
        isDisease = true, displayUnit = JRTimeUnit.DAYS, category = JRPropertyCategory.DISEASES
    )
    val OVARIAN_CANCER = registerTime(
        "ovarian_cancer", "卵巢癌",
        { it.ovarianCancer }, { e, v -> e.ovarianCancer = v },
        isDisease = true, displayUnit = JRTimeUnit.DAYS, category = JRPropertyCategory.DISEASES
    )
    val BREAST_CANCER = registerTime(
        "breast_cancer", "乳腺癌",
        { it.breastCancer }, { e, v -> e.breastCancer = v },
        isDisease = true, displayUnit = JRTimeUnit.DAYS, category = JRPropertyCategory.DISEASES
    )
    val CORPUS_LUTEUM_RUPTURE = registerTime(
        "corpus_luteum_rupture", "黄体破裂内出血",
        { it.corpusLuteumRupture }, { e, v -> e.corpusLuteumRupture = v },
        isDisease = true, displayUnit = JRTimeUnit.MINUTES, category = JRPropertyCategory.DISEASES
    )
    val VAGINAL_ATROPHY = registerTime(
        "vaginal_atrophy", "生殖道萎缩病程",
        { it.vaginalAtrophy }, { e, v -> e.vaginalAtrophy = v },
        isDisease = true, displayUnit = JRTimeUnit.DAYS, category = JRPropertyCategory.DISEASES
    )
    val ASCARIS = registerTime(
        "ascaris", "蛔虫感染",
        { it.ascaris }, { e, v -> e.ascaris = v },
        isDisease = true, displayUnit = JRTimeUnit.DAYS, category = JRPropertyCategory.DISEASES
    )
    val HAS_HOSTED_ASCARIS = registerBool(
        "has_hosted_ascaris", "体内共生寄宿",
        { it.hasHostedAscaris() }, { e, v -> e.setHasHostedAscaris(v) },
        category = JRPropertyCategory.DISEASES,
        editable = false,
        description = "体内共生蛔虫娘状态（由专门机制管理）"
    )
    val PCOS = registerBool(
        "pcos", "多囊卵巢综合征",
        { it.isPCOS }, { e, v -> e.isPCOS = v },
        isDisease = true, category = JRPropertyCategory.DISEASES
    )
    val ECTOPIC_PREGNANCY = registerBool(
        "ectopic_pregnancy", "宫外孕",
        { it.isEctopicPregnancy }, { e, v -> e.isEctopicPregnancy = v },
        isDisease = true, category = JRPropertyCategory.DISEASES
    )
    val HYDATIDIFORM_MOLE = registerBool(
        "hydatidiform_mole", "葡萄胎",
        { it.isHydatidiformMole }, { e, v -> e.isHydatidiformMole = v },
        isDisease = true, category = JRPropertyCategory.DISEASES
    )
    val IMPERFORATE_HYMEN = registerBool(
        "imperforate_hymen", "处女膜闭锁",
        { it.isImperforateHymen() }, { e, v -> e.setImperforateHymen(v) },
        isDisease = true, category = JRPropertyCategory.DISEASES
    )
    val SEVERE_RUPTURE = registerBool(
        "severe_rupture", "重症黄体破裂",
        { it.isSevereCorpusLuteumRupture }, { e, v -> e.isSevereCorpusLuteumRupture = v },
        isDisease = true, category = JRPropertyCategory.DISEASES
    )

    // ==================== 6. 外科特征 / 体质改造 ====================
    val IMMUNE_AIDS = registerBool(
        "immune_aids", "艾滋病免疫",
        { it.isImmune2Aids }, { e, v -> e.isImmune2Aids = v },
        category = JRPropertyCategory.SURGERY
    )
    val IMMUNE_HPV = registerBool(
        "immune_hpv", "HPV免疫",
        { it.isImmune2HPV }, { e, v -> e.isImmune2HPV = v },
        category = JRPropertyCategory.SURGERY
    )
    val ORCHIECTOMY = registerBool(
        "orchiectomy", "睾丸切除",
        { it.isOrchiectomy }, { e, v -> e.isOrchiectomy = v },
        isDisease = true, category = JRPropertyCategory.SURGERY
    )
    val AMPUTATED = registerBool(
        "amputated", "截肢",
        { it.isAmputated }, { e, v -> e.isAmputated = v },
        isDisease = true, category = JRPropertyCategory.SURGERY
    )
    val NAIL_REMOVED = registerBool(
        "nail_removed", "趾甲脱落",
        { it.isNailRemoved }, { e, v -> e.isNailRemoved = v },
        isDisease = true, category = JRPropertyCategory.SURGERY
    )
    val NAIL_REGROW_TIME = registerTime(
        "nail_regrow_time", "趾甲再生剩余",
        { it.nailRegrowTime }, { e, v -> e.nailRegrowTime = v },
        displayUnit = JRTimeUnit.DAYS,
        category = JRPropertyCategory.SURGERY
    )
    val PROTOGYNY_ENABLED = registerBool(
        "protogyny_enabled", "雌转雄体质启用",
        { it.isProtogynyEnabled }, { e, v -> e.isProtogynyEnabled = v },
        category = JRPropertyCategory.SURGERY
    )
    val UNDERGOING_PROTOGYNY = registerBool(
        "undergoing_protogyny", "正在雌转雄",
        { it.isUndergoingProtogyny }, { e, v -> e.isUndergoingProtogyny = v },
        category = JRPropertyCategory.SURGERY
    )
    val PROTOGYNY_PROGRESS = registerInt(
        "protogyny_progress", "雌转雄进度",
        { it.protogynyProgress }, { e, v -> e.protogynyProgress = v },
        minVal = 0, maxVal = Pregnant.PROTOGYNY_TOTAL_DURATION, quickStep = 600,
        category = JRPropertyCategory.SURGERY,
        unitHint = "tick",
        description = "满值 ${Pregnant.PROTOGYNY_TOTAL_DURATION} tick 完成转换"
    )

    // ==================== 7. 束缚与 BDSM ====================
    val BDSM_BALL_MOUTH = registerBdsmTime(
        "bdsm_ball_mouth", "口球",
        { (it as? BDSMable)?.ballMouth ?: 0 },
        { e, v -> (e as? BDSMable)?.ballMouth = v }
    )
    val BDSM_ELECTRIC_SHOCK = registerBdsmTime(
        "bdsm_electric_shock", "电击",
        { (it as? BDSMable)?.electricShock ?: 0 },
        { e, v -> (e as? BDSMable)?.electricShock = v }
    )
    val BDSM_BUNDLED = registerBdsmTime(
        "bdsm_bundled", "捆绑",
        { (it as? BDSMable)?.bundled ?: 0 },
        { e, v -> (e as? BDSMable)?.bundled = v }
    )
    val BDSM_EYE_PATCH = registerBdsmTime(
        "bdsm_eye_patch", "眼罩",
        { (it as? BDSMable)?.eyePatch ?: 0 },
        { e, v -> (e as? BDSMable)?.eyePatch = v }
    )
    val BDSM_EARPLUG = registerBdsmTime(
        "bdsm_earplug", "耳塞",
        { (it as? BDSMable)?.earplug ?: 0 },
        { e, v -> (e as? BDSMable)?.earplug = v }
    )
    val BDSM_HANDCUFFED = registerBdsmTime(
        "bdsm_handcuffed", "手铐",
        { (it as? BDSMable)?.handcuffed ?: 0 },
        { e, v -> (e as? BDSMable)?.handcuffed = v }
    )
    val BDSM_SHACKLED = registerBdsmTime(
        "bdsm_shackled", "脚镣",
        { (it as? BDSMable)?.shackled ?: 0 },
        { e, v -> (e as? BDSMable)?.shackled = v }
    )
    val BDSM_NO_MATING_PLZ = registerBdsmTime(
        "bdsm_no_mating_plz", "禁交",
        { (it as? BDSMable)?.noMatingPlz ?: 0 },
        { e, v -> (e as? BDSMable)?.noMatingPlz = v }
    )

    // ===== 内部辅助注册方法 =====
    private fun registerBool(
        name: String,
        desc: String,
        get: (Pregnant) -> Boolean,
        set: (Pregnant, Boolean) -> Unit,
        trueText: String = "是",
        falseText: String = "否",
        isDisease: Boolean = false,
        category: JRPropertyCategory = JRPropertyCategory.BASIC,
        editable: Boolean = true,
        description: String = ""
    ): JRProperty<Boolean> {
        val p = JRBoolProperty(name, desc, get, set, trueText, falseText, isDisease, category, editable, description)
        PROPERTIES.add(p)
        return p
    }

    private fun registerTime(
        name: String,
        desc: String,
        get: (Pregnant) -> Int,
        set: (Pregnant, Int) -> Unit,
        isDisease: Boolean = false,
        displayUnit: JRTimeUnit = JRTimeUnit.MINUTES,
        minTicks: Int = 0,
        maxTicks: Int = 20 * 60 * 60 * 24 * 30,
        category: JRPropertyCategory = JRPropertyCategory.DISEASES,
        editable: Boolean = true,
        description: String = ""
    ): JRProperty<Int> {
        val p = JRTimeProperty(name, desc, get, set, isDisease, displayUnit, minTicks, maxTicks, category, editable, description)
        PROPERTIES.add(p)
        return p
    }

    private fun registerBdsmTime(
        name: String,
        desc: String,
        get: (Pregnant) -> Int,
        set: (Pregnant, Int) -> Unit
    ): JRProperty<Int> {
        val p = JRTimeProperty(
            name = name,
            displayName = desc,
            getter = get,
            setter = set,
            isDisease = false,
            displayUnit = JRTimeUnit.SECONDS,
            category = JRPropertyCategory.BDSM,
            description = "束缚状态剩余时长（默认单位：秒）",
            requiresBdsm = true
        )
        PROPERTIES.add(p)
        return p
    }

    private fun registerFatigue(
        name: String,
        desc: String,
        get: (Pregnant) -> Int,
        set: (Pregnant, Int) -> Unit,
        category: JRPropertyCategory = JRPropertyCategory.DISEASES,
        description: String = ""
    ): JRProperty<Int> {
        val p = JRFatigueProperty(name, desc, get, set, category, description)
        PROPERTIES.add(p)
        return p
    }

    private fun registerInt(
        name: String,
        desc: String,
        get: (Pregnant) -> Int,
        set: (Pregnant, Int) -> Unit,
        minVal: Int = 0,
        maxVal: Int = Int.MAX_VALUE,
        quickStep: Int = 1,
        category: JRPropertyCategory = JRPropertyCategory.BASIC,
        editable: Boolean = true,
        unitHint: String = "",
        description: String = ""
    ): JRProperty<Int> {
        val p = JRIntProperty(name, desc, get, set, minVal, maxVal, quickStep, category, editable, unitHint, description)
        PROPERTIES.add(p)
        return p
    }

    private fun registerFloat(
        name: String,
        desc: String,
        get: (Pregnant) -> Float,
        set: (Pregnant, Float) -> Unit,
        minVal: Float = 0f,
        maxVal: Float = 100000f,
        quickStep: Float = 10f,
        category: JRPropertyCategory = JRPropertyCategory.HORMONES,
        editable: Boolean = true,
        unitHint: String = "",
        description: String = ""
    ): JRProperty<Float> {
        val p = JRFloatProperty(name, desc, get, set, minVal, maxVal, quickStep, category, editable, unitHint, description)
        PROPERTIES.add(p)
        return p
    }

    private fun registerDouble(
        name: String,
        desc: String,
        get: (Pregnant) -> Double,
        set: (Pregnant, Double) -> Unit,
        minVal: Double = 0.0,
        maxVal: Double = 100000.0,
        quickStep: Double = 20.0,
        category: JRPropertyCategory = JRPropertyCategory.BASIC,
        editable: Boolean = true,
        unitHint: String = "",
        description: String = "",
        requiresPower: Boolean = false
    ): JRProperty<Double> {
        val p = JRDoubleProperty(name, desc, get, set, minVal, maxVal, quickStep, category, editable, unitHint, description, requiresPower)
        PROPERTIES.add(p)
        return p
    }

    private fun registerOptEntity(
        name: String,
        desc: String,
        get: (Pregnant) -> Optional<EntityType<*>>,
        set: (Pregnant, Optional<EntityType<*>>) -> Unit,
        category: JRPropertyCategory = JRPropertyCategory.PREGNANCY_CYCLE
    ): JRProperty<Optional<EntityType<*>>> {
        val p = JREntityTypeProperty(name, desc, get, set, category)
        PROPERTIES.add(p)
        return p
    }
}
