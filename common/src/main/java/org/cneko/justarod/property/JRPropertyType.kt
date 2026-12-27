package org.cneko.justarod.property

import com.mojang.brigadier.arguments.ArgumentType
import com.mojang.brigadier.arguments.BoolArgumentType
import com.mojang.brigadier.arguments.DoubleArgumentType
import com.mojang.brigadier.arguments.FloatArgumentType
import com.mojang.brigadier.arguments.IntegerArgumentType
import com.mojang.brigadier.builder.LiteralArgumentBuilder
import com.mojang.brigadier.context.CommandContext
import net.minecraft.commands.CommandSourceStack
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.network.FriendlyByteBuf
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.resources.Identifier
import net.minecraft.world.entity.EntityType
import org.cneko.justarod.entity.Pregnant
import java.util.Locale
import java.util.Optional
import kotlin.math.roundToInt

private fun formatCleanNumber(v: Double): String {
    if (v == 0.0) return "0"
    val rounded = v.roundToInt().toDouble()
    if (kotlin.math.abs(v - rounded) < 1e-4) {
        return rounded.toInt().toString()
    }
    return String.format(Locale.ROOT, "%.2f", v).trimEnd('0').trimEnd('.')
}

// --- 布尔类型属性 ---
class JRBoolProperty(
    name: String,
    displayName: String,
    getter: (Pregnant) -> Boolean,
    setter: (Pregnant, Boolean) -> Unit,
    val trueText: String = "是",
    val falseText: String = "否",
    val isDisease: Boolean = false, // 如果是疾病，"是"会变成红色
    category: JRPropertyCategory = JRPropertyCategory.BASIC,
    editable: Boolean = true,
    description: String = ""
) : JRProperty<Boolean>(
    name = name,
    displayName = displayName,
    getter = getter,
    setter = setter,
    category = category,
    editable = editable,
    description = description
) {
    override fun writeToBuf(buf: RegistryFriendlyByteBuf, value: Boolean) = buf.writeBoolean(value)
    override fun readFromBuf(buf: RegistryFriendlyByteBuf): Boolean = buf.readBoolean()
    override fun getArgumentType() = BoolArgumentType.bool()
    override fun getArgumentFromContext(ctx: CommandContext<CommandSourceStack>) = BoolArgumentType.getBool(ctx, "value")

    override fun formatValue(value: Boolean): String = if (value) trueText else falseText
    override fun getValueColor(value: Boolean): Int {
        if (value && isDisease) return 0xFFFF5555.toInt() // 红色警示
        if (value) return 0xFFFFFF55.toInt() // 黄色高亮
        return 0xFF55FF55.toInt() // 绿色表示否/健康
    }

    override fun isAbnormal(value: Boolean): Boolean = value && isDisease

    override fun toEditText(value: Boolean): String = value.toString()
    override fun parseEditText(text: String): Boolean? = when (text.trim().lowercase(Locale.ROOT)) {
        "true", "1", "yes", "y", "是", "开" -> true
        "false", "0", "no", "n", "否", "关" -> false
        else -> null
    }
}

