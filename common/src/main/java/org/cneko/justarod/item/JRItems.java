package org.cneko.justarod.item;

import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;
import org.cneko.justarod.JRIds;
import org.cneko.justarod.block.JRBlocks;
import org.cneko.justarod.effect.JREffects;
import org.cneko.justarod.item.armor.*;
import org.cneko.justarod.item.bdsm.*;
import org.cneko.justarod.item.bio.ClonerDevice;
import org.cneko.justarod.item.bio.ParthenogenesisCatalystItem;
import org.cneko.justarod.item.custom.DiaperItem;
import org.cneko.justarod.item.custom.PantsuGetterItem;
import org.cneko.justarod.item.custom.PantsuItem;
import org.cneko.justarod.item.electric.*;
import org.cneko.justarod.item.medical.*;
import org.cneko.justarod.item.rod.*;
import org.cneko.justarod.item.slime.DecomposeCatalystItem;
import org.cneko.justarod.item.slime.SlimeBellItem;
import org.cneko.justarod.item.syringe.*;
import org.cneko.justarod.maggot.LiveMaggotBowlItem;
import org.cneko.justarod.maggot.MaggotDishItem;
import org.cneko.justarod.maggot.MaggotEggItem;
import org.cneko.justarod.maggot.MaggotNutrientGelItem;
import org.cneko.justarod.maggot.MaggotSwarmJarItem;
import org.cneko.justarod.roach.BlueWhiteSlipperItem;
import org.cneko.justarod.roach.InsecticideSprayItem;

import java.util.function.Consumer;

import static org.cneko.justarod.Justarod.MODID;
import static org.cneko.justarod.block.JRBlocks.GOLDEN_LEAVES;

/*
仙之人兮列如喵
 */
