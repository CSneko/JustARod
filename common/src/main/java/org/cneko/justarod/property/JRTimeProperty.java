package org.cneko.justarod.property;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import org.cneko.justarod.entity.Pregnant;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.function.Function;

// --- 时间/整数类型属性 (支持按秒/分钟/天直观输入与显示，也支持后缀 30s / 5m / 2d / 1200t) ---
public class JRTimeProperty extends JRProperty<Integer> {
    private final boolean isDisease;
    private final JRTimeUnit displayUnit;
    private final int minTicks;
    private final int maxTicks;

    public JRTimeProperty(
            String name,
            String displayName,
            Function<Pregnant, Integer> getter,
            BiConsumer<Pregnant, Integer> setter,
            boolean isDisease,
            JRTimeUnit displayUnit,
            int minTicks,
            int maxTicks,
            JRPropertyCategory category,
            boolean editable,
            String description,
            boolean requiresBdsm
    ) {
        super(name, displayName, getter, setter, category, editable, displayUnit.getShortLabel(), description, requiresBdsm, false);
        this.isDisease = isDisease;
        this.displayUnit = displayUnit;
        this.minTicks = minTicks;
        this.maxTicks = maxTicks;
    }

    public boolean isDisease() {
        return isDisease;
    }

    public JRTimeUnit getDisplayUnit() {
        return displayUnit;
    }

    public int getMinTicks() {
        return minTicks;
    }

    public int getMaxTicks() {
        return maxTicks;
    }

    @Override
    public FriendlyByteBuf writeToBuf(RegistryFriendlyByteBuf buf, Integer value) {
        return buf.writeVarInt(value);
    }

    @Override
    public Integer readFromBuf(RegistryFriendlyByteBuf buf) {
        return buf.readVarInt();
    }

    @Override
    public IntegerArgumentType getArgumentType() {
        return IntegerArgumentType.integer(minTicks, maxTicks);
    }

    @Override
    public Integer getArgumentFromContext(CommandContext<CommandSourceStack> ctx) {
        return IntegerArgumentType.getInteger(ctx, "value");
    }

    @Override
    public Integer clampValue(Integer value) {
        return Math.clamp(value, minTicks, maxTicks);
    }

    @Override
    public String formatValue(Integer value) {
        if (value <= 0) {
            return isDisease ? "健康" : "0";
        }
        return switch (displayUnit) {
            case SECONDS -> {
                double sec = value / 20.0;
                yield sec < 0.1 ? "< 0.1 秒" : formatCleanNumber(sec) + " 秒";
            }
            case MINUTES -> {
                double minutes = value / 1200.0;
                yield minutes < 0.1 ? "< 0.1 分钟" : formatCleanNumber(minutes) + " 分钟";
            }
            case DAYS -> {
                double days = value / 24000.0;
                if (days < 0.05) {
                    double minutes = value / 1200.0;
                    yield minutes < 0.1 ? value + " tick" : formatCleanNumber(minutes) + " 分钟";
                } else {
                    yield formatCleanNumber(days) + " 天";
                }
            }
            case TICKS -> value + " tick";
        };
    }

    @Override
    public int getValueColor(Integer value) {
        if (value <= 0) return 0xFF55FF55; // 绿色
        return isDisease ? 0xFFFF5555 : 0xFFFFFF55; // 疾病红，普通黄
    }

    @Override
    public boolean isAbnormal(Integer value) {
        return value > 0 && (isDisease || getRequiresBdsm());
    }

    @Override
    public String toEditText(Integer value) {
        if (value <= 0) return "0";
        return formatCleanNumber(value / displayUnit.getTicksPerUnit());
    }

    @Override
    public @Nullable Integer parseEditText(String text) {
        String raw = text.trim().toLowerCase(Locale.ROOT);
        if (raw.isEmpty()) return null;

        String numPart;
        double multiplier;
        if (raw.endsWith("tick")) {
            numPart = raw.substring(0, raw.length() - 4);
            multiplier = 1.0;
        } else if (raw.endsWith("ticks")) {
            numPart = raw.substring(0, raw.length() - 5);
            multiplier = 1.0;
        } else if (raw.endsWith("t")) {
            numPart = raw.substring(0, raw.length() - 1);
            multiplier = 1.0;
        } else if (raw.endsWith("sec")) {
            numPart = raw.substring(0, raw.length() - 3);
            multiplier = 20.0;
        } else if (raw.endsWith("s") || raw.endsWith("秒")) {
            numPart = raw.substring(0, raw.length() - 1);
            multiplier = 20.0;
        } else if (raw.endsWith("min")) {
            numPart = raw.substring(0, raw.length() - 3);
            multiplier = 1200.0;
        } else if (raw.endsWith("m") || raw.endsWith("分")) {
            numPart = raw.substring(0, raw.length() - 1);
            multiplier = 1200.0;
        } else if (raw.endsWith("day")) {
            numPart = raw.substring(0, raw.length() - 3);
            multiplier = 24000.0;
        } else if (raw.endsWith("d") || raw.endsWith("天")) {
            numPart = raw.substring(0, raw.length() - 1);
            multiplier = 24000.0;
        } else {
            numPart = raw;
            multiplier = displayUnit.getTicksPerUnit();
        }

        double parsed;
        try {
            parsed = Double.parseDouble(numPart.trim());
        } catch (NumberFormatException e) {
            return null;
        }
        if (Double.isNaN(parsed) || Double.isInfinite(parsed)) return null;
        int ticks = (int) Math.round(parsed * multiplier);
        return clampValue(ticks);
    }

    @Override
    public String getQuickStepLabel() {
        return displayUnit.getQuickStepLabel();
    }

    @Override
    public Integer applyQuickStep(Integer current) {
        int stepTicks = (int) Math.round(displayUnit.getQuickStepAmount() * displayUnit.getTicksPerUnit());
        return clampValue(current + stepTicks);
    }

    @Override
    public Integer getZeroValue() {
        return minTicks;
    }

    @Override
    public String getExtraTooltip(Integer value) {
        return "当前精确值: " + value + " tick · 默认输入单位: " + displayUnit.getShortLabel() + " (支持后缀 s/m/d/t)";
    }
}
