package org.cneko.justarod.item.slime;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import org.cneko.justarod.entity.slime.TamedSlimeEntity;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * 史莱姆铃铛：
 * <ol>
 *   <li>对「体积最小的野生史莱姆」使用：若累计信任值已满，消耗 1 个铃铛转化为驯服史莱姆；</li>
 *   <li>对自己驯服的史莱姆右键：将铃铛绑定到该史莱姆（并同步触发召回）；</li>
 *   <li>对空气右键：远程召回已绑定的驯服史莱姆（支持跨维度，30 秒冷却）；若尚未绑定则自动搜索并绑定你已加载的驯服史莱姆。</li>
 * </ol>
 */
public class SlimeBellItem extends Item {

    private static final String KEY_SLIME_UUID = "BoundSlimeUuid";
    private static final String KEY_SLIME_NAME = "BoundSlimeName";

    public SlimeBellItem(Properties properties) {
        super(properties);
    }

    public static void bindSlime(ItemStack stack, TamedSlimeEntity slime) {
        if (stack.isEmpty() || slime == null) return;
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        tag.putString(KEY_SLIME_UUID, slime.getUUID().toString());
        tag.putString(KEY_SLIME_NAME, slime.getDisplayName().getString());
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    @Nullable
    public static UUID getBoundSlimeUuid(ItemStack stack) {
        if (stack.isEmpty()) return null;
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        String raw = tag.getStringOr(KEY_SLIME_UUID, "");
        if (raw.isEmpty()) return null;
        try {
            return UUID.fromString(raw);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    public static String getBoundSlimeName(ItemStack stack) {
        if (stack.isEmpty()) return "";
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return tag.getStringOr(KEY_SLIME_NAME, "");
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (!(level instanceof ServerLevel serverLevel)) {
            return InteractionResult.PASS;
        }
        MinecraftServer server = serverLevel.getServer();
        UUID boundUuid = getBoundSlimeUuid(stack);
        TamedSlimeEntity target = null;

        if (boundUuid != null) {
            for (ServerLevel lvl : server.getAllLevels()) {
                Entity found = lvl.getEntity(boundUuid);
                if (found instanceof TamedSlimeEntity slime && slime.isAlive() && slime.isOwner(player)) {
                    target = slime;
                    break;
                }
            }
            if (target == null) {
                player.sendOverlayMessage(Component.translatable("justarod.slime.recall.not_found")
                        .withStyle(ChatFormatting.YELLOW));
                return InteractionResult.FAIL;
            }
        } else {
            // 未绑定时自动查找玩家拥有的最近一只已加载驯服史莱姆（优先同维度）
            double bestDist = Double.MAX_VALUE;
            for (Entity e : serverLevel.getAllEntities()) {
                if (e instanceof TamedSlimeEntity slime && slime.isAlive() && slime.isOwner(player)) {
                    double d = slime.distanceToSqr(player);
                    if (d < bestDist) {
                        bestDist = d;
                        target = slime;
                    }
                }
            }
            if (target == null) {
                outer:
                for (ServerLevel lvl : server.getAllLevels()) {
                    if (lvl == serverLevel) continue;
                    for (Entity e : lvl.getAllEntities()) {
                        if (e instanceof TamedSlimeEntity slime && slime.isAlive() && slime.isOwner(player)) {
                            target = slime;
                            break outer;
                        }
                    }
                }
            }
            if (target == null) {
                player.sendOverlayMessage(Component.translatable("justarod.slime.recall.none_owned")
                        .withStyle(ChatFormatting.GRAY));
                return InteractionResult.FAIL;
            }
            bindSlime(stack, target);
        }

        if (target.isUncontrolled()) {
            player.sendOverlayMessage(Component.translatable("justarod.slime.uncontrolled"));
            return InteractionResult.FAIL;
        }
        if (target.getRecallCooldown() > 0) {
            player.sendOverlayMessage(Component.translatable("justarod.slime.recall.cooldown",
                    Math.max(1, target.getRecallCooldown() / 20)).withStyle(ChatFormatting.RED));
            return InteractionResult.FAIL;
        }
        bindSlime(stack, target);
        target.recallTo(player);
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, net.minecraft.world.item.component.TooltipDisplay display,
                                java.util.function.Consumer<Component> consumer, TooltipFlag flag) {
        String boundName = getBoundSlimeName(stack);
        if (!boundName.isEmpty()) {
            consumer.accept(Component.translatable("item.justarod.slime_bell.bound", boundName).withStyle(ChatFormatting.GREEN));
        }
        consumer.accept(Component.translatable("item.justarod.slime_bell.desc").withStyle(ChatFormatting.GRAY));
        consumer.accept(Component.translatable("item.justarod.slime_bell.hint").withStyle(ChatFormatting.DARK_GRAY));
    }

    /**
     * 野生史莱姆的信任值：由 {@code SlimeTrustMixin} 注入到原版史莱姆上并随存档保存
     * （26.x 移除了 Entity#getPersistentData，故走 mixin 字段）。
     */
    public static int getTrust(Entity slime) {
        if (slime instanceof Slime vanilla) {
            return ((org.cneko.justarod.mixin.SlimeTrustAccessor) vanilla).justarod$getTrust();
        }
        return 0;
    }

    public static void setTrust(Entity slime, int trust) {
        if (slime instanceof Slime vanilla) {
            ((org.cneko.justarod.mixin.SlimeTrustAccessor) vanilla).justarod$setTrust(trust);
        }
    }

    public static void addTrust(Entity slime, int amount) {
        setTrust(slime, getTrust(slime) + amount);
    }
}
