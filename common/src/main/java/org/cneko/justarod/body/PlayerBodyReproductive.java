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
import org.cneko.justarod.block.body.CervixBlock;
import org.cneko.justarod.block.body.ElasticMucosaBlock;
import org.cneko.justarod.block.body.SecretionGlandBlock;
import org.cneko.justarod.block.body.SensitiveSpotBlock;
import org.cneko.justarod.entity.Pregnant;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 玩家宿主体内南侧盆腔「弹性活体」解剖区域：
 * - 极度紧致的弹性皱襞阴道腔（左右与头顶全铺 ElasticMucosaBlock，平时几乎合拢成紧致软缝，挤入时实时撑开、身后缓缓回弹闭合）
 * - 略微敞开的杯状前后穹窿（前穹窿 A 点）→ 动态子宫颈 → 紧凑会呼吸的弹性倒梨形子宫腔 → 左右输卵管与卵巢视窗
 * 位于槽位南侧 z ∈ [34, 88]，与北侧消化道完全隔离。
 */
public final class PlayerBodyReproductive {
    public static final int REGION_MIN_Z = 28;
    public static final int VALVE_X = 0;
    public static final int VALVE_Z = 36;
    public static final int ENTRY_X = 0;
    public static final int ENTRY_Z = 37;
    public static final int BARTHOLIN_Z = 38;
    public static final int G_SPOT_Z = 43;
    public static final int FORNIX_START_Z = 51;
    public static final int A_SPOT_Z = 53;
    public static final int CERVIX_Z = 57;
    public static final int CERVIX_FLOOR_Y = BodyWorld.FLOOR_Y + 1;
    public static final int UTERUS_START_Z = 59;
    public static final int UTERUS_CENTER_Z = 68;
    public static final int FUNDUS_SPOT_Z = 75;
    public static final int UTERUS_END_Z = 77;
    public static final int TUBE_CORNUA_Z = 70;
    public static final int TUBE_CORNUA_Y = BodyWorld.FLOOR_Y + 2;
    public static final int TUBE_LIGATION_ABS_X = 11;
    public static final int ECTOPIC_X = 19;
    public static final int ECTOPIC_Z = 77;
    public static final int OVARY_ABS_X = 24;
    public static final int OVARY_Z = 74;

    public static final int ELASTIC_MIN_Z = 37;
    public static final int ELASTIC_MAX_Z = 76;
    public static final int ELASTIC_SLICE_COUNT = ELASTIC_MAX_Z - ELASTIC_MIN_Z + 1;

    private record UterusProfile(int z, int innerRadius, int floorOff, int roofOff) { }

    /** 紧凑包裹、可随心跳呼吸与扩张的倒梨形子宫剖面 */
    private static final UterusProfile[] UTERUS_PROFILE = {
            new UterusProfile(59, 2, 1, 5),
            new UterusProfile(62, 4, 0, 6),
            new UterusProfile(66, 5, 0, 7),
            new UterusProfile(69, 5, 0, 7),
            new UterusProfile(73, 4, 0, 6),
            new UterusProfile(76, 2, 1, 5),
            new UterusProfile(77, 1, 1, 4),
    };

    private record TubeNode(int x, int z, int yOff, int radius) { }

    /** 右侧输卵管中心线（左侧按 X 轴镜像）：紧贴紧凑子宫角分叉出去 */
    private static final TubeNode[] RIGHT_TUBE = {
            new TubeNode(5, 70, 2, 2),
            new TubeNode(11, 71, 2, 2),
            new TubeNode(16, 75, 2, 3),
            new TubeNode(20, 77, 2, 3),
            new TubeNode(23, 74, 2, 4),
    };

    private PlayerBodyReproductive() { }

    public enum Zone {
        VESTIBULE("前庭与阴道口"),
        VAGINA("紧致阴道腔"),
        FORNIX("阴道穹窿"),
        CERVIX("子宫颈"),
        UTERUS("呼吸子宫腔"),
        LEFT_TUBE("左侧输卵管"),
        RIGHT_TUBE("右侧输卵管"),
        LEFT_OVARY("左侧卵巢视窗"),
        RIGHT_OVARY("右侧卵巢视窗");

        public final String label;

        Zone(String label) {
            this.label = label;
        }
    }

    public enum SensitiveKind {
        G_SPOT("G点海绵体隆起"),
        A_SPOT("前穹窿 A 点"),
        FUNDUS("子宫底神经丛");

        public final String label;

        SensitiveKind(String label) {
            this.label = label;
        }
    }

    public static boolean isInReproductiveRegion(long slot, double x, double z) {
        int cx = BodyRegionData.centerX(slot);
        int cz = BodyRegionData.centerZ(slot);
        double dx = x - cx;
        double dz = z - cz;
        return dz >= REGION_MIN_Z && dz <= 104 && Math.abs(dx) <= 38;
    }

    public static Zone zoneAt(long slot, double x, double z) {
        double dx = x - BodyRegionData.centerX(slot);
        double dz = z - BodyRegionData.centerZ(slot);
        if (Math.abs(dx) >= 21 && dz >= 66) {
            return dx < 0 ? Zone.LEFT_OVARY : Zone.RIGHT_OVARY;
        }
        if (Math.abs(dx) >= 7 && dz >= 65) {
            return dx < 0 ? Zone.LEFT_TUBE : Zone.RIGHT_TUBE;
        }
        if (dz <= 38.5) return Zone.VESTIBULE;
        if (dz < FORNIX_START_Z) return Zone.VAGINA;
        if (dz < CERVIX_Z - 0.5) return Zone.FORNIX;
        if (dz <= CERVIX_Z + 1.5) return Zone.CERVIX;
        return Zone.UTERUS;
    }

