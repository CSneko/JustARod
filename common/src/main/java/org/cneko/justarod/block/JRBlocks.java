package org.cneko.justarod.block;

import static org.cneko.justarod.Justarod.MODID;

import org.cneko.justarod.JRIds;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.UntintedParticleLeavesBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import org.cneko.justarod.block.ascaris.AscarisChymeBlock;
import org.cneko.justarod.block.ascaris.AscarisEggSacBlock;
import org.cneko.justarod.block.ascaris.AscarisExcretoryMembraneBlock;
import org.cneko.justarod.block.ascaris.AscarisMembraneBlock;
import org.cneko.justarod.block.ascaris.AscarisMicrovilliBlock;
import org.cneko.justarod.block.ascaris.AscarisMucosaStairsBlock;
import org.cneko.justarod.block.ascaris.AscarisMuscleBlock;
import org.cneko.justarod.block.ascaris.AscarisNerveCordBlock;
import org.cneko.justarod.block.ascaris.AscarisPseudocoelomMembraneBlock;
import org.cneko.justarod.block.ascaris.AscarisTissueBlock;
import org.cneko.justarod.block.ascaris.AscarisWarmCushionBlock;
import org.cneko.justarod.block.body.AlveolarMembraneBlock;
import org.cneko.justarod.block.body.CapillaryNetworkBlock;
import org.cneko.justarod.block.body.CervixBlock;
import org.cneko.justarod.block.body.DetrusorMuscleBlock;
import org.cneko.justarod.block.body.DiaphragmBlock;
import org.cneko.justarod.block.body.DigestiveFluid;
import org.cneko.justarod.block.body.DigestiveFluidBlock;
import org.cneko.justarod.block.body.ElasticMucosaBlock;
import org.cneko.justarod.block.body.ElasticUrotheliumBlock;
import org.cneko.justarod.block.body.EndometriumBlock;
import org.cneko.justarod.block.body.EpiglottisBlock;
import org.cneko.justarod.block.body.OvarianTissueBlock;
import org.cneko.justarod.block.body.RectalValveBlock;
import org.cneko.justarod.block.body.RespiratoryCiliaBlock;
import org.cneko.justarod.block.body.PylorusBlock;
import org.cneko.justarod.block.body.SecretionGlandBlock;
import org.cneko.justarod.block.body.SensitiveSpotBlock;
import org.cneko.justarod.block.body.UreterOrificeBlock;
import org.cneko.justarod.block.body.UrethralSphincterBlock;
import org.cneko.justarod.block.body.UrethralValveBlock;
import org.cneko.justarod.block.body.VaginalMucosaBlock;
import org.cneko.justarod.block.body.VaginalValveBlock;
import org.cneko.justarod.block.body.VocalCordBlock;

public class JRBlocks {
    // 没吃过，但感觉不好吃
    // 所以猫猫一直在自娱自乐 炫压抑是吧~ -NT
    public static final Block GOLDEN_LEAVES = register(
            // 26.x：LeavesBlock 变为抽象类，使用其具体子类
            new UntintedParticleLeavesBlock(0.01f, net.minecraft.core.particles.ParticleTypes.CHERRY_LEAVES, JRIds.blockProps("golden_leaves").sound(SoundType.CHERRY_LEAVES).noCollision()),
            "golden_leaves",
            true
    );

    /** 末地烛陷阱：可装末地烛、可伪装成其它完整方块，踩上去会把烛塞进副手。 */
    public static final Block END_ROD_TRAP = registerWithTooltip(
            new EndRodTrapBlock(),
            "end_rod_trap",
            "block.justarod.end_rod_trap.hint"
    );

