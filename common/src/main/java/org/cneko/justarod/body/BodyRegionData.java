package org.cneko.justarod.body;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** One server-wide, persistent authority for region and visitor ownership. */
public final class BodyRegionData extends SavedData {
    public static final int REGION_X = 512;
    public static final int REGION_Z = 256;
    public static final int CELL = 1024;
    public static final String HOST_PLAYER = "player";
    public static final String HOST_ASCARIS = "ascaris";
    // Morton coordinates use 15 bits per axis, staying well inside Minecraft's coordinate limit.
    public static final long CAPACITY = 1L << 30;
    public static final SavedDataType<BodyRegionData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath("justarod", "body_regions"), BodyRegionData::new,
            CompoundTag.CODEC.xmap(BodyRegionData::fromTag, BodyRegionData::toTag),
            DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

    private long nextSlot;
    private final Map<UUID, Long> owners = new HashMap<>();
    private final Map<UUID, Visit> visitors = new HashMap<>();
    private final Set<Long> initialized = new HashSet<>();
    private final Set<Long> playerAnatomies = new HashSet<>();
    private final Set<Long> playerIntestines = new HashSet<>();
    private final Set<Long> verticalPlayerAnatomies = new HashSet<>();
    private final Set<Long> expandedPlayerAnatomies = new HashSet<>();
    private final Set<Long> playerReproductive = new HashSet<>();
    private final Set<Long> playerLungs = new HashSet<>();
    private final Set<Long> playerBladder = new HashSet<>();
    private final Map<Long, AscarisPhysiologyState> physiologies = new HashMap<>();
    final PlayerBodyDigestion playerDigestion = new PlayerBodyDigestion();

    public static BodyRegionData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public long regionFor(UUID owner) {
        Long current = owners.get(owner);
        if (current != null) return current;
        return allocate(owner);
    }

    public long reset(UUID owner) {
        Long former = owners.get(owner);
        long fresh = allocate(owner);
        if (former != null) {
            initialized.remove(former);
            playerAnatomies.remove(former);
            playerIntestines.remove(former);
            verticalPlayerAnatomies.remove(former);
            expandedPlayerAnatomies.remove(former);
            playerReproductive.remove(former);
            playerLungs.remove(former);
            playerBladder.remove(former);
            PlayerBodyUterusTick.clearSlot(former);
            PlayerBodyLungsTick.clearSlot(former);
            PlayerBodyBladderTick.clearSlot(former);
            physiologies.remove(former);
            playerDigestion.clear(former);
        }
        return fresh;
    }

    public AscarisPhysiologyState physiologyFor(long slot) {
        return physiologies.computeIfAbsent(slot, k -> {
            setDirty();
            return new AscarisPhysiologyState();
        });
    }

    public boolean hasPhysiology(long slot) {
        return physiologies.containsKey(slot);
    }

    public void markPhysiologyDirty() {
        setDirty();
    }

    private long allocate(UUID owner) {
        if (nextSlot >= CAPACITY) throw new IllegalStateException("Body region capacity exhausted");
        long slot = nextSlot++;
        owners.put(owner, slot);
        setDirty();
        return slot;
    }

    public Long currentRegion(UUID owner) {
        return owners.get(owner);
    }

    public Visit visit(UUID visitor) {
        return visitors.get(visitor);
    }

    public Map<UUID, Visit> visits() {
        return Map.copyOf(visitors);
    }

    public void putVisit(UUID visitor, Visit visit) {
        visitors.put(visitor, visit);
        setDirty();
    }

    public void removeVisit(UUID visitor) {
        if (visitors.remove(visitor) != null) setDirty();
    }

    public boolean isInitialized(long slot) {
        return initialized.contains(slot);
    }

    public void markInitialized(long slot) {
        if (initialized.add(slot)) setDirty();
    }

    boolean hasPlayerAnatomy(long slot) {
        return playerAnatomies.contains(slot);
    }