// --- 时间/整数类型属性 (支持按秒/分钟/天直观输入与显示，也支持后缀 30s / 5m / 2d / 1200t) ---
open class JRTimeProperty(
    name: String,
    displayName: String,
    getter: (Pregnant) -> Int,
    setter: (Pregnant, Int) -> Unit,
    val isDisease: Boolean = false,
    val displayUnit: JRTimeUnit = JRTimeUnit.MINUTES,
    val minTicks: Int = 0,
    val maxTicks: Int = 20 * 60 * 60 * 24 * 30, // 足够大的上限
    category: JRPropertyCategory = JRPropertyCategory.DISEASES,
    editable: Boolean = true,
    description: String = "",
    requiresBdsm: Boolean = false
) : JRProperty<Int>(
    name = name,
    displayName = displayName,
    getter = getter,
    setter = setter,
    category = category,
    editable = editable,
    unitHint = displayUnit.shortLabel,
    description = description,
    requiresBdsm = requiresBdsm
) {
    override fun writeToBuf(buf: RegistryFriendlyByteBuf, value: Int) = buf.writeVarInt(value)
    override fun readFromBuf(buf: RegistryFriendlyByteBuf): Int = buf.readVarInt()
    override fun getArgumentType() = IntegerArgumentType.integer(minTicks, maxTicks)
    override fun getArgumentFromContext(ctx: CommandContext<CommandSourceStack>) = IntegerArgumentType.getInteger(ctx, "value")

    override fun clampValue(value: Int): Int = value.coerceIn(minTicks, maxTicks)

    override fun formatValue(value: Int): String {
        if (value <= 0) return if (isDisease) "健康" else "0"
        return when (displayUnit) {
            JRTimeUnit.SECONDS -> {
                val sec = value / 20.0
                if (sec < 0.1) "< 0.1 秒" else "${formatCleanNumber(sec)} 秒"
            }
            JRTimeUnit.MINUTES -> {
                val minutes = value / 1200.0
                if (minutes < 0.1) "< 0.1 分钟" else "${formatCleanNumber(minutes)} 分钟"
            }
            JRTimeUnit.DAYS -> {
                val days = value / 24000.0
                if (days < 0.05) {
                    val minutes = value / 1200.0
                    if (minutes < 0.1) "$value tick" else "${formatCleanNumber(minutes)} 分钟"
                } else {
                    "${formatCleanNumber(days)} 天"
                }
            }
            JRTimeUnit.TICKS -> "$value tick"
        }
    }

    override fun getValueColor(value: Int): Int {
        if (value <= 0) return 0xFF55FF55.toInt() // 绿色
        return if (isDisease) 0xFFFF5555.toInt() else 0xFFFFFF55.toInt() // 疾病红，普通黄
    }

    override fun isAbnormal(value: Int): Boolean = value > 0 && (isDisease || requiresBdsm)

    override fun toEditText(value: Int): String {
        if (value <= 0) return "0"
        return formatCleanNumber(value / displayUnit.ticksPerUnit)
    }

    override fun parseEditText(text: String): Int? {
        val raw = text.trim().lowercase(Locale.ROOT)
        if (raw.isEmpty()) return null
        val (numPart, multiplier) = when {
            raw.endsWith("tick") -> raw.dropLast(4) to 1.0
            raw.endsWith("ticks") -> raw.dropLast(5) to 1.0
            raw.endsWith("t") -> raw.dropLast(1) to 1.0
            raw.endsWith("sec") -> raw.dropLast(3) to 20.0
            raw.endsWith("s") || raw.endsWith("秒") -> raw.dropLast(1) to 20.0
            raw.endsWith("min") -> raw.dropLast(3) to 1200.0
            raw.endsWith("m") || raw.endsWith("分") -> raw.dropLast(1) to 1200.0
            raw.endsWith("day") -> raw.dropLast(3) to 24000.0
            raw.endsWith("d") || raw.endsWith("天") -> raw.dropLast(1) to 24000.0
            else -> raw to displayUnit.ticksPerUnit
        }
        val parsed = numPart.trim().toDoubleOrNull() ?: return null
        if (parsed.isNaN() || parsed.isInfinite()) return null
        val ticks = (parsed * multiplier).roundToInt()
        return clampValue(ticks)
    }

    override fun getQuickStepLabel(): String = displayUnit.quickStepLabel

    override fun applyQuickStep(current: Int): Int {
        val stepTicks = (displayUnit.quickStepAmount * displayUnit.ticksPerUnit).roundToInt()
        return clampValue(current + stepTicks)
    }

    override fun getZeroValue(): Int = minTicks

    override fun getExtraTooltip(value: Int): String {
        return "当前精确值: $value tick · 默认输入单位: ${displayUnit.shortLabel} (支持后缀 s/m/d/t)"
    }
}

// --- 疲劳值属性（带熬夜阶段标注与颜色渐变） ---
class JRFatigueProperty(
    name: String,
    displayName: String,
    getter: (Pregnant) -> Int,
    setter: (Pregnant, Int) -> Unit,
    category: JRPropertyCategory = JRPropertyCategory.DISEASES,
    description: String = ""
) : JRTimeProperty(
    name = name,
    displayName = displayName,
    getter = getter,
    setter = setter,
    isDisease = true,
    displayUnit = JRTimeUnit.MINUTES,
    category = category,
    description = description
) {
    override fun formatValue(value: Int): String {
        val base = super.formatValue(value)
        return when (Pregnant.fatigueStage(value)) {
            1 -> "$base（轻度疲劳）"
            2 -> "$base（中度疲劳）"
            3 -> "$base（重度熬夜）"
            4 -> "$base（极度危险！）"
            else -> base
        }
    }

    override fun getValueColor(value: Int): Int = when (Pregnant.fatigueStage(value)) {
        0 -> 0xFF55FF55.toInt() // 清醒：绿
        1 -> 0xFFFFFF55.toInt() // 轻度：黄
        2 -> 0xFFFFA500.toInt() // 中度：橙
        3 -> 0xFFFF5555.toInt() // 重度：红
        else -> 0xFFAA00AA.toInt() // 极限：刺眼的紫
    }

    override fun isAbnormal(value: Int): Boolean = Pregnant.fatigueStage(value) >= 1
}