    public static final Block BODY_ORAL_MUCOSA = playerTissue("body_oral_mucosa", MapColor.COLOR_PINK, 0);
    public static final Block BODY_ENAMEL = register(
            new Block(JRIds.blockProps("body_enamel").mapColor(MapColor.QUARTZ)
                    .strength(1.5f, 4.0f).sound(SoundType.BONE_BLOCK)),
            "body_enamel", true);
    public static final Block BODY_PHARYNGEAL_MUSCLE = playerTissue("body_pharyngeal_muscle", MapColor.COLOR_RED, 0);
    public static final Block BODY_GASTRIC_FOLDS = playerTissue("body_gastric_folds", MapColor.COLOR_MAGENTA, 0);
    public static final Block BODY_CONNECTIVE_TISSUE = playerTissue("body_connective_tissue", MapColor.COLOR_RED, 0);
    public static final Block BODY_LUMINOUS_TISSUE = playerTissue("body_luminous_tissue", MapColor.TERRACOTTA_ORANGE, 14);
    public static final Block BODY_INTESTINAL_VILLI = playerTissue("body_intestinal_villi", MapColor.COLOR_PINK, 0);
    public static final Block BODY_COLON_TISSUE = playerTissue("body_colon_tissue", MapColor.COLOR_PURPLE, 0);
    public static final Block BODY_RECTAL_VALVE = register(
            new RectalValveBlock(JRIds.blockProps("body_rectal_valve").mapColor(MapColor.COLOR_RED)
                    .lightLevel(state -> 12).strength(1.2f).sound(SoundType.SHROOMLIGHT)),
            "body_rectal_valve", false);
    public static final Block BODY_PYLORUS = register(
            new PylorusBlock(JRIds.blockProps("body_pylorus").mapColor(MapColor.COLOR_RED)
                    .noOcclusion().noLootTable().strength(1.2f).sound(SoundType.SHROOMLIGHT)),
            "body_pylorus", false);
    public static final Block BODY_SALIVA = digestiveFluid("saliva", DigestiveFluid.SALIVA);
    public static final Block BODY_GASTRIC_JUICE = digestiveFluid("gastric_juice", DigestiveFluid.GASTRIC_JUICE);
    public static final Block BODY_INTESTINAL_FLUID = digestiveFluid("intestinal_fluid", DigestiveFluid.INTESTINAL_FLUID);

    // ===== 玩家体内生殖道与子宫解剖组织方块 =====
    public static final Block BODY_VAGINAL_MUCOSA = register(
            new VaginalMucosaBlock(JRIds.blockProps("body_vaginal_mucosa").mapColor(MapColor.COLOR_PINK)
                    .strength(0.85f, 2.0f).sound(SoundType.SHROOMLIGHT)),
            "body_vaginal_mucosa", true);
    public static final Block BODY_MYOMETRIUM = playerTissue("body_myometrium", MapColor.CRIMSON_NYLIUM, 0);
    public static final Block BODY_ENDOMETRIUM = register(
            new EndometriumBlock(JRIds.blockProps("body_endometrium").mapColor(MapColor.COLOR_PINK)
                    .strength(0.85f, 2.0f).sound(SoundType.SHROOMLIGHT).lightLevel(state -> 4)),
            "body_endometrium", true);
    public static final Block BODY_FALLOPIAN_CILIA = playerTissue("body_fallopian_cilia", MapColor.TERRACOTTA_PINK, 2);
    public static final Block BODY_OVARIAN_TISSUE = register(
            new OvarianTissueBlock(JRIds.blockProps("body_ovarian_tissue").mapColor(MapColor.QUARTZ)
                    .strength(0.85f, 2.0f).sound(SoundType.SHROOMLIGHT).lightLevel(state -> 7)),
            "body_ovarian_tissue", true);
    public static final Block BODY_SENSITIVE_SPOT = register(
            new SensitiveSpotBlock(JRIds.blockProps("body_sensitive_spot").mapColor(MapColor.COLOR_MAGENTA)
                    .strength(0.85f, 2.0f).sound(SoundType.FROGLIGHT)
                    .lightLevel(state -> 5 + state.getValue(SensitiveSpotBlock.AROUSAL) * 3)),
            "body_sensitive_spot", true);
    public static final Block BODY_SECRETION_GLAND = register(
            new SecretionGlandBlock(JRIds.blockProps("body_secretion_gland").mapColor(MapColor.COLOR_PINK)
                    .strength(0.85f, 2.0f).sound(SoundType.FROGLIGHT)
                    .lightLevel(state -> state.getValue(SecretionGlandBlock.ACTIVE) ? 13 : 6)),
            "body_secretion_gland", true);
    public static final Block BODY_ELASTIC_MUCOSA = register(
            new ElasticMucosaBlock(elasticTissueProps("body_elastic_mucosa", MapColor.COLOR_PINK, 0), false),
            "body_elastic_mucosa", false);
    public static final Block BODY_ELASTIC_ENDOMETRIUM = register(
            new ElasticMucosaBlock(elasticTissueProps("body_elastic_endometrium", MapColor.COLOR_PINK, 3), true),
            "body_elastic_endometrium", false);
    public static final Block BODY_CERVIX = register(
            new CervixBlock(JRIds.blockProps("body_cervix").mapColor(MapColor.COLOR_MAGENTA)
                    .noOcclusion().noLootTable().lightLevel(state -> 6).strength(1.2f).sound(SoundType.SHROOMLIGHT)),
            "body_cervix", false);
    public static final Block BODY_VAGINAL_VALVE = register(
            new VaginalValveBlock(JRIds.blockProps("body_vaginal_valve").mapColor(MapColor.COLOR_PINK)
                    .lightLevel(state -> 12).strength(1.2f).sound(SoundType.SHROOMLIGHT)),
            "body_vaginal_valve", false);
    public static final Block BODY_VAGINAL_FLUID = digestiveFluid("vaginal_fluid", DigestiveFluid.VAGINAL_FLUID);
    public static final Block BODY_AMNIOTIC_FLUID = digestiveFluid("amniotic_fluid", DigestiveFluid.AMNIOTIC_FLUID);

