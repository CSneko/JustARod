package org.cneko.justarod.item.rod;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import org.cneko.justarod.JRIds;
import org.cneko.justarod.effect.JREffects;
import org.cneko.justarod.item.JRComponents;
import org.cneko.justarod.packet.InjectableFluidPayload;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.function.Consumer;

/**
 * 注入式末地烛：插入逻辑复用 {@link SelfUsedItem}（副手每 tick 使用一次），
 * 额外提供「储存最多 3 桶单一流体」和「连续插入 15 秒后把储存的流体喷进去」。
 * <p>
 * - 主手持本物品、副手持水/岩浆/牛奶桶时右键：灌入 1000 mB（只允许一种流体）。
 * - 插入累计 300 tick（15 秒）后：清空 1000 mB，给使用者发滤镜并挂上对应 buff：
 *   水 → 「喷... 喷进来了...」+ 缓慢 I（3 分钟，屁股持续冒水花）；
 *   牛奶 → 同上，粒子换成白色；
 *   岩浆 → 「好烫...」，效果等同点燃 6 秒，入水即灭。
 * - 无耐久；没有流体时完全不触发（连插入的高潮/润滑那套效果都不走）。
 */
public class InjectableEndRodItem extends SelfUsedItem {
    /** 容量：3 桶。 */
    public static final int MAX_FLUID = 3000;

    /** 一桶 = 1000 mB。 */
    public static final int BUCKET_VOLUME = 1000;

    /** 插入 15 秒后喷入。 */
    public static final int INJECT_TICKS = 300;

    /** 全屏滤镜持续时间：15 秒。 */
    public static final int FILTER_TICKS = 300;

    /** 水/牛奶的 buff 持续时间：3 分钟。 */
    public static final int FLUID_EFFECT_TICKS = 3600;

    /** 岩浆 buff 的持续时间：6 秒（等同于燃烧时间）。 */
    public static final int LAVA_EFFECT_TICKS = 120;

    public static final String WATER = "minecraft:water";
    public static final String LAVA = "minecraft:lava";
    public static final String MILK = "minecraft:milk";

    public InjectableEndRodItem() {
        super(JRIds.itemProps("injectable_end_rod")
                .stacksTo(1)
                .component(JRComponents.USED_TIME_MARK, 0)
                .component(JRComponents.SPEED, 1));
    }

    @Nullable
    public static String fluidOf(ItemStack stack) {
        return stack.get(JRComponents.INJECTABLE_FLUID);
    }

    public static int amountOf(ItemStack stack) {
        return stack.getOrDefault(JRComponents.INJECTABLE_FLUID_AMOUNT, 0);
    }

    public static int progressOf(ItemStack stack) {
        return stack.getOrDefault(JRComponents.USED_TIME_MARK, 0);
    }

    /** 副手桶对应的流体 id；不是可灌入的桶则返回 null。 */
    @Nullable
    public static String bucketFluid(ItemStack stack) {
        if (stack.is(Items.WATER_BUCKET)) return WATER;
        if (stack.is(Items.LAVA_BUCKET)) return LAVA;
        if (stack.is(Items.MILK_BUCKET)) return MILK;
        return null;
    }

    public static Component fluidName(String fluid) {
        return Component.translatable("justarod.fluid." + fluid.replace(':', '.'));
    }

    /** 无耐久：基类判断「还能不能扣耐久」时永远放行。 */
    @Override
    public boolean canDamage(ItemStack stack, int amount) {
        return true;
    }

    /** 无耐久：故意不扣。 */
    @Override
    public void damage(ItemStack stack, int amount, @Nullable Level world) {
    }

    /**
     * 只有副手会触发；没有流体时什么都不做——连 {@link #useOnSelf} 都不调用，
     * 所以高潮/润滑那一整串效果也不会出现，进度也不会涨。
     */
    @Override
    public void inventoryTick(
            ItemStack stack,
            ServerLevel world,
            Entity entity,
            @Nullable EquipmentSlot slot
    ) {
        if (!(entity instanceof LivingEntity living)) return;
        if (world.isClientSide()) return;
        if (!isHeldInOffhand(living, stack)) return;
        if (amountOf(stack) < BUCKET_VOLUME) {
            // 没流体：清掉残留进度并保持静默
            if (progressOf(stack) != 0) stack.set(JRComponents.USED_TIME_MARK, 0);
            return;
        }
        useOnSelf(stack, world, living, slot != null ? slot.ordinal() : -1, true);
    }

