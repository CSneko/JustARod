package org.cneko.justarod.item.bdsm;

import net.fabricmc.fabric.api.item.v1.EnchantingContext;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.Level;
import org.cneko.justarod.entity.BDSMable;
import org.jetbrains.annotations.Nullable;

import java.util.function.ObjIntConsumer;
import java.util.function.ToIntFunction;

public abstract class AbstractBDSMItem extends Item {
    private final ToIntFunction<BDSMable> fieldGetter;
    private final ObjIntConsumer<BDSMable> fieldSetter;
    private final String alreadyHasMessage;
    private final String successMessage;
    private final int durationTicks;
    private final String alreadyHasColor;
    private final String successColor;

    public AbstractBDSMItem(
            Properties properties,
            ToIntFunction<BDSMable> fieldGetter,
            ObjIntConsumer<BDSMable> fieldSetter,
            String alreadyHasMessage,
            String successMessage
    ) {
        this(properties, fieldGetter, fieldSetter, alreadyHasMessage, successMessage, 20 * 60 * 5, "§c", "§a");
    }

    public AbstractBDSMItem(
            Properties properties,
            ToIntFunction<BDSMable> fieldGetter,
            ObjIntConsumer<BDSMable> fieldSetter,
            String alreadyHasMessage,
            String successMessage,
            int durationTicks
    ) {
        this(properties, fieldGetter, fieldSetter, alreadyHasMessage, successMessage, durationTicks, "§c", "§a");
    }

    public AbstractBDSMItem(
            Properties properties,
            ToIntFunction<BDSMable> fieldGetter,
            ObjIntConsumer<BDSMable> fieldSetter,
            String alreadyHasMessage,
            String successMessage,
            int durationTicks,
            String alreadyHasColor,
            String successColor
    ) {
        super(properties);
        this.fieldGetter = fieldGetter;
        this.fieldSetter = fieldSetter;
        this.alreadyHasMessage = alreadyHasMessage;
        this.successMessage = successMessage;
        this.durationTicks = durationTicks;
        this.alreadyHasColor = alreadyHasColor;
        this.successColor = successColor;
    }

    @Override
    public InteractionResult interactLivingEntity(
            ItemStack stack,
            Player user,
            LivingEntity entity,
            InteractionHand hand
    ) {
        if (entity instanceof BDSMable bdsm && !entity.level().isClientSide()) {
            int finalDuration = getExtendedDuration(stack);
            if (fieldGetter.applyAsInt(bdsm) > 0) {
                user.sendSystemMessage(Component.literal(alreadyHasColor + alreadyHasMessage));
                return InteractionResult.FAIL;
            } else {
                fieldSetter.accept(bdsm, finalDuration);
                user.sendSystemMessage(Component.literal(successColor + successMessage));
                if (!user.isCreative()) {
                    stack.shrink(1);
                }
                return InteractionResult.SUCCESS;
            }
        }
        return super.interactLivingEntity(stack, user, entity, hand);
    }

    @Override
    public InteractionResult use(Level world, Player user, InteractionHand hand) {
        ItemStack stack = user.getItemInHand(hand);
        // shift + 右键作用于自己
        if (!world.isClientSide() && user.isShiftKeyDown()) {
            int finalDuration = getExtendedDuration(stack);
            // PlayerMixin 让 Player 实现 BDSMable
            BDSMable self = (BDSMable) user;
            if (fieldGetter.applyAsInt(self) > 0) {
                user.sendSystemMessage(Component.literal(alreadyHasColor + alreadyHasMessage));
                return InteractionResult.FAIL;
            } else {
                fieldSetter.accept(self, finalDuration);
                user.sendSystemMessage(Component.literal(successColor + successMessage));
                if (!user.isCreative()) {
                    stack.shrink(1);
                }
                return InteractionResult.SUCCESS;
            }
        }
        return super.use(world, user, hand);
    }

    private int getExtendedDuration(@Nullable ItemStack stack) {
        if (stack == null) return durationTicks;
        int unbreaking = 0;
        ItemEnchantments enchantments = stack.get(DataComponents.ENCHANTMENTS);
        if (enchantments != null) {
            for (var entry : enchantments.entrySet()) {
                if (entry.getKey().is(Enchantments.UNBREAKING)) {
                    unbreaking = entry.getIntValue();
                }
            }
        }
        if (unbreaking > 0) {
            return durationTicks + durationTicks / 2 * unbreaking;
        }
        return durationTicks;
    }

    // 26.x：Item#isEnchantable / #getEnchantmentValue 已移除，附魔能力改由
    // DataComponents.ENCHANTABLE 组件决定（在 JRItems 注册属性时设置）。
    @Override
    public boolean canBeEnchantedWith(
            ItemStack stack,
            Holder<Enchantment> enchantment,
            EnchantingContext context
    ) {
        return super.canBeEnchantedWith(stack, enchantment, context) || enchantment.is(Enchantments.UNBREAKING);
    }
}
