package org.cneko.justarod.property;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import org.cneko.justarod.entity.Pregnant;
import org.jetbrains.annotations.Nullable;

import java.util.function.BiConsumer;
import java.util.function.Function;

// --- 普通整数类型 (如胎儿数量) ---
public class JRIntProperty extends JRProperty<Integer> {
    private final int minVal;
    private final int maxVal;
    private final int quickStep;

    public JRIntProperty(
            String name,
            String displayName,
            Function<Pregnant, Integer> getter,
            BiConsumer<Pregnant, Integer> setter,
            int minVal,
            int maxVal,
            int quickStep,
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

    public int getMinVal() {
        return minVal;
    }

    public int getMaxVal() {
        return maxVal;
    }

    public int getQuickStep() {
        return quickStep;
    }

    @Override
    public @Nullable FriendlyByteBuf writeToBuf(RegistryFriendlyByteBuf buf, Integer value) {
        return buf.writeVarInt(value);
    }

    @Override
    public Integer readFromBuf(RegistryFriendlyByteBuf buf) {
        return buf.readVarInt();
    }

    @Override
    public IntegerArgumentType getArgumentType() {
        return IntegerArgumentType.integer(minVal, maxVal);
    }

    @Override
    public Integer getArgumentFromContext(CommandContext<CommandSourceStack> ctx) {
        return IntegerArgumentType.getInteger(ctx, "value");
    }

    @Override
    public Integer clampValue(Integer value) {
        return Math.clamp(value, minVal, maxVal);
    }

    @Override
    public String formatValue(Integer value) {
        return getUnitHint().isEmpty() ? value.toString() : value + " " + getUnitHint();
    }

    @Override
    public String toEditText(Integer value) {
        return value.toString();
    }

    @Override
    public @Nullable Integer parseEditText(String text) {
        try {
            return clampValue(Integer.parseInt(text.trim()));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    @Override
    public String getQuickStepLabel() {
        return "+" + quickStep;
    }

    @Override
    public Integer applyQuickStep(Integer current) {
        return clampValue(current + quickStep);
    }

    @Override
    public Integer getZeroValue() {
        return minVal;
    }
}
