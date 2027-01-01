package org.cneko.justarod.item;

import com.mojang.serialization.Codec;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

import static org.cneko.justarod.Justarod.MODID;

public class JRComponents {
    public static final DataComponentType<Integer> USED_TIME_MARK = Registry.register(
            BuiltInRegistries.DATA_COMPONENT_TYPE,
            Identifier.fromNamespaceAndPath(MODID, "used_time_mark"),
            DataComponentType.<Integer>builder().persistent(Codec.INT).build()
    );
    public static final DataComponentType<String> OWNER = Registry.register(
            BuiltInRegistries.DATA_COMPONENT_TYPE,
            Identifier.fromNamespaceAndPath(MODID, "owner"),
            DataComponentType.<String>builder().persistent(Codec.STRING).build()
    );
    public static final DataComponentType<Integer> SPEED = Registry.register(
            BuiltInRegistries.DATA_COMPONENT_TYPE,
            Identifier.fromNamespaceAndPath(MODID, "speed"),
            DataComponentType.<Integer>builder().persistent(Codec.INT).build()
    );
    public static final DataComponentType<String> MODE = Registry.register(
            BuiltInRegistries.DATA_COMPONENT_TYPE,
            Identifier.fromNamespaceAndPath(MODID, "mode"),
            DataComponentType.<String>builder().persistent(Codec.STRING).build()
    );
    public static final DataComponentType<ItemStack> ROD_INSIDE = Registry.register(
            BuiltInRegistries.DATA_COMPONENT_TYPE,
            Identifier.fromNamespaceAndPath(MODID, "rod_inside"),
            DataComponentType.<ItemStack>builder().persistent(ItemStack.CODEC).build()
    );
    public static final DataComponentType<String> SECRETIONS_APPEARANCE = Registry.register(
            BuiltInRegistries.DATA_COMPONENT_TYPE,
            Identifier.fromNamespaceAndPath(MODID, "secretions_appearance"),
            DataComponentType.<String>builder().persistent(Codec.STRING).build()
    );

    // ===== 注入式末地烛：储存的流体（同一时间只允许一种）=====
    public static final DataComponentType<String> INJECTABLE_FLUID = Registry.register(
            BuiltInRegistries.DATA_COMPONENT_TYPE,
            Identifier.fromNamespaceAndPath(MODID, "injectable_fluid"),
            DataComponentType.<String>builder().persistent(Codec.STRING).build()
    );
    public static final DataComponentType<Integer> INJECTABLE_FLUID_AMOUNT = Registry.register(
            BuiltInRegistries.DATA_COMPONENT_TYPE,
            Identifier.fromNamespaceAndPath(MODID, "injectable_fluid_amount"),
            DataComponentType.<Integer>builder().persistent(Codec.INT).build()
    );

    public static final DataComponentType<EntityType<?>> ENTITY_TYPE = Registry.register(
            BuiltInRegistries.DATA_COMPONENT_TYPE,
            Identifier.fromNamespaceAndPath(MODID, "entity_type"),
            DataComponentType.<EntityType<?>>builder()
                    .persistent(BuiltInRegistries.ENTITY_TYPE.byNameCodec())
                    .build()
    );
    public static final DataComponentType<Integer> COLLECTED_TIME = Registry.register(
            BuiltInRegistries.DATA_COMPONENT_TYPE,
            Identifier.fromNamespaceAndPath(MODID, "collected_time"),
            DataComponentType.<Integer>builder().persistent(Codec.INT).build()
    );
    public static final DataComponentType<PantsuState> PANTSU_STATE = Registry.register(
            BuiltInRegistries.DATA_COMPONENT_TYPE,
            Identifier.fromNamespaceAndPath(MODID, "pantsu_state"),
            DataComponentType.<PantsuState>builder().persistent(PantsuState.CODEC).build()
    );

    // 实体NBT (用于复制生成幼崽的属性)
    public static final DataComponentType<CustomData> CLONER_ENTITY_NBT =
            register("cloner_entity_nbt", DataComponentType.<CustomData>builder().persistent(CustomData.CODEC).build());

    // 是否完成细胞核转移
    public static final DataComponentType<Boolean> CLONER_TRANSFERRED =
            register("cloner_transferred", DataComponentType.<Boolean>builder().persistent(Codec.BOOL).build());

    public static final DataComponentType<String> CLONER_STATE =
            register("cloner_state", DataComponentType.<String>builder().persistent(Codec.STRING).build());

    public static final DataComponentType<Identifier> BOUND_ITEM_ID =
            register("bound_item_id", DataComponentType.<Identifier>builder().persistent(Identifier.CODEC).build());

    private static <T> DataComponentType<T> register(String id, DataComponentType<T> type) {
        return Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, Identifier.fromNamespaceAndPath(MODID, id), type);
    }

    public enum PantsuState implements StringRepresentable {
        CLEAN("clean", "tooltip.justarod.pantsu.clean"),
        WET("wet", "tooltip.justarod.pantsu.wet"),          // 尿湿
        SOILED("soiled", "tooltip.justarod.pantsu.soiled"), // 弄脏(大号)
        BLOODY("bloody", "tooltip.justarod.pantsu.bloody"); // 血染(经期/其他)

        public static final Codec<PantsuState> CODEC = StringRepresentable.fromEnum(PantsuState::values);

        private final String id;
        private final String translationKey;

        PantsuState(String id, String translationKey) {
            this.id = id;
            this.translationKey = translationKey;
        }

        public String getTranslationKey() {
            return translationKey;
        }

        @Override
        public String getSerializedName() {
            return id;
        }
    }
}
