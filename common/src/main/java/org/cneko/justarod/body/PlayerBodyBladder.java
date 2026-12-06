package org.cneko.justarod.body;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.cneko.justarod.block.JRBlocks;
import org.cneko.justarod.block.body.ElasticUrotheliumBlock;
import org.cneko.justarod.block.body.UrethralSphincterBlock;
import org.cneko.justarod.entity.Pregnant;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 玩家宿主体内东南盆腔「泌尿道与动态收缩膀胱」3D 解剖区域（100% 密闭无缝壳层算法）：
 * <ul>
 *   <li>先定义完整的 3D 连续内腔体素集合（尿道腔 + 膀胱颈漏斗 + 倒卵球形膀胱腔）；</li>
 *   <li>对每一个内腔体素的 26 邻域外侧全部包裹实心逼尿肌壳层（BODY_DETRUSOR_MUSCLE），数学上彻底杜绝任何斜角缝隙或空洞；</li>
 *   <li>再于膀胱与尿道贴壁内表面精准铺设可动态形变的「弹性移行上皮皱襞（ElasticUrotheliumBlock 0..4 档）」，确保即使拉伸至 0 档（2px）背后也始终是严密温润的实心逼尿肌壁；</li>
 *   <li>后底壁嵌入平滑膀胱三角（Trigone）与左右一对节律喷尿的输尿管口（Ureteral Orifices）。</li>
 * </ul>
 */
public final class PlayerBodyBladder {
    public static final int BASE_X = 72;
    public static final int REGION_MIN_X = 52;
    public static final int REGION_MAX_X = 92;
    public static final int REGION_MIN_Z = 30;
    public static final int REGION_MAX_Z = 84;

    public static final int VALVE_Z = 36;
    public static final int ENTRY_Z = 37;
    public static final int PROSTATE_START_Z = 48;
    public static final int PROSTATE_END_Z = 52;
    public static final int SPHINCTER_Z = 54;
    public static final int BLADDER_START_Z = 56;
    public static final int BLADDER_CENTER_Z = 66;
    public static final int URETER_Z = 74;
    public static final int BLADDER_END_Z = 76;

    public static final int MAX_FLUID_LAYERS = 6;

    // 膀胱三维椭球几何参数（中心 dx=0, dy=4.0, dz=66；半轴 rx=7.4, ry=5.6, rz=10.4）
    private static final double DOME_CENTER_Y = 4.0;
    private static final double DOME_CENTER_Z = 66.0;
    private static final double DOME_RX = 7.4;
    private static final double DOME_RY = 5.6;
    private static final double DOME_RZ = 10.4;

    public enum Zone {
        MEATUS("尿道外口"),
        URETHRA("弹性尿道腔"),
        PROSTATIC_URETHRA("前列腺部尿道"),
        SPHINCTER("膀胱颈 · 内括约肌"),
        TRIGONE("膀胱三角(牵张感受区)"),
        BLADDER_DOME("膀胱体 · 逼尿肌穹窿"),
        URETER_ORIFICE("输尿管喷尿口");

        public final String label;

        Zone(String label) {
            this.label = label;
        }

        public boolean isInsideBladder() {
            return this == TRIGONE || this == BLADDER_DOME || this == URETER_ORIFICE;
        }
    }

    private PlayerBodyBladder() { }

    public static boolean isInBladderRegion(long slot, double x, double z) {
        double dx = x - BodyRegionData.centerX(slot);
        double dz = z - BodyRegionData.centerZ(slot);
        return dx >= REGION_MIN_X && dx <= REGION_MAX_X && dz >= REGION_MIN_Z && dz <= REGION_MAX_Z;
    }

    public static Zone zoneAt(long slot, double x, double z, boolean hostFemale) {
        double dx = x - (BodyRegionData.centerX(slot) + BASE_X);
        double dz = z - BodyRegionData.centerZ(slot);
        if (dz <= 38.5) return Zone.MEATUS;
        if (dz < PROSTATE_START_Z) return Zone.URETHRA;
        if (dz <= PROSTATE_END_Z + 0.5) return hostFemale ? Zone.URETHRA : Zone.PROSTATIC_URETHRA;
        if (dz <= SPHINCTER_Z + 1.5) return Zone.SPHINCTER;
        if (dz >= URETER_Z - 2.0 && dz <= URETER_Z + 1.5 && Math.abs(dx) >= 2.0 && Math.abs(dx) <= 4.5) {
            return Zone.URETER_ORIFICE;
        }
        if (dz <= URETER_Z - 1 && Math.abs(dx) <= 3.5) {
            return Zone.TRIGONE;
        }
        return Zone.BLADDER_DOME;
    }

