package org.cneko.justarod.item.bio;

import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.animal.feline.Cat;
import net.minecraft.world.entity.animal.fox.Fox;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import org.cneko.justarod.JREnchantments;
import org.cneko.justarod.JRUtil;
import org.cneko.justarod.entity.Pregnant;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.function.Consumer;

public class ParthenogenesisCatalystItem extends Item {
    public ParthenogenesisCatalystItem(Properties properties) {
        super(properties);
    }

    // 这是一个创造物品，不消耗耐久，堆叠为 1
    @Override
    public boolean isFoil(ItemStack stack) {
        return true; // 自带闪烁效果看起来更高级
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player user, LivingEntity entity, InteractionHand hand) {
        // --- 服务端逻辑 ---
        if (user.level().isClientSide()) return InteractionResult.SUCCESS;

        // 1. 检查是否有子宫或者是否是原版可繁殖动物
        boolean isCustomPregnant = entity instanceof Pregnant p && p.hasUterus();
        boolean isVanillaBreedingAnimal = isVanillaBreedingAnimal(entity);

        if (!isCustomPregnant && !isVanillaBreedingAnimal) {
            user.sendSystemMessage(Component.literal("§c目标不能进行孤雌生殖。"));
            return InteractionResult.FAIL;
        }

        // 2. 检查是否已经怀孕（仅对自定义生物）
        if (isCustomPregnant) {
            Pregnant pregnantEntity = (Pregnant) entity;
            if (pregnantEntity.isPregnant()) {
                user.sendSystemMessage(Component.literal("§c目标已经怀孕了。"));
                return InteractionResult.FAIL;
            }
        }

        // 3. 获取附魔等级，计算变异系数
        int meiosisLevel = JRUtil.getEnchantmentLevel(stack, user.level(), JREnchantments.MEIOSIS);
        float variance = meiosisLevel > 0 ? 0.1f * meiosisLevel : 0.0f;

        // 4. 处理不同类型的实体
        if (isCustomPregnant) {
            handleCustomPregnantEntity(user, (Pregnant) entity, variance, meiosisLevel);
        } else {
            handleVanillaAnimal(user, (Animal) entity, variance, meiosisLevel);
        }

        return InteractionResult.SUCCESS;
    }

    /**
     * 处理自定义怀孕生物
     */
    private void handleCustomPregnantEntity(Player user, Pregnant entity, float variance, int meiosisLevel) {
        // B. 设置接口数据
        entity.setParthenogenesisVariance(variance);
        entity.setChildrenType(((Entity) entity).getType()); // 孩子类型设为同种

        // C. 触发怀孕逻辑
        entity.tryPregnant();

        // D. 根据自身计算产仔数
        int babyCount = entity.calculateBabyCount((LivingEntity) entity);
        entity.setBabyCount(babyCount);

        // E. 反馈
        int varianceText = (int) (variance * 100);
        String typeText = variance > 0 ? "减数分裂 (变异率: " + varianceText + "%)" : "无性克隆";
        user.sendSystemMessage(Component.literal("§d§l生物体内的卵细胞开始了自我分裂... [" + typeText + "]"));
    }

    /**
     * 处理原版动物 - 立即生成后代
     */
    private void handleVanillaAnimal(Player user, Animal animal, float variance, int meiosisLevel) {
        ServerLevel world = (ServerLevel) user.level();

        // 1. 确定生成多少个幼崽
        int babyCount = 1;

        // 2. 生成幼崽
        for (int i = 0; i < babyCount; i++) {
            Animal baby = createBabyForVanillaAnimal(animal, world, variance);
            if (baby != null) {
                // 设置位置（在母体旁边）
                baby.setPos(animal.getX() + (Math.random() - 0.5) * 2, animal.getY(), animal.getZ() + (Math.random() - 0.5) * 2);
                world.addFreshEntity(baby);
            }
        }

        // 3. 反馈
        user.sendSystemMessage(Component.literal("§d§l" + animal.getName().getString() + " 产下了后代！"));

        // 生成粒子效果（心形）
        RandomSource random = animal.getRandom();
        for (int i = 0; i < 7; i++) {
            world.addParticle(
                    ParticleTypes.HEART,
                    animal.getX() + (random.nextDouble() * 2 - 1),  // 确保x方向正负概率相等
                    animal.getY() + random.nextDouble() * 2 + 2,  // 保持y方向逻辑
                    animal.getZ() + (random.nextDouble() * 2 - 1),  // 确保z方向正负概率相等
                    0.0,
                    1.5,
                    0.0
            );
        }

        // 4. 应用繁殖冷却
        animal.setInLove(user);
    }