// --- 普通整数类型 (如胎儿数量) ---
class JRIntProperty(
    name: String,
    displayName: String,
    getter: (Pregnant) -> Int,
    setter: (Pregnant, Int) -> Unit,
    val minVal: Int = 0,
    val maxVal: Int = Int.MAX_VALUE,
    val quickStep: Int = 1,
    category: JRPropertyCategory = JRPropertyCategory.BASIC,
    editable: Boolean = true,
    unitHint: String = "",
    description: String = ""
) : JRProperty<Int>(
    name = name,
    displayName = displayName,
    getter = getter,
    setter = setter,
    category = category,
    editable = editable,
    unitHint = unitHint,
    description = description
) {
    override fun writeToBuf(buf: RegistryFriendlyByteBuf, value: Int): FriendlyByteBuf? = buf.writeVarInt(value)
    override fun readFromBuf(buf: RegistryFriendlyByteBuf): Int = buf.readVarInt()
    override fun getArgumentType(): IntegerArgumentType = IntegerArgumentType.integer(minVal, maxVal)
    override fun getArgumentFromContext(ctx: CommandContext<CommandSourceStack>) = IntegerArgumentType.getInteger(ctx, "value")
    override fun clampValue(value: Int): Int = value.coerceIn(minVal, maxVal)
    override fun formatValue(value: Int): String = if (unitHint.isEmpty()) value.toString() else "$value $unitHint"
    override fun toEditText(value: Int): String = value.toString()
    override fun parseEditText(text: String): Int? = text.trim().toIntOrNull()?.let { clampValue(it) }
    override fun getQuickStepLabel(): String = "+$quickStep"
    override fun applyQuickStep(current: Int): Int = clampValue(current + quickStep)
    override fun getZeroValue(): Int = minVal
}

// --- 浮点数类型 (如激素水平、奶量、内膜厚度) ---
class JRFloatProperty(
    name: String,
    displayName: String,
    getter: (Pregnant) -> Float,
    setter: (Pregnant, Float) -> Unit,
    val minVal: Float = 0f,
    val maxVal: Float = 100000f,
    val quickStep: Float = 10f,
    category: JRPropertyCategory = JRPropertyCategory.HORMONES,
    editable: Boolean = true,
    unitHint: String = "",
    description: String = ""
) : JRProperty<Float>(
    name = name,
    displayName = displayName,
    getter = getter,
    setter = setter,
    category = category,
    editable = editable,
    unitHint = unitHint,
    description = description
) {
    override fun writeToBuf(buf: RegistryFriendlyByteBuf, value: Float) = buf.writeFloat(value)
    override fun readFromBuf(buf: RegistryFriendlyByteBuf): Float = buf.readFloat()
    override fun getArgumentType() = FloatArgumentType.floatArg(minVal, maxVal)
    override fun getArgumentFromContext(ctx: CommandContext<CommandSourceStack>) = FloatArgumentType.getFloat(ctx, "value")
    override fun clampValue(value: Float): Float = if (value.isNaN() || value.isInfinite()) minVal else value.coerceIn(minVal, maxVal)
    override fun formatValue(value: Float): String {
        val formatted = String.format(Locale.ROOT, "%.1f", value)
        return if (unitHint.isEmpty()) formatted else "$formatted $unitHint"
    }
    override fun toEditText(value: Float): String = formatCleanNumber(value.toDouble())
    override fun parseEditText(text: String): Float? = text.trim().toFloatOrNull()?.let { clampValue(it) }
    override fun getQuickStepLabel(): String = "+${formatCleanNumber(quickStep.toDouble())}"
    override fun applyQuickStep(current: Float): Float = clampValue(current + quickStep)
    override fun getZeroValue(): Float = minVal
}

