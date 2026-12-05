package org.cneko.justarod.body;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.material.Fluid;
import org.cneko.justarod.block.JRBlocks;
import org.cneko.justarod.block.body.DigestiveFluid;
import org.cneko.justarod.body.PlayerBodyAnatomy.Layout;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

/** Accelerated digestion, with a separate bolus for each completed meal. */
final class PlayerBodyDigestion {
    private static final int SWALLOW_TICKS = 60;
    private static final int STOMACH_TICKS = 140;
    private static final int MAX_BOLUSES = 8;
    private static final int GASTRIC_PORTIONS = 3;
    private static final double START_X = PlayerBodyAnatomy.MOUTH_ENTRY_X + 2.5;
    private static final int WAVE_PERIOD = 150;
    private static final int WAVE_TICKS = 12;
    private static final DustParticleOptions FOOD = new DustParticleOptions(0xFFB46D, 1.25f);
    private static final DustParticleOptions CHYME = new DustParticleOptions(0xE9A74D, 1.0f);
    private static final DustParticleOptions RESIDUE = new DustParticleOptions(0xA77B55, 0.85f);
    private static final DustParticleOptions ABSORBED = new DustParticleOptions(0xFFD5B3, 0.65f);
    private final Map<Long, Stomach> meals = new HashMap<>();

    private static final class Stomach {
        final ArrayDeque<Bolus> boluses = new ArrayDeque<>();
        long nextRelease;
    }

    private static final class Bolus {
        final long start;
        final boolean hasIntestines;
        final Layout layout;
        final ArrayList<Portion> portions = new ArrayList<>(GASTRIC_PORTIONS);
        int remaining;

        Bolus(long start, boolean hasIntestines, Layout layout) {
            this.start = start;
            this.hasIntestines = hasIntestines;
            this.layout = layout;
            remaining = layout.vertical() ? GASTRIC_PORTIONS : 1;
        }
    }

    private static final class Portion {
        final long start;
        double nutrients = 1.0;
        double water = 1.0;

        Portion(long start) {
            this.start = start;
        }
    }

    void swallow(ServerLevel level, long slot, boolean hasIntestines, Layout layout) {
        var queue = meals.computeIfAbsent(slot, ignored -> new Stomach()).boluses;
        if (queue.size() >= MAX_BOLUSES) queue.removeFirst();
        queue.addLast(new Bolus(level.getGameTime(), hasIntestines, layout));
        int soundY = layout.vertical() ? PlayerBodyAnatomy.MOUTH_FLOOR_Y : BodyWorld.FLOOR_Y;
        level.playSound(null, new BlockPos(BodyRegionData.centerX(slot) + PlayerBodyAnatomy.PHARYNX_START_X,
                        soundY + 1, BodyRegionData.centerZ(slot)),
                SoundEvents.GENERIC_DRINK.value(), SoundSource.AMBIENT, 1.65f, 0.72f);
    }

    void tick(ServerLevel level) {
        long time = level.getGameTime();
        for (var entry : meals.entrySet()) {
            long slot = entry.getKey();
            int cx = BodyRegionData.centerX(slot);
            int cz = BodyRegionData.centerZ(slot);
            Stomach stomach = entry.getValue();
            stomach.boluses.removeIf(bolus -> tickBolus(level, slot, cx, cz, stomach, bolus, time));
        }
        meals.values().removeIf(stomach -> stomach.boluses.isEmpty());
    }

