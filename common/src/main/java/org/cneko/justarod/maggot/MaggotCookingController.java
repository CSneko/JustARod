package org.cneko.justarod.maggot;

import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.cneko.justarod.item.JRItems;
import org.cneko.justarod.sound.JRSounds;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * 活体蛆娘烹饪总控：
 * <ul>
 *   <li>直接将活体蛆娘推/掉/滚进热厨具，或潜行右键把身上贴着的蛆娘一把揪下来丢进锅里；</li>
 *   <li>活体实体留在锅内真实渲染：全程可见发抖、扒拉锅沿、蹬腿拍水、挤眼求助、呆毛铃铛狂颤等细节；</li>
 *   <li>支持空手随时捞出营救、撒配菜调味、野生蛆娘半路爆锅越狱、砧板厨刀活造刺身、以及牛奶+蜂蜜「温泉泡澡」反转彩蛋！</li>
 * </ul>
 */
public final class MaggotCookingController {

    private static final DustParticleOptions PINK_STEAM = new DustParticleOptions(0xFFA8CC, 0.9f);
    private static final DustParticleOptions HONEY_GOLD = new DustParticleOptions(0xF6C445, 0.9f);
    private static final DustParticleOptions ROT_GREEN = new DustParticleOptions(0x7DA14B, 0.95f);
    private static final DustParticleOptions GLOW_CYAN = new DustParticleOptions(0x5EEAD4, 0.9f);
    private static final DustParticleOptions MILK_WHITE = new DustParticleOptions(0xFFF6EC, 0.95f);

    public static final int DEFAULT_SIMMER_DURATION = 220;   // 11 秒炖煮挣扎演出
    public static final int DEFAULT_SKILLET_DURATION = 180;  // 9 秒铁板/营火滋滋炙烤

    private MaggotCookingController() {
    }

    public static void init() {
        UseBlockCallback.EVENT.register(MaggotCookingController::onUseBlock);
    }

    /**
     * 玩家对着任意热厨具交互时的统一软联动钩子：
     * <ol>
     *   <li>身上贴着活体蛆娘 + 潜行空手右键任意有效厨具 → 一把揪下来直接丢进锅里！</li>
     *   <li>锅里已经有正在挣扎的蛆娘 + 手持调味料右键原版/农夫乐事厨具 → 直接往锅里撒调味料！</li>
     * </ol>
     */
    private static InteractionResult onUseBlock(Player player, Level level, InteractionHand hand,
                                                net.minecraft.world.phys.BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        BlockPos pos = hit.getBlockPos();
        MaggotCookingCompat.CookwareKind kind = MaggotCookingCompat.getActiveCookware(level, pos);
        if (!kind.isValid()) return InteractionResult.PASS;

        ItemStack stack = player.getItemInHand(hand);

        // 1. 身上贴着活体蛆娘 + 潜行空手右键厨具 -> 直接丢进去！
        if ((player.isCrouching() || player.isShiftKeyDown()) && stack.isEmpty()) {
            if (!level.isClientSide() && level instanceof ServerLevel sl) {
                List<MaggotEntity> clinging = MaggotEntity.getClingingMaggotsOn(sl, player);
                if (!clinging.isEmpty()) {
                    MaggotEntity victim = clinging.getFirst();
                    if (tryStartCooking(sl, victim, pos, player)) {
                        return InteractionResult.SUCCESS;
                    }
                }
            } else {
                // 客户端仅当附近确有贴身蛆娘时返回 SUCCESS 播放挥手
                List<MaggotEntity> near = level.getEntitiesOfClass(MaggotEntity.class,
                        player.getBoundingBox().inflate(2.5),
                        m -> m.isClinging() && m.getClingHostId() == player.getId());
                if (!near.isEmpty()) {
                    return InteractionResult.SUCCESS;
                }
            }
        }

        // 2. 若是非本模组炖锅（例如原版炼药锅/营火/农夫乐事厨锅·煎锅），锅内已有正在烹煮的蛆娘且手持调味料 -> 撒料！
        if (kind != MaggotCookingCompat.CookwareKind.JR_POT && !stack.isEmpty()) {
            String seasoning = MaggotCookingCompat.identifySeasoning(stack);
            if (!seasoning.isEmpty()) {
                MaggotEntity inside = findCookingMaggotAt(level, pos);
                if (inside != null) {
                    if (!level.isClientSide() && level instanceof ServerLevel sl) {
                        addSeasoningToCookingMaggot(sl, inside, player, stack, seasoning);
                    }
                    return InteractionResult.SUCCESS;
                }
            }
        }

        return InteractionResult.PASS;
    }

    /** 检查指定厨具方块位置是否已经有一只正在烹煮的蛆娘 */
    @Nullable
    public static MaggotEntity findCookingMaggotAt(Level level, BlockPos pos) {
        AABB box = new AABB(pos).inflate(0.85, 1.35, 0.85);
        List<MaggotEntity> list = level.getEntitiesOfClass(MaggotEntity.class, box,
                m -> m.isAlive() && m.isBeingCooked() && pos.equals(m.getCookingPotPos()));
        return list.isEmpty() ? null : list.getFirst();
    }

