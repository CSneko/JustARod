package org.cneko.justarod.body;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import org.cneko.justarod.block.JRBlocks;

/** The mouth is above the stomach, reached through a descending esophagus. */
final class PlayerBodyAnatomy {
    enum Layout {
        FLAT, VERTICAL, EXPANDED;

        boolean vertical() {
            return this != FLAT;
        }
    }

    static final int MOUTH_ENTRY_X = -64;
    static final int PHARYNX_START_X = -56;
    static final int MOUTH_FLOOR_Y = BodyWorld.FLOOR_Y + 14;
    static final int STOMACH_START_X = -47;
    static final int STOMACH_ENTRY_X = -45;
    static final int STOMACH_ENTRY_Y = BodyWorld.FLOOR_Y + 3;
    static final int PYLORUS_X = -20;
    static final int PYLORUS_Z = 0;
    static final int PYLORIC_FLOOR = 2;
    static final int POOL_X = -39;
    static final int POOL_Z = 3;
    static final int ACID_SURFACE_Y = BodyWorld.FLOOR_Y - 1;

    // The cardia opens beside the raised fundus. The low body rises again into the antrum and outlet.
    private record StomachProfile(int x, int centerZ, int radius, int rim, int roof) { }

    private static final StomachProfile[] STOMACH = {
            new StomachProfile(STOMACH_START_X, 0, 3, 4, 10),
            new StomachProfile(-43, 3, 8, 0, 18),
            new StomachProfile(-38, POOL_Z, 12, 0, 20),
            new StomachProfile(-32, 2, 10, 0, 15),
            new StomachProfile(-26, 1, 7, 0, 10),
            new StomachProfile(PYLORUS_X - 1, PYLORUS_Z, 3, PYLORIC_FLOOR, 7),
            new StomachProfile(PYLORUS_X, PYLORUS_Z, 3, PYLORIC_FLOOR, 7)
    };

    private PlayerBodyAnatomy() { }

    static void build(ServerLevel level, long slot) {
        int cx = BodyRegionData.centerX(slot);
        int cz = BodyRegionData.centerZ(slot);
        for (int x = -68; x < STOMACH_START_X; x++) {
            boolean mouth = x < PHARYNX_START_X;
            int floor = upperFloorY(x);
            int radius = mouth ? Math.min(5, 2 + Math.min(x + 68, PHARYNX_START_X - x)) : 3;
            int roof = floor + (mouth ? radius + 2 : 5);
            Block tissue = mouth ? JRBlocks.BODY_ORAL_MUCOSA : JRBlocks.BODY_PHARYNGEAL_MUSCLE;
            for (int z = -5; z <= 5; z++) {
                for (int y = floor - 3; y <= roof + 2; y++) {
                    Block block = tissue;
                    if (x == -68 || y < floor || y > roof || Math.abs(z) > radius) {
                        set(level, cx + x, y, cz + z, block);
                    } else if (y == floor || y == roof || Math.abs(z) == radius) {
                        if (z == 0 && x % 4 == 0 && (y == floor || y == roof)) {
                            block = JRBlocks.BODY_LUMINOUS_TISSUE;
                        } else if (mouth && Math.abs(z) == radius && y == floor + 2 && x % 2 == 0) {
                            block = JRBlocks.BODY_ENAMEL;
                        }
                        set(level, cx + x, y, cz + z, block);
                    } else if (mouth && z == 2 && y == floor + 1 && x >= -65 && x <= -60) {
                        set(level, cx + x, y, cz + z, JRBlocks.BODY_SALIVA);
                    }
                }
            }
        }
        buildStomach(level, cx, cz);
    }

    static int upperFloorY(int x) {
        if (x < PHARYNX_START_X) return MOUTH_FLOOR_Y;
        int descent = x - PHARYNX_START_X + 1;
        return MOUTH_FLOOR_Y - Math.min(9, descent + (descent >= 5 ? 1 : 0));
    }

    private static void buildStomach(ServerLevel level, int cx, int cz) {
        for (int x = STOMACH_START_X; x <= PYLORUS_X; x++) {
            var profile = stomachProfile(x);
            for (int z = -10; z <= 15; z++) {
                int dz = z - profile.centerZ();
                int distance = Math.abs(dz);
                boolean basin = x >= -42 && x <= -28 && distance <= profile.radius() - 4;
                int floor = basin ? -(distance <= 3 ? 6 : 4) : profile.rim();
                int roof = profile.roof() - distance / 2;
                for (int y = -6; y <= 20; y++) {
                    boolean pylorus = x == PYLORUS_X && Math.abs(z - PYLORUS_Z) <= 1
                            && y > PYLORIC_FLOOR && y <= PYLORIC_FLOOR + 3;
                    if (pylorus) continue;
                    if (x == PYLORUS_X || y <= floor || y >= roof || distance >= profile.radius()) {
                        boolean light = y == floor && !basin && x % 3 == 0
                                && (dz == 2 - profile.radius() || (z == 0 && x > -28))
                                || y == roof && dz == 0 && x % 5 == 0;
                        set(level, cx + x, BodyWorld.FLOOR_Y + y, cz + z,
                                light ? JRBlocks.BODY_LUMINOUS_TISSUE : JRBlocks.BODY_GASTRIC_FOLDS);
                    } else if (basin && BodyWorld.FLOOR_Y + y <= ACID_SURFACE_Y) {
                        set(level, cx + x, BodyWorld.FLOOR_Y + y, cz + z, JRBlocks.BODY_GASTRIC_JUICE);
                    }
                }
            }
        }
    }

    static int stomachRimY(int x) {
        return BodyWorld.FLOOR_Y + stomachProfile(x).rim();
    }

    private static StomachProfile stomachProfile(int x) {
        for (int i = 1; i < STOMACH.length; i++) {
            var right = STOMACH[i];
            if (x > right.x()) continue;
            var left = STOMACH[i - 1];
            double progress = (double) (x - left.x()) / (right.x() - left.x());
            return new StomachProfile(x, (int) Math.round(Mth.lerp(progress, left.centerZ(), right.centerZ())),
                    (int) Math.round(Mth.lerp(progress, left.radius(), right.radius())),
                    (int) Math.round(Mth.lerp(progress, left.rim(), right.rim())),
                    (int) Math.round(Mth.lerp(progress, left.roof(), right.roof())));
        }
        return STOMACH[STOMACH.length - 1];
    }

    private static void set(ServerLevel level, int x, int y, int z, Block block) {
        level.setBlock(new BlockPos(x, y, z), block.defaultBlockState(), Block.UPDATE_CLIENTS);
    }
}
