package org.cneko.justarod.body;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.cneko.justarod.block.JRBlocks;
import org.cneko.justarod.block.body.CapillaryNetworkBlock;
import org.cneko.justarod.block.body.EpiglottisBlock;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 玩家宿主体内「呼吸系统与双肺」3D 解剖结构生成器（共享口腔入口）：
 * <ul>
 *   <li>从咽喉南侧壁（x = -56, z = +3..+5, y = 93）分叉，由动态会厌软骨阀（Epiglottis）分隔消化道与呼吸道；</li>
 *   <li>经喉腔与成对真声带（Vocal Cords）进入带 C 形透明软骨环（后壁为平滑肌与纤毛上皮）的气管；</li>
 *   <li>在气管隆突（Carina）处按真实人体解剖不对称分叉：
 *     <ul>
 *       <li>右主支气管：更短、更粗、走形更陡直 → 分出右肺上叶、中叶、下叶（三叶）；</li>
 *       <li>左主支气管：更长、更细、走形更平缓 → 绕开心切迹（Cardiac Notch / 心包搏动视窗）分出左肺上叶、下叶（二叶）；</li>
 *     </ul>
 *   </li>
 *   <li>各肺叶末端构成海绵状肺泡囊腔（肺泡上皮膜 + 可动态变色的肺毛细血管网），双肺下叶坐落于穹窿状膈肌之上。</li>
 * </ul>
 * 空间严格位于槽位西南象限 x ∈ [-126, -46], z ∈ [+3, +108], y ∈ [75, 101]，与口腔/食道/胃/小肠/南侧盆腔生殖道零重叠。
 */
public final class PlayerBodyLungs {
    // 咽喉分叉与会厌坐标（紧邻咽喉 x = -56, z = 0, floor = 93）
    public static final int JUNCTION_X = PlayerBodyAnatomy.PHARYNX_START_X; // -56
    public static final int JUNCTION_FLOOR_Y = PlayerBodyAnatomy.MOUTH_FLOOR_Y - 1; // 93
    public static final int EPIGLOTTIS_Z = 4;
    public static final int LARYNX_Z = 10;
    public static final int VOCAL_CORD_Z = 10;

    // 气管隆突（Carina）坐标
    public static final int CARINA_X = -86;
    public static final int CARINA_Y = 84;
    public static final int CARINA_Z = 40;

    // 心切迹（Cardiac Notch）心包壁搏动视窗坐标（左肺内侧）
    public static final int CARDIAC_WALL_X = -96;
    public static final int CARDIAC_WALL_Y = 85;
    public static final int CARDIAC_WALL_Z = 63;

    // 呼吸区边界（用于快速空间判定，与生殖道 x ∈ [-38, 38] 及消化道完全分离）
    public static final int REGION_MIN_X = -128;
    public static final int REGION_MAX_X = -44;
    public static final int REGION_MIN_Z = 4;
    public static final int REGION_MAX_Z = 110;

    public enum Zone {
        EPIGLOTTIS("会厌 · 喉口"),
        LARYNX("喉腔 · 真声带"),
        TRACHEA("气管 · C形软骨环"),
        CARINA("气管隆突"),
        RIGHT_MAIN_BRONCHUS("右主支气管(粗短陡)"),
        LEFT_MAIN_BRONCHUS("左主支气管(细长缓)"),
        RIGHT_SUPERIOR_LOBE("右肺上叶 · 肺泡囊"),
        RIGHT_MIDDLE_LOBE("右肺中叶 · 肺泡囊"),
        RIGHT_INFERIOR_LOBE("右肺下叶 · 膈穹窿"),
        LEFT_SUPERIOR_LOBE("左肺上叶 · 肺泡囊"),
        CARDIAC_NOTCH("左肺心切迹 · 心包视窗"),
        LEFT_INFERIOR_LOBE("左肺下叶 · 膈穹窿");

        public final String label;

        Zone(String label) {
            this.label = label;
        }

        public boolean isAlveolar() {
            return this == RIGHT_SUPERIOR_LOBE || this == RIGHT_MIDDLE_LOBE || this == RIGHT_INFERIOR_LOBE
                    || this == LEFT_SUPERIOR_LOBE || this == LEFT_INFERIOR_LOBE;
        }

        public boolean isConductingAirway() {
            return this == EPIGLOTTIS || this == LARYNX || this == TRACHEA
                    || this == CARINA || this == RIGHT_MAIN_BRONCHUS || this == LEFT_MAIN_BRONCHUS;
        }
    }