    // ===== 玩家体内呼吸道与双肺解剖组织方块 =====
    /** 会厌软骨动态闸门：常态开放呼吸，宿主进食吞咽时反射性盖合防误吸 */
    public static final Block BODY_EPIGLOTTIS = register(
            new EpiglottisBlock(JRIds.blockProps("body_epiglottis").mapColor(MapColor.COLOR_PINK)
                    .noOcclusion().noLootTable().lightLevel(state -> 6).strength(1.2f).sound(SoundType.SHROOMLIGHT)),
            "body_epiglottis", false);
    /** 气管透明软骨环（C 形透明软骨支撑环） */
    public static final Block BODY_TRACHEAL_CARTILAGE = register(
            new Block(JRIds.blockProps("body_tracheal_cartilage").mapColor(MapColor.QUARTZ)
                    .strength(1.2f, 3.0f).sound(SoundType.BONE_BLOCK)),
            "body_tracheal_cartilage", true);
    /** 支气管黏膜组织 */
    public static final Block BODY_BRONCHIAL_MUCOSA = playerTissue("body_bronchial_mucosa", MapColor.COLOR_PINK, 0);
    /** 喉部真声带韧带：轻拨可振动发声共鸣 */
    public static final Block BODY_VOCAL_CORD = register(
            new VocalCordBlock(JRIds.blockProps("body_vocal_cord").mapColor(MapColor.TERRACOTTA_PINK)
                    .strength(0.9f, 2.0f).sound(SoundType.SHROOMLIGHT)
                    .lightLevel(state -> state.getValue(VocalCordBlock.VIBRATING) ? 11 : 5)),
            "body_vocal_cord", true);
    /** 呼吸道假复层纤毛柱状上皮（黏液纤毛清除梯） */
    public static final Block BODY_RESPIRATORY_CILIA = register(
            new RespiratoryCiliaBlock(JRIds.blockProps("body_respiratory_cilia").mapColor(MapColor.TERRACOTTA_PINK)
                    .strength(0.8f, 2.0f).sound(SoundType.SHROOMLIGHT).lightLevel(state -> 3)),
            "body_respiratory_cilia", true);
    /** 肺泡上皮膜（表面活性物质弹性软膜，减免 75% 摔落伤） */
    public static final Block BODY_ALVEOLAR_MEMBRANE = register(
            new AlveolarMembraneBlock(JRIds.blockProps("body_alveolar_membrane").mapColor(MapColor.COLOR_PINK)
                    .strength(0.75f, 1.8f).sound(SoundType.FROGLIGHT).lightLevel(state -> 6)),
            "body_alveolar_membrane", true);
    /** 肺泡毛细血管网（0..3 实时血氧饱和度：暗紫脱氧 → 鲜红动脉化） */
    public static final Block BODY_CAPILLARY_NETWORK = register(
            new CapillaryNetworkBlock(JRIds.blockProps("body_capillary_network").mapColor(MapColor.COLOR_RED)
                    .strength(0.85f, 2.0f).sound(SoundType.FROGLIGHT)
                    .lightLevel(state -> 3 + state.getValue(CapillaryNetworkBlock.OXYGENATED) * 2 + (state.getValue(CapillaryNetworkBlock.OXYGENATED) == 3 ? 1 : 0))),
            "body_capillary_network", true);
    /** 膈肌穹窿组织（主要呼吸肌，轻挠/重踏触发打嗝反射） */
    public static final Block BODY_DIAPHRAGM = register(
            new DiaphragmBlock(JRIds.blockProps("body_diaphragm").mapColor(MapColor.CRIMSON_NYLIUM)
                    .strength(1.0f, 2.5f).sound(SoundType.SHROOMLIGHT).lightLevel(state -> 2)),
            "body_diaphragm", true);

