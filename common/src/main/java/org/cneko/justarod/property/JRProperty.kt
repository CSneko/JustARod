package org.cneko.justarod.property

import com.mojang.brigadier.arguments.ArgumentType
import com.mojang.brigadier.builder.LiteralArgumentBuilder
import com.mojang.brigadier.context.CommandContext
import net.minecraft.commands.CommandSourceStack
import net.minecraft.commands.Commands.argument
import net.minecraft.commands.Commands.literal
import net.minecraft.commands.arguments.EntityArgument
import net.minecraft.network.FriendlyByteBuf
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.chat.Component
import org.cneko.justarod.entity.Pregnant
import org.cneko.justarod.hasPermissionLevel

abstract class JRProperty<T : Any>(
    val name: String,                 // 内部名称，用于命令 (如 hpv)
    val displayName: String,          // UI 显示名称 (如 HPV感染)
    val getter: (Pregnant) -> T,      // 如何从实体获取
    val setter: (Pregnant, T) -> Unit,// 如何设置到实体
    val category: JRPropertyCategory = JRPropertyCategory.BASIC,
    val editable: Boolean = true,     // 是否允许在面板和命令中修改
    val unitHint: String = "",        // 单位提示 (如 "天", "mL", "mm")
    val description: String = "",     // 悬停提示说明
    val requiresBdsm: Boolean = false,
    val requiresPower: Boolean = false
) {
    // === 网络同步部分 ===
    abstract fun writeToBuf(buf: RegistryFriendlyByteBuf, value: T): FriendlyByteBuf?
    abstract fun readFromBuf(buf: RegistryFriendlyByteBuf): T

    // === UI 渲染部分 ===
    abstract fun formatValue(value: T): String
    open fun getValueColor(value: T): Int = 0xFFFFFFFF.toInt()

    /** 是否属于需要重点关注的异常/激活状态（用于“仅看异常”筛选与分组提示） */
    open fun isAbnormal(value: T): Boolean = false

    // === 可视化编辑部分 ===
    /** 将值转换为编辑框内默认显示的人性化文本 */
    open fun toEditText(value: T): String = value.toString()

    /** 将编辑框输入的文本解析为合法值；解析失败返回 null */
    open fun parseEditText(text: String): T? = null

    /** 服务端写回前做合法范围裁剪 */
    open fun clampValue(value: T): T = value

    /** 快捷步进按钮文字（如 "+1天" / "+10"），返回 null 表示不显示步进按钮 */
    open fun getQuickStepLabel(): String? = null

    /** 点击快捷步进按钮时的新值 */
    open fun applyQuickStep(current: T): T = current

    /** 点击“清零”按钮时的新值，返回 null 表示不支持清零按钮 */
    open fun getZeroValue(): T? = null

    /** 用于工具提示的额外说明行（例如原始 tick 换算说明） */
    open fun getExtraTooltip(value: T): String? = null

    // === 命令部分 ===
    abstract fun getArgumentType(): ArgumentType<T>

    open fun registerCommand(): LiteralArgumentBuilder<CommandSourceStack>? {
        val cmd = literal(name)

        // 1. 查看状态
        cmd.executes { ctx -> runCommand(ctx, null) }
            .then(argument("target", EntityArgument.entity())
                .executes { ctx -> runCommand(ctx, "target") })

        // 2. 修改状态 (仅可编辑属性注册，需要 OP 2 级或 command.justarod 权限)
        if (editable) {
            val setCmd = literal("set")
                .requires {
                    it.hasPermissionLevel(2) ||
                        org.cneko.toneko.common.mod.util.PermissionUtil.has(it, "command.justarod")
                }
                .then(argument("value", getArgumentType())
                    .executes { ctx -> runSetCommand(ctx, null) }
                    .then(argument("target", EntityArgument.entity())
                        .executes { ctx -> runSetCommand(ctx, "target") }
                    )
                )
            cmd.then(setCmd)
        }

        return cmd
    }

    private fun runCommand(ctx: CommandContext<CommandSourceStack>, targetName: String?): Int {
        val source = ctx.source
        val entity = if (targetName != null) EntityArgument.getEntity(ctx, targetName) else source.entity
        if (entity is Pregnant) {
            val value = getter(entity)
            source.sendSystemMessage(Component.literal("§a[状态] §f$displayName: ${formatValue(value)}"))
        }
        return 1
    }

    private fun runSetCommand(ctx: CommandContext<CommandSourceStack>, targetName: String?): Int {
        val source = ctx.source
        val entity = if (targetName != null) EntityArgument.getEntity(ctx, targetName) else source.entity
        if (entity is Pregnant) {
            val value = clampValue(getArgumentFromContext(ctx))
            setter(entity, value)
            source.sendSystemMessage(Component.literal("§a成功将目标 $displayName 设置为 ${formatValue(value)}"))
        }
        return 1
    }

    abstract fun getArgumentFromContext(ctx: CommandContext<CommandSourceStack>): T
}