    /** 气道折线段（用于三维管道雕刻与呼吸气流向量计算） */
    public record AirwaySegment(int x0, int y0, int z0, int x1, int y1, int z1,
                                int innerRadius, int roofHeight, boolean cartilageRings, boolean isTrachea) {
        public double length() {
            return Math.sqrt(Mth.square(x1 - x0) + Mth.square(y1 - y0) + Mth.square(z1 - z0));
        }

        /** 从近端（咽喉）指向远端（肺泡）的单位方向向量（吸气方向） */
        public Vec3 inhaleDir() {
            Vec3 v = new Vec3(x1 - x0, y1 - y0, z1 - z0);
            double len = v.length();
            return len < 1e-4 ? new Vec3(0, 0, 1) : v.scale(1.0 / len);
        }

        public double horizontalProgress(double x, double z) {
            double dx = x1 - x0;
            double dz = z1 - z0;
            double denom = dx * dx + dz * dz;
            if (denom < 1e-4) return 0;
            return Mth.clamp(((x - x0) * dx + (z - z0) * dz) / denom, 0.0, 1.0);
        }

        public double horizontalDistSq(double x, double z) {
            double t = horizontalProgress(x, z);
            double px = Mth.lerp(t, x0, x1);
            double pz = Mth.lerp(t, z0, z1);
            return Mth.square(x - px) + Mth.square(z - pz);
        }
    }

    /** 肺叶肺泡囊主腔描述 */
    public record LobeChamber(Zone zone, int cx, int floorY, int cz, int radius, int roofHeight, boolean hasDiaphragm) {
        public boolean contains(double relX, double relZ) {
            return Mth.square(relX - cx) + Mth.square(relZ - cz) <= Mth.square(radius + 1.5);
        }
    }

    // 全部导气部管道段：喉口 → 喉腔 → 气管 → 气管隆突 → 左右主支气管 → 5 条叶支气管
    public static final List<AirwaySegment> AIRWAYS = List.of(
            // 0. 喉口（z = 7）→ 喉腔（含成对声带），壳层严格在 z >= 4，不侵入咽喉主通廊
            new AirwaySegment(JUNCTION_X, JUNCTION_FLOOR_Y, 7, JUNCTION_X, 91, 14, 2, 4, false, false),
            // 1. 气管主干（带 C 形透明软骨环，平缓向西南下降至气管隆突）
            new AirwaySegment(JUNCTION_X, 91, 14, CARINA_X, CARINA_Y, CARINA_Z, 3, 5, true, true),

            // 2. 右主支气管（短、粗、陡：17 格降 4 格，内径 3）
            new AirwaySegment(CARINA_X, CARINA_Y, CARINA_Z, -74, 80, 52, 3, 5, true, false),
            // 3. 右肺上叶支气管
            new AirwaySegment(-74, 80, 52, -58, 84, 54, 2, 4, false, false),
            // 4. 右肺中叶支气管
            new AirwaySegment(-74, 80, 52, -62, 80, 72, 2, 4, false, false),
            // 5. 右肺下叶支气管（先向南经肺门延伸再入下叶）
            new AirwaySegment(-74, 80, 52, -70, 79, 76, 2, 4, false, false),
            new AirwaySegment(-70, 79, 76, -60, 78, 92, 2, 4, false, false),

            // 6. 左主支气管（长、细、缓：25 格仅降 2 格，内径 2，绕开心切迹）
            new AirwaySegment(CARINA_X, CARINA_Y, CARINA_Z, -104, 82, 58, 2, 4, true, false),
            // 7. 左肺上叶支气管
            new AirwaySegment(-104, 82, 58, -112, 84, 62, 2, 4, false, false),
            // 8. 左肺心切迹观察短廊（连接左肺门/左肺上叶至心包搏动视窗）
            new AirwaySegment(-104, 82, 58, CARDIAC_WALL_X - 2, 83, CARDIAC_WALL_Z, 2, 4, false, false),
            // 9. 左肺下叶支气管
            new AirwaySegment(-104, 82, 58, -108, 80, 78, 2, 4, false, false),
            new AirwaySegment(-108, 80, 78, -112, 78, 92, 2, 4, false, false)
    );

    // 真实人体「右三叶 + 左二叶」五大肺叶肺泡囊主腔
    public static final List<LobeChamber> LOBES = List.of(
            new LobeChamber(Zone.RIGHT_SUPERIOR_LOBE, -56, 84, 54, 6, 7, false),
            new LobeChamber(Zone.RIGHT_MIDDLE_LOBE, -56, 80, 74, 6, 7, false),
            new LobeChamber(Zone.RIGHT_INFERIOR_LOBE, -58, 78, 95, 8, 8, true),
            new LobeChamber(Zone.LEFT_SUPERIOR_LOBE, -114, 84, 62, 7, 7, false),
            new LobeChamber(Zone.LEFT_INFERIOR_LOBE, -112, 78, 95, 8, 8, true)
    );

