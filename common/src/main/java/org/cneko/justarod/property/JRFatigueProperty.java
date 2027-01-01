package org.cneko.justarod.property;

import org.cneko.justarod.entity.Pregnant;

import java.util.function.BiConsumer;
import java.util.function.Function;

// --- 疲劳值属性（带熬夜阶段标注与颜色渐变） ---
public class JRFatigueProperty extends JRTimeProperty {
    public JRFatigueProperty(
            String name,
            String displayName,
            Function<Pregnant, Integer> getter,
            BiConsumer<Pregnant, Integer> setter,
            JRPropertyCategory category,
            String description
    ) {
        super(
                name,
                displayName,
                getter,
                setter,
                true,
                JRTimeUnit.MINUTES,
                0,
                20 * 60 * 60 * 24 * 30,
                category,
                true,
                description,
                false
        );
    }

    @Override
    public String formatValue(Integer value) {
        String base = super.formatValue(value);
        return switch (Pregnant.fatigueStage(value)) {
            case 1 -> base + "（轻度疲劳）";
            case 2 -> base + "（中度疲劳）";
            case 3 -> base + "（重度熬夜）";
            case 4 -> base + "（极度危险！）";
            default -> base;
        };
    }

    @Override
    public int getValueColor(Integer value) {
        return switch (Pregnant.fatigueStage(value)) {
            case 0 -> 0xFF55FF55; // 清醒：绿
            case 1 -> 0xFFFFFF55; // 轻度：黄
            case 2 -> 0xFFFFA500; // 中度：橙
            case 3 -> 0xFFFF5555; // 重度：红
            default -> 0xFFAA00AA; // 极限：刺眼的紫
        };
    }

    @Override
    public boolean isAbnormal(Integer value) {
        return Pregnant.fatigueStage(value) >= 1;
    }
}