    /**
     * 为原版动物创建后代，考虑属性变异
     */
    @Nullable
    private Animal createBabyForVanillaAnimal(Animal parent, ServerLevel world, float variance) {
        // 1. 创建幼崽
        // 优先使用父实体的 type（即 EntityType）
        EntityType<?> entityType = parent.getType();
        // 26.x：create(Level, EntitySpawnReason)
        Entity created = entityType.create(world, EntitySpawnReason.BREEDING);
        if (!(created instanceof Animal baby)) {
            return null;
        }

        // 2. 设置为幼崽
        baby.setAge(-24000);

        // 3. 应用属性变异（如果有）
        if (variance > 0) {
            applyVarianceToVanillaBaby(baby, variance);
        }

        // 4. 对于绵羊，随机生成颜色（如果发生变异）
        if (baby instanceof Sheep sheep && variance > 0) {
            DyeColor[] colors = DyeColor.values();
            DyeColor randomColor = DyeColor.byId(sheep.getRandom().nextInt(colors.length));
            sheep.setColor(randomColor);
        }

        // 26.x：Fox/Cat 的 setVariant 已移除且 DataComponents 变体仅作用于物品堆，
        // 实体变种随机化这一纯外观行为暂时放弃，保持默认变种。

        return baby;
    }

    /**
     * 为原版动物的幼崽应用属性变异
     */
    private void applyVarianceToVanillaBaby(Animal baby, float variance) {
        RandomSource rand = baby.getRandom();

        // 1. 随机化成长时间
        int baseGrowthTime = 24000; // 20分钟
        float randomFactor = rand.nextFloat() * 2 - 1; // -1.0 到 1.0
        double growthMultiplier = 1.0 + (randomFactor * variance);
        int newGrowthTime = (int) (baseGrowthTime * growthMultiplier);
        baby.setAge(-newGrowthTime);

        List<Holder<Attribute>> attributes = new ArrayList<>();
        // 始终可选的其他属性
        attributes.add(Attributes.ATTACK_DAMAGE);
        attributes.add(Attributes.MOVEMENT_SPEED);
        attributes.add(Attributes.SCALE);

        // 随机决定额外选择几个属性（0~3个），总变异数为 1~4（因为生命值必选）
        int extraCount = rand.nextInt(4); // 0, 1, 2, or 3
        // 打乱并选取 extraCount 个其他属性
        Collections.shuffle(attributes, new Random());
        List<Holder<Attribute>> selected = new ArrayList<>();
        selected.add(Attributes.MAX_HEALTH); // 必选
        selected.addAll(attributes.subList(0, extraCount));
        // 应用变异
        for (Holder<Attribute> attr : selected) {
            applyAttributeVariance(baby, attr, variance);
        }

        // 变异后回满血（因为最大生命值可能已变）
        baby.setHealth(baby.getMaxHealth());

        // 3. 为马类动物应用属性变异
        if (baby instanceof AbstractHorse) {
            applyAttributeVariance(baby, Attributes.MOVEMENT_SPEED, variance);
            applyAttributeVariance(baby, Attributes.JUMP_STRENGTH, variance);
        }
    }

    private void applyAttributeVariance(
            LivingEntity entity,
            Holder<Attribute> attribute,
            float variance
    ) {
        AttributeInstance instance = entity.getAttribute(attribute);
        if (instance != null) {
            double base = instance.getBaseValue();
            // 生成 -1.0 到 1.0 之间的随机数
            double randomFactor = entity.getRandom().nextDouble() * 2.0 - 1.0;
            // 计算倍率：例如 variance=0.1, random=-0.5 => multiplier = 1.0 + (-0.05) = 0.95
            double multiplier = 1.0 + (randomFactor * variance);
            instance.setBaseValue(base * multiplier);
        }
    }

    /**
     * 检查是否是原版可繁殖动物
     */
    private boolean isVanillaBreedingAnimal(LivingEntity entity) {
        if (entity instanceof Animal) {
            // 检查是否是可以繁殖的动物
            return entity instanceof Chicken
                    || entity instanceof Cow
                    || entity instanceof Pig
                    || entity instanceof Sheep
                    || entity instanceof AbstractHorse
                    || entity instanceof Fox
                    || entity instanceof Cat
                    // 26.x：TamableAnimal#owner 字段移除，用 getOwnerReference()
                    || (entity instanceof TamableAnimal tamable && tamable.getOwnerReference() != null); // 驯服的狼、猫等
        }
        return false;
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            Item.TooltipContext context,
            TooltipDisplay display,
            Consumer<Component> adder,
            TooltipFlag type
    ) {
        adder.accept(Component.literal("§7对着拥有生物使用，以进行孤雌生殖。"));
        adder.accept(Component.literal("§7默认进行无性克隆，添加减数分裂附魔可使后代属性产生变异"));
        super.appendHoverText(stack, context, display, adder, type);
    }
}
