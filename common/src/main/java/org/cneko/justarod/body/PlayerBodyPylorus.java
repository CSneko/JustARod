package org.cneko.justarod.body;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import org.cneko.justarod.block.JRBlocks;
import org.cneko.justarod.block.body.PylorusBlock;
import org.cneko.justarod.body.PlayerBodyAnatomy.Layout;

final class PlayerBodyPylorus {
    static final int PERIOD_TICKS = 100;
    private static final int OPEN_TICKS = 36;

    private PlayerBodyPylorus() { }

    static BlockPos center(long slot, Layout layout) {
        if (layout == Layout.EXPANDED) {
            return new BlockPos(BodyRegionData.centerX(slot) + PlayerBodyAnatomy.PYLORUS_X,
                    BodyWorld.FLOOR_Y + PlayerBodyAnatomy.PYLORIC_FLOOR + 2,
                    BodyRegionData.centerZ(slot) + PlayerBodyAnatomy.PYLORUS_Z);
        }
        return new BlockPos(BodyRegionData.centerX(slot) + PlayerBodyIntestines.STOMACH_OUTLET_X,
                BodyWorld.FLOOR_Y + 2, BodyRegionData.centerZ(slot) + PlayerBodyIntestines.LEGACY_PYLORUS_Z);
    }

    private static AABB opening(BlockPos center, Layout layout) {
        int dx = layout == Layout.EXPANDED ? 0 : 1;
        int dz = 1 - dx;
        return AABB.encapsulatingFullBlocks(center.offset(-dx, -1, -dz), center.offset(dx, 1, dz));
    }

    static boolean isOpening(long slot, Layout layout, BlockPos pos) {
        return opening(center(slot, layout), layout).contains(pos.getCenter());
    }

    static long ticksUntilOpen(long time, long slot) {
        long phase = Math.floorMod(time + Math.floorMod(slot, PERIOD_TICKS), PERIOD_TICKS);
        return phase < OPEN_TICKS ? 0 : PERIOD_TICKS - phase;
    }

    /** Also fits the membrane into a prior vertical layout, provided the opening is clear. */
    static void install(ServerLevel level, long slot, Layout layout) {
        var opening = openingBlocks(opening(center(slot, layout), layout));
        for (BlockPos pos : opening) {
            if (!level.getBlockState(pos).isAir()) return;
        }
        // Start clear so a returning visitor cannot be clipped by a newly fitted valve.
        var axis = layout == Layout.EXPANDED ? Direction.Axis.X : Direction.Axis.Z;
        var state = JRBlocks.BODY_PYLORUS.defaultBlockState().setValue(PylorusBlock.OPEN, true).setValue(PylorusBlock.AXIS, axis);
        for (BlockPos pos : opening) level.setBlock(pos, state, Block.UPDATE_CLIENTS);
    }

    static void synchronize(ServerLevel level, long slot, Layout layout, long time) {
        BlockPos center = center(slot, layout);
        if (!level.hasChunkAt(center)) return;
        boolean open = ticksUntilOpen(time, slot) == 0;
        AABB bounds = opening(center, layout);
        var opening = openingBlocks(bounds);
        boolean needsUpdate = false;
        for (BlockPos pos : opening) {
            var state = level.getBlockState(pos);
            if (state.is(JRBlocks.BODY_PYLORUS) && state.getValue(PylorusBlock.OPEN) != open) {
                needsUpdate = true;
                break;
            }
        }
        if (!needsUpdate) return;
        AABB passage = layout == Layout.EXPANDED ? bounds.deflate(0.375, 0, 0) : bounds.deflate(0, 0, 0.375);
        if (!open && !level.getEntitiesOfClass(LivingEntity.class, passage, entity -> !entity.isSpectator()).isEmpty()) return;
        for (BlockPos pos : opening) {
            var state = level.getBlockState(pos);
            if (state.is(JRBlocks.BODY_PYLORUS)) {
                level.setBlock(pos, state.setValue(PylorusBlock.OPEN, open), Block.UPDATE_CLIENTS);
            }
        }
        level.playSound(null, center, SoundEvents.SLIME_SQUISH_SMALL, SoundSource.AMBIENT, 0.65f, open ? 0.88f : 0.63f);
    }

    private static Iterable<BlockPos> openingBlocks(AABB bounds) {
        // betweenClosed includes its upper endpoint. Enumerate from the centers of the end blocks.
        return BlockPos.betweenClosed(bounds.deflate(0.5));
    }
}