    private static boolean tickBolus(ServerLevel level, long slot, int cx, int cz, Stomach stomach, Bolus bolus, long time) {
        long age = time - bolus.start;
        boolean vertical = bolus.layout.vertical();
        boolean expanded = bolus.layout == Layout.EXPANDED;
        double poolX = (expanded ? PlayerBodyAnatomy.POOL_X : PlayerBodyIntestines.STOMACH_OUTLET_X) + 0.5;
        double poolZ = (expanded ? PlayerBodyAnatomy.POOL_Z : 0) + 0.5;
        double stomachSurface = vertical ? PlayerBodyAnatomy.ACID_SURFACE_Y + 1.15 : BodyWorld.FLOOR_Y + 1.25;
        if (age < SWALLOW_TICKS) {
            if (age % 3 == 0) {
                double progress = (double) age / SWALLOW_TICKS;
                double x = Mth.lerp(progress, START_X, poolX);
                double y = vertical ? descendingFoodY(x, expanded, poolX, stomachSurface)
                        : BodyWorld.FLOOR_Y + Mth.lerp(progress, 2.4, 1.25);
                double z = expanded ? Mth.lerp(Mth.clamp((x + 44) / (poolX + 44), 0, 1), 0.5, poolZ) : 0.5;
                level.sendParticles(FOOD, cx + x, y, cz + z,
                        12, 0.26, 0.22, 0.25, 0.01);
            }
            return false;
        }

        if (age == SWALLOW_TICKS) {
            level.sendParticles(FOOD, cx + poolX, stomachSurface, cz + poolZ,
                    24, 0.65, 0.35, 0.65, 0.02);
            level.playSound(null, BlockPos.containing(cx + poolX, stomachSurface, cz + poolZ),
                    SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, SoundSource.AMBIENT, 0.8f, 0.65f);
        }
        if (!bolus.hasIntestines) return true;
        if (age < SWALLOW_TICKS + STOMACH_TICKS) {
            if (age % 8 == 0) {
                double phase = (age - SWALLOW_TICKS) * Math.PI / 35.0;
                double spread = vertical ? 2.0 : 1.0;
                level.sendParticles(CHYME, cx + poolX + Math.sin(phase) * spread, stomachSurface + 0.35,
                        cz + (expanded ? poolZ : 1.6) + Math.cos(phase) * spread, 12, 0.4, 0.3, 0.4, 0.02);
            }
            return false;
        }

        if (bolus.remaining > 0) {
            long wait = vertical
                    ? Math.max(stomach.nextRelease - time, PlayerBodyPylorus.ticksUntilOpen(time, slot)) : 0;
            if (wait == 0) {
                if (vertical) {
                    stomach.nextRelease = time + PlayerBodyPylorus.PERIOD_TICKS;
                    PlayerBodyPylorus.synchronize(level, slot, bolus.layout, time);
                }
                bolus.portions.add(new Portion(time));
                bolus.remaining--;
            } else if (vertical && wait <= 24 && age % 4 == 0) {
                double progress = 1 - wait / 24.0;
                BlockPos gate = PlayerBodyPylorus.center(slot, bolus.layout);
                double x = Mth.lerp(progress, cx + poolX, gate.getX() + 0.5);
                double y = Mth.lerp(progress, stomachSurface, gate.getY() - 0.65);
                if (expanded && x >= cx - 28) y = Math.max(y, PlayerBodyAnatomy.stomachRimY(Mth.floor(x) - cx) + 1.05);
                level.sendParticles(CHYME, x, y, Mth.lerp(progress, cz + poolZ, gate.getZ() + 0.5),
                        8, 0.22, 0.2, 0.28, 0.012);
            }
        }
        bolus.portions.removeIf(portion -> tickPortion(level, cx, cz, portion, time, bolus.layout));
        return bolus.remaining == 0 && bolus.portions.isEmpty();
    }

    private static boolean tickPortion(ServerLevel level, int cx, int cz, Portion portion, long time, Layout layout) {
        long age = time - portion.start;
        long travel = age;
        var tract = PlayerBodyIntestines.tract(layout);
        if (layout == Layout.VERTICAL) {
            // The stomach-side contraction already brought this portion up to the pylorus.
            var duodenum = tract.getFirst();
            travel += Math.round(duodenum.progress(duodenum.x0(), PlayerBodyIntestines.LEGACY_PYLORUS_Z) * duodenum.ticks());
        }
        for (var segment : tract) {
            if (travel < segment.ticks()) {
                if (age % 3 == 0) moveChyme(level, cx, cz, portion, segment, (double) travel / segment.ticks(), layout);
                return false;
            }
            travel -= segment.ticks();
        }
        level.sendParticles(RESIDUE, cx + PlayerBodyIntestines.RECTUM_X + 0.5, BodyWorld.FLOOR_Y + 1.1,
                cz + tract.getLast().z1() + 0.5, 9, 0.2, 0.16, 0.2, 0.01);
        return true;
    }

    private static double descendingFoodY(double x, boolean expanded, double poolX, double stomachSurface) {
        if (expanded && x >= PlayerBodyAnatomy.STOMACH_START_X) {
            return Mth.lerp(Mth.clamp((x + 44) / (poolX + 44), 0, 1),
                    PlayerBodyAnatomy.stomachRimY(Mth.floor(x)) + 1.6, stomachSurface);
        }
        if (x >= -42.0) return BodyWorld.FLOOR_Y + 0.9;
        if (x >= PlayerBodyAnatomy.STOMACH_START_X) {
            return BodyWorld.FLOOR_Y + Math.max(0, -43 - x) + 1.5;
        }
        int column = Mth.floor(x);
        return Mth.lerp(x - column, PlayerBodyAnatomy.upperFloorY(column),
                PlayerBodyAnatomy.upperFloorY(column + 1)) + 1.6;
    }

