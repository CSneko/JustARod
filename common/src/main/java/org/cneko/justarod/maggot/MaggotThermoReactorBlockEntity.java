package org.cneko.justarod.maggot;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Containers;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import org.cneko.justarod.energy.JREnergyBridge;
import org.cneko.justarod.energy.JREnergyStorage;
import org.cneko.justarod.item.JRItems;
import org.cneko.justarod.sound.JRSounds;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Queue;
import java.util.Set;

/**
 * 自由尺寸多方块蛆团温差反应堆核心（控制器）：
 * <ul>
 *   <li><b>任意长宽高多方块（L×W×H 自由搭建）</b>：
 *     <ul>
 *       <li>外径支持 <b>3×3 到 11×11</b> 任意长方形，内部高度支持 <b>2~8 格</b>（总高 3~9 格，内部总容积上限 324 格）；</li>
 *       <li>反应堆核心可放在底盘内部任意一格，也可直接嵌在底盘外边缘（方便正面操作与接电线/漏斗）；</li>
 *       <li>底盘全层铺铜块/切制铜/铜格栅/铁块等导热金属，上方外圈围任意玻璃或铜格栅，内部留空放真实活体 {@link MaggotEntity}！</li>
 *     </ul>
 *   </li>
 *   <li><b>距离衰减与能量损耗物理</b>：
 *     <ul>
 *       <li>舱内每只活体蛆娘按与核心的真实 3D 距离衰减导热效率（核心近处 100%，越往外围散热损耗越大）；</li>
 *       <li>反应舱整体跨度与体积越大，热传导损耗越高（紧凑舱 100% 传导效率，大型巨缸可装更多蛆娘但效率逐步衰减至 ~50%）；</li>
 *       <li>外部紧贴的蓝冰/冰块冷端夹套也遵循距离衰减，蓝冰贴得越靠近核心冷端效果越强！</li>
 *     </ul>
 *   </li>
 *   <li><b>真实活体驱动与自由投喂</b>：直接丢真实活体蛆娘进玻璃舱，直接丢腐肉/甜食/营养凝胶/发光浆果进舱或右键/漏斗投喂。</li>
 * </ul>
 */
public class MaggotThermoReactorBlockEntity extends BlockEntity implements JREnergyStorage, WorldlyContainer {

    public static final int MIN_OUTER_XZ = 3;
    public static final int MAX_OUTER_XZ = 11;
    public static final int MIN_INNER_H = 2;
    public static final int MAX_INNER_H = 8;
    public static final int MAX_INNER_VOLUME = 324;
    public static final int MAX_MAGGOTS_CAP = 64;

    public static final int MAX_SUBSTRATE = 24_000;
    public static final long BUFFER_CAPACITY = 200_000L;
    public static final long MAX_EXTRACT = 16_000L;

    public static final int SUBSTRATE_TYPE_MIXED = 0;
    public static final int SUBSTRATE_TYPE_ROT = 1;
    public static final int SUBSTRATE_TYPE_SWEET = 2;

    private static final int[] HOPPER_SLOTS = new int[]{0};

    private static final DustParticleOptions HEAT_PINK_DUST = new DustParticleOptions(0xFF9EBC, 0.9f);
    private static final DustParticleOptions ROT_GREEN_DUST = new DustParticleOptions(0x6D9A43, 0.9f);
    private static final DustParticleOptions GLOW_CYAN_DUST = new DustParticleOptions(0x6FF2E0, 0.9f);
    private static final DustParticleOptions GUIDE_COPPER_DUST = new DustParticleOptions(0xF0A060, 1.0f);
    private static final DustParticleOptions GUIDE_GLASS_DUST = new DustParticleOptions(0x88F0FF, 1.0f);

    /** 多方块外框相对世界坐标（minX..maxX, y=core.y..core.y+innerH, minZ..maxZ）。 */
    public record MultiblockBounds(int minX, int maxX, int minZ, int maxZ, int innerHeight) {
        public int outerWidth() {
            return maxX - minX + 1;
        }

        public int outerDepth() {
            return maxZ - minZ + 1;
        }

        public int outerHeight() {
            return innerHeight + 1;
        }

        public int innerWidth() {
            return outerWidth() - 2;
        }

        public int innerDepth() {
            return outerDepth() - 2;
        }

        public int innerVolume() {
            return innerWidth() * innerDepth() * innerHeight;
        }

        public int maxTrackedMaggots() {
            return Mth.clamp(innerWidth() * innerDepth() * 4 + 8, 12, MAX_MAGGOTS_CAP);
        }

        /** 舱体热传导效率（紧凑 3×3×3 为 100%，越大越远存在导热/散热损耗，最低 48%）。 */
        public float conductionEfficiency() {
            int maxInnerSpan = Math.max(innerHeight, Math.max(innerWidth(), innerDepth()));
            int vol = innerVolume();
            double penalty = 0.04 * Math.max(0, maxInnerSpan - 2) + 0.0018 * Math.max(0, vol - 8);
            return (float) Mth.clamp(1.0 / (1.0 + penalty), 0.48, 1.0);
        }

        public AABB innerBox(int baseY) {
            return new AABB(
                    minX + 1.0,
                    baseY + 0.85,
                    minZ + 1.0,
                    maxX,
                    baseY + innerHeight + 1.25,
                    maxZ
            );
        }

        public double centerX() {
            return (minX + maxX + 1.0) * 0.5;
        }

        public double centerZ() {
            return (minZ + maxZ + 1.0) * 0.5;
        }
    }

    private ItemStack hopperInput = ItemStack.EMPTY;

    private long energy = 0L;
    private int substrateFuel = 0;
    private int substrateType = SUBSTRATE_TYPE_MIXED;

    @Nullable
    private MultiblockBounds bounds = null;
    private String lastStructureHint = "";

    private float hotTemp = 20.0f;
    private float coldTemp = 20.0f;
    private int liveMaggotCount = 0;
    private float effectiveMaggotMass = 0.0f;
    private float averageSpatialEfficiency = 1.0f;
    private int wildMaggotCount = 0;
    private int glowMaggotCount = 0;
    private float normalIceRelief = 0.0f;
    private float cryoRelief = 0.0f;
    private long lastOutputFe = 0L;
    private int overheatTicks = 0;
    private int heatWarnCooldown = 0;
    private int tickCounter = 0;
    private boolean dirtySync = false;

    public MaggotThermoReactorBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    // ===== JREnergyStorage（纯发电端：只出不进） =====

    @Override
    public long getEnergy() {
        return energy;
    }