    public static int canalFloorY(int localZ) {
        return BodyWorld.FLOOR_Y + (localZ >= 47 ? 1 : 0);
    }

    public static BlockPos valvePos(long slot) {
        return new BlockPos(BodyRegionData.centerX(slot) + VALVE_X, BodyWorld.FLOOR_Y, BodyRegionData.centerZ(slot) + VALVE_Z);
    }

    public static BlockPos cervixCenter(long slot) {
        return new BlockPos(BodyRegionData.centerX(slot), CERVIX_FLOOR_Y + 2, BodyRegionData.centerZ(slot) + CERVIX_Z);
    }

    public static AABB cervixOpening(long slot) {
        BlockPos c = cervixCenter(slot);
        return AABB.encapsulatingFullBlocks(c.offset(-1, -1, 0), c.offset(1, 1, 0));
    }

    public static boolean isCervixOpening(long slot, BlockPos pos) {
        return cervixOpening(slot).contains(pos.getCenter());
    }

    public static List<BlockPos> sensitiveSpotPositions(long slot) {
        int cx = BodyRegionData.centerX(slot);
        int cz = BodyRegionData.centerZ(slot);
        List<BlockPos> list = new ArrayList<>();
        // G 点海绵体前壁低垂隆起（紧贴头顶上方，挤过时触手可及！）
        for (int z = G_SPOT_Z - 1; z <= G_SPOT_Z + 1; z++) {
            list.add(new BlockPos(cx, canalFloorY(z) + 3, cz + z));
        }
        // A 点前穹窿深处敏感区（紧邻宫颈上方）
        for (int z = A_SPOT_Z - 1; z <= A_SPOT_Z + 1; z++) {
            list.add(new BlockPos(cx, canalFloorY(z) + 4, cz + z));
        }
        // 子宫底深处敏感核心
        list.add(new BlockPos(cx, BodyWorld.FLOOR_Y + 2, cz + FUNDUS_SPOT_Z));
        return list;
    }

    public static List<BlockPos> secretionGlandPositions(long slot) {
        int cx = BodyRegionData.centerX(slot);
        int cz = BodyRegionData.centerZ(slot);
        return List.of(
                // 入口两侧前庭大腺（Bartholin's glands，一进来就能看到左右发光腺口）
                new BlockPos(cx - 1, BodyWorld.FLOOR_Y + 2, cz + BARTHOLIN_Z),
                new BlockPos(cx + 1, BodyWorld.FLOOR_Y + 2, cz + BARTHOLIN_Z),
                // G 点两侧尿道旁腺（Skene's glands）
                new BlockPos(cx - 1, canalFloorY(G_SPOT_Z) + 3, cz + G_SPOT_Z),
                new BlockPos(cx + 1, canalFloorY(G_SPOT_Z) + 3, cz + G_SPOT_Z)
        );
    }

    public static SensitiveKind classifySensitiveSpot(long slot, BlockPos pos) {
        int dz = pos.getZ() - BodyRegionData.centerZ(slot);
        if (dz >= UTERUS_START_Z) return SensitiveKind.FUNDUS;
        if (dz >= FORNIX_START_Z) return SensitiveKind.A_SPOT;
        return SensitiveKind.G_SPOT;
    }

    /**
     * 安全按需构建紧凑弹性盆腔生殖道；若目标区域已有非生殖道玩家方块则拒绝覆盖。
     */
    public static boolean build(ServerLevel level, long slot, Pregnant hostState) {
        int cx = BodyRegionData.centerX(slot);
        int cz = BodyRegionData.centerZ(slot);
        Map<BlockPos, BlockState> plan = new LinkedHashMap<>();

        boolean hasUterus = hostState == null || hostState.hasUterus();
        boolean pregnant = hostState != null && hostState.isPregnant();
        boolean sterilized = hostState != null && hostState.isSterilization();

        buildTightElasticVagina(plan, cx, cz, hasUterus);
        if (hasUterus) {
            buildCervixChannel(plan, cx, cz);
            buildSnugElasticUterus(plan, cx, cz, pregnant);
            buildFallopianTube(plan, cx, cz, 1, sterilized);
            buildFallopianTube(plan, cx, cz, -1, sterilized);
        }

        for (var entry : plan.entrySet()) {
            BlockState current = level.getBlockState(entry.getKey());
            if (!current.isAir() && !isReproductiveBlock(current)) {
                return false;
            }
        }
        for (var entry : plan.entrySet()) {
            level.setBlock(entry.getKey(), entry.getValue(), Block.UPDATE_CLIENTS);
        }
        return true;
    }

