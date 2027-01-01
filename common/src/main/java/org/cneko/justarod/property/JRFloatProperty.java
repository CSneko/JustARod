package org.cneko.justarod.property;

import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import org.cneko.justarod.entity.Pregnant;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.function.Function;

// --- 浮点数类型 (如激素水平、奶量、内膜厚度) ---
public class JRFloatProperty extends JRProperty<Float> {
    private final float minVal;
    private final float maxVal;
    private final float quickStep;

    public JRFloatProperty(
            String name,
            String displayName,
            Function<Pregnant, Float> getter,
            BiConsumer<Pregnant, Float> setter,
            float minVal,
            float maxVal,
            float quickStep,
            JRPropertyCategory category,
            boolean editable,
            String unitHint,
            String description
    ) {
        super(name, displayName, getter, setter, category, editable, unitHint, description, false, false);
        this.minVal = minVal;
        this.maxVal = maxVal;
        this.quickStep = quickStep;
    }

    public float getMinVal() {
        return minVal;
    }

    public float getMaxVal() {
        return maxVal;
    }

    public float getQuickStep() {
        return quickStep;
    }

    @Override
    public FriendlyByteBuf writeToBuf(RegistryFriendlyByteBuf buf, Float value) {
        return buf.writeFloat(value);
    }

    @Override
    public Float readFromBuf(RegistryFriendlyByteBuf buf) {
        return buf.readFloat();
    }

    @Override
    public FloatArgumentType getArgumentType() {
        return FloatArgumentType.floatArg(minVal, maxVal);
    }

    @Override
    public Float getArgumentFromContext(CommandContext<CommandSourceStack> ctx) {
        return FloatArgumentType.getFloat(ctx, "value");
    }

    @Override
    public Float clampValue(Float value) {
        if (Float.isNaN(value) || Float.isInfinite(value)) {
            return minVal;
        }
        return Math.clamp(value, minVal, maxVal);
    }

    @Override
    public String formatValue(Float value) {
        String formatted = String.format(Locale.ROOT, "%.1f", value);
        return getUnitHint().isEmpty() ? formatted : formatted + " " + getUnitHint();
    }

    @Override
    public String toEditText(Float value) {
        return formatCleanNumber(value);
    }

    @Override
    public @Nullable Float parseEditText(String text) {
        try {
            return clampValue(Float.parseFloat(text.trim()));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    @Override
    public String getQuickStepLabel() {
        return "+" + formatCleanNumber(quickStep);
    }

    @Override
    public Float applyQuickStep(Float current) {
        return clampValue(current + quickStep);
    }

    @Override
    public Float getZeroValue() {
        return minVal;
    }
}
