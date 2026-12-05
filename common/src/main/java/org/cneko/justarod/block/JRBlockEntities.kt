package org.cneko.justarod.block

import net.fabricmc.fabric.api.`object`.builder.v1.block.entity.FabricBlockEntityTypeBuilder
import net.minecraft.core.Registry
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.Identifier
import net.minecraft.world.level.block.entity.BlockEntityType
import org.cneko.justarod.Justarod.MODID

/**
 * 方块实体类型注册。
 * 必须在 [JRBlocks] 之后调用（方块实体要引用已经注册好的方块）。
 */
object JRBlockEntities {
    lateinit var END_ROD_TRAP: BlockEntityType<EndRodTrapBlockEntity>
        private set
    lateinit var MAGGOT_INCUBATOR: BlockEntityType<org.cneko.justarod.maggot.MaggotIncubatorBlockEntity>
        private set
    lateinit var MAGGOT_COOKING_POT: BlockEntityType<org.cneko.justarod.maggot.MaggotCookingPotBlockEntity>
        private set
    lateinit var MAGGOT_THERMO_REACTOR: BlockEntityType<org.cneko.justarod.maggot.MaggotThermoReactorBlockEntity>
        private set
    lateinit var MAGGOT_ENERGY_CELL: BlockEntityType<org.cneko.justarod.maggot.MaggotEnergyCellBlockEntity>
        private set
    lateinit var MAGGOT_REACTOR_PORT: BlockEntityType<org.cneko.justarod.maggot.MaggotReactorPortBlockEntity>
        private set

    fun init() {
        END_ROD_TRAP = FabricBlockEntityTypeBuilder.create(
            { pos, state -> EndRodTrapBlockEntity(END_ROD_TRAP, pos, state) },
            JRBlocks.END_ROD_TRAP
        ).build()
        Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE,
            Identifier.fromNamespaceAndPath(MODID, "end_rod_trap"),
            END_ROD_TRAP
        )

        MAGGOT_INCUBATOR = FabricBlockEntityTypeBuilder.create(
            { pos, state -> org.cneko.justarod.maggot.MaggotIncubatorBlockEntity(MAGGOT_INCUBATOR, pos, state) },
            JRBlocks.MAGGOT_INCUBATOR
        ).build()
        Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE,
            Identifier.fromNamespaceAndPath(MODID, "maggot_incubator"),
            MAGGOT_INCUBATOR
        )

        MAGGOT_COOKING_POT = FabricBlockEntityTypeBuilder.create(
            { pos, state -> org.cneko.justarod.maggot.MaggotCookingPotBlockEntity(MAGGOT_COOKING_POT, pos, state) },
            JRBlocks.MAGGOT_COOKING_POT
        ).build()
        Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE,
            Identifier.fromNamespaceAndPath(MODID, "maggot_cooking_pot"),
            MAGGOT_COOKING_POT
        )

        MAGGOT_THERMO_REACTOR = FabricBlockEntityTypeBuilder.create(
            { pos, state -> org.cneko.justarod.maggot.MaggotThermoReactorBlockEntity(MAGGOT_THERMO_REACTOR, pos, state) },
            JRBlocks.MAGGOT_THERMO_REACTOR
        ).build()
        Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE,
            Identifier.fromNamespaceAndPath(MODID, "maggot_thermo_reactor"),
            MAGGOT_THERMO_REACTOR
        )

        MAGGOT_ENERGY_CELL = FabricBlockEntityTypeBuilder.create(
            { pos, state -> org.cneko.justarod.maggot.MaggotEnergyCellBlockEntity(MAGGOT_ENERGY_CELL, pos, state) },
            JRBlocks.MAGGOT_ENERGY_CELL
        ).build()
        Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE,
            Identifier.fromNamespaceAndPath(MODID, "maggot_energy_cell"),
            MAGGOT_ENERGY_CELL
        )

        MAGGOT_REACTOR_PORT = FabricBlockEntityTypeBuilder.create(
            { pos, state -> org.cneko.justarod.maggot.MaggotReactorPortBlockEntity(MAGGOT_REACTOR_PORT, pos, state) },
            JRBlocks.MAGGOT_REACTOR_PORT
        ).build()
        Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE,
            Identifier.fromNamespaceAndPath(MODID, "maggot_reactor_port"),
            MAGGOT_REACTOR_PORT
        )
    }
}
