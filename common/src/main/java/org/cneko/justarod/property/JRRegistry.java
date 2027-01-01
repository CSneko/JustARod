package org.cneko.justarod.property;

import net.minecraft.world.entity.EntityType;
import org.cneko.justarod.entity.BDSMable;
import org.cneko.justarod.entity.Powerable;
import org.cneko.justarod.entity.Pregnant;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Function;

public class JRRegistry {
    public static final List<JRProperty<?>> PROPERTIES = new ArrayList<>();

    private static final int DEFAULT_MAX_TICKS = 20 * 60 * 60 * 24 * 30;

    // ==================== 1. 基础与性别状态 ====================
    public static final JRProperty<Double> POWER = registerDouble(
            "power", "体力",
            e -> e instanceof Powerable p ? p.getPower() : 0.0,
            (e, v) -> {
                if (e instanceof Powerable p) p.setPower(v);
            },
            0.0, 1000.0, 25.0,
            JRPropertyCategory.BASIC, true, "",
            "玩家当前体力值",
            true
    );
    public static final JRProperty<Boolean> IS_MALE = registerBool(
            "is_male", "男性特征",
            Pregnant::isMale, Pregnant::setMale,
            "是", "否", false,
            JRPropertyCategory.BASIC, true,
            "是否具备男性生理特征（可同时为男/女）"
    );
    public static final JRProperty<Boolean> IS_FEMALE = registerBool(
            "is_female", "女性特征",
            Pregnant::isFemale, Pregnant::setFemale,
            "是", "否", false,
            JRPropertyCategory.BASIC, true,
            "是否具备女性生理特征（可同时为男/女）"
    );
    public static final JRProperty<Boolean> HAS_UTERUS = registerBool(
            "has_uterus", "拥有子宫",
            Pregnant::hasUterus, Pregnant::setHasUterus,
            "是", "否", false,
            JRPropertyCategory.BASIC, true,
            "是否拥有子宫（决定能否怀孕与拥有生理周期）"
    );
    public static final JRProperty<Boolean> STERILIZATION = registerBool(
            "sterilization", "绝育状态",
            Pregnant::isSterilization, Pregnant::setSterilization,
            "是", "否", false,
            JRPropertyCategory.BASIC, true,
            "开启后无法受孕"
    );
    public static final JRProperty<Boolean> HAS_HYMEN = registerBool(
            "has_hymen", "处女膜完整",
            Pregnant::hasHymen, Pregnant::setHasHymen,
            "完整", "已破裂", false,
            JRPropertyCategory.BASIC, true, ""
    );

    // ==================== 2. 怀孕与生理周期 ====================
    public static final JRProperty<Integer> PREGNANT = registerTime(
            "pregnant", "剩余孕期",
            Pregnant::getPregnant, Pregnant::setPregnant,
            false, JRTimeUnit.DAYS, 0, DEFAULT_MAX_TICKS,
            JRPropertyCategory.PREGNANCY_CYCLE, true,
            "怀孕倒计时，归零时分娩"
    );
    public static final JRProperty<Integer> BABY_COUNT = registerInt(
            "baby_count", "胎儿数量",
            Pregnant::getBabyCount, Pregnant::setBabyCount,
            0, 64, 1,
            JRPropertyCategory.PREGNANCY_CYCLE, true, "胎", ""
    );
    public static final JRProperty<Optional<EntityType<?>>> CHILDREN_TYPE = registerOptEntity(
            "children_type", "胚胎类型",
            e -> Optional.ofNullable(e.getChildrenType()),
            (e, v) -> e.setChildrenType(v.orElse(null)),
            JRPropertyCategory.PREGNANCY_CYCLE
    );
    public static final JRProperty<Integer> OVARIAN_CLOCK = registerTime(
            "ovarian_clock", "卵巢时钟",
            Pregnant::getOvarianClock, Pregnant::setOvarianClock,
            false, JRTimeUnit.DAYS, 0, 336000,
            JRPropertyCategory.PREGNANCY_CYCLE, true,
            "生理周期计时器（0~14天一循环）"
    );
    public static final JRProperty<Float> UTERINE_THICKNESS = registerFloat(
            "uterine_thickness", "子宫内膜厚度",
            Pregnant::getUterineThickness, Pregnant::setUterineThickness,
            0f, 100f, 2f,
            JRPropertyCategory.PREGNANCY_CYCLE, true, "mm",
            "激素撤退且内膜较厚时触发经期出血"
    );
    public static final JRProperty<Integer> MENSTRUATION_COMFORT = registerTime(
            "menstruation_comfort", "卫生巾有效时间",
            Pregnant::getMenstruationComfort, Pregnant::setMenstruationComfort,
            false, JRTimeUnit.SECONDS, 0, DEFAULT_MAX_TICKS,
            JRPropertyCategory.PREGNANCY_CYCLE, true, ""
    );
    public static final JRProperty<Integer> BRITH_CONTROLLING = registerTime(
            "brith_controlling", "避孕药效",
            Pregnant::getBrithControlling, Pregnant::setBrithControlling,
            false, JRTimeUnit.DAYS, 0, DEFAULT_MAX_TICKS,
            JRPropertyCategory.PREGNANCY_CYCLE, true, ""
    );

