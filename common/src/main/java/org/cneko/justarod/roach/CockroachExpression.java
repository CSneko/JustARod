package org.cneko.justarod.roach;

import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * 蟑螂娘（曲奇 / 绯缎）面部表情贴图状态枚举。
 *
 * <p>由上游 {@code tools/build_model.py} 生成同 UV 的面部替换贴图，可在不改动 {@code .geo.json} 模型的前提下实时切脸。
 */
public enum CockroachExpression {
    NORMAL(0, "normal", ""),
    PANIC(1, "panic", "_panic"),
    TEARY(2, "teary", "_teary"),
    BLUSH(3, "blush", "_blush"),
    YANDERE(4, "yandere", "_yandere"),
    DIZZY(5, "dizzy", "_dizzy");

    private final int id;
    private final String key;
    private final String textureSuffix;

    CockroachExpression(int id, String key, String textureSuffix) {
        this.id = id;
        this.key = key;
        this.textureSuffix = textureSuffix;
    }

    public int id() {
        return id;
    }

    public String key() {
        return key;
    }

    public String textureSuffix() {
        return textureSuffix;
    }

    public static CockroachExpression byId(int id) {
        for (CockroachExpression expr : values()) {
            if (expr.id == id) {
                return expr;
            }
        }
        return NORMAL;
    }

    @Nullable
    public static CockroachExpression byKey(String key) {
        if (key == null || key.isBlank()) {
            return null;
        }
        String norm = key.trim().toLowerCase(Locale.ROOT);
        for (CockroachExpression expr : values()) {
            if (expr.key.equals(norm) || expr.name().toLowerCase(Locale.ROOT).equals(norm)) {
                return expr;
            }
        }
        return null;
    }
}