    private PlayerBodyLungs() { }

    public static boolean isInRespiratoryRegion(long slot, double x, double z) {
        double dx = x - BodyRegionData.centerX(slot);
        double dz = z - BodyRegionData.centerZ(slot);
        return dx >= REGION_MIN_X && dx <= REGION_MAX_X && dz >= REGION_MIN_Z && dz <= REGION_MAX_Z;
    }

    public static Zone zoneAt(long slot, double x, double z) {
        double dx = x - BodyRegionData.centerX(slot);
        double dz = z - BodyRegionData.centerZ(slot);
        if (dz <= 7.5 && Math.abs(dx - JUNCTION_X) <= 4) return Zone.EPIGLOTTIS;
        if (dz <= 15.5 && Math.abs(dx - JUNCTION_X) <= 5) return Zone.LARYNX;
        if (Mth.square(dx - CARINA_X) + Mth.square(dz - CARINA_Z) <= 25.0) return Zone.CARINA;
        if (Mth.square(dx - (CARDIAC_WALL_X - 2)) + Mth.square(dz - CARDIAC_WALL_Z) <= 25.0) return Zone.CARDIAC_NOTCH;
        for (LobeChamber lobe : LOBES) {
            if (lobe.contains(dx, dz)) return lobe.zone();
        }
        if (dz < CARINA_Z) return Zone.TRACHEA;
        if (dx > CARINA_X) {
            if (dz < 64) return Zone.RIGHT_MAIN_BRONCHUS;
            if (dz < 83) return Zone.RIGHT_MIDDLE_LOBE;
            return Zone.RIGHT_INFERIOR_LOBE;
        } else {
            if (dz < 66 && dx > -106) return Zone.LEFT_MAIN_BRONCHUS;
            if (dz < 78) return Zone.LEFT_SUPERIOR_LOBE;
            return Zone.LEFT_INFERIOR_LOBE;
        }
    }

    /** 寻找访客当前所在最近的气道段，返回其吸气方向单位向量（咽喉 → 肺泡） */
    public static Vec3 airflowInhaleDirection(long slot, double x, double z) {
        double dx = x - BodyRegionData.centerX(slot);
        double dz = z - BodyRegionData.centerZ(slot);
        AirwaySegment best = AIRWAYS.get(1);
        double bestDist = Double.POSITIVE_INFINITY;
        for (AirwaySegment seg : AIRWAYS) {
            double d = seg.horizontalDistSq(dx, dz);
            if (d < bestDist) {
                bestDist = d;
                best = seg;
            }
        }
        return best.inhaleDir();
    }

    public static BlockPos epiglottisCenter(long slot) {
        return new BlockPos(BodyRegionData.centerX(slot) + JUNCTION_X,
                JUNCTION_FLOOR_Y + 2,
                BodyRegionData.centerZ(slot) + EPIGLOTTIS_Z);
    }

    public static AABB epiglottisOpening(long slot) {
        BlockPos c = epiglottisCenter(slot);
        return AABB.encapsulatingFullBlocks(c.offset(-1, -1, 0), c.offset(1, 1, 0));
    }

    public static boolean isEpiglottisOpening(long slot, BlockPos pos) {
        return epiglottisOpening(slot).contains(pos.getCenter());
    }

    public static BlockPos carinaPos(long slot) {
        return new BlockPos(BodyRegionData.centerX(slot) + CARINA_X,
                CARINA_Y + 1,
                BodyRegionData.centerZ(slot) + CARINA_Z);
    }

    public static BlockPos cardiacWindowPos(long slot) {
        return new BlockPos(BodyRegionData.centerX(slot) + CARDIAC_WALL_X,
                CARDIAC_WALL_Y,
                BodyRegionData.centerZ(slot) + CARDIAC_WALL_Z);
    }

    public static List<BlockPos> vocalCordPositions(long slot) {
        int cx = BodyRegionData.centerX(slot);
        int cz = BodyRegionData.centerZ(slot);
        int floor = 92;
        return List.of(
                new BlockPos(cx + JUNCTION_X - 1, floor + 1, cz + VOCAL_CORD_Z),
                new BlockPos(cx + JUNCTION_X - 1, floor + 2, cz + VOCAL_CORD_Z),
                new BlockPos(cx + JUNCTION_X + 1, floor + 1, cz + VOCAL_CORD_Z),
                new BlockPos(cx + JUNCTION_X + 1, floor + 2, cz + VOCAL_CORD_Z)
        );
    }