    // ==================== 3. 内分泌与激素 ====================
    public static final JRProperty<Float> ENDO_E2 = registerFloat(
            "endo_e2", "内源雌二醇 (E2)",
            Pregnant::getEndoE2, Pregnant::setEndoE2,
            0f, 100000f, 10f,
            JRPropertyCategory.HORMONES, false, "pg/mL",
            "由体内腺体实时分泌（只读）"
    );
    public static final JRProperty<Float> EXO_E2 = registerFloat(
            "exo_e2", "外源雌二醇 (E2)",
            Pregnant::getExoE2, Pregnant::setExoE2,
            0f, 5000f, 50f,
            JRPropertyCategory.HORMONES, true, "pg/mL",
            "外源摄入的雌二醇浓度（会自然代谢）"
    );
    public static final JRProperty<Float> ENDO_P = registerFloat(
            "endo_p", "内源孕酮 (P)",
            Pregnant::getEndoP, Pregnant::setEndoP,
            0f, 100000f, 10f,
            JRPropertyCategory.HORMONES, false, "ng/mL",
            "由黄体/胎盘实时分泌（只读）"
    );
    public static final JRProperty<Float> EXO_P = registerFloat(
            "exo_p", "外源孕酮 (P)",
            Pregnant::getExoP, Pregnant::setExoP,
            0f, 5000f, 20f,
            JRPropertyCategory.HORMONES, true, "ng/mL", ""
    );
    public static final JRProperty<Float> ENDO_T = registerFloat(
            "endo_t", "内源睾酮 (T)",
            Pregnant::getEndoT, Pregnant::setEndoT,
            0f, 100000f, 10f,
            JRPropertyCategory.HORMONES, false, "ng/dL",
            "由体内腺体实时分泌（只读）"
    );
    public static final JRProperty<Float> EXO_T = registerFloat(
            "exo_t", "外源睾酮 (T)",
            Pregnant::getExoT, Pregnant::setExoT,
            0f, 5000f, 50f,
            JRPropertyCategory.HORMONES, true, "ng/dL", ""
    );
    public static final JRProperty<Float> EXO_BLOCKER = registerFloat(
            "exo_blocker", "激素阻断剂",
            Pregnant::getExoBlocker, Pregnant::setExoBlocker,
            0f, 5000f, 50f,
            JRPropertyCategory.HORMONES, true, "",
            "抗雄/抗雌阻断剂浓度"
    );
    public static final JRProperty<Integer> HRT_MTF_PROGRESS = registerTime(
            "hrt_mtf_progress", "男转女 (MTF) 进度",
            Pregnant::getHrtMtfProgress, Pregnant::setHrtMtfProgress,
            false, JRTimeUnit.DAYS, 0, DEFAULT_MAX_TICKS,
            JRPropertyCategory.HORMONES, true, ""
    );
    public static final JRProperty<Integer> HRT_FTM_PROGRESS = registerTime(
            "hrt_ftm_progress", "女转男 (FTM) 进度",
            Pregnant::getHrtFtmProgress, Pregnant::setHrtFtmProgress,
            false, JRTimeUnit.DAYS, 0, DEFAULT_MAX_TICKS,
            JRPropertyCategory.HORMONES, true, ""
    );

