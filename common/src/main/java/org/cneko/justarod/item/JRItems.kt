package org.cneko.justarod.item

import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents
import net.minecraft.core.component.DataComponents
import net.minecraft.world.food.FoodProperties
import net.minecraft.world.effect.MobEffect
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.item.equipment.ArmorType
import net.minecraft.world.item.component.Consumable
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect
import net.minecraft.world.item.BoneMealItem
import net.minecraft.world.item.Item
import net.minecraft.world.item.Item.Properties
import net.minecraft.world.item.CreativeModeTab
import net.minecraft.world.item.ItemStack
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.Registry
import net.minecraft.resources.ResourceKey
import net.minecraft.core.Holder
import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
import org.cneko.justarod.Justarod.MODID
import org.cneko.justarod.JRIds

import org.cneko.justarod.block.JRBlocks.*
import org.cneko.justarod.effect.JREffects
import org.cneko.justarod.item.rod.*
import org.cneko.justarod.item.armor.*
import org.cneko.justarod.item.bdsm.*
import org.cneko.justarod.item.bio.ClonerDevice
import org.cneko.justarod.item.bio.ParthenogenesisCatalystItem
import org.cneko.justarod.item.custom.DiaperItem
import org.cneko.justarod.item.custom.PantsuItem
import org.cneko.justarod.item.custom.PantsuGetterItem
import org.cneko.justarod.item.electric.*
import org.cneko.justarod.item.medical.*
import org.cneko.justarod.item.syringe.*
import org.cneko.justarod.item.slime.DecomposeCatalystItem
import org.cneko.justarod.item.slime.SlimeBellItem

/*
仙之人兮列如喵
 */
