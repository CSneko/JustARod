package org.cneko.justarod.item.rod;

import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.cneko.justarod.JRAttributes;
import org.cneko.justarod.damage.JRDamageTypes;
import org.cneko.justarod.effect.JREffects;
import org.cneko.justarod.entity.Powerable;
import org.cneko.justarod.item.JRComponents;
import org.jetbrains.annotations.Nullable;

/**
 * 给自己使用的末地烛接口
 */
public interface SelfUsedItemInterface extends EndRodItemInterface {
    /**
     * 使用末地烛
     *
     * @param stack    使用的末地烛
     * @param world    使用的末地烛所在的世界
     * @param entity   使用的末地烛所在的实体
     * @param slot     使用的末地烛所在的槽位
     * @param selected 是否是选中的末地烛
     * @return 使用结果
     */
    default InteractionResult useOnSelf(ItemStack stack, @Nullable Level world, LivingEntity entity, int slot, boolean selected) {
        int speed = this.getRodSpeed(stack);
        if (this.canDamage(stack, speed)) {
            this.damage(stack, speed, world);
        } else {
            return InteractionResult.FAIL;
        }
        if (speed <= 0) {
            // 喵？
            return InteractionResult.FAIL;
        }
        // 这个速度... 什么东西啊
        if (speed >= 10000) return InteractionResult.PASS;
        onUse(stack, world, entity, slot, selected, speed);

        // 要... 要高潮了
        // 已有高潮效果时不再刷新，让它可以自然结束（避免无限高潮）
        if (!entity.hasEffect(JREffects.ORGASM_EFFECT)) {
            EndRodItem.addEffect(entity, JREffects.ORGASM_EFFECT, 100, (int) Math.sqrt((float) speed));
        }

        // 润滑还是得要的哦
        double lubricate = entity.getAttributeValue(JRAttributes.PLAYER_LUBRICATING);
        if (lubricate == 0.0) lubricate = 1.0;

        // 最终的伤害指数
        double amount = speed / lubricate;

        if (amount >= 10) {
            // 痛死了！！！
            entity.hurt(JRDamageTypes.sexualExcitement(entity), (float) (amount * 0.3));
        }
        if (amount >= 100) {
            // 被草飞了喵
            RandomSource random = world != null ? world.getRandom() : null;
            double dx = (random != null ? random.nextFloat() : 0f) * 0.05;
            double dy = (random != null ? random.nextFloat() * amount : 0f) * 0.01;
            double dz = (random != null ? random.nextFloat() : 0f) * 0.05;
            entity.move(MoverType.SHULKER_BOX, new Vec3(dx, dy, dz));
        }

        // 要晕掉惹...
        if (entity instanceof Powerable powerable) {
            powerable.setPower(powerable.getPower() - 0.1);
        }

        // TODO： 淫叫
        return InteractionResult.SUCCESS;
    }

    default int getRodSpeed(@Nullable ItemStack stack) {
        if (stack != null) return stack.getComponents().getOrDefault(JRComponents.SPEED, 1);
        return 1;
    }
}
