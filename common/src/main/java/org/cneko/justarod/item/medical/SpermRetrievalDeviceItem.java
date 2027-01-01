package org.cneko.justarod.item.medical;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import org.cneko.justarod.entity.JREntities;
import org.cneko.justarod.entity.Pregnant;
import org.cneko.justarod.item.JRComponents;

import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

public class SpermRetrievalDeviceItem extends MedicalItem {

    private final int lifeTime;

    public SpermRetrievalDeviceItem(int lifeTime, Properties settings) {
        super(settings);
        this.lifeTime = lifeTime;
    }

    public int getLifeTime() {
        return lifeTime;
    }

    @Override
    public void inventoryTick(
            ItemStack stack,
            ServerLevel world,
            Entity entity,
            EquipmentSlot slot
    ) {
        if (!world.isClientSide() && stack.has(JRComponents.ENTITY_TYPE)) {
            Integer collected = stack.get(JRComponents.COLLECTED_TIME);
            int remaining = collected != null ? collected : 0;
            if (remaining > 0) {
                stack.set(JRComponents.COLLECTED_TIME, remaining - 1);
            } else {
                // 腐坏：清除数据
                stack.remove(JRComponents.ENTITY_TYPE);
                stack.remove(JRComponents.COLLECTED_TIME);
            }
        }
        super.inventoryTick(stack, world, entity, slot);
    }

    @Override
    public boolean canApply(Player user, LivingEntity target, ItemStack stack, InteractionHand hand) {
        boolean hasSemen = stack.has(JRComponents.ENTITY_TYPE);

        if (hasSemen) {
            // 已经有精液 → 只能注入
            if (target instanceof Pregnant p && p.isFemale()) {
                if (p.isPregnant()) {
                    user.sendSystemMessage(Component.literal("§c目标已经怀孕，无法注入！"));
                    return false;
                } else if (p.getMenstruationCycle() != Pregnant.MenstruationCycle.OVULATION) {
                    user.sendSystemMessage(Component.literal("§c目标不在排卵期，无法受孕！"));
                    return false;
                } else {
                    return true;
                }
            } else if (target instanceof Animal animal) {
                if (animal.isInLove()) {
                    user.sendSystemMessage(Component.literal("§c动物正在繁殖冷却中，暂时不能注入！"));
                    return false;
                } else {
                    return true;
                }
            } else {
                user.sendSystemMessage(Component.literal("§c该目标无法注入精液！"));
                return false;
            }
        } else {
            // 没有精液 → 只能采集
            if (target instanceof Pregnant p && p.isMale()) {
                if (target.hasEffect(MobEffects.WEAKNESS)) {
                    user.sendSystemMessage(Component.literal("§c目标虚弱，无法采集精液！"));
                    return false;
                } else {
                    return true;
                }
            } else if (target instanceof Animal animal) {
                if (animal.isInLove()) {
                    user.sendSystemMessage(Component.literal("§c动物正在繁殖冷却中，无法采集！"));
                    return false;
                } else {
                    return true;
                }
            } else {
                user.sendSystemMessage(Component.literal("§c无法从该目标采集精液！"));
                return false;
            }
        }
    }

    @Override
    public Component getFailureMessage(Player user, LivingEntity target, ItemStack stack) {
        return Component.literal("§c条件不满足或精液已腐坏！");
    }