    void markPlayerAnatomy(long slot) {
        if (playerAnatomies.add(slot)) setDirty();
    }

    boolean hasPlayerIntestines(long slot) {
        return playerIntestines.contains(slot);
    }

    void markPlayerIntestines(long slot) {
        if (playerIntestines.add(slot)) setDirty();
    }

    boolean hasVerticalPlayerAnatomy(long slot) {
        return verticalPlayerAnatomies.contains(slot);
    }

    void markVerticalPlayerAnatomy(long slot) {
        if (verticalPlayerAnatomies.add(slot)) setDirty();
    }

    PlayerBodyAnatomy.Layout playerLayout(long slot) {
        if (expandedPlayerAnatomies.contains(slot)) return PlayerBodyAnatomy.Layout.EXPANDED;
        return hasVerticalPlayerAnatomy(slot) ? PlayerBodyAnatomy.Layout.VERTICAL : PlayerBodyAnatomy.Layout.FLAT;
    }

    void markExpandedPlayerAnatomy(long slot) {
        markVerticalPlayerAnatomy(slot);
        if (expandedPlayerAnatomies.add(slot)) setDirty();
    }

    boolean hasPlayerReproductive(long slot) {
        return playerReproductive.contains(slot);
    }

    void markPlayerReproductive(long slot) {
        if (playerReproductive.add(slot)) setDirty();
    }

    boolean hasPlayerLungs(long slot) {
        return playerLungs.contains(slot);
    }

    void markPlayerLungs(long slot) {
        if (playerLungs.add(slot)) setDirty();
    }

    boolean hasPlayerBladder(long slot) {
        return playerBladder.contains(slot);
    }

    void markPlayerBladder(long slot) {
        if (playerBladder.add(slot)) setDirty();
    }

    public static int centerX(long slot) {
        return centered(deinterleave(slot, 0)) * CELL;
    }

    public static int centerZ(long slot) {
        return centered(deinterleave(slot, 1)) * CELL;
    }

    public static boolean contains(long slot, double x, double z) {
        int cx = centerX(slot);
        int cz = centerZ(slot);
        return x >= cx - REGION_X / 2.0 && x < cx + REGION_X / 2.0
                && z >= cz - REGION_Z / 2.0 && z < cz + REGION_Z / 2.0;
    }

    private static int deinterleave(long slot, int shift) {
        int n = 0;
        for (int bit = 0; bit < 15; bit++) n |= ((slot >>> (bit * 2 + shift)) & 1L) << bit;
        return n;
    }

    private static int centered(int n) {
        return (n & 1) == 0 ? n / 2 : -(n + 1) / 2;
    }

