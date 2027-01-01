package org.cneko.justarod.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import org.cneko.justarod.entity.Pregnant;

import java.util.List;
import java.util.function.Consumer;

public class FreeMatingItem extends Item {

    public FreeMatingItem(Properties properties) {
        super(properties);
    }

    // 26.x：覆写签名参数不可空
    @Override
    public InteractionResult interactLivingEntity(
            ItemStack stack,
            Player user,
            LivingEntity entity,
            InteractionHand hand
    ) {
        // PlayerMixin 让 Player 实现 Pregnant（编译期需显式转换）
        Pregnant pregnantUser = (Pregnant) user;
        if (!user.level().isClientSide()) {
            if (!pregnantUser.canPregnant()) {
                user.sendSystemMessage(Component.literal("§c你目前还不能怀孕哦"));
            } else {
                // 26.x：Inventory#offhand 字段移除，改用 getOffhandItem()（原逻辑：副手没有 BYT 才会怀孕）
                if (!user.getOffhandItem().is(JRItems.BYT)) {
                    pregnantUser.tryPregnant();
                    pregnantUser.setBabyCount(pregnantUser.calculateBabyCount(entity));
                    pregnantUser.setChildrenType(entity.getType());
                    user.sendSystemMessage(Component.literal("§a交配完成！"));
                    user.sendSystemMessage(Component.literal("§b你怀上了" + Component.translatable(entity.getType().getDescriptionId()).getString() + "的宝宝哦~"));
                    // 获取对方的负面buff
                    List<MobEffectInstance> effects = entity.getActiveEffects().stream()
                            .filter(it -> !it.getEffect().value().isBeneficial())
                            .toList();
                    if (!effects.isEmpty()) {
                        for (MobEffectInstance effect : effects) {
                            user.addEffect(effect);
                        }
                        user.sendSystemMessage(Component.literal("§c你被对方传染了！"));
                    }
                } else {
                    if (!user.hasInfiniteMaterials()) {
                        user.getOffhandItem().shrink(1);
                    }
                    user.sendSystemMessage(Component.literal("§a交配完成！"));
                    user.sendSystemMessage(Component.literal("§b你并没有怀孕哦~"));
                    user.sendSystemMessage(Component.literal("§c你没有感染对方的疾病"));
                }
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            TooltipContext context,
            TooltipDisplay display,
            Consumer<Component> adder,
            TooltipFlag type
    ) {
        adder.accept(Component.translatable("item.justarod.free_mating.hint").withStyle(ChatFormatting.GRAY));
        super.appendHoverText(stack, context, display, adder, type);
    }
}
