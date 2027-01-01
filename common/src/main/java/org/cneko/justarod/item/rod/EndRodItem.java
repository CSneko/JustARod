package org.cneko.justarod.item.rod;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import org.cneko.justarod.item.InsertionPedestalItem;
import org.cneko.justarod.item.JRComponents;
import org.cneko.justarod.item.electric.RemoteControlItem;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

/*
末地烛啊喵~♡ 我也想被大调查呀♡ 我也想和别人玩扣扣空间喵♡
 */
public abstract class EndRodItem extends Item implements EndRodItemInterface {
    public EndRodItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult onUse(ItemStack stack, @Nullable Level world, LivingEntity entity, int slot, boolean selected, int times) {
        // 添加计数
        int count = stack.getOrDefault(JRComponents.USED_TIME_MARK, 0);
        stack.set(JRComponents.USED_TIME_MARK, count + times);

        return InteractionResult.SUCCESS;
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
        // 将使用次数添加到tooltip中
        int markedCount = stack.getOrDefault(JRComponents.USED_TIME_MARK, 0);
        adder.accept(Component.translatable("item.justarod.end_rod.used_count", markedCount).withStyle(ChatFormatting.GREEN));
        adder.accept(Component.translatable("item.justarod.end_rod.owner", stack.getOrDefault(JRComponents.OWNER, "无")).withStyle(ChatFormatting.YELLOW));
    }

    @Override
    public void onCraftedBy(ItemStack stack, Player player) {
        super.onCraftedBy(stack, player);
        if (player != null) {
            stack.set(JRComponents.OWNER, player.getName().getString());
        }
    }

    /**
     * 已插入体内的末地烛每 tick 调用一次（由 {@link org.cneko.justarod.entity.Insertable#tickInside} 触发）。
     * 插入的末地烛不在背包里，不能靠 inventoryTick 的 slot 参数区分——背包格子传的也是 null。
     */
    public void tickInserted(ItemStack stack, @Nullable Level world, LivingEntity entity) {
    }

    public abstract EndRodInstructions getInstruction();

    /**
     * 这一份末地烛是不是正被拿在副手。
     * 用引用比较：ItemStack.equals 只比较物品与组件，背包里另一颗相同的烛也会被判为 true。
     */
    public static boolean isHeldInOffhand(LivingEntity entity, ItemStack stack) {
        if (entity.getItemInHand(InteractionHand.OFF_HAND) != stack) return false;
        ItemStack mainHand = entity.getItemInHand(InteractionHand.MAIN_HAND);
        if (mainHand.getItem() instanceof InsertionPedestalItem && !mainHand.has(JRComponents.ROD_INSIDE)) return false;
        if (mainHand.getItem() instanceof RemoteControlItem) return false;
        return true;
    }

    public static void addEffect(LivingEntity entity, @Nullable MobEffect effect, int duration, int amplifier) {
        if (entity != null && effect != null) {
            // 使用注册表 Holder 而不是 Holder.direct：
            // 这样添加的效果与服务端同步给客户端的效果 key 一致，能正确合并/匹配
            entity.addEffect(new MobEffectInstance(BuiltInRegistries.MOB_EFFECT.wrapAsHolder(effect), duration, amplifier));
        }
    }

    public static void addEffect(@Nullable LivingEntity entity, @Nullable Holder<MobEffect> effect, int duration, int amplifier) {
        if (entity == null || effect == null) return;
        entity.addEffect(new MobEffectInstance(effect, duration, amplifier));
    }

    public static boolean hasEffect(LivingEntity entity, @Nullable MobEffect effect) {
        // 26.x：JREffects 已是 Holder，这里仅处理可能传入裸 MobEffect 的旧调用
        return effect != null && entity.hasEffect(BuiltInRegistries.MOB_EFFECT.wrapAsHolder(effect));
    }
}