    // ==================== 4. 排泄与泌乳 ====================
    public static final JRProperty<Integer> EXCRETION = registerTime(
            "excretion", "憋粑粑时间",
            Pregnant::getExcretion, Pregnant::setExcretion,
            false, JRTimeUnit.MINUTES, 0, DEFAULT_MAX_TICKS,
            JRPropertyCategory.EXCRETION_LACTATION, true, ""
    );
    public static final JRProperty<Integer> URINATION = registerTime(
            "urination", "憋尿时间",
            Pregnant::getUrination, Pregnant::setUrination,
            false, JRTimeUnit.MINUTES, 0, DEFAULT_MAX_TICKS,
            JRPropertyCategory.EXCRETION_LACTATION, true, ""
    );
    public static final JRProperty<Integer> URINARY_INCONTINENCE = registerTime(
            "urinary_incontinence", "尿失禁病程",
            Pregnant::getUrinaryIncontinence, Pregnant::setUrinaryIncontinence,
            true, JRTimeUnit.DAYS, 0, DEFAULT_MAX_TICKS,
            JRPropertyCategory.EXCRETION_LACTATION, true,
            "括约肌受损积累值（>2天轻度，>6天中度，>12天重度）"
    );
    public static final JRProperty<Float> MILK = registerFloat(
            "milk", "当前储奶量",
            Pregnant::getMilk, Pregnant::setMilk,
            0f, 10000f, 100f,
            JRPropertyCategory.EXCRETION_LACTATION, true, "mL", ""
    );
    public static final JRProperty<Integer> MASTITIS = registerTime(
            "mastitis", "乳腺炎病程",
            Pregnant::getMastitis, Pregnant::setMastitis,
            true, JRTimeUnit.DAYS, 0, DEFAULT_MAX_TICKS,
            JRPropertyCategory.EXCRETION_LACTATION, true, ""
    );
    public static final JRProperty<Integer> LACTATION_STIMULATION = registerTime(
            "lactation_stimulation", "泌乳刺激度",
            Pregnant::getLactationStimulation, Pregnant::setLactationStimulation,
            false, JRTimeUnit.MINUTES, 0, DEFAULT_MAX_TICKS,
            JRPropertyCategory.EXCRETION_LACTATION, true, ""
    );