    public static BlockPos valvePos(long slot) {
        return new BlockPos(BodyRegionData.centerX(slot) + BASE_X, BodyWorld.FLOOR_Y, BodyRegionData.centerZ(slot) + VALVE_Z);
    }

    public static BlockPos sphincterCenter(long slot) {
        return new BlockPos(BodyRegionData.centerX(slot) + BASE_X, BodyWorld.FLOOR_Y + 2, BodyRegionData.centerZ(slot) + SPHINCTER_Z);
    }

    public static AABB sphincterOpening(long slot) {
        BlockPos c = sphincterCenter(slot);
        return AABB.encapsulatingFullBlocks(c.offset(-1, -1, 0), c.offset(1, 1, 0));
    }

    public static boolean isSphincterOpening(long slot, BlockPos pos) {
        return sphincterOpening(slot).contains(pos.getCenter());
    }

    public static List<BlockPos> ureterOrificePositions(long slot) {
        int cx = BodyRegionData.centerX(slot) + BASE_X;
        int cz = BodyRegionData.centerZ(slot);
        return List.of(
                new BlockPos(cx - 3, BodyWorld.FLOOR_Y + 2, cz + URETER_Z),
                new BlockPos(cx + 3, BodyWorld.FLOOR_Y + 2, cz + URETER_Z)
        );
    }

    /** 判断局部坐标 (dx, dy, localZ) 是否位于 3D 连续泌尿道/膀胱内腔中（dy = y - FLOOR_Y） */
    static boolean isInsideLumen(int dx, int dy, int localZ) {
        if (dy < 1 || dy > 10) return false;
        // 1. 尿道外口、尿道腔、内括约肌与膀胱颈漏斗（z ∈ [36, 57]）
        if (localZ >= VALVE_Z && localZ <= 57) {
            if (Math.abs(dx) <= 1 && dy <= 3) return true;
        }
        // 2. 膀胱颈平滑过渡漏斗（z ∈ [56, 59]）
        if (localZ >= BLADDER_START_Z && localZ <= 59) {
            int neckR = localZ - 54; // 56->2, 57->3, 58->4, 59->5
            if (Math.abs(dx) <= neckR && dy <= Math.min(6, 3 + (localZ - 55))) return true;
        }
        // 3. 倒卵球形膀胱主体内腔（z ∈ [56, 76]）
        if (localZ >= BLADDER_START_Z && localZ <= BLADDER_END_Z) {
            double nx = dx / DOME_RX;
            double ny = (dy - DOME_CENTER_Y) / DOME_RY;
            double nz = (localZ - DOME_CENTER_Z) / DOME_RZ;
            return nx * nx + ny * ny + nz * nz <= 1.0;
        }
        return false;
    }

    /** 计算完整内腔体素集合（局部坐标 BlockPos(dx, dy, localZ)） */
    private static Set<BlockPos> computeLocalLumen() {
        Set<BlockPos> lumen = new HashSet<>();
        for (int z = VALVE_Z; z <= BLADDER_END_Z; z++) {
            for (int dx = -8; dx <= 8; dx++) {
                for (int dy = 1; dy <= 10; dy++) {
                    if (isInsideLumen(dx, dy, z)) {
                        lumen.add(new BlockPos(dx, dy, z));
                    }
                }
            }
        }
        return lumen;
    }

    private static final Set<BlockPos> LOCAL_LUMEN = computeLocalLumen();

    /** 预计算每个 Z 切片上位于膀胱/尿道内表面的弹性移行上皮位置及其朝向（零开销实时动态形变！） */
    private record LocalElasticCell(int dx, int dy, int z, Direction facing) { }

    private static final Map<Integer, List<LocalElasticCell>> ELASTIC_BY_Z = computeElasticCells();