    /**
     * 物理自动入锅检测：把活蛆娘直接推上去、保龄球滚进去、或者从上方扔进锅/炼药锅/营火/农夫乐事厨具时，
     * 自动捕获进锅开始发抖挣扎！
     */
    public static boolean tryCaptureNearbyHotCookware(ServerLevel level, MaggotEntity maggot) {
        if (maggot.isBeingCooked() || maggot.isClinging() || maggot.getCookingEscapeCooldown() > 0) {
            return false;
        }
        BlockPos feet = maggot.blockPosition();
        BlockPos below = feet.below();
        BlockPos candidate = null;

        if (isAutoCaptureCookware(level, feet, maggot)) {
            candidate = feet;
        } else if (isAutoCaptureCookware(level, below, maggot)) {
            candidate = below;
        }
        if (candidate == null) return false;

        Player nearestPlayer = level.getNearestPlayer(maggot, 8.0);
        return tryStartCooking(level, maggot, candidate, nearestPlayer);
    }

    private static boolean isAutoCaptureCookware(ServerLevel level, BlockPos pos, MaggotEntity maggot) {
        MaggotCookingCompat.CookwareKind kind = MaggotCookingCompat.getActiveCookware(level, pos);
        if (!kind.isValid()) return false;
        // 避免和已占用厨具冲突；本模组炖锅若已有出锅成品待取走则先不吸新实体
        if (findCookingMaggotAt(level, pos) != null) return false;
        if (kind == MaggotCookingCompat.CookwareKind.JR_POT) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof MaggotCookingPotBlockEntity pot && !pot.getFinishedDish().isEmpty()) {
                return false;
            }
        }
        // 实体水平中心需贴近厨具口（半径 0.56 格内），防止路过旁边就被误吸
        double dx = maggot.getX() - (pos.getX() + 0.5);
        double dz = maggot.getZ() - (pos.getZ() + 0.5);
        double dy = maggot.getY() - pos.getY();
        return (dx * dx + dz * dz) <= 0.34 && dy >= -0.15 && dy <= 1.18;
    }

    /** 将指定活体蛆娘正式投入厨具，进入发抖与挣扎状态！ */
    public static boolean tryStartCooking(ServerLevel level, MaggotEntity maggot, BlockPos cookwarePos, @Nullable Player chef) {
        MaggotCookingCompat.CookwareKind kind = MaggotCookingCompat.getActiveCookware(level, cookwarePos);
        if (!kind.isValid()) return false;
        if (findCookingMaggotAt(level, cookwarePos) != null) {
            if (chef instanceof ServerPlayer sp) {
                sp.sendOverlayMessage(Component.literal("§e这口厨具里已经有一只正在扑腾挣扎的蛆娘啦！"));
            }
            return false;
        }
        if (kind == MaggotCookingCompat.CookwareKind.JR_POT) {
            BlockEntity be = level.getBlockEntity(cookwarePos);
            if (be instanceof MaggotCookingPotBlockEntity pot && !pot.getFinishedDish().isEmpty()) {
                if (chef instanceof ServerPlayer sp) {
                    sp.sendOverlayMessage(Component.literal("§e锅里还有刚做好的料理没端出来，先右键盛出吧！"));
                }
                return false;
            }
        }

        if (maggot.isClinging()) {
            maggot.detachFromHost(false);
        }
        maggot.setOrderedToSit(false);
        maggot.getNavigation().stop();
        maggot.getCookingSeasonings().clear();

        // 若是本模组炖锅，继承锅内已加配菜并同步炖锅沸腾状态
        if (kind == MaggotCookingCompat.CookwareKind.JR_POT
                && level.getBlockEntity(cookwarePos) instanceof MaggotCookingPotBlockEntity pot) {
            maggot.getCookingSeasonings().addAll(pot.getSeasonings());
            pot.setCookingActive(true);
        }

        int mode = kind.defaultCookMode;
        // 彩蛋检测：已驯服粉白蛆娘 + 牛奶与甜食组合进入炖锅 -> 温泉泡澡反转路线！
        if (mode == MaggotEntity.COOK_MODE_SIMMER
                && !maggot.isWild()
                && maggot.isTame()
                && MaggotCookingCompat.isOnsenSeasoningCombo(maggot.getCookingSeasonings())) {
            mode = MaggotEntity.COOK_MODE_ONSEN;
        }

        int duration = (mode == MaggotEntity.COOK_MODE_SKILLET) ? DEFAULT_SKILLET_DURATION : DEFAULT_SIMMER_DURATION;
        maggot.setCookModeInternal(mode);
        maggot.setCookProgressInternal(1);
        maggot.setCookingPotPos(cookwarePos.immutable());
        maggot.setCookingChefUuid(chef != null ? chef.getUUID() : null);
        maggot.setCookingTicks(0);
        maggot.setCookingDuration(duration);
        maggot.setCookingEscapeChecked(false);
        maggot.setMoodState(MaggotEntity.MOOD_COOKING_STRUGGLE);
        maggot.setPoseState(MaggotPoseState.SIT);
        maggot.noPhysics = true;
        maggot.setNoGravity(true);

        // 锁定到厨具正中并朝向厨师
        double anchorX = cookwarePos.getX() + 0.5;
        double anchorY = cookwarePos.getY() + kind.entityOffsetY;
        double anchorZ = cookwarePos.getZ() + 0.5;
        maggot.setPos(anchorX, anchorY, anchorZ);
        maggot.setDeltaMovement(Vec3.ZERO);
        if (chef != null) {
            faceEntityToward(maggot, chef.getX(), chef.getZ());
        }

        // 入锅第一瞬间演出音效与水花/油星
        if (mode == MaggotEntity.COOK_MODE_SKILLET) {
            level.playSound(null, cookwarePos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.7f, 1.35f);
            level.playSound(null, cookwarePos, JRSounds.MAGGOT_SWARM_WRIGGLE, SoundSource.NEUTRAL, 0.85f, 1.35f);
            level.sendParticles(ParticleTypes.SMOKE, anchorX, anchorY + 0.25, anchorZ, 16, 0.25, 0.12, 0.25, 0.03);
            level.sendParticles(ParticleTypes.FLAME, anchorX, anchorY + 0.1, anchorZ, 8, 0.22, 0.08, 0.22, 0.02);
        } else if (mode == MaggotEntity.COOK_MODE_CUTTING_BOARD) {
            level.playSound(null, cookwarePos, SoundEvents.SLIME_SQUISH_SMALL, SoundSource.NEUTRAL, 0.8f, 1.25f);
            level.playSound(null, cookwarePos, JRSounds.MAGGOT_PURE_CHIME, SoundSource.NEUTRAL, 0.6f, 1.45f);
            level.sendParticles(PINK_STEAM, anchorX, anchorY + 0.25, anchorZ, 10, 0.22, 0.15, 0.22, 0.02);
        } else {
            level.playSound(null, cookwarePos, SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.85f, 1.15f);
            level.playSound(null, cookwarePos, JRSounds.MAGGOT_PURE_CHIME, SoundSource.NEUTRAL, 0.65f, 1.35f);
            level.sendParticles(ParticleTypes.SPLASH, anchorX, anchorY + 0.35, anchorZ, 20, 0.26, 0.15, 0.26, 0.08);
            level.sendParticles(ParticleTypes.BUBBLE_POP, anchorX, anchorY + 0.30, anchorZ, 12, 0.22, 0.12, 0.22, 0.04);
        }

        if (chef instanceof ServerPlayer sp) {
            String name = maggot.getDisplayName().getString();
            String msg = switch (mode) {
                case MaggotEntity.COOK_MODE_SKILLET ->
                        "§6滋啦——！活生生的「" + name + "」跌上了滚烫铁板，吓得疯狂发抖扑腾！（空手右键可把她拎出来救下）";
                case MaggotEntity.COOK_MODE_CUTTING_BOARD ->
                        "§e啪嗒！「" + name + "」被放上了砧板，缩成一团瑟瑟发抖盯着你……（手持厨刀/手术刀右键可活造刺身，空手右键放回）";
                case MaggotEntity.COOK_MODE_ONSEN ->
                        "§d扑通！「" + name + "」掉进了温热的牛奶甜汤里，一开始吓得直哆嗦……";
                default ->
                        "§6扑通！活生生的「" + name + "」被直接丢进了沸腾的锅里，吓得抱紧锅沿拼命发抖挣扎！（空手右键可捞出营救）";
            };
            sp.sendOverlayMessage(Component.literal(msg));
        }
        return true;
    }

    /** 每 tick 驱动锅内活体蛆娘的发抖挣扎、粒子蒸汽、音效、越狱判定、温泉反转与最终出锅！ */
    public static void tickCookingMaggot(ServerLevel level, MaggotEntity maggot) {
        BlockPos pos = maggot.getCookingPotPos();
        if (pos == null) {
            maggot.clearCookingRuntimeState();
            return;
        }
        MaggotCookingCompat.CookwareKind kind = MaggotCookingCompat.getActiveCookware(level, pos);
        if (!kind.isValid()) {
            // 锅被打碎或下面的火熄灭了 -> 放她出来！
            rescueMaggot(level, maggot, null, false);
            return;
        }

        int mode = maggot.getCookMode();
        double anchorX = pos.getX() + 0.5;
        double anchorY = pos.getY() + kind.entityOffsetY;
        double anchorZ = pos.getZ() + 0.5;
        maggot.setPos(anchorX, anchorY, anchorZ);
        maggot.setDeltaMovement(Vec3.ZERO);
        maggot.clearFire();

        // 实时微微转向锅外最近的玩家，让她仰头瑟瑟发抖盯着你！
        Player watcher = level.getNearestPlayer(maggot, 8.0);
        if (watcher != null) {
            faceEntityToward(maggot, watcher.getX(), watcher.getZ());
        }

        // 砧板模式：停留在案板上无限瑟瑟发抖，等待玩家拿厨刀/手术刀切片，或空手抱走
        if (mode == MaggotEntity.COOK_MODE_CUTTING_BOARD) {
            maggot.setMoodState(MaggotEntity.MOOD_COOKING_STRUGGLE);
            maggot.setCookProgressInternal(35);
            if (maggot.tickCount % 22 == 0) {
                level.sendParticles(ParticleTypes.FALLING_WATER, anchorX, anchorY + 0.65, anchorZ, 2, 0.14, 0.08, 0.14, 0.01);
            }
            if (maggot.tickCount % 48 == 0) {
                level.playSound(null, pos, JRSounds.MAGGOT_PURE_CHIME, SoundSource.NEUTRAL, 0.35f, 1.55f);
            }
            return;
        }

        // 动态检查中途是否补加了牛奶+蜂蜜触发温泉反转
        if (mode == MaggotEntity.COOK_MODE_SIMMER
                && !maggot.isWild()
                && maggot.isTame()
                && MaggotCookingCompat.isOnsenSeasoningCombo(maggot.getCookingSeasonings())) {
            mode = MaggotEntity.COOK_MODE_ONSEN;
            maggot.setCookModeInternal(mode);
        }

        int ticks = maggot.getCookingTicks() + 1;
        maggot.setCookingTicks(ticks);
        int duration = Math.max(40, maggot.getCookingDuration());
        int prevProgress = maggot.getCookProgress();
        int progress = Mth.clamp((ticks * 100) / duration, 1, 100);
        maggot.setCookProgressInternal(progress);

        boolean isOnsenRelax = (mode == MaggotEntity.COOK_MODE_ONSEN && progress >= 25);
        maggot.setMoodState(isOnsenRelax ? MaggotEntity.MOOD_COOKING_ONSEN : MaggotEntity.MOOD_COOKING_STRUGGLE);

        // 温泉泡澡反转瞬间演出！
        if (mode == MaggotEntity.COOK_MODE_ONSEN && prevProgress < 25 && progress >= 25) {
            level.playSound(null, pos, JRSounds.MAGGOT_PURE_CHIME, SoundSource.NEUTRAL, 0.85f, 1.32f);
            level.sendParticles(ParticleTypes.HEART, anchorX, anchorY + 0.85, anchorZ, 8, 0.28, 0.22, 0.28, 0.03);
            sendToChefOrWatcher(level, maggot, watcher,
                    "§d♨ 反转！锅里的温热牛奶蜂蜜汤甜香扑鼻——" + maggot.getDisplayName().getString()
                            + "不发抖了，眯着眼把炖锅当成温泉舒舒服服泡了起来！");
        }

        // 阶段实时弹幕风细节提示（15% / 45% / 75%）
        if (!isOnsenRelax) {
            if (prevProgress < 18 && progress >= 18) {
                sendToChefOrWatcher(level, maggot, watcher,
                        mode == MaggotEntity.COOK_MODE_SKILLET
                                ? "§e铁板开始滋滋冒油，" + maggot.getDisplayName().getString() + "烫得小脚乱蹬、全身剧烈发抖……"
                                : "§e汤水开始咕嘟冒泡，" + maggot.getDisplayName().getString() + "扒着锅沿发抖仰头望着你……");
            } else if (prevProgress < 48 && progress >= 48) {
                sendToChefOrWatcher(level, maggot, watcher,
                        mode == MaggotEntity.COOK_MODE_SKILLET
                                ? "§6热气腾腾！" + maggot.getDisplayName().getString() + "在热锅里拼命扭动挣扎，冒出诱人的焦香……"
                                : "§6锅水彻底沸腾！" + maggot.getDisplayName().getString() + "在滚汤里拼命拍打水花、吓得紧闭双眼哆嗦……");
            } else if (prevProgress < 78 && progress >= 78) {
                sendToChefOrWatcher(level, maggot, watcher,
                        "§d香气扑鼻！挣扎渐渐变成细碎战栗，眼看就要熟透出锅了……（此刻仍可空手右键紧急捞出）");
            }
        }

        // 野生灰白蛆娘半路「爆锅越狱」整活机制（~52% 时若没加蜂蜜/牛奶粘住，有 45% 概率顶出锅滚逃！）
        if (maggot.isWild() && !maggot.isCookingEscapeChecked() && progress >= 52
                && (mode == MaggotEntity.COOK_MODE_SIMMER || mode == MaggotEntity.COOK_MODE_SKILLET)) {
            maggot.setCookingEscapeChecked(true);
            boolean stabilized = maggot.getCookingSeasonings().contains("honey")
                    || maggot.getCookingSeasonings().contains("milk")
                    || maggot.getFlavorType() == MaggotEntity.FLAVOR_HONEY
                    || maggot.getHunger() >= 90;
            if (!stabilized && level.getRandom().nextFloat() < 0.45f) {
                triggerPotEscape(level, maggot, pos, watcher);
                return;
            }
        }

        // 持续细节粒子与音效（沸腾泡泡、水花、汗珠/泪滴、油烟、风味微光、湿滑挣扎声与微颤小铃声）
        spawnCookingVisualsAndSounds(level, maggot, pos, anchorX, anchorY, anchorZ, mode, progress, isOnsenRelax);

        // 到达 100% -> 正式出锅！
        if (ticks >= duration) {
            if (mode == MaggotEntity.COOK_MODE_ONSEN) {
                finishOnsenBath(level, maggot, pos, watcher);
            } else {
                finishCookingDish(level, maggot, pos, kind, mode, watcher);
            }
        }
    }

    private static void spawnCookingVisualsAndSounds(ServerLevel level, MaggotEntity maggot, BlockPos pos,
                                                     double ax, double ay, double az,
                                                     int mode, int progress, boolean isOnsenRelax) {
        int tick = maggot.tickCount;
        if (isOnsenRelax) {
            if (tick % 8 == 0) {
                level.sendParticles(MILK_WHITE, ax, ay + 0.35, az, 3, 0.24, 0.12, 0.24, 0.01);
                level.sendParticles(ParticleTypes.CLOUD, ax, ay + 0.55, az, 1, 0.16, 0.08, 0.16, 0.015);
            }
            if (tick % 24 == 0) {
                level.sendParticles(ParticleTypes.HEART, ax, ay + 0.85, az, 2, 0.22, 0.15, 0.22, 0.02);
                level.playSound(null, pos, SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, SoundSource.BLOCKS, 0.45f, 1.3f);
            }
            return;
        }

        // 水花 / 沸泡 / 热油滋滋粒子
        if (mode == MaggotEntity.COOK_MODE_SKILLET) {
            if (tick % 4 == 0) {
                level.sendParticles(ParticleTypes.SMOKE, ax, ay + 0.22, az, 2, 0.24, 0.10, 0.24, 0.02);
                if (progress >= 35) {
                    level.sendParticles(ParticleTypes.SMALL_FLAME, ax, ay + 0.08, az, 1, 0.22, 0.04, 0.22, 0.01);
                }
            }
            if (tick % 9 == 0) {
                level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, ax, ay + 0.55, az, 1, 0.12, 0.08, 0.12, 0.025);
                level.sendParticles(ParticleTypes.FALLING_WATER, ax, ay + 0.62, az, 2, 0.18, 0.08, 0.18, 0.02);
            }
            if (tick % 16 == 0) {
                level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.28f, 1.45f + (progress * 0.004f));
            }
        } else {
            // 炖煮：狂冒沸腾水泡 + 挣扎拍打飞溅水花 + 升腾白汽 + 吓哭的微汗水滴！
            if (tick % 3 == 0) {
                level.sendParticles(ParticleTypes.BUBBLE_POP, ax, ay + 0.26, az, 3, 0.24, 0.08, 0.24, 0.03);
                if (progress < 82) {
                    level.sendParticles(ParticleTypes.SPLASH, ax, ay + 0.34, az, 3, 0.25, 0.12, 0.25, 0.06);
                }
            }
            if (tick % 8 == 0) {
                level.sendParticles(ParticleTypes.CLOUD, ax, ay + 0.56, az, 1, 0.15, 0.08, 0.15, 0.018);
                level.sendParticles(ParticleTypes.FALLING_WATER, ax, ay + 0.72, az, 2, 0.16, 0.08, 0.16, 0.01);
            }
            if (tick % 18 == 0) {
                level.playSound(null, pos, SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, SoundSource.BLOCKS, 0.65f, 0.95f + progress * 0.004f);
            }
        }

        // 风味/汤底专属微光粒子
        if (tick % 10 == 0) {
            DustParticleOptions aroma = pickAromaDust(maggot);
            if (aroma != null) {
                level.sendParticles(aroma, ax, ay + 0.45, az, 3, 0.22, 0.16, 0.22, 0.02);
            }
        }

        // 挣扎的湿软蠕动声 + 哆嗦时胸前小铃铛细碎轻响！
        if (tick % 24 == 0 && progress < 86) {
            level.playSound(null, pos, JRSounds.MAGGOT_SWARM_WRIGGLE, SoundSource.NEUTRAL, 0.55f, 1.25f + progress * 0.003f);
        }
        if (tick % 34 == 0 && !maggot.isWild() && progress < 80) {
            level.playSound(null, pos, JRSounds.MAGGOT_PURE_CHIME, SoundSource.NEUTRAL, 0.40f, 1.48f);
        }
    }

    @Nullable
    private static DustParticleOptions pickAromaDust(MaggotEntity maggot) {
        if (maggot.getFlavorType() == MaggotEntity.FLAVOR_HONEY || maggot.getCookingSeasonings().contains("honey")) {
            return HONEY_GOLD;
        }
        if (maggot.getFlavorType() == MaggotEntity.FLAVOR_GLOW || maggot.getCookingSeasonings().contains("glow")) {
            return GLOW_CYAN;
        }
        if (maggot.getStomachContent() == MaggotEntity.STOMACH_ROT_GREEN || maggot.getCookingSeasonings().contains("rot")) {
            return ROT_GREEN;
        }
        if (maggot.getCookingSeasonings().contains("milk")) {
            return MILK_WHITE;
        }
        return !maggot.isWild() ? PINK_STEAM : null;
    }

    /** 野生蛆娘受热暴走，顶开热气直接从锅里弹出滚逃！ */
    private static void triggerPotEscape(ServerLevel level, MaggotEntity maggot, BlockPos pos, @Nullable Player watcher) {
        clearPotActiveIfJrPot(level, pos);
        maggot.clearCookingRuntimeState();
        maggot.setCookingEscapeCooldown(90);

        double angle = level.getRandom().nextDouble() * Math.PI * 2.0;
        Vec3 dir = new Vec3(Math.cos(angle), 0.0, Math.sin(angle)).normalize();
        maggot.setPos(pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5);
        maggot.setDeltaMovement(dir.x * 0.42, 0.48, dir.z * 0.42);
        maggot.hurtMarked = true;
        maggot.startBowlingRoll(dir.scale(0.55), 42);

        level.playSound(null, pos, SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.9f, 1.35f);
        level.playSound(null, pos, SoundEvents.SLIME_SQUISH, SoundSource.NEUTRAL, 0.9f, 1.4f);
        level.sendParticles(ParticleTypes.SPLASH, pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5, 22, 0.35, 0.25, 0.35, 0.12);
        level.sendParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5, 12, 0.3, 0.2, 0.3, 0.04);

        sendToChefOrWatcher(level, maggot, watcher,
                "§e💥 越狱啦！野生灰白蛆娘被烫急了，一头顶开热气从锅里弹飞滚走！（加蜂蜜黏住或先喂饱再下锅）");
    }

    /** 温泉泡澡反转彩蛋完成：她毫发无伤胖嘟嘟跳出锅外，还留下一碗顶级温泉奶冻（同样参与开锅抽卡！） */
    private static void finishOnsenBath(ServerLevel level, MaggotEntity maggot, BlockPos pos, @Nullable Player watcher) {
        ItemStack pudding = MaggotDishItem.createDish(JRItems.Companion.getMAGGOT_ONSEN_PUDDING(), maggot, MaggotDishItem.METHOD_ONSEN);
        MaggotCulinaryGacha.Rarity rarity = MaggotCulinaryGacha.readRarity(pudding);
        Player chef = resolveChefOrWatcher(level, maggot, watcher);
        deliverFinishedDish(level, pos, pudding);
        MaggotCulinaryGacha.playOpenPotReveal(level, pos, rarity, pudding, chef);

        maggot.clearCookingRuntimeState();
        maggot.setCookingEscapeCooldown(120);
        maggot.setCleanliness(100);
        maggot.setHunger(100);
        maggot.setTrust(Math.min(100, maggot.getTrust() + 15));
        maggot.heal(maggot.getMaxHealth());
        maggot.setPos(pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5);
        maggot.setDeltaMovement(0.12, 0.42, 0.12);
        maggot.hurtMarked = true;
        maggot.playTransientPose(MaggotPoseState.HAPPY, 70);
        maggot.triggerHyperBloat(level, 160);

        level.playSound(null, pos, JRSounds.MAGGOT_PURE_CHIME, SoundSource.BLOCKS, 1.0f, 1.28f);
        level.sendParticles(ParticleTypes.HEART, pos.getX() + 0.5, pos.getY() + 1.15, pos.getZ() + 0.5, 16, 0.4, 0.35, 0.4, 0.04);
        level.sendParticles(MILK_WHITE, pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5, 18, 0.35, 0.25, 0.35, 0.03);

        sendToChefOrWatcher(level, maggot, watcher,
                "§d✦ 叮~「" + maggot.getDisplayName().getString() + "」泡完温泉跳出锅外，回赠了 "
                        + rarity.formattedTag() + " §r" + pudding.getHoverName().getString() + "§d~♡");
    }

    /** 常规活烹 100% 出锅 + 开锅抽卡光柱与播报！ */
    private static void finishCookingDish(ServerLevel level, MaggotEntity maggot, BlockPos pos,
                                          MaggotCookingCompat.CookwareKind kind, int mode, @Nullable Player watcher) {
        String method = (mode == MaggotEntity.COOK_MODE_SKILLET) ? MaggotDishItem.METHOD_SKILLET : MaggotDishItem.METHOD_SIMMER;
        ItemStack dish = MaggotDishItem.createDish(
                mode == MaggotEntity.COOK_MODE_SKILLET
                        ? JRItems.Companion.getMAGGOT_SKILLET_ROAST()
                        : JRItems.Companion.getMAGGOT_SIMMER_SOUP(),
                maggot, method);
        MaggotCulinaryGacha.Rarity rarity = MaggotCulinaryGacha.readRarity(dish);
        Player chef = resolveChefOrWatcher(level, maggot, watcher);

        // 安全掉出蛆娘小背包里的所有玩家物品，绝不吞物
        dropBackpackSafely(level, maggot, pos);
        deliverFinishedDish(level, pos, dish);

        // 开锅抽卡光柱、烟花音效、附赠奖励与出金播报！
        MaggotCulinaryGacha.playOpenPotReveal(level, pos, rarity, dish, chef);
        DustParticleOptions dust = pickAromaDust(maggot);
        if (dust != null) {
            level.sendParticles(dust, pos.getX() + 0.5, pos.getY() + 0.75, pos.getZ() + 0.5, 18, 0.3, 0.25, 0.3, 0.04);
        }

        int stars = MaggotDishItem.getStarRating(dish);
        String starStr = "★".repeat(stars) + "☆".repeat(Math.max(0, 5 - stars));
        sendToChefOrWatcher(level, maggot, watcher,
                "§6✦ 开锅出货！" + rarity.formattedTag() + " §e" + starStr + " §r" + dish.getHoverName().getString()
                        + (kind == MaggotCookingCompat.CookwareKind.JR_POT ? " §7（右键炖锅盛出）" : ""));

        maggot.discard();
    }

    /** 砧板（或潜行持刀）活造刺身一刀出菜 + 抽卡开盘！ */
    private static void sliceIntoLiveSashimi(ServerLevel level, MaggotEntity maggot, Player player, ItemStack knife) {
        BlockPos pos = maggot.getCookingPotPos() != null ? maggot.getCookingPotPos() : maggot.blockPosition();
        maggot.setCookingChefUuid(player.getUUID());
        ItemStack sashimi = MaggotDishItem.createDish(
                JRItems.Companion.getMAGGOT_LIVE_SASHIMI(), maggot, MaggotDishItem.METHOD_SASHIMI);
        MaggotCulinaryGacha.Rarity rarity = MaggotCulinaryGacha.readRarity(sashimi);

        dropBackpackSafely(level, maggot, pos);
        clearPotActiveIfJrPot(level, pos);

        level.playSound(null, pos, SoundEvents.SHEEP_SHEAR, SoundSource.PLAYERS, 0.95f, 1.35f);
        level.playSound(null, pos, SoundEvents.SLIME_SQUISH_SMALL, SoundSource.NEUTRAL, 0.85f, 1.45f);
        level.sendParticles(PINK_STEAM, pos.getX() + 0.5, pos.getY() + 0.4, pos.getZ() + 0.5, 18, 0.25, 0.15, 0.25, 0.04);
        MaggotCulinaryGacha.playOpenPotReveal(level, pos, rarity, sashimi, player);

        if (!player.getInventory().add(sashimi)) {
            spawnItemAtPot(level, pos, sashimi);
        }
        if (player instanceof ServerPlayer sp) {
            int stars = MaggotDishItem.getStarRating(sashimi);
            sp.sendOverlayMessage(Component.literal("§d🔪 唰——！出菜 " + rarity.formattedTag() + " §e" + "★".repeat(stars)
                    + " §r" + sashimi.getHoverName().getString() + " §7（盘里似乎还在微微抽动……）"));
        }
        maggot.discard();
    }

    /** 正在锅里/煎锅/案板上烹煮时的右键交互（营救 / 撒调味料 / 活造刺身） */
    public static InteractionResult handleInteractWhileCooking(MaggotEntity maggot, Player player,
                                                               InteractionHand hand, ItemStack stack) {
        if (maggot.level().isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        ServerLevel sl = (ServerLevel) maggot.level();

        // 1. 持厨刀/手术刀/剑：砧板上直接一刀活造刺身；锅里则需潜行持刀强行捞切！
        if (MaggotCookingCompat.isCulinaryKnife(stack)
                && (maggot.getCookMode() == MaggotEntity.COOK_MODE_CUTTING_BOARD
                || player.isCrouching() || player.isShiftKeyDown())) {
            sliceIntoLiveSashimi(sl, maggot, player, stack);
            return InteractionResult.SUCCESS;
        }

        // 2. 持调味料直接撒进锅里！
        String seasoning = MaggotCookingCompat.identifySeasoning(stack);
        if (!seasoning.isEmpty() && maggot.getCookMode() != MaggotEntity.COOK_MODE_CUTTING_BOARD) {
            addSeasoningToCookingMaggot(sl, maggot, player, stack, seasoning);
            return InteractionResult.SUCCESS;
        }

        // 3. 空手（或其它物品）：立刻从锅里把发抖的她捞出来营救！
        rescueMaggot(sl, maggot, player, true);
        return InteractionResult.SUCCESS;
    }

    public static void addSeasoningToCookingMaggot(ServerLevel level, MaggotEntity maggot, Player player,
                                                   ItemStack stack, String seasoning) {
        if (maggot.getCookingSeasonings().size() >= 4) {
            if (player instanceof ServerPlayer sp) {
                sp.sendOverlayMessage(Component.literal("§e锅里调味料已经加满啦（最多 4 种）！"));
            }
            return;
        }
        maggot.getCookingSeasonings().add(seasoning);
        BlockPos pos = maggot.getCookingPotPos();
        if (pos != null && level.getBlockEntity(pos) instanceof MaggotCookingPotBlockEntity pot) {
            pot.addSeasoningSilent(seasoning);
        }

        // 消耗物品并返还容器
        if (!player.getAbilities().instabuild) {
            ItemStack remainder = MaggotCookingCompat.containerRemainderForSeasoning(stack);
            stack.shrink(1);
            if (!remainder.isEmpty() && !player.getInventory().add(remainder)) {
                player.drop(remainder, false);
            }
        }

        level.playSound(null, maggot.blockPosition(), SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.65f, 1.35f);
        level.sendParticles(ParticleTypes.SPLASH, maggot.getX(), maggot.getY() + 0.4, maggot.getZ(), 10, 0.22, 0.12, 0.22, 0.05);
        if (player instanceof ServerPlayer sp) {
            String extra = MaggotCookingCompat.isOnsenSeasoningCombo(maggot.getCookingSeasonings()) && !maggot.isWild() && maggot.isTame()
                    ? " §d（汤水变得温润奶香，似乎会发生什么反转……）" : "";
            sp.sendOverlayMessage(Component.literal("§a往锅里撒入了「"
                    + MaggotCookingCompat.seasoningDisplayName(seasoning) + "」！" + extra));
        }
    }

    /** 把正在锅里发抖的活体蛆娘捞出来营救！ */
    public static void rescueMaggot(ServerLevel level, MaggotEntity maggot, @Nullable Player rescuer, boolean manualRescue) {
        BlockPos pos = maggot.getCookingPotPos() != null ? maggot.getCookingPotPos() : maggot.blockPosition();
        int prevProg = maggot.getCookProgress();
        boolean wasOnsen = maggot.getCookMode() == MaggotEntity.COOK_MODE_ONSEN && prevProg >= 25;

        clearPotActiveIfJrPot(level, pos);
        maggot.clearCookingRuntimeState();
        maggot.setCookingEscapeCooldown(75);
        maggot.setPos(pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5);
        Vec3 hop = rescuer != null
                ? rescuer.position().subtract(maggot.position()).multiply(1, 0, 1).normalize().scale(0.18)
                : Vec3.ZERO;
        maggot.setDeltaMovement(hop.x, 0.34, hop.z);
        maggot.hurtMarked = true;
        maggot.playTransientPose(wasOnsen ? MaggotPoseState.HAPPY : MaggotPoseState.FALL, 38);
        if (!wasOnsen && prevProg >= 20) {
            maggot.setTrust(Math.max(0, maggot.getTrust() - 8));
        }

        level.playSound(null, pos, SoundEvents.SLIME_SQUISH_SMALL, SoundSource.NEUTRAL, 0.8f, 1.35f);
        level.sendParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5, 10, 0.25, 0.2, 0.25, 0.03);
        if (manualRescue && rescuer instanceof ServerPlayer sp) {
            String name = maggot.getDisplayName().getString();
            sp.sendOverlayMessage(Component.literal(wasOnsen
                    ? "§d你把还没泡够温泉的「" + name + "」捞了出来，她浑身奶香委屈巴巴的~"
                    : "§a你赶紧把浑身冒热气、吓得直哆嗦的「" + name + "」从锅里捞了出来！她惊魂未定地缩成一团……"));
        }
    }

    /** 潜行 + 空碗右键活体蛆娘 -> 活捉进「活体碗装蛆娘」物品，保留全部状态！ */
    public static InteractionResult captureIntoLiveBowl(ServerLevel level, MaggotEntity maggot,
                                                        Player player, InteractionHand hand, ItemStack bowlStack) {
        if (maggot.isClinging()) {
            maggot.detachFromHost(false);
        }
        dropBackpackSafely(level, maggot, maggot.blockPosition());
        ItemStack liveBowl = LiveMaggotBowlItem.captureFrom(maggot);

        if (!player.getAbilities().instabuild) {
            bowlStack.shrink(1);
        }
        if (bowlStack.isEmpty()) {
            player.setItemInHand(hand, liveBowl);
        } else if (!player.getInventory().add(liveBowl)) {
            player.drop(liveBowl, false);
        }

        level.playSound(null, maggot.blockPosition(), SoundEvents.SLIME_SQUISH_SMALL, SoundSource.NEUTRAL, 0.8f, 1.4f);
        level.playSound(null, maggot.blockPosition(), JRSounds.MAGGOT_PURE_CHIME, SoundSource.NEUTRAL, 0.5f, 1.35f);
        level.sendParticles(PINK_STEAM, maggot.getX(), maggot.getY() + 0.45, maggot.getZ(), 10, 0.25, 0.2, 0.25, 0.02);
        if (player instanceof ServerPlayer sp) {
            sp.sendOverlayMessage(Component.literal("§d啵！把活生生的「" + maggot.getDisplayName().getString()
                    + "」装进了木碗里（还在微微蠕动发抖）——右键任意热锅/农夫乐事厨具即可直接下锅！"));
        }
        maggot.discard();
        return InteractionResult.SUCCESS;
    }

    private static void deliverFinishedDish(ServerLevel level, BlockPos pos, ItemStack dish) {
        if (level.getBlockEntity(pos) instanceof MaggotCookingPotBlockEntity pot) {
            pot.setFinishedDish(dish);
            pot.setCookingActive(false);
            pot.clearSeasonings();
        } else {
            spawnItemAtPot(level, pos, dish);
        }
    }

    private static void clearPotActiveIfJrPot(ServerLevel level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof MaggotCookingPotBlockEntity pot) {
            pot.setCookingActive(false);
        }
    }

    private static void spawnItemAtPot(ServerLevel level, BlockPos pos, ItemStack stack) {
        ItemEntity item = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.95, pos.getZ() + 0.5, stack);
        item.setDeltaMovement((level.getRandom().nextDouble() - 0.5) * 0.12, 0.28, (level.getRandom().nextDouble() - 0.5) * 0.12);
        level.addFreshEntity(item);
    }

    private static void dropBackpackSafely(ServerLevel level, MaggotEntity maggot, BlockPos pos) {
        MaggotBackpackContainer bag = maggot.getBackpack();
        for (int i = 0; i < bag.getContainerSize(); i++) {
            ItemStack st = bag.getItem(i);
            if (!st.isEmpty()) {
                Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, st.copy());
                bag.setItem(i, ItemStack.EMPTY);
            }
        }
    }

    private static void faceEntityToward(MaggotEntity maggot, double targetX, double targetZ) {
        double dx = targetX - maggot.getX();
        double dz = targetZ - maggot.getZ();
        if (dx * dx + dz * dz < 1.0e-4) return;
        float targetYaw = (float) (Mth.atan2(dz, dx) * (180.0 / Math.PI)) - 90.0f;
        maggot.setYRot(targetYaw);
        maggot.yBodyRot = targetYaw;
        maggot.yHeadRot = targetYaw;
    }

    @Nullable
    private static Player resolveChefOrWatcher(ServerLevel level, MaggotEntity maggot, @Nullable Player watcher) {
        if (maggot.getCookingChefUuid() != null) {
            Player chef = level.getPlayerByUUID(maggot.getCookingChefUuid());
            if (chef != null && chef.distanceToSqr(maggot) <= 256.0) return chef;
        }
        return watcher;
    }

    private static void sendToChefOrWatcher(ServerLevel level, MaggotEntity maggot, @Nullable Player watcher, String text) {
        ServerPlayer target = null;
        if (maggot.getCookingChefUuid() != null && level.getPlayerByUUID(maggot.getCookingChefUuid()) instanceof ServerPlayer sp
                && sp.distanceToSqr(maggot) <= 144.0) {
            target = sp;
        } else if (watcher instanceof ServerPlayer sp) {
            target = sp;
        }
        if (target != null) {
            target.sendOverlayMessage(Component.literal(text));
        }
    }
}