    static BodyRegionData fromTag(CompoundTag tag) {
        BodyRegionData data = new BodyRegionData();
        data.nextSlot = Math.max(0, tag.getLongOr("next_slot", 0));
        Set<Long> used = new HashSet<>();
        for (var entry : tag.getListOrEmpty("owners")) {
            if (!(entry instanceof CompoundTag ownerTag)) continue;
            try {
                UUID uuid = UUID.fromString(ownerTag.getStringOr("uuid", ""));
                long slot = ownerTag.getLongOr("slot", -1);
                if (slot < 0 || slot >= CAPACITY || data.owners.containsKey(uuid)) continue;
                if (!used.add(slot)) continue;
                data.owners.put(uuid, slot);
                data.nextSlot = Math.max(data.nextSlot, slot + 1);
            } catch (IllegalArgumentException ignored) { }
        }
        for (var entry : tag.getListOrEmpty("visitors")) {
            if (!(entry instanceof CompoundTag visitTag)) continue;
            try {
                UUID uuid = UUID.fromString(visitTag.getStringOr("uuid", ""));
                UUID host = UUID.fromString(visitTag.getStringOr("host", ""));
                long slot = visitTag.getLongOr("slot", -1);
                if (slot < 0 || slot >= CAPACITY) continue;
                String hostKind = visitTag.getStringOr("host_kind", HOST_PLAYER);
                if (!HOST_ASCARIS.equals(hostKind)) hostKind = HOST_PLAYER;
                UUID hostEntity = host;
                String hostEntityStr = visitTag.getStringOr("host_entity", "");
                if (!hostEntityStr.isEmpty()) {
                    try { hostEntity = UUID.fromString(hostEntityStr); } catch (IllegalArgumentException ignored) { }
                }
                boolean yandereCling = visitTag.getBooleanOr("yandere_cling", false);
                int hostObsession = visitTag.getIntOr("host_obsession", yandereCling ? 80 : 15);
                int hostHunger = visitTag.getIntOr("host_hunger", 80);
                boolean hostOwned = visitTag.getBooleanOr("host_owned", yandereCling);
                data.visitors.put(uuid, new Visit(host, slot,
                        visitTag.getStringOr("origin", "minecraft:overworld"),
                        visitTag.getDoubleOr("x", 0), visitTag.getDoubleOr("y", 64),
                        visitTag.getDoubleOr("z", 0), visitTag.getFloatOr("yaw", 0),
                        visitTag.getFloatOr("pitch", 0), hostKind, hostEntity, yandereCling,
                        hostObsession, hostHunger, hostOwned));
            } catch (IllegalArgumentException ignored) { }
        }
        tag.getLongArray("initialized").ifPresent(slots -> {
            for (long slot : slots) if (slot >= 0 && slot < CAPACITY) data.initialized.add(slot);
        });
        tag.getLongArray("player_anatomies").ifPresent(slots -> {
            for (long slot : slots) if (data.isInitialized(slot)) data.playerAnatomies.add(slot);
        });
        tag.getLongArray("player_intestines").ifPresent(slots -> {
            for (long slot : slots) if (data.hasPlayerAnatomy(slot)) data.playerIntestines.add(slot);
        });
        tag.getLongArray("vertical_player_anatomies").ifPresent(slots -> {
            for (long slot : slots) if (data.hasPlayerAnatomy(slot)) data.verticalPlayerAnatomies.add(slot);
        });
        tag.getLongArray("expanded_player_anatomies").ifPresent(slots -> {
            for (long slot : slots) if (data.hasVerticalPlayerAnatomy(slot)) data.expandedPlayerAnatomies.add(slot);
        });
        tag.getLongArray("player_reproductive").ifPresent(slots -> {
            for (long slot : slots) if (data.isInitialized(slot)) data.playerReproductive.add(slot);
        });
        tag.getLongArray("player_lungs").ifPresent(slots -> {
            for (long slot : slots) if (data.hasVerticalPlayerAnatomy(slot)) data.playerLungs.add(slot);
        });
        tag.getLongArray("player_bladder").ifPresent(slots -> {
            for (long slot : slots) if (data.isInitialized(slot)) data.playerBladder.add(slot);
        });
        for (var entry : tag.getListOrEmpty("physiologies")) {
            if (!(entry instanceof CompoundTag pt)) continue;
            long slot = pt.getLongOr("slot", -1L);
            if (slot < 0 || slot >= CAPACITY) continue;
            pt.getCompound("state").ifPresent(stTag ->
                    data.physiologies.put(slot, AscarisPhysiologyState.fromTag(stTag)));
        }
        return data;
    }

