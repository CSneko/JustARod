package org.cneko.justarod.maggot;

/**
 * 蛆娘姿态状态机（同时适配人工粉白蛆娘 {@code maggot} 与野生灰白蛆娘 {@code maggot_wild} 全部 16 段动画）。
 */
public enum MaggotPoseState {
    NORMAL(0, "normal", false, false),
    REST(1, "rest", true, false),
    IDLE(2, "idle", false, false),
    HAPPY(3, "happy", false, true),
    CRAWL(4, "crawl", false, false),
    RUN(5, "run", false, false),
    ROLL(6, "roll", true, true),
    FALL(7, "fall", true, true),
    GET_UP(8, "get_up", true, false),
    JUMP(9, "jump", false, false),
    SIT(10, "sit", true, false),
    CLING_HEAD(11, "cling_head", true, false),
    CLING_BACK(12, "cling_back", true, false),
    CLING_LAP(13, "cling_lap", true, false),
    CLING_THIGH(14, "cling_thigh", true, false);

    private final int id;
    private final String key;
    private final boolean locksLocomotion;
    private final boolean blocksBlink;

    MaggotPoseState(int id, String key, boolean locksLocomotion, boolean blocksBlink) {
        this.id = id;
        this.key = key;
        this.locksLocomotion = locksLocomotion;
        this.blocksBlink = blocksBlink;
    }

    public int id() {
        return id;
    }

    public String key() {
        return key;
    }

    public boolean locksLocomotion() {
        return locksLocomotion;
    }

    public boolean blocksBlink() {
        return blocksBlink;
    }

    public boolean isClingingPose() {
        return this == CLING_HEAD || this == CLING_BACK || this == CLING_LAP || this == CLING_THIGH;
    }

    public boolean isLowHitbox() {
        return this == CRAWL || this == ROLL || this == FALL || isClingingPose();
    }

    public static MaggotPoseState byId(int id) {
        for (MaggotPoseState s : values()) {
            if (s.id == id) return s;
        }
        return NORMAL;
    }

    public static MaggotPoseState byKey(String name) {
        if (name == null) return NORMAL;
        for (MaggotPoseState s : values()) {
            if (s.key.equalsIgnoreCase(name)) return s;
        }
        return NORMAL;
    }
}
