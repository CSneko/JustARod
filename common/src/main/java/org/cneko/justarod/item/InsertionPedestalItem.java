package org.cneko.justarod.item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import org.cneko.justarod.JRIds;
import org.cneko.justarod.damage.JRDamageTypes;
import org.cneko.justarod.entity.Insertable;
import org.cneko.justarod.item.rod.SelfUsedItemInterface;
import org.cneko.toneko.common.mod.items.BazookaItem.Ammunition;

import java.util.function.Consumer;

/*
趁着别人不注意，偷偷脱下她的胖次给她塞一个进去
你不会以为我是姛吧
emm.... 也行
 */
public class InsertionPedestalItem extends Item implements Ammunition {

    public InsertionPedestalItem() {
        super(JRIds.itemProps("insertion_pedestal").stacksTo(1));
    }

    private boolean canLoadRod(ItemStack candidate) {
        return !candidate.isEmpty() && candidate.getItem() instanceof SelfUsedItemInterface;
    }

    private InteractionResult tryInsertIntoSelf(Level level, Player player, ItemStack usingStack) {
        if (!(player instanceof Insertable insertable)) return InteractionResult.PASS;
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (insertable.hasRodInside()) {
            player.sendOverlayMessage(
                    Component.translatable("item.justarod.insertion_pedestal.already_has_rod")
                            .withStyle(ChatFormatting.RED)
            );
            return InteractionResult.FAIL;
        }
        insertRod((Player & Insertable) player, player, usingStack);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BUNDLE_INSERT, SoundSource.PLAYERS, 0.9f, 1.0f);
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return stack.has(JRComponents.ROD_INSIDE);
    }

    /** 背包里右键叠放装填/取出：拿着自用型末地烛右键点底座装入；空光标右键点已装填底座取出。 */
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
        ItemStack current = stack.getOrDefault(JRComponents.ROD_INSIDE, ItemStack.EMPTY);
        if (other.isEmpty()) {
            if (current.isEmpty()) return false;
            access.set(current.copy());
            stack.remove(JRComponents.ROD_INSIDE);
            player.playSound(SoundEvents.BUNDLE_REMOVE_ONE, 0.8f, 1.0f);
            return true;
        }
        if (canLoadRod(other)) {
            ItemStack incoming = other.split(1);
            stack.set(JRComponents.ROD_INSIDE, incoming);
            if (!current.isEmpty()) {
                if (other.isEmpty()) {
                    access.set(current.copy());
                } else if (!player.addItem(current.copy())) {
                    player.drop(current.copy(), false);
                }
            }
            player.playSound(SoundEvents.BUNDLE_INSERT, 0.8f, 1.0f);
            return true;
        }
        return false;
    }

    /** 拿着底座在背包里右键点击自用型末地烛装入，或右键点击空格取出。 */
    @Override
    public boolean overrideStackedOnOther(
            ItemStack stack,
            Slot slot,
            ClickAction action,
            Player player
    ) {
        if (action != ClickAction.SECONDARY) return false;
        ItemStack target = slot.getItem();
        ItemStack current = stack.getOrDefault(JRComponents.ROD_INSIDE, ItemStack.EMPTY);
        if (target.isEmpty()) {
            if (current.isEmpty() || !slot.mayPlace(current)) return false;
            slot.set(current.copy());
            stack.remove(JRComponents.ROD_INSIDE);
            player.playSound(SoundEvents.BUNDLE_REMOVE_ONE, 0.8f, 1.0f);
            return true;
        }
        if (canLoadRod(target) && slot.mayPickup(player)) {
            if (current.isEmpty()) {
                ItemStack taken = slot.safeTake(1, 1, player);
                if (!taken.isEmpty()) {
                    stack.set(JRComponents.ROD_INSIDE, taken);
                    player.playSound(SoundEvents.BUNDLE_INSERT, 0.8f, 1.0f);
                    return true;
                }
            } else if (target.getCount() == 1 && slot.mayPlace(current)) {
                slot.set(current.copy());
                stack.set(JRComponents.ROD_INSIDE, target.copy());
                player.playSound(SoundEvents.BUNDLE_INSERT, 0.8f, 1.0f);
                return true;
            } else {
                ItemStack taken = slot.safeTake(1, 1, player);
                if (!taken.isEmpty()) {
                    stack.set(JRComponents.ROD_INSIDE, taken);
                    if (!player.addItem(current.copy())) {
                        player.drop(current.copy(), false);
                    }
                    player.playSound(SoundEvents.BUNDLE_INSERT, 0.8f, 1.0f);
                    return true;
                }
            }
        }
        return false;
    }

    // 26.x：参数改为非空
    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player user, LivingEntity entity, InteractionHand hand) {
        if (!(entity instanceof Insertable insertable)) {
            return super.interactLivingEntity(stack, user, entity, hand);
        }
        ItemStack rod = stack.getOrDefault(JRComponents.ROD_INSIDE, ItemStack.EMPTY);
        if (rod.isEmpty()) {
            if (!user.level().isClientSide()) {
                user.sendOverlayMessage(
                        Component.translatable("item.justarod.insertion_pedestal.no_rod")
                                .withStyle(ChatFormatting.RED)
                );
            }
            return InteractionResult.FAIL;
        }
        if (user.level().isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        // 已经在里面了哇，塞不进去啦
        if (insertable.hasRodInside()) {
            user.sendOverlayMessage(
                    Component.translatable("item.justarod.insertion_pedestal.already_has_rod")
                            .withStyle(ChatFormatting.RED)
            );
            return InteractionResult.FAIL;
        }
        Component rodName = rod.getHoverName().copy();
        // 插入
        insertRod((LivingEntity & Insertable) entity, user, stack);
        entity.level().playSound(null, entity.getX(), entity.getY(), entity.getZ(), SoundEvents.BUNDLE_INSERT, SoundSource.PLAYERS, 0.9f, 0.9f);
        user.sendOverlayMessage(
                Component.translatable("item.justarod.insertion_pedestal.insert_success", rodName, entity.getDisplayName())
                        .withStyle(ChatFormatting.GREEN)
        );
        return InteractionResult.SUCCESS;
    }

    /** 副手持自用末地烛右键装入；已装填时潜行右键对自己插入。 */
    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack usingStack = player.getItemInHand(hand);
        if (hand == InteractionHand.MAIN_HAND) {
            ItemStack offhand = player.getItemInHand(InteractionHand.OFF_HAND);
            if (usingStack.getOrDefault(JRComponents.ROD_INSIDE, ItemStack.EMPTY).isEmpty() && canLoadRod(offhand)) {
                if (!level.isClientSide()) {
                    ItemStack incoming = offhand.split(1);
                    usingStack.set(JRComponents.ROD_INSIDE, incoming);
                    player.playSound(SoundEvents.BUNDLE_INSERT, 0.8f, 1.0f);
                    if (player instanceof ServerPlayer serverPlayer) {
                        serverPlayer.sendOverlayMessage(Component.translatable(
                                "item.justarod.insertion_pedestal.loaded",
                                Component.translatable(incoming.getItem().getDescriptionId())
                        ).withStyle(ChatFormatting.GREEN));
                    }
                }
                return InteractionResult.SUCCESS;
            }
        }
        if (player.isShiftKeyDown() && usingStack.has(JRComponents.ROD_INSIDE)) {
            return tryInsertIntoSelf(level, player, usingStack);
        }
        return super.use(level, player, hand);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        ItemStack usingStack = context.getItemInHand();
        if (player != null && player.isShiftKeyDown() && usingStack.has(JRComponents.ROD_INSIDE)) {
            return tryInsertIntoSelf(context.getLevel(), player, usingStack);
        }
        return super.useOn(context);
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
        ItemStack rod = stack.getOrDefault(JRComponents.ROD_INSIDE, ItemStack.EMPTY);
        if (rod.isEmpty()) {
            adder.accept(Component.translatable("item.justarod.insertion_pedestal.no_rod").withStyle(ChatFormatting.GRAY));
            adder.accept(Component.translatable("item.justarod.insertion_pedestal.hint_load").withStyle(ChatFormatting.DARK_GRAY));
        } else {
            adder.accept(Component.translatable("item.justarod.insertion_pedestal.has_rod", Component.translatable(rod.getItem().getDescriptionId())).withStyle(ChatFormatting.LIGHT_PURPLE));
            rod.getItem().appendHoverText(rod, context, display, adder, type);
            adder.accept(Component.translatable("item.justarod.insertion_pedestal.hint_use").withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    @Override
    public void hitOnEntity(LivingEntity shooter, LivingEntity target, ItemStack bazooka, ItemStack ammo) {
        if (ammo != null && target instanceof Insertable && shooter instanceof Player player && !target.level().isClientSide()) {
            interactLivingEntity(ammo, player, target, InteractionHand.MAIN_HAND);
        }
    }

    @Override
    public void hitOnBlock(LivingEntity p0, BlockPos p1, ItemStack p2, ItemStack p3) {
    }

    @Override
    public void hitOnAir(LivingEntity p0, BlockPos p1, ItemStack p2, ItemStack p3) {
    }

    @Override
    public float getSpeed(ItemStack p0, ItemStack p1) {
        return 1f;
    }

    @Override
    public float getMaxDistance(ItemStack p0, ItemStack p1) {
        return 30f;
    }

    @Override
    public int getCooldownTicks(ItemStack p0, ItemStack p1) {
        return 20;
    }

    public static boolean hasRodInside(ServerPlayer player) {
        return ((Insertable) player).hasRodInside();
    }

    public static <T extends LivingEntity & Insertable> InteractionResult insertRod(T self, Player player, ItemStack pedestal) {
        self.setRodInside(pedestal.getOrDefault(JRComponents.ROD_INSIDE, ItemStack.EMPTY).copy());
        if (!player.hasInfiniteMaterials()) {
            pedestal.remove(JRComponents.ROD_INSIDE);
        }
        // 受伤（26.x：Entity#hurt(DamageSource,float) 移除，改用 hurtServer）
        Level lvl = self.level();
        if (lvl instanceof ServerLevel serverLevel) {
            self.hurtServer(serverLevel, JRDamageTypes.sexualExcitement(self), 4f);
        }
        if (self instanceof Player selfPlayer) {
            selfPlayer.sendSystemMessage(Component.translatable("item.justarod.insertion_pedestal.insert_rod"));
        }
        return InteractionResult.SUCCESS;
    }

    private static String getItemId(Item item) {
        Identifier key = BuiltInRegistries.ITEM.getKey(item);
        return key != null ? key.getPath() : "";
    }
}
