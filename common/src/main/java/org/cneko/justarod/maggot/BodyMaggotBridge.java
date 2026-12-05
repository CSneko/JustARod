package org.cneko.justarod.maggot;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.cneko.justarod.body.BodyRegionData;
import org.cneko.justarod.entity.JREntities;
import org.cneko.justarod.item.JRItems;
import org.cneko.justarod.sound.JRSounds;

import java.util.List;

/**
 * 「体内维度 ↔ 蛆娘」猎奇联动桥：
 * 当宿主身上挂着蛆娘、或背包里带着腐肉/粉白蛆卵时，进入其体内维度的访客会在胃壁深处遇见一只舔食残渣的迷你蛆娘！
 */
public final class BodyMaggotBridge {

    private static final int FLOOR_Y = 80;
    private static final DustParticleOptions PINK_DUST = new DustParticleOptions(0xFFA8CC, 0.9f);

    private BodyMaggotBridge() {
    }

    public static void onVisitorEntered(ServerLevel bodyLevel, long slot, ServerPlayer host,
                                        ServerPlayer visitor, Vec3 residentPosition) {
        ServerLevel hostLevel = (ServerLevel) host.level();
        List<MaggotEntity> clinging = hostLevel.getEntitiesOfClass(MaggotEntity.class,
                host.getBoundingBox().inflate(4.0),
                m -> m.isAlive() && m.isClinging() && m.getClingHostId() == host.getId());
        boolean hasEgg = host.getInventory().countItem(JRItems.Companion.getMAGGOT_EGG()) > 0;
        boolean hasRotten = host.getInventory().countItem(Items.ROTTEN_FLESH) > 0;
        if (clinging.isEmpty() && !hasEgg && !hasRotten) {
            return;
        }

        AABB region = regionBox(slot);
        List<MaggotEntity> existing = bodyLevel.getEntitiesOfClass(MaggotEntity.class, region, MaggotEntity::isAlive);
        if (!existing.isEmpty()) {
            MaggotEntity m = existing.getFirst();
            m.playTransientMood(MaggotEntity.MOOD_CREEPY_STARE, 80);
            bodyLevel.playSound(null, m.blockPosition(), JRSounds.MAGGOT_HOOK_SCRAPE, SoundSource.NEUTRAL, 0.65f, 1.15f);
            bodyLevel.playSound(null, m.blockPosition(), JRSounds.MAGGOT_PURE_CHIME, SoundSource.NEUTRAL, 0.45f, 1.05f);
            visitor.sendSystemMessage(Component.literal(
                    "§7……黏膜深处细碎的刮擦声停了下来。住在 " + host.getName().getString() + " 胃里的迷你蛆娘歪着头盯住了你：「你也变成晚餐了吗？」"));
            return;
        }

        MaggotEntity mini = JREntities.MAGGOT.create(bodyLevel, EntitySpawnReason.EVENT);
        if (mini == null) return;

        boolean wildLook = (!clinging.isEmpty() && clinging.getFirst().isWild()) || (!hasEgg && hasRotten);
        if (wildLook) {
            mini.configureAsWild();
        } else {
            mini.configureAsArtificial();
        }
        mini.setVisualScale(0.68f);
        mini.setStomachContent(MaggotEntity.STOMACH_FLESH_RED, 300);
        mini.setPos(residentPosition.x + 1.6, residentPosition.y, residentPosition.z + 1.4);
        mini.playTransientMood(MaggotEntity.MOOD_FEAST, 120);
        bodyLevel.addFreshEntity(mini);
        bodyLevel.sendParticles(PINK_DUST, mini.getX(), mini.getY() + 0.5, mini.getZ(), 12, 0.3, 0.25, 0.3, 0.03);
        bodyLevel.playSound(null, mini.blockPosition(), JRSounds.MAGGOT_HOOK_SCRAPE, SoundSource.NEUTRAL, 0.75f, 1.1f);
        bodyLevel.playSound(null, mini.blockPosition(), JRSounds.MAGGOT_SWARM_WRIGGLE, SoundSource.NEUTRAL, 0.65f, 1.1f);
        visitor.sendSystemMessage(Component.literal(
                "§7……胃壁深处传来湿润细碎的刮擦声。一只半透明的迷你蛆娘正趴在皱褶里舔食残渣，察觉到你后停下嘴，乖乖歪起头露出了微笑。"));
    }

    private static AABB regionBox(long slot) {
        int cx = BodyRegionData.centerX(slot);
        int cz = BodyRegionData.centerZ(slot);
        return new AABB(cx - 72, FLOOR_Y - 8, cz - 60, cx + 48, FLOOR_Y + 26, cz + 48);
    }
}