public class JRItems {
    public static final SlimeRodItem SLIME_ROD = new SlimeRodItem();
    // ===== 驯服史莱姆系统 =====
    /** 史莱姆铃铛：确认驯服（信任满的野生史莱姆）/ 召回已绑定的驯服史莱姆 */
    public static final SlimeBellItem SLIME_BELL = new SlimeBellItem(JRIds.itemProps("slime_bell").stacksTo(1));
    /** 分解催化物：岩浆膏 + 虚弱药水 + 金苹果合成，喂给驯服史莱姆开启分解队列 */
    public static final DecomposeCatalystItem DECOMPOSE_CATALYST = new DecomposeCatalystItem(JRIds.itemProps("decompose_catalyst").stacksTo(16));
    public static final Item DRIED_FISH = new Item(JRIds.itemProps("dried_fish").food(new FoodProperties.Builder().nutrition(4).saturationModifier(0.5f).build()));
    public static final Item BODY_INFILTRATOR = new Item(JRIds.itemProps("body_infiltrator").stacksTo(1)) {
        @Override
        public void appendHoverText(
                ItemStack stack,
                TooltipContext context,
                TooltipDisplay display,
                Consumer<Component> adder,
                TooltipFlag type
        ) {
            adder.accept(Component.translatable("item.justarod.body_infiltrator.hint").withStyle(ChatFormatting.GRAY));
            super.appendHoverText(stack, context, display, adder, type);
        }
    };
    public static final GiantRodItem GIANT_ROD = new GiantRodItem();
    public static final LubricatingBookItem LUBRICATING_BOOK = new LubricatingBookItem();
    public static final RedstoneEndRod REDSTONE_ROD = new RedstoneEndRod();
    /** 注入式末地烛：可存 3 桶单一流体，插入 30 秒后喷入 */
    public static final InjectableEndRodItem INJECTABLE_END_ROD = new InjectableEndRodItem();
    public static final CactusRodItem CACTUS_ROD = new CactusRodItem();
    public static final EatableRodItem EATABLE_ROD = new EatableRodItem();
    public static final LongRodItem LONG_ROD = new LongRodItem();
    public static final LongerRodItem LONGER_ROD = new LongerRodItem();
    public static final LightningEndRodItem LIGHTNING_END_ROD = new LightningEndRodItem();
    public static final NetWorkingRodItem NETWORKING_ROD = new NetWorkingRodItem();
    public static final BasicElectricRodItem BASIC_ELECTRIC_ROD = new BasicElectricRodItem();
    public static final BremelanotideItem BREMELANOTIDE = new BremelanotideItem();
    public static final GrowthAgentItem GROWTH_AGENT = new GrowthAgentItem();
    public static final ReverseGrowthAgentItem REVERSE_GROWTH_AGENT = new ReverseGrowthAgentItem();
    public static final RodAgentItem ROD_AGENT = new RodAgentItem();
    public static final AdvancedElectricRodItem ADVANCED_ELECTRIC_ROD = new AdvancedElectricRodItem();
    public static final IndustrialElectricRodItem INDUSTRIAL_ROD = new IndustrialElectricRodItem();
    public static final org.cneko.justarod.item.rod.FirecrackerRodItem FirecrackerRodItem = new org.cneko.justarod.item.rod.FirecrackerRodItem();
    public static final InsertionPedestalItem INSERTION_PEDESTAL = new InsertionPedestalItem();
    public static final RetrieverItem RETRIEVER = new RetrieverItem();
    // 26.x：FoodProperties 不再携带药水效果，效果迁移到 CONSUMABLE 组件
    public static final Item SHENBAO = new Item(JRIds.itemProps("shenbao").food(new FoodProperties.Builder()
                    .nutrition(1).alwaysEdible()
                    .build())
            .component(DataComponents.CONSUMABLE, Consumable.builder()
                    .onConsume(new ApplyStatusEffectsConsumeEffect(new MobEffectInstance(JREffects.STRONG_EFFECT, 6000, 1, false, true)))
                    .build()));
    public static final FireworksRodItem FIREWORKS_ROD = new FireworksRodItem();
    public static final TribochargingRod TRIBOCHARGING_ROD = new TribochargingRod(JRIds.itemProps("tribocharging_rod"));
    public static final XPGun XP_GUN = new XPGun();
    public static final EndRodGunItem END_ROD_GUN = new EndRodGunItem();
    public static final EmpathyDollItem EMPATHY_DOLL = new EmpathyDollItem(JRIds.itemProps("empathy_doll"));
    public static final RemoteControlItem REMOTE_CONTROL = new RemoteControlItem(JRIds.itemProps("remote_control"));
    public static final IcedTeaItem ICED_TEA = new IcedTeaItem(JRIds.itemProps("iced_tea"));
    public static final FreeMatingItem FREE_MATING = new FreeMatingItem(JRIds.itemProps("free_mating"));
    public static final SanitaryTowel SANITARY_TOWEL = new SanitaryTowel(JRIds.itemProps("sanitary_towel"));
    public static final SterilizationPills STERILIZATION_PILLS = new SterilizationPills(JRIds.itemProps("sterilization_pills"));
    public static final Item BYT = new Item(JRIds.itemProps("byt"));
    public static final Item MOLE = new Item(JRIds.itemProps("mole").food(new FoodProperties.Builder().nutrition(1)
                    .alwaysEdible().build())
            .component(DataComponents.CONSUMABLE, Consumable.builder()
                    .onConsume(new ApplyStatusEffectsConsumeEffect(new MobEffectInstance(MobEffects.NAUSEA, 10, 0)))
                    .build()));
    public static final HPVVaccine HPV_VACCINE = new HPVVaccine(JRIds.itemProps("hpv_vaccine"));
    public static final CottonSwabItem COTTON_SWAB = new CottonSwabItem(JRIds.itemProps("cotton_swab").stacksTo(1));
    public static final ScalpelItem SCALPEL = new ScalpelItem(JRIds.itemProps("scalpel"));
    public static final Item UTERUS = new Item(JRIds.itemProps("uterus").food(new FoodProperties.Builder().nutrition(6).alwaysEdible().build()));
    public static final BrithControllingPill BRITH_CONTROLLING_PILL = new BrithControllingPill(JRIds.itemProps("brith_controlling_pill"));
    public static final AbortionPillItem ABORtiON_PILL = new AbortionPillItem(JRIds.itemProps("abortion_pill"));
    public static final EstrogenItem ESTROGEN = new EstrogenItem(JRIds.itemProps("estrogen"));
    public static final TestosteroneItem TESTOSTERONE = new TestosteroneItem(JRIds.itemProps("testosterone"));
    public static final AntiAndrogenItem ANTI_ANDROGEN = new AntiAndrogenItem(JRIds.itemProps("anti_androgen"));
    public static final Item AROMATASE = new Item(JRIds.itemProps("aromatase").stacksTo(1));
    public static final PenicillinItem PENICILLIN = new PenicillinItem(JRIds.itemProps("penicillin"));
    public static final BallMouthItem BALL_MOUTH = new BallMouthItem(JRIds.itemProps("ball_mouth"));
    public static final ElectricShockDeviceItem ELECTRIC_SHOCK_DEVICE = new ElectricShockDeviceItem(JRIds.itemProps("electric_shock_device"));
    public static final ElectricShockController ELECTRIC_SHOCK_CONTROLLER = new ElectricShockController(JRIds.itemProps("electric_shock_controller"));
    public static final WhipItem WHIP = new WhipItem(JRIds.itemProps("whip"));
    public static final ContractWhipItem CONTRACT_WHIP = new ContractWhipItem(JRIds.itemProps("contract_whip"));
    public static final BindingRopeItem BINDING_ROPE = new BindingRopeItem(JRIds.itemProps("binding_rope"));
    public static final EyePatchItem EYE_PATCH = new EyePatchItem(JRIds.itemProps("eye_patch"));
    public static final EarplugItem EARPLUG = new EarplugItem(JRIds.itemProps("earplug"));
    public static final HandcuffesItem HANDCUFFES = new HandcuffesItem(JRIds.itemProps("handcuffes"));
    public static final ShacklesItem SHACKLES = new ShacklesItem(JRIds.itemProps("shackles"));
    public static final Item HANDCUFFES_RING = new Item(JRIds.itemProps("handcuffes_ring"));
    public static final Item HANDCUFFES_CHAIN = new Item(JRIds.itemProps("handcuffes_chain"));
    public static final NoMatingPlz NO_MATING_PLZ = new NoMatingPlz(JRIds.itemProps("no_mating_plz"));
    public static final BoneMealItem EXCREMENT = new BoneMealItem(JRIds.itemProps("excrement").food(new FoodProperties.Builder().alwaysEdible().nutrition(1)
                    .build())
            .component(DataComponents.CONSUMABLE, Consumable.builder()
                    .onConsume(new ApplyStatusEffectsConsumeEffect(new MobEffectInstance(MobEffects.NAUSEA, 200, 0)))
                    .build()));
    public static final GenderChangePotionItem FEMALE_POTION = new GenderChangePotionItem(JRIds.itemProps("female_potion"), GenderChangePotionItem.Gender.FEMALE);
    public static final GenderChangePotionItem MALE_POTION = new GenderChangePotionItem(JRIds.itemProps("male_potion"), GenderChangePotionItem.Gender.MALE);
    public static final SpermRetrievalDeviceItem SPERM_RETRIEVAL_DEVICE = new SpermRetrievalDeviceItem(5 * 60 * 20, JRIds.itemProps("sperm_retrieval_device"));
    public static final FrozenSpermRetrievalDeviceItem FROZEN_SPERM_RETRIEVAL_DEVICE = new FrozenSpermRetrievalDeviceItem(JRIds.itemProps("frozen_sperm_retrieval_device"));
    public static final ClonerDevice CLONER_DEVICE = new ClonerDevice();
    public static final PantsuItem PANTSU = new PantsuItem(JRArmorMaterials.PANTSU_MATERIAL, JRIds.itemProps("pantsu").stacksTo(1));
    public static final PantsuGetterItem PANTSU_GETTER = new PantsuGetterItem(JRIds.itemProps("pantsu_getter").stacksTo(1));
    public static final DiaperItem DIAPER = new DiaperItem(JRArmorMaterials.DIAPER_MATERIAL, JRIds.itemProps("diaper").stacksTo(1));
    public static final AidsVaccine AIDS_VACCINE = new AidsVaccine(JRIds.itemProps("aids_vaccine"));
    public static final TamsulosinCapsuleItem TAMSULOSIN_CAPSULE = new TamsulosinCapsuleItem(JRIds.itemProps("tamsulosin_capsule"));
    public static final ChemotherapyDrugItem CHEMOTHERAPY_DRUG = new ChemotherapyDrugItem(JRIds.itemProps("chemotherapy_drug"));
    public static final ParthenogenesisCatalystItem PARTHENOGENESIS_CATALYST = new ParthenogenesisCatalystItem(JRIds.itemProps("parthenogenesis_catalyst").stacksTo(1));
    public static final YuriMatingMatingMatingItem YURI_MATING_MATING_MATING = new YuriMatingMatingMatingItem();
    // ===== 蛔虫感染 & 粉白蛔虫娘 =====
    public static final PagodaCandyItem PAGODA_CANDY = new PagodaCandyItem(JRIds.itemProps("pagoda_candy").stacksTo(32));
    public static final AlbendazoleItem ALBENDAZOLE = new AlbendazoleItem(JRIds.itemProps("albendazole").stacksTo(32));
    public static final Item ASCARIS_EGG_CAPSULE = new Item(JRIds.itemProps("ascaris_egg_capsule").stacksTo(16)
            .food(new FoodProperties.Builder().nutrition(1).saturationModifier(0.1f).alwaysEdible().build())
            .component(DataComponents.CONSUMABLE, Consumable.builder().consumeSeconds(1.2f).build()));
    public static final AscarisMoltItem ASCARIS_MOLT = new AscarisMoltItem(JRIds.itemProps("ascaris_molt"));
    public static final AscarisBellItem ASCARIS_BELL = new AscarisBellItem(JRIds.itemProps("ascaris_bell").stacksTo(1));
    // ===== 蟑螂娘（曲奇 × 绯缎）整活三件套 =====
    public static final BlueWhiteSlipperItem BLUE_WHITE_SLIPPER = new BlueWhiteSlipperItem(JRIds.itemProps("blue_white_slipper").stacksTo(1).durability(64));
    public static final InsecticideSprayItem INSECTICIDE_SPRAY = new InsecticideSprayItem(JRIds.itemProps("insecticide_spray").stacksTo(1).durability(24));
    public static final Item AMBER_CHITIN_PLATE = new Item(JRIds.itemProps("amber_chitin_plate").stacksTo(64));
    public static final AbdomenScannerItem ABDOMEN_SCANNER = new AbdomenScannerItem(JRIds.itemProps("abdomen_scanner").stacksTo(1));
    // ===== 粉白/野生蛆娘双形态系统 =====
    public static final MaggotEggItem MAGGOT_EGG = new MaggotEggItem(JRIds.itemProps("maggot_egg").stacksTo(16));
    public static final MaggotNutrientGelItem MAGGOT_NUTRIENT_GEL = new MaggotNutrientGelItem(JRIds.itemProps("maggot_nutrient_gel").stacksTo(32)
            .food(new FoodProperties.Builder().nutrition(6).saturationModifier(0.8f).alwaysEdible().build())
            .component(DataComponents.CONSUMABLE, Consumable.builder().consumeSeconds(1.1f).build()));
    public static final Item MAGGOT_SILK = new Item(JRIds.itemProps("maggot_silk").stacksTo(64));
    public static final Item MAGGOT_BEAUTY_BOW = new Item(JRIds.itemProps("maggot_beauty_bow").stacksTo(16));
    // ===== 活体蛆娘田园烹饪 & 农夫乐事软联动料理 =====
    public static final LiveMaggotBowlItem LIVE_MAGGOT_BOWL = new LiveMaggotBowlItem(JRIds.itemProps("live_maggot_bowl").stacksTo(1));
    public static final MaggotSwarmJarItem MAGGOT_SWARM_JAR = new MaggotSwarmJarItem(JRIds.itemProps("maggot_swarm_jar").stacksTo(1));
    public static final MaggotDishItem MAGGOT_SIMMER_SOUP = new MaggotDishItem(
            JRIds.itemProps("maggot_simmer_soup").stacksTo(16)
                    .food(new FoodProperties.Builder().nutrition(10).saturationModifier(0.9f).alwaysEdible().build())
                    .component(DataComponents.CONSUMABLE, Consumable.builder().consumeSeconds(1.4f).build()),
            MaggotDishItem.METHOD_SIMMER,
            true
    );
    public static final MaggotDishItem MAGGOT_SKILLET_ROAST = new MaggotDishItem(
            JRIds.itemProps("maggot_skillet_roast").stacksTo(16)
                    .food(new FoodProperties.Builder().nutrition(11).saturationModifier(0.95f).alwaysEdible().build())
                    .component(DataComponents.CONSUMABLE, Consumable.builder().consumeSeconds(1.3f).build()),
            MaggotDishItem.METHOD_SKILLET,
            false
    );
    public static final MaggotDishItem MAGGOT_LIVE_SASHIMI = new MaggotDishItem(
            JRIds.itemProps("maggot_live_sashimi").stacksTo(16)
                    .food(new FoodProperties.Builder().nutrition(8).saturationModifier(0.85f).alwaysEdible().build())
                    .component(DataComponents.CONSUMABLE, Consumable.builder().consumeSeconds(1.1f).build()),
            MaggotDishItem.METHOD_SASHIMI,
            true
    );
    public static final MaggotDishItem MAGGOT_ONSEN_PUDDING = new MaggotDishItem(
            JRIds.itemProps("maggot_onsen_pudding").stacksTo(16)
                    .food(new FoodProperties.Builder().nutrition(12).saturationModifier(1.1f).alwaysEdible().build())
                    .component(DataComponents.CONSUMABLE, Consumable.builder().consumeSeconds(1.2f).build()),
            MaggotDishItem.METHOD_ONSEN,
            true
    );

