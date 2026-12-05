package org.cneko.justarod.block.body;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class DigestiveFluidBlock extends Block {
    private final DigestiveFluid fluid;

    public DigestiveFluidBlock(DigestiveFluid fluid, Properties properties) {
        super(properties.noCollision().liquid().strength(100.0f).noLootTable());
        this.fluid = fluid;
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return fluid.defaultFluidState();
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }
}
