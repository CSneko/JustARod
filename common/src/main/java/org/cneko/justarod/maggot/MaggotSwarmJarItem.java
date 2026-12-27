package org.cneko.justarod.maggot;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.cneko.justarod.entity.JREntities;
import org.cneko.justarod.sound.JRSounds;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * 蛆娘群收纳罐（批量活体管理工具，单罐最多收纳 32 只完整活体蛆娘）：
 * <ul>
 *   <li><b>右键单只活体蛆娘</b> → 精准收纳这一只进罐；</li>
 *   <li><b>对着空气右键 / 空罐右键方块或反应堆</b> → 一键群吸 6 格内所有活体蛆娘（方便整缸搬家或清场）；</li>
 *   <li><b>有货右键地面或反应堆核心</b> → 一次性倾倒罐内全部蛆娘（对着反应堆直接倒进玻璃舱并自动开启发电防传送！）；</li>
 *   <li><b>潜行 + 有货右键地面或反应堆核心</b> → 精准放出 1 只，方便微调反应堆人数。</li>
 * </ul>
 */
public class MaggotSwarmJarItem extends Item {

    public static final int MAX_CAPACITY = 32;
    public static final double SCOOP_RADIUS = 6.0;
    private static final String KEY_MAGGOTS = "Maggots";

    private static final DustParticleOptions PINK_SWIRL = new DustParticleOptions(0xFFA8CC, 0.9f);
    private static final DustParticleOptions CYAN_SWIRL = new DustParticleOptions(0x74F2E8, 0.85f);

    public MaggotSwarmJarItem(Properties properties) {
        super(properties);
    }

    // ===== 罐内数据读写（100% 无损保存每一只蛆娘） =====

    public static int getCount(ItemStack stack) {
        return readMaggotList(stack).size();
    }

    public static boolean isFull(ItemStack stack) {
        return getCount(stack) >= MAX_CAPACITY;
    }

    public static ListTag readMaggotList(ItemStack stack) {
        if (stack.isEmpty()) return new ListTag();
        CompoundTag root = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return root.getListOrEmpty(KEY_MAGGOTS);
    }

    private static void writeMaggotList(ItemStack stack, ListTag list) {
        CompoundTag root = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        if (list.isEmpty()) {
            root.remove(KEY_MAGGOTS);
        } else {
            root.put(KEY_MAGGOTS, list);
        }
        if (root.isEmpty()) {
            stack.remove(DataComponents.CUSTOM_DATA);
        } else {
            stack.set(DataComponents.CUSTOM_DATA, CustomData.of(root));
        }
    }