    // ===== 玩家体内泌尿道与膀胱解剖组织方块 =====
    /** 膀胱逼尿肌与膀胱三角组织（普通右键安抚，潜行右键触发牵张排尿反射） */
    public static final Block BODY_DETRUSOR_MUSCLE = register(
            new DetrusorMuscleBlock(JRIds.blockProps("body_detrusor_muscle").mapColor(MapColor.TERRACOTTA_ORANGE)
                    .strength(0.95f, 2.2f).sound(SoundType.SHROOMLIGHT).lightLevel(state -> 3)),
            "body_detrusor_muscle", true);
    /** 弹性移行上皮皱襞（0..4 档随充盈舒展平坦、随逼尿肌收缩波挤压折叠） */
    public static final Block BODY_ELASTIC_UROTHELIUM = register(
            new ElasticUrotheliumBlock(elasticTissueProps("body_elastic_urothelium", MapColor.TERRACOTTA_PINK, 2)),
            "body_elastic_urothelium", false);
    /** 输尿管膀胱入口（节律性喷射新鲜尿液细流，发光指示肾脏产尿） */
    public static final Block BODY_URETER_ORIFICE = register(
            new UreterOrificeBlock(JRIds.blockProps("body_ureter_orifice").mapColor(MapColor.GOLD)
                    .strength(0.9f, 2.0f).sound(SoundType.FROGLIGHT)
                    .lightLevel(state -> state.getValue(UreterOrificeBlock.ACTIVE) ? 13 : 6)),
            "body_ureter_orifice", true);
    /** 膀胱颈尿道内括约肌（储尿紧闭、排尿协同大开） */
    public static final Block BODY_URETHRAL_SPHINCTER = register(
            new UrethralSphincterBlock(JRIds.blockProps("body_urethral_sphincter").mapColor(MapColor.TERRACOTTA_ORANGE)
                    .noOcclusion().noLootTable().lightLevel(state -> 7).strength(1.2f).sound(SoundType.SHROOMLIGHT)),
            "body_urethral_sphincter", false);
    /** 尿道外口发光括约肌（空手右键自然滑出） */
    public static final Block BODY_URETHRAL_VALVE = register(
            new UrethralValveBlock(JRIds.blockProps("body_urethral_valve").mapColor(MapColor.GOLD)
                    .lightLevel(state -> 12).strength(1.2f).sound(SoundType.SHROOMLIGHT)),
            "body_urethral_valve", false);
    /** 真实流体尿液（具备原版水下游泳浮力与朝向尿道外口的真实流速） */
    public static final Block BODY_URINE = digestiveFluid("urine", DigestiveFluid.URINE);

    // ===== 粉白蛔虫娘体内真实解剖自定义组织方块（可采集带走且具生物功能） =====

    /** 蛔虫角质层：外壁耐酸光滑的乳粉角质保护层 */
    public static final Block ASCARIS_CUTICLE = register(
            new AscarisTissueBlock(JRIds.blockProps("ascaris_cuticle")
                    .mapColor(MapColor.COLOR_PINK)
                    .strength(2.0f, 6.0f)
                    .sound(SoundType.CORAL_BLOCK)),
            "ascaris_cuticle",
            true
    );

