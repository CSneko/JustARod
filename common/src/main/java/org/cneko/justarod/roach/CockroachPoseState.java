package org.cneko.justarod.roach;

/**
 * 蟑螂娘（曲奇 / 绯缎）核心姿态状态枚举。
 */
public enum CockroachPoseState {
    NORMAL(0, "normal"),
    IN_CHEST(1, "in_chest"),
    CHEST_PEEK(2, "chest_peek"),
    CHEST_POP(3, "chest_pop"),
    FLUTTER_GLIDE(4, "flutter_glide"),
    STUNNED_FLASH(5, "stunned_flash"),
    PLAY_DEAD(6, "play_dead"),
    FLYING(7, "flying"),
    SQUASHED(8, "squashed"),
    TRAPPED(9, "trapped"),
    CUDDLE_BED(10, "cuddle_bed");

    private final int id;
    private final String key;

    CockroachPoseState(int id, String key) {
        this.id = id;
        this.key = key;
    }

    public int id() {
        return id;
    }

    public String key() {
        return key;
    }

    public static CockroachPoseState byId(int id) {
        for (CockroachPoseState state : values()) {
            if (state.id == id) {
                return state;
            }
        }
        return NORMAL;
    }
}