    public static CompoundTag serializeMaggot(MaggotEntity m) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Variant", m.getVariant());
        tag.putInt("Flavor", m.getFlavorType());
        tag.putInt("Stomach", m.getStomachContent());
        tag.putInt("Cleanliness", m.getCleanliness());
        tag.putInt("Hunger", m.getHunger());
        tag.putInt("Trust", m.getTrust());
        tag.putFloat("VisualScale", m.getVisualScale());
        tag.putBoolean("Tamed", m.isTame());
        if (m.getOwnerReference() != null) {
            tag.putString("OwnerUuid", m.getOwnerReference().getUUID().toString());
        }
        if (m.hasCustomName() && m.getCustomName() != null) {
            tag.putString("PetName", m.getCustomName().getString());
        }
        return tag;
    }

    @Nullable
    public static MaggotEntity spawnFromTag(ServerLevel level, CompoundTag tag, double x, double y, double z,
                                            @Nullable Player fallbackOwner) {
        MaggotEntity maggot = JREntities.MAGGOT.create(level, EntitySpawnReason.SPAWN_ITEM_USE);
        if (maggot == null) return null;
        int variant = tag.getIntOr("Variant", MaggotEntity.VARIANT_ARTIFICIAL);
        if (variant == MaggotEntity.VARIANT_WILD) {
            maggot.configureAsWild();
        } else {
            maggot.configureAsArtificial();
        }
        maggot.setFlavorType(tag.getIntOr("Flavor", MaggotEntity.FLAVOR_NONE));
        int stomach = tag.getIntOr("Stomach", MaggotEntity.STOMACH_EMPTY);
        if (stomach != MaggotEntity.STOMACH_EMPTY) {
            maggot.setStomachContent(stomach, 600);
        }
        maggot.setCleanliness(tag.getIntOr("Cleanliness", variant == MaggotEntity.VARIANT_WILD ? 20 : 100));
        maggot.setHunger(tag.getIntOr("Hunger", 75));
        maggot.setTrust(tag.getIntOr("Trust", 40));
        maggot.setVisualScale(tag.getFloatOr("VisualScale", 1.0f));
        if (tag.getBooleanOr("Tamed", false)) {
            String ownerStr = tag.getStringOr("OwnerUuid", "");
            Player owner = null;
            if (!ownerStr.isEmpty()) {
                try {
                    owner = level.getPlayerByUUID(UUID.fromString(ownerStr));
                } catch (IllegalArgumentException ignored) {
                }
            }
            if (owner == null) owner = fallbackOwner;
            if (owner != null) {
                maggot.tame(owner);
            }
        }
        String petName = tag.getStringOr("PetName", "");
        if (!petName.isEmpty()) {
            maggot.setCustomName(Component.literal(petName));
        }
        maggot.setPos(x, y, z);
        level.addFreshEntity(maggot);
        return maggot;
    }

    // ===== 批量收纳与批量释放核心方法 =====

    /** 收纳单只活体蛆娘（右键点击实体时调用）。 */
    public static InteractionResult captureSingle(ServerLevel level, ItemStack jar, MaggotEntity maggot, Player player) {
        if (!maggot.isAlive() || maggot.isDancing() || maggot.isClinging() || maggot.isBeingCooked()) {
            return InteractionResult.PASS;
        }
        ListTag list = readMaggotList(jar);
        if (list.size() >= MAX_CAPACITY) {
            if (player instanceof ServerPlayer sp) {
                sp.sendOverlayMessage(Component.literal("§e蛆娘群收纳罐已经装满啦（" + MAX_CAPACITY + "/" + MAX_CAPACITY + "）！"));
            }
            return InteractionResult.SUCCESS;
        }
        list.add(serializeMaggot(maggot));
        writeMaggotList(jar, list);
        Vec3 mp = maggot.position();
        maggot.discard();
        level.sendParticles(PINK_SWIRL, mp.x, mp.y + 0.35, mp.z, 8, 0.2, 0.2, 0.2, 0.03);
        level.playSound(null, mp.x, mp.y, mp.z, SoundEvents.SLIME_SQUISH_SMALL, SoundSource.PLAYERS, 0.7f, 1.3f);
        if (player instanceof ServerPlayer sp) {
            sp.sendOverlayMessage(Component.literal("§d✦ 咻！已收纳 1 只蛆娘进罐（当前 §e" + list.size() + "/" + MAX_CAPACITY + "§d）~"));
        }
        return InteractionResult.SUCCESS;
    }

    /** 一键群吸指定中心点 6 格范围内的所有活体蛆娘（直到罐满）。 */
    public static int scoopNearby(ServerLevel level, ItemStack jar, Vec3 center, @Nullable Player player) {
        ListTag list = readMaggotList(jar);
        int space = MAX_CAPACITY - list.size();
        if (space <= 0) {
            if (player instanceof ServerPlayer sp) {
                sp.sendOverlayMessage(Component.literal("§e蛆娘群收纳罐已满（" + MAX_CAPACITY + "/" + MAX_CAPACITY + "），无法继续收纳！"));
            }
            return 0;
        }

        AABB box = new AABB(center, center).inflate(SCOOP_RADIUS);
        List<MaggotEntity> candidates = level.getEntitiesOfClass(MaggotEntity.class, box,
                m -> m.isAlive() && !m.isDancing() && !m.isClinging() && !m.isBeingCooked());
        candidates.sort(Comparator.comparingDouble(m -> m.distanceToSqr(center)));

        int scooped = 0;
        for (MaggotEntity m : candidates) {
            if (scooped >= space) break;
            list.add(serializeMaggot(m));
            Vec3 mp = m.position();
            level.sendParticles(PINK_SWIRL, mp.x, mp.y + 0.35, mp.z, 5, 0.18, 0.18, 0.18, 0.03);
            m.discard();
            scooped++;
        }

        if (scooped > 0) {
            writeMaggotList(jar, list);
            level.playSound(null, center.x, center.y, center.z, JRSounds.MAGGOT_SWARM_WRIGGLE, SoundSource.PLAYERS, 0.85f, 1.25f);
            level.sendParticles(CYAN_SWIRL, center.x, center.y + 0.6, center.z, 14, 0.5, 0.3, 0.5, 0.04);
            if (player instanceof ServerPlayer sp) {
                sp.sendOverlayMessage(Component.literal(
                        "§d✦ 嗖嗖嗖！一键收纳了 §a" + scooped + " §d只蛆娘（罐内共 §e" + list.size() + "/" + MAX_CAPACITY + "§d）！"));
            }
        } else if (player instanceof ServerPlayer sp) {
            sp.sendOverlayMessage(Component.literal("§7周围 " + (int) SCOOP_RADIUS + " 格内没有可收纳的活体蛆娘哦~"));
        }
        return scooped;
    }

    /** 释放罐内蛆娘（releaseAll=true 一次性全倒出，false 精准放出 1 只）。 */
    public static int releaseFromJar(ServerLevel level, ItemStack jar, double x, double y, double z,
                                     @Nullable Player player, boolean releaseAll, boolean intoReactor) {
        ListTag list = readMaggotList(jar);
        if (list.isEmpty()) return 0;

        int toRelease = releaseAll ? list.size() : 1;
        int released = 0;
        for (int i = 0; i < toRelease && !list.isEmpty(); i++) {
            int lastIdx = list.size() - 1;
            CompoundTag tag = list.getCompound(lastIdx).orElse(null);
            list.remove(lastIdx);
            if (tag == null) continue;

            double angle = (Math.PI * 2.0 * i) / Math.max(1, toRelease);
            double spread = toRelease == 1 ? 0.0 : (intoReactor ? 0.28 : 0.45);
            double sx = x + Math.cos(angle) * spread;
            double sz = z + Math.sin(angle) * spread;
            MaggotEntity m = spawnFromTag(level, tag, sx, y, sz, player);
            if (m != null) {
                if (intoReactor) {
                    m.markReactorDuty(60);
                }
                m.playTransientPose(MaggotPoseState.HAPPY, 30);
                released++;
            }
        }

        writeMaggotList(jar, list);
        if (released > 0) {
            level.playSound(null, x, y, z, JRSounds.MAGGOT_SWARM_WRIGGLE, SoundSource.BLOCKS, 0.85f, 1.05f);
            level.sendParticles(PINK_SWIRL, x, y + 0.35, z, Math.min(24, 6 + released * 2), 0.4, 0.25, 0.4, 0.04);
            if (player instanceof ServerPlayer sp) {
                String dest = intoReactor ? "倾倒进了温差反应舱（已锁定防传送）" : "放了出来";
                sp.sendOverlayMessage(Component.literal(
                        "§d✦ 扑通！已将 §a" + released + " §d只蛆娘" + dest + "（罐内剩余 §e" + list.size() + "/" + MAX_CAPACITY + "§d）~"));
            }
        }
        return released;
    }

    // ===== 右键交互 =====

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide() && level instanceof ServerLevel sl) {
            scoopNearby(sl, stack, player.position(), player);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        BlockPos clicked = ctx.getClickedPos();
        Player player = ctx.getPlayer();
        if (player == null) return InteractionResult.PASS;
        ItemStack stack = ctx.getItemInHand();

        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (!(level instanceof ServerLevel sl)) return InteractionResult.SUCCESS;

        // 1. 若罐子为空 -> 一键群吸点击点周围 6 格内的所有活体蛆娘（对反应堆核心或端口用可直接整缸打包搬家！）
        if (getCount(stack) == 0) {
            Vec3 center = Vec3.atCenterOf(clicked);
            MaggotThermoReactorBlockEntity targetReactor = null;
            if (sl.getBlockEntity(clicked) instanceof MaggotThermoReactorBlockEntity r) {
                targetReactor = r;
            } else if (sl.getBlockEntity(clicked) instanceof MaggotReactorPortBlockEntity port) {
                targetReactor = port.resolveMaster();
            }
            if (targetReactor != null) {
                targetReactor.revalidateStructure(sl);
                double[] target = targetReactor.getSpawnTargetCoords();
                center = new Vec3(target[0], target[1], target[2]);
            }
            scoopNearby(sl, stack, center, player);
            return InteractionResult.SUCCESS;
        }

        // 2. 罐子有货 -> 默认倾倒全部，潜行精准放 1 只
        boolean releaseAll = !player.isShiftKeyDown();
        MaggotThermoReactorBlockEntity targetReactor = null;
        if (sl.getBlockEntity(clicked) instanceof MaggotThermoReactorBlockEntity r) {
            targetReactor = r;
        } else if (sl.getBlockEntity(clicked) instanceof MaggotReactorPortBlockEntity port) {
            targetReactor = port.resolveMaster();
        }
        if (targetReactor != null) {
            targetReactor.revalidateStructure(sl);
            double[] target = targetReactor.getSpawnTargetCoords();
            releaseFromJar(sl, stack, target[0], target[1], target[2], player, releaseAll, targetReactor.isMultiblockFormed());
            return InteractionResult.SUCCESS;
        }

        BlockPos placePos = clicked.relative(ctx.getClickedFace());
        releaseFromJar(sl, stack, placePos.getX() + 0.5, placePos.getY() + 0.1, placePos.getZ() + 0.5,
                player, releaseAll, false);
        return InteractionResult.SUCCESS;
    }

    // ===== 物品进度条与 Tooltip =====

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return getCount(stack) > 0;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        int c = getCount(stack);
        if (c <= 0) return 0;
        return Math.max(1, Math.min(13, (int) Math.round((c * 13.0) / MAX_CAPACITY)));
    }

    @Override
    public int getBarColor(ItemStack stack) {
        int c = getCount(stack);
        if (c >= MAX_CAPACITY) return 0x66FFDD;
        if (c >= MAX_CAPACITY / 2) return 0xFF9AD2;
        return 0xFFD2A8;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> adder, TooltipFlag flag) {
        super.appendHoverText(stack, context, display, adder, flag);
        ListTag list = readMaggotList(stack);
        int total = list.size();
        int wild = 0;
        int glow = 0;
        for (int i = 0; i < total; i++) {
            CompoundTag t = list.getCompound(i).orElse(null);
            if (t == null) continue;
            if (t.getIntOr("Variant", MaggotEntity.VARIANT_ARTIFICIAL) == MaggotEntity.VARIANT_WILD) wild++;
            if (t.getIntOr("Flavor", MaggotEntity.FLAVOR_NONE) == MaggotEntity.FLAVOR_GLOW) glow++;
        }
        int art = total - wild;
        adder.accept(Component.translatable("tooltip.justarod.maggot_swarm_jar.count",
                total, MAX_CAPACITY, art, wild, glow).withStyle(ChatFormatting.LIGHT_PURPLE));
        adder.accept(Component.translatable("tooltip.justarod.maggot_swarm_jar.scoop")
                .withStyle(ChatFormatting.GRAY));
        adder.accept(Component.translatable("tooltip.justarod.maggot_swarm_jar.release")
                .withStyle(ChatFormatting.GRAY));
    }
}