// --- 双精度浮点数 (如体力 power) ---
class JRDoubleProperty(
    name: String,
    displayName: String,
    getter: (Pregnant) -> Double,
    setter: (Pregnant, Double) -> Unit,
    val minVal: Double = 0.0,
    val maxVal: Double = 100000.0,
    val quickStep: Double = 20.0,
    category: JRPropertyCategory = JRPropertyCategory.BASIC,
    editable: Boolean = true,
    unitHint: String = "",
    description: String = "",
    requiresPower: Boolean = false
) : JRProperty<Double>(
    name = name,
    displayName = displayName,
    getter = getter,
    setter = setter,
    category = category,
    editable = editable,
    unitHint = unitHint,
    description = description,
    requiresPower = requiresPower
) {
    override fun writeToBuf(buf: RegistryFriendlyByteBuf, value: Double) = buf.writeDouble(value)
    override fun readFromBuf(buf: RegistryFriendlyByteBuf): Double = buf.readDouble()
    override fun getArgumentType() = DoubleArgumentType.doubleArg(minVal, maxVal)
    override fun getArgumentFromContext(ctx: CommandContext<CommandSourceStack>) = DoubleArgumentType.getDouble(ctx, "value")
    override fun clampValue(value: Double): Double = if (value.isNaN() || value.isInfinite()) minVal else value.coerceIn(minVal, maxVal)
    override fun formatValue(value: Double): String {
        val formatted = String.format(Locale.ROOT, "%.1f", value)
        return if (unitHint.isEmpty()) formatted else "$formatted $unitHint"
    }
    override fun toEditText(value: Double): String = formatCleanNumber(value)
    override fun parseEditText(text: String): Double? = text.trim().toDoubleOrNull()?.let { clampValue(it) }
    override fun getQuickStepLabel(): String = "+${formatCleanNumber(quickStep)}"
    override fun applyQuickStep(current: Double): Double = clampValue(current + quickStep)
    override fun getZeroValue(): Double = minVal
}

// --- 特殊类型：可选实体类型 (胚胎种类) ---
class JREntityTypeProperty(
    name: String,
    displayName: String,
    getter: (Pregnant) -> Optional<EntityType<*>>,
    setter: (Pregnant, Optional<EntityType<*>>) -> Unit,
    category: JRPropertyCategory = JRPropertyCategory.PREGNANCY_CYCLE,
    editable: Boolean = true,
    description: String = "输入实体 ID (如 minecraft:villager)，留空或填 none 表示清除"
) : JRProperty<Optional<EntityType<*>>>(
    name = name,
    displayName = displayName,
    getter = getter,
    setter = setter,
    category = category,
    editable = editable,
    description = description
) {
    override fun writeToBuf(buf: RegistryFriendlyByteBuf, value: Optional<EntityType<*>>): FriendlyByteBuf? {
        ByteBufCodecs.optional(ByteBufCodecs.registry(Registries.ENTITY_TYPE))
            .encode(buf, value)
        return buf
    }
    override fun readFromBuf(buf: RegistryFriendlyByteBuf): Optional<EntityType<*>> {
        return ByteBufCodecs.optional(ByteBufCodecs.registry(Registries.ENTITY_TYPE))
            .decode(buf)
    }
    override fun getArgumentType(): ArgumentType<Optional<EntityType<*>>> {
        throw UnsupportedOperationException("实体类型暂不支持自动生成命令参数")
    }
    override fun getArgumentFromContext(ctx: CommandContext<CommandSourceStack>): Optional<EntityType<*>> {
        throw UnsupportedOperationException()
    }
    override fun formatValue(value: Optional<EntityType<*>>): String {
        return if (value.isPresent) value.get().description.string else "无"
    }
    override fun toEditText(value: Optional<EntityType<*>>): String {
        return if (value.isPresent) BuiltInRegistries.ENTITY_TYPE.getKey(value.get()).toString() else ""
    }
    override fun parseEditText(text: String): Optional<EntityType<*>>? {
        val raw = text.trim()
        if (raw.isEmpty() || raw.equals("none", ignoreCase = true) || raw == "无") {
            return Optional.empty()
        }
        val id = Identifier.tryParse(raw) ?: return null
        val entityType = BuiltInRegistries.ENTITY_TYPE.getOptional(id)
        return if (entityType.isPresent) entityType else null
    }
    override fun getZeroValue(): Optional<EntityType<*>> = Optional.empty()
    override fun registerCommand(): LiteralArgumentBuilder<CommandSourceStack>? {
        return null
    }
}