    /** 列出所有肺叶内壁上可动态更新血氧色泽（OXYGENATED 0..3）的毛细血管网候选方块位置 */
    public static List<BlockPos> capillarySamplePositions(long slot) {
        int cx = BodyRegionData.centerX(slot);
        int cz = BodyRegionData.centerZ(slot);
        List<BlockPos> result = new ArrayList<>();
        for (LobeChamber lobe : LOBES) {
            int r = lobe.radius();
            int outerR = r + 1;
            for (int dx = -outerR; dx <= outerR; dx++) {
                for (int dz = -outerR; dz <= outerR; dz++) {
                    double dist = Math.hypot(dx, dz);
                    if (dist < r - 0.45 || dist > r + 0.85) continue;
                    double domeRatio = Mth.clamp(1.0 - Mth.square(dist / (outerR + 0.6)), 0.0, 1.0);
                    int topY = Math.max(3, (int) Math.round(lobe.roofHeight() * Math.sqrt(domeRatio)) + 1);
                    for (int dy = 1; dy < topY; dy++) {
                        if (isCapillaryVein(lobe.cx() + dx, lobe.floorY() + dy, lobe.cz() + dz)) {
                            result.add(new BlockPos(cx + lobe.cx() + dx, lobe.floorY() + dy, cz + lobe.cz() + dz));
                        }
                    }
                }
            }
        }
        return result;
    }

    /**
     * 安全按需构建完整呼吸系统与双肺（兼容老存档）：
     * 仅允许覆盖空气、咽喉分叉处原本的咽壁肌肉、或已有呼吸系统方块，绝不破坏玩家自建方块！
     */
    public static boolean build(ServerLevel level, long slot) {
        int cx = BodyRegionData.centerX(slot);
        int cz = BodyRegionData.centerZ(slot);
        Map<BlockPos, BlockState> plan = new LinkedHashMap<>();

        // ===== 第一遍：构建全部组织外壁壳层 =====
        for (AirwaySegment seg : AIRWAYS) {
            buildAirwayShell(plan, cx, cz, seg);
        }
        // 气管隆突分叉室壳层
        buildChamberShell(plan, cx, cz, CARINA_X, CARINA_Y, CARINA_Z, 5, 6, false, true);
        // 五大肺叶肺泡囊壳层（附带次级葡萄状小肺泡膨出）
        for (LobeChamber lobe : LOBES) {
            buildChamberShell(plan, cx, cz, lobe.cx(), lobe.floorY(), lobe.cz(),
                    lobe.radius(), lobe.roofHeight(), lobe.hasDiaphragm(), false);
            buildAlveolarSubSacsShell(plan, cx, cz, lobe);
        }
        // 左肺心切迹心包壁视窗外层
        buildCardiacNotchShell(plan, cx, cz);

        // ===== 第二遍：雕刻所有连通气道与肺泡内腔（保证全线 100% 互通无阻挡） =====
        for (AirwaySegment seg : AIRWAYS) {
            carveAirwayLumen(plan, cx, cz, seg);
        }
        carveChamberLumen(plan, cx, cz, CARINA_X, CARINA_Y, CARINA_Z, 4, 5, false, true);
        for (LobeChamber lobe : LOBES) {
            carveChamberLumen(plan, cx, cz, lobe.cx(), lobe.floorY(), lobe.cz(),
                    lobe.radius() - 1, lobe.roofHeight() - 1, lobe.hasDiaphragm(), false);
            carveAlveolarSubSacsLumen(plan, cx, cz, lobe);
        }
        carveCardiacNotchWindow(plan, cx, cz);

        // ===== 第三遍：雕刻咽喉南壁分叉入口并安装特征解剖器官 =====
        carvePharynxEntranceAndFeatures(plan, cx, cz);

        // 安全碰撞检测：不得覆盖非呼吸系统的玩家自建方块
        for (var entry : plan.entrySet()) {
            BlockPos pos = entry.getKey();
            BlockState current = level.getBlockState(pos);
            if (current.isAir() || isRespiratoryBlock(current)) continue;
            // 仅在咽喉南壁分叉过渡区（x ∈ [-59, -53], z ∈ [2, 6]）允许替换原本的咽部肌肉/口腔黏膜/牙釉质/暖光组织
            int relX = pos.getX() - cx;
            int relZ = pos.getZ() - cz;
            boolean inPharynxJunction = relX >= JUNCTION_X - 3 && relX <= JUNCTION_X + 3
                    && relZ >= 2 && relZ <= 6
                    && (current.is(JRBlocks.BODY_PHARYNGEAL_MUSCLE)
                    || current.is(JRBlocks.BODY_ORAL_MUCOSA)
                    || current.is(JRBlocks.BODY_ENAMEL)
                    || current.is(JRBlocks.BODY_LUMINOUS_TISSUE));
            if (!inPharynxJunction) {
                return false;
            }
        }

        for (var entry : plan.entrySet()) {
            level.setBlock(entry.getKey(), entry.getValue(), Block.UPDATE_CLIENTS);
        }
        return true;
    }

