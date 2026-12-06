package org.cneko.justarod.block.body;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.cneko.justarod.block.JRBlocks;

import java.util.function.Supplier;

/** Digestive secretions occupy fluid volume and have a surface, but stay in their anatomical pools. */
public final class DigestiveFluid extends Fluid {
    public static final DigestiveFluid SALIVA = register("saliva", 0.30f, Vec3.ZERO, () -> JRBlocks.BODY_SALIVA);
    public static final DigestiveFluid GASTRIC_JUICE = register("gastric_juice", 0.85f, Vec3.ZERO, () -> JRBlocks.BODY_GASTRIC_JUICE);
    public static final DigestiveFluid INTESTINAL_FLUID = register("intestinal_fluid", 0.55f, Vec3.ZERO, () -> JRBlocks.BODY_INTESTINAL_FLUID);
    public static final DigestiveFluid VAGINAL_FLUID = register("vaginal_fluid", 0.72f, new Vec3(0.0, 0.0, -0.32), () -> JRBlocks.BODY_VAGINAL_FLUID);
    public static final DigestiveFluid AMNIOTIC_FLUID = register("amniotic_fluid", 0.88f, Vec3.ZERO, () -> JRBlocks.BODY_AMNIOTIC_FLUID);
    public static final DigestiveFluid URINE = register("urine", 0.84f, new Vec3(0.0, 0.0, -0.45), () -> JRBlocks.BODY_URINE);

    private final float surfaceHeight;
    private final Vec3 flowVector;
    private final Supplier<Block> block;

    private DigestiveFluid(float surfaceHeight, Vec3 flowVector, Supplier<Block> block) {
        this.surfaceHeight = surfaceHeight;
        this.flowVector = flowVector;
        this.block = block;
    }

    private static DigestiveFluid register(String name, float height, Vec3 flowVector, Supplier<Block> block) {
        return Registry.register(BuiltInRegistries.FLUID, Identifier.fromNamespaceAndPath("justarod", name),
                new DigestiveFluid(height, flowVector, block));
    }

    @Override
    public Item getBucket() {
        return Items.AIR;
    }

    @Override
    protected boolean canBeReplacedWith(FluidState state, BlockGetter level, BlockPos pos, Fluid fluid, Direction direction) {
        return false;
    }

    @Override
    protected Vec3 getFlow(BlockGetter level, BlockPos pos, FluidState state) {
        return flowVector;
    }

    @Override
    public int getTickDelay(LevelReader level) {
        return 5;
    }

    @Override
    protected float getExplosionResistance() {
        return 100;
    }

    @Override
    public float getHeight(FluidState state, BlockGetter level, BlockPos pos) {
        return level.getFluidState(pos.above()).is(this) ? 1.0f : surfaceHeight;
    }

    @Override
    public float getOwnHeight(FluidState state) {
        return surfaceHeight;
    }

    @Override
    protected BlockState createLegacyBlock(FluidState state) {
        return block.get().defaultBlockState();
    }

    @Override
    public boolean isSource(FluidState state) {
        return true;
    }

    @Override
    public int getAmount(FluidState state) {
        return 8;
    }

    @Override
    public VoxelShape getShape(FluidState state, BlockGetter level, BlockPos pos) {
        return Shapes.box(0, 0, 0, 1, getHeight(state, level, pos), 1);
    }
}
