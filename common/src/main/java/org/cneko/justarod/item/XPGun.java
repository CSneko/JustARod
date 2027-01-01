package org.cneko.justarod.item;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.cneko.justarod.JRIds;

/*
动漫量
 */

/*
嗯~啊~出来了...
 */
public class XPGun extends Item {

    public XPGun() {
        super(JRIds.itemProps("xp_gun").stacksTo(1));
    }

    @Override
    public InteractionResult use(Level world, Player user, InteractionHand hand) {
        if (user == null) return super.use(world, user, hand);

        if (user.totalExperience >= 5) {
            user.giveExperiencePoints(-5);

            if (world != null && !world.isClientSide()) {
                RandomSource random = user.level().getRandom();

                // 发射5个经验球形成散射
                for (int i = 0; i < 5; i++) {
                    // 计算随机角度偏移（水平±15度，垂直±5度）
                    float yawOffset = (random.nextFloat() - 0.5f) * 30f;
                    float pitchOffset = (random.nextFloat() - 0.5f) * 10f;

                    // 计算新方向
                    float newYaw = user.getYRot() + yawOffset;
                    float newPitch = user.getXRot() + pitchOffset;

                    // 将角度转换为方向向量
                    Vec3 direction = Vec3.directionFromRotation(newPitch, newYaw);

                    // 计算生成位置（玩家眼前方0.5米）
                    Vec3 eyePos = user.getEyePosition();
                    Vec3 spawnPos = eyePos.add(direction.scale(0.5));

                    // 创建经验球实体（1点经验）
                    ExperienceOrb xpOrb = new ExperienceOrb(world, spawnPos.x, spawnPos.y, spawnPos.z, 1);

                    // 设置速度（方向向量 * 速度系数）
                    xpOrb.setDeltaMovement(direction.scale(1.2));

                    // 添加击退效果
                    xpOrb.setDeltaMovement(xpOrb.getDeltaMovement().add(user.getDeltaMovement()));

                    world.addFreshEntity(xpOrb);
                }
            }

            // 播放音效（客户端）
            if (world != null && world.isClientSide()) {
                world.playSound(user, user.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 1.0f, 1.0f);
            }

            return InteractionResult.SUCCESS;
        }

        return InteractionResult.PASS;
    }
}
