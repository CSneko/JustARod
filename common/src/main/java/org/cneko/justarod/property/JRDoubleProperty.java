package org.cneko.justarod.property;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import org.cneko.justarod.entity.Pregnant;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.function.Function;

// --- 双精度浮点数 (如体力 power) ---
public class JRDoubleProperty extends JRProperty<Double> {
    private final double minVal;
    private final double maxVal;
    private final double quickStep;

    public JRDoubleProperty(
            String name,
            String displayName,
            Function<Pregnant, Double> getter,
            BiConsumer<Pregnant, Double> setter,
            double minVal,
            double maxVal,
            double quickStep,
            JRPropertyCategory category,
            boolean editable,
            String unitHint,
            String description,
            boolean requiresPower
    ) {
        super(name, displayName, getter, setter, category, editable, unitHint, description, false, requiresPower);
        this.minVal = minVal;
        this.maxVal = maxVal;
        this.quickStep = quickStep;
    }

    public double getMinVal() {
        return minVal;
    }

    public double getMaxVal() {
        return maxVal;
    }

    public double getQuickStep() {
        return quickStep;
    }

    @Override
    public FriendlyByteBuf writeToBuf(RegistryFriendlyByteBuf buf, Double value) {
        return buf.writeDouble(value);
    }

    @Override
    public Double readFromBuf(RegistryFriendlyByteBuf buf) {
        return buf.readDouble();
    }

    @Override
    public DoubleArgumentType getArgumentType() {
        return DoubleArgumentType.doubleArg(minVal, maxVal);
    }

    @Override
    public Double getArgumentFromContext(CommandContext<CommandSourceStack> ctx) {
        return DoubleArgumentType.getDouble(ctx, "value");
    }

    @Override
    public Double clampValue(Double value) {
        if (Double.isNaN(value) || Double.isInfinite(value)) {
            return minVal;
        }
        return Math.clamp(value, minVal, maxVal);
    }

    @Override
    public String formatValue(Double value) {
        String formatted = String.format(Locale.ROOT, "%.1f", value);
        return getUnitHint().isEmpty() ? formatted : formatted + " " + getUnitHint();
    }

    @Override
    public String toEditText(Double value) {
        return formatCleanNumber(value);
    }

    @Override
    public @Nullable Double parseEditText(String text) {
        try {
            return clampValue(Double.parseDouble(text.trim()));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    @Override
    public String getQuickStepLabel() {
        return "+" + formatCleanNumber(quickStep);
    }

    @Override
    public Double applyQuickStep(Double current) {
        return clampValue(current + quickStep);
    }

    @Override
    public Double getZeroValue() {
        return minVal;
    }
}
