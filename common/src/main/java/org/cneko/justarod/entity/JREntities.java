package org.cneko.justarod.entity;

import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityType;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import org.cneko.toneko.common.mod.entities.NekoEntity;
import org.cneko.justarod.entity.slime.TamedSlimeEntity;

import static org.cneko.justarod.Justarod.MODID;

/*
可恶的连接器有Bug喵！不让咱用Fabric的属性喵！！害得我整夜整夜地修复。
超市你喵！超市你喵！超市你喵！超市你喵！超市你喵！超市你喵！超市你喵！超市你喵！超市你喵！超市你喵！超市你喵！
超市你喵！超市你喵！超市你喵！超市你喵！超市你喵！超市你喵！超市你喵！超市你喵！超市你喵！超市你喵！超市你喵！
超市你喵！超市你喵！超市你喵！超市你喵！超市你喵！超市你喵！超市你喵！超市你喵！超市你喵！
 */
public class JREntities {
    public static final Identifier DETACHED_PART_ID = Identifier.fromNamespaceAndPath(MODID, "detached_part");
    public static final EntityType<org.cneko.justarod.disassembly.DetachedPartEntity> DETACHED_PART = Registry.register(
            BuiltInRegistries.ENTITY_TYPE, DETACHED_PART_ID,
            EntityType.Builder.<org.cneko.justarod.disassembly.DetachedPartEntity>of(org.cneko.justarod.disassembly.DetachedPartEntity::new, MobCategory.MISC)
                    .sized(0.45f, 0.75f).eyeHeight(0.4f).clientTrackingRange(8).updateInterval(2)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, DETACHED_PART_ID)));
    public static final Identifier EMPATHY_DOLL_ID = Identifier.fromNamespaceAndPath(MODID, "empathy_doll");
    public static final EntityType<EmpathyDollEntity> EMPATHY_DOLL = Registry.register(
            BuiltInRegistries.ENTITY_TYPE, EMPATHY_DOLL_ID,
            EntityType.Builder.<EmpathyDollEntity>of(EmpathyDollEntity::new, MobCategory.MISC)
                    .sized(0.7f, 0.95f).clientTrackingRange(8).updateInterval(3)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, EMPATHY_DOLL_ID)));
    public static final Identifier END_ROD_PROJECTILE_ID = Identifier.fromNamespaceAndPath(MODID, "end_rod_projectile");
    public static final EntityType<EndRodProjectile> END_ROD_PROJECTILE = Registry.register(
            BuiltInRegistries.ENTITY_TYPE, END_ROD_PROJECTILE_ID,
            EntityType.Builder.<EndRodProjectile>of(EndRodProjectile::new, MobCategory.MISC)
                    .sized(0.15f, 0.15f).clientTrackingRange(8).updateInterval(1).noSave().noSummon()
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, END_ROD_PROJECTILE_ID)));
    public static final Identifier SEEEEEX_NEKO_ID = Identifier.fromNamespaceAndPath(MODID, "seeeeeex_neko");
    public static final ResourceKey<EntityType<?>> SEEEEEX_NEKO_KEY = ResourceKey.create(Registries.ENTITY_TYPE, SEEEEEX_NEKO_ID);
    public static final EntityType<SeeeeexNekoEntity> SEEEEEX_NEKO = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            SEEEEEX_NEKO_ID,
            EntityType.Builder.of(SeeeeexNekoEntity::new,MobCategory.CREATURE)//.createMob(SeeeeexNekoEntity::new, SpawnGroup.CREATURE,
                    //builder ->builder.defaultAttributes(SeeeeexNekoEntity::createNekoAttributes))
                    .sized(0.5f,1.7f).eyeHeight(1.6f)
                    .build(SEEEEEX_NEKO_KEY)
    );
    public static final Identifier LOLI_NEKO_ID = Identifier.fromNamespaceAndPath(MODID, "loli_neko");
    public static final ResourceKey<EntityType<?>> LOLI_NEKO_KEY = ResourceKey.create(Registries.ENTITY_TYPE, LOLI_NEKO_ID);
    public static final EntityType<LoliNekoEntity> LOLI_NEKO = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            LOLI_NEKO_ID,
           // FabricEntityType.Builder.createMob(LoliNekoEntity::new,SpawnGroup.CREATURE,
           //         builder -> builder.defaultAttributes(NekoEntity::createNekoAttributes))
            EntityType.Builder.of(LoliNekoEntity::new,MobCategory.CREATURE)
            .sized(0.5f,1.7f).eyeHeight(0.4f)
                    .build(LOLI_NEKO_KEY)
    );
    public static final Identifier ROD_ID = Identifier.fromNamespaceAndPath(MODID, "rod");
    public static final ResourceKey<EntityType<?>> ROD_KEY = ResourceKey.create(Registries.ENTITY_TYPE, ROD_ID);
    public static final EntityType<RodEntity> ROD = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            ROD_ID,
          //  FabricEntityType.Builder.createMob(RodEntity::new,SpawnGroup.CREATURE,
            //        builder -> builder.defaultAttributes(RodEntity.Companion::createRodAttribute))
            EntityType.Builder.of(RodEntity::new, MobCategory.CREATURE)
            .sized(0.5f,0.5f).eyeHeight(0.4f)
                    .build(ROD_KEY)
    );
    public static final Identifier ICED_TEA_PROJECTILE_ID = Identifier.fromNamespaceAndPath(MODID, "iced_tea");
    public static final ResourceKey<EntityType<?>> ICED_TEA_PROJECTILE_KEY = ResourceKey.create(Registries.ENTITY_TYPE, ICED_TEA_PROJECTILE_ID);
    public static final EntityType<IcedTeaProjectileEntity> ICED_TEA_PROJECTILE = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            ICED_TEA_PROJECTILE_ID,
            EntityType.Builder.<IcedTeaProjectileEntity>of(IcedTeaProjectileEntity::new, MobCategory.MISC)
                    .sized(1f, 1f)
                    .updateInterval(10)
                    .build(ICED_TEA_PROJECTILE_KEY)
    );
    public static final Identifier PET_OWNER_NEKO_ID = Identifier.fromNamespaceAndPath(MODID, "pet_owner_neko");
    public static final EntityType<PetOwnerNekoEntity> PET_OWNER_NEKO = Registry.register(
            BuiltInRegistries.ENTITY_TYPE, PET_OWNER_NEKO_ID,
            EntityType.Builder.of(PetOwnerNekoEntity::new, MobCategory.CREATURE)
                    .sized(0.5f, 1.7f).eyeHeight(1.6f)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, PET_OWNER_NEKO_ID)));

    // ===== 驯服史莱姆 =====
    public static final Identifier TAMED_SLIME_ID = Identifier.fromNamespaceAndPath(MODID, "tamed_slime");
    public static final ResourceKey<EntityType<?>> TAMED_SLIME_KEY = ResourceKey.create(Registries.ENTITY_TYPE, TAMED_SLIME_ID);
    public static final EntityType<TamedSlimeEntity> TAMED_SLIME = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            TAMED_SLIME_ID,
            EntityType.Builder.of(TamedSlimeEntity::new, MobCategory.CREATURE)
                    // 基准尺寸 0.5 格：渲染时按等级放大到 1/1.5/2/2.85/4/5.5 格
                    .sized(0.5f, 0.5f)
                    .eyeHeight(0.4f)
                    .build(TAMED_SLIME_KEY)
    );

    // ===== 粉白蛔虫娘 =====
    public static final Identifier ASCARIS_ID = Identifier.fromNamespaceAndPath(MODID, "ascaris");
    public static final ResourceKey<EntityType<?>> ASCARIS_KEY = ResourceKey.create(Registries.ENTITY_TYPE, ASCARIS_ID);
    public static final EntityType<org.cneko.justarod.ascaris.AscarisEntity> ASCARIS = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            ASCARIS_ID,
            EntityType.Builder.of(org.cneko.justarod.ascaris.AscarisEntity::new, MobCategory.CREATURE)
                    .sized(0.55f, 1.43f)
                    .eyeHeight(1.12f)
                    .build(ASCARIS_KEY)
    );

    // ===== 粉白体腔免疫小细胞（体内维度自由漂浮的共生免疫活体） =====
    public static final Identifier ASCARIS_COELOMOCYTE_ID = Identifier.fromNamespaceAndPath(MODID, "ascaris_coelomocyte");
    public static final ResourceKey<EntityType<?>> ASCARIS_COELOMOCYTE_KEY = ResourceKey.create(Registries.ENTITY_TYPE, ASCARIS_COELOMOCYTE_ID);
    public static final EntityType<org.cneko.justarod.body.AscarisCoelomocyteEntity> ASCARIS_COELOMOCYTE = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            ASCARIS_COELOMOCYTE_ID,
            EntityType.Builder.<org.cneko.justarod.body.AscarisCoelomocyteEntity>of(org.cneko.justarod.body.AscarisCoelomocyteEntity::new, MobCategory.AMBIENT)
                    .sized(0.58f, 0.58f)
                    .clientTrackingRange(6)
                    .updateInterval(2)
                    .build(ASCARIS_COELOMOCYTE_KEY)
    );

    // ===== 粉白/野生蛆娘（人工培育 × 野外流浪双形态） =====
    public static final Identifier MAGGOT_ID = Identifier.fromNamespaceAndPath(MODID, "maggot");
    public static final ResourceKey<EntityType<?>> MAGGOT_KEY = ResourceKey.create(Registries.ENTITY_TYPE, MAGGOT_ID);
    public static final EntityType<org.cneko.justarod.maggot.MaggotEntity> MAGGOT = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            MAGGOT_ID,
            EntityType.Builder.of(org.cneko.justarod.maggot.MaggotEntity::new, MobCategory.CREATURE)
                    .sized(0.56f, 1.09f)
                    .eyeHeight(0.84f)
                    .clientTrackingRange(8)
                    .updateInterval(2)
                    .build(MAGGOT_KEY)
    );

    // ===== 蟑螂娘双形态（曲奇 × 绯缎） =====
    public static final Identifier COCKROACH_ID = Identifier.fromNamespaceAndPath(MODID, "cockroach");
    public static final ResourceKey<EntityType<?>> COCKROACH_KEY = ResourceKey.create(Registries.ENTITY_TYPE, COCKROACH_ID);
    public static final EntityType<org.cneko.justarod.roach.CockroachEntity> COCKROACH = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            COCKROACH_ID,
            EntityType.Builder.of(org.cneko.justarod.roach.CockroachEntity::new, MobCategory.CREATURE)
                    .sized(0.54f, 1.30f)
                    .eyeHeight(1.06f)
                    .clientTrackingRange(8)
                    .updateInterval(2)
                    .build(COCKROACH_KEY)
    );

    // ===== 飞掷的蓝白人字拖投掷物 =====
    public static final Identifier THROWN_SLIPPER_ID = Identifier.fromNamespaceAndPath(MODID, "thrown_slipper");
    public static final ResourceKey<EntityType<?>> THROWN_SLIPPER_KEY = ResourceKey.create(Registries.ENTITY_TYPE, THROWN_SLIPPER_ID);
    public static final EntityType<org.cneko.justarod.roach.ThrownSlipperEntity> THROWN_SLIPPER = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            THROWN_SLIPPER_ID,
            EntityType.Builder.<org.cneko.justarod.roach.ThrownSlipperEntity>of(org.cneko.justarod.roach.ThrownSlipperEntity::new, MobCategory.MISC)
                    .sized(0.35f, 0.35f)
                    .clientTrackingRange(6)
                    .updateInterval(2)
                    .build(THROWN_SLIPPER_KEY)
    );

    public static void init(){
        FabricDefaultAttributeRegistry.register(PET_OWNER_NEKO, NekoEntity.createNekoAttributes());
        BiomeModifications.addSpawn(BiomeSelectors.includeByKey(net.minecraft.world.level.biome.Biomes.PLAINS),
                MobCategory.CREATURE, PET_OWNER_NEKO, 4, 1, 1);
        // 驯服史莱姆的属性（26.x 沿用 Fabric 默认属性注册表）
        FabricDefaultAttributeRegistry.register(TAMED_SLIME, TamedSlimeEntity.createSlimeAttributes());
        // 粉白蛔虫娘（主要经由感染排出与体内维度获得，不在主世界野外自然刷怪）
        FabricDefaultAttributeRegistry.register(ASCARIS, org.cneko.justarod.ascaris.AscarisEntity.createAscarisAttributes());
        // 蛆娘（野外沼泽/红树林沼泽/黑森林会自然刷新野生灰白蛆娘）
        FabricDefaultAttributeRegistry.register(MAGGOT, org.cneko.justarod.maggot.MaggotEntity.createMaggotAttributes());
        // 蟑螂娘（主要经由基地暗箱自然滋生）
        FabricDefaultAttributeRegistry.register(COCKROACH, org.cneko.justarod.roach.CockroachEntity.createCockroachAttributes());
        BiomeModifications.addSpawn(
                BiomeSelectors.includeByKey(
                        net.minecraft.world.level.biome.Biomes.SWAMP,
                        net.minecraft.world.level.biome.Biomes.MANGROVE_SWAMP,
                        net.minecraft.world.level.biome.Biomes.DARK_FOREST),
                MobCategory.CREATURE, MAGGOT, 6, 1, 2);
        BiomeModifications.addSpawn(BiomeSelectors.tag(BiomeTags.IS_HILL), MobCategory.CREATURE, SEEEEEX_NEKO, 20, 1, 1);
        BiomeModifications.addSpawn(BiomeSelectors.tag(BiomeTags.IS_BEACH), MobCategory.CREATURE, LOLI_NEKO, 10, 1, 1);
    }
}
