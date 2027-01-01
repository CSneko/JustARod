package org.cneko.justarod.item.custom;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.cneko.justarod.item.JRComponents;

public class PantsuGetterItem extends Item {
    public PantsuGetterItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player user, LivingEntity entity, InteractionHand hand) {
        if (entity.level().isClientSide()) return InteractionResult.PASS;

        // 检查目标腿部装备
        ItemStack legStack = entity.getItemBySlot(EquipmentSlot.LEGS);

        if (!legStack.isEmpty() && legStack.getItem() instanceof PantsuItem) {
            // 1. 复制胖次
            ItemStack stolenPantsu = legStack.copy();

            // 2. 标记原主人的名字 (如果还没有主人)
            if (!stolenPantsu.has(JRComponents.OWNER)) {
                // 如果是玩家，用玩家名；如果是生物，用自定义名或类型名
                String ownerName = entity.getName().getString();
                stolenPantsu.set(JRComponents.OWNER, ownerName);
            }

            // 3. 给予偷窃者
            if (!user.addItem(stolenPantsu)) {
                user.drop(stolenPantsu, false);
            }

            // 4. 移除受害者身上的胖次
            entity.setItemSlot(EquipmentSlot.LEGS, ItemStack.EMPTY);

            // 5. 反馈
            user.sendSystemMessage(Component.literal("§d你成功偷走了 " + entity.getName().getString() + " 的胖次！"));
            // 给受害者发消息
            if (entity instanceof Player victim) {
                victim.sendSystemMessage(Component.literal("§c感觉下半身凉飕飕的..."));
            }

            return InteractionResult.SUCCESS;
        }

        return InteractionResult.PASS;
    }
}