class JRItems {
    companion object{
        val SLIME_ROD = SlimeRodItem()
        // ===== 驯服史莱姆系统 =====
        /** 史莱姆铃铛：确认驯服（信任满的野生史莱姆）/ 召回已绑定的驯服史莱姆 */
        val SLIME_BELL = SlimeBellItem(JRIds.itemProps("slime_bell").stacksTo(1))
        /** 分解催化物：岩浆膏 + 虚弱药水 + 金苹果合成，喂给驯服史莱姆开启分解队列 */
        val DECOMPOSE_CATALYST = DecomposeCatalystItem(JRIds.itemProps("decompose_catalyst").stacksTo(16))
        val DRIED_FISH = Item(JRIds.itemProps("dried_fish").food(FoodProperties.Builder().nutrition(4).saturationModifier(0.5f).build()))
        val BODY_INFILTRATOR = object : Item(JRIds.itemProps("body_infiltrator").stacksTo(1)) {
            override fun appendHoverText(
                stack: ItemStack,
                context: TooltipContext,
                display: net.minecraft.world.item.component.TooltipDisplay,
                adder: java.util.function.Consumer<Component>,
                type: net.minecraft.world.item.TooltipFlag
            ) {
                adder.accept(Component.translatable("item.justarod.body_infiltrator.hint").withStyle(net.minecraft.ChatFormatting.GRAY))
                super.appendHoverText(stack, context, display, adder, type)
            }
        }
        val GIANT_ROD = GiantRodItem()
        val LUBRICATING_BOOK = LubricatingBookItem()
        val REDSTONE_ROD = RedstoneEndRod()
        /** 注入式末地烛：可存 3 桶单一流体，插入 30 秒后喷入 */
        val INJECTABLE_END_ROD = org.cneko.justarod.item.rod.InjectableEndRodItem()
        val CACTUS_ROD = CactusRodItem()
        val EATABLE_ROD = EatableRodItem()
        val LONG_ROD = LongRodItem()
        val LONGER_ROD = LongerRodItem()
        val LIGHTNING_END_ROD = LightningEndRodItem()
        val NETWORKING_ROD: NetWorkingRodItem = NetWorkingRodItem()
        val BASIC_ELECTRIC_ROD = BasicElectricRodItem()
        val BREMELANOTIDE = BremelanotideItem()
        val GROWTH_AGENT = GrowthAgentItem()
        val REVERSE_GROWTH_AGENT = ReverseGrowthAgentItem()
        val ROD_AGENT = RodAgentItem()
        val ADVANCED_ELECTRIC_ROD = AdvancedElectricRodItem()
        val INDUSTRIAL_ROD = IndustrialElectricRodItem()
        val FirecrackerRodItem = FirecrackerRodItem()
        val INSERTION_PEDESTAL = InsertionPedestalItem()
        val RETRIEVER = RetrieverItem()
        // 26.x：FoodProperties 不再携带药水效果，效果迁移到 CONSUMABLE 组件
        val SHENBAO = Item(JRIds.itemProps("shenbao").food(FoodProperties.Builder()
            .nutrition(1).alwaysEdible()
            .build())
            .component(DataComponents.CONSUMABLE, Consumable.builder()
                .onConsume(ApplyStatusEffectsConsumeEffect(MobEffectInstance(JREffects.STRONG_EFFECT, 6000,1,false,true)))
                .build()))
        val FIREWORKS_ROD = FireworksRodItem()
        val TRIBOCHARGING_ROD = TribochargingRod(JRIds.itemProps("tribocharging_rod"))
        val XP_GUN = XPGun()
        val END_ROD_GUN = EndRodGunItem()
        val EMPATHY_DOLL = EmpathyDollItem(JRIds.itemProps("empathy_doll"))
        val REMOTE_CONTROL = RemoteControlItem(JRIds.itemProps("remote_control"))
        val ICED_TEA = IcedTeaItem(JRIds.itemProps("iced_tea"))
        val FREE_MATING = FreeMatingItem(JRIds.itemProps("free_mating"))
        val SANITARY_TOWEL = SanitaryTowel(JRIds.itemProps("sanitary_towel"))
        val STERILIZATION_PILLS = SterilizationPills(JRIds.itemProps("sterilization_pills"))
        val BYT = Item(JRIds.itemProps("byt"))
        val MOLE = Item(JRIds.itemProps("mole").food(FoodProperties.Builder().nutrition(1)
            .alwaysEdible().build())
            .component(DataComponents.CONSUMABLE, Consumable.builder()
                .onConsume(ApplyStatusEffectsConsumeEffect(MobEffectInstance(MobEffects.NAUSEA,10,0)))
                .build()))
        val HPV_VACCINE = HPVVaccine(JRIds.itemProps("hpv_vaccine"))
        val COTTON_SWAB = CottonSwabItem(JRIds.itemProps("cotton_swab").stacksTo(1))
        val SCALPEL = ScalpelItem(JRIds.itemProps("scalpel"))
        val UTERUS = Item(JRIds.itemProps("uterus").food(FoodProperties.Builder().nutrition(6).alwaysEdible().build()))
        val BRITH_CONTROLLING_PILL = BrithControllingPill(JRIds.itemProps("brith_controlling_pill"))
        val ABORtiON_PILL = AbortionPillItem(JRIds.itemProps("abortion_pill"))
        val ESTROGEN = EstrogenItem(JRIds.itemProps("estrogen"))
        val TESTOSTERONE = TestosteroneItem(JRIds.itemProps("testosterone"))
        val ANTI_ANDROGEN = AntiAndrogenItem(JRIds.itemProps("anti_androgen"))
        val AROMATASE = Item(JRIds.itemProps("aromatase").stacksTo(1))
        val PENICILLIN = PenicillinItem(JRIds.itemProps("penicillin"))
        val BALL_MOUTH = BallMouthItem(JRIds.itemProps("ball_mouth"))
        val ELECTRIC_SHOCK_DEVICE = ElectricShockDeviceItem(JRIds.itemProps("electric_shock_device"))
        val ELECTRIC_SHOCK_CONTROLLER = ElectricShockController(JRIds.itemProps("electric_shock_controller"))
        val WHIP = WhipItem(JRIds.itemProps("whip"))
        val CONTRACT_WHIP = ContractWhipItem(JRIds.itemProps("contract_whip"))
        val BINDING_ROPE = BindingRopeItem(JRIds.itemProps("binding_rope"))
        val EYE_PATCH = EyePatchItem(JRIds.itemProps("eye_patch"))
        val EARPLUG = EarplugItem(JRIds.itemProps("earplug"))
        val HANDCUFFES = HandcuffesItem(JRIds.itemProps("handcuffes"))
        val SHACKLES = ShacklesItem(JRIds.itemProps("shackles"))
        val HANDCUFFES_RING = Item(JRIds.itemProps("handcuffes_ring"))
        val HANDCUFFES_CHAIN = Item(JRIds.itemProps("handcuffes_chain"))
        val NO_MATING_PLZ = NoMatingPlz(JRIds.itemProps("no_mating_plz"))
        val EXCREMENT = BoneMealItem(JRIds.itemProps("excrement").food(FoodProperties.Builder().alwaysEdible().nutrition(1)
            .build())
            .component(DataComponents.CONSUMABLE, Consumable.builder()
                .onConsume(ApplyStatusEffectsConsumeEffect(MobEffectInstance(MobEffects.NAUSEA,200,0)))
                .build()))
        val FEMALE_POTION = GenderChangePotionItem(JRIds.itemProps("female_potion"),GenderChangePotionItem.Gender.FEMALE)
        val MALE_POTION = GenderChangePotionItem(JRIds.itemProps("male_potion"), GenderChangePotionItem.Gender.MALE)
        val SPERM_RETRIEVAL_DEVICE = SpermRetrievalDeviceItem(5*60*20,JRIds.itemProps("sperm_retrieval_device"))
        val FROZEN_SPERM_RETRIEVAL_DEVICE = FrozenSpermRetrievalDeviceItem(JRIds.itemProps("frozen_sperm_retrieval_device"))
        val CLONER_DEVICE = ClonerDevice()
        val PANTSU = PantsuItem(JRArmorMaterials.PANTSU_MATERIAL, JRIds.itemProps("pantsu").stacksTo(1))
        val PANTSU_GETTER = PantsuGetterItem(JRIds.itemProps("pantsu_getter").stacksTo(1))
        val DIAPER = DiaperItem(JRArmorMaterials.DIAPER_MATERIAL, JRIds.itemProps("diaper").stacksTo(1))
        val AIDS_VACCINE = AidsVaccine(JRIds.itemProps("aids_vaccine"))
        val TAMSULOSIN_CAPSULE = TamsulosinCapsuleItem(JRIds.itemProps("tamsulosin_capsule"))
        val CHEMOTHERAPY_DRUG = ChemotherapyDrugItem(JRIds.itemProps("chemotherapy_drug"))
        val PARTHENOGENESIS_CATALYST = ParthenogenesisCatalystItem(JRIds.itemProps("parthenogenesis_catalyst").stacksTo(1))
        val YURI_MATING_MATING_MATING = YuriMatingMatingMatingItem()
        // ===== 蛔虫感染 & 粉白蛔虫娘 =====
        val PAGODA_CANDY = PagodaCandyItem(JRIds.itemProps("pagoda_candy").stacksTo(32))
        val ALBENDAZOLE = AlbendazoleItem(JRIds.itemProps("albendazole").stacksTo(32))
        val ASCARIS_EGG_CAPSULE = Item(JRIds.itemProps("ascaris_egg_capsule").stacksTo(16)
            .food(FoodProperties.Builder().nutrition(1).saturationModifier(0.1f).alwaysEdible().build())
            .component(DataComponents.CONSUMABLE, Consumable.builder().consumeSeconds(1.2f).build()))
        val ASCARIS_MOLT = org.cneko.justarod.item.medical.AscarisMoltItem(JRIds.itemProps("ascaris_molt"))
        val ASCARIS_BELL = AscarisBellItem(JRIds.itemProps("ascaris_bell").stacksTo(1))
        // ===== 蟑螂娘（曲奇 × 绯缎）整活三件套 =====
        val BLUE_WHITE_SLIPPER = org.cneko.justarod.roach.BlueWhiteSlipperItem(JRIds.itemProps("blue_white_slipper").stacksTo(1).durability(64))
        val INSECTICIDE_SPRAY = org.cneko.justarod.roach.InsecticideSprayItem(JRIds.itemProps("insecticide_spray").stacksTo(1).durability(24))
        val AMBER_CHITIN_PLATE = Item(JRIds.itemProps("amber_chitin_plate").stacksTo(64))
        val ABDOMEN_SCANNER = AbdomenScannerItem(JRIds.itemProps("abdomen_scanner").stacksTo(1))
        // ===== 粉白/野生蛆娘双形态系统 =====
        val MAGGOT_EGG = org.cneko.justarod.maggot.MaggotEggItem(JRIds.itemProps("maggot_egg").stacksTo(16))
        val MAGGOT_NUTRIENT_GEL = org.cneko.justarod.maggot.MaggotNutrientGelItem(JRIds.itemProps("maggot_nutrient_gel").stacksTo(32)
            .food(FoodProperties.Builder().nutrition(6).saturationModifier(0.8f).alwaysEdible().build())
            .component(DataComponents.CONSUMABLE, Consumable.builder().consumeSeconds(1.1f).build()))
        val MAGGOT_SILK = Item(JRIds.itemProps("maggot_silk").stacksTo(64))
        val MAGGOT_BEAUTY_BOW = Item(JRIds.itemProps("maggot_beauty_bow").stacksTo(16))
        // ===== 活体蛆娘田园烹饪 & 农夫乐事软联动料理 =====
        val LIVE_MAGGOT_BOWL = org.cneko.justarod.maggot.LiveMaggotBowlItem(JRIds.itemProps("live_maggot_bowl").stacksTo(1))
        val MAGGOT_SWARM_JAR = org.cneko.justarod.maggot.MaggotSwarmJarItem(JRIds.itemProps("maggot_swarm_jar").stacksTo(1))
        val MAGGOT_SIMMER_SOUP = org.cneko.justarod.maggot.MaggotDishItem(
            JRIds.itemProps("maggot_simmer_soup").stacksTo(16)
                .food(FoodProperties.Builder().nutrition(10).saturationModifier(0.9f).alwaysEdible().build())
                .component(DataComponents.CONSUMABLE, Consumable.builder().consumeSeconds(1.4f).build()),
            org.cneko.justarod.maggot.MaggotDishItem.METHOD_SIMMER,
            true
        )
        val MAGGOT_SKILLET_ROAST = org.cneko.justarod.maggot.MaggotDishItem(
            JRIds.itemProps("maggot_skillet_roast").stacksTo(16)
                .food(FoodProperties.Builder().nutrition(11).saturationModifier(0.95f).alwaysEdible().build())
                .component(DataComponents.CONSUMABLE, Consumable.builder().consumeSeconds(1.3f).build()),
            org.cneko.justarod.maggot.MaggotDishItem.METHOD_SKILLET,
            false
        )
        val MAGGOT_LIVE_SASHIMI = org.cneko.justarod.maggot.MaggotDishItem(
            JRIds.itemProps("maggot_live_sashimi").stacksTo(16)
                .food(FoodProperties.Builder().nutrition(8).saturationModifier(0.85f).alwaysEdible().build())
                .component(DataComponents.CONSUMABLE, Consumable.builder().consumeSeconds(1.1f).build()),
            org.cneko.justarod.maggot.MaggotDishItem.METHOD_SASHIMI,
            true
        )
        val MAGGOT_ONSEN_PUDDING = org.cneko.justarod.maggot.MaggotDishItem(
            JRIds.itemProps("maggot_onsen_pudding").stacksTo(16)
                .food(FoodProperties.Builder().nutrition(12).saturationModifier(1.1f).alwaysEdible().build())
                .component(DataComponents.CONSUMABLE, Consumable.builder().consumeSeconds(1.2f).build()),
            org.cneko.justarod.maggot.MaggotDishItem.METHOD_ONSEN,
            true
        )

        var JR_ITEM_GROUP_KEY: ResourceKey<CreativeModeTab>? = null
        var JR_ITEM_GROUP: CreativeModeTab? = null
        fun init(){
            // 注册物品
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "dried_fish"), DRIED_FISH)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "slime_rod"), SLIME_ROD)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "slime_bell"), SLIME_BELL)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "decompose_catalyst"), DECOMPOSE_CATALYST)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "body_infiltrator"), BODY_INFILTRATOR)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "giant_rod"), GIANT_ROD)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "lubricating_book"), LUBRICATING_BOOK)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "redstone_rod"), REDSTONE_ROD)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "injectable_end_rod"), INJECTABLE_END_ROD)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "cactus_rod"), CACTUS_ROD)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "eatable_rod"), EATABLE_ROD)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "long_rod"), LONG_ROD)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID,"longer_rod"), LONGER_ROD)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "lightning_end_rod"), LIGHTNING_END_ROD)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "networking_rod"), NETWORKING_ROD)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "basic_electric_rod"), BASIC_ELECTRIC_ROD)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "bremelanotide"), BREMELANOTIDE)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "growth_agent"), GROWTH_AGENT)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "reverse_growth_agent"), REVERSE_GROWTH_AGENT)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "rod_agent"), ROD_AGENT)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "advanced_electric_rod"), ADVANCED_ELECTRIC_ROD)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "industrial_electric_rod"), INDUSTRIAL_ROD)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "firecracker_rod"), FirecrackerRodItem)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "tribocharging_rod"), TRIBOCHARGING_ROD)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "insertion_pedestal"), INSERTION_PEDESTAL)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "retriever"), RETRIEVER)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "shenbao"), SHENBAO)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, FireworksRodItem.ID), FIREWORKS_ROD)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "xp_gun"), XP_GUN)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "end_rod_gun"), END_ROD_GUN)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "empathy_doll"), EMPATHY_DOLL)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "remote_control"), REMOTE_CONTROL)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "iced_tea"), ICED_TEA)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "free_mating"), FREE_MATING)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "sanitary_towel"), SANITARY_TOWEL)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "sterilization_pills"), STERILIZATION_PILLS)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "byt"), BYT)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "mole"), MOLE)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "hpv_vaccine"), HPV_VACCINE)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "cotton_swab"), COTTON_SWAB)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "scalpel"), SCALPEL)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "uterus"), UTERUS)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "brith_controlling_pill"), BRITH_CONTROLLING_PILL)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "abortion_pill"), ABORtiON_PILL)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "estrogen"), ESTROGEN)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "testosterone"), TESTOSTERONE)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "anti_androgen"), ANTI_ANDROGEN)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "aromatase"),AROMATASE )
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "penicillin"), PENICILLIN)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "ball_mouth"), BALL_MOUTH)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "electric_shock_device"), ELECTRIC_SHOCK_DEVICE)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "electric_shock_controller"), ELECTRIC_SHOCK_CONTROLLER)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "whip"), WHIP)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "contract_whip"), CONTRACT_WHIP)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "binding_rope"), BINDING_ROPE)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "eye_patch"), EYE_PATCH)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "earplug"), EARPLUG)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "handcuffes"), HANDCUFFES)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "shackles"), SHACKLES)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "handcuffes_ring"), HANDCUFFES_RING)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "handcuffes_chain"), HANDCUFFES_CHAIN)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "no_mating_plz"), NO_MATING_PLZ)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "excrement"), EXCREMENT)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID,"female_potion"),FEMALE_POTION)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID,"male_potion"),MALE_POTION)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "sperm_retrieval_device"), SPERM_RETRIEVAL_DEVICE)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "frozen_sperm_retrieval_device"), FROZEN_SPERM_RETRIEVAL_DEVICE)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "cloner_device"), CLONER_DEVICE)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "pantsu"), PANTSU)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "pantsu_getter"), PANTSU_GETTER)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "diaper"), DIAPER)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "aids_vaccine"), AIDS_VACCINE)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "tamsulosin_capsule"), TAMSULOSIN_CAPSULE)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "chemotherapy_drug"), CHEMOTHERAPY_DRUG)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "parthenogenesis_catalyst"), PARTHENOGENESIS_CATALYST)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "yuri_mating_mating_mating"), YURI_MATING_MATING_MATING)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "pagoda_candy"), PAGODA_CANDY)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "albendazole"), ALBENDAZOLE)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "ascaris_egg_capsule"), ASCARIS_EGG_CAPSULE)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "ascaris_molt"), ASCARIS_MOLT)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "ascaris_bell"), ASCARIS_BELL)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "abdomen_scanner"), ABDOMEN_SCANNER)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "maggot_egg"), MAGGOT_EGG)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "maggot_nutrient_gel"), MAGGOT_NUTRIENT_GEL)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "maggot_silk"), MAGGOT_SILK)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "maggot_beauty_bow"), MAGGOT_BEAUTY_BOW)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "live_maggot_bowl"), LIVE_MAGGOT_BOWL)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "maggot_swarm_jar"), MAGGOT_SWARM_JAR)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "maggot_simmer_soup"), MAGGOT_SIMMER_SOUP)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "maggot_skillet_roast"), MAGGOT_SKILLET_ROAST)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "maggot_live_sashimi"), MAGGOT_LIVE_SASHIMI)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "maggot_onsen_pudding"), MAGGOT_ONSEN_PUDDING)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "blue_white_slipper"), BLUE_WHITE_SLIPPER)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "insecticide_spray"), INSECTICIDE_SPRAY)
            Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(MODID, "amber_chitin_plate"), AMBER_CHITIN_PLATE)
            // 注册物品组
            JR_ITEM_GROUP_KEY = ResourceKey.create(net.minecraft.core.registries.Registries.CREATIVE_MODE_TAB, Identifier.fromNamespaceAndPath(MODID, "item_group"))
            JR_ITEM_GROUP = FabricCreativeModeTab.builder()
                .icon { ItemStack(SLIME_ROD) }
                .title(Component.translatable("itemGroup.justarod"))
                .build()
            Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, JR_ITEM_GROUP_KEY!!, JR_ITEM_GROUP!!)

            CreativeModeTabEvents.modifyOutputEvent(JR_ITEM_GROUP_KEY!!).register { entries ->
                entries.accept(SLIME_ROD)
                entries.accept(SLIME_BELL)
                entries.accept(DECOMPOSE_CATALYST)
                entries.accept(BODY_INFILTRATOR)
                entries.accept(DRIED_FISH)
                entries.accept(GIANT_ROD)
                entries.accept(LUBRICATING_BOOK)
                entries.accept(REDSTONE_ROD)
                entries.accept(INJECTABLE_END_ROD)
                entries.accept(CACTUS_ROD)
                entries.accept(EATABLE_ROD)
                entries.accept(LONG_ROD)
                entries.accept(LONGER_ROD)
                entries.accept(LIGHTNING_END_ROD)
                entries.accept(NETWORKING_ROD)
                entries.accept(GOLDEN_LEAVES)
                entries.accept(BASIC_ELECTRIC_ROD)
                entries.accept(ADVANCED_ELECTRIC_ROD)
                entries.accept(INDUSTRIAL_ROD)
                entries.accept(FirecrackerRodItem)
                entries.accept(BREMELANOTIDE)
                entries.accept(GROWTH_AGENT)
                entries.accept(REVERSE_GROWTH_AGENT)
                entries.accept(ROD_AGENT)
                entries.accept(INSERTION_PEDESTAL)
                entries.accept(RETRIEVER)
                entries.accept(SHENBAO)
                entries.accept(FIREWORKS_ROD)
                entries.accept(TRIBOCHARGING_ROD)
                entries.accept(XP_GUN)
                entries.accept(END_ROD_GUN)
                entries.accept(EMPATHY_DOLL)
                // 末地烛陷阱（方块物品）
                entries.accept(org.cneko.justarod.block.JRBlocks.END_ROD_TRAP.asItem())
                entries.accept(REMOTE_CONTROL)
                entries.accept(ICED_TEA)
                entries.accept(FREE_MATING)
                entries.accept(SANITARY_TOWEL)
                entries.accept(STERILIZATION_PILLS)
                entries.accept(BYT)
                entries.accept(MOLE)
                entries.accept(HPV_VACCINE)
                entries.accept(COTTON_SWAB)
                entries.accept(SCALPEL)
                entries.accept(UTERUS)
                entries.accept(BRITH_CONTROLLING_PILL)
                entries.accept(ABORtiON_PILL)
                entries.accept(ESTROGEN)
                entries.accept(TESTOSTERONE)
                entries.accept(ANTI_ANDROGEN)
                entries.accept(AROMATASE)
                entries.accept(PENICILLIN)
                entries.accept(BALL_MOUTH)
                entries.accept(ELECTRIC_SHOCK_DEVICE)
                entries.accept(ELECTRIC_SHOCK_CONTROLLER)
                entries.accept(WHIP)
                entries.accept(CONTRACT_WHIP)
                entries.accept(BINDING_ROPE)
                entries.accept(EYE_PATCH)
                entries.accept(EARPLUG)
                entries.accept(HANDCUFFES)
                entries.accept(SHACKLES)
                entries.accept(HANDCUFFES_RING)
                entries.accept(HANDCUFFES_CHAIN)
                entries.accept(NO_MATING_PLZ)
                entries.accept(EXCREMENT)
                entries.accept(FEMALE_POTION)
                entries.accept(MALE_POTION)
                entries.accept(SPERM_RETRIEVAL_DEVICE)
                entries.accept(FROZEN_SPERM_RETRIEVAL_DEVICE)
                entries.accept(CLONER_DEVICE)
                entries.accept(PANTSU)
                entries.accept(PANTSU_GETTER)
                entries.accept(DIAPER)
                entries.accept(AIDS_VACCINE)
                entries.accept(TAMSULOSIN_CAPSULE)
                entries.accept(CHEMOTHERAPY_DRUG)
                entries.accept(PARTHENOGENESIS_CATALYST)
                entries.accept(YURI_MATING_MATING_MATING)
                entries.accept(PAGODA_CANDY)
                entries.accept(ALBENDAZOLE)
                entries.accept(ASCARIS_EGG_CAPSULE)
                entries.accept(ASCARIS_MOLT)
                entries.accept(ASCARIS_BELL)
                entries.accept(ABDOMEN_SCANNER)
                // 粉白蛔虫娘体内自定义生物组织方块
                entries.accept(org.cneko.justarod.block.JRBlocks.ASCARIS_CUTICLE.asItem())
                entries.accept(org.cneko.justarod.block.JRBlocks.ASCARIS_MUSCLE.asItem())
                entries.accept(org.cneko.justarod.block.JRBlocks.ASCARIS_MUCOSA.asItem())
                entries.accept(org.cneko.justarod.block.JRBlocks.ASCARIS_MUCOSA_STAIRS.asItem())
                entries.accept(org.cneko.justarod.block.JRBlocks.ASCARIS_NERVE_CORD.asItem())
                entries.accept(org.cneko.justarod.block.JRBlocks.ASCARIS_EXCRETORY_MEMBRANE.asItem())
                entries.accept(org.cneko.justarod.block.JRBlocks.ASCARIS_INTESTINAL_MEMBRANE.asItem())
                entries.accept(org.cneko.justarod.block.JRBlocks.ASCARIS_PSEUDOCOELOM_MEMBRANE.asItem())
                entries.accept(org.cneko.justarod.block.JRBlocks.ASCARIS_UTERINE_WALL.asItem())
                entries.accept(org.cneko.justarod.block.JRBlocks.ASCARIS_EGG_SAC.asItem())
                entries.accept(org.cneko.justarod.block.JRBlocks.ASCARIS_OVARY_TISSUE.asItem())
                entries.accept(org.cneko.justarod.block.JRBlocks.ASCARIS_CHYME_BLOCK.asItem())
                entries.accept(org.cneko.justarod.block.JRBlocks.ASCARIS_MICROVILLI.asItem())
                entries.accept(org.cneko.justarod.block.JRBlocks.ASCARIS_WARM_CUSHION.asItem())
                // 粉白/野生蛆娘双形态系统
                entries.accept(MAGGOT_EGG)
                entries.accept(MAGGOT_NUTRIENT_GEL)
                entries.accept(MAGGOT_SILK)
                entries.accept(MAGGOT_BEAUTY_BOW)
                entries.accept(org.cneko.justarod.block.JRBlocks.MAGGOT_INCUBATOR.asItem())
                entries.accept(org.cneko.justarod.block.JRBlocks.MAGGOT_COOKING_POT.asItem())
                entries.accept(org.cneko.justarod.block.JRBlocks.MAGGOT_FEAST_PLATTER.asItem())
                entries.accept(org.cneko.justarod.block.JRBlocks.MAGGOT_THERMO_REACTOR.asItem())
                entries.accept(org.cneko.justarod.block.JRBlocks.MAGGOT_REACTOR_PORT.asItem())
                entries.accept(org.cneko.justarod.block.JRBlocks.MAGGOT_CRYO_COOLER.asItem())
                entries.accept(org.cneko.justarod.block.JRBlocks.MAGGOT_ENERGY_CELL.asItem())
                entries.accept(MAGGOT_SWARM_JAR)
                entries.accept(LIVE_MAGGOT_BOWL)
                entries.accept(MAGGOT_SIMMER_SOUP)
                entries.accept(MAGGOT_SKILLET_ROAST)
                entries.accept(MAGGOT_LIVE_SASHIMI)
                entries.accept(MAGGOT_ONSEN_PUDDING)
                // 蟑螂娘整活三件套与掉落
                entries.accept(BLUE_WHITE_SLIPPER)
                entries.accept(INSECTICIDE_SPRAY)
                entries.accept(org.cneko.justarod.block.JRBlocks.ROACH_GLUE_TRAP.asItem())
                entries.accept(AMBER_CHITIN_PLATE)
            }
        }
    }
}

fun MobEffect?.entry(): Holder<MobEffect>? {
    return this?.let { BuiltInRegistries.MOB_EFFECT.wrapAsHolder(it) }
}
