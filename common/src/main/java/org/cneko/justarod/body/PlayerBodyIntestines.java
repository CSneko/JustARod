package org.cneko.justarod.body;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.cneko.justarod.block.JRBlocks;
import org.cneko.justarod.body.PlayerBodyAnatomy.Layout;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** A folded lumen on the north side of the upper tract, with an open path above the secretions. */
final class PlayerBodyIntestines {
    static final int STOMACH_OUTLET_X = -38;
    static final int LEGACY_PYLORUS_Z = -10;
    static final int RECTUM_X = 25;

    enum Region {
        DUODENUM(3, 4),
        JEJUNUM(3, 5),
        ILEUM(3, 4),
        COLON(5, 6),
        RECTUM(4, 5),
        APPENDIX(2, 3);

        final int radius;
        final int roof;

        Region(int radius, int roof) {
            this.radius = radius;
            this.roof = roof;
        }

        boolean smallBowel() {
            return this == DUODENUM || this == JEJUNUM || this == ILEUM;
        }
    }

    record Segment(int x0, int z0, int x1, int z1, Region region, int ticks, int floor0, int floor1) {
        Segment(int x0, int z0, int x1, int z1, Region region, int ticks) {
            this(x0, z0, x1, z1, region, ticks, 0, 0);
        }

        double progress(double x, double z) {
            int dx = x1 - x0;
            int dz = z1 - z0;
            return Mth.clamp(((x - x0) * dx + (z - z0) * dz) / (dx * dx + dz * dz), 0, 1);
        }

        double xAt(double progress) {
            return Mth.lerp(progress, x0, x1);
        }

        double zAt(double progress) {
            return Mth.lerp(progress, z0, z1);
        }

        double distanceSquared(double x, double z) {
            double progress = progress(x, z);
            return Mth.square(x - xAt(progress)) + Mth.square(z - zAt(progress));
        }

        int floorAt(double progress) {
            return (int) Math.round(Mth.lerp(progress, floor0, floor1));
        }
    }

    private static final List<Segment> LEGACY_TRACT = List.of(
            new Segment(STOMACH_OUTLET_X, 0, STOMACH_OUTLET_X, -22, Region.DUODENUM, 84),
            new Segment(STOMACH_OUTLET_X, -22, -61, -22, Region.ILEUM, 104),
            new Segment(-61, -22, -61, -46, Region.ILEUM, 108),
            new Segment(-61, -46, -15, -46, Region.ILEUM, 160),
            new Segment(-15, -46, -15, -33, Region.COLON, 92),
            new Segment(-15, -33, 20, -33, Region.COLON, 148),
            new Segment(20, -33, RECTUM_X, -28, Region.COLON, 64),
            new Segment(RECTUM_X, -28, RECTUM_X, -25, Region.RECTUM, 45)
    );
    private static final Segment LEGACY_CECUM = new Segment(-15, -46, -15, -50, Region.COLON, 0);
    private static final Segment LEGACY_APPENDIX = new Segment(-15, -51, -9, -53, Region.APPENDIX, 0);

    private static final List<Segment> EXPANDED_TRACT = List.of(
            new Segment(PlayerBodyAnatomy.PYLORUS_X, PlayerBodyAnatomy.PYLORUS_Z, -10, 0,
                    Region.DUODENUM, 32, PlayerBodyAnatomy.PYLORIC_FLOOR, 0),
            new Segment(-10, 0, -10, -15, Region.DUODENUM, 48),
            new Segment(-10, -15, -26, -15, Region.DUODENUM, 48),
            new Segment(-26, -15, -26, -25, Region.DUODENUM, 32),
            new Segment(-26, -25, -65, -25, Region.JEJUNUM, 110, 0, -2),
            new Segment(-65, -25, -65, -41, Region.JEJUNUM, 48, -2, -2),
            new Segment(-65, -41, -14, -41, Region.JEJUNUM, 144, -2, 0),
            new Segment(-14, -41, -14, -56, Region.JEJUNUM, 48),
            new Segment(-14, -56, -63, -56, Region.JEJUNUM, 144, 0, -2),
            new Segment(-63, -56, -63, -71, Region.ILEUM, 48, -2, -2),
            new Segment(-63, -71, -15, -71, Region.ILEUM, 144, -2, 1),
            new Segment(-15, -71, -15, -86, Region.ILEUM, 48, 1, 1),
            new Segment(-15, -86, -57, -86, Region.ILEUM, 126, 1, 0),
            new Segment(-57, -86, -57, -99, Region.ILEUM, 42),
            new Segment(-57, -99, -42, -110, Region.COLON, 55),
            new Segment(-42, -110, 14, -110, Region.COLON, 165),
            new Segment(14, -110, 14, -85, Region.COLON, 75),
            new Segment(14, -85, 8, -77, Region.COLON, 32),
            new Segment(8, -77, RECTUM_X, -70, Region.COLON, 55),
            new Segment(RECTUM_X, -70, RECTUM_X, -64, Region.RECTUM, 30)
    );
    private static final Segment CECUM = new Segment(-57, -99, -63, -104, Region.COLON, 0);
    private static final Segment APPENDIX = new Segment(-63, -104, -71, -111, Region.APPENDIX, 0);

