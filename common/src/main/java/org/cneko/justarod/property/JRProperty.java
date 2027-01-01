package org.cneko.justarod.property;

import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import org.cneko.justarod.JRUtil;
import org.cneko.justarod.entity.Pregnant;
import org.cneko.toneko.common.mod.util.PermissionUtil;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.function.Function;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

public abstract class JRProperty<T> {
    private final String name;                 // 内部名称，用于命令 (如 hpv)
    private final String displayName;          // UI 显示名称 (如 HPV感染)
    private final Function<Pregnant, T> getter; // 如何从实体获取
    private final BiConsumer<Pregnant, T> setter; // 如何设置到实体
    private final JRPropertyCategory category;
    private final boolean editable;            // 是否允许在面板和命令中修改
    private final String unitHint;             // 单位提示 (如 "天", "mL", "mm")
    private final String description;          // 悬停提示说明
    private final boolean requiresBdsm;
    private final boolean requiresPower;

    public JRProperty(
            String name,
            String displayName,
            Function<Pregnant, T> getter,
            BiConsumer<Pregnant, T> setter,
            JRPropertyCategory category,
            boolean editable,
            String unitHint,
            String description,
            boolean requiresBdsm,
            boolean requiresPower
    ) {
        this.name = name;
        this.displayName = displayName;
        this.getter = getter;
        this.setter = setter;
        this.category = category;
        this.editable = editable;
        this.unitHint = unitHint;
        this.description = description;
        this.requiresBdsm = requiresBdsm;
        this.requiresPower = requiresPower;
    }

    static String formatCleanNumber(double v) {
        if (v == 0.0) {
            return "0";
        }
        double rounded = (int) Math.round(v);
        if (Math.abs(v - rounded) < 1e-4) {
            return Integer.toString((int) rounded);
        }
        String formatted = String.format(Locale.ROOT, "%.2f", v);
        int end = formatted.length();
        while (end > 0 && formatted.charAt(end - 1) == '0') {
            end--;
        }
        while (end > 0 && formatted.charAt(end - 1) == '.') {
            end--;
        }
        return formatted.substring(0, end);
    }

    public String getName() {
        return name;
    }

    public String getDisplayName() {
        return displayName;
    }

    public Function<Pregnant, T> getGetter() {
        return getter;
    }

    public BiConsumer<Pregnant, T> getSetter() {
        return setter;
    }

    public JRPropertyCategory getCategory() {
        return category;
    }

    public boolean getEditable() {
        return editable;
    }

    public String getUnitHint() {
        return unitHint;
    }

    public String getDescription() {
        return description;
    }

    public boolean getRequiresBdsm() {
        return requiresBdsm;
    }

    public boolean getRequiresPower() {
        return requiresPower;
    }

    // === 网络同步部分 ===
    public abstract @Nullable FriendlyByteBuf writeToBuf(RegistryFriendlyByteBuf buf, T value);

    public abstract T readFromBuf(RegistryFriendlyByteBuf buf);

    // === UI 渲染部分 ===
    public abstract String formatValue(T value);

    public int getValueColor(T value) {
        return 0xFFFFFFFF;
    }

    /** 是否属于需要重点关注的异常/激活状态（用于“仅看异常”筛选与分组提示） */
    public boolean isAbnormal(T value) {
        return false;
    }

    // === 可视化编辑部分 ===
    /** 将值转换为编辑框内默认显示的人性化文本 */
    public String toEditText(T value) {
        return value.toString();
    }

    /** 将编辑框输入的文本解析为合法值；解析失败返回 null */
    public @Nullable T parseEditText(String text) {
        return null;
    }

    /** 服务端写回前做合法范围裁剪 */
    public T clampValue(T value) {
        return value;
    }

    /** 快捷步进按钮文字（如 "+1天" / "+10"），返回 null 表示不显示步进按钮 */
    public @Nullable String getQuickStepLabel() {
        return null;
    }

    /** 点击快捷步进按钮时的新值 */
    public T applyQuickStep(T current) {
        return current;
    }

    /** 点击“清零”按钮时的新值，返回 null 表示不支持清零按钮 */
    public @Nullable T getZeroValue() {
        return null;
    }

    /** 用于工具提示的额外说明行（例如原始 tick 换算说明） */
    public @Nullable String getExtraTooltip(T value) {
        return null;
    }

    // === 命令部分 ===
    public abstract ArgumentType<T> getArgumentType();

    public @Nullable LiteralArgumentBuilder<CommandSourceStack> registerCommand() {
        LiteralArgumentBuilder<CommandSourceStack> cmd = literal(name);

        // 1. 查看状态
        cmd.executes(ctx -> runCommand(ctx, null))
                .then(argument("target", EntityArgument.entity())
                        .executes(ctx -> runCommand(ctx, "target")));

        // 2. 修改状态 (仅可编辑属性注册，需要 OP 2 级或 command.justarod 权限)
        if (editable) {
            LiteralArgumentBuilder<CommandSourceStack> setCmd = literal("set")
                    .requires(it -> JRUtil.hasPermissionLevel(it, 2)
                            || PermissionUtil.has(it, "command.justarod"))
                    .then(argument("value", getArgumentType())
                            .executes(ctx -> runSetCommand(ctx, null))
                            .then(argument("target", EntityArgument.entity())
                                    .executes(ctx -> runSetCommand(ctx, "target"))));
            cmd.then(setCmd);
        }

        return cmd;
    }

    private int runCommand(CommandContext<CommandSourceStack> ctx, @Nullable String targetName) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        CommandSourceStack source = ctx.getSource();
        Entity entity = targetName != null ? EntityArgument.getEntity(ctx, targetName) : source.getEntity();
        if (entity instanceof Pregnant pregnant) {
            T value = getter.apply(pregnant);
            source.sendSystemMessage(Component.literal("§a[状态] §f" + displayName + ": " + formatValue(value)));
        }
        return 1;
    }

    private int runSetCommand(CommandContext<CommandSourceStack> ctx, @Nullable String targetName) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        CommandSourceStack source = ctx.getSource();
        Entity entity = targetName != null ? EntityArgument.getEntity(ctx, targetName) : source.getEntity();
        if (entity instanceof Pregnant pregnant) {
            T value = clampValue(getArgumentFromContext(ctx));
            setter.accept(pregnant, value);
            source.sendSystemMessage(Component.literal("§a成功将目标 " + displayName + " 设置为 " + formatValue(value)));
        }
        return 1;
    }

    public abstract T getArgumentFromContext(CommandContext<CommandSourceStack> ctx);
}