    private static void moveChyme(ServerLevel level, int cx, int cz, Portion portion,
                                  PlayerBodyIntestines.Segment segment, double progress, Layout layout) {
        double x = cx + segment.xAt(progress) + 0.5;
        double z = cz + segment.zAt(progress) + 0.5;
        int floorY = BodyWorld.FLOOR_Y + segment.floorAt(progress);
        double y = floorY + 1.35;
        BlockPos floor = BlockPos.containing(x, floorY, z);
        boolean colon = segment.region() == PlayerBodyIntestines.Region.COLON;
        boolean expanded = layout == Layout.EXPANDED;
        if (level.hasChunkAt(floor)) {
            if ((segment.region() == PlayerBodyIntestines.Region.JEJUNUM || segment.region() == PlayerBodyIntestines.Region.ILEUM)
                    && (level.getBlockState(floor).is(JRBlocks.BODY_INTESTINAL_VILLI)
                    || level.getBlockState(floor.east()).is(JRBlocks.BODY_INTESTINAL_VILLI))) {
                portion.nutrients = Math.max(0.12, portion.nutrients - (expanded ? 0.0025 : 0.007));
                level.sendParticles(ABSORBED, x, y + 0.15, z, 3, 0.72, 0.33, 0.72, 0.02);
            } else if (colon && (level.getBlockState(floor).is(JRBlocks.BODY_COLON_TISSUE)
                    || level.getBlockState(floor.east()).is(JRBlocks.BODY_COLON_TISSUE))) {
                portion.water = Math.max(0.20, portion.water - (expanded ? 0.006 : 0.009));
                level.sendParticles(ParticleTypes.SPLASH, x, y, z, 2, 0.55, 0.18, 0.55, 0.03);
            }
        }
        int count = 4 + (int) ((layout.vertical() ? 5 : 8) * portion.nutrients * portion.water);
        double spread = 0.16 + 0.25 * portion.water;
        level.sendParticles(colon || segment.region() == PlayerBodyIntestines.Region.RECTUM ? RESIDUE : CHYME,
                x, y, z, count, spread, 0.2, spread, 0.014);
    }

    static void tickVisitor(ServerLevel level, ServerPlayer visitor, long slot, Layout layout) {
        if (visitor.isCreative() || visitor.isSpectator()) return;
        long time = level.getGameTime();
        BlockPos feet = visitor.blockPosition();
        if (time % 30 == 0 && isWading(level, visitor, feet, DigestiveFluid.GASTRIC_JUICE)) {
            visitor.hurtServer(level, level.damageSources().magic(), 1.0f);
            splash(level, visitor);
        }

        if (time % 6 != 0) return;
        double x = visitor.getX() - BodyRegionData.centerX(slot) - 0.5;
        double z = visitor.getZ() - BodyRegionData.centerZ(slot) - 0.5;
        boolean expanded = layout == Layout.EXPANDED;
        if (expanded ? x <= PlayerBodyAnatomy.PYLORUS_X && z >= -10 : z > -7) return;
        var segment = PlayerBodyIntestines.closestSegment(layout, x, z);
        if (segment == null) return;
        double progress = segment.progress(x, z);
        int floorY = BodyWorld.FLOOR_Y + segment.floorAt(progress);
        if (Math.abs(visitor.getY() - (floorY + 1)) > 2) return;
        int phaseOffset = 0;
        for (var previous : PlayerBodyIntestines.tract(layout)) {
            if (previous == segment) break;
            phaseOffset += previous.ticks();
        }
        long phase = phaseOffset + Math.round(progress * segment.ticks());
        int wave = Math.floorMod(time - phase, WAVE_PERIOD);
        boolean wading = segment.region().smallBowel() && isWading(level, visitor, feet, DigestiveFluid.INTESTINAL_FLUID);
        if (wading && wave >= WAVE_PERIOD - WAVE_TICKS) {
            splash(level, visitor);
            level.playSound(null, feet, SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, SoundSource.AMBIENT, 0.5f, 0.7f);
        }
        if (wave >= (expanded ? WAVE_TICKS : 13)) return;
        if (wading && time % WAVE_TICKS == 0) {
            visitor.hurtServer(level, level.damageSources().cramming(), 1.0f);
            splash(level, visitor);
        }
        if (visitor.isShiftKeyDown()) return;
        double dx = segment.x1() - segment.x0();
        double dz = segment.z1() - segment.z0();
        double impulse = (wading ? 0.28 : visitor.isInWater() ? 0.22 : 0.13) / Math.hypot(dx, dz);
        visitor.push(dx * impulse, 0.0, dz * impulse);
        visitor.hurtMarked = true;
        level.playSound(null, feet, SoundEvents.SLIME_SQUISH_SMALL, SoundSource.AMBIENT, 0.35f, 0.73f);
    }

    private static boolean isWading(ServerLevel level, ServerPlayer visitor, BlockPos feet, Fluid type) {
        var fluid = level.getFluidState(feet);
        return fluid.is(type) && visitor.getY() < feet.getY() + fluid.getHeight(level, feet);
    }

    private static void splash(ServerLevel level, ServerPlayer visitor) {
        level.sendParticles(ParticleTypes.SPLASH, visitor.getX(), visitor.getY() + 0.35, visitor.getZ(),
                7, 0.27, 0.16, 0.27, 0.03);
    }

    void clear(long slot) {
        meals.remove(slot);
    }

    void clear() {
        meals.clear();
    }
}