    @Override
    public long getEnergyCapacity() {
        return BUFFER_CAPACITY;
    }

    @Override
    public long getMaxReceive() {
        return 0L;
    }

    @Override
    public long getMaxExtract() {
        return MAX_EXTRACT;
    }

    @Override
    public boolean canReceive(@Nullable Direction side) {
        return false;
    }

    @Override
    public void setEnergyDirect(long energy) {
        this.energy = Math.max(0L, Math.min(BUFFER_CAPACITY, energy));
    }

    @Override
    public void onEnergyCommitted() {
        setChanged();
        dirtySync = true;
    }

    // ===== 自由尺寸多方块结构检测 =====

    @Nullable
    public MultiblockBounds getBounds() {
        return bounds;
    }

    public boolean isMultiblockFormed() {
        return bounds != null;
    }

    public int getMaxTrackedMaggots() {
        return bounds != null ? bounds.maxTrackedMaggots() : 12;
    }

    public String getLastStructureHint() {
        return lastStructureHint;
    }

    public float getEffectiveMaggotMass() {
        return effectiveMaggotMass;
    }

    /** 综合有效传输效率（舱体热传导效率 × 蛆群平均距离效率），越往外越低。 */
    public float getOverallEfficiency() {
        if (bounds == null) return 0.0f;
        return bounds.conductionEfficiency() * averageSpatialEfficiency;
    }

    public int getOverallEfficiencyPercent() {
        return Math.round(getOverallEfficiency() * 100.0f);
    }

    /** 判断指定坐标是否属于当前成型多方块反应堆（底盘或外壁，供匠魂式端口校验归属）。 */
    public boolean containsBlockInStructure(BlockPos pos) {
        if (bounds == null) return false;
        int baseY = worldPosition.getY();
        int x = pos.getX(), y = pos.getY(), z = pos.getZ();
        if (x < bounds.minX() || x > bounds.maxX() || z < bounds.minZ() || z > bounds.maxZ()) {
            return false;
        }
        if (y == baseY) return true;
        if (y > baseY && y <= baseY + bounds.innerHeight()) {
            return x == bounds.minX() || x == bounds.maxX() || z == bounds.minZ() || z == bounds.maxZ();
        }
        return false;
    }

    /**
     * 动态探测以当前核心所在底盘平面为基准的任意长宽高（L×W×H）多方块结构，并自动绑定结构内所有「反应堆端口」。
     */
    public boolean revalidateStructure(ServerLevel level) {
        DetectionResult res = detectFreeformMultiblock(level, worldPosition);
        MultiblockBounds nextBounds = res.bounds();
        String nextHint = res.error() != null ? res.error() : "";
        boolean changed = (this.bounds == null) != (nextBounds == null)
                || (this.bounds != null && !this.bounds.equals(nextBounds))
                || !nextHint.equals(this.lastStructureHint);
        this.bounds = nextBounds;
        this.lastStructureHint = nextHint;
        if (this.bounds != null) {
            bindPortsInStructure(level, this.bounds);
        }
        if (changed) {
            this.dirtySync = true;
        }
        return this.bounds != null;
    }

    private void bindPortsInStructure(ServerLevel level, MultiblockBounds b) {
        int baseY = worldPosition.getY();
        for (int y = baseY; y <= baseY + b.innerHeight(); y++) {
            for (int x = b.minX(); x <= b.maxX(); x++) {
                for (int z = b.minZ(); z <= b.maxZ(); z++) {
                    if (y > baseY && x > b.minX() && x < b.maxX() && z > b.minZ() && z < b.maxZ()) {
                        continue;
                    }
                    BlockPos p = new BlockPos(x, y, z);
                    if (level.getBlockEntity(p) instanceof MaggotReactorPortBlockEntity port) {
                        port.setMasterPos(worldPosition);
                    }
                }
            }
        }
    }

    private record DetectionResult(@Nullable MultiblockBounds bounds, @Nullable String error) {
    }

    private static DetectionResult detectFreeformMultiblock(Level level, BlockPos core) {
        int baseY = core.getY();

        // 1. 在 y = core.y 平面上对连通的导热金属底盘做有界 BFS（支持核心放在底盘中心或边缘任意位置！）
        Set<BlockPos> floor = new HashSet<>();
        Queue<BlockPos> queue = new ArrayDeque<>();
        floor.add(core);
        queue.add(core);

        int minX = core.getX();
        int maxX = core.getX();
        int minZ = core.getZ();
        int maxZ = core.getZ();

        int maxFloorBlocks = MAX_OUTER_XZ * MAX_OUTER_XZ + 4;
        while (!queue.isEmpty() && floor.size() <= maxFloorBlocks) {
            BlockPos cur = queue.poll();
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                BlockPos next = cur.relative(dir);
                if (floor.contains(next)) continue;
                int nx = next.getX();
                int nz = next.getZ();
                if (Math.abs(nx - core.getX()) >= MAX_OUTER_XZ || Math.abs(nz - core.getZ()) >= MAX_OUTER_XZ) {
                    continue;
                }
                BlockState st = level.getBlockState(next);
                if (isConductiveBaseBlock(st) || st.getBlock() instanceof MaggotThermoReactorBlock) {
                    floor.add(next);
                    queue.add(next);
                    if (nx < minX) minX = nx;
                    if (nx > maxX) maxX = nx;
                    if (nz < minZ) minZ = nz;
                    if (nz > maxZ) maxZ = nz;
                }
            }
        }

        int outerW = maxX - minX + 1;
        int outerD = maxZ - minZ + 1;

        if (outerW < MIN_OUTER_XZ || outerD < MIN_OUTER_XZ) {
            return new DetectionResult(null, "底盘至少需要 3×3 导热金属块（当前 " + outerW + "×" + outerD + "）");
        }
        if (outerW > MAX_OUTER_XZ || outerD > MAX_OUTER_XZ) {
            return new DetectionResult(null, "底盘超出最大尺寸限制 11×11（当前 " + outerW + "×" + outerD + "）");
        }