    // ==================== 5. 疾病与病理 (数值类 + 布尔类) ====================
    public static final JRProperty<Integer> FATIGUE = registerFatigue(
            "fatigue", "疲劳值",
            Pregnant::getFatigue, Pregnant::setFatigue,
            JRPropertyCategory.DISEASES,
            "熬夜积累的疲劳时间"
    );
    public static final JRProperty<Integer> AIDS = registerTime(
            "aids", "艾滋病",
            Pregnant::getAids, Pregnant::setAids,
            true, JRTimeUnit.DAYS, 0, DEFAULT_MAX_TICKS,
            JRPropertyCategory.DISEASES, true, ""
    );
    public static final JRProperty<Integer> HPV = registerTime(
            "hpv", "HPV感染",
            Pregnant::getHPV, Pregnant::setHPV,
            true, JRTimeUnit.DAYS, 0, DEFAULT_MAX_TICKS,
            JRPropertyCategory.DISEASES, true, ""
    );
    public static final JRProperty<Integer> SYPHILIS = registerTime(
            "syphilis", "梅毒",
            Pregnant::getSyphilis, Pregnant::setSyphilis,
            true, JRTimeUnit.DAYS, 0, DEFAULT_MAX_TICKS,
            JRPropertyCategory.DISEASES, true, ""
    );
    public static final JRProperty<Integer> UTERINE_COLD = registerTime(
            "uterine_cold", "宫寒",
            Pregnant::getUterineCold, Pregnant::setUterineCold,
            true, JRTimeUnit.DAYS, 0, DEFAULT_MAX_TICKS,
            JRPropertyCategory.DISEASES, true, ""
    );
    public static final JRProperty<Integer> URETHRITIS = registerTime(
            "urethritis", "尿道炎",
            Pregnant::getUrethritis, Pregnant::setUrethritis,
            true, JRTimeUnit.DAYS, 0, DEFAULT_MAX_TICKS,
            JRPropertyCategory.DISEASES, true, ""
    );
    public static final JRProperty<Integer> PROSTATITIS = registerTime(
            "prostatitis", "前列腺炎",
            Pregnant::getProstatitis, Pregnant::setProstatitis,
            true, JRTimeUnit.DAYS, 0, DEFAULT_MAX_TICKS,
            JRPropertyCategory.DISEASES, true, ""
    );
    public static final JRProperty<Integer> HEMORRHOIDS = registerTime(
            "hemorrhoids", "痔疮",
            Pregnant::getHemorrhoids, Pregnant::setHemorrhoids,
            true, JRTimeUnit.DAYS, 0, DEFAULT_MAX_TICKS,
            JRPropertyCategory.DISEASES, true, ""
    );
    public static final JRProperty<Integer> PARONYCHIA = registerTime(
            "paronychia", "甲沟炎",
            Pregnant::getParonychia, Pregnant::setParonychia,
            true, JRTimeUnit.DAYS, 0, DEFAULT_MAX_TICKS,
            JRPropertyCategory.DISEASES, true,
            "2天红肿 / 5天化脓 / 8天重度 / 12天危险期"
    );
    public static final JRProperty<Integer> CATARACT = registerTime(
            "cataract", "白内障",
            Pregnant::getCataract, Pregnant::setCataract,
            true, JRTimeUnit.DAYS, 0, DEFAULT_MAX_TICKS,
            JRPropertyCategory.DISEASES, true, ""
    );
    public static final JRProperty<Integer> OVARIAN_CANCER = registerTime(
            "ovarian_cancer", "卵巢癌",
            Pregnant::getOvarianCancer, Pregnant::setOvarianCancer,
            true, JRTimeUnit.DAYS, 0, DEFAULT_MAX_TICKS,
            JRPropertyCategory.DISEASES, true, ""
    );
    public static final JRProperty<Integer> BREAST_CANCER = registerTime(
            "breast_cancer", "乳腺癌",
            Pregnant::getBreastCancer, Pregnant::setBreastCancer,
            true, JRTimeUnit.DAYS, 0, DEFAULT_MAX_TICKS,
            JRPropertyCategory.DISEASES, true, ""
    );
    public static final JRProperty<Integer> CORPUS_LUTEUM_RUPTURE = registerTime(
            "corpus_luteum_rupture", "黄体破裂内出血",
            Pregnant::getCorpusLuteumRupture, Pregnant::setCorpusLuteumRupture,
            true, JRTimeUnit.MINUTES, 0, DEFAULT_MAX_TICKS,
            JRPropertyCategory.DISEASES, true, ""
    );
    public static final JRProperty<Integer> VAGINAL_ATROPHY = registerTime(
            "vaginal_atrophy", "生殖道萎缩病程",
            Pregnant::getVaginalAtrophy, Pregnant::setVaginalAtrophy,
            true, JRTimeUnit.DAYS, 0, DEFAULT_MAX_TICKS,
            JRPropertyCategory.DISEASES, true, ""
    );
    public static final JRProperty<Integer> ASCARIS = registerTime(
            "ascaris", "蛔虫感染",
            Pregnant::getAscaris, Pregnant::setAscaris,
            true, JRTimeUnit.DAYS, 0, DEFAULT_MAX_TICKS,
            JRPropertyCategory.DISEASES, true, ""
    );
    public static final JRProperty<Boolean> HAS_HOSTED_ASCARIS = registerBool(
            "has_hosted_ascaris", "体内共生寄宿",
            Pregnant::hasHostedAscaris, Pregnant::setHasHostedAscaris,
            "是", "否", false,
            JRPropertyCategory.DISEASES, false,
            "体内共生蛔虫娘状态（由专门机制管理）"
    );
    public static final JRProperty<Boolean> PCOS = registerBool(
            "pcos", "多囊卵巢综合征",
            Pregnant::isPCOS, Pregnant::setPCOS,
            "是", "否", true,
            JRPropertyCategory.DISEASES, true, ""
    );
    public static final JRProperty<Boolean> ECTOPIC_PREGNANCY = registerBool(
            "ectopic_pregnancy", "宫外孕",
            Pregnant::isEctopicPregnancy, Pregnant::setEctopicPregnancy,
            "是", "否", true,
            JRPropertyCategory.DISEASES, true, ""
    );
    public static final JRProperty<Boolean> HYDATIDIFORM_MOLE = registerBool(
            "hydatidiform_mole", "葡萄胎",
            Pregnant::isHydatidiformMole, Pregnant::setHydatidiformMole,
            "是", "否", true,
            JRPropertyCategory.DISEASES, true, ""
    );
    public static final JRProperty<Boolean> IMPERFORATE_HYMEN = registerBool(
            "imperforate_hymen", "处女膜闭锁",
            Pregnant::isImperforateHymen, Pregnant::setImperforateHymen,
            "是", "否", true,
            JRPropertyCategory.DISEASES, true, ""
    );
    public static final JRProperty<Boolean> SEVERE_RUPTURE = registerBool(
            "severe_rupture", "重症黄体破裂",
            Pregnant::isSevereCorpusLuteumRupture, Pregnant::setSevereCorpusLuteumRupture,
            "是", "否", true,
            JRPropertyCategory.DISEASES, true, ""
    );

