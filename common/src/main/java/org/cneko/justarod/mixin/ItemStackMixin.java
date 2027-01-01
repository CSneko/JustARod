package org.cneko.justarod.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import org.cneko.justarod.body.BodyWorld;
import org.cneko.justarod.config.JRConfig;
import org.cneko.justarod.effect.JREffects;
import org.cneko.justarod.entity.Pregnant;
import org.cneko.justarod.item.JRItems;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/**
 * 26.1.2：Player#eat 已被移除，进食由 CONSUMABLE 组件驱动，统一从
 * ItemStack#finishUsingItem 入口处理“食用后”的 JustARod 专属效果。
 *
 * <p>兼容性说明：使用 MixinExtras 的 {@link WrapMethod} 包裹整个方法，而不是
 * {@code @Inject(at = @At("RETURN"))}。
 * GlitchCore（Biomes O' Plenty 等模组的前置）在同一方法的 TAIL 处注入了
 * {@code cancellable = true} 的回调并无条件调用 {@code cir.setReturnValue(...)}，
 * 会导致排在其后的任何 {@code RETURN}/{@code TAIL} 注入被短路跳过，
 * 表现为吞服蛔虫卵胶囊、生食感染、成虫期偷吃饱食度以及体内进食回调全部失效。
 * {@link WrapMethod} 包裹所有常规 Mixin 注入之后的完整方法体，无论其他模组是否提前返回，
 * 都能稳定执行进食前后处理，同时不影响其他模组的事件触发与返回值修改。</p>
 */
@Mixin(ItemStack.class)
public class ItemStackMixin {

    @Unique
    private static final Logger JUSTAROD$LOGGER = LoggerFactory.getLogger("JustARod");

    @WrapMethod(method = "finishUsingItem")
    private ItemStack justarod$wrapFinishUsingItem(Level level, LivingEntity user, Operation<ItemStack> original) {
        if (level.isClientSide() || !(user instanceof Player player)) {
            return original.call(level, user);
        }

        ItemStack self = (ItemStack) (Object) this;
        // 必须在 consume() 扣减数量前保留快照：否则吃掉最后一个物品时，
        // 原方法返回后 this.count 已变为 0，typeHolder() 会退化为 Items.AIR、组件退化为 EMPTY。
        ItemStack consumedSnapshot = self.copy();

        justarod$applyPreConsumeEffects(player, self);

        ItemStack result = original.call(level, user);

        if (!consumedSnapshot.isEmpty()) {
            try {
                org.cneko.justarod.ascaris.AscarisInfectionController.onFinishConsuming(player, consumedSnapshot);
                org.cneko.justarod.roach.RoachFamilyController.onPlayerFinishedEating(player, consumedSnapshot);
                if (player instanceof ServerPlayer host
                        && consumedSnapshot.has(DataComponents.FOOD)
                        && consumedSnapshot.has(DataComponents.CONSUMABLE)) {
                    BodyWorld.onPlayerFinishedEating(host);
                }
            } catch (RuntimeException e) {
                JUSTAROD$LOGGER.error("[JustARod] Failed to apply post-consume effects for {}", consumedSnapshot, e);
            }
        }
        return result;
    }

    @Unique
    private static void justarod$applyPreConsumeEffects(Player player, ItemStack stack) {
        if (!(player instanceof Pregnant pregnant)) {
            return;
        }

        if (stack.is(JRItems.Companion.getSHENBAO())) {
            // 肾宝提神：消除一部分疲劳
            if (pregnant.getFatigue() > 0) {
                pregnant.setFatigue(pregnant.getFatigue() - JRConfig.getShenbaoReliefTicks());
                player.sendSystemMessage(Component.nullToEmpty("§d肾宝入喉，感觉精神了不少……"));
            }
        }

        if (stack.is(Items.MILK_BUCKET)) {
            // 如果有HPV且在3天内
            if (pregnant.getHPV() > 0 && pregnant.getHPV() < 20L * 60 * 20 * 3) {
                pregnant.setHPV(0);
                player.removeEffect(JREffects.Companion.getHPV_EFFECT());
            }
        }

        if (stack.is(Items.ENCHANTED_GOLDEN_APPLE)) {
            // 如果有HPV且在6天内
            if (pregnant.getHPV() > 0 && pregnant.getHPV() < 20L * 60 * 20 * 6) {
                pregnant.setHPV(0);
                player.removeEffect(JREffects.Companion.getHPV_EFFECT());
            }
        }
    }
}
