package org.cneko.justarod.item.rod;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import org.cneko.justarod.JRIds;
import org.cneko.justarod.api.NetWorkingRodData;
import org.cneko.justarod.item.JRComponents;
import org.jetbrains.annotations.Nullable;

// 都看到这里了，还不去给我点个三连啊，不理你了哼！
public class NetWorkingRodItem extends SelfUsedItem {
    public NetWorkingRodItem() {
        super(JRIds.itemProps("networking_rod")
                .stacksTo(1)
                .durability(NetWorkingRodData.MAX_DAMAGE)
                .component(JRComponents.SPEED, NetWorkingRodData.SPEED)
                .component(JRComponents.USED_TIME_MARK, 0));
    }

    @Override
    public int getRodSpeed(@Nullable ItemStack stack) {
        return NetWorkingRodData.SPEED;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        updateData(context.getPlayer(), context.getItemInHand());
        return super.useOn(context);
    }

    @Override
    public void onCraftedBy(ItemStack stack, Player player) {
        super.onCraftedBy(stack, player);
        stack.set(DataComponents.MAX_DAMAGE, NetWorkingRodData.MAX_DAMAGE);
    }

    public void updateData(@Nullable Player player, @Nullable ItemStack stack) {
        NetWorkingRodData.update();
        if (stack != null) {
            stack.set(DataComponents.MAX_DAMAGE, NetWorkingRodData.MAX_DAMAGE);
        }
        if (player != null) {
            player.sendOverlayMessage(Component.translatable("item.justarod.networking_rod.update"));
        }
    }

    @Override
    public ItemStack getDefaultInstance() {
        ItemStack stack = super.getDefaultInstance();
        stack.set(DataComponents.MAX_DAMAGE, NetWorkingRodData.MAX_DAMAGE);
        return stack;
    }
}