    private static Map<Integer, List<LocalElasticCell>> computeElasticCells() {
        Map<Integer, List<LocalElasticCell>> map = new LinkedHashMap<>();
        // 1. 尿道弹性段（z = 37..53）：左右侧壁与顶部弹性移行上皮
        for (int z = ENTRY_Z; z < SPHINCTER_Z; z++) {
            List<LocalElasticCell> list = new ArrayList<>();
            for (int dy = 1; dy <= 2; dy++) {
                list.add(new LocalElasticCell(-1, dy, z, Direction.EAST));
                list.add(new LocalElasticCell(1, dy, z, Direction.WEST));
            }
            for (int dx = -1; dx <= 1; dx++) {
                list.add(new LocalElasticCell(dx, 3, z, Direction.DOWN));
            }
            map.put(z, list);
        }
        // 2. 膀胱体贴壁弹性移行上皮（z = 56..76）：紧贴外层实心逼尿肌壳内侧
        for (int z = BLADDER_START_Z; z <= BLADDER_END_Z; z++) {
            List<LocalElasticCell> list = new ArrayList<>();
            for (int dx = -8; dx <= 8; dx++) {
                for (int dy = 1; dy <= 10; dy++) {
                    if (!LOCAL_LUMEN.contains(new BlockPos(dx, dy, z))) continue;
                    // 输尿管口位置及正前方留给输尿管喷尿口
                    if (z >= URETER_Z - 1 && Math.abs(dx) == 3 && (dy == 1 || dy == 2)) continue;
                    // 膀胱颈入口中央 3×3 通道保持完全敞开不放弹性挡片
                    if (z <= BLADDER_START_Z + 1 && Math.abs(dx) <= 1 && dy <= 3) continue;

                    boolean topWall = !LOCAL_LUMEN.contains(new BlockPos(dx, dy + 1, z));
                    boolean westWall = !LOCAL_LUMEN.contains(new BlockPos(dx - 1, dy, z));
                    boolean eastWall = !LOCAL_LUMEN.contains(new BlockPos(dx + 1, dy, z));
                    boolean southWall = !LOCAL_LUMEN.contains(new BlockPos(dx, dy, z + 1));
                    boolean northWall = !LOCAL_LUMEN.contains(new BlockPos(dx, dy, z - 1));

                    Direction facing = null;
                    if (topWall && dy >= 3) {
                        facing = Direction.DOWN;
                    } else if (westWall && dx < 0) {
                        facing = Direction.EAST;
                    } else if (eastWall && dx > 0) {
                        facing = Direction.WEST;
                    } else if (southWall && z >= BLADDER_CENTER_Z) {
                        facing = Direction.NORTH;
                    } else if (northWall && z < BLADDER_CENTER_Z) {
                        facing = Direction.SOUTH;
                    }
                    if (facing != null) {
                        list.add(new LocalElasticCell(dx, dy, z, facing));
                    }
                }
            }
            map.put(z, list);
        }
        return map;
    }

    /**
     * 安全按需构建 100% 密闭无洞的泌尿道与动态收缩膀胱；若目标区域存在非泌尿道玩家方块则拒绝覆盖。
     */
    public static boolean build(ServerLevel level, long slot, @Nullable Pregnant hostState) {
        int cx = BodyRegionData.centerX(slot) + BASE_X;
        int cz = BodyRegionData.centerZ(slot);
        Map<BlockPos, BlockState> plan = new LinkedHashMap<>();

        int initialFillPct = hostState != null ? PlayerBodyBladderTick.fillPercentFromHost(hostState) : 25;
        int initialDomeThickness = PlayerBodyBladderTick.baseDomeThicknessForFill(initialFillPct);

        buildAirtightPlan(plan, cx, cz, initialDomeThickness);

        // 安全检查：仅覆盖空气或已有泌尿道方块
        for (var entry : plan.entrySet()) {
            BlockState current = level.getBlockState(entry.getKey());
            if (!current.isAir() && !isBladderBlock(current)) {
                return false;
            }
        }
        for (var entry : plan.entrySet()) {
            level.setBlock(entry.getKey(), entry.getValue(), Block.UPDATE_CLIENTS);
        }

        int fluidLayers = PlayerBodyBladderTick.fluidLayersForFill(initialFillPct);
        syncBladderFluidLevel(level, slot, fluidLayers, false, false);
        return true;
    }

