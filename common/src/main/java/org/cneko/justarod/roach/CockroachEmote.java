package org.cneko.justarod.roach;

import java.util.Locale;

/**
 * 蟑螂娘（曲奇 / 绯缎）临时表情与互动动作槽枚举。
 *
 * <p>对应 v9 GeckoLib 动画文件中的 23 段动作里可由事件/日常触发的短时动作；
 * 播放完 {@link #defaultTicks} 后自动回到基础姿态（{@code sit} / {@code walk} / {@code idle}）。
 */
public enum CockroachEmote {
    NONE(0, "", 0),
    WAVE(1, "wave", 56),
    BOW(2, "bow", 48),
    HOP(3, "hop", 52),
    WING_FLUTTER(4, "wing_flutter", 31),
    HIGH_FIVE(5, "high_five", 64),
    DANCE(6, "dance", 96),
    SCOUT(7, "scout", 80),
    STARTLE(8, "startle", 48),
    DOZE(9, "doze", 112),
    PET_NUZZLE(10, "pet_nuzzle", 72),
    GIVE_CARE(11, "give_care", 64),
    EAT(12, "eat", 64),
    FLIGHT_SHOW(13, "flight", 160),
    CARRY_FLY(14, "carry_fly", 40),
    LAP_PILLOW(15, "lap_pillow", 80);

    private final int id;
    private final String animKey;
    private final int defaultTicks;

    CockroachEmote(int id, String animKey, int defaultTicks) {
        this.id = id;
        this.animKey = animKey;
        this.defaultTicks = defaultTicks;
    }

    public int id() {
        return id;
    }

    public String animKey() {
        return animKey;
    }

    public int defaultTicks() {
        return defaultTicks;
    }

    public static CockroachEmote byId(int id) {
        for (CockroachEmote emote : values()) {
            if (emote.id == id) {
                return emote;
            }
        }
        return NONE;
    }

    public static CockroachEmote byKey(String key) {
        if (key == null || key.isBlank()) {
            return NONE;
        }
        String norm = key.trim().toLowerCase(Locale.ROOT);
        for (CockroachEmote emote : values()) {
            if (emote == NONE) continue;
            if (emote.animKey.equals(norm) || emote.name().toLowerCase(Locale.ROOT).equals(norm)) {
                return emote;
            }
        }
        return NONE;
    }
}
