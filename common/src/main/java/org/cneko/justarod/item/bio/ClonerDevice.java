package org.cneko.justarod.item.bio;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import org.cneko.justarod.JREnchantments;
import org.cneko.justarod.JRIds;
import org.cneko.justarod.JRUtil;
import org.cneko.justarod.entity.Pregnant;
import org.cneko.justarod.item.JRComponents;
import org.cneko.toneko.common.mod.entities.INeko;

import java.lang.reflect.Method;
import java.util.Objects;
import java.util.function.Consumer;

public class ClonerDevice extends Item {
    public ClonerDevice() {
        super(JRIds.itemProps("cloner_device").stacksTo(1));
    }

    public enum ClonerState {
        EMPTY,        // 未采集
        COLLECTED,    // 已采集
        TRANSFERRED   // 已转移
    }

    private static boolean tryConsumeEnergy(Player user) {
        INeko nekoUser = (INeko) user;
        if (nekoUser.getNekoEnergy() >= 30) {
            nekoUser.setNekoEnergy(nekoUser.getNekoEnergy() - 30);
            return true;
        }
        user.sendOverlayMessage(Component.literal("§c能量不足，无法使用克隆装置。"));
        return false;
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack iStack, Player user, LivingEntity entity, InteractionHand hand) {
        if (user.level().isClientSide()) return InteractionResult.PASS;
        if (entity instanceof Player) return InteractionResult.PASS;

        ItemStack stack = user.getItemInHand(hand);
        String stateName = stack.get(JRComponents.CLONER_STATE);
        ClonerState state = stateName != null ? ClonerState.valueOf(stateName) : ClonerState.EMPTY;
        EntityType<?> storedType = stack.get(JRComponents.ENTITY_TYPE);

        boolean handled;
        switch (state) {
            case EMPTY -> {
                if (!tryConsumeEnergy(user)) return InteractionResult.FAIL;
                // 采集细胞
                // 26.x：addAdditionalSaveData 为 protected 且签名改为 ValueOutput；
                // 改用 TagValueOutput 桥接 saveWithoutId 拿到完整实体 NBT
                TagValueOutput bridge = TagValueOutput.createWithoutContext(ProblemReporter.DISCARDING);
                entity.saveWithoutId(bridge);
                CompoundTag entNbt = bridge.buildResult();
                entNbt.putString("id", EntityType.getKey(entity.getType()).toString());
                stack.set(JRComponents.CLONER_ENTITY_NBT, CustomData.of(entNbt));
                stack.set(JRComponents.ENTITY_TYPE, entity.getType());
                stack.set(JRComponents.CLONER_TRANSFERRED, false);
                stack.set(JRComponents.CLONER_STATE, ClonerState.COLLECTED.name());

                user.sendSystemMessage(Component.literal("§a已采集细胞（卵细胞+体细胞）。"));
                handled = true;
            }
            case COLLECTED -> {
                user.sendOverlayMessage(Component.literal("§e已采集细胞，请潜行右键空气尝试细胞核转移。"));
                return InteractionResult.FAIL;
            }
            case TRANSFERRED -> {
                if (storedType == null || !Objects.equals(storedType, entity.getType())) {
                    user.sendSystemMessage(Component.literal("§c目标不是同类生物，无法产生后代。"));
                    handled = true;
                } else {
                    if (!tryConsumeEnergy(user)) return InteractionResult.FAIL;
                    if (entity instanceof Pregnant pregnant && pregnant.isFemale()) {
                        pregnant.setChildrenType(storedType);
                        pregnant.setPregnant(20 * 60 * 5); // 5分钟怀孕
                        clearData(stack);
                        user.sendSystemMessage(Component.literal("§a成功将细胞注入，目标已怀孕。"));
                        handled = true;
                    } else {
                        Level world = entity.level();
                        if (world instanceof ServerLevel serverWorld) {
                            CustomData storedNbt = stack.get(JRComponents.CLONER_ENTITY_NBT);
                            Entity baby = null;
                            if (storedNbt != null) {
                                CompoundTag copy = storedNbt.copyTag();
                                copy.remove("Age");
                                copy.remove("AgeTicks");
                                copy.remove("GrowingAge");
                                copy.remove("UUID");
                                copy.putInt("Age", -24000);
                                // 26.x：由保存的实体 NBT 直接创建实体（TagValueInput 桥接）
                                var input = TagValueInput.create(
                                        ProblemReporter.DISCARDING, serverWorld.registryAccess(), copy
                                );
                                baby = EntityType.create(input, serverWorld, EntitySpawnReason.BREEDING).orElse(null);
                            }
                            if (baby instanceof LivingEntity) {
                                try {
                                    for (Method method : baby.getClass().getMethods()) {
                                        if (method.getName().equals("setBaby") || method.getName().equals("setChild")) {
                                            method.invoke(baby);
                                            break;
                                        }
                                    }
                                } catch (Exception ignored) {
                                }
                                baby.setPos(entity.getX(), entity.getY(), entity.getZ());
                                serverWorld.addFreshEntity(baby);
                                clearData(stack);
                                user.sendSystemMessage(Component.literal("§a成功生成幼崽！"));
                                handled = true;
                            } else {
                                handled = false;
                            }
                        } else {
                            handled = false;
                        }
                    }
                }
            }
            default -> handled = false;
        }

        return handled ? InteractionResult.SUCCESS : InteractionResult.PASS;
    }