    private static void buildAirwayShell(Map<BlockPos, BlockState> plan, int cx, int cz, AirwaySegment seg) {
        int steps = Math.max(4, (int) Math.ceil(seg.length() * 2.2));
        int outerR = seg.innerRadius() + 1;
        int roof = seg.roofHeight() + 1;
        for (int i = 0; i <= steps; i++) {
            double t = i / (double) steps;
            int mx = (int) Math.round(Mth.lerp(t, seg.x0(), seg.x1()));
            int my = (int) Math.round(Mth.lerp(t, seg.y0(), seg.y1()));
            int mz = (int) Math.round(Mth.lerp(t, seg.z0(), seg.z1()));
            double arcDist = t * seg.length();
            boolean ring = seg.cartilageRings() && (((int) Math.round(arcDist)) % 3 == 0);

            for (int dx = -outerR; dx <= outerR; dx++) {
                for (int dz = -outerR; dz <= outerR; dz++) {
                    double hDist = Math.hypot(dx, dz);
                    if (hDist > outerR + 0.45) continue;
                    for (int dy = -1; dy <= roof; dy++) {
                        // 真实解剖：气管软骨呈 C 形包绕两侧与顶壁，后壁/底部为软肌与纤毛黏膜
                        boolean cRingPos = ring && dy >= 1 && (hDist >= seg.innerRadius() - 0.1 || dy >= seg.roofHeight());
                        Block block = cRingPos ? JRBlocks.BODY_TRACHEAL_CARTILAGE : JRBlocks.BODY_BRONCHIAL_MUCOSA;
                        plan.put(new BlockPos(cx + mx + dx, my + dy, cz + mz + dz), block.defaultBlockState());
                    }
                }
            }
        }
    }