    // ==================== 6. 外科特征 / 体质改造 ====================
    public static final JRProperty<Boolean> IMMUNE_AIDS = registerBool(
            "immune_aids", "艾滋病免疫",
            Pregnant::isImmune2Aids, Pregnant::setImmune2Aids,
            "是", "否", false,
            JRPropertyCategory.SURGERY, true, ""
    );
    public static final JRProperty<Boolean> IMMUNE_HPV = registerBool(
            "immune_hpv", "HPV免疫",
            Pregnant::isImmune2HPV, Pregnant::setImmune2HPV,
            "是", "否", false,
            JRPropertyCategory.SURGERY, true, ""
    );
    public static final JRProperty<Boolean> ORCHIECTOMY = registerBool(
            "orchiectomy", "睾丸切除",
            Pregnant::isOrchiectomy, Pregnant::setOrchiectomy,
            "是", "否", true,
            JRPropertyCategory.SURGERY, true, ""
    );
    public static final JRProperty<Boolean> AMPUTATED = registerBool(
            "amputated", "截肢",
            Pregnant::isAmputated, Pregnant::setAmputated,
            "是", "否", true,
            JRPropertyCategory.SURGERY, true, ""
    );
    public static final JRProperty<Boolean> NAIL_REMOVED = registerBool(
            "nail_removed", "趾甲脱落",
            Pregnant::isNailRemoved, Pregnant::setNailRemoved,
            "是", "否", true,
            JRPropertyCategory.SURGERY, true, ""
    );
    public static final JRProperty<Integer> NAIL_REGROW_TIME = registerTime(
            "nail_regrow_time", "趾甲再生剩余",
            Pregnant::getNailRegrowTime, Pregnant::setNailRegrowTime,
            false, JRTimeUnit.DAYS, 0, DEFAULT_MAX_TICKS,
            JRPropertyCategory.SURGERY, true, ""
    );
    public static final JRProperty<Boolean> PROTOGYNY_ENABLED = registerBool(
            "protogyny_enabled", "雌转雄体质启用",
            Pregnant::isProtogynyEnabled, Pregnant::setProtogynyEnabled,
            "是", "否", false,
            JRPropertyCategory.SURGERY, true, ""
    );
    public static final JRProperty<Boolean> UNDERGOING_PROTOGYNY = registerBool(
            "undergoing_protogyny", "正在雌转雄",
            Pregnant::isUndergoingProtogyny, Pregnant::setUndergoingProtogyny,
            "是", "否", false,
            JRPropertyCategory.SURGERY, true, ""
    );
    public static final JRProperty<Integer> PROTOGYNY_PROGRESS = registerInt(
            "protogyny_progress", "雌转雄进度",
            Pregnant::getProtogynyProgress, Pregnant::setProtogynyProgress,
            0, Pregnant.PROTOGYNY_TOTAL_DURATION, 600,
            JRPropertyCategory.SURGERY, true, "tick",
            "满值 " + Pregnant.PROTOGYNY_TOTAL_DURATION + " tick 完成转换"
    );

