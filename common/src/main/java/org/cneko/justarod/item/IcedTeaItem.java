package org.cneko.justarod.item;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.cneko.justarod.JRUtil;
import org.cneko.justarod.entity.IcedTeaProjectileEntity;

/*
劳大，我想你了[哭泣][哭泣]
 */
public class IcedTeaItem extends Item {

    public static final SoundEvent MAN_SOUND = SoundEvent.createVariableRangeEvent(JRUtil.rodId("man"));

    public IcedTeaItem(Properties properties) {
        super(properties);
    }

    /**
     * 当玩家使用（右键点击）这个物品时调用。
     */
    @Override
    public InteractionResult use(Level world, Player user, InteractionHand hand) {
        ItemStack itemStack = user.getItemInHand(hand);

        // 播放投掷声音
        world.playSound(
                null,
                user.getX(),
                user.getY(),
                user.getZ(),
                MAN_SOUND,
                SoundSource.NEUTRAL,
                1f,
                1f
        );

        // 为物品设置冷却时间，防止玩家连续投掷
        user.getCooldowns().addCooldown(itemStack, 20); // 20 ticks = 1 秒冷却

        // 只在服务器端生成实体
        if (!world.isClientSide()) {
            IcedTeaProjectileEntity icedTeaProjectile = new IcedTeaProjectileEntity(world, user);
            icedTeaProjectile.setItem(itemStack);
            // 设置投掷物的速度和方向
            Vec3 look = user.getViewVector(1.0f);
            icedTeaProjectile.shoot(look.x, look.y, look.z, 1.5f, 1.0f);
            world.addFreshEntity(icedTeaProjectile);
        }

        // 增加玩家的“使用物品”统计
        user.awardStat(Stats.ITEM_USED.get(this));

        // 如果不是创造模式，消耗一个物品
        if (!user.isCreative()) {
            itemStack.shrink(1);
        }

        return InteractionResult.SUCCESS;
    }
}
