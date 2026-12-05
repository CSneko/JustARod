package org.cneko.justarod.maggot;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import org.cneko.justarod.entity.JREntities;
import org.cneko.justarod.item.JRItems;
import org.cneko.justarod.sound.JRSounds;

import java.util.UUID;
import java.util.function.Consumer;

/**
 * 活体碗装蛆娘：潜行手持空碗右键活蛆娘捕获，完整保留她的形态、风味、胃容物、清洁度与自定义命名。
 * <ul>
 *   <li>右键任意已加热厨具（田园炖锅 / 沸腾炼药锅 / 营火 / 农夫乐事厨锅·煎锅·炉灶·砧板）→ 直接把活生生的她倒进锅里发抖挣扎！</li>
 *   <li>右键普通地面 → 完好无损地把她放回地面。</li>
 * </ul>
 */
public class LiveMaggotBowlItem extends Item {

    public LiveMaggotBowlItem(Properties properties) {
        super(properties);
    }

    public static ItemStack captureFrom(MaggotEntity maggot) {
        ItemStack stack = new ItemStack(JRItems.Companion.getLIVE_MAGGOT_BOWL());
        CompoundTag tag = new CompoundTag();
        tag.putInt("Variant", maggot.getVariant());
        tag.putInt("Flavor", maggot.getFlavorType());
        tag.putInt("Stomach", maggot.getStomachContent());
        tag.putInt("Cleanliness", maggot.getCleanliness());
        tag.putInt("Hunger", maggot.getHunger());
        tag.putInt("Trust", maggot.getTrust());
        tag.putFloat("VisualScale", maggot.getVisualScale());
        tag.putBoolean("Tamed", maggot.isTame());
        if (maggot.getOwnerReference() != null) {
            tag.putString("OwnerUuid", maggot.getOwnerReference().getUUID().toString());
        }
        if (maggot.hasCustomName() && maggot.getCustomName() != null) {
            tag.putString("PetName", maggot.getCustomName().getString());
        }
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return stack;
    }

    public static MaggotEntity spawnFromBowl(ServerLevel level, ItemStack stack, double x, double y, double z, @org.jetbrains.annotations.Nullable Player fallbackOwner) {
        MaggotEntity maggot = JREntities.MAGGOT.create(level, EntitySpawnReason.SPAWN_ITEM_USE);
        if (maggot == null) return null;
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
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
        maggot.setHunger(tag.getIntOr("Hunger", 70));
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

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        BlockPos clicked = ctx.getClickedPos();
        Player player = ctx.getPlayer();
        if (player == null) return InteractionResult.PASS;

        // 点击多方块蛆团温差反应堆核心：直接把真实活体蛆娘放进反应舱内部！
        if (level.getBlockEntity(clicked) instanceof MaggotThermoReactorBlockEntity reactor) {
            if (!level.isClientSide() && level instanceof ServerLevel sl) {
                reactor.revalidateStructure(sl);
                double[] spawnPos = reactor.getSpawnTargetCoords();
                MaggotEntity spawned = spawnFromBowl(sl, ctx.getItemInHand(),
                        spawnPos[0], spawnPos[1], spawnPos[2], player);
                if (spawned != null) {
                    if (reactor.isMultiblockFormed()) {
                        spawned.markReactorDuty(60);
                    }
                    consumeAndReturnBowl(ctx, player);
                    sl.playSound(null, clicked, JRSounds.MAGGOT_SWARM_WRIGGLE, SoundSource.BLOCKS, 0.75f, 1.15f);
                    if (player instanceof ServerPlayer sp) {
                        sp.sendOverlayMessage(Component.literal("§d✦ 扑通！已将真实的活体蛆娘放进温差反应舱！"));
                    }
                }
            }
            return InteractionResult.SUCCESS;
        }

        MaggotCookingCompat.CookwareKind kind = MaggotCookingCompat.getActiveCookware(level, clicked);
        if (kind.isValid()) {
            if (!level.isClientSide() && level instanceof ServerLevel sl) {
                if (MaggotCookingController.findCookingMaggotAt(sl, clicked) != null) {
                    if (player instanceof ServerPlayer sp) {
                        sp.sendOverlayMessage(Component.literal("§e这口厨具里已经有一只正在发抖挣扎的蛆娘啦！"));
                    }
                    return InteractionResult.SUCCESS;
                }
                MaggotEntity maggot = spawnFromBowl(sl, ctx.getItemInHand(),
                        clicked.getX() + 0.5, clicked.getY() + kind.entityOffsetY, clicked.getZ() + 0.5, player);
                if (maggot != null) {
                    if (MaggotCookingController.tryStartCooking(sl, maggot, clicked, player)) {
                        consumeAndReturnBowl(ctx, player);
                    } else {
                        maggot.discard();
                    }
                }
            }
            return InteractionResult.SUCCESS;
        }

        // 未加热的炖锅 / 炼药锅给出贴心提示
        MaggotCookingCompat.CookwareKind unheated = MaggotCookingCompat.identifyCookware(level.getBlockState(clicked));
        if (unheated.isValid() && unheated.requiresHeatBelow) {
            if (!level.isClientSide() && player instanceof ServerPlayer sp) {
                sp.sendOverlayMessage(Component.literal("§e这口锅底下还没有火源（请放在营火 / 火焰 / 燃烧熔炉 / 炉灶上方）！"));
            }
            return InteractionResult.SUCCESS;
        }

        // 普通地面：把活体蛆娘放出来
        if (!level.isClientSide() && level instanceof ServerLevel sl) {
            BlockPos spawnPos = clicked.relative(ctx.getClickedFace());
            MaggotEntity maggot = spawnFromBowl(sl, ctx.getItemInHand(),
                    spawnPos.getX() + 0.5, spawnPos.getY() + 0.05, spawnPos.getZ() + 0.5, player);
            if (maggot != null) {
                maggot.playTransientPose(MaggotPoseState.GET_UP, 26);
                sl.playSound(null, spawnPos, SoundEvents.SLIME_SQUISH_SMALL, SoundSource.NEUTRAL, 0.7f, 1.35f);
                sl.playSound(null, spawnPos, JRSounds.MAGGOT_PURE_CHIME, SoundSource.NEUTRAL, 0.5f, 1.3f);
                consumeAndReturnBowl(ctx, player);
            }
        }
        return InteractionResult.SUCCESS;
    }