    /** 蛔虫纵肌束：严格沿虫体纵轴排列的纵肌纤维（支持三轴朝向 + 轻度肌肉缓冲） */
    public static final Block ASCARIS_MUSCLE = register(
            new AscarisMuscleBlock(JRIds.blockProps("ascaris_muscle")
                    .mapColor(MapColor.COLOR_PINK)
                    .strength(1.2f, 3.0f)
                    .sound(SoundType.SHROOMLIGHT)),
            "ascaris_muscle",
            true
    );

    /** 蛔虫柔韧黏膜：口唇、咽壁、阴道壁与直肠内壁的柔软黏膜组织（口/肛门处可自然滑出，咽部可投喂甜食） */
    public static final Block ASCARIS_MUCOSA = register(
            new AscarisTissueBlock(JRIds.blockProps("ascaris_mucosa")
                    .mapColor(MapColor.COLOR_PINK)
                    .strength(0.9f, 2.0f)
                    .sound(SoundType.SHROOMLIGHT)),
            "ascaris_mucosa",
            true
    );

    /** 蛔虫黏膜阶梯：连通消化道与假体腔的柔韧黏膜梯道 */
    public static final Block ASCARIS_MUCOSA_STAIRS = register(
            new AscarisMucosaStairsBlock(ASCARIS_MUCOSA.defaultBlockState(), JRIds.blockProps("ascaris_mucosa_stairs")
                    .mapColor(MapColor.COLOR_PINK)
                    .strength(0.9f, 2.0f)
                    .sound(SoundType.SHROOMLIGHT)),
            "ascaris_mucosa_stairs",
            true
    );

    /** 蛔虫神经索：背/腹神经线与围咽神经环（微光 13 + 生物电红石脉冲 + 体内安抚减执念） */
    public static final Block ASCARIS_NERVE_CORD = register(
            new AscarisNerveCordBlock(JRIds.blockProps("ascaris_nerve_cord")
                    .mapColor(MapColor.GOLD)
                    .strength(1.0f, 2.5f)
                    .lightLevel(state -> state.getValue(AscarisNerveCordBlock.EXCITED) ? 15 : 13)
                    .sound(SoundType.FROGLIGHT)),
            "ascaris_nerve_cord",
            true
    );

    /** 蛔虫排泄管膜：左右侧线与 H 形排泄管横桥（半透冰青导管膜 + 右键净化排毒） */
    public static final Block ASCARIS_EXCRETORY_MEMBRANE = register(
            new AscarisExcretoryMembraneBlock(membraneProps("ascaris_excretory_membrane", MapColor.COLOR_LIGHT_BLUE, 12)),
            "ascaris_excretory_membrane",
            true
    );

    /** 蛔虫肠壁上皮膜：笔直扁平单层柱状上皮肠道的半透粉红膜壁 */
    public static final Block ASCARIS_INTESTINAL_MEMBRANE = register(
            new AscarisMembraneBlock(membraneProps("ascaris_intestinal_membrane", MapColor.COLOR_PINK, 6)),
            "ascaris_intestinal_membrane",
            true
    );

    /** 假体腔液透膜：覆盖在假体腔液层之上的粉白半透薄膜（水床缓冲免 80% 摔落伤 + 轻弹） */
    public static final Block ASCARIS_PSEUDOCOELOM_MEMBRANE = register(
            new AscarisPseudocoelomMembraneBlock(membraneProps("ascaris_pseudocoelom_membrane", MapColor.COLOR_PINK, 8)),
            "ascaris_pseudocoelom_membrane",
            true
    );

    /** 蛔虫子宫膜壁：左右双管巨大子宫与受精囊的乳白半透平滑肌膜 */
    public static final Block ASCARIS_UTERINE_WALL = register(
            new AscarisMembraneBlock(membraneProps("ascaris_uterine_wall", MapColor.SNOW, 5)),
            "ascaris_uterine_wall",
            true
    );

    /** 蛔虫卵囊块：子宫内壁堆叠的晶莹受精蛔虫卵囊团（挖掘带走装饰 / 空手右键收获蛔虫卵胶囊） */
    public static final Block ASCARIS_EGG_SAC = register(
            new AscarisEggSacBlock(JRIds.blockProps("ascaris_egg_sac")
                    .mapColor(MapColor.QUARTZ)
                    .strength(0.7f, 1.5f)
                    .lightLevel(state -> 11)
                    .sound(SoundType.FROGLIGHT)),
            "ascaris_egg_sac",
            true
    );