        // 2. 校验矩形底盘完整（无缺口，且只能有 1 个反应堆核心）
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                BlockPos p = new BlockPos(x, baseY, z);
                if (p.equals(core)) continue;
                BlockState st = level.getBlockState(p);
                if (st.getBlock() instanceof MaggotThermoReactorBlock) {
                    return new DetectionResult(null, "同一座多方块反应堆底盘只能放置 1 个核心");
                }
                if (!isConductiveBaseBlock(st)) {
                    return new DetectionResult(null, "底盘 (" + (x - core.getX()) + ",0," + (z - core.getZ())
                            + ") 缺少导热金属块（铜块/切制铜/铜格栅/铁块）");
                }
            }
        }

        // 3. 向上逐层探测透明玻璃墙高度（2..MAX_INNER_H，受最大内部容积 MAX_INNER_VOLUME 限制）
        int innerW = outerW - 2;
        int innerD = outerD - 2;
        int validHeight = 0;
        String firstWallError = null;

        for (int dy = 1; dy <= MAX_INNER_H; dy++) {
            if (innerW * innerD * dy > MAX_INNER_VOLUME) {
                break;
            }
            String layerErr = validateWallLayer(level, core, minX, maxX, minZ, maxZ, baseY + dy, dy);
            if (layerErr == null) {
                validHeight = dy;
            } else {
                if (firstWallError == null) {
                    firstWallError = layerErr;
                }
                break;
            }
        }

        if (validHeight < MIN_INNER_H) {
            return new DetectionResult(null, firstWallError != null
                    ? firstWallError
                    : "玻璃反应舱至少需要 2 层高围墙");
        }

        return new DetectionResult(new MultiblockBounds(minX, maxX, minZ, maxZ, validHeight), null);
    }

    @Nullable
    private static String validateWallLayer(Level level, BlockPos core, int minX, int maxX, int minZ, int maxZ,
                                            int y, int dy) {
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                boolean onXEdge = (x == minX || x == maxX);
                boolean onZEdge = (z == minZ || z == maxZ);
                boolean onEdge = onXEdge || onZEdge;
                boolean corner = onXEdge && onZEdge;
                BlockPos p = new BlockPos(x, y, z);
                BlockState st = level.getBlockState(p);
                if (onEdge) {
                    if (corner) {
                        if (!isChamberWallBlock(st) && !isConductiveBaseBlock(st)) {
                            return "第 " + dy + " 层墙角 (" + (x - core.getX()) + "," + dy + "," + (z - core.getZ())
                                    + ") 需要玻璃或铜/铁柱";
                        }
                    } else if (!isChamberWallBlock(st)) {
                        return "第 " + dy + " 层外壁 (" + (x - core.getX()) + "," + dy + "," + (z - core.getZ())
                                + ") 需要玻璃或铜格栅";
                    }
                } else if (st.isCollisionShapeFullBlock(level, p)) {
                    return "反应舱内部 (" + (x - core.getX()) + "," + dy + "," + (z - core.getZ())
                            + ") 需要留空以容纳活体蛆娘";
                }
            }
        }
        return null;
    }

    public static boolean isConductiveBaseBlock(BlockState state) {
        if (state.getBlock() instanceof MaggotReactorPortBlock) {
            return true;
        }
        if (state.is(Blocks.IRON_BLOCK) || state.is(Blocks.GOLD_BLOCK) || state.is(Blocks.NETHERITE_BLOCK)
                || state.is(Blocks.RAW_COPPER_BLOCK) || state.is(Blocks.RAW_IRON_BLOCK)) {
            return true;
        }
        String path = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        return path.contains("copper") && !path.contains("ore") && !path.contains("bulb")
                && !path.contains("door") && !path.contains("trapdoor");
    }

    public static boolean isChamberWallBlock(BlockState state) {
        if (state.getBlock() instanceof MaggotReactorPortBlock) {
            return true;
        }
        if (state.is(Blocks.GLASS) || state.is(Blocks.TINTED_GLASS) || state.is(Blocks.GLASS_PANE)) {
            return true;
        }
        String path = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        return path.endsWith("_stained_glass") || path.endsWith("_stained_glass_pane")
                || path.contains("copper_grate");
    }

    /** 距离核心的径向导热效率：核心紧邻 100%，越往外围越高衰减（存在能量损耗）。 */
    public static float distanceEfficiency(double distanceFromCore) {
        double excess = Math.max(0.0, distanceFromCore - 1.0);
        return (float) (1.0 / (1.0 + 0.18 * excess));
    }

    /** 未成型时显示最小 3×3 参考蓝图粒子（实际支持任意 3×3 ~ 11×11、高 3~9 自由搭建）。 */
    public void showBlueprintParticles(ServerLevel level) {
        int r = 1;
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                if (dx == 0 && dz == 0) continue;
                BlockPos bp = worldPosition.offset(dx, 0, dz);
                if (!isConductiveBaseBlock(level.getBlockState(bp))) {
                    level.sendParticles(GUIDE_COPPER_DUST, bp.getX() + 0.5, bp.getY() + 0.5, bp.getZ() + 0.5,
                            5, 0.2, 0.2, 0.2, 0.01);
                }
                for (int dy = 1; dy <= 2; dy++) {
                    BlockPos wp = worldPosition.offset(dx, dy, dz);
                    if (!isChamberWallBlock(level.getBlockState(wp))) {
                        level.sendParticles(GUIDE_GLASS_DUST, wp.getX() + 0.5, wp.getY() + 0.5, wp.getZ() + 0.5,
                                4, 0.18, 0.18, 0.18, 0.01);
                    }
                }
            }
        }
    }

    /** 释放活体蛆娘的推荐落点（成型时落进反应舱内部中心，未成型时落在核心上方）。 */
    public double[] getSpawnTargetCoords() {
        if (bounds != null) {
            return new double[]{bounds.centerX(), worldPosition.getY() + 1.15, bounds.centerZ()};
        }
        return new double[]{worldPosition.getX() + 0.5, worldPosition.getY() + 1.15, worldPosition.getZ() + 0.5};
    }

    // ===== 底物投料 API =====

    public int getSubstrateFuel() {
        return substrateFuel;
    }

    public int getSubstratePercent() {
        return Math.min(100, (substrateFuel * 100) / MAX_SUBSTRATE);
    }

    public int getSubstrateType() {
        return substrateType;
    }

    public static int substrateValueFor(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        if (stack.is(JRItems.Companion.getMAGGOT_NUTRIENT_GEL())) return 1400;
        if (stack.is(Items.HONEY_BOTTLE) || stack.is(Items.HONEYCOMB)) return 800;
        if (stack.is(Items.GLOW_BERRIES)) return 650;
        if (stack.is(Items.ROTTEN_FLESH)) return 500;
        if (stack.is(Items.SPIDER_EYE) || stack.is(Items.BEEF) || stack.is(Items.PORKCHOP)
                || stack.is(Items.CHICKEN) || stack.is(Items.MUTTON) || stack.is(Items.RABBIT)
                || stack.is(Items.COD) || stack.is(Items.SALMON)) return 500;
        if (stack.is(Items.CAKE) || stack.is(Items.COOKIE) || stack.is(Items.SUGAR)
                || stack.is(Items.SWEET_BERRIES) || stack.is(Items.PUMPKIN_PIE)) return 420;
        if (stack.is(Items.APPLE) || stack.is(Items.CARROT) || stack.is(Items.POTATO)
                || stack.is(Items.MELON_SLICE) || stack.is(Items.BREAD) || stack.is(Items.WHEAT)) return 260;
        return 0;
    }

    public static int substrateCategoryFor(ItemStack stack) {
        if (stack.is(Items.ROTTEN_FLESH) || stack.is(Items.SPIDER_EYE) || stack.is(Items.BEEF)
                || stack.is(Items.PORKCHOP) || stack.is(Items.CHICKEN) || stack.is(Items.MUTTON)
                || stack.is(Items.RABBIT) || stack.is(Items.COD) || stack.is(Items.SALMON)) {
            return SUBSTRATE_TYPE_ROT;
        }
        return SUBSTRATE_TYPE_SWEET;
    }

    public boolean feedSubstrate(ItemStack stack) {
        int val = substrateValueFor(stack);
        if (val <= 0 || substrateFuel >= MAX_SUBSTRATE) return false;
        substrateFuel = Math.min(MAX_SUBSTRATE, substrateFuel + val);
        substrateType = substrateCategoryFor(stack);

        if (stack.is(Items.GLOW_BERRIES) && level instanceof ServerLevel sl && bounds != null) {
            List<MaggotEntity> inside = findLiveMaggotsInChamber(sl);
            for (MaggotEntity m : inside) {
                if (m.getFlavorType() != MaggotEntity.FLAVOR_GLOW) {
                    m.setFlavorType(MaggotEntity.FLAVOR_GLOW);
                    m.playTransientPose(MaggotPoseState.HAPPY, 40);
                    break;
                }
            }
        }
        syncNow();
        return true;
    }

    // ===== 仪表盘只读属性 =====

    public int getLiveMaggotCount() {
        return liveMaggotCount;
    }

    public int getWildMaggotCount() {
        return wildMaggotCount;
    }

    public int getGlowMaggotCount() {
        return glowMaggotCount;
    }

    public float getHotTemp() {
        return hotTemp;
    }

    public float getColdTemp() {
        return coldTemp;
    }

    public float getDeltaT() {
        return Math.max(0.0f, hotTemp - coldTemp);
    }

    public long getLastOutputFe() {
        return lastOutputFe;
    }

    public boolean isOverheating() {
        return isMultiblockFormed() && hotTemp >= getOverheatThreshold() - 2.0f;
    }

    public float getOverheatThreshold() {
        if (liveMaggotCount > 0 && wildMaggotCount * 2 >= liveMaggotCount) {
            return 51.0f;
        }
        return 48.0f;
    }

    public String formatStatusLine() {
        if (bounds == null) {
            return "§e[蛆团温差反应堆 · 未成型] §7支持任意 3×3~11×11 铜/铁底盘 + 2~8 层玻璃围墙（"
                    + (lastStructureHint.isEmpty() ? "结构不完整" : lastStructureHint) + "）";
        }
        String sizeStr = bounds.outerWidth() + "×" + bounds.outerDepth() + "×" + bounds.outerHeight();
        String glow = glowMaggotCount > 0 ? " §b✦冷光×" + glowMaggotCount : "";
        return String.format(Locale.ROOT,
                "§d[蛆团反应堆·%s] §f活体蛆团 §e%d/%d%s §7(效率 %d%%) §8| §c热 %.1f°C §b冷 %.1f°C §6ΔT %.1f°C §8| §a+%s FE/t §8| §7底物 %d%%",
                sizeStr, liveMaggotCount, bounds.maxTrackedMaggots(), glow,
                getOverallEfficiencyPercent(),
                hotTemp, coldTemp, getDeltaT(),
                JREnergyBridge.formatEnergy(lastOutputFe),
                getSubstratePercent());
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level instanceof ServerLevel sl && !hopperInput.isEmpty()) {
            Containers.dropItemStack(sl, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, hopperInput.copy());
            hopperInput = ItemStack.EMPTY;
        }
    }

    // ===== 核心自由尺寸多方块热力学 & 发电 Server Tick =====

    public static void serverTick(Level level, BlockPos pos, BlockState state, MaggotThermoReactorBlockEntity be) {
        if (!(level instanceof ServerLevel sl)) return;
        long time = sl.getGameTime();
        int step = be.tickCounter++;

        // 1. 周期性重检自由多方块结构（每 20 tick，未成型时每 10 tick）
        if (step % 20 == 0 || (be.bounds == null && step % 10 == 0)) {
            be.revalidateStructure(sl);
        }

        if (be.bounds == null) {
            float ambient = computeAmbientTemp(sl, pos);
            be.hotTemp = Mth.lerp(0.08f, be.hotTemp, ambient);
            be.coldTemp = Mth.lerp(0.08f, be.coldTemp, ambient);
            be.liveMaggotCount = 0;
            be.effectiveMaggotMass = 0.0f;
            be.averageSpatialEfficiency = 1.0f;
            be.wildMaggotCount = 0;
            be.glowMaggotCount = 0;
            be.lastOutputFe = 0L;
            be.overheatTicks = 0;
            be.updateBlockStateAndSync(sl, pos, state, step);
            return;
        }

        MultiblockBounds b = be.bounds;

        // 2. 漏斗自动吸收底物
        if (!be.hopperInput.isEmpty() && be.substrateFuel <= MAX_SUBSTRATE - 260) {
            int val = substrateValueFor(be.hopperInput);
            if (val > 0) {
                boolean isHoney = be.hopperInput.is(Items.HONEY_BOTTLE);
                be.feedSubstrate(be.hopperInput);
                be.hopperInput.shrink(1);
                if (isHoney && be.hopperInput.isEmpty()) {
                    Containers.dropItemStack(sl, pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5, new ItemStack(Items.GLASS_BOTTLE));
                }
            }
        }

        // 3. 每 10 tick（含首 tick）扫描真实活体蛆娘（按距核心距离计算空间导热效率！）并吃掉丢进舱的食物
        List<MaggotEntity> insideMaggots = null;
        if (step % 10 == 0) {
            insideMaggots = be.findLiveMaggotsInChamber(sl);
            be.updateLiveSwarmStats(insideMaggots, pos, b);
            be.consumeDroppedFoodInChamber(sl, insideMaggots, b);
        }

        // 4. 计算环境温度与带距离衰减的多方块冷端夹套温度（含普通蓝冰被动排热 + 极寒超导散热块强效主动排热）
        float ambient = computeAmbientTemp(sl, pos);
        float[] coldResult = computeFreeformColdProfile(sl, pos, b, ambient);
        float targetCold = coldResult[0];
        be.normalIceRelief = coldResult[1];
        be.cryoRelief = coldResult[2];
        be.coldTemp = Mth.lerp(0.16f, be.coldTemp, targetCold);

        // 5. 计算真实活体蛆团的代谢热端温度：
        //    - 无散热：12 只即开始过热；
        //    - 普通蓝冰：可稳住 ~12~16 只，20~64 只满载时压不住；
        //    - 极寒超导散热块：最高 90°C 强效排热，铺底/围边可把 32~64 只满载大缸稳稳压在 38~44°C 安全黄金区，
        //      同时保留基础代谢温升，避免把活体蛆团冻僵导致温差 ΔT 缩小！
        int count = be.liveMaggotCount;
        float effMass = be.effectiveMaggotMass;
        boolean fed = be.substrateFuel > 0;
        float conductionEff = b.conductionEfficiency();

        float targetHot = ambient;
        if (count > 0 && effMass > 0.0f) {
            int artCount = Math.max(0, count - be.wildMaggotCount);
            float fermentationBoost = 1.0f;
            if (fed && be.substrateType == SUBSTRATE_TYPE_ROT && be.wildMaggotCount > 0) {
                fermentationBoost += 0.35f * (be.wildMaggotCount / (float) count);
            } else if (fed && be.substrateType == SUBSTRATE_TYPE_SWEET && artCount > 0) {
                fermentationBoost += 0.14f * (artCount / (float) count);
            }

            float rawRise = (float) (Math.pow(effMass, 0.72) * 4.8 * fermentationBoost * (0.60 + 0.40 * conductionEff));
            if (!fed) {
                rawRise *= 0.22f;
            }

            // 健康代谢底温：散热块只抽离过剩废热，不会把干饭中的蛆团冻成冰块（保证大温差高发电！）
            float minHealthyRise = fed ? Math.min(20.0f, (float) (Math.pow(effMass, 0.55) * 3.0)) : 0.0f;
            float netRise = Math.max(minHealthyRise, rawRise - be.normalIceRelief - be.cryoRelief);
            float externalHeatPenalty = Math.max(0.0f, be.coldTemp - ambient) * 0.55f;
            targetHot = ambient + netRise + externalHeatPenalty;
        }
        be.hotTemp = Mth.lerp(0.045f, be.hotTemp, targetHot);

        // 6. 消耗底物并喂养舱内活体蛆娘
        if (fed && count > 0) {
            int artCount = Math.max(0, count - be.wildMaggotCount);
            double efficiency = (be.substrateType == SUBSTRATE_TYPE_SWEET)
                    ? (1.0 - 0.25 * (artCount / (double) count))
                    : 1.0;
            int drain = Math.max(1, (int) Math.round(count * 0.45 * efficiency));
            be.substrateFuel = Math.max(0, be.substrateFuel - drain);

            // 按实体 ID 分 4 批错峰同步饥饿/胃容物/进食心情，且仅在值确实变化时写入，避免 64 只同帧触发网络包尖峰
            if (insideMaggots != null) {
                int bucket = (step / 10) & 3;
                int stomach = be.substrateType == SUBSTRATE_TYPE_ROT
                        ? MaggotEntity.STOMACH_ROT_GREEN : MaggotEntity.STOMACH_SWEET_PINK;
                for (MaggotEntity m : insideMaggots) {
                    if ((m.getId() & 3) != bucket) continue;
                    if (m.getHunger() < 85) {
                        m.setHunger(Math.min(100, m.getHunger() + 12));
                    }
                    if (m.getStomachContent() != stomach) {
                        m.setStomachContent(stomach, 160);
                    }
                    if (m.getMoodState() != MaggotEntity.MOOD_FEAST) {
                        m.playTransientMood(MaggotEntity.MOOD_FEAST, 80);
                    }
                }
            }
        }

        // 7. 塞贝克温差发电功率（含舱体导热损耗系数 conductionEff —— 越往外越低，但装海量蛆娘依然可叠加更高总功率！）
        float deltaT = be.getDeltaT();
        long generated = 0L;
        if (count > 0 && effMass > 0.0f && deltaT >= 1.5f) {
            double seebeck = Math.pow(deltaT, 1.35) * (0.65 + 0.15 * effMass) * conductionEff;
            double glowMultiplier = 1.0 + Math.min(0.45, be.glowMaggotCount * 0.03);
            double fedMultiplier = fed ? 1.25 : 0.20;
            generated = Math.max(1L, Math.round(seebeck * glowMultiplier * fedMultiplier));
        }
        be.lastOutputFe = generated;
        if (generated > 0L && be.energy < BUFFER_CAPACITY) {
            be.energy = Math.min(BUFFER_CAPACITY, be.energy + generated);
            be.setChanged();
            be.dirtySync = true;
        }

        // 8. 高温过热惩罚：超过耐热阈值后，蛆娘会持续受到灼伤甚至被热死！
        if (be.heatWarnCooldown > 0) {
            be.heatWarnCooldown--;
        }
        if (be.hotTemp >= be.getOverheatThreshold() && count > 0) {
            be.overheatTicks++;
            if (time % 6L == 0L) {
                sl.sendParticles(ParticleTypes.CLOUD, b.centerX(), pos.getY() + b.innerHeight() + 0.3, b.centerZ(),
                        4, b.innerWidth() * 0.35, 0.2, b.innerDepth() * 0.35, 0.04);
                sl.sendParticles(ParticleTypes.FLAME, b.centerX(), pos.getY() + 1.3, b.centerZ(),
                        2, b.innerWidth() * 0.3, 0.2, b.innerDepth() * 0.3, 0.02);
            }
            if (be.overheatTicks >= 30) {
                be.overheatTicks = 0;
                be.applyOverheatPenalty(sl, pos, b);
            }
        } else {
            be.overheatTicks = Math.max(0, be.overheatTicks - 1);
        }

        // 9. 自动向外推电（核心四周 + 底盘边界所有金属块都能接蓄电舱/电线/培养箱/神经索！）
        if (be.energy > 0L) {
            long pushed = JREnergyBridge.distributeEnergy(sl, pos, be, MAX_EXTRACT, false);
            if (be.energy > 0L) {
                pushed += be.distributeFromBasePerimeter(sl, pos, b, MAX_EXTRACT - pushed);
            }
            if (pushed > 0L) {
                be.dirtySync = true;
            }
        }

        // 10. 氛围粒子 & 音效
        if (count > 0 && time % 16L == 0L) {
            double sx = Math.max(0.3, b.innerWidth() * 0.42);
            double sz = Math.max(0.3, b.innerDepth() * 0.42);
            DustParticleOptions dust = be.glowMaggotCount > 0 ? GLOW_CYAN_DUST
                    : (be.wildMaggotCount * 2 >= count && be.substrateType == SUBSTRATE_TYPE_ROT
                    ? ROT_GREEN_DUST : HEAT_PINK_DUST);
            sl.sendParticles(dust, b.centerX(), pos.getY() + 1.5, b.centerZ(),
                    Math.min(12, 2 + count / 2), sx, 0.35, sz, 0.02);
            if (generated >= 120L) {
                sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5,
                        3, 0.35, 0.15, 0.35, 0.03);
            }
        }
        if (count >= 4 && fed && time % 90L == 0L) {
            sl.playSound(null, pos, JRSounds.MAGGOT_SWARM_WRIGGLE, SoundSource.BLOCKS, 0.4f, 1.05f);
        }

        be.updateBlockStateAndSync(sl, pos, state, step);
    }

    private long distributeFromBasePerimeter(ServerLevel sl, BlockPos core, MultiblockBounds b, long budget) {
        if (budget <= 0L || energy <= 0L) return 0L;
        int baseY = core.getY();
        long remaining = Math.min(budget, energy);
        long total = 0L;
        for (int x = b.minX(); x <= b.maxX() && remaining > 0L; x++) {
            for (int z = b.minZ(); z <= b.maxZ() && remaining > 0L; z++) {
                if (x > b.minX() && x < b.maxX() && z > b.minZ() && z < b.maxZ()) continue;
                BlockPos baseBlock = new BlockPos(x, baseY, z);
                if (baseBlock.equals(core)) continue;
                long sent = JREnergyBridge.distributeEnergy(sl, baseBlock, this, remaining, false);
                if (sent > 0L) {
                    remaining -= sent;
                    total += sent;
                }
            }
        }
        return total;
    }

    private List<MaggotEntity> findLiveMaggotsInChamber(ServerLevel sl) {
        if (bounds == null) return List.of();
        return sl.getEntitiesOfClass(MaggotEntity.class, bounds.innerBox(worldPosition.getY()),
                m -> m.isAlive() && !m.isDancing() && !m.isClinging() && !m.isBeingCooked());
    }

    private void updateLiveSwarmStats(List<MaggotEntity> inside, BlockPos core, MultiblockBounds b) {
        int cap = b.maxTrackedMaggots();
        int total = Math.min(cap, inside.size());
        int wild = 0;
        int glow = 0;
        float effMassSum = 0.0f;
        float spatialSum = 0.0f;

        double cx = core.getX() + 0.5;
        double cy = core.getY() + 1.0;
        double cz = core.getZ() + 0.5;

        // 舱内所有活体蛆娘全部标记发电值班状态（每 10 tick 续期 60 tick），防止主人走远时被传送出反应舱！
        for (MaggotEntity m : inside) {
            m.markReactorDuty(60);
        }

        for (int i = 0; i < total; i++) {
            MaggotEntity m = inside.get(i);
            if (m.isWild()) wild++;
            if (m.getFlavorType() == MaggotEntity.FLAVOR_GLOW) glow++;

            double dist = Math.sqrt(m.distanceToSqr(cx, cy, cz));
            float distEff = distanceEfficiency(dist);
            spatialSum += distEff;
            effMassSum += distEff * (m.isHyperBloated() ? 1.25f : 1.0f);
        }
        float avgSpatial = total > 0 ? (spatialSum / total) : 1.0f;

        if (total != liveMaggotCount || wild != wildMaggotCount || glow != glowMaggotCount
                || Math.abs(effMassSum - effectiveMaggotMass) > 0.05f) {
            liveMaggotCount = total;
            wildMaggotCount = wild;
            glowMaggotCount = glow;
            effectiveMaggotMass = effMassSum;
            averageSpatialEfficiency = avgSpatial;
            dirtySync = true;
        }
    }

    private void consumeDroppedFoodInChamber(ServerLevel sl, List<MaggotEntity> inside, MultiblockBounds b) {
        if (inside.isEmpty() || substrateFuel >= MAX_SUBSTRATE - 240) return;
        List<ItemEntity> drops = sl.getEntitiesOfClass(ItemEntity.class, b.innerBox(worldPosition.getY()),
                it -> it.isAlive() && substrateValueFor(it.getItem()) > 0);
        if (drops.isEmpty()) return;

        for (ItemEntity itemEntity : drops) {
            if (substrateFuel >= MAX_SUBSTRATE - 240) break;
            ItemStack stack = itemEntity.getItem();
            int val = substrateValueFor(stack);
            if (val <= 0) continue;
            boolean isHoney = stack.is(Items.HONEY_BOTTLE);
            if (feedSubstrate(stack)) {
                stack.shrink(1);
                if (stack.isEmpty()) {
                    itemEntity.discard();
                } else {
                    itemEntity.setItem(stack);
                }
                if (isHoney) {
                    Containers.dropItemStack(sl, itemEntity.getX(), itemEntity.getY() + 0.3, itemEntity.getZ(),
                            new ItemStack(Items.GLASS_BOTTLE));
                }
                sl.playSound(null, itemEntity.blockPosition(), SoundEvents.GENERIC_EAT.value(),
                        SoundSource.BLOCKS, 0.55f, 1.25f);
                sl.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                        itemEntity.getX(), itemEntity.getY() + 0.25, itemEntity.getZ(),
                        4, 0.22, 0.15, 0.22, 0.02);
            }
        }
    }

    /**
     * 高温惩罚：反应堆超过耐热上限后，舱内蛆娘会因高温热应激持续受到烫伤，严重不散热时甚至会热死！
     */
    private void applyOverheatPenalty(ServerLevel sl, BlockPos pos, MultiblockBounds b) {
        List<MaggotEntity> inside = findLiveMaggotsInChamber(sl);
        if (inside.isEmpty()) return;

        float excess = Math.max(0.0f, this.hotTemp - getOverheatThreshold());
        float damage = 2.0f + Math.min(8.0f, excess * 0.55f);
        int victims = excess >= 8.0f ? Math.min(3, inside.size()) : (excess >= 4.0f ? Math.min(2, inside.size()) : 1);

        boolean anyDied = false;
        for (int i = 0; i < victims && !inside.isEmpty(); i++) {
            MaggotEntity victim = inside.remove(sl.getRandom().nextInt(inside.size()));
            if (!victim.isAlive()) continue;
            victim.hurtServer(sl, sl.damageSources().hotFloor(), damage);
            victim.setDeltaMovement((sl.getRandom().nextDouble() - 0.5) * 0.22, 0.32, (sl.getRandom().nextDouble() - 0.5) * 0.22);
            victim.hurtMarked = true;
            if (victim.isAlive()) {
                victim.playTransientMood(MaggotEntity.MOOD_COOKING_STRUGGLE, 45);
            } else {
                anyDied = true;
            }
            sl.sendParticles(ParticleTypes.SMOKE, victim.getX(), victim.getY() + 0.4, victim.getZ(),
                    6, 0.22, 0.2, 0.22, 0.03);
            sl.sendParticles(ParticleTypes.FLAME, victim.getX(), victim.getY() + 0.35, victim.getZ(),
                    3, 0.18, 0.15, 0.18, 0.02);
        }

        // 每次喷出高温蒸汽略微泄压 1.2°C
        this.hotTemp = Math.max(24.0f, this.hotTemp - 1.2f);
        sl.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.65f, 1.25f);
        sl.sendParticles(ParticleTypes.CLOUD, b.centerX(), pos.getY() + b.innerHeight() + 0.4, b.centerZ(),
                12, b.innerWidth() * 0.35, 0.25, b.innerDepth() * 0.35, 0.05);

        if (anyDied || heatWarnCooldown <= 0) {
            heatWarnCooldown = 80;
            String msg = anyDied
                    ? String.format(Locale.ROOT, "§c☠ 严重过热（%.1f°C）！反应堆里有蛆娘被活活热死了——快贴「极寒超导散热块」或减少蛆娘！", this.hotTemp)
                    : String.format(Locale.ROOT, "§c⚠ 反应堆过热（%.1f°C）！舱内蛆娘正在被烫伤——请加装「极寒超导散热块」散热！", this.hotTemp);
            for (ServerPlayer sp : sl.getEntitiesOfClass(ServerPlayer.class, new AABB(pos).inflate(18.0))) {
                sp.sendOverlayMessage(Component.literal(msg));
            }
        }
    }

    private void updateBlockStateAndSync(ServerLevel sl, BlockPos pos, BlockState state, long time) {
        if (time % 10L != 0L) return;
        boolean active = isMultiblockFormed() && lastOutputFe > 0L;
        boolean overheat = isOverheating();
        if (state.getBlock() instanceof MaggotThermoReactorBlock
                && (state.getValue(MaggotThermoReactorBlock.ACTIVE) != active
                || state.getValue(MaggotThermoReactorBlock.OVERHEATING) != overheat)) {
            sl.setBlock(pos, state
                    .setValue(MaggotThermoReactorBlock.ACTIVE, active)
                    .setValue(MaggotThermoReactorBlock.OVERHEATING, overheat), Block.UPDATE_ALL);
        } else if (dirtySync) {
            syncNow();
        }
        dirtySync = false;
    }

    private static float computeAmbientTemp(ServerLevel level, BlockPos pos) {
        if (level.dimension().equals(Level.NETHER)) return 45.0f;
        if (level.dimension().equals(Level.END)) return 12.0f;
        float biomeTemp = level.getBiome(pos).value().getBaseTemperature();
        if (biomeTemp < 0.2f) return 6.0f;
        if (biomeTemp >= 1.5f) return 32.0f;
        return 20.0f;
    }

    /**
     * 扫描自由尺寸多方块底盘下方与四面外壁外圈的冷端散热方块（支持普通冰/蓝冰及高阶「极寒超导散热块」）。
     *
     * @return {@code [coldTemp, activeCryoRelief]}
     */
    private static float[] computeFreeformColdProfile(ServerLevel level, BlockPos core, MultiblockBounds b, float ambient) {
        int baseY = core.getY();
        float coldest = ambient;
        float weightedNormalCooling = 0.0f;
        float weightedCryoCooling = 0.0f;
        float heatPenalty = 0.0f;

        // 1. 底盘下方 y = baseY - 1
        for (int x = b.minX(); x <= b.maxX(); x++) {
            for (int z = b.minZ(); z <= b.maxZ(); z++) {
                BlockPos p = new BlockPos(x, baseY - 1, z);
                float[] res = sampleThermalBlock(level.getBlockState(p), ambient);
                if (res[1] > 0f) {
                    float w = distanceEfficiency(Math.sqrt(p.distSqr(core)));
                    float effTemp = Mth.lerp(w, ambient, res[0]);
                    if (effTemp < coldest) coldest = effTemp;
                    if (res[3] > 0f) {
                        weightedCryoCooling += w * res[1];
                    } else {
                        weightedNormalCooling += w * res[1];
                    }
                }
                heatPenalty += res[2];
            }
        }

        // 2. 四面外壁外侧 (x = minX-1 / maxX+1, z = minZ-1 / maxZ+1, y = baseY .. baseY + innerHeight)
        for (int y = baseY; y <= baseY + b.innerHeight(); y++) {
            for (int x = b.minX(); x <= b.maxX(); x++) {
                for (int z : new int[]{b.minZ() - 1, b.maxZ() + 1}) {
                    BlockPos p = new BlockPos(x, y, z);
                    float[] res = sampleThermalBlock(level.getBlockState(p), ambient);
                    if (res[1] > 0f) {
                        float w = distanceEfficiency(Math.sqrt(p.distSqr(core)));
                        float effTemp = Mth.lerp(w, ambient, res[0]);
                        if (effTemp < coldest) coldest = effTemp;
                        if (res[3] > 0f) {
                            weightedCryoCooling += w * res[1];
                        } else {
                            weightedNormalCooling += w * res[1];
                        }
                    }
                    heatPenalty += res[2];
                }
            }
            for (int z = b.minZ(); z <= b.maxZ(); z++) {
                for (int x : new int[]{b.minX() - 1, b.maxX() + 1}) {
                    BlockPos p = new BlockPos(x, y, z);
                    float[] res = sampleThermalBlock(level.getBlockState(p), ambient);
                    if (res[1] > 0f) {
                        float w = distanceEfficiency(Math.sqrt(p.distSqr(core)));
                        float effTemp = Mth.lerp(w, ambient, res[0]);
                        if (effTemp < coldest) coldest = effTemp;
                        if (res[3] > 0f) {
                            weightedCryoCooling += w * res[1];
                        } else {
                            weightedNormalCooling += w * res[1];
                        }
                    }
                    heatPenalty += res[2];
                }
            }
        }

        // 普通冰/蓝冰夹套最低降温至 -28°C，被动排热上限 18°C（能稳住 ~12~16 只，但 24~64 只压不住）；
        // 极寒超导散热块可深冷至 -85°C，主动排热上限 90°C（铺底或围边即可稳压 32~64 只满载大缸！）
        if (weightedNormalCooling > 1.0f) {
            coldest = Math.max(-28.0f, coldest - Math.min(8.0f, (weightedNormalCooling - 1.0f) * 0.85f));
        }
        if (weightedCryoCooling > 0.0f) {
            coldest = Math.max(-85.0f, Math.min(coldest, -55.0f) - Math.min(30.0f, weightedCryoCooling * 1.4f));
        }
        float passiveIceRelief = Math.min(18.0f, weightedNormalCooling * 2.1f);
        float activeCryoRelief = Math.min(90.0f, weightedCryoCooling * 3.2f);
        return new float[]{coldest + Math.min(45.0f, heatPenalty), passiveIceRelief, activeCryoRelief};
    }

    /** 返回 {@code [targetColdTemp, coolingWeight, heatPenalty, isCryoFlag]} */
    private static float[] sampleThermalBlock(BlockState ns, float ambient) {
        if (ns.getBlock() instanceof MaggotCryoCoolerBlock) return new float[]{-55.0f, 3.0f, 0f, 1f};
        if (ns.is(Blocks.BLUE_ICE)) return new float[]{-20.0f, 1.0f, 0f, 0f};
        if (ns.is(Blocks.PACKED_ICE)) return new float[]{-12.0f, 0.8f, 0f, 0f};
        if (ns.is(Blocks.ICE) || ns.is(Blocks.FROSTED_ICE)) return new float[]{-6.0f, 0.6f, 0f, 0f};
        if (ns.is(Blocks.POWDER_SNOW) || ns.is(Blocks.SNOW_BLOCK)) return new float[]{-2.0f, 0.5f, 0f, 0f};
        if (ns.is(Blocks.WATER) || ns.is(Blocks.WATER_CAULDRON)) return new float[]{8.0f, 0.35f, 0f, 0f};
        if (ns.is(Blocks.LAVA) || ns.is(Blocks.MAGMA_BLOCK) || ns.is(Blocks.FIRE)
                || ns.is(Blocks.SOUL_FIRE) || ns.is(Blocks.CAMPFIRE) || ns.is(Blocks.SOUL_CAMPFIRE)) {
            return new float[]{ambient, 0f, 14.0f, 0f};
        }
        return new float[]{ambient, 0f, 0f, 0f};
    }

    public void syncNow() {
        setChanged();
        if (level instanceof ServerLevel sl) {
            sl.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
        }
    }

    // ===== WorldlyContainer（支持漏斗自动喂腐肉/甜食） =====

    @Override
    public int[] getSlotsForFace(Direction side) {
        return HOPPER_SLOTS;
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction dir) {
        return slot == 0 && substrateValueFor(stack) > 0;
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction dir) {
        return false;
    }

    @Override
    public int getContainerSize() {
        return 1;
    }

    @Override
    public boolean isEmpty() {
        return hopperInput.isEmpty();
    }

    @Override
    public ItemStack getItem(int slot) {
        return slot == 0 ? hopperInput : ItemStack.EMPTY;
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        if (slot != 0 || hopperInput.isEmpty()) return ItemStack.EMPTY;
        ItemStack split = hopperInput.split(amount);
        setChanged();
        return split;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        if (slot != 0) return ItemStack.EMPTY;
        ItemStack old = hopperInput;
        hopperInput = ItemStack.EMPTY;
        return old;
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        if (slot != 0) return;
        hopperInput = stack;
        if (hopperInput.getCount() > getMaxStackSize()) {
            hopperInput.setCount(getMaxStackSize());
        }
        setChanged();
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }

    @Override
    public void clearContent() {
        hopperInput = ItemStack.EMPTY;
        setChanged();
    }

    // ===== 序列化与客户端同步 =====

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putLong("Energy", energy);
        out.putInt("SubstrateFuel", substrateFuel);
        out.putInt("SubstrateType", substrateType);
        out.putFloat("HotTemp", hotTemp);
        out.putFloat("ColdTemp", coldTemp);
        out.putInt("LiveMaggotCount", liveMaggotCount);
        out.putFloat("EffectiveMaggotMass", effectiveMaggotMass);
        out.putFloat("AverageSpatialEfficiency", averageSpatialEfficiency);
        out.putInt("WildMaggotCount", wildMaggotCount);
        out.putInt("GlowMaggotCount", glowMaggotCount);
        out.putLong("LastOutputFe", lastOutputFe);
        out.putInt("OverheatTicks", overheatTicks);
        if (!hopperInput.isEmpty()) {
            out.store("HopperInput", ItemStack.OPTIONAL_CODEC, hopperInput);
        }
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        energy = Math.max(0L, Math.min(BUFFER_CAPACITY, in.getLongOr("Energy", 0L)));
        substrateFuel = Math.max(0, Math.min(MAX_SUBSTRATE, in.getIntOr("SubstrateFuel", 0)));
        substrateType = in.getIntOr("SubstrateType", SUBSTRATE_TYPE_MIXED);
        hotTemp = in.getFloatOr("HotTemp", 20.0f);
        coldTemp = in.getFloatOr("ColdTemp", 20.0f);
        liveMaggotCount = Math.max(0, in.getIntOr("LiveMaggotCount", 0));
        effectiveMaggotMass = Math.max(0.0f, in.getFloatOr("EffectiveMaggotMass", 0.0f));
        averageSpatialEfficiency = Mth.clamp(in.getFloatOr("AverageSpatialEfficiency", 1.0f), 0.1f, 1.0f);
        wildMaggotCount = Math.max(0, in.getIntOr("WildMaggotCount", 0));
        glowMaggotCount = Math.max(0, in.getIntOr("GlowMaggotCount", 0));
        lastOutputFe = Math.max(0L, in.getLongOr("LastOutputFe", 0L));
        overheatTicks = Math.max(0, in.getIntOr("OverheatTicks", 0));
        hopperInput = in.read("HopperInput", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
        saveAdditional(out);
        return out.buildResult();
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