    /** 已插入状态：规则同上——无流体就静默，有流体才走插入效果（也不会掉耐久）。 */
    @Override
    public void tickInserted(ItemStack stack, @Nullable Level world, LivingEntity entity) {
        if (amountOf(stack) < BUCKET_VOLUME) {
            if (progressOf(stack) != 0) stack.set(JRComponents.USED_TIME_MARK, 0);
            return;
        }
        useOnSelf(stack, world, entity, -1, true);
    }

    private boolean tryFillFromFluid(ItemStack stack, String fluid, Player player) {
        String current = fluidOf(stack);
        int amount = amountOf(stack);
        if (current != null && !Objects.equals(current, fluid)) {
            if (player instanceof ServerPlayer serverPlayer) {
                serverPlayer.sendOverlayMessage(Component.translatable("message.justarod.injectable_end_rod.wrong_fluid", fluidName(current))
                        .withStyle(ChatFormatting.RED));
            }
            return false;
        }
        if (amount + BUCKET_VOLUME > MAX_FLUID) {
            if (player instanceof ServerPlayer serverPlayer) {
                serverPlayer.sendOverlayMessage(Component.translatable("message.justarod.injectable_end_rod.full")
                        .withStyle(ChatFormatting.YELLOW));
            }
            return false;
        }
        stack.set(JRComponents.INJECTABLE_FLUID, fluid);
        stack.set(JRComponents.INJECTABLE_FLUID_AMOUNT, amount + BUCKET_VOLUME);
        player.playSound(
                Objects.equals(fluid, LAVA) ? SoundEvents.BUCKET_EMPTY_LAVA : SoundEvents.BUCKET_EMPTY,
                0.8f, 1.1f
        );
        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.sendOverlayMessage(Component.translatable("message.justarod.injectable_end_rod.filled",
                    fluidName(fluid), amount + BUCKET_VOLUME, MAX_FLUID).withStyle(ChatFormatting.AQUA));
        }
        return true;
    }

    /** 背包里直接拿水/奶/岩浆桶右键点击注入式末地烛灌液（比副手拿桶顺手得多）。 */
    @Override
    public boolean overrideOtherStackedOnMe(
            ItemStack stack,
            ItemStack other,
            Slot slot,
            ClickAction action,
            Player player,
            SlotAccess access
    ) {
        if (action != ClickAction.SECONDARY) return false;
        String fluid = bucketFluid(other);
        if (fluid == null) return false;
        if (!tryFillFromFluid(stack, fluid, player)) return true;
        if (!player.hasInfiniteMaterials()) {
            access.set(new ItemStack(Items.BUCKET));
        }
        return true;
    }

    /** 背包里拿着注入式末地烛右键点击水/奶/岩浆桶也能直接吸水/奶/岩浆。 */
    @Override
    public boolean overrideStackedOnOther(
            ItemStack stack,
            Slot slot,
            ClickAction action,
            Player player
    ) {
        if (action != ClickAction.SECONDARY) return false;
        ItemStack target = slot.getItem();
        String fluid = bucketFluid(target);
        if (fluid == null) return false;
        if (!slot.mayPickup(player)) return false;
        if (!tryFillFromFluid(stack, fluid, player)) return true;
        if (!player.hasInfiniteMaterials()) {
            slot.set(new ItemStack(Items.BUCKET));
        }
        return true;
    }

    /**
     * 主手右键：从副手桶灌入流体。其它情况交还给默认逻辑（副手插入由 inventoryTick 处理）。
     */
    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        ItemStack stack = player.getItemInHand(InteractionHand.MAIN_HAND);
        String fluid = bucketFluid(player.getItemInHand(InteractionHand.OFF_HAND));
        if (fluid == null) return InteractionResult.PASS;
        if (level.isClientSide()) return InteractionResult.SUCCESS;

        String current = fluidOf(stack);
        int amount = amountOf(stack);
        if (current != null && !Objects.equals(current, fluid)) {
            player.sendSystemMessage(Component.translatable("message.justarod.injectable_end_rod.wrong_fluid", fluidName(current)));
            return InteractionResult.FAIL;
        }
        if (amount + BUCKET_VOLUME > MAX_FLUID) {
            player.sendSystemMessage(Component.translatable("message.justarod.injectable_end_rod.full"));
            return InteractionResult.FAIL;
        }

        stack.set(JRComponents.INJECTABLE_FLUID, fluid);
        stack.set(JRComponents.INJECTABLE_FLUID_AMOUNT, amount + BUCKET_VOLUME);
        // 创造模式（无限材料）不消耗桶；用 hasInfiniteMaterials 而不是 isCreative，
        // 后者在 26.x 只看 gameMode()，对模拟玩家/旁观切换不敏感。
        if (!player.hasInfiniteMaterials()) {
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.BUCKET));
        }
        player.sendSystemMessage(Component.translatable("message.justarod.injectable_end_rod.filled",
                fluidName(fluid), amount + BUCKET_VOLUME, MAX_FLUID));
        return InteractionResult.SUCCESS;
    }

    /** 插入时每 tick 由 {@link SelfUsedItem} 调用一次，这里累计时间并在满 30 秒时喷入。 */
    @Override
    public InteractionResult onUse(
            ItemStack stack,
            @Nullable Level world,
            LivingEntity entity,
            int slot,
            boolean selected,
            int times
    ) {
        String fluid = fluidOf(stack);
        int amount = amountOf(stack);
        if (fluid == null || amount < BUCKET_VOLUME) {
            // 没有可注入的流体时不计时，避免「存液前先攒满 30 秒」。
            if (progressOf(stack) != 0) stack.set(JRComponents.USED_TIME_MARK, 0);
            return InteractionResult.SUCCESS;
        }

        int progress = progressOf(stack) + 1;
        if (progress < INJECT_TICKS) {
            stack.set(JRComponents.USED_TIME_MARK, progress);
            return InteractionResult.SUCCESS;
        }

        int remaining = amount - BUCKET_VOLUME;
        stack.set(JRComponents.USED_TIME_MARK, 0);
        stack.set(JRComponents.INJECTABLE_FLUID_AMOUNT, remaining);
        if (remaining <= 0) stack.remove(JRComponents.INJECTABLE_FLUID);
        inject(entity, fluid);
        return InteractionResult.SUCCESS;
    }

    private void inject(LivingEntity entity, String fluid) {
        if (entity instanceof ServerPlayer serverPlayer) {
            ServerPlayNetworking.send(serverPlayer, new InjectableFluidPayload(fluid, FILTER_TICKS));
            serverPlayer.sendSystemMessage(Component.translatable("message.justarod.injectable_end_rod.injected", fluidName(fluid)));
        }
        if (Objects.equals(fluid, LAVA)) {
            // 岩浆：「好烫...」效果等同点燃 6 秒，入水即灭
            EndRodItem.addEffect(entity, JREffects.INJECTED_LAVA_EFFECT, LAVA_EFFECT_TICKS, 0);
        } else {
            // 水与牛奶共用「喷... 喷进来了...」，都附带缓慢 I
            EndRodItem.addEffect(entity, JREffects.INJECTED_FLUID_EFFECT, FLUID_EFFECT_TICKS, 0);
            EndRodItem.addEffect(entity, MobEffects.SLOWNESS, FLUID_EFFECT_TICKS, 0);
        }
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            TooltipContext context,
            TooltipDisplay display,
            Consumer<Component> adder,
            TooltipFlag type
    ) {
        super.appendHoverText(stack, context, display, adder, type);
        String fluid = fluidOf(stack);
        if (fluid == null || amountOf(stack) <= 0) {
            adder.accept(Component.translatable("item.justarod.injectable_end_rod.empty").withStyle(ChatFormatting.GRAY));
            adder.accept(Component.translatable("item.justarod.injectable_end_rod.fill_hint").withStyle(ChatFormatting.DARK_GRAY));
            return;
        }
        adder.accept(Component.translatable("item.justarod.injectable_end_rod.fluid",
                fluidName(fluid), amountOf(stack), MAX_FLUID).withStyle(ChatFormatting.AQUA));
        adder.accept(Component.translatable("item.justarod.injectable_end_rod.progress",
                progressOf(stack) * 100 / INJECT_TICKS).withStyle(ChatFormatting.DARK_AQUA));
        adder.accept(Component.translatable("item.justarod.injectable_end_rod.fill_hint").withStyle(ChatFormatting.DARK_GRAY));
    }
}