    private PlayerBodyIntestines() { }

    static List<Segment> tract(Layout layout) {
        return layout == Layout.EXPANDED ? EXPANDED_TRACT : LEGACY_TRACT;
    }

    static Segment rectum(Layout layout) {
        return tract(layout).getLast();
    }

    static Segment closestSegment(Layout layout, double x, double z) {
        Segment closest = null;
        double nearest = Double.POSITIVE_INFINITY;
        for (Segment segment : tract(layout)) {
            double distance = segment.distanceSquared(x, z);
            if (distance <= Mth.square(segment.region().radius) && distance < nearest) {
                closest = segment;
                nearest = distance;
            }
        }
        return closest;
    }

    private record Edit(Block expected, BlockState state) { }

    static boolean build(ServerLevel level, long slot, Layout layout) {
        int cx = BodyRegionData.centerX(slot);
        int cz = BodyRegionData.centerZ(slot);
        Map<BlockPos, Edit> edits = new LinkedHashMap<>();
        boolean expanded = layout == Layout.EXPANDED;
        int exitZ = rectum(layout).z1();
        for (int x = expanded ? -74 : -65; x <= 30; x++) {
            int maxZ = expanded ? 3 : layout.vertical() ? LEGACY_PYLORUS_Z - 1 : -7;
            for (int z = expanded ? -116 : -56; z <= maxZ; z++) {
                if (expanded ? x <= PlayerBodyAnatomy.PYLORUS_X && z >= -10 : x >= -32 && z > -25) continue;
                Segment segment = closestSegment(layout, x, z);
                if (expanded) {
                    segment = includeBranch(segment, CECUM, x, z);
                    segment = includeBranch(segment, APPENDIX, x, z);
                } else {
                    if (inside(LEGACY_CECUM, x, z) && z < -46 && x >= -15) segment = LEGACY_CECUM;
                    if (inside(LEGACY_APPENDIX, x, z) && x > -12 && z < -49) segment = LEGACY_APPENDIX;
                }
                if (segment != null) addColumn(edits, cx, cz, x, z, segment, layout, exitZ);
            }
        }
        if (layout == Layout.VERTICAL) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int y = 1; y <= 3; y++) {
                    put(edits, cx + RECTUM_X + dx, y, cz + exitZ + 1, Blocks.AIR, JRBlocks.BODY_COLON_TISSUE);
                }
            }
        } else if (layout == Layout.FLAT) {
            addConnections(edits, cx, cz);
            addUpperFluids(edits, cx, cz);
        }

        for (var entry : edits.entrySet()) {
            Edit edit = entry.getValue();
            BlockState current = level.getBlockState(entry.getKey());
            if (current != edit.state() && !current.is(edit.expected())) return false;
        }
        for (var entry : edits.entrySet()) {
            level.setBlock(entry.getKey(), entry.getValue().state(), Block.UPDATE_CLIENTS);
        }
        return true;
    }

    private static boolean inside(Segment segment, int x, int z) {
        return segment.distanceSquared(x, z) <= Mth.square(segment.region().radius);
    }

    private static Segment includeBranch(Segment segment, Segment branch, int x, int z) {
        double distance = branch.distanceSquared(x, z);
        if (distance > Mth.square(branch.region().radius)) return segment;
        if (segment == null) return branch;
        double mainDistance = segment.distanceSquared(x, z);
        return mainDistance <= Mth.square(segment.region().radius - 1) || distance >= mainDistance ? segment : branch;
    }

    private static void addColumn(Map<BlockPos, Edit> edits, int cx, int cz, int x, int z,
                                  Segment segment, Layout layout, int exitZ) {
        Region region = segment.region();
        double distance = segment.distanceSquared(x, z);
        boolean passage = distance <= Mth.square(region.radius - 1);
        boolean expanded = layout == Layout.EXPANDED;
        boolean neck = expanded ? segment == EXPANDED_TRACT.getFirst() && x <= PlayerBodyAnatomy.PYLORUS_X + 3
                : layout.vertical() && region == Region.DUODENUM && z >= LEGACY_PYLORUS_Z - 3;
        if (neck) passage &= expanded ? Math.abs(z - PlayerBodyAnatomy.PYLORUS_Z) <= 1 : Math.abs(x - STOMACH_OUTLET_X) <= 1;
        boolean exit = z == exitZ && (expanded ? region == Region.RECTUM : x >= -32);
        if (exit) passage &= Math.abs(x - RECTUM_X) <= 1;
        if (expanded && region == Region.RECTUM && z > exitZ) passage = false;
        boolean colon = region == Region.COLON || region == Region.RECTUM || region == Region.APPENDIX;
        // Haustra give the colon regularly spaced shoulders without closing the centerline.
        boolean alongX = Math.abs(segment.x1() - segment.x0()) >= Math.abs(segment.z1() - segment.z0());
        int axis = alongX ? x : z;
        int roof = region.roof - (region == Region.COLON && Math.floorMod(axis, 6) == 0 ? 1 : 0);
        if (expanded && region == Region.JEJUNUM && distance >= 1 && Math.floorMod(axis, 7) < 2) roof--;
        int floorY = segment.floorAt(segment.progress(x, z));
        Block wall = neck ? JRBlocks.BODY_GASTRIC_FOLDS : colon ? JRBlocks.BODY_COLON_TISSUE : JRBlocks.BODY_INTESTINAL_VILLI;
        boolean light = passage && distance < 0.4 && Math.floorMod(x + z, 5) == 0;
        Block floor = light ? JRBlocks.BODY_LUMINOUS_TISSUE : wall;
        if (exit && x == RECTUM_X) floor = JRBlocks.BODY_RECTAL_VALVE;
        put(edits, cx + x, floorY, cz + z, Blocks.AIR, floor);
        for (int y = 1; y <= 6; y++) {
            Block target = !passage || y >= roof || expanded && exit && y >= 3 ? wall : Blocks.AIR;
            if (light && y == roof) target = JRBlocks.BODY_LUMINOUS_TISSUE;
            if (y == 1 && passage && wet(segment, distance, x, z, alongX, neck, expanded)) target = JRBlocks.BODY_INTESTINAL_FLUID;
            put(edits, cx + x, floorY + y, cz + z, Blocks.AIR, target);
        }
    }

    private static boolean wet(Segment segment, double distance, int x, int z, boolean alongX,
                               boolean neck, boolean expanded) {
        Region region = segment.region();
        if (!expanded) return distance >= 1 && (region == Region.DUODENUM
                || region == Region.ILEUM && Math.floorMod(x + z, 9) < 6);
        if (!region.smallBowel() || neck) return false;
        double progress = segment.progress(x, z);
        double side = alongX ? z - segment.zAt(progress) : x - segment.xAt(progress);
        int phase = Math.floorMod(alongX ? x : z, region == Region.DUODENUM ? 12 : 16);
        // Pools alternate sides, leaving space to pass during the next contraction.
        return phase < 6 && side < (phase < 3 ? 0 : 1) || phase >= 9 && side > 0;
    }

    private static void addConnections(Map<BlockPos, Edit> edits, int cx, int cz) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int y = 1; y <= 3; y++) {
                put(edits, cx + STOMACH_OUTLET_X + dx, y, cz - 6, JRBlocks.BODY_GASTRIC_FOLDS, Blocks.AIR);
                put(edits, cx + RECTUM_X + dx, y, cz - 24, JRBlocks.BODY_CONNECTIVE_TISSUE, Blocks.AIR);
            }
        }
    }

    private static void addUpperFluids(Map<BlockPos, Edit> edits, int cx, int cz) {
        for (int x = -66; x <= -60; x++) {
            put(edits, cx + x, 1, cz + 2, Blocks.AIR, JRBlocks.BODY_SALIVA);
        }
        for (int x = -41; x <= -36; x++) {
            for (int z = 2; z <= 3; z++) {
                put(edits, cx + x, 1, cz + z, Blocks.AIR, JRBlocks.BODY_GASTRIC_JUICE);
                if (x >= -40 && x <= -37 && z == 3) {
                    put(edits, cx + x, -1, cz + z, Blocks.AIR, JRBlocks.BODY_GASTRIC_FOLDS);
                    put(edits, cx + x, 0, cz + z, JRBlocks.BODY_GASTRIC_FOLDS, JRBlocks.BODY_GASTRIC_JUICE);
                }
            }
        }
    }

    private static void put(Map<BlockPos, Edit> edits, int x, int relativeY, int z, Block expected, Block block) {
        edits.put(new BlockPos(x, BodyWorld.FLOOR_Y + relativeY, z), new Edit(expected, block.defaultBlockState()));
    }
}
