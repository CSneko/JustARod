package org.cneko.justarod.effect;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffect;

import static org.cneko.justarod.Justarod.MODID;

/**
 * 26.x：药水效果必须以 Holder<MobEffect> 形式注册与使用
 * （MobEffectInstance/addEffect/hasEffect 均要求 Holder），因此这里用
 * Registry.registerForHolder，字段类型为 Holder<MobEffect>（非空）。
 */
public class JREffects {
    public static final Holder<MobEffect> ORGASM_EFFECT = register("orgasm", new OrgasmEffect());
    public static final Holder<MobEffect> LUBRICATING_EFFECT = register("lubricating", new LubricatingEffect());
    public static final Holder<MobEffect> ESTRUS_EFFECT = register("estrus", new EstrusEffect());
    public static final Holder<MobEffect> STRONG_EFFECT = register("strong", new StrongEffect());
    public static final Holder<MobEffect> FAINT_EFFECT = register("faint", new FaintEffect());
    public static final Holder<MobEffect> PREGNANT_EFFECT = register("pregnant", new PregnantEffect());
    public static final Holder<MobEffect> AIDS_EFFECT = register("aids", new AIDSEffect());
    public static final Holder<MobEffect> HPV_EFFECT = register("hpv", new HPVEffect());
    public static final Holder<MobEffect> VAGINITIS_EFFECT = register("vaginitis", new VaginitisEffect());
    public static final Holder<MobEffect> OVARIAN_CANCER_EFFECT = register("ovarian_cancer", new OvarianCancerEffect());
    public static final Holder<MobEffect> SYPHILIS_EFFECT = register("syphilis", new SyphilisEffect());
    public static final Holder<MobEffect> JUMP_NERF_EFFECT = register("jump_nerf", new JumpNerfEffect());
    public static final Holder<MobEffect> KENJA_TIME_EFFECT = register("kenja_time", new KenjaTimeEffect());
    public static final Holder<MobEffect> SMEARY_EFFECT = register("smeary", new SmearyEffect());
    public static final Holder<MobEffect> UTERINE_COLD_EFFECT = register("uterine_cold", new UterineColdEffect());
    public static final Holder<MobEffect> URETHRITIS_EFFECT = register("urethritis", new UrethritisEffect());
    public static final Holder<MobEffect> PROSTATITIS_EFFECT = register("prostatitis", new ProstatitisEffect());
    public static final Holder<MobEffect> LILY_PHEROMONE_EFFECT = register("lily_pheromone", new LilyPheromoneEffect());
    public static final Holder<MobEffect> PARONYCHIA_EFFECT = register("paronychia", new ParonychiaEffect());
    public static final Holder<MobEffect> FATIGUE_EFFECT = register("fatigue", new FatigueEffect());
    // ===== 注入式末地烛 =====
    /** 喷入水/牛奶（共用）：「喷... 喷进来了...」 */
    public static final Holder<MobEffect> INJECTED_FLUID_EFFECT = register("injected_fluid", new InjectedFluidEffect());
    /** 喷入岩浆：「好烫...」，效果等同点燃 */
    public static final Holder<MobEffect> INJECTED_LAVA_EFFECT = register("injected_lava", new InjectedLavaEffect());
    /** 蛔虫感染 */
    public static final Holder<MobEffect> ASCARIS_INFECTION_EFFECT = register("ascaris_infection", new AscarisInfectionEffect());
    /** 暖腹余温（粉白蛔虫娘体内温柔陪伴余韵） */
    public static final Holder<MobEffect> WARM_BELLY_EFFECT = register("warm_belly", new WarmBellyEffect());

    public static void init() {
    }

    private static Holder<MobEffect> register(String id, MobEffect effect) {
        return Registry.registerForHolder(
                BuiltInRegistries.MOB_EFFECT,
                Identifier.fromNamespaceAndPath(MODID, id),
                effect
        );
    }
}
