package org.cneko.justarod.maggot;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.cneko.justarod.entity.JREntities;
import org.cneko.justarod.sound.JRSounds;

import java.util.List;

/**
 * 蛆娘生态与死亡联动控制器：
 * <ul>
 *   <li>腐肉掉落物久置在堆肥桶/泥巴/灰化土上会自然“生蛆”涌出野生灰白蛆娘；</li>
 *   <li>有机生物倒下时有概率从残骸处裂殖钻出两只迷你幼体野生蛆娘，齐刷刷歪头凝视玩家；</li>
 *   <li>已驯服蛆娘的主人阵亡时，附近蛆娘会默默爬到死亡点安静守尸，等主人复活回来时把掉落物推回脚边。</li>
 * </ul>
 */
public final class MaggotEcologyController {

    private static final DustParticleOptions MUD_DUST = new DustParticleOptions(0x9A8468, 0.85f);
    private static final DustParticleOptions FLESH_RED_DUST = new DustParticleOptions(0x8C1E22, 0.9f);
    private static int tickCounter = 0;

    private MaggotEcologyController() {
    }

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(MaggotEcologyController::onServerTick);
        ServerLivingEntityEvents.AFTER_DEATH.register(MaggotEcologyController::onEntityDeath);
    }

    private static void onEntityDeath(LivingEntity entity, net.minecraft.world.damagesource.DamageSource source) {
        if (!(entity.level() instanceof ServerLevel level)) return;

        // 1. 玩家阵亡：附近已驯服蛆娘进入「安静守尸」状态
        if (entity instanceof ServerPlayer deadPlayer) {
            List<MaggotEntity> owned = level.getEntitiesOfClass(MaggotEntity.class,
                    deadPlayer.getBoundingBox().inflate(40.0),
                    m -> m.isAlive() && m.isTame() && m.isOwnedBy(deadPlayer) && !m.isOrderedToSit());
            for (MaggotEntity m : owned) {
                m.beginOwnerDeathVigil(deadPlayer.blockPosition());
            }
            return;
        }

        // 2. 尸体裂殖涌出：动物/村民/僵尸死在潮湿有机地表或野生蛆娘附近时，有概率从残骸里钻出 2 只迷你幼体
        if (entity instanceof MaggotEntity) return;
        boolean organicCorpse = (entity instanceof Animal) || (entity instanceof Villager) || (entity instanceof Zombie);
        if (!organicCorpse) return;

        int nearbyMaggots = level.getEntitiesOfClass(MaggotEntity.class, entity.getBoundingBox().inflate(20.0)).size();
        if (nearbyMaggots >= 8) return;

        boolean hasWildNearby = !level.getEntitiesOfClass(MaggotEntity.class, entity.getBoundingBox().inflate(10.0),
                m -> m.isAlive() && m.isWild()).isEmpty();
        BlockState below = level.getBlockState(entity.blockPosition().below());
        boolean dampGround = below.is(Blocks.MUD) || below.is(Blocks.PODZOL) || below.is(Blocks.COARSE_DIRT)
                || below.is(Blocks.MYCELIUM) || level.isRainingAt(entity.blockPosition());
        if (!hasWildNearby && !dampGround) return;

        float chance = hasWildNearby ? 0.28f : 0.16f;
        if (level.getRandom().nextFloat() >= chance) return;

        spawnCorpseBrood(level, entity.position());
    }

    /** 从尸体残骸中钻出一对迷你野生幼体并齐刷刷歪头凝视附近玩家 */
    public static int spawnCorpseBrood(ServerLevel level, Vec3 pos) {
        int spawned = 0;
        for (int i = 0; i < 2; i++) {
            MaggotEntity baby = JREntities.MAGGOT.create(level, EntitySpawnReason.NATURAL);
            if (baby == null) continue;
            baby.configureAsWild();
            baby.setVisualScale(0.62f);
            baby.setStomachContent(MaggotEntity.STOMACH_FLESH_RED, 280);
            double ang = (Math.PI * i) + level.getRandom().nextDouble() * 0.7;
            baby.setPos(pos.x + Math.cos(ang) * 0.35, pos.y + 0.12, pos.z + Math.sin(ang) * 0.35);
            baby.playTransientMood(MaggotEntity.MOOD_CREEPY_STARE, 110);
            baby.playTransientPose(MaggotPoseState.GET_UP, 26);
            level.addFreshEntity(baby);
            spawned++;
        }
        if (spawned > 0) {
            level.playSound(null, pos.x, pos.y, pos.z, JRSounds.MAGGOT_SWARM_WRIGGLE, SoundSource.NEUTRAL, 0.8f, 1.15f);
            level.sendParticles(FLESH_RED_DUST, pos.x, pos.y + 0.3, pos.z, 12, 0.35, 0.2, 0.35, 0.03);
            level.sendParticles(MUD_DUST, pos.x, pos.y + 0.3, pos.z, 10, 0.35, 0.2, 0.35, 0.03);
        }
        return spawned;
    }

    private static void onServerTick(MinecraftServer server) {
        if (++tickCounter < 100) return; // 每 5 秒抽查一次，零性能压力
        tickCounter = 0;

        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!(player.level() instanceof ServerLevel level)) continue;
            List<ItemEntity> rotten = level.getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(18.0),
                    it -> it.isAlive() && it.getAge() >= 240 && it.getItem().is(Items.ROTTEN_FLESH) && it.getItem().getCount() >= 2);
            if (rotten.isEmpty()) continue;

            // 防止附近蛆娘过度堆积
            int nearbyMaggots = level.getEntitiesOfClass(MaggotEntity.class, player.getBoundingBox().inflate(24.0)).size();
            if (nearbyMaggots >= 6) continue;

            for (ItemEntity item : rotten) {
                BlockState below = level.getBlockState(item.blockPosition().below());
                BlockState at = level.getBlockState(item.blockPosition());
                boolean organicSpot = at.is(Blocks.COMPOSTER) || below.is(Blocks.COMPOSTER)
                        || below.is(Blocks.MUD) || below.is(Blocks.PODZOL) || below.is(Blocks.COARSE_DIRT);
                if (!organicSpot) continue;

                // 堆肥桶/泥巴上的腐肉 25% 概率立刻生出野生蛆娘！
                if (level.getRandom().nextFloat() < 0.25f) {
                    spawnWildFromRotten(level, item, player);
                    break;
                }
            }
        }
    }

    public static MaggotEntity spawnWildFromRotten(ServerLevel level, ItemEntity rottenItem, ServerPlayer nearbyPlayer) {
        rottenItem.getItem().shrink(2);
        if (rottenItem.getItem().isEmpty()) {
            rottenItem.discard();
        }
        boolean nestBurst = level.getRandom().nextFloat() < 0.30f;
        int spawnCount = nestBurst ? 3 : 1;
        MaggotEntity first = null;
        for (int i = 0; i < spawnCount; i++) {
            MaggotEntity wild = JREntities.MAGGOT.create(level, EntitySpawnReason.NATURAL);
            if (wild == null) continue;
            wild.configureAsWild();
            wild.setStomachContent(MaggotEntity.STOMACH_ROT_GREEN, 260);
            if (nestBurst) {
                wild.setVisualScale(0.84f);
            }
            wild.setPos(rottenItem.getX() + (i - 1) * 0.25, rottenItem.getY() + 0.1, rottenItem.getZ());
            if (nestBurst) {
                double ang = (Math.PI * 2.0 * i) / spawnCount;
                wild.startBowlingRoll(new Vec3(Math.cos(ang) * 0.32, 0, Math.sin(ang) * 0.32), 18);
                wild.playTransientMood(MaggotEntity.MOOD_CREEPY_STARE, 90);
            } else {
                wild.playTransientPose(MaggotPoseState.GET_UP, 32);
            }
            level.addFreshEntity(wild);
            if (first == null) first = wild;
        }
        if (first != null) {
            level.playSound(null, first.blockPosition(), JRSounds.MAGGOT_SWARM_WRIGGLE, SoundSource.NEUTRAL, 0.85f, 1.1f);
            level.sendParticles(MUD_DUST, first.getX(), first.getY() + 0.5, first.getZ(),
                    nestBurst ? 26 : 14, 0.45, 0.25, 0.45, 0.03);
        }
        return first;
    }
}