    /** 蛔虫丝状卵巢组织：中后段假体腔内盘绕的丝状卵巢管组织 */
    public static final Block ASCARIS_OVARY_TISSUE = register(
            new AscarisTissueBlock(JRIds.blockProps("ascaris_ovary_tissue")
                    .mapColor(MapColor.SNOW)
                    .strength(0.8f, 2.0f)
                    .lightLevel(state -> 8)
                    .sound(SoundType.SHROOMLIGHT)),
            "ascaris_ovary_tissue",
            true
    );

    /** 甜味食糜团：肠道内尚未完全吸收的温甜半流质食糜块（支持粉蜜/发光浆果/蜂蜜金苹 3 种风味，发光浆果与蜜金自带柔光） */
    public static final Block ASCARIS_CHYME_BLOCK = register(
            new AscarisChymeBlock(JRIds.blockProps("ascaris_chyme_block")
                    .mapColor(MapColor.COLOR_ORANGE)
                    .strength(0.5f, 1.0f)
                    .noOcclusion()
                    .lightLevel(state -> switch (state.getValue(AscarisChymeBlock.FLAVOR)) {
                        case AscarisChymeBlock.FLAVOR_GLOW -> 12;
                        case AscarisChymeBlock.FLAVOR_HONEY_GOLD -> 10;
                        default -> 6;
                    })
                    .sound(SoundType.HONEY_BLOCK)),
            "ascaris_chyme_block",
            true
    );

    /** 柔粉肠绒毛：微摆发光的无碰撞生物绒毛/黏膜垂丝，支持地面丛生与顶壁垂挂 */
    public static final Block ASCARIS_MICROVILLI = register(
            new AscarisMicrovilliBlock(JRIds.blockProps("ascaris_microvilli")
                    .mapColor(MapColor.COLOR_PINK)
                    .strength(0.2f, 0.5f)
                    .noCollision()
                    .noOcclusion()
                    .lightLevel(state -> 5)
                    .sound(SoundType.CHERRY_LEAVES)),
            "ascaris_microvilli",
            true
    );

    /** 柔暖体腔软垫：温暖玫瑰蜜桃微光软垫，右键依偎温暖回血、清疲劳与宫寒，减免 85% 摔落伤 */
    public static final Block ASCARIS_WARM_CUSHION = register(
            new AscarisWarmCushionBlock(JRIds.blockProps("ascaris_warm_cushion")
                    .mapColor(MapColor.COLOR_PINK)
                    .strength(0.8f, 2.0f)
                    .noOcclusion()
                    .lightLevel(state -> 11)
                    .sound(SoundType.WOOL)),
            "ascaris_warm_cushion",
            true
    );

    /** 蛆娘恒温生态培养箱：放入无菌粉白蛆卵即可培育人工粉白蛆娘 */
    public static final Block MAGGOT_INCUBATOR = registerWithTooltip(
            new org.cneko.justarod.maggot.MaggotIncubatorBlock(JRIds.blockProps("maggot_incubator")
                    .mapColor(MapColor.COLOR_PINK)
                    .strength(0.9f, 2.5f)
                    .noOcclusion()
                    .lightLevel(state -> state.getValue(org.cneko.justarod.maggot.MaggotIncubatorBlock.INCUBATING) ? 13 : 6)
                    .sound(SoundType.GLASS)),
            "maggot_incubator",
            "block.justarod.maggot_incubator.hint"
    );

    /** 田园铜边活烹炖锅：放在营火/炉灶/火焰上方即可沸腾，直接丢进活体蛆娘观赏发抖挣扎与活体料理！ */
    public static final Block MAGGOT_COOKING_POT = registerWithTooltip(
            new org.cneko.justarod.maggot.MaggotCookingPotBlock(JRIds.blockProps("maggot_cooking_pot")
                    .mapColor(MapColor.COLOR_ORANGE)
                    .strength(1.2f, 3.0f)
                    .noOcclusion()
                    .lightLevel(state -> state.getValue(org.cneko.justarod.maggot.MaggotCookingPotBlock.HEATED) ? 9 : 0)
                    .sound(SoundType.LANTERN)),
            "maggot_cooking_pot",
            "block.justarod.maggot_cooking_pot.hint"
    );