    @Override
    public InteractionResult use(Level world, Player user, InteractionHand hand) {
        ItemStack stack = user.getItemInHand(hand);
        if (world.isClientSide()) return InteractionResult.PASS;

        // 按住 Shift 时尝试细胞核转移
        if (user.isShiftKeyDown()) {
            Boolean transferredBoxed = stack.get(JRComponents.CLONER_TRANSFERRED);
            boolean transferred = transferredBoxed != null && transferredBoxed;
            EntityType<?> storedType = stack.get(JRComponents.ENTITY_TYPE);

            if (storedType == null) {
                user.sendSystemMessage(Component.literal("§c尚未采集任何细胞，无法转移。"));
                return InteractionResult.SUCCESS;
            }

            if (transferred) {
                user.sendSystemMessage(Component.literal("§e细胞核已转移，无需再次操作。"));
                return InteractionResult.SUCCESS;
            }

            boolean success = user.getRandom().nextFloat() < 0.10f + 0.2 * JRUtil.getEnchantmentLevel(stack, world, JREnchantments.PRECISION);
            if (success) {
                stack.set(JRComponents.CLONER_TRANSFERRED, true);
                stack.set(JRComponents.CLONER_STATE, ClonerState.TRANSFERRED.name()); // ✅ 同步状态
                world.playSound(null, user.getX(), user.getY(), user.getZ(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.8f, 1.2f);
                user.sendSystemMessage(Component.literal("§a细胞核转移成功！"));
            } else {
                clearData(stack);
                world.playSound(null, user.getX(), user.getY(), user.getZ(), SoundEvents.ITEM_BREAK.value(), SoundSource.PLAYERS, 0.7f, 1.0f);
                user.sendSystemMessage(Component.literal("§c细胞核转移失败。"));
            }
            return InteractionResult.SUCCESS;
        }

        return InteractionResult.PASS;
    }

    private void clearData(ItemStack stack) {
        stack.remove(JRComponents.ENTITY_TYPE);
        stack.remove(JRComponents.CLONER_ENTITY_NBT);
        stack.remove(JRComponents.CLONER_TRANSFERRED);
        stack.remove(JRComponents.CLONER_STATE);
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            Item.TooltipContext context,
            TooltipDisplay display,
            Consumer<Component> adder,
            TooltipFlag type
    ) {
        super.appendHoverText(stack, context, display, adder, type);
        EntityType<?> storedType = stack.get(JRComponents.ENTITY_TYPE);
        if (storedType != null) {
            adder.accept(Component.literal("§7生物种类: " + storedType.getDescription().getString()));
            adder.accept(Component.literal("§e包含细胞：卵细胞 + 体细胞"));
        }
        Boolean transferredBoxed = stack.get(JRComponents.CLONER_TRANSFERRED);
        boolean transferred = transferredBoxed != null && transferredBoxed;
        adder.accept(Component.literal("§6细胞核转移：" + (transferred ? "已转移" : "未转移（Shift+右键尝试转移）")));
    }
}
