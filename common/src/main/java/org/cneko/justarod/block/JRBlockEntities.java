package org.cneko.justarod.block;

import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.entity.BlockEntityType;
import org.cneko.justarod.maggot.MaggotCookingPotBlockEntity;
import org.cneko.justarod.maggot.MaggotEnergyCellBlockEntity;
import org.cneko.justarod.maggot.MaggotIncubatorBlockEntity;
import org.cneko.justarod.maggot.MaggotReactorPortBlockEntity;
import org.cneko.justarod.maggot.MaggotThermoReactorBlockEntity;

import static org.cneko.justarod.Justarod.MODID;

/**
 * 方块实体类型注册。
 * 必须在 {@link JRBlocks} 之后调用（方块实体要引用已经注册好的方块）。
 */
public class JRBlockEntities {
    public static BlockEntityType<EndRodTrapBlockEntity> END_ROD_TRAP;
    public static BlockEntityType<MaggotIncubatorBlockEntity> MAGGOT_INCUBATOR;
    public static BlockEntityType<MaggotCookingPotBlockEntity> MAGGOT_COOKING_POT;
    public static BlockEntityType<MaggotThermoReactorBlockEntity> MAGGOT_THERMO_REACTOR;
    public static BlockEntityType<MaggotEnergyCellBlockEntity> MAGGOT_ENERGY_CELL;
    public static BlockEntityType<MaggotReactorPortBlockEntity> MAGGOT_REACTOR_PORT;

    public static void init() {
        END_ROD_TRAP = FabricBlockEntityTypeBuilder.create(
                (pos, state) -> new EndRodTrapBlockEntity(END_ROD_TRAP, pos, state),
                JRBlocks.END_ROD_TRAP
        ).build();
        Registry.register(
                BuiltInRegistries.BLOCK_ENTITY_TYPE,
                Identifier.fromNamespaceAndPath(MODID, "end_rod_trap"),
                END_ROD_TRAP
        );

        MAGGOT_INCUBATOR = FabricBlockEntityTypeBuilder.create(
                (pos, state) -> new MaggotIncubatorBlockEntity(MAGGOT_INCUBATOR, pos, state),
                JRBlocks.MAGGOT_INCUBATOR
        ).build();
        Registry.register(
                BuiltInRegistries.BLOCK_ENTITY_TYPE,
                Identifier.fromNamespaceAndPath(MODID, "maggot_incubator"),
                MAGGOT_INCUBATOR
        );

        MAGGOT_COOKING_POT = FabricBlockEntityTypeBuilder.create(
                (pos, state) -> new MaggotCookingPotBlockEntity(MAGGOT_COOKING_POT, pos, state),
                JRBlocks.MAGGOT_COOKING_POT
        ).build();
        Registry.register(
                BuiltInRegistries.BLOCK_ENTITY_TYPE,
                Identifier.fromNamespaceAndPath(MODID, "maggot_cooking_pot"),
                MAGGOT_COOKING_POT
        );

        MAGGOT_THERMO_REACTOR = FabricBlockEntityTypeBuilder.create(
                (pos, state) -> new MaggotThermoReactorBlockEntity(MAGGOT_THERMO_REACTOR, pos, state),
                JRBlocks.MAGGOT_THERMO_REACTOR
        ).build();
        Registry.register(
                BuiltInRegistries.BLOCK_ENTITY_TYPE,
                Identifier.fromNamespaceAndPath(MODID, "maggot_thermo_reactor"),
                MAGGOT_THERMO_REACTOR
        );

        MAGGOT_ENERGY_CELL = FabricBlockEntityTypeBuilder.create(
                (pos, state) -> new MaggotEnergyCellBlockEntity(MAGGOT_ENERGY_CELL, pos, state),
                JRBlocks.MAGGOT_ENERGY_CELL
        ).build();
        Registry.register(
                BuiltInRegistries.BLOCK_ENTITY_TYPE,
                Identifier.fromNamespaceAndPath(MODID, "maggot_energy_cell"),
                MAGGOT_ENERGY_CELL
        );

        MAGGOT_REACTOR_PORT = FabricBlockEntityTypeBuilder.create(
                (pos, state) -> new MaggotReactorPortBlockEntity(MAGGOT_REACTOR_PORT, pos, state),
                JRBlocks.MAGGOT_REACTOR_PORT
        ).build();
        Registry.register(
                BuiltInRegistries.BLOCK_ENTITY_TYPE,
                Identifier.fromNamespaceAndPath(MODID, "maggot_reactor_port"),
                MAGGOT_REACTOR_PORT
        );
    }
}