    // ==================== 7. 束缚与 BDSM ====================
    public static final JRProperty<Integer> BDSM_BALL_MOUTH = registerBdsmTime(
            "bdsm_ball_mouth", "口球",
            e -> e instanceof BDSMable b ? b.getBallMouth() : 0,
            (e, v) -> {
                if (e instanceof BDSMable b) b.setBallMouth(v);
            }
    );
    public static final JRProperty<Integer> BDSM_ELECTRIC_SHOCK = registerBdsmTime(
            "bdsm_electric_shock", "电击",
            e -> e instanceof BDSMable b ? b.getElectricShock() : 0,
            (e, v) -> {
                if (e instanceof BDSMable b) b.setElectricShock(v);
            }
    );
    public static final JRProperty<Integer> BDSM_BUNDLED = registerBdsmTime(
            "bdsm_bundled", "捆绑",
            e -> e instanceof BDSMable b ? b.getBundled() : 0,
            (e, v) -> {
                if (e instanceof BDSMable b) b.setBundled(v);
            }
    );
    public static final JRProperty<Integer> BDSM_EYE_PATCH = registerBdsmTime(
            "bdsm_eye_patch", "眼罩",
            e -> e instanceof BDSMable b ? b.getEyePatch() : 0,
            (e, v) -> {
                if (e instanceof BDSMable b) b.setEyePatch(v);
            }
    );
    public static final JRProperty<Integer> BDSM_EARPLUG = registerBdsmTime(
            "bdsm_earplug", "耳塞",
            e -> e instanceof BDSMable b ? b.getEarplug() : 0,
            (e, v) -> {
                if (e instanceof BDSMable b) b.setEarplug(v);
            }
    );
    public static final JRProperty<Integer> BDSM_HANDCUFFED = registerBdsmTime(
            "bdsm_handcuffed", "手铐",
            e -> e instanceof BDSMable b ? b.getHandcuffed() : 0,
            (e, v) -> {
                if (e instanceof BDSMable b) b.setHandcuffed(v);
            }
    );
    public static final JRProperty<Integer> BDSM_SHACKLED = registerBdsmTime(
            "bdsm_shackled", "脚镣",
            e -> e instanceof BDSMable b ? b.getShackled() : 0,
            (e, v) -> {
                if (e instanceof BDSMable b) b.setShackled(v);
            }
    );
    public static final JRProperty<Integer> BDSM_NO_MATING_PLZ = registerBdsmTime(
            "bdsm_no_mating_plz", "禁交",
            e -> e instanceof BDSMable b ? b.getNoMatingPlz() : 0,
            (e, v) -> {
                if (e instanceof BDSMable b) b.setNoMatingPlz(v);
            }
    );