    /** 豪华蛆娘盛宴拼盘：农夫乐事风可放置餐桌大菜（共 4 份，联机一起挖着吃！） */
    public static final Block MAGGOT_FEAST_PLATTER = registerWithTooltip(
            new org.cneko.justarod.maggot.MaggotFeastPlatterBlock(JRIds.blockProps("maggot_feast_platter")
                    .mapColor(MapColor.COLOR_PINK)
                    .strength(0.5f, 1.0f)
                    .noOcclusion()
                    .sound(SoundType.WOOD)),
            "maggot_feast_platter",
            "block.justarod.maggot_feast_platter.hint"
    );

    /** 蛆团温差反应堆：一大群蛆娘代谢产热 × 蓝冰冷端塞贝克温差发电（输出标准 FE/E） */
    public static final Block MAGGOT_THERMO_REACTOR = registerWithTooltip(
            new org.cneko.justarod.maggot.MaggotThermoReactorBlock(JRIds.blockProps("maggot_thermo_reactor")
                    .mapColor(MapColor.COLOR_ORANGE)
                    .strength(2.0f, 5.0f)
                    .noOcclusion()
                    .lightLevel(state -> state.getValue(org.cneko.justarod.maggot.MaggotThermoReactorBlock.OVERHEATING) ? 14
                            : (state.getValue(org.cneko.justarod.maggot.MaggotThermoReactorBlock.ACTIVE) ? 11 : 0))
                    .sound(SoundType.COPPER)),
            "maggot_thermo_reactor",
            "block.justarod.maggot_thermo_reactor.hint"
    );

    /** 生物凝胶蓄电舱：1M FE 大容量存电 + 电动末地烛快充 UI + 带电挖掘便携充电宝（兼容 Fabric/NeoForge 能量 API） */
    public static final Block MAGGOT_ENERGY_CELL = registerWithCustomItem(
            new org.cneko.justarod.maggot.MaggotEnergyCellBlock(JRIds.blockProps("maggot_energy_cell")
                    .mapColor(MapColor.COLOR_LIGHT_BLUE)
                    .strength(2.0f, 5.0f)
                    .noOcclusion()
                    .lightLevel(state -> switch (state.getValue(org.cneko.justarod.maggot.MaggotEnergyCellBlock.FILL_LEVEL)) {
                        case 1 -> 4;
                        case 2 -> 7;
                        case 3 -> 10;
                        case 4 -> 14;
                        default -> 0;
                    })
                    .sound(SoundType.COPPER)),
            "maggot_energy_cell",
            block -> new org.cneko.justarod.maggot.MaggotEnergyCellBlockItem(block, JRIds.itemProps("maggot_energy_cell").stacksTo(1))
    );

    /** 匠魂风格「蛆团反应堆端口」：可嵌在多方块边缘或外壁，自动出电（FE/E）并接收漏斗/管道食物注入！ */
    public static final Block MAGGOT_REACTOR_PORT = registerWithTooltip(
            new org.cneko.justarod.maggot.MaggotReactorPortBlock(JRIds.blockProps("maggot_reactor_port")
                    .mapColor(MapColor.COLOR_ORANGE)
                    .strength(2.0f, 5.0f)
                    .lightLevel(state -> state.getValue(org.cneko.justarod.maggot.MaggotReactorPortBlock.LINKED) ? 9 : 0)
                    .sound(SoundType.COPPER)),
            "maggot_reactor_port",
            "block.justarod.maggot_reactor_port.hint"
    );

    /** 极寒超导散热块：-55°C ~ -85°C 高阶反应堆冷端散热物，专治大型蛆团反应堆过热！ */
    public static final Block MAGGOT_CRYO_COOLER = registerWithCustomItem(
            new org.cneko.justarod.maggot.MaggotCryoCoolerBlock(JRIds.blockProps("maggot_cryo_cooler")
                    .mapColor(MapColor.ICE)
                    .strength(2.5f, 6.0f)
                    .lightLevel(state -> 7)
                    .sound(SoundType.GLASS)),
            "maggot_cryo_cooler",
            block -> new org.cneko.justarod.maggot.MaggotCryoCoolerBlock.Item(block, JRIds.itemProps("maggot_cryo_cooler"))
    );

