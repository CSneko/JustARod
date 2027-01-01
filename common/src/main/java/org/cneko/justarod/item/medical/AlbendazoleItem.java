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
 * 阿苯达唑片：硬核强效广谱驱虫药。
 * 真实药理：抑制虫体微管蛋白聚合、阻断葡萄糖摄取；Ⅰ~Ⅱ期直接杀灭，Ⅲ~Ⅳ期强排出的蛔虫娘生命垂危。
 */
public class AlbendazoleItem extends MedicalItem {

    public AlbendazoleItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level world, Player user, InteractionHand hand) {
        ItemStack stack = user.getItemInHand(hand);
        if (world.isClientSide()) return InteractionResult.SUCCESS;
        boolean ok = AscarisInfectionController.administerDewormer(user, AscarisInfectionController.DRUG_ALBENDAZOLE, user);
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
        return Component.literal("§7阿苯达唑片只能给玩家服用（或直接对粉白蛔虫娘使用）。");
    }

    @Override
    public void applyEffect(Player user, LivingEntity target, ItemStack stack, InteractionHand hand) {
        AscarisInfectionController.administerDewormer(target, AscarisInfectionController.DRUG_ALBENDAZOLE, user);
    }

    @Override
    public void consumeItem(Player user, LivingEntity target, ItemStack stack, InteractionHand hand) {
        if (!user.isCreative()) stack.shrink(1);
    }

    @Override
    public ActionMessages getSuccessMessages(Player user, LivingEntity target, ItemStack stack) {
        if (Objects.equals(user, target)) return null;
        return new ActionMessages(
                Component.literal("§b你给 " + target.getDisplayName().getString() + " 服用了阿苯达唑片。"),
                Component.literal("§b" + user.getDisplayName().getString() + " 让你服下了阿苯达唑片……")
        );
    }

    @Override
    public Optional<TooltipComponent> getTooltipImage(ItemStack stack) {
        return Optional.of(
                new ChemicalStructureTooltipData(Identifier.fromNamespaceAndPath("justarod", "textures/tooltip/albendazole.png"))
        );
    }
}