    @Override
    public void applyEffect(Player user, LivingEntity target, ItemStack stack, InteractionHand hand) {
        boolean hasSemen = stack.has(JRComponents.ENTITY_TYPE);

        if (hasSemen) {
            // --- 注入逻辑 ---
            if (target instanceof Pregnant p && p.isFemale()) {
                EntityType<?> type = stack.get(JRComponents.ENTITY_TYPE);
                if (type != null) {
                    if (p.isPregnant()) {
                        user.sendSystemMessage(Component.literal("§c" + target.getName().getString() + " 已经怀孕，注入失败！"));
                    } else if (p.getMenstruationCycle() != Pregnant.MenstruationCycle.OVULATION) {
                        user.sendSystemMessage(Component.literal("§c" + target.getName().getString() + " 不在排卵期，无法怀孕！"));
                    } else {
                        p.setChildrenType(type);
                        p.tryPregnant();
                        ItemStack stackInHand = user.getItemInHand(hand);
                        stackInHand.remove(JRComponents.ENTITY_TYPE);
                        stackInHand.remove(JRComponents.COLLECTED_TIME);
                        user.sendSystemMessage(Component.literal("§a成功注入精液，" + target.getName().getString() + " 可能怀孕了！"));
                    }
                }
            } else if (target instanceof Animal animal) {
                EntityType<?> type = stack.get(JRComponents.ENTITY_TYPE);
                if (Objects.equals(type, target.getType())) {
                    if (animal.isInLove()) {
                        user.sendSystemMessage(Component.literal("§c动物正在繁殖冷却中，无法注入！"));
                    } else {
                        ItemStack stackInHand = user.getItemInHand(hand);
                        stackInHand.remove(JRComponents.ENTITY_TYPE);
                        stackInHand.remove(JRComponents.COLLECTED_TIME);
                        user.sendSystemMessage(Component.literal("§a成功为动物注入精液"));
                        Level world = target.level();
                        if (world instanceof ServerLevel serverLevel) {
                            // 爱心粒子
                            serverLevel.sendParticles(
                                    ParticleTypes.HEART,
                                    target.getX(),
                                    target.getY() + 0.5,
                                    target.getZ(),
                                    10,
                                    0.5,
                                    0.5,
                                    0.5,
                                    1.0
                            );
                            // 生产幼体
                            AgeableMob child = animal.getBreedOffspring(serverLevel, animal);
                            if (child != null) {
                                serverLevel.addFreshEntity(child);
                                child.setBaby(true);
                                child.setPos(target.getX(), target.getY() + 1, target.getZ());
                            }
                        }
                    }
                } else {
                    user.sendSystemMessage(Component.literal("§c种类不匹配，无法注入！"));
                }
            } else {
                user.sendSystemMessage(Component.literal("§c该目标无法注入精液！"));
            }
        } else {
            if (target.hasEffect(MobEffects.WEAKNESS)) {
                user.sendSystemMessage(Component.literal("§c目标虚弱，无法采集精液！"));
                return;
            }
            // --- 采集逻辑 ---
            if (target instanceof Pregnant p && p.isMale()) {
                if (target.hasEffect(MobEffects.WEAKNESS)) {
                    user.sendSystemMessage(Component.literal("§c" + target.getName().getString() + " 太虚弱，无法采集！"));
                } else {
                    if (target instanceof Player) {
                        stack.set(JRComponents.ENTITY_TYPE, JREntities.SEEEEEX_NEKO);
                    } else {
                        stack.set(JRComponents.ENTITY_TYPE, target.getType());
                    }
                    stack.set(JRComponents.COLLECTED_TIME, lifeTime);
                    user.sendSystemMessage(Component.literal("§a成功采集到 " + target.getName().getString() + " 的精液！"));
                    target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 20 * 60 * 5, 0));
                }
            } else if (target instanceof Animal animal) {
                if (animal.isInLove()) {
                    user.sendSystemMessage(Component.literal("§c动物正在繁殖冷却中，无法采集！"));
                } else {
                    ItemStack stackInHand = user.getItemInHand(hand);
                    stackInHand.set(JRComponents.ENTITY_TYPE, target.getType());
                    stackInHand.set(JRComponents.COLLECTED_TIME, lifeTime);
                    user.sendSystemMessage(Component.literal("§a成功采集到动物精液！"));
                    target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 20 * 60 * 5, 0));
                }
            } else {
                user.sendSystemMessage(Component.literal("§c该目标无法采集精液！"));
            }
        }
    }

    @Override
    public void consumeItem(Player user, LivingEntity target, ItemStack stack, InteractionHand hand) {
    }

    @Override
    public ActionMessages getSuccessMessages(Player user, LivingEntity target, ItemStack stack) {
        return new ActionMessages(null, null);
    }

    // --- Tooltip 显示腐坏剩余时间 ---
    @Override
    public void appendHoverText(
            ItemStack stack,
            Item.TooltipContext context,
            TooltipDisplay display,
            Consumer<Component> adder,
            TooltipFlag type
    ) {
        EntityType<?> entityType = stack.get(JRComponents.ENTITY_TYPE);
        Integer remaining = stack.get(JRComponents.COLLECTED_TIME);
        if (entityType != null && remaining != null) {
            if (remaining > 0) {
                long minutes = TimeUnit.SECONDS.toMinutes(remaining / 20L);
                long seconds = (remaining / 20L) % 60;
                adder.accept(Component.literal("§7来源: " + entityType.getDescription().getString()));
                adder.accept(Component.literal("§7剩余腐坏时间: " + minutes + "分" + seconds + "秒"));
            } else {
                adder.accept(Component.literal("§c已腐坏"));
            }
        }
        adder.accept(Component.translatable("item.justarod.sperm_retrieval_device.hint").withStyle(ChatFormatting.DARK_GRAY));
    }

    // --- 食用/自用逻辑 ---
    @Override
    public InteractionResult use(Level world, Player user, InteractionHand hand) {
        if (!user.isShiftKeyDown()) {
            return InteractionResult.PASS;
        }
        ItemStack stack = user.getItemInHand(hand);
        if (!stack.has(JRComponents.ENTITY_TYPE)) {
            return super.use(world, user, hand);
        }
        if (user instanceof Pregnant p && p.isFemale() && !p.isPregnant()
                && p.getMenstruationCycle() == Pregnant.MenstruationCycle.OVULATION) {
            return super.use(world, user, hand);
        }
        user.startUsingItem(hand);
        return InteractionResult.CONSUME;
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level world, LivingEntity user) {
        if (user instanceof Player) {
            user.playSound(SoundEvents.GENERIC_DRINK.value(), 1.0f, 1.0f);
            stack.remove(JRComponents.ENTITY_TYPE);
            stack.remove(JRComponents.COLLECTED_TIME);
        }
        return stack;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) {
        return 32;
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return ItemUseAnimation.DRINK;
    }
}
