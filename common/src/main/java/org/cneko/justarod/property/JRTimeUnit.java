package org.cneko.justarod.property;

/**
 * 时间类属性的默认显示与编辑单位。
 * 注：MC 中 1 秒 = 20 tick，1 现实分钟 = 1200 tick，1 游戏天 = 24000 tick (20 现实分钟)。
 */
public enum JRTimeUnit {
    SECONDS(20.0, "秒", 30.0, "+30秒"),
    MINUTES(1200.0, "分", 10.0, "+10分"),
    DAYS(24000.0, "天", 1.0, "+1天"),
    TICKS(1.0, "tick", 100.0, "+100t");

    private final double ticksPerUnit;
    private final String shortLabel;
    private final double quickStepAmount;
    private final String quickStepLabel;

    JRTimeUnit(double ticksPerUnit, String shortLabel, double quickStepAmount, String quickStepLabel) {
        this.ticksPerUnit = ticksPerUnit;
        this.shortLabel = shortLabel;
        this.quickStepAmount = quickStepAmount;
        this.quickStepLabel = quickStepLabel;
    }

    public double getTicksPerUnit() {
        return ticksPerUnit;
    }

    public String getShortLabel() {
        return shortLabel;
    }

    public double getQuickStepAmount() {
        return quickStepAmount;
    }

    public String getQuickStepLabel() {
        return quickStepLabel;
    }
}