    /** 甜点粘虫板（蟑螂屋）：放甜食激活诱饵粘住野生蟑螂娘，若粘住曲奇会引来绯缎飞扑撕板救妹！ */
    public static final Block ROACH_GLUE_TRAP = registerWithTooltip(
            new org.cneko.justarod.roach.RoachGlueTrapBlock(JRIds.blockProps("roach_glue_trap")
                    .mapColor(MapColor.SAND)
                    .strength(0.3f, 0.5f)
                    .noCollision()
                    .noOcclusion()
                    .sound(SoundType.SLIME_BLOCK)),
            "roach_glue_trap",
            "block.justarod.roach_glue_trap.hint"
    );

    private static Block playerTissue(String name, MapColor color, int light) {
        return register(new Block(JRIds.blockProps(name).mapColor(color)
                .strength(0.85f, 2.0f).sound(SoundType.SHROOMLIGHT).lightLevel(state -> light)), name, true);
    }

    private static Block digestiveFluid(String id, DigestiveFluid fluid) {
        return register(new DigestiveFluidBlock(fluid, JRIds.blockProps(id)), id, false);
    }

    private static BlockBehaviour.Properties elasticTissueProps(String name, MapColor color, int light) {
        return JRIds.blockProps(name)
                .mapColor(color)
                .strength(0.85f, 2.0f)
                .noOcclusion()
                .noLootTable()
                .isValidSpawn((state, level, pos, type) -> false)
                .isRedstoneConductor((state, level, pos) -> false)
                .isSuffocating((state, level, pos) -> false)
                .isViewBlocking((state, level, pos) -> false)
                .lightLevel(state -> light)
                .sound(SoundType.SHROOMLIGHT);
    }

    private static BlockBehaviour.Properties membraneProps(String name, MapColor color, int light) {
        return JRIds.blockProps(name)
                .mapColor(color)
                .strength(0.6f, 1.5f)
                .noOcclusion()
                .isValidSpawn((state, level, pos, type) -> false)
                .isRedstoneConductor((state, level, pos) -> false)
                .isSuffocating((state, level, pos) -> false)
                .isViewBlocking((state, level, pos) -> false)
                .lightLevel(state -> light)
                .sound(SoundType.FROGLIGHT);
    }

    public static void init(){
    }

    public static Block register(Block block, String name, boolean shouldRegisterItem) {

        Identifier id = Identifier.fromNamespaceAndPath(MODID, name);

        if (shouldRegisterItem) {
            BlockItem blockItem = new BlockItem(block, JRIds.itemProps(name));
            Registry.register(BuiltInRegistries.ITEM, id, blockItem);
        }

        return Registry.register(BuiltInRegistries.BLOCK, id, block);
    }

    public static Block registerWithTooltip(Block block, String name, String tooltipKey) {
        return registerWithCustomItem(block, name, b -> new BlockItem(b, JRIds.itemProps(name)) {
            @Override
            public void appendHoverText(net.minecraft.world.item.ItemStack stack, TooltipContext context,
                                        net.minecraft.world.item.component.TooltipDisplay display,
                                        java.util.function.Consumer<net.minecraft.network.chat.Component> adder,
                                        net.minecraft.world.item.TooltipFlag flag) {
                adder.accept(net.minecraft.network.chat.Component.translatable(tooltipKey)
                        .withStyle(net.minecraft.ChatFormatting.GRAY));
                super.appendHoverText(stack, context, display, adder, flag);
            }
        });
    }

    public static Block registerWithCustomItem(Block block, String name, java.util.function.Function<Block, BlockItem> itemFactory) {
        Identifier id = Identifier.fromNamespaceAndPath(MODID, name);
        Block registered = Registry.register(BuiltInRegistries.BLOCK, id, block);
        Registry.register(BuiltInRegistries.ITEM, id, itemFactory.apply(registered));
        return registered;
    }
}