    CompoundTag toTag() {
        CompoundTag tag = new CompoundTag();
        tag.putLong("next_slot", nextSlot);
        ListTag ownerList = new ListTag();
        owners.forEach((uuid, slot) -> {
            CompoundTag entry = new CompoundTag();
            entry.putString("uuid", uuid.toString());
            entry.putLong("slot", slot);
            ownerList.add(entry);
        });
        tag.put("owners", ownerList);
        ListTag visitorList = new ListTag();
        visitors.forEach((uuid, visit) -> {
            CompoundTag entry = new CompoundTag();
            entry.putString("uuid", uuid.toString());
            entry.putString("host", visit.host().toString());
            entry.putLong("slot", visit.slot());
            entry.putString("origin", visit.origin());
            entry.putDouble("x", visit.x());
            entry.putDouble("y", visit.y());
            entry.putDouble("z", visit.z());
            entry.putFloat("yaw", visit.yaw());
            entry.putFloat("pitch", visit.pitch());
            entry.putString("host_kind", visit.hostKind());
            entry.putString("host_entity", visit.hostEntityUuid().toString());
            entry.putBoolean("yandere_cling", visit.yandereCling());
            entry.putInt("host_obsession", visit.hostObsession());
            entry.putInt("host_hunger", visit.hostHunger());
            entry.putBoolean("host_owned", visit.hostOwnedByVisitor());
            visitorList.add(entry);
        });
        tag.put("visitors", visitorList);
        tag.putLongArray("initialized", initialized.stream().mapToLong(Long::longValue).toArray());
        tag.putLongArray("player_anatomies", playerAnatomies.stream().mapToLong(Long::longValue).toArray());
        tag.putLongArray("player_intestines", playerIntestines.stream().mapToLong(Long::longValue).toArray());
        tag.putLongArray("vertical_player_anatomies", verticalPlayerAnatomies.stream().mapToLong(Long::longValue).toArray());
        tag.putLongArray("expanded_player_anatomies", expandedPlayerAnatomies.stream().mapToLong(Long::longValue).toArray());
        tag.putLongArray("player_reproductive", playerReproductive.stream().mapToLong(Long::longValue).toArray());
        tag.putLongArray("player_lungs", playerLungs.stream().mapToLong(Long::longValue).toArray());
        tag.putLongArray("player_bladder", playerBladder.stream().mapToLong(Long::longValue).toArray());
        ListTag physList = new ListTag();
        physiologies.forEach((slot, phys) -> {
            CompoundTag entry = new CompoundTag();
            entry.putLong("slot", slot);
            entry.put("state", phys.toTag());
            physList.add(entry);
        });
        tag.put("physiologies", physList);
        return tag;
    }

    public record Visit(UUID host, long slot, String origin,
                        double x, double y, double z, float yaw, float pitch,
                        String hostKind, UUID hostEntityUuid, boolean yandereCling,
                        int hostObsession, int hostHunger, boolean hostOwnedByVisitor) {
        public Visit(UUID host, long slot, String origin,
                     double x, double y, double z, float yaw, float pitch) {
            this(host, slot, origin, x, y, z, yaw, pitch, HOST_PLAYER, host, false, 0, 80, false);
        }

        public Visit(UUID host, long slot, String origin,
                     double x, double y, double z, float yaw, float pitch,
                     String hostKind, UUID hostEntityUuid) {
            this(host, slot, origin, x, y, z, yaw, pitch, hostKind, hostEntityUuid, false, 15, 80, false);
        }

        public Visit(UUID host, long slot, String origin,
                     double x, double y, double z, float yaw, float pitch,
                     String hostKind, UUID hostEntityUuid, boolean yandereCling) {
            this(host, slot, origin, x, y, z, yaw, pitch, hostKind, hostEntityUuid, yandereCling,
                    yandereCling ? 80 : 15, 80, yandereCling);
        }

        public boolean isAscaris() {
            return HOST_ASCARIS.equals(hostKind);
        }

        public Visit withHostStats(int newObsession, int newHunger) {
            int clampedObs = Math.max(0, Math.min(100, newObsession));
            int clampedHunger = Math.max(0, Math.min(100, newHunger));
            boolean cling = hostOwnedByVisitor && clampedObs >= 50;
            return new Visit(host, slot, origin, x, y, z, yaw, pitch,
                    hostKind, hostEntityUuid, cling, clampedObs, clampedHunger, hostOwnedByVisitor);
        }
    }
}