    public static ResourceKey<CreativeModeTab> JR_ITEM_GROUP_KEY = null;
    public static CreativeModeTab JR_ITEM_GROUP = null;

    public static void init() {
        // 注册物品
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "dried_fish"), DRIED_FISH);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "slime_rod"), SLIME_ROD);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "slime_bell"), SLIME_BELL);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "decompose_catalyst"), DECOMPOSE_CATALYST);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "body_infiltrator"), BODY_INFILTRATOR);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "giant_rod"), GIANT_ROD);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "lubricating_book"), LUBRICATING_BOOK);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "redstone_rod"), REDSTONE_ROD);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "injectable_end_rod"), INJECTABLE_END_ROD);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "cactus_rod"), CACTUS_ROD);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "eatable_rod"), EATABLE_ROD);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "long_rod"), LONG_ROD);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "longer_rod"), LONGER_ROD);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "lightning_end_rod"), LIGHTNING_END_ROD);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "networking_rod"), NETWORKING_ROD);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "basic_electric_rod"), BASIC_ELECTRIC_ROD);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "bremelanotide"), BREMELANOTIDE);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "growth_agent"), GROWTH_AGENT);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "reverse_growth_agent"), REVERSE_GROWTH_AGENT);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "rod_agent"), ROD_AGENT);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "advanced_electric_rod"), ADVANCED_ELECTRIC_ROD);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "industrial_electric_rod"), INDUSTRIAL_ROD);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "firecracker_rod"), FirecrackerRodItem);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "tribocharging_rod"), TRIBOCHARGING_ROD);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "insertion_pedestal"), INSERTION_PEDESTAL);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "retriever"), RETRIEVER);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "shenbao"), SHENBAO);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, FireworksRodItem.ID), FIREWORKS_ROD);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "xp_gun"), XP_GUN);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "end_rod_gun"), END_ROD_GUN);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "empathy_doll"), EMPATHY_DOLL);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "remote_control"), REMOTE_CONTROL);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "iced_tea"), ICED_TEA);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "free_mating"), FREE_MATING);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "sanitary_towel"), SANITARY_TOWEL);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "sterilization_pills"), STERILIZATION_PILLS);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "byt"), BYT);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "mole"), MOLE);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "hpv_vaccine"), HPV_VACCINE);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "cotton_swab"), COTTON_SWAB);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "scalpel"), SCALPEL);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "uterus"), UTERUS);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "brith_controlling_pill"), BRITH_CONTROLLING_PILL);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "abortion_pill"), ABORtiON_PILL);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "estrogen"), ESTROGEN);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "testosterone"), TESTOSTERONE);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "anti_androgen"), ANTI_ANDROGEN);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "aromatase"), AROMATASE);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "penicillin"), PENICILLIN);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "ball_mouth"), BALL_MOUTH);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "electric_shock_device"), ELECTRIC_SHOCK_DEVICE);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "electric_shock_controller"), ELECTRIC_SHOCK_CONTROLLER);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "whip"), WHIP);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "contract_whip"), CONTRACT_WHIP);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "binding_rope"), BINDING_ROPE);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "eye_patch"), EYE_PATCH);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "earplug"), EARPLUG);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "handcuffes"), HANDCUFFES);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "shackles"), SHACKLES);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "handcuffes_ring"), HANDCUFFES_RING);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "handcuffes_chain"), HANDCUFFES_CHAIN);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "no_mating_plz"), NO_MATING_PLZ);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "excrement"), EXCREMENT);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "female_potion"), FEMALE_POTION);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "male_potion"), MALE_POTION);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "sperm_retrieval_device"), SPERM_RETRIEVAL_DEVICE);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "frozen_sperm_retrieval_device"), FROZEN_SPERM_RETRIEVAL_DEVICE);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "cloner_device"), CLONER_DEVICE);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "pantsu"), PANTSU);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "pantsu_getter"), PANTSU_GETTER);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "diaper"), DIAPER);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "aids_vaccine"), AIDS_VACCINE);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "tamsulosin_capsule"), TAMSULOSIN_CAPSULE);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "chemotherapy_drug"), CHEMOTHERAPY_DRUG);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "parthenogenesis_catalyst"), PARTHENOGENESIS_CATALYST);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "yuri_mating_mating_mating"), YURI_MATING_MATING_MATING);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "pagoda_candy"), PAGODA_CANDY);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "albendazole"), ALBENDAZOLE);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "ascaris_egg_capsule"), ASCARIS_EGG_CAPSULE);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "ascaris_molt"), ASCARIS_MOLT);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "ascaris_bell"), ASCARIS_BELL);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "abdomen_scanner"), ABDOMEN_SCANNER);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "maggot_egg"), MAGGOT_EGG);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "maggot_nutrient_gel"), MAGGOT_NUTRIENT_GEL);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "maggot_silk"), MAGGOT_SILK);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "maggot_beauty_bow"), MAGGOT_BEAUTY_BOW);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "live_maggot_bowl"), LIVE_MAGGOT_BOWL);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "maggot_swarm_jar"), MAGGOT_SWARM_JAR);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "maggot_simmer_soup"), MAGGOT_SIMMER_SOUP);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "maggot_skillet_roast"), MAGGOT_SKILLET_ROAST);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "maggot_live_sashimi"), MAGGOT_LIVE_SASHIMI);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "maggot_onsen_pudding"), MAGGOT_ONSEN_PUDDING);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "blue_white_slipper"), BLUE_WHITE_SLIPPER);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "insecticide_spray"), INSECTICIDE_SPRAY);
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "amber_chitin_plate"), AMBER_CHITIN_PLATE);
        // 注册物品组
        JR_ITEM_GROUP_KEY = ResourceKey.create(Registries.CREATIVE_MODE_TAB, Identifier.fromNamespaceAndPath(MODID, "item_group"));
        JR_ITEM_GROUP = FabricCreativeModeTab.builder()
                .icon(() -> new ItemStack(SLIME_ROD))
                .title(Component.translatable("itemGroup.justarod"))
                .build();
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, JR_ITEM_GROUP_KEY, JR_ITEM_GROUP);

        CreativeModeTabEvents.modifyOutputEvent(JR_ITEM_GROUP_KEY).register(entries -> {
            entries.accept(SLIME_ROD);
            entries.accept(SLIME_BELL);
            entries.accept(DECOMPOSE_CATALYST);
            entries.accept(BODY_INFILTRATOR);
            entries.accept(DRIED_FISH);
            entries.accept(GIANT_ROD);
            entries.accept(LUBRICATING_BOOK);
            entries.accept(REDSTONE_ROD);
            entries.accept(INJECTABLE_END_ROD);
            entries.accept(CACTUS_ROD);
            entries.accept(EATABLE_ROD);
            entries.accept(LONG_ROD);
            entries.accept(LONGER_ROD);
            entries.accept(LIGHTNING_END_ROD);
            entries.accept(NETWORKING_ROD);
            entries.accept(GOLDEN_LEAVES);
            entries.accept(BASIC_ELECTRIC_ROD);
            entries.accept(ADVANCED_ELECTRIC_ROD);
            entries.accept(INDUSTRIAL_ROD);
            entries.accept(FirecrackerRodItem);
            entries.accept(BREMELANOTIDE);
            entries.accept(GROWTH_AGENT);
            entries.accept(REVERSE_GROWTH_AGENT);
            entries.accept(ROD_AGENT);
            entries.accept(INSERTION_PEDESTAL);
            entries.accept(RETRIEVER);
            entries.accept(SHENBAO);
            entries.accept(FIREWORKS_ROD);
            entries.accept(TRIBOCHARGING_ROD);
            entries.accept(XP_GUN);
            entries.accept(END_ROD_GUN);
            entries.accept(EMPATHY_DOLL);
            // 末地烛陷阱（方块物品）
            entries.accept(JRBlocks.END_ROD_TRAP.asItem());
            entries.accept(REMOTE_CONTROL);
            entries.accept(ICED_TEA);
            entries.accept(FREE_MATING);
            entries.accept(SANITARY_TOWEL);
            entries.accept(STERILIZATION_PILLS);
            entries.accept(BYT);
            entries.accept(MOLE);
            entries.accept(HPV_VACCINE);
            entries.accept(COTTON_SWAB);
            entries.accept(SCALPEL);
            entries.accept(UTERUS);
            entries.accept(BRITH_CONTROLLING_PILL);
            entries.accept(ABORtiON_PILL);
            entries.accept(ESTROGEN);
            entries.accept(TESTOSTERONE);
            entries.accept(ANTI_ANDROGEN);
            entries.accept(AROMATASE);
            entries.accept(PENICILLIN);
            entries.accept(BALL_MOUTH);
            entries.accept(ELECTRIC_SHOCK_DEVICE);
            entries.accept(ELECTRIC_SHOCK_CONTROLLER);
            entries.accept(WHIP);
            entries.accept(CONTRACT_WHIP);
            entries.accept(BINDING_ROPE);
            entries.accept(EYE_PATCH);
            entries.accept(EARPLUG);
            entries.accept(HANDCUFFES);
            entries.accept(SHACKLES);
            entries.accept(HANDCUFFES_RING);
            entries.accept(HANDCUFFES_CHAIN);
            entries.accept(NO_MATING_PLZ);
            entries.accept(EXCREMENT);
            entries.accept(FEMALE_POTION);
            entries.accept(MALE_POTION);
            entries.accept(SPERM_RETRIEVAL_DEVICE);
            entries.accept(FROZEN_SPERM_RETRIEVAL_DEVICE);
            entries.accept(CLONER_DEVICE);
            entries.accept(PANTSU);
            entries.accept(PANTSU_GETTER);
            entries.accept(DIAPER);
            entries.accept(AIDS_VACCINE);
            entries.accept(TAMSULOSIN_CAPSULE);
            entries.accept(CHEMOTHERAPY_DRUG);
            entries.accept(PARTHENOGENESIS_CATALYST);
            entries.accept(YURI_MATING_MATING_MATING);
            entries.accept(PAGODA_CANDY);
            entries.accept(ALBENDAZOLE);
            entries.accept(ASCARIS_EGG_CAPSULE);
            entries.accept(ASCARIS_MOLT);
            entries.accept(ASCARIS_BELL);
            entries.accept(ABDOMEN_SCANNER);
            // 粉白蛔虫娘体内自定义生物组织方块
            entries.accept(JRBlocks.ASCARIS_CUTICLE.asItem());
            entries.accept(JRBlocks.ASCARIS_MUSCLE.asItem());
            entries.accept(JRBlocks.ASCARIS_MUCOSA.asItem());
            entries.accept(JRBlocks.ASCARIS_MUCOSA_STAIRS.asItem());
            entries.accept(JRBlocks.ASCARIS_NERVE_CORD.asItem());
            entries.accept(JRBlocks.ASCARIS_EXCRETORY_MEMBRANE.asItem());
            entries.accept(JRBlocks.ASCARIS_INTESTINAL_MEMBRANE.asItem());
            entries.accept(JRBlocks.ASCARIS_PSEUDOCOELOM_MEMBRANE.asItem());
            entries.accept(JRBlocks.ASCARIS_UTERINE_WALL.asItem());
            entries.accept(JRBlocks.ASCARIS_EGG_SAC.asItem());
            entries.accept(JRBlocks.ASCARIS_OVARY_TISSUE.asItem());
            entries.accept(JRBlocks.ASCARIS_CHYME_BLOCK.asItem());
            entries.accept(JRBlocks.ASCARIS_MICROVILLI.asItem());
            entries.accept(JRBlocks.ASCARIS_WARM_CUSHION.asItem());
            // 粉白/野生蛆娘双形态系统
            entries.accept(MAGGOT_EGG);
            entries.accept(MAGGOT_NUTRIENT_GEL);
            entries.accept(MAGGOT_SILK);
            entries.accept(MAGGOT_BEAUTY_BOW);
            entries.accept(JRBlocks.MAGGOT_INCUBATOR.asItem());
            entries.accept(JRBlocks.MAGGOT_COOKING_POT.asItem());
            entries.accept(JRBlocks.MAGGOT_FEAST_PLATTER.asItem());
            entries.accept(JRBlocks.MAGGOT_THERMO_REACTOR.asItem());
            entries.accept(JRBlocks.MAGGOT_REACTOR_PORT.asItem());
            entries.accept(JRBlocks.MAGGOT_CRYO_COOLER.asItem());
            entries.accept(JRBlocks.MAGGOT_ENERGY_CELL.asItem());
            entries.accept(MAGGOT_SWARM_JAR);
            entries.accept(LIVE_MAGGOT_BOWL);
            entries.accept(MAGGOT_SIMMER_SOUP);
            entries.accept(MAGGOT_SKILLET_ROAST);
            entries.accept(MAGGOT_LIVE_SASHIMI);
            entries.accept(MAGGOT_ONSEN_PUDDING);
            // 蟑螂娘整活三件套与掉落
            entries.accept(BLUE_WHITE_SLIPPER);
            entries.accept(INSECTICIDE_SPRAY);
            entries.accept(JRBlocks.ROACH_GLUE_TRAP.asItem());
            entries.accept(AMBER_CHITIN_PLATE);
        });
    }

    public static Holder<MobEffect> entry(MobEffect effect) {
        return effect != null ? BuiltInRegistries.MOB_EFFECT.wrapAsHolder(effect) : null;
    }
}
