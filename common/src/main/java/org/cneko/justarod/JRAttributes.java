package org.cneko.justarod;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;

import static org.cneko.justarod.Justarod.MODID;

public class JRAttributes {
    public static final Identifier PLAYER_LUBRICATING_ID = Identifier.fromNamespaceAndPath(MODID, "player.lubricating");
    public static final Holder<Attribute> PLAYER_LUBRICATING = register(
            PLAYER_LUBRICATING_ID,
            new RangedAttribute(
                    "attribute.name.player.lubricating",
                    1.0, 0.0, 1000.0
            ).setSyncable(true)
    );

    public static final Identifier GENERIC_MAX_POWER_ID = Identifier.fromNamespaceAndPath(MODID, "generic.max_power");
    public static final Holder<Attribute> GENERIC_MAX_POWER = register(
            GENERIC_MAX_POWER_ID,
            new RangedAttribute(
                    "attribute.name.generic.max_power",
                    100.0, 0.0, 1000.0
            ).setSyncable(true)
    );

    public static final Identifier PLAYER_CUTE_SCALE_ID = Identifier.fromNamespaceAndPath(MODID, "player.cute_scale");
    public static final Holder<Attribute> PLAYER_CUTE_SCALE = register(
            PLAYER_CUTE_SCALE_ID,
            new RangedAttribute(
                    "attribute.name.player.cute_scale",
                    1.0, 0.25, 4.0
            ).setSyncable(true)
    );

    public static Holder<Attribute> register(Identifier id, Attribute attribute) {
        return Registry.registerForHolder(BuiltInRegistries.ATTRIBUTE, id, attribute);
    }

    public static void init() {
    }
}