    // ===== 内部辅助注册方法 =====
    private static JRProperty<Boolean> registerBool(
            String name,
            String desc,
            Function<Pregnant, Boolean> get,
            BiConsumer<Pregnant, Boolean> set,
            String trueText,
            String falseText,
            boolean isDisease,
            JRPropertyCategory category,
            boolean editable,
            String description
    ) {
        JRProperty<Boolean> p = new JRBoolProperty(name, desc, get, set, trueText, falseText, isDisease, category, editable, description);
        PROPERTIES.add(p);
        return p;
    }

    private static JRProperty<Integer> registerTime(
            String name,
            String desc,
            Function<Pregnant, Integer> get,
            BiConsumer<Pregnant, Integer> set,
            boolean isDisease,
            JRTimeUnit displayUnit,
            int minTicks,
            int maxTicks,
            JRPropertyCategory category,
            boolean editable,
            String description
    ) {
        JRProperty<Integer> p = new JRTimeProperty(name, desc, get, set, isDisease, displayUnit, minTicks, maxTicks, category, editable, description, false);
        PROPERTIES.add(p);
        return p;
    }

    private static JRProperty<Integer> registerBdsmTime(
            String name,
            String desc,
            Function<Pregnant, Integer> get,
            BiConsumer<Pregnant, Integer> set
    ) {
        JRProperty<Integer> p = new JRTimeProperty(
                name,
                desc,
                get,
                set,
                false,
                JRTimeUnit.SECONDS,
                0,
                DEFAULT_MAX_TICKS,
                JRPropertyCategory.BDSM,
                true,
                "束缚状态剩余时长（默认单位：秒）",
                true
        );
        PROPERTIES.add(p);
        return p;
    }

    private static JRProperty<Integer> registerFatigue(
            String name,
            String desc,
            Function<Pregnant, Integer> get,
            BiConsumer<Pregnant, Integer> set,
            JRPropertyCategory category,
            String description
    ) {
        JRProperty<Integer> p = new JRFatigueProperty(name, desc, get, set, category, description);
        PROPERTIES.add(p);
        return p;
    }

    private static JRProperty<Integer> registerInt(
            String name,
            String desc,
            Function<Pregnant, Integer> get,
            BiConsumer<Pregnant, Integer> set,
            int minVal,
            int maxVal,
            int quickStep,
            JRPropertyCategory category,
            boolean editable,
            String unitHint,
            String description
    ) {
        JRProperty<Integer> p = new JRIntProperty(name, desc, get, set, minVal, maxVal, quickStep, category, editable, unitHint, description);
        PROPERTIES.add(p);
        return p;
    }

    private static JRProperty<Float> registerFloat(
            String name,
            String desc,
            Function<Pregnant, Float> get,
            BiConsumer<Pregnant, Float> set,
            float minVal,
            float maxVal,
            float quickStep,
            JRPropertyCategory category,
            boolean editable,
            String unitHint,
            String description
    ) {
        JRProperty<Float> p = new JRFloatProperty(name, desc, get, set, minVal, maxVal, quickStep, category, editable, unitHint, description);
        PROPERTIES.add(p);
        return p;
    }

    private static JRProperty<Double> registerDouble(
            String name,
            String desc,
            Function<Pregnant, Double> get,
            BiConsumer<Pregnant, Double> set,
            double minVal,
            double maxVal,
            double quickStep,
            JRPropertyCategory category,
            boolean editable,
            String unitHint,
            String description,
            boolean requiresPower
    ) {
        JRProperty<Double> p = new JRDoubleProperty(name, desc, get, set, minVal, maxVal, quickStep, category, editable, unitHint, description, requiresPower);
        PROPERTIES.add(p);
        return p;
    }

    private static JRProperty<Optional<EntityType<?>>> registerOptEntity(
            String name,
            String desc,
            Function<Pregnant, Optional<EntityType<?>>> get,
            BiConsumer<Pregnant, Optional<EntityType<?>>> set,
            JRPropertyCategory category
    ) {
        JRProperty<Optional<EntityType<?>>> p = new JREntityTypeProperty(name, desc, get, set, category, true, "输入实体 ID (如 minecraft:villager)，留空或填 none 表示清除");
        PROPERTIES.add(p);
        return p;
    }
}
