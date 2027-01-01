package org.cneko.justarod.property;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import org.cneko.justarod.entity.Pregnant;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.function.Function;

// --- 布尔类型属性 ---
public class JRBoolProperty extends JRProperty<Boolean> {
    private final String trueText;
    private final String falseText;
    private final boolean isDisease; // 如果是疾病，"是"会变成红色

    public JRBoolProperty(
            String name,
            String displayName,
            Function<Pregnant, Boolean> getter,
            BiConsumer<Pregnant, Boolean> setter,
            String trueText,
            String falseText,
            boolean isDisease,
            JRPropertyCategory category,
            boolean editable,
            String description
    ) {
        super(name, displayName, getter, setter, category, editable, "", description, false, false);
        this.trueText = trueText;
        this.falseText = falseText;
        this.isDisease = isDisease;
    }

    public String getTrueText() {
        return trueText;
    }

    public String getFalseText() {
        return falseText;
    }

    public boolean isDisease() {
        return isDisease;
    }

    @Override
    public FriendlyByteBuf writeToBuf(RegistryFriendlyByteBuf buf, Boolean value) {
        return buf.writeBoolean(value);
    }

    @Override
    public Boolean readFromBuf(RegistryFriendlyByteBuf buf) {
        return buf.readBoolean();
    }

    @Override
    public BoolArgumentType getArgumentType() {
        return BoolArgumentType.bool();
    }

    @Override
    public Boolean getArgumentFromContext(CommandContext<CommandSourceStack> ctx) {
        return BoolArgumentType.getBool(ctx, "value");
    }

    @Override
    public String formatValue(Boolean value) {
        return value ? trueText : falseText;
    }

    @Override
    public int getValueColor(Boolean value) {
        if (value && isDisease) return 0xFFFF5555; // 红色警示
        if (value) return 0xFFFFFF55; // 黄色高亮
        return 0xFF55FF55; // 绿色表示否/健康
    }

    @Override
    public boolean isAbnormal(Boolean value) {
        return value && isDisease;
    }

    @Override
    public String toEditText(Boolean value) {
        return value.toString();
    }

    @Override
    public @Nullable Boolean parseEditText(String text) {
        return switch (text.trim().toLowerCase(Locale.ROOT)) {
            case "true", "1", "yes", "y", "是", "开" -> true;
            case "false", "0", "no", "n", "否", "关" -> false;
            default -> null;
        };
    }
}