    /**
     * 自动将旧版“宽大硬墙走廊”原地翻新为新版“紧致弹性软壁产道 + 呼吸子宫腔”，
     * 仅清理旧版生殖道自带方块，绝不触碰玩家自建方块！
     */
    public static void ensureElasticAnatomyUpgraded(ServerLevel level, long slot, Pregnant hostState) {
        int cx = BodyRegionData.centerX(slot);
        int cz = BodyRegionData.centerZ(slot);
        BlockPos elasticProbe = new BlockPos(cx - 1, BodyWorld.FLOOR_Y + 2, cz + G_SPOT_Z);
        if (!level.hasChunkAt(elasticProbe)) return;
        if (level.getBlockState(elasticProbe).is(JRBlocks.BODY_ELASTIC_MUCOSA)) return;

        // 清理旧生殖道方块后原位重建新版弹性解剖
        for (int z = 33; z <= 88; z++) {
            for (int x = -34; x <= 34; x++) {
                for (int y = BodyWorld.FLOOR_Y - 3; y <= BodyWorld.FLOOR_Y + 16; y++) {
                    BlockPos p = new BlockPos(cx + x, y, cz + z);
                    if (!level.hasChunkAt(p)) continue;
                    BlockState cur = level.getBlockState(p);
                    if (isReproductiveBlock(cur)) {
                        level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
            }
        }
        build(level, slot, hostState);
    }

    /**
     * 实时驱动所有弹性软壁方块的 THICKNESS (0..4)：
     * - 访客贴身位置即时向两侧与上方撑开（挤开感）；
     * - 每个 Z 切片保留独立扩张记忆并缓慢回弹合拢（走过后身后肉眼可见重新收紧）；
     * - 叠加宿主心跳呼吸节律 + 3D 滚动收缩波（高潮 / 挽留 / 再分娩宫缩）。
     */
    public static void updateElasticDeformation(ServerLevel level, long slot,
                                                double visitorX, double visitorY, double visitorZ,
                                                float[] sliceStretch, float moisture, float arousal,
                                                boolean pregnant, boolean holdLocked, float clenchStrength,
                                                double waveZ, float waveIntensity, long gameTime) {
        int cx = BodyRegionData.centerX(slot);
        int cz = BodyRegionData.centerZ(slot);
        if (!level.hasChunkAt(new BlockPos(cx, BodyWorld.FLOOR_Y + 2, cz + G_SPOT_Z))) return;

        // 心跳呼吸微律动（兴奋越高呼吸越快）
        double breathSpeed = 0.11 + (arousal / 100.0) * 0.12;
        double breath = Math.sin(gameTime * breathSpeed) * 0.42;
        // 湿润与兴奋会令平滑肌整体略微松弛丰润、更易扩张
        double relaxOffset = (moisture / 100.0) * 0.55 + (arousal / 100.0) * 0.45;
        double holdTighten = (holdLocked ? 0.85 : 0.0) + Mth.clamp(clenchStrength, 0f, 1.5f) * 1.15;

        int vLocalZ = (int) Math.floor(visitorZ) - cz;
        int minZ = Math.max(ELASTIC_MIN_Z, vLocalZ - 14);
        int maxZ = Math.min(ELASTIC_MAX_Z, vLocalZ + 14);

        for (int lz = minZ; lz <= maxZ; lz++) {
            int idx = lz - ELASTIC_MIN_Z;
            float stretch = (idx >= 0 && idx < sliceStretch.length) ? sliceStretch[idx] : 0f;
            boolean inUterus = lz >= UTERUS_START_Z;
            boolean inFornix = lz >= FORNIX_START_Z && lz < CERVIX_Z;

            // 3D 滚动收缩波：波峰处瞬间向内收紧至最大厚度 4！
            double waveBoost = 0.0;
            if (waveIntensity > 0.01f && !Double.isNaN(waveZ)) {
                double dzWave = Math.abs((cz + lz + 0.5) - waveZ);
                if (dzWave < 3.5) {
                    waveBoost = Math.cos((dzWave / 3.5) * (Math.PI * 0.5)) * 2.6 * waveIntensity;
                }
            }

            double baseThickness;
            if (inUterus) {
                baseThickness = (pregnant ? 1.0 : 2.55) + breath - relaxOffset * 0.5 - stretch * 1.9 + waveBoost;
            } else if (inFornix) {
                baseThickness = 2.6 + breath * 0.7 - relaxOffset - stretch * 2.1 + holdTighten + waveBoost;
            } else {
                // 紧致阴道腔：默认非常紧（3.6 接近合拢），靠推挤/湿润/扩张撑开！
                baseThickness = 3.65 + breath * 0.6 - relaxOffset - stretch * 2.35 + holdTighten + waveBoost;
            }

            int xSpan = inUterus ? 6 : (inFornix ? 2 : 1);
            int yMin = inUterus ? BodyWorld.FLOOR_Y : canalFloorY(lz) + 1;
            int yMax = inUterus ? BodyWorld.FLOOR_Y + 7 : canalFloorY(lz) + (inFornix ? 4 : 3);

            for (int lx = -xSpan; lx <= xSpan; lx++) {
                for (int y = yMin; y <= yMax; y++) {
                    BlockPos pos = new BlockPos(cx + lx, y, cz + lz);
                    if (!level.hasChunkAt(pos)) continue;
                    BlockState cur = level.getBlockState(pos);
                    if (!(cur.getBlock() instanceof ElasticMucosaBlock)) continue;

                    // 访客身体贴近时的实时「挤开」形变：身体所在位置立刻向四周撑开凹陷！
                    double dx = (cx + lx + 0.5) - visitorX;
                    double dy = (y + 0.5) - (visitorY + 0.9);
                    double dz = (cz + lz + 0.5) - visitorZ;
                    double dist = Math.sqrt(dx * dx + dy * dy * 0.65 + dz * dz);
                    double bodyParting = 0.0;
                    if (dist < 2.15) {
                        double k = 1.0 - (dist / 2.15);
                        // 身体紧贴处撑开 2.6 档（哪怕原本是紧闭 4 档也会瞬间被挤开到 1 档，走过去后再回弹合拢！）
                        bodyParting = k * k * 2.8;
                    }

                    int desired = Mth.clamp((int) Math.round(baseThickness - bodyParting), 0, 4);
                    if (cur.getValue(ElasticMucosaBlock.THICKNESS) != desired) {
                        level.setBlock(pos, cur.setValue(ElasticMucosaBlock.THICKNESS, desired), Block.UPDATE_CLIENTS);
                    }
                }
            }
        }
    }

    /** 根据实时湿润度 (0..100) 与兴奋度 (0..100) 实时涨落阴道分泌液并更新敏感区充血亮度与腺口分泌态。 */
    public static void syncLiveSecretionAndSpots(ServerLevel level, long slot, int arousal, int moisture, boolean glandsActive) {
        int cx = BodyRegionData.centerX(slot);
        int cz = BodyRegionData.centerZ(slot);
        BlockPos probe = new BlockPos(cx, BodyWorld.FLOOR_Y + 1, cz + G_SPOT_Z);
        if (!level.hasChunkAt(probe)) return;

        int arousalStage = arousal >= 85 ? 3 : arousal >= 55 ? 2 : arousal >= 25 ? 1 : 0;
        for (BlockPos p : sensitiveSpotPositions(slot)) {
            if (!level.hasChunkAt(p)) continue;
            BlockState cur = level.getBlockState(p);
            if (cur.is(JRBlocks.BODY_SENSITIVE_SPOT) && cur.getValue(SensitiveSpotBlock.AROUSAL) != arousalStage) {
                level.setBlock(p, cur.setValue(SensitiveSpotBlock.AROUSAL, arousalStage), Block.UPDATE_CLIENTS);
            }
        }

        for (BlockPos p : secretionGlandPositions(slot)) {
            if (!level.hasChunkAt(p)) continue;
            BlockState cur = level.getBlockState(p);
            if (cur.is(JRBlocks.BODY_SECRETION_GLAND) && cur.getValue(SecretionGlandBlock.ACTIVE) != glandsActive) {
                level.setBlock(p, cur.setValue(SecretionGlandBlock.ACTIVE, glandsActive), Block.UPDATE_CLIENTS);
            }
        }

        // 紧致通道、穹窿与前庭出口的多层动态涨落液位（0层干涸 → 1层满道 → 2层没顶淹没 → 3层洪峰漫灌直冲出口！）
        for (int z = 35; z <= 55; z++) {
            int floor = canalFloorY(z);
            boolean fornix = z >= FORNIX_START_Z;
            boolean vestibule = z <= 36;
            int maxHalf = (fornix || vestibule) ? 1 : 0;
            int maxPossibleY = fornix ? floor + 3 : (vestibule ? floor + 3 : floor + 2);

            int targetLayers;
            if (moisture < 15) {
                targetLayers = 0;
            } else if (moisture < 40) {
                targetLayers = (z >= 40 && z <= 49) ? 1 : 0;
            } else if (moisture < 65) {
                targetLayers = (z >= 36) ? 1 : 0;
            } else if (moisture < 85) {
                targetLayers = (z >= 36) ? 2 : 1;
            } else {
                targetLayers = (fornix || vestibule) ? 3 : 2;
            }

            for (int x = -maxHalf; x <= maxHalf; x++) {
                for (int y = floor + 1; y <= maxPossibleY; y++) {
                    int layerIdx = y - floor; // 1, 2, 3
                    boolean inWidth = (moisture >= 40) || x == 0;
                    boolean shouldHaveFluid = inWidth && layerIdx <= targetLayers;
                    BlockPos fp = new BlockPos(cx + x, y, cz + z);
                    if (!level.hasChunkAt(fp)) continue;
                    BlockState cur = level.getBlockState(fp);
                    if (shouldHaveFluid && cur.isAir()) {
                        level.setBlock(fp, JRBlocks.BODY_VAGINAL_FLUID.defaultBlockState(), Block.UPDATE_CLIENTS);
                    } else if (!shouldHaveFluid && cur.is(JRBlocks.BODY_VAGINAL_FLUID)) {
                        level.setBlock(fp, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
            }
        }
    }

    /** 孕期羊水海（或回胎羊膜涨潮）与输卵管结扎状态实时同步 */
    public static void syncDynamicAnatomy(ServerLevel level, long slot, Pregnant hostState) {
        syncDynamicAnatomy(level, slot, hostState, 0);
    }

    public static void syncDynamicAnatomy(ServerLevel level, long slot, Pregnant hostState, int regressionStage) {
        if (hostState == null) return;
        int cx = BodyRegionData.centerX(slot);
        int cz = BodyRegionData.centerZ(slot);
        BlockPos centerCheck = new BlockPos(cx, BodyWorld.FLOOR_Y, cz + UTERUS_CENTER_Z);
        if (!level.hasChunkAt(centerCheck)) return;

        // 孕期或深度回胎 -> 整座子宫腔真实注满 4 层温暖羊水海（彻底淹没失重浮游）；羊膜包裹期 -> 2 层及胸暖池
        int amnioticLayers = (hostState.isPregnant() || regressionStage >= 2) ? 4
                : (regressionStage == 1 ? 2 : 0);
        for (int z = UTERUS_START_Z + 1; z <= UTERUS_END_Z - 1; z++) {
            for (int x = -4; x <= 4; x++) {
                for (int layer = 0; layer < 4; layer++) {
                    BlockPos pos = new BlockPos(cx + x, BodyWorld.FLOOR_Y + layer, cz + z);
                    if (!level.hasChunkAt(pos)) continue;
                    BlockState cur = level.getBlockState(pos);
                    boolean shouldFill = layer < amnioticLayers
                            && (x * x + (z - UTERUS_CENTER_Z) * (z - UTERUS_CENTER_Z) <= 20);
                    if (shouldFill && cur.isAir()) {
                        level.setBlock(pos, JRBlocks.BODY_AMNIOTIC_FLUID.defaultBlockState(), Block.UPDATE_CLIENTS);
                    } else if (!shouldFill && cur.is(JRBlocks.BODY_AMNIOTIC_FLUID)) {
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
            }
        }

        boolean sterilized = hostState.isSterilization();
        for (int sign : new int[]{-1, 1}) {
            int lx = cx + sign * TUBE_LIGATION_ABS_X;
            int lz = cz + 71;
            BlockPos probe = new BlockPos(lx, TUBE_CORNUA_Y + 1, lz);
            if (!level.hasChunkAt(probe)) continue;
            for (int dy = 1; dy <= 2; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    BlockPos p = new BlockPos(lx, TUBE_CORNUA_Y + dy, lz + dz);
                    BlockState cur = level.getBlockState(p);
                    if (sterilized && cur.isAir()) {
                        level.setBlock(p, JRBlocks.BODY_CONNECTIVE_TISSUE.defaultBlockState(), Block.UPDATE_CLIENTS);
                    } else if (!sterilized && cur.is(JRBlocks.BODY_CONNECTIVE_TISSUE)) {
                        level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
            }
        }
    }

    /** 构建真正紧致贴身、可实时撑开扩张的弹性阴道腔与穹窿。 */
    private static void buildTightElasticVagina(Map<BlockPos, BlockState> plan, int cx, int cz, boolean hasUterus) {
        int endZ = hasUterus ? 55 : 56;
        BlockState solidWall = JRBlocks.BODY_VAGINAL_MUCOSA.defaultBlockState();
        BlockState elasticEast = JRBlocks.BODY_ELASTIC_MUCOSA.defaultBlockState()
                .setValue(ElasticMucosaBlock.FACING, Direction.EAST).setValue(ElasticMucosaBlock.THICKNESS, 3);
        BlockState elasticWest = JRBlocks.BODY_ELASTIC_MUCOSA.defaultBlockState()
                .setValue(ElasticMucosaBlock.FACING, Direction.WEST).setValue(ElasticMucosaBlock.THICKNESS, 3);
        BlockState elasticDown = JRBlocks.BODY_ELASTIC_MUCOSA.defaultBlockState()
                .setValue(ElasticMucosaBlock.FACING, Direction.DOWN).setValue(ElasticMucosaBlock.THICKNESS, 3);

        for (int z = 34; z <= endZ; z++) {
            int floor = canalFloorY(z);
            boolean fornix = z >= FORNIX_START_Z;
            int elasticX = fornix ? 2 : 1;     // 阴道主段弹性壁就在 x = ±1，通道紧到几乎合拢！穹窿略微舒展到 x = ±2
            int shellX = elasticX + 1;
            int roofY = floor + (fornix ? 5 : 4);
            boolean endCap = (z == 34) || (!hasUterus && z == endZ);

            for (int x = -shellX; x <= shellX; x++) {
                for (int y = floor - 1; y <= roofY; y++) {
                    BlockPos pos = new BlockPos(cx + x, y, cz + z);
                    if (endCap) {
                        plan.put(pos, solidWall);
                        continue;
                    }
                    if (y < floor || y == roofY || Math.abs(x) == shellX) {
                        plan.put(pos, solidWall);
                    } else if (y == floor) {
                        Block b = (z == VALVE_Z && x == VALVE_X)
                                ? JRBlocks.BODY_VAGINAL_VALVE
                                : (x == 0 && z % 5 == 0 && z > VALVE_Z)
                                ? JRBlocks.BODY_LUMINOUS_TISSUE
                                : JRBlocks.BODY_VAGINAL_MUCOSA;
                        plan.put(pos, b.defaultBlockState());
                    } else if (z >= 37) {
                        // 弹性活体软壁内衬！
                        if (x == -elasticX) {
                            plan.put(pos, elasticEast);
                        } else if (x == elasticX) {
                            plan.put(pos, elasticWest);
                        } else if (y == roofY - 1) {
                            plan.put(pos, elasticDown);
                        } else {
                            boolean initFluid = x == 0 && y == floor + 1 && z >= 41 && z <= 47;
                            plan.put(pos, initFluid
                                    ? JRBlocks.BODY_VAGINAL_FLUID.defaultBlockState()
                                    : Blocks.AIR.defaultBlockState());
                        }
                    } else {
                        // 入口前庭 (z = 35..36) 留出干净小空间方便站立/右键出口括约肌
                        plan.put(pos, Math.abs(x) <= 1 && y <= floor + 3 ? Blocks.AIR.defaultBlockState() : solidWall);
                    }
                }
            }
        }

        // 确保出口括约肌与出生点畅通
        plan.put(new BlockPos(cx + VALVE_X, BodyWorld.FLOOR_Y, cz + VALVE_Z),
                JRBlocks.BODY_VAGINAL_VALVE.defaultBlockState());
        for (int y = BodyWorld.FLOOR_Y + 1; y <= BodyWorld.FLOOR_Y + 2; y++) {
            plan.put(new BlockPos(cx, y, cz + ENTRY_Z), Blocks.AIR.defaultBlockState());
            plan.put(new BlockPos(cx, y, cz + VALVE_Z), Blocks.AIR.defaultBlockState());
        }

        // 入口两侧前庭大腺 + G 点两侧尿道旁腺
        BlockState gland = JRBlocks.BODY_SECRETION_GLAND.defaultBlockState();
        plan.put(new BlockPos(cx - 1, BodyWorld.FLOOR_Y + 2, cz + BARTHOLIN_Z), gland);
        plan.put(new BlockPos(cx + 1, BodyWorld.FLOOR_Y + 2, cz + BARTHOLIN_Z), gland);
        plan.put(new BlockPos(cx - 1, canalFloorY(G_SPOT_Z) + 3, cz + G_SPOT_Z), gland);
        plan.put(new BlockPos(cx + 1, canalFloorY(G_SPOT_Z) + 3, cz + G_SPOT_Z), gland);

        // 低垂贴近头顶的 G 点海绵体隆起 & 前穹窿 A 点
        BlockState spot = JRBlocks.BODY_SENSITIVE_SPOT.defaultBlockState();
        for (int z = G_SPOT_Z - 1; z <= G_SPOT_Z + 1; z++) {
            plan.put(new BlockPos(cx, canalFloorY(z) + 3, cz + z), spot);
        }
        for (int z = A_SPOT_Z - 1; z <= A_SPOT_Z + 1; z++) {
            plan.put(new BlockPos(cx, canalFloorY(z) + 4, cz + z), spot);
        }
    }

    private static void buildCervixChannel(Map<BlockPos, BlockState> plan, int cx, int cz) {
        BlockState closedCervix = JRBlocks.BODY_CERVIX.defaultBlockState()
                .setValue(CervixBlock.OPEN, false)
                .setValue(CervixBlock.AXIS, Direction.Axis.Z);

        for (int z = 56; z <= 58; z++) {
            for (int x = -3; x <= 3; x++) {
                for (int y = CERVIX_FLOOR_Y - 1; y <= CERVIX_FLOOR_Y + 5; y++) {
                    BlockPos pos = new BlockPos(cx + x, y, cz + z);
                    boolean opening = Math.abs(x) <= 1 && y >= CERVIX_FLOOR_Y + 1 && y <= CERVIX_FLOOR_Y + 3;
                    if (opening) {
                        plan.put(pos, z == CERVIX_Z ? closedCervix : Blocks.AIR.defaultBlockState());
                    } else if (Math.abs(x) <= 2 && y >= CERVIX_FLOOR_Y && y <= CERVIX_FLOOR_Y + 4) {
                        Block wall = (z == 56) ? JRBlocks.BODY_VAGINAL_MUCOSA : JRBlocks.BODY_MYOMETRIUM;
                        if (x == 0 && (y == CERVIX_FLOOR_Y || y == CERVIX_FLOOR_Y + 4)) {
                            wall = JRBlocks.BODY_LUMINOUS_TISSUE;
                        }
                        plan.put(pos, wall.defaultBlockState());
                    } else {
                        plan.put(pos, JRBlocks.BODY_MYOMETRIUM.defaultBlockState());
                    }
                }
            }
        }
    }

    /** 紧凑温暖、内壁全铺弹性呼吸内膜的倒梨形子宫腔 */
    private static void buildSnugElasticUterus(Map<BlockPos, BlockState> plan, int cx, int cz, boolean pregnant) {
        BlockState elasticEast = JRBlocks.BODY_ELASTIC_ENDOMETRIUM.defaultBlockState()
                .setValue(ElasticMucosaBlock.FACING, Direction.EAST).setValue(ElasticMucosaBlock.THICKNESS, 2);
        BlockState elasticWest = JRBlocks.BODY_ELASTIC_ENDOMETRIUM.defaultBlockState()
                .setValue(ElasticMucosaBlock.FACING, Direction.WEST).setValue(ElasticMucosaBlock.THICKNESS, 2);
        BlockState elasticNorth = JRBlocks.BODY_ELASTIC_ENDOMETRIUM.defaultBlockState()
                .setValue(ElasticMucosaBlock.FACING, Direction.NORTH).setValue(ElasticMucosaBlock.THICKNESS, 2);
        BlockState elasticDown = JRBlocks.BODY_ELASTIC_ENDOMETRIUM.defaultBlockState()
                .setValue(ElasticMucosaBlock.FACING, Direction.DOWN).setValue(ElasticMucosaBlock.THICKNESS, 2);

        for (int z = UTERUS_START_Z; z <= UTERUS_END_Z + 2; z++) {
            UterusProfile p = sampleUterus(Math.min(z, UTERUS_END_Z));
            int r = z > UTERUS_END_Z ? 0 : p.innerRadius();
            int floor = BodyWorld.FLOOR_Y + p.floorOff();
            int roof = BodyWorld.FLOOR_Y + p.roofOff();
            int outerR = r + 2;

            for (int x = -outerR; x <= outerR; x++) {
                for (int y = floor - 2; y <= roof + 2; y++) {
                    BlockPos pos = new BlockPos(cx + x, y, cz + z);
                    if (z > UTERUS_END_Z) {
                        if (Math.abs(x) <= 3 && y >= BodyWorld.FLOOR_Y - 1 && y <= BodyWorld.FLOOR_Y + 6) {
                            plan.put(pos, JRBlocks.BODY_MYOMETRIUM.defaultBlockState());
                        }
                        continue;
                    }
                    boolean inBasin = z >= 63 && z <= 73 && (x * x + (z - UTERUS_CENTER_Z) * (z - UTERUS_CENTER_Z) <= 12);
                    int actualFloor = inBasin ? BodyWorld.FLOOR_Y - 1 : floor;
                    double midY = (actualFloor + roof) * 0.5;
                    double halfH = Math.max(2.0, (roof - actualFloor) * 0.5);
                    double nx = (double) x / Math.max(1, r);
                    double ny = (y - midY) / halfH;
                    double d2 = nx * nx + ny * ny;

                    boolean insideFlatBasin = inBasin && y > actualFloor && y <= BodyWorld.FLOOR_Y + 2;
                    if ((d2 < 0.92 || insideFlatBasin) && y > actualFloor && y < roof) {
                        // 最内层紧贴墙面/顶面的位置铺上可呼吸弹性内膜！
                        boolean nearLeftWall = x == -r + 1 && Math.abs(x) > 0 && r >= 3 && y >= actualFloor + 1;
                        boolean nearRightWall = x == r - 1 && Math.abs(x) > 0 && r >= 3 && y >= actualFloor + 1;
                        boolean nearCeiling = y == roof - 1 && Math.abs(x) <= Math.max(1, r - 1);
                        boolean nearFundus = z == UTERUS_END_Z - 1 && Math.abs(x) <= 1 && y >= actualFloor + 1 && y < roof - 1;
                        if (pregnant && inBasin && y == BodyWorld.FLOOR_Y) {
                            plan.put(pos, JRBlocks.BODY_AMNIOTIC_FLUID.defaultBlockState());
                        } else if (nearLeftWall && !inBasin) {
                            plan.put(pos, elasticEast);
                        } else if (nearRightWall && !inBasin) {
                            plan.put(pos, elasticWest);
                        } else if (nearFundus) {
                            plan.put(pos, elasticNorth);
                        } else if (nearCeiling) {
                            plan.put(pos, elasticDown);
                        } else {
                            plan.put(pos, Blocks.AIR.defaultBlockState());
                        }
                    } else if (y == actualFloor && (inBasin || d2 <= 1.15)) {
                        boolean glow = (x == 0 && z % 4 == 0) || (inBasin && x == 0 && z == UTERUS_CENTER_Z);
                        plan.put(pos, (glow ? JRBlocks.BODY_LUMINOUS_TISSUE : JRBlocks.BODY_ENDOMETRIUM).defaultBlockState());
                    } else if (d2 <= 1.35 && y >= actualFloor - 1 && y <= roof + 1) {
                        boolean ceilingGlow = y == roof && x == 0 && z % 4 == 0;
                        plan.put(pos, (ceilingGlow ? JRBlocks.BODY_LUMINOUS_TISSUE : JRBlocks.BODY_ENDOMETRIUM).defaultBlockState());
                    } else if (d2 <= 1.9 && y >= actualFloor - 2 && y <= roof + 2) {
                        plan.put(pos, JRBlocks.BODY_MYOMETRIUM.defaultBlockState());
                    }
                }
            }
        }

        // 确保宫颈进入宫腔的走廊畅通
        for (int z = 59; z <= 62; z++) {
            for (int x = -1; x <= 1; x++) {
                for (int y = BodyWorld.FLOOR_Y + 1; y <= BodyWorld.FLOOR_Y + 3; y++) {
                    plan.put(new BlockPos(cx + x, y, cz + z), Blocks.AIR.defaultBlockState());
                }
                plan.put(new BlockPos(cx + x, BodyWorld.FLOOR_Y, cz + z), JRBlocks.BODY_ENDOMETRIUM.defaultBlockState());
            }
        }

        // 子宫底敏感核心
        plan.put(new BlockPos(cx, BodyWorld.FLOOR_Y + 2, cz + FUNDUS_SPOT_Z),
                JRBlocks.BODY_SENSITIVE_SPOT.defaultBlockState());

        // 两侧子宫角通往输卵管的柔缓阶梯
        for (int sign : new int[]{-1, 1}) {
            plan.put(new BlockPos(cx + sign * 4, BodyWorld.FLOOR_Y + 1, cz + TUBE_CORNUA_Z), JRBlocks.BODY_ENDOMETRIUM.defaultBlockState());
            plan.put(new BlockPos(cx + sign * 5, BodyWorld.FLOOR_Y + 2, cz + TUBE_CORNUA_Z), JRBlocks.BODY_FALLOPIAN_CILIA.defaultBlockState());
            for (int stepX = 3; stepX <= 6; stepX++) {
                int baseY = BodyWorld.FLOOR_Y + Math.min(2, Math.max(0, stepX - 3));
                for (int dy = 1; dy <= 3; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        plan.put(new BlockPos(cx + sign * stepX, baseY + dy, cz + TUBE_CORNUA_Z + dz), Blocks.AIR.defaultBlockState());
                    }
                }
            }
        }
    }

    private static void buildFallopianTube(Map<BlockPos, BlockState> plan, int cx, int cz, int sign, boolean sterilized) {
        for (int i = 0; i < RIGHT_TUBE.length - 1; i++) {
            TubeNode a = RIGHT_TUBE[i];
            TubeNode b = RIGHT_TUBE[i + 1];
            int steps = 12;
            for (int s = 0; s <= steps; s++) {
                double t = (double) s / steps;
                int px = (int) Math.round(Mth.lerp(t, a.x(), b.x())) * sign;
                int pz = (int) Math.round(Mth.lerp(t, a.z(), b.z()));
                int py = BodyWorld.FLOOR_Y + (int) Math.round(Mth.lerp(t, a.yOff(), b.yOff()));
                int r = (int) Math.round(Mth.lerp(t, a.radius(), b.radius()));
                boolean fimbriae = i == RIGHT_TUBE.length - 2 && t > 0.65;

                for (int dx = -(r + 1); dx <= r + 1; dx++) {
                    for (int dz = -(r + 1); dz <= r + 1; dz++) {
                        for (int dy = -1; dy <= r + 2; dy++) {
                            double dist = Math.sqrt(dx * dx + dz * dz + (dy - r * 0.5) * (dy - r * 0.5));
                            BlockPos pos = new BlockPos(cx + px + dx, py + dy, cz + pz + dz);
                            if (dy == 0 && Math.abs(dx) <= Math.max(1, r - 1) && Math.abs(dz) <= Math.max(1, r - 1)) {
                                Block floor = fimbriae ? JRBlocks.BODY_OVARIAN_TISSUE : JRBlocks.BODY_FALLOPIAN_CILIA;
                                plan.put(pos, floor.defaultBlockState());
                            } else if (dist < r - 0.15 && dy > 0 && dy <= r + 1) {
                                plan.put(pos, Blocks.AIR.defaultBlockState());
                            } else if (dist <= r + 1.05 && !plan.getOrDefault(pos, Blocks.STONE.defaultBlockState()).isAir()) {
                                Block wall = fimbriae && ((px * sign + dz) % 2 == 0)
                                        ? JRBlocks.BODY_OVARIAN_TISSUE
                                        : (dy == r + 1 && dx == 0 && dz == 0 ? JRBlocks.BODY_LUMINOUS_TISSUE : JRBlocks.BODY_FALLOPIAN_CILIA);
                                plan.put(pos, wall.defaultBlockState());
                            }
                        }
                    }
                }
            }
        }

        int ox = sign * (OVARY_ABS_X + 2);
        int oz = OVARY_Z;
        int oy = TUBE_CORNUA_Y + 2;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                for (int dy = -2; dy <= 3; dy++) {
                    double d = Math.sqrt(dx * dx + dz * dz * 0.7 + dy * dy);
                    if (d >= 1.5 && d <= 2.9) {
                        BlockPos pos = new BlockPos(cx + ox + dx, oy + dy, cz + oz + dz);
                        if (!plan.getOrDefault(pos, Blocks.STONE.defaultBlockState()).isAir()) {
                            plan.put(pos, JRBlocks.BODY_OVARIAN_TISSUE.defaultBlockState());
                        }
                    }
                }
            }
        }

        if (sterilized) {
            int lx = cx + sign * TUBE_LIGATION_ABS_X;
            int lz = cz + 71;
            for (int dy = 1; dy <= 2; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    plan.put(new BlockPos(lx, TUBE_CORNUA_Y + dy, lz + dz),
                            JRBlocks.BODY_CONNECTIVE_TISSUE.defaultBlockState());
                }
            }
        }
    }

    private static UterusProfile sampleUterus(int z) {
        if (z <= UTERUS_PROFILE[0].z()) return UTERUS_PROFILE[0];
        for (int i = 1; i < UTERUS_PROFILE.length; i++) {
            UterusProfile right = UTERUS_PROFILE[i];
            if (z > right.z()) continue;
            UterusProfile left = UTERUS_PROFILE[i - 1];
            double t = (double) (z - left.z()) / (right.z() - left.z());
            return new UterusProfile(z,
                    (int) Math.round(Mth.lerp(t, left.innerRadius(), right.innerRadius())),
                    (int) Math.round(Mth.lerp(t, left.floorOff(), right.floorOff())),
                    (int) Math.round(Mth.lerp(t, left.roofOff(), right.roofOff())));
        }
        return UTERUS_PROFILE[UTERUS_PROFILE.length - 1];
    }

    private static boolean isReproductiveBlock(BlockState state) {
        return state.is(JRBlocks.BODY_VAGINAL_MUCOSA)
                || state.is(JRBlocks.BODY_MYOMETRIUM)
                || state.is(JRBlocks.BODY_ENDOMETRIUM)
                || state.is(JRBlocks.BODY_ELASTIC_MUCOSA)
                || state.is(JRBlocks.BODY_ELASTIC_ENDOMETRIUM)
                || state.is(JRBlocks.BODY_FALLOPIAN_CILIA)
                || state.is(JRBlocks.BODY_OVARIAN_TISSUE)
                || state.is(JRBlocks.BODY_SENSITIVE_SPOT)
                || state.is(JRBlocks.BODY_SECRETION_GLAND)
                || state.is(JRBlocks.BODY_CERVIX)
                || state.is(JRBlocks.BODY_VAGINAL_VALVE)
                || state.is(JRBlocks.BODY_VAGINAL_FLUID)
                || state.is(JRBlocks.BODY_AMNIOTIC_FLUID)
                || state.is(JRBlocks.BODY_LUMINOUS_TISSUE)
                || state.is(JRBlocks.BODY_CONNECTIVE_TISSUE);
    }
}
