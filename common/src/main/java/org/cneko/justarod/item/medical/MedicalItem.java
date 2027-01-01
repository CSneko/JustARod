package org.cneko.justarod.item.medical;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * 医疗物品的抽象基类
 */
public abstract class MedicalItem extends Item {

    /**
     * 用于保存操作成功时各种消息的数据类
     *
     * @param userSuccessMessage   发送给执行操作的玩家的消息
     * @param targetSuccessMessage 发送给目标实体(如果与用户不同)的消息
     * @param userExtraMessage     给用户的额外可选消息
     * @param targetExtraMessage   给目标的额外可选消息
     */
    public record ActionMessages(
            Component userSuccessMessage,
            Component targetSuccessMessage,
            Component userExtraMessage,
            Component targetExtraMessage
    ) {
        public ActionMessages(Component userSuccessMessage, Component targetSuccessMessage) {
            this(userSuccessMessage, targetSuccessMessage, null, null);
        }
    }

    public MedicalItem(Properties properties) {
        super(properties);
    }

    /**
     * 检查是否可以对目标执行操作
     *
     * @param user   执行操作的玩家
     * @param target 被操作的目标实体
     * @param stack  使用的物品堆栈
     * @param hand   持有物品的手
     * @return 如果可以执行操作返回true，否则返回false
     */
    public abstract boolean canApply(Player user, LivingEntity target, ItemStack stack, InteractionHand hand);

    /**
     * 获取当操作无法通过 {@code canApply} 检查时显示的消息
     *
     * @param user   执行操作的玩家
     * @param target 尝试操作的目标实体
     * @param stack  使用的物品堆栈
     * @return 失败消息的Text对象
     */
    public abstract Component getFailureMessage(Player user, LivingEntity target, ItemStack stack);

    /**
     * 对目标执行物品的核心效果
     * (例如：设置布尔标志、应用状态效果、掉落物品等)
     *
     * @param user   执行操作的玩家
     * @param target 被操作的目标实体
     * @param stack  使用的物品堆栈
     * @param hand   持有物品的手
     */
    public abstract void applyEffect(Player user, LivingEntity target, ItemStack stack, InteractionHand hand);

    /**
     * 在成功操作后消耗物品
     * 可以是减少堆栈数量或应用耐久损耗
     *
     * @param user   执行操作的玩家
     * @param target 被操作的目标实体
     * @param stack  使用的物品堆栈
     * @param hand   持有物品的手
     */
    public abstract void consumeItem(Player user, LivingEntity target, ItemStack stack, InteractionHand hand);

    /**
     * 获取操作成功时显示的消息集合
     *
     * @param user   执行操作的玩家
     * @param target 被操作的目标实体
     * @param stack  使用的物品堆栈
     * @return 包含相关消息的 {@link ActionMessages} 对象
     */
    public abstract ActionMessages getSuccessMessages(Player user, LivingEntity target, ItemStack stack);

    @Override
    public InteractionResult use(Level world, Player user, InteractionHand hand) {
        ItemStack stack = user.getItemInHand(hand);
        if (world.isClientSide()) return InteractionResult.PASS;

        // 只有按下 Shift 时才对自己使用
        if (!user.isShiftKeyDown()) {
            return InteractionResult.PASS;
        }

        InteractionResult result = performAction(user, user, stack, hand);

        return result == InteractionResult.SUCCESS
                ? InteractionResult.SUCCESS
                : InteractionResult.FAIL;
    }

    @Override
    public final InteractionResult interactLivingEntity(ItemStack stack, Player user, LivingEntity entity, InteractionHand hand) {
        if (user.level().isClientSide()) return InteractionResult.PASS;

        InteractionResult result = performAction(user, entity, stack, hand);

        // 如果对目标失败了，返回 FAIL 防止 fallback 到 use()
        return result == InteractionResult.SUCCESS ? InteractionResult.SUCCESS : InteractionResult.FAIL;
    }

    /**
     * 执行操作的核心共享逻辑
     */
    private InteractionResult performAction(Player user, LivingEntity target, ItemStack stack, InteractionHand hand) {
        if (canApply(user, target, stack, hand)) {
            // 执行操作
            applyEffect(user, target, stack, hand);

            // 消耗物品
            consumeItem(user, target, stack, hand);

            // 发送消息
            ActionMessages messages = getSuccessMessages(user, target, stack);
            if (messages != null) {
                if (messages.userSuccessMessage() != null) {
                    user.sendSystemMessage(messages.userSuccessMessage());
                }
                if (messages.userExtraMessage() != null) {
                    user.sendSystemMessage(messages.userExtraMessage());
                }

                // 如果目标是其他玩家，也给他们发送消息
                if (target != user && target instanceof Player targetPlayer) {
                    if (messages.targetSuccessMessage() != null) {
                        targetPlayer.sendSystemMessage(messages.targetSuccessMessage());
                    }
                    if (messages.targetExtraMessage() != null) {
                        targetPlayer.sendSystemMessage(messages.targetExtraMessage());
                    }
                }
            }

            return InteractionResult.SUCCESS;
        } else {
            // 发送失败消息
            Component failureMessage = getFailureMessage(user, target, stack);
            if (failureMessage != null) {
                user.sendSystemMessage(failureMessage);
            }
            return InteractionResult.FAIL;
        }
    }
}