    /**
     * 自动检查并原地修复旧存档里可能存在斜角破洞的膀胱外壳（绝不覆盖玩家自建方块！）。
     */
    public static void ensureAirtightUpgraded(ServerLevel level, long slot, @Nullable Pregnant hostState) {
        int cx = BodyRegionData.centerX(slot) + BASE_X;
        int cz = BodyRegionData.centerZ(slot);
        // 抽检旧版易出现斜角漏空的几个外背壳点位，若为空则立刻原地重建为 100% 密闭版！
        BlockPos[] probes = {
                new BlockPos(cx + 4, BodyWorld.FLOOR_Y + 3, cz + 56),
                new BlockPos(cx - 4, BodyWorld.FLOOR_Y + 3, cz + 76),
                new BlockPos(cx + 6, BodyWorld.FLOOR_Y + 7, cz + 66),
        };
        boolean needsFix = false;
        for (BlockPos p : probes) {
            if (!level.hasChunkAt(p)) return;
            if (level.getBlockState(p).isAir()) {
                needsFix = true;
                break;
            }
        }
        if (!needsFix) return;

        // 仅清理旧泌尿道自带方块后按密闭算法原位重建
        for (int z = 34; z <= 80; z++) {
            for (int dx = -11; dx <= 11; dx++) {
                for (int dy = -2; dy <= 12; dy++) {
                    BlockPos p = new BlockPos(cx + dx, BodyWorld.FLOOR_Y + dy, cz + z);
                    if (!level.hasChunkAt(p)) continue;
                    if (isBladderBlock(level.getBlockState(p))) {
                        level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
            }
        }
        build(level, slot, hostState);
    }

    private static void buildAirtightPlan(Map<BlockPos, BlockState> plan, int cx, int cz, int initialDomeThickness) {
        BlockState detrusor = JRBlocks.BODY_DETRUSOR_MUSCLE.defaultBlockState();
        BlockState luminous = JRBlocks.BODY_LUMINOUS_TISSUE.defaultBlockState();
        int clampedDomeT = Mth.clamp(initialDomeThickness, 0, 4);

        // ===== 第一遍：对所有内腔体素的 26 邻域外侧全部生成 100% 密闭实心逼尿肌外壳 =====
        for (BlockPos lp : LOCAL_LUMEN) {
            for (int ox = -1; ox <= 1; ox++) {
                for (int oy = -1; oy <= 1; oy++) {
                    for (int oz = -1; oz <= 1; oz++) {
                        if (ox == 0 && oy == 0 && oz == 0) continue;
                        BlockPos nb = lp.offset(ox, oy, oz);
                        if (LOCAL_LUMEN.contains(nb)) continue;
                        BlockPos worldPos = new BlockPos(cx + nb.getX(), BodyWorld.FLOOR_Y + nb.getY(), cz + nb.getZ());
                        // 底面与穹顶中线嵌入柔和发光导引组织
                        boolean floorLight = nb.getY() == 0 && nb.getX() == 0
                                && (nb.getZ() == SPHINCTER_Z || nb.getZ() == 41 || nb.getZ() == 47
                                || (nb.getZ() >= BLADDER_START_Z && nb.getZ() <= URETER_Z - 1 && nb.getZ() % 4 == 0));
                        boolean crownLight = nb.getY() >= 4 && nb.getX() == 0 && nb.getZ() % 5 == 0
                                && LOCAL_LUMEN.contains(nb.below());
                        plan.put(worldPos, (floorLight || crownLight) ? luminous : detrusor);
                    }
                }
            }
        }

        // ===== 第二遍：清空全部内腔体素 =====
        for (BlockPos lp : LOCAL_LUMEN) {
            plan.put(new BlockPos(cx + lp.getX(), BodyWorld.FLOOR_Y + lp.getY(), cz + lp.getZ()),
                    Blocks.AIR.defaultBlockState());
        }

        // ===== 第三遍：铺设贴壁可形变弹性移行上皮（背后 100% 为实心逼尿肌，绝无任何缝隙或空洞！） =====
        for (var entry : ELASTIC_BY_Z.entrySet()) {
            int z = entry.getKey();
            int t = (z < SPHINCTER_Z) ? 3 : clampedDomeT;
            for (LocalElasticCell cell : entry.getValue()) {
                plan.put(new BlockPos(cx + cell.dx(), BodyWorld.FLOOR_Y + cell.dy(), cz + cell.z()),
                        JRBlocks.BODY_ELASTIC_UROTHELIUM.defaultBlockState()
                                .setValue(ElasticUrotheliumBlock.FACING, cell.facing())
                                .setValue(ElasticUrotheliumBlock.THICKNESS, t));
            }
        }

        // ===== 第四遍：安装特征器官（尿道外口发光括约肌、膀胱颈尿道内括约肌、左右输尿管喷尿口） =====
        plan.put(new BlockPos(cx, BodyWorld.FLOOR_Y, cz + VALVE_Z), JRBlocks.BODY_URETHRAL_VALVE.defaultBlockState());

        BlockState closedGate = JRBlocks.BODY_URETHRAL_SPHINCTER.defaultBlockState()
                .setValue(UrethralSphincterBlock.OPEN, false)
                .setValue(UrethralSphincterBlock.AXIS, Direction.Axis.Z);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = 1; dy <= 3; dy++) {
                plan.put(new BlockPos(cx + dx, BodyWorld.FLOOR_Y + dy, cz + SPHINCTER_Z), closedGate);
            }
        }

        // 膀胱后下壁左右一对输尿管喷尿口（紧嵌在 z = 74 后壁内侧，背后与下方均由实心逼尿肌密封，正前方已在内腔中自然留空）
        BlockState ureter = JRBlocks.BODY_URETER_ORIFICE.defaultBlockState();
        for (int side : new int[] { -3, 3 }) {
            BlockPos uPos = new BlockPos(cx + side, BodyWorld.FLOOR_Y + 2, cz + URETER_Z);
            plan.put(uPos, ureter);
            if (LOCAL_LUMEN.contains(new BlockPos(side, 2, URETER_Z - 1))) {
                plan.put(uPos.north(), Blocks.AIR.defaultBlockState());
            }
            if (LOCAL_LUMEN.contains(new BlockPos(side, 1, URETER_Z - 1))) {
                plan.put(uPos.north().below(), Blocks.AIR.defaultBlockState());
            }
        }
    }

