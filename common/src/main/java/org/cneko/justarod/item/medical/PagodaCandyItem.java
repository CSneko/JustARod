package org.cneko.justarod.item.medical;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.cneko.justarod.ascaris.AscarisInfectionController;
import org.cneko.justarod.item.tooltip.ChemicalStructureTooltipData;

import java.util.Objects;
import java.util.Optional;

/**
 * 宝塔糖（枸橼酸哌嗪）：童年回忆温和麻痹型驱虫药。
 * 真实药理：弛缓性麻痹蛔虫神经肌肉接头，在成虫期可活体软瘫排出粉白蛔虫娘（最佳收服路线）。
 */
public class PagodaCandyItem extends MedicalItem {

    public PagodaCandyItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level world, Player user, InteractionHand hand) {
        ItemStack stack = user.getItemInHand(hand);
        if (world.isClientSide()) return InteractionResult.SUCCESS;
        boolean ok = AscarisInfectionController.administerDewormer(user, AscarisInfectionController.DRUG_PAGODA, user);
        if (ok) {
            consumeItem(user, user, stack, hand);
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.FAIL;
    }

    @Override
    public boolean canApply(Player user, LivingEntity target, ItemStack stack, InteractionHand hand) {
        return target instanceof Player && !AscarisInfectionController.isExpelling(target);
    }

    @Override
    public Component getFailureMessage(Player user, LivingEntity target, ItemStack stack) {
        return Component.literal("§7宝塔糖只能喂给玩家（或直接对着粉白蛔虫娘使用）。");
    }

    @Override
    public void applyEffect(Player user, LivingEntity target, ItemStack stack, InteractionHand hand) {
        AscarisInfectionController.administerDewormer(target, AscarisInfectionController.DRUG_PAGODA, user);
    }

    @Override
    public void consumeItem(Player user, LivingEntity target, ItemStack stack, InteractionHand hand) {
        if (!user.isCreative()) stack.shrink(1);
    }

    @Override
    public ActionMessages getSuccessMessages(Player user, LivingEntity target, ItemStack stack) {
        if (Objects.equals(user, target)) return null;
        return new ActionMessages(
                Component.literal("§d你喂给了 " + target.getDisplayName().getString() + " 一颗香甜的宝塔糖。"),
                Component.literal("§d" + user.getDisplayName().getString() + " 喂给你吃了一颗粉白宝塔糖……")
        );
    }

    @Override
    public Optional<TooltipComponent> getTooltipImage(ItemStack stack) {
        return Optional.of(
                new ChemicalStructureTooltipData(Identifier.fromNamespaceAndPath("justarod", "textures/tooltip/piperazine.png"))
        );
    }
}