    private static void consumeAndReturnBowl(UseOnContext ctx, Player player) {
        if (!player.getAbilities().instabuild) {
            ctx.getItemInHand().shrink(1);
            ItemStack emptyBowl = new ItemStack(Items.BOWL);
            if (!player.getInventory().add(emptyBowl)) {
                player.drop(emptyBowl, false);
            }
        }
    }

    @Override
    public Component getName(ItemStack stack) {
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        String petName = tag.getStringOr("PetName", "");
        boolean wild = tag.getIntOr("Variant", MaggotEntity.VARIANT_ARTIFICIAL) == MaggotEntity.VARIANT_WILD;
        if (!petName.isEmpty()) {
            return Component.literal("活体碗装「" + petName + "」");
        }
        return wild ? Component.literal("活体碗装野生灰白蛆娘") : super.getName(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> adder, TooltipFlag flag) {
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        boolean wild = tag.getIntOr("Variant", MaggotEntity.VARIANT_ARTIFICIAL) == MaggotEntity.VARIANT_WILD;
        int clean = tag.getIntOr("Cleanliness", wild ? 20 : 100);
        int flavor = tag.getIntOr("Flavor", MaggotEntity.FLAVOR_NONE);
        adder.accept(Component.literal("§d✦ 她还在碗里轻轻蠕动发抖，好奇地探出半截小脑袋……"));
        adder.accept(Component.literal("§7品种：" + (wild ? "§8野生灰白蛆娘（带野味）" : "§d无菌粉白蛆娘（软糯A5级）")
                + " §7| 清洁度：§e" + clean + "%"));
        if (flavor != MaggotEntity.FLAVOR_NONE) {
            String fl = switch (flavor) {
                case MaggotEntity.FLAVOR_HONEY -> "§6蜂蜜育肥";
                case MaggotEntity.FLAVOR_GLOW -> "§b发光浆果荧光";
                case MaggotEntity.FLAVOR_CHORUS -> "§5紫颂果空间风味";
                default -> "";
            };
            adder.accept(Component.literal("§7活体腌制风味：" + fl));
        }
        adder.accept(Component.literal("§e右键热炖锅 / 沸腾炼药锅 / 营火 / 农夫乐事厨具直接活烹！"));
    }
}
