package org.cneko.justarod.event;

import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.cneko.justarod.JRUtil;
import org.cneko.justarod.entity.Pregnant;

public class LactationInteractionEvents {
    public static void init() {
        // 1. 对着其他实体右键挤奶 (例如玩家拿着桶对猫娘右键)
        // 26.x：回调签名参数不可空
        UseEntityCallback.EVENT.register((player, world, hand, entity, _) -> {
            if (player.getItemInHand(hand).is(Items.BUCKET) && entity instanceof Pregnant pregnant) {
                // 需要至少有相当于一桶的量（比如 250f）
                if (pregnant.getMilk() >= 250.0f) {
                    if (!world.isClientSide()) {
                        pregnant.extractMilk(250.0f); // 排空奶水，给予如释重负的反馈

                        // 扣除空桶，给予奶桶
                        player.getItemInHand(hand).shrink(1);
                        JRUtil.spawnItemAtLocation(player, new ItemStack(Items.MILK_BUCKET));

                        // 播放挤奶音效 (复用原版挤牛奶声音)
                        world.playSound(
                            null,
                            entity.blockPosition(),
                            SoundEvents.COW_MILK,
                            SoundSource.PLAYERS,
                            1.0f,
                            1.0f
                        );
                    }
                    return InteractionResult.SUCCESS;
                }
            }
            return InteractionResult.PASS;
        });

        // 2. 玩家对自己潜行右键挤奶 (Shift + 空桶右键空气)
        UseItemCallback.EVENT.register((player, world, hand) -> {
            if (player.isShiftKeyDown() && player.getItemInHand(hand).is(Items.BUCKET)) {
                // 26.x：milk/extractMilk 来自 mixin 附加的 Pregnant 接口，需显式转型
                if (player instanceof Pregnant pregnant && pregnant.getMilk() >= 250.0f) {
                    if (!world.isClientSide()) {
                        pregnant.extractMilk(250.0f);

                        player.getItemInHand(hand).shrink(1);
                        JRUtil.spawnItemAtLocation(player, new ItemStack(Items.MILK_BUCKET));

                        world.playSound(
                            null,
                            player.blockPosition(),
                            SoundEvents.COW_MILK,
                            SoundSource.PLAYERS,
                            1.0f,
                            1.0f
                        );
                    }
                    return InteractionResult.SUCCESS;
                }
            }
            return InteractionResult.PASS;
        });
    }
}