    /**
     * 按动态层高实时刷新膀胱腔（0..6 层）与排尿期尿道急流（0..2 层）的真实尿液流体方块。
     * 绝不覆盖任何实体组织方块、弹性软壁或玩家自建方块！
     */
    public static void syncBladderFluidLevel(ServerLevel level, long slot, int bladderLayers,
                                             boolean urethraStreaming, boolean highPressureJet) {
        int cx = BodyRegionData.centerX(slot) + BASE_X;
        int cz = BodyRegionData.centerZ(slot);
        int clampedLayers = Mth.clamp(bladderLayers, 0, MAX_FLUID_LAYERS);
        BlockState urine = JRBlocks.BODY_URINE.defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();

        // 1. 膀胱腔内部真实尿液液位（z = 56..76，仅在空气与尿液之间切换）
        for (BlockPos lp : LOCAL_LUMEN) {
            if (lp.getZ() < BLADDER_START_Z || lp.getY() > MAX_FLUID_LAYERS) continue;
            BlockPos pos = new BlockPos(cx + lp.getX(), BodyWorld.FLOOR_Y + lp.getY(), cz + lp.getZ());
            if (!level.hasChunkAt(pos)) continue;
            BlockState cur = level.getBlockState(pos);
            if (!cur.isAir() && !cur.is(JRBlocks.BODY_URINE)) continue;
            BlockState desired = (lp.getY() <= clampedLayers) ? urine : air;
            if (cur != desired) {
                level.setBlock(pos, desired, Block.UPDATE_CLIENTS);
            }
        }

        // 2. 排尿期间的尿道高速金黄射流（z = 36..55，非排尿期自动排干回归空气）
        int streamLayers = !urethraStreaming ? 0 : (highPressureJet ? 2 : 1);
        for (int z = VALVE_Z; z <= BLADDER_START_Z - 1; z++) {
            if (z == SPHINCTER_Z) continue;
            for (int dy = 1; dy <= 2; dy++) {
                BlockPos pos = new BlockPos(cx, BodyWorld.FLOOR_Y + dy, cz + z);
                if (!level.hasChunkAt(pos)) continue;
                BlockState cur = level.getBlockState(pos);
                if (!cur.isAir() && !cur.is(JRBlocks.BODY_URINE)) continue;
                BlockState desired = (dy <= streamLayers) ? urine : air;
                if (cur != desired) {
                    level.setBlock(pos, desired, Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    /** 列出指定 Z 切片上全部可实时形变的弹性移行上皮方块（用于充盈扩张与逼尿肌收缩波动画） */
    public static List<BlockPos> elasticSlicePositions(long slot, int localZ) {
        List<LocalElasticCell> cells = ELASTIC_BY_Z.get(localZ);
        if (cells == null || cells.isEmpty()) return List.of();
        int cx = BodyRegionData.centerX(slot) + BASE_X;
        int cz = BodyRegionData.centerZ(slot);
        List<BlockPos> result = new ArrayList<>(cells.size());
        for (LocalElasticCell cell : cells) {
            result.add(new BlockPos(cx + cell.dx(), BodyWorld.FLOOR_Y + cell.dy(), cz + cell.z()));
        }
        return result;
    }

    /** 供测试校验全部内腔坐标的密闭性 */
    static Set<BlockPos> localLumenForTest() {
        return LOCAL_LUMEN;
    }

    public static boolean isBladderBlock(BlockState state) {
        return state.is(JRBlocks.BODY_DETRUSOR_MUSCLE)
                || state.is(JRBlocks.BODY_ELASTIC_UROTHELIUM)
                || state.is(JRBlocks.BODY_URETER_ORIFICE)
                || state.is(JRBlocks.BODY_URETHRAL_SPHINCTER)
                || state.is(JRBlocks.BODY_URETHRAL_VALVE)
                || state.is(JRBlocks.BODY_URINE)
                || state.is(JRBlocks.BODY_LUMINOUS_TISSUE);
    }
}