    private static void carveAirwayLumen(Map<BlockPos, BlockState> plan, int cx, int cz, AirwaySegment seg) {
        int steps = Math.max(4, (int) Math.ceil(seg.length() * 2.4));
        int r = seg.innerRadius();
        for (int i = 0; i <= steps; i++) {
            double t = i / (double) steps;
            int mx = (int) Math.round(Mth.lerp(t, seg.x0(), seg.x1()));
            int my = (int) Math.round(Mth.lerp(t, seg.y0(), seg.y1()));
            int mz = (int) Math.round(Mth.lerp(t, seg.z0(), seg.z1()));
            int stepIndex = (int) Math.round(t * seg.length());
            boolean roofLight = stepIndex % 5 == 0;

            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    double hDist = Math.hypot(dx, dz);
                    if (hDist > r - 0.15) continue;
                    // 底部地面铺设呼吸道纤毛上皮（黏液纤毛清除梯），中心隔段嵌入暖光引导
                    Block floorBlock = (dx == 0 && dz == 0 && stepIndex % 6 == 0)
                            ? JRBlocks.BODY_LUMINOUS_TISSUE
                            : JRBlocks.BODY_RESPIRATORY_CILIA;
                    plan.put(new BlockPos(cx + mx + dx, my, cz + mz + dz), floorBlock.defaultBlockState());

                    int localRoof = seg.roofHeight() - (hDist > r - 1.1 ? 1 : 0);
                    for (int dy = 1; dy <= localRoof; dy++) {
                        plan.put(new BlockPos(cx + mx + dx, my + dy, cz + mz + dz), Blocks.AIR.defaultBlockState());
                    }
                    if (roofLight && dx == 0 && dz == 0) {
                        plan.put(new BlockPos(cx + mx, my + localRoof + 1, cz + mz),
                                JRBlocks.BODY_LUMINOUS_TISSUE.defaultBlockState());
                    }
                }
            }
        }
    }

    private static void buildChamberShell(Map<BlockPos, BlockState> plan, int cx, int cz,
                                          int lx, int floorY, int lz, int radius, int roofHeight,
                                          boolean hasDiaphragm, boolean isCarina) {
        int outerR = radius + 1;
        for (int dx = -outerR; dx <= outerR; dx++) {
            for (int dz = -outerR; dz <= outerR; dz++) {
                double dist = Math.hypot(dx, dz);
                if (dist > outerR + 0.4) continue;
                double domeRatio = Mth.clamp(1.0 - Mth.square(dist / (outerR + 0.6)), 0.0, 1.0);
                int topY = Math.max(3, (int) Math.round(roofHeight * Math.sqrt(domeRatio)) + 1);
                for (int dy = -1; dy <= topY; dy++) {
                    int rx = lx + dx;
                    int ry = floorY + dy;
                    int rz = lz + dz;
                    BlockState state;
                    if (isCarina) {
                        boolean cartilage = dy >= 1 && (dist >= radius - 0.5 || (dx == 0 && dz > 0 && dy <= 2));
                        state = (cartilage ? JRBlocks.BODY_TRACHEAL_CARTILAGE : JRBlocks.BODY_BRONCHIAL_MUCOSA).defaultBlockState();
                    } else if (hasDiaphragm && dy <= 0) {
                        state = JRBlocks.BODY_DIAPHRAGM.defaultBlockState();
                    } else if (dist >= radius - 0.45 || dy >= topY - 1) {
                        // 肺泡内壁交织肺毛细血管网与海绵状肺泡上皮膜
                        if (dy >= 1 && dy < topY && isCapillaryVein(rx, ry, rz)) {
                            state = JRBlocks.BODY_CAPILLARY_NETWORK.defaultBlockState()
                                    .setValue(CapillaryNetworkBlock.OXYGENATED, 3);
                        } else if (dist >= outerR - 0.15) {
                            state = JRBlocks.BODY_BRONCHIAL_MUCOSA.defaultBlockState();
                        } else {
                            state = JRBlocks.BODY_ALVEOLAR_MEMBRANE.defaultBlockState();
                        }
                    } else {
                        state = JRBlocks.BODY_ALVEOLAR_MEMBRANE.defaultBlockState();
                    }
                    plan.put(new BlockPos(cx + rx, ry, cz + rz), state);
                }
            }
        }
    }

    private static void carveChamberLumen(Map<BlockPos, BlockState> plan, int cx, int cz,
                                          int lx, int floorY, int lz, int innerRadius, int roofHeight,
                                          boolean hasDiaphragm, boolean isCarina) {
        for (int dx = -innerRadius; dx <= innerRadius; dx++) {
            for (int dz = -innerRadius; dz <= innerRadius; dz++) {
                double dist = Math.hypot(dx, dz);
                if (dist > innerRadius + 0.25) continue;
                double domeRatio = Mth.clamp(1.0 - Mth.square(dist / (innerRadius + 1.2)), 0.0, 1.0);
                int clearH = Math.max(3, (int) Math.round(roofHeight * Math.sqrt(domeRatio)));

                Block floorBlock;
                if (isCarina) {
                    floorBlock = (dx == 0 && dz == 0) ? JRBlocks.BODY_LUMINOUS_TISSUE : JRBlocks.BODY_RESPIRATORY_CILIA;
                } else if (hasDiaphragm) {
                    // 下叶坐落于呼吸膈肌穹窿之上
                    floorBlock = (dx == 0 && dz == 0) ? JRBlocks.BODY_LUMINOUS_TISSUE : JRBlocks.BODY_DIAPHRAGM;
                } else {
                    floorBlock = (dx == 0 && dz == 0) ? JRBlocks.BODY_LUMINOUS_TISSUE : JRBlocks.BODY_ALVEOLAR_MEMBRANE;
                }
                plan.put(new BlockPos(cx + lx + dx, floorY, cz + lz + dz), floorBlock.defaultBlockState());

                for (int dy = 1; dy <= clearH; dy++) {
                    plan.put(new BlockPos(cx + lx + dx, floorY + dy, cz + lz + dz), Blocks.AIR.defaultBlockState());
                }
                // 顶部穹窿中心发光体
                if (dx == 0 && dz == 0) {
                    plan.put(new BlockPos(cx + lx, floorY + clearH + 1, cz + lz),
                            JRBlocks.BODY_LUMINOUS_TISSUE.defaultBlockState());
                }
            }
        }
        // 气管隆突（Carina）南侧分叉脊：在中央分叉处保留醒目的半高软骨嵴（不挡路，视觉辨识度极高）
        if (isCarina) {
            plan.put(new BlockPos(cx + lx, floorY + 1, cz + lz + 3),
                    JRBlocks.BODY_TRACHEAL_CARTILAGE.defaultBlockState());
            plan.put(new BlockPos(cx + lx, floorY + 2, cz + lz + 3),
                    JRBlocks.BODY_LUMINOUS_TISSUE.defaultBlockState());
        }
    }

    /** 在每个肺叶外缘雕出 3 个葡萄串状次级肺泡囊壁龛，增强海绵状肺实质的真实视觉层次 */
    private static void buildAlveolarSubSacsShell(Map<BlockPos, BlockState> plan, int cx, int cz, LobeChamber lobe) {
        int[][] offsets = subSacOffsets(lobe);
        for (int[] off : offsets) {
            buildChamberShell(plan, cx, cz, lobe.cx() + off[0], lobe.floorY(), lobe.cz() + off[1],
                    3, 4, lobe.hasDiaphragm(), false);
        }
    }

    private static void carveAlveolarSubSacsLumen(Map<BlockPos, BlockState> plan, int cx, int cz, LobeChamber lobe) {
        int[][] offsets = subSacOffsets(lobe);
        for (int[] off : offsets) {
            carveChamberLumen(plan, cx, cz, lobe.cx() + off[0], lobe.floorY(), lobe.cz() + off[1],
                    2, 3, lobe.hasDiaphragm(), false);
        }
    }

    private static int[][] subSacOffsets(LobeChamber lobe) {
        int d = lobe.radius() - 1;
        boolean isRight = lobe.cx() > CARINA_X;
        int outward = isRight ? 1 : -1;
        return new int[][] {
                { outward * d, 0 },
                { outward * (d - 1), d - 1 },
                { 0, d }
        };
    }

    /** 左肺内侧「心切迹（Cardiac Notch）」：紧贴心脏纵隔的弧形凹壁与搏动心包暖光视窗 */
    private static void buildCardiacNotchShell(Map<BlockPos, BlockState> plan, int cx, int cz) {
        for (int dx = -4; dx <= 2; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                for (int dy = -2; dy <= 5; dy++) {
                    BlockPos pos = new BlockPos(cx + CARDIAC_WALL_X + dx, CARDIAC_WALL_Y - 2 + dy, cz + CARDIAC_WALL_Z + dz);
                    // 东侧（x >= CARDIAC_WALL_X）为脉动心包心肌壁，呈现深红心肌与搏动暖光交织
                    if (dx >= 0) {
                        boolean pulse = Math.abs(dz) <= 2 && dy >= 1 && dy <= 3 && ((dz + dy) % 2 == 0);
                        plan.put(pos, (pulse ? JRBlocks.BODY_LUMINOUS_TISSUE : JRBlocks.BODY_MYOMETRIUM).defaultBlockState());
                    } else {
                        plan.put(pos, JRBlocks.BODY_ALVEOLAR_MEMBRANE.defaultBlockState());
                    }
                }
            }
        }
    }

    private static void carveCardiacNotchWindow(Map<BlockPos, BlockState> plan, int cx, int cz) {
        int floor = CARDIAC_WALL_Y - 2; // 83
        for (int dx = -3; dx <= -1; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                plan.put(new BlockPos(cx + CARDIAC_WALL_X + dx, floor, cz + CARDIAC_WALL_Z + dz),
                        JRBlocks.BODY_ALVEOLAR_MEMBRANE.defaultBlockState());
                for (int dy = 1; dy <= 4; dy++) {
                    plan.put(new BlockPos(cx + CARDIAC_WALL_X + dx, floor + dy, cz + CARDIAC_WALL_Z + dz),
                            Blocks.AIR.defaultBlockState());
                }
            }
        }
    }

    /** 精细雕通咽喉南侧壁入口、安放会厌动态闸门与成对真声带 */
    private static void carvePharynxEntranceAndFeatures(Map<BlockPos, BlockState> plan, int cx, int cz) {
        // 1. 咽喉南边缘（z = +2）放置一枚柔和导引暖光，提醒访客南侧可进入气管与肺部（绝不触碰 z <= 1 的消化道中线）
        plan.put(new BlockPos(cx + JUNCTION_X, JUNCTION_FLOOR_Y, cz + 2),
                JRBlocks.BODY_LUMINOUS_TISSUE.defaultBlockState());

        // 2. 咽喉南壁分叉通道（z = +3..+7，净宽 3 格 x ∈ [-57, -55]，净高 3 格 y ∈ [94, 96]）
        for (int dx = -1; dx <= 1; dx++) {
            int wx = cx + JUNCTION_X + dx;
            for (int z = 3; z <= 7; z++) {
                int wz = cz + z;
                Block floor = (dx == 0 && (z == 3 || z == 5))
                        ? JRBlocks.BODY_LUMINOUS_TISSUE
                        : JRBlocks.BODY_BRONCHIAL_MUCOSA;
                plan.put(new BlockPos(wx, JUNCTION_FLOOR_Y, wz), floor.defaultBlockState());
                for (int y = JUNCTION_FLOOR_Y + 1; y <= JUNCTION_FLOOR_Y + 3; y++) {
                    plan.put(new BlockPos(wx, y, wz), Blocks.AIR.defaultBlockState());
                }
                plan.put(new BlockPos(wx, JUNCTION_FLOOR_Y + 4, wz),
                        (dx == 0 && z == 4 ? JRBlocks.BODY_LUMINOUS_TISSUE : JRBlocks.BODY_BRONCHIAL_MUCOSA).defaultBlockState());
            }
        }
        // 咽喉分叉侧柱（z = 4..7, dx = ±2）严密包裹防止漏空
        for (int side : new int[] { -2, 2 }) {
            for (int z = 4; z <= 7; z++) {
                for (int y = JUNCTION_FLOOR_Y; y <= JUNCTION_FLOOR_Y + 4; y++) {
                    plan.put(new BlockPos(cx + JUNCTION_X + side, y, cz + z),
                            JRBlocks.BODY_BRONCHIAL_MUCOSA.defaultBlockState());
                }
            }
        }

        // 3. 安装动态会厌软骨阀（默认 OPEN = true 保持呼吸畅通，宿主进食瞬间自动闭合）
        BlockState openEpiglottis = JRBlocks.BODY_EPIGLOTTIS.defaultBlockState()
                .setValue(EpiglottisBlock.OPEN, true)
                .setValue(EpiglottisBlock.AXIS, Direction.Axis.Z);
        for (int dx = -1; dx <= 1; dx++) {
            for (int y = JUNCTION_FLOOR_Y + 1; y <= JUNCTION_FLOOR_Y + 3; y++) {
                plan.put(new BlockPos(cx + JUNCTION_X + dx, y, cz + EPIGLOTTIS_Z), openEpiglottis);
            }
        }

        // 4. 在喉腔两侧安放成对真声带（True Vocal Folds），中间留出可通行的声门裂（Glottis）
        int larynxFloor = 92;
        for (int z = VOCAL_CORD_Z - 1; z <= VOCAL_CORD_Z + 1; z++) {
            plan.put(new BlockPos(cx + JUNCTION_X, larynxFloor, cz + z), JRBlocks.BODY_RESPIRATORY_CILIA.defaultBlockState());
            for (int dy = 1; dy <= 3; dy++) {
                plan.put(new BlockPos(cx + JUNCTION_X, larynxFloor + dy, cz + z), Blocks.AIR.defaultBlockState());
            }
        }
        BlockState vocalCord = JRBlocks.BODY_VOCAL_CORD.defaultBlockState();
        for (int side : new int[] { -1, 1 }) {
            plan.put(new BlockPos(cx + JUNCTION_X + side, larynxFloor + 1, cz + VOCAL_CORD_Z), vocalCord);
            plan.put(new BlockPos(cx + JUNCTION_X + side, larynxFloor + 2, cz + VOCAL_CORD_Z), vocalCord);
        }
    }

    private static boolean isCapillaryVein(int rx, int ry, int rz) {
        return Math.floorMod(rx * 3 + ry * 5 + rz * 2, 7) == 0
                || Math.floorMod(rx - ry * 2 + rz * 3, 11) == 0;
    }

    public static boolean isRespiratoryBlock(BlockState state) {
        return state.is(JRBlocks.BODY_EPIGLOTTIS)
                || state.is(JRBlocks.BODY_TRACHEAL_CARTILAGE)
                || state.is(JRBlocks.BODY_BRONCHIAL_MUCOSA)
                || state.is(JRBlocks.BODY_VOCAL_CORD)
                || state.is(JRBlocks.BODY_RESPIRATORY_CILIA)
                || state.is(JRBlocks.BODY_ALVEOLAR_MEMBRANE)
                || state.is(JRBlocks.BODY_CAPILLARY_NETWORK)
                || state.is(JRBlocks.BODY_DIAPHRAGM)
                || state.is(JRBlocks.BODY_LUMINOUS_TISSUE)
                || state.is(JRBlocks.BODY_MYOMETRIUM);
    }
}
