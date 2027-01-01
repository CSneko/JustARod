package org.cneko.justarod.command;

import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.cneko.justarod.JRUtil;
import org.cneko.justarod.body.BodyWorld;
import org.cneko.justarod.client.gui.ScanType;
import org.cneko.justarod.entity.Pregnant;
import org.cneko.justarod.item.JRItems;
import org.cneko.justarod.packet.XRayScanScreenPayload;
import org.cneko.justarod.property.BodyStatsController;
import org.cneko.justarod.property.JRProperty;
import org.cneko.justarod.property.JRRegistry;
import org.cneko.toneko.common.mod.util.PermissionUtil;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

public class PregnantCommand {
    // ==================== 帮助系统数据结构 ====================
    private record CommandHelp(String displayName, List<String> usages) {}

    private static final Map<String, CommandHelp> HELP_DATA = new HashMap<>();

    @FunctionalInterface
    private interface PregnantAction {
        void accept(Pregnant pregnant, CommandSourceStack source) throws CommandSyntaxException;
    }

    private static void addHelp(String name, String displayName, String... usages) {
        // 强制转换为小写，防止大写字母导致客户端崩溃
        HELP_DATA.put(name.toLowerCase(Locale.ROOT), new CommandHelp(displayName, List.of(usages)));
    }

    // ==================== 初始化入口 ====================
    public static void init() {
        CommandRegistrationCallback.EVENT.register((dispatcher, _, _) -> {
            // 修复：每次 reload 时清空帮助数据，防止重复堆积
            HELP_DATA.clear();

            LiteralArgumentBuilder<CommandSourceStack> baseCmd = literal("jr");

            // 1. 注册基础属性命令，并自动生成帮助信息
            for (JRProperty<?> property : JRRegistry.PROPERTIES) {
                LiteralArgumentBuilder<CommandSourceStack> argument = property.registerCommand();
                if (argument != null) {
                    baseCmd.then(argument);

                    // 强制将名称转换为小写，这是防止进服崩溃的关键防御之一
                    String safeName = property.getName().toLowerCase(Locale.ROOT);
                    addHelp(safeName, property.getDisplayName(),
                        "/jr " + safeName + " [target] §7- 查看状态",
                        "/jr " + safeName + " set <value> [target] §7- 修改状态 (需要OP)"
                    );
                }
            }

            // 2. 注册具体业务模块 (将其全部挂载到 baseCmd 下)
            registerSex(baseCmd);
            registerPregnant(baseCmd);
            registerMenstruation(baseCmd);
            registerExcretion(baseCmd);
            registerUrination(baseCmd);
            registerHymen(baseCmd);
            registerProtogyny(baseCmd);
            registerHormones(baseCmd);
            registerCorpusLuteumRupture(baseCmd);
            // registerXRayScan(baseCmd);
            registerLactation(baseCmd);
            registerParonychia(baseCmd);
            registerUi(baseCmd);

            // 3. 注册帮助命令
            registerHelp(baseCmd);

            // 4. 最终将 /jr 注册到 dispatcher
            dispatcher.register(baseCmd);
        });
    }

    // ==================== 帮助系统命令实现 ====================
    private static void registerHelp(LiteralArgumentBuilder<CommandSourceStack> baseCmd) {
        LiteralArgumentBuilder<CommandSourceStack> helpCmd = literal("help");

        // /jr help
        helpCmd.executes(ctx -> {
            CommandSourceStack source = ctx.getSource();
            source.sendSystemMessage(Component.literal("§e=== JustARod 命令帮助列表 ==="));
            source.sendSystemMessage(Component.literal("§7(提示：点击绿色命令即可快速查看用法)"));

            new TreeMap<>(HELP_DATA).forEach((name, info) -> {
                // 创建可点击的文本
                Component text = Component.literal("§a/jr " + name + " §f- " + info.displayName())
                    .withStyle(style -> style
                        .withClickEvent(new ClickEvent.RunCommand("/jr help " + name))
                        .withHoverEvent(new HoverEvent.ShowText(Component.literal("点击查看该命令具体用法"))));
                source.sendSystemMessage(text);
            });
            return 1;
        });

        // /jr help <子命令>
        helpCmd.then(argument("command", StringArgumentType.word())
            .executes(ctx -> {
                String cmdName = StringArgumentType.getString(ctx, "command").toLowerCase(Locale.ROOT);
                CommandSourceStack source = ctx.getSource();
                CommandHelp info = HELP_DATA.get(cmdName);

                if (info == null) {
                    source.sendSystemMessage(Component.literal("§c未找到子命令: " + cmdName + "。请输入 /jr help 查看列表。"));
                    return 0;
                }

                source.sendSystemMessage(Component.literal("§e=== /jr " + cmdName + " (" + info.displayName() + ") ==="));
                for (String usage : info.usages()) {
                    source.sendSystemMessage(Component.literal("§b" + usage));
                }
                return 1;
            })
        );

        baseCmd.then(helpCmd);
    }

    // ==================== 核心 Helper ====================
    private static int run(CommandContext<CommandSourceStack> ctx, String targetName, PregnantAction action) throws CommandSyntaxException {
        CommandSourceStack source = ctx.getSource();
        Entity entity = targetName != null ? EntityArgument.getEntity(ctx, targetName) : source.getEntity();
        if (entity instanceof Pregnant pregnant) {
            action.accept(pregnant, source);
        }
        return 1;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> buildSelfAndTarget(
        LiteralArgumentBuilder<CommandSourceStack> builder,
        PregnantAction action
    ) {
        return builder
            .executes(ctx -> run(ctx, null, action))
            .then(argument("target", EntityArgument.entity())
                .executes(ctx -> run(ctx, "target", action))
            );
    }

    private static <T> LiteralArgumentBuilder<CommandSourceStack> buildSetter(
        String argName,
        ArgumentType<T> argType,
        BiFunction<CommandContext<CommandSourceStack>, String, T> getter,
        BiConsumer<Pregnant, T> setterAction
    ) {
        return literal("set")
            // 修复：原为 4(控制台)，现改为 2(普通OP)，否则管理员无法使用
            .requires(s -> JRUtil.hasPermissionLevel(s, 2))
            .then(argument(argName, argType)
                .executes(ctx -> {
                    T value = getter.apply(ctx, argName);
                    return run(ctx, null, (p, _) -> setterAction.accept(p, value));
                })
                .then(argument("target", EntityArgument.entity())
                    .executes(ctx -> {
                        T value = getter.apply(ctx, argName);
                        return run(ctx, "target", (p, _) -> setterAction.accept(p, value));
                    })
                )
            );
    }

    // ==================== 具体业务模块 ====================

    private static void registerSex(LiteralArgumentBuilder<CommandSourceStack> baseCmd) {
        LiteralArgumentBuilder<CommandSourceStack> cmd = literal("sex");
        addHelp("sex", "基础性别管理",
            "/jr sex [target] §7- 查看性别",
            "/jr sex male set <true/false> [target] §7- 设置男性状态",
            "/jr sex female set <true/false> [target] §7- 设置女性状态"
        );

        PregnantAction showSex = (p, s) -> {
            String gender;
            if (p.isMale() && p.isFemale()) {
                gender = "§b男§d女";
            } else if (p.isMale()) {
                gender = "§b男";
            } else if (p.isFemale()) {
                gender = "§d女";
            } else {
                gender = "无";
            }
            s.sendSystemMessage(Component.literal("§a性别为：" + gender));
        };
        buildSelfAndTarget(cmd, showSex);

        cmd.then(literal("male").then(
            buildSetter("is", BoolArgumentType.bool(), BoolArgumentType::getBool, Pregnant::setMale)
        ));
        cmd.then(literal("female").then(
            buildSetter("is", BoolArgumentType.bool(), BoolArgumentType::getBool, Pregnant::setFemale)
        ));

        baseCmd.then(cmd);
    }

    private static void registerPregnant(LiteralArgumentBuilder<CommandSourceStack> baseCmd) {
        LiteralArgumentBuilder<CommandSourceStack> cmd = literal("pregnant");
        addHelp("pregnant", "怀孕详细管理",
            "/jr pregnant [target] §7- 查看剩余孕期",
            "/jr pregnant set time <ticks> [target] §7- 设置孕期",
            "/jr pregnant count [target] §7- 查看胎儿数量",
            "/jr pregnant count set <val> [target] §7- 设置胎儿数量",
            "/jr pregnant status [target] §7- 查看是否有宫外孕/葡萄胎等异常",
            "/jr pregnant status set <ect/hyd> <is_true> [target] §7- 设置异常状态"
        );

        buildSelfAndTarget(cmd, (p, s) ->
            s.sendSystemMessage(Component.literal("剩余孕期：" + (p.getPregnant() / 20 / 60 / 20) + "天"))
        );
        cmd.then(buildSetter("time", IntegerArgumentType.integer(0), IntegerArgumentType::getInteger, Pregnant::setPregnant));

        LiteralArgumentBuilder<CommandSourceStack> statusCmd = literal("status");
        statusCmd.requires(s -> JRUtil.hasPermissionLevel(s, 2));
        buildSelfAndTarget(statusCmd, (p, s) -> {
            String msg;
            if (p.isEctopicPregnancy()) {
                msg = "§c当前怀孕状态为宫外孕！";
            } else if (p.isHydatidiformMole()) {
                msg = "§c当前怀孕状态为葡萄胎！";
            } else {
                msg = "§a当前怀孕状态正常";
            }
            s.sendSystemMessage(Component.literal(msg));
        });

        LiteralArgumentBuilder<CommandSourceStack> setStatusCmd = literal("set")
            .then(argument("type", StringArgumentType.word())
                .then(argument("is", BoolArgumentType.bool())
                    .executes(ctx -> run(ctx, null, (p, _) -> setPregnancyStatus(p, ctx)))
                    .then(argument("target", EntityArgument.entity())
                        .executes(ctx -> run(ctx, "target", (p, _) -> setPregnancyStatus(p, ctx)))
                    )
                )
            );
        statusCmd.then(setStatusCmd);
        cmd.then(statusCmd);

        LiteralArgumentBuilder<CommandSourceStack> countCmd = literal("count");
        buildSelfAndTarget(countCmd, (p, s) -> {
            if (p.isPregnant()) {
                s.sendSystemMessage(Component.literal("§a怀了" + p.getBabyCount() + "胞胎！"));
            }
        });
        countCmd.then(buildSetter("count", IntegerArgumentType.integer(0), IntegerArgumentType::getInteger, Pregnant::setBabyCount));
        cmd.then(countCmd);

        baseCmd.then(cmd);
    }

    private static void setPregnancyStatus(Pregnant p, CommandContext<CommandSourceStack> ctx) {
        String type = StringArgumentType.getString(ctx, "type").toLowerCase(Locale.ROOT);
        boolean value = BoolArgumentType.getBool(ctx, "is");
        if (type.contains("ect")) {
            p.setEctopicPregnancy(value);
        } else if (type.contains("hyd") || type.contains("mole")) {
            p.setHydatidiformMole(value);
        }
    }

    private static void registerExcretion(LiteralArgumentBuilder<CommandSourceStack> baseCmd) {
        LiteralArgumentBuilder<CommandSourceStack> cmd = literal("excretion");
        addHelp("excretion", "排泄管理",
            "/jr excretion [target] §7- 查看憋屎时间",
            "/jr excretion set time <ticks> [target] §7- 设置憋屎时间",
            "/jr excretion release §7- 释放排泄物 (玩家自己)"
        );

        cmd.then(literal("release").executes(ctx -> run(ctx, null, (p, s) -> {
            if (p.getExcretion() > 20 * 60 * 10) {
                p.setExcretion(p.getExcretion() - 20 * 60 * 10);
                p.doDefecationPain();
                s.sendSystemMessage(Component.literal("你排泄了"));
                JRUtil.spawnItemAtLocation((LivingEntity) p, JRItems.EXCREMENT.getDefaultInstance());
            } else {
                s.sendSystemMessage(Component.literal("你目前无需排泄"));
            }
        })));

        buildSelfAndTarget(cmd, (p, s) ->
            s.sendSystemMessage(Component.literal("当前憋粑粑时间：" + (p.getExcretion() / 20 / 60) + "分钟"))
        );
        cmd.then(buildSetter("time", IntegerArgumentType.integer(0), IntegerArgumentType::getInteger, Pregnant::setExcretion));

        baseCmd.then(cmd);
    }

    private static void registerUrination(LiteralArgumentBuilder<CommandSourceStack> baseCmd) {
        LiteralArgumentBuilder<CommandSourceStack> cmd = literal("urination");
        addHelp("urination", "排尿与括约肌管理",
            "/jr urination [target] §7- 查看憋尿时间与括约肌状态",
            "/jr urination set time <ticks> [target] §7- 设置憋尿时间",
            "/jr urination release §7- 释放排尿 (玩家自己)",
            "/jr urination incontinence set <ticks> [target] §7- 设置尿失禁严重程度(tick)"
        );

        // 1. 玩家自己排空膀胱
        cmd.then(literal("release").executes(ctx -> run(ctx, null, (p, s) -> {
            if (p.getUrination() > 20 * 60 * 10) {
                int prevUrine = p.getUrination();
                p.setUrination(0);
                if (s.getEntity() instanceof ServerPlayer serverPlayer) {
                    BodyWorld.onHostUrinationStart(serverPlayer, prevUrine, false);
                }
                s.sendSystemMessage(Component.literal("你排尿了，感觉一身轻！"));
            } else {
                s.sendSystemMessage(Component.literal("你目前无需排尿"));
            }
        })));

        // 2. 综合状态查询 (憋尿量 + 括约肌健康度)
        buildSelfAndTarget(cmd, (p, s) -> {
            int urineMinutes = p.getUrination() / 20 / 60;

            // 尿失禁分级判定 (与 Tick 逻辑保持一致)
            int incTime = p.getUrinaryIncontinence();
            String stage;
            if (incTime <= 0) {
                stage = "§a正常 (括约肌健康)";
            } else if (incTime <= 20 * 60 * 20 * 2) {
                stage = "§e潜伏期 (轻微受损)";
            } else if (incTime <= 20 * 60 * 20 * 6) {
                stage = "§6轻度 (压力性漏尿 - 剧烈运动易漏)";
            } else if (incTime <= 20 * 60 * 20 * 12) {
                stage = "§c中度 (急迫性失禁 - 憋不住尿)";
            } else {
                stage = "§4重度 (完全失禁 - 随时都在滴答)";
            }

            s.sendSystemMessage(Component.literal("§e[排尿系统] §7===================="));
            s.sendSystemMessage(Component.literal("§f 当前憋尿时间：§b" + urineMinutes + " 分钟"));
            s.sendSystemMessage(Component.literal("§f 括约肌状态：" + stage + " §7(积累值: " + incTime + " tick)"));
        });

        // 3. 设置憋尿时间
        cmd.then(buildSetter("time", IntegerArgumentType.integer(0), IntegerArgumentType::getInteger, Pregnant::setUrination));

        // 4. 设置尿失禁数值 (挂载在 /jr urination incontinence 下)
        LiteralArgumentBuilder<CommandSourceStack> incontinenceCmd = literal("incontinence");
        incontinenceCmd.then(
            buildSetter("val", IntegerArgumentType.integer(0), IntegerArgumentType::getInteger, Pregnant::setUrinaryIncontinence)
        );
        cmd.then(incontinenceCmd);

        baseCmd.then(cmd);
    }

    private static void registerHymen(LiteralArgumentBuilder<CommandSourceStack> baseCmd) {
        LiteralArgumentBuilder<CommandSourceStack> cmd = literal("hymen");
        addHelp("hymen", "处女膜状态",
            "/jr hymen [target] §7- 查看状态与是否畸形",
            "/jr hymen set has <true/false> [target] §7- 设置完整度",
            "/jr hymen set imperforate <true/false> [target] §7- 设置是否闭锁(畸形)"
        );

        buildSelfAndTarget(cmd, (p, s) -> {
            String has = p.hasHymen() ? "§a完整" : "§c已破裂";
            String imp = p.isImperforateHymen() ? "§c是 (严重畸形)" : "§b否 (正常)";
            s.sendSystemMessage(Component.literal("§e[生理检查] §f处女膜: " + has + " §f| 闭锁畸形: " + imp));
        });

        LiteralArgumentBuilder<CommandSourceStack> setCmd = literal("set").requires(s -> JRUtil.hasPermissionLevel(s, 2));

        setCmd.then(literal("has").then(argument("value", BoolArgumentType.bool())
            .executes(ctx -> run(ctx, null, (p, _) -> p.setHasHymen(BoolArgumentType.getBool(ctx, "value"))))
            .then(argument("target", EntityArgument.entity())
                .executes(ctx -> run(ctx, "target", (p, s) -> {
                    p.setHasHymen(BoolArgumentType.getBool(ctx, "value"));
                    s.sendSystemMessage(Component.literal("§a已设置"));
                }))
            )
        ));

        setCmd.then(literal("imperforate").then(argument("value", BoolArgumentType.bool())
            .executes(ctx -> run(ctx, null, (p, _) -> p.setImperforateHymen(BoolArgumentType.getBool(ctx, "value"))))
            .then(argument("target", EntityArgument.entity())
                .executes(ctx -> run(ctx, "target", (p, s) -> {
                    p.setImperforateHymen(BoolArgumentType.getBool(ctx, "value"));
                    s.sendSystemMessage(Component.literal("§a已设置"));
                }))
            )
        ));

        cmd.then(setCmd);
        baseCmd.then(cmd);
    }

    private static void registerProtogyny(LiteralArgumentBuilder<CommandSourceStack> baseCmd) {
        LiteralArgumentBuilder<CommandSourceStack> cmd = literal("protogyny");
        addHelp("protogyny", "雌转雄机制",
            "/jr protogyny enable [target] §7- 查看是否激活雌转雄",
            "/jr protogyny enable set is <true/false> [target] §7- 更改激活状态",
            "/jr protogyny undergoing [target] §7- 查看是否正在转换",
            "/jr protogyny progress [target] §7- 查看转换进度"
        );

        LiteralArgumentBuilder<CommandSourceStack> enableCmd = literal("enable");
        buildSelfAndTarget(enableCmd, (p, s) ->
            s.sendSystemMessage(Component.literal("§e[性别特征] §f雌转雄启用: " + (p.isProtogynyEnabled() ? "§a是" : "§c否")))
        );
        enableCmd.then(buildSetter("is", BoolArgumentType.bool(), BoolArgumentType::getBool, Pregnant::setProtogynyEnabled));
        cmd.then(enableCmd);

        LiteralArgumentBuilder<CommandSourceStack> undergoingCmd = literal("undergoing");
        buildSelfAndTarget(undergoingCmd, (p, s) ->
            s.sendSystemMessage(Component.literal("§e[性别特征] §f正在雌转雄: " + (p.isUndergoingProtogyny() ? "§a是" : "§c否")))
        );
        undergoingCmd.then(buildSetter("is", BoolArgumentType.bool(), BoolArgumentType::getBool, Pregnant::setUndergoingProtogyny));
        cmd.then(undergoingCmd);

        LiteralArgumentBuilder<CommandSourceStack> progressCmd = literal("progress");
        buildSelfAndTarget(progressCmd, (p, s) -> {
            int percent = (int) ((double) p.getProtogynyProgress() / Pregnant.PROTOGYNY_TOTAL_DURATION * 100);
            s.sendSystemMessage(Component.literal("§e[性别特征] §f雌转雄进度: " + percent + "% (" + p.getProtogynyProgress() + "/" + Pregnant.PROTOGYNY_TOTAL_DURATION + ")"));
        });
        progressCmd.then(buildSetter("val", IntegerArgumentType.integer(0, Pregnant.PROTOGYNY_TOTAL_DURATION), IntegerArgumentType::getInteger, Pregnant::setProtogynyProgress));
        cmd.then(progressCmd);

        baseCmd.then(cmd);
    }

    // ====================================================
    // 生理周期与子宫内膜 管理
    // ====================================================
    private static void registerMenstruation(LiteralArgumentBuilder<CommandSourceStack> baseCmd) {
        LiteralArgumentBuilder<CommandSourceStack> cmd = literal("menstruation");
        addHelp("menstruation", "生理周期与内膜管理",
            "/jr menstruation [target] §7- 查看当前周期、时钟与内膜状态",
            "/jr menstruation clock set <ticks> [target] §7- 设置卵巢时钟(0~336000)",
            "/jr menstruation thickness set <val> [target] §7- 设置子宫内膜厚度",
            "/jr menstruation comfort [target] §7- 查看卫生巾剩余有效时间"
        );

        // 查看生理周期综合面板
        buildSelfAndTarget(cmd, (p, s) -> {
            if (!p.isFemale() || !p.hasUterus()) {
                s.sendSystemMessage(Component.literal("§c目标不具备女性生理特征或子宫，没有生理周期。"));
                return;
            }

            String clockDays = String.format(Locale.ROOT, "%.1f", p.getOvarianClock() / 24000.0f);
            String thick = String.format(Locale.ROOT, "%.2f", p.getUterineThickness());
            String cycleName = p.getMenstruationCycle().text;

            s.sendSystemMessage(Component.literal("§d[生理周期面板] §7===================="));
            s.sendSystemMessage(Component.literal("§f 当前状态: §b" + cycleName));
            s.sendSystemMessage(Component.literal("§f 卵巢时钟: 第 §e" + clockDays + " §f天 §7(满14天一循环)"));
            s.sendSystemMessage(Component.literal("§f 内膜厚度: §c" + thick + " mm §7(跌破厚度且激素撤退时出血)"));
        });

        // 修改卵巢时钟 (0 ~ 14天)
        cmd.then(literal("clock").then(
            buildSetter("ticks", IntegerArgumentType.integer(0, 336000), IntegerArgumentType::getInteger, Pregnant::setOvarianClock)
        ));

        // 修改内膜厚度
        cmd.then(literal("thickness").then(
            buildSetter("val", FloatArgumentType.floatArg(0f, 100f), FloatArgumentType::getFloat, Pregnant::setUterineThickness)
        ));

        // 卫生巾相关 (保留原逻辑)
        LiteralArgumentBuilder<CommandSourceStack> comfortCmd = literal("comfort");
        buildSelfAndTarget(comfortCmd, (p, s) ->
            s.sendSystemMessage(Component.literal("卫生巾剩余有效时间：" + (p.getMenstruationComfort() / 20) + "秒"))
        );
        cmd.then(comfortCmd);

        baseCmd.then(cmd);
    }

    // ====================================================
    // 内外源激素 管理
    // ====================================================
    private static void registerHormones(LiteralArgumentBuilder<CommandSourceStack> baseCmd) {
        LiteralArgumentBuilder<CommandSourceStack> cmd = literal("hormone");
        addHelp("hormone", "内分泌与激素系统",
            "/jr hormone [target] §7- 查看激素综合面板(内外源分离)",
            "/jr hormone exo_e2 set <val> [target] §7- 注射外源雌二醇 (吃药)",
            "/jr hormone exo_p set <val> [target] §7- 注射外源孕酮 (吃药)",
            "/jr hormone exo_t set <val> [target] §7- 注射外源睾酮 (吃药)",
            "/jr hormone exo_blocker set <val> [target] §7- 注射/服用激素阻断剂 (抗雄/抗雌)",
            "/jr hormone hrt_mtf set <val> [target] §7- 修改男转女变性进度 (Tick)",
            "/jr hormone hrt_ftm set <val> [target] §7- 修改女转男变性进度 (Tick)",
            "/jr hormone atrophy set <val> [target] §7- 修改生殖道萎缩病程 (Tick)"
        );

        // 查看激素分离面板
        buildSelfAndTarget(cmd, (p, s) -> {
            String tE2 = String.format(Locale.ROOT, "%.1f", p.getTotalE2());
            String inE2 = String.format(Locale.ROOT, "%.1f", p.getEndoE2());
            String exE2 = String.format(Locale.ROOT, "%.1f", p.getExoE2());

            String tP = String.format(Locale.ROOT, "%.1f", p.getTotalP());
            String inP = String.format(Locale.ROOT, "%.1f", p.getEndoP());
            String exP = String.format(Locale.ROOT, "%.1f", p.getExoP());

            String tT = String.format(Locale.ROOT, "%.1f", p.getTotalT());
            String inT = String.format(Locale.ROOT, "%.1f", p.getEndoT());
            String exT = String.format(Locale.ROOT, "%.1f", p.getExoT());

            String blocker = String.format(Locale.ROOT, "%.1f", p.getExoBlocker());
            String attr = String.format(Locale.ROOT, "%.1f", p.getAttractionScore());

            int mtf = p.getHrtMtfProgress();
            int ftm = p.getHrtFtmProgress();
            int atrophy = p.getVaginalAtrophy();

            s.sendSystemMessage(Component.literal("§e[激素浓度面板 (单位:pg/mL或ng/mL)] §7========="));
            s.sendSystemMessage(Component.literal("§d 雌二醇(E2): 总 §l" + tE2 + "§r §7(内:" + inE2 + " + 外:" + exE2 + ")"));
            s.sendSystemMessage(Component.literal("§b 孕酮(P):   总 §l" + tP + "§r §7(内:" + inP + " + 外:" + exP + ")"));
            s.sendSystemMessage(Component.literal("§c 睾酮(T):   总 §l" + tT + "§r §7(内:" + inT + " + 外:" + exT + ")"));
            s.sendSystemMessage(Component.literal("§8 阻断剂(Blocker): §l" + blocker + "§r"));
            s.sendSystemMessage(Component.literal("§6 当前散发吸引力: " + attr));
            s.sendSystemMessage(Component.literal("§a[HRT 变性与病理状态] §7========="));
            s.sendSystemMessage(Component.literal("§d 男转女(MTF) 进度: " + mtf + " Ticks"));
            s.sendSystemMessage(Component.literal("§b 女转男(FTM) 进度: " + ftm + " Ticks"));
            if (atrophy > 0) {
                s.sendSystemMessage(Component.literal("§4 缺乏雌激素导致的萎缩症: " + atrophy + " Ticks"));
            }
        });

        // 修改外源雌激素 (外源激素不会被Tick覆盖，只会自然代谢)
        cmd.then(literal("exo_e2").then(
            buildSetter("val", FloatArgumentType.floatArg(0f), FloatArgumentType::getFloat, Pregnant::setExoE2)
        ));

        // 修改外源孕酮
        cmd.then(literal("exo_p").then(
            buildSetter("val", FloatArgumentType.floatArg(0f), FloatArgumentType::getFloat, Pregnant::setExoP)
        ));

        // 修改外源睾酮
        cmd.then(literal("exo_t").then(
            buildSetter("val", FloatArgumentType.floatArg(0f), FloatArgumentType::getFloat, Pregnant::setExoT)
        ));

        // 修改激素阻断剂
        cmd.then(literal("exo_blocker").then(
            buildSetter("val", FloatArgumentType.floatArg(0f), FloatArgumentType::getFloat, Pregnant::setExoBlocker)
        ));

        // 修改 MTF 男转女进度
        cmd.then(literal("hrt_mtf").then(
            buildSetter("val", IntegerArgumentType.integer(0), IntegerArgumentType::getInteger, Pregnant::setHrtMtfProgress)
        ));

        // 修改 FTM 女转男进度
        cmd.then(literal("hrt_ftm").then(
            buildSetter("val", IntegerArgumentType.integer(0), IntegerArgumentType::getInteger, Pregnant::setHrtFtmProgress)
        ));

        // 修改 萎缩症进度
        cmd.then(literal("atrophy").then(
            buildSetter("val", IntegerArgumentType.integer(0), IntegerArgumentType::getInteger, Pregnant::setVaginalAtrophy)
        ));

        baseCmd.then(cmd);
    }

    private static void registerCorpusLuteumRupture(LiteralArgumentBuilder<CommandSourceStack> baseCmd) {
        LiteralArgumentBuilder<CommandSourceStack> cmd = literal("corpus_luteum_rupture");
        addHelp("corpus_luteum_rupture", "黄体破裂",
            "/jr corpus_luteum_rupture [target] §7- 查看状态",
            "/jr corpus_luteum_rupture trigger [target] §7- 手动触发破裂",
            "/jr corpus_luteum_rupture cure [target] §7- 治疗破裂",
            "/jr corpus_luteum_rupture time set <val> [target]",
            "/jr corpus_luteum_rupture severe set <true/false> [target] §7- 设定是否大血管破裂(重症)"
        );

        buildSelfAndTarget(cmd, (p, s) -> {
            int time = p.getCorpusLuteumRupture();
            boolean severe = p.isSevereCorpusLuteumRupture();
            if (time > 0) {
                String sevStr = severe ? "§c重症 (大血管破裂)" : "§e轻症";
                s.sendSystemMessage(Component.literal("§c[生理检查] §f黄体破裂: " + sevStr + " §f| 积血时间: " + time + " tick"));
            } else {
                s.sendSystemMessage(Component.literal("§a[生理检查] §f黄体完好 (无破裂内出血)"));
            }
        });

        cmd.then(literal("time").then(buildSetter("val", IntegerArgumentType.integer(0), IntegerArgumentType::getInteger, Pregnant::setCorpusLuteumRupture)));
        cmd.then(literal("severe").then(buildSetter("val", BoolArgumentType.bool(), BoolArgumentType::getBool, Pregnant::setSevereCorpusLuteumRupture)));

        LiteralArgumentBuilder<CommandSourceStack> triggerCmd = literal("trigger").requires(s -> JRUtil.hasPermissionLevel(s, 2));
        buildSelfAndTarget(triggerCmd, (p, s) -> {
            if (!p.ruptureCorpusLuteum("")) {
                s.sendSystemMessage(Component.literal("§e触发失败：目标可能并非处于黄体期，或者没有子宫，或已经处于破裂状态。"));
            }
        });
        cmd.then(triggerCmd);

        LiteralArgumentBuilder<CommandSourceStack> cureCmd = literal("cure").requires(s -> JRUtil.hasPermissionLevel(s, 2));
        buildSelfAndTarget(cureCmd, (p, s) -> {
            if (p.getCorpusLuteumRupture() > 0) {
                p.cureCorpusLuteumRupture();
            } else {
                s.sendSystemMessage(Component.literal("§a目标没有黄体破裂，无需治疗。"));
            }
        });
        cmd.then(cureCmd);

        baseCmd.then(cmd);
    }

    @SuppressWarnings("unused")
    private static void registerXRayScan(LiteralArgumentBuilder<CommandSourceStack> baseCmd) {
        LiteralArgumentBuilder<CommandSourceStack> cmd = literal("xray_scan");
        addHelp("xray_scan", "B超扫描",
            "/jr xray_scan uterus [target] §7- 打开B超扫描UI界面"
        );

        LiteralArgumentBuilder<CommandSourceStack> uterusCmd = literal("uterus");
        buildSelfAndTarget(uterusCmd, (p, s) -> {
            if (p.hasUterus() && s.getEntity() instanceof ServerPlayer serverPlayer) {
                ServerPlayNetworking.send(serverPlayer, new XRayScanScreenPayload(ScanType.UTERUS, ((Entity) p).getId()));
            }
        });
        cmd.then(uterusCmd);
        LiteralArgumentBuilder<CommandSourceStack> abdomenCmd = literal("abdomen");
        buildSelfAndTarget(abdomenCmd, (p, s) -> {
            if (s.getEntity() instanceof ServerPlayer serverPlayer) {
                ServerPlayNetworking.send(serverPlayer, new XRayScanScreenPayload(ScanType.ABDOMEN, ((Entity) p).getId()));
            }
        });
        cmd.then(abdomenCmd);
        baseCmd.then(cmd);
    }

    private static void registerLactation(LiteralArgumentBuilder<CommandSourceStack> baseCmd) {
        LiteralArgumentBuilder<CommandSourceStack> cmd = literal("lactation");

        // 1. 注册帮助信息
        addHelp("lactation", "泌乳系统",
            "/jr lactation [target] §7- 查看当前泌乳状态与储奶量",
            "/jr lactation extract <amount> [target] §7- 手动挤出指定量乳汁",
            "/jr lactation milk set <val> [target] §7- 设置当前奶量",
            "/jr lactation mastitis set <ticks> [target] §7- 设置乳腺炎病程",
            "/jr lactation stimulation set <ticks> [target] §7- 设置泌乳刺激度"
        );

        // 2. 基础查询命令 (/jr lactation [target])
        buildSelfAndTarget(cmd, (p, s) -> {
            String milk = String.format(Locale.ROOT, "%.1f", p.getMilk());
            String max = String.format(Locale.ROOT, "%.1f", p.getMaxMilk());
            int mastitis = p.getMastitis();
            int stim = p.getLactationStimulation();

            s.sendSystemMessage(Component.literal("§e[泌乳面板] §7===================="));
            s.sendSystemMessage(Component.literal("§f 当前储奶量: §b" + milk + " §f/ §3" + max));
            s.sendSystemMessage(Component.literal("§c 乳腺炎病程: " + mastitis + " tick"));
            s.sendSystemMessage(Component.literal("§d 泌乳刺激度: " + stim + " tick (一直吸一直有)"));
        });

        // 3. 属性 Setter
        // /jr lactation milk set <val> [target]
        cmd.then(literal("milk").then(
            buildSetter("val", FloatArgumentType.floatArg(0f), FloatArgumentType::getFloat, Pregnant::setMilk)
        ));

        // /jr lactation mastitis set <val> [target]
        cmd.then(literal("mastitis").then(
            buildSetter("val", IntegerArgumentType.integer(0), IntegerArgumentType::getInteger, Pregnant::setMastitis)
        ));

        // /jr lactation stimulation set <val> [target]
        cmd.then(literal("stimulation").then(
            buildSetter("val", IntegerArgumentType.integer(0), IntegerArgumentType::getInteger, Pregnant::setLactationStimulation)
        ));

        // 4. 执行动作：手动挤奶 (/jr lactation extract <amount> [target])
        LiteralArgumentBuilder<CommandSourceStack> extractCmd = literal("extract")
            .requires(s -> JRUtil.hasPermissionLevel(s, 2))
            .then(argument("amount", FloatArgumentType.floatArg(0.1f))
                .executes(ctx -> {
                    float amount = FloatArgumentType.getFloat(ctx, "amount");
                    return run(ctx, null, (p, s) -> {
                        float extracted = p.extractMilk(amount);
                        if (extracted > 0) {
                            s.sendSystemMessage(Component.literal("§a成功挤出了 " + String.format(Locale.ROOT, "%.1f", extracted) + " ml乳汁！感觉一阵轻松..."));
                        } else {
                            s.sendSystemMessage(Component.literal("§c一滴也没有了..."));
                        }
                    });
                })
                .then(argument("target", EntityArgument.entity())
                    .executes(ctx -> {
                        float amount = FloatArgumentType.getFloat(ctx, "amount");
                        return run(ctx, "target", (p, s) -> {
                            float extracted = p.extractMilk(amount);
                            if (extracted > 0) {
                                s.sendSystemMessage(Component.literal("§a成功从目标身上挤出了 " + String.format(Locale.ROOT, "%.1f", extracted) + " ml乳汁！"));
                            } else {
                                s.sendSystemMessage(Component.literal("§c目标一滴也没有了..."));
                            }
                        });
                    })
                )
            );
        cmd.then(extractCmd);

        // 挂载到主命令
        baseCmd.then(cmd);
    }

    // ====================================================
    // 甲沟炎系统 (Paronychia)
    // ====================================================
    private static void registerParonychia(LiteralArgumentBuilder<CommandSourceStack> baseCmd) {
        LiteralArgumentBuilder<CommandSourceStack> cmd = literal("paronychia");
        addHelp("paronychia", "甲沟炎系统",
            "/jr paronychia [target] §7- 查看当前感染状态",
            "/jr paronychia set time <ticks> [target] §7- 设置感染病程",
            "/jr paronychia bump [cause] [target] §7- 🔥 手动触发\"磕到\"甲沟炎",
            "/jr paronychia drain [target] §7- 🔪 切开引流 (减少50%病程)",
            "/jr paronychia nail_remove [target] §7- 🏥 拔甲手术 (彻底清除感染)",
            "/jr paronychia nail set <true/false> [target] §7- 设置趾甲是否已移除",
            "/jr paronychia nail regrow set <ticks> [target] §7- 设置趾甲再生剩余时间",
            "/jr paronychia infect <probability> [target] §7- 🦠 尝试以指定概率触发感染"
        );

        // 1. 综合状态查询 (/jr paronychia [target])
        buildSelfAndTarget(cmd, (p, s) -> {
            int time = p.getParonychia();
            boolean nailRemoved = p.isNailRemoved();
            int regrow = p.getNailRegrowTime();
            int bumpChance = p.getParonychiaBumpChance();

            String stageStr;
            if (time <= 0) {
                stageStr = "§a健康 (无甲沟炎)";
            } else if (time < Pregnant.PARONYCHIA_STAGE_1) {
                stageStr = "§e第一阶段：红肿期";
            } else if (time < Pregnant.PARONYCHIA_STAGE_2) {
                stageStr = "§6第二阶段：化脓期";
            } else if (time < Pregnant.PARONYCHIA_STAGE_3) {
                stageStr = "§c第三阶段：严重感染";
            } else if (time < Pregnant.PARONYCHIA_STAGE_4) {
                stageStr = "§4第四阶段：危险期";
            } else {
                stageStr = "§4第四阶段：危险期 (败血症风险！)";
            }

            String days = String.format(Locale.ROOT, "%.1f", time / (20.0 * 60.0 * 20.0));

            s.sendSystemMessage(Component.literal("§e[甲沟炎面板] §7===================="));
            s.sendSystemMessage(Component.literal("§f 感染严重度: " + stageStr));
            s.sendSystemMessage(Component.literal("§f 病程计时: §b" + time + " ticks §7(约" + days + "天)"));
            if (bumpChance > 0) {
                s.sendSystemMessage(Component.literal("§f 🔥磕到概率: §c1/" + bumpChance + " §7(每次受击)"));
            }
            if (nailRemoved) {
                String regrowDays = String.format(Locale.ROOT, "%.1f", regrow / (20.0 * 60.0 * 20.0));
                s.sendSystemMessage(Component.literal("§f 趾甲状态: §4已脱落 §7(再生剩余: " + regrow + " ticks / 约" + regrowDays + "天)"));
            } else {
                s.sendSystemMessage(Component.literal("§f 趾甲状态: §a完好"));
            }
        });

        // 2. /jr paronychia set <ticks> [target]
        cmd.then(
            buildSetter("time", IntegerArgumentType.integer(0), IntegerArgumentType::getInteger, Pregnant::setParonychia)
        );

        // 3. /jr paronychia bump [cause] [target] — 🔥 戏剧性触发
        LiteralArgumentBuilder<CommandSourceStack> bumpCmd = literal("bump")
            .requires(s -> JRUtil.hasPermissionLevel(s, 2))
            .executes(ctx -> run(ctx, null, (p, _) -> p.triggerParonychiaBump("命令触发")))
            .then(argument("cause", StringArgumentType.greedyString())
                .executes(ctx -> {
                    String cause = StringArgumentType.getString(ctx, "cause");
                    return run(ctx, null, (p, _) -> p.triggerParonychiaBump(cause));
                })
                .then(argument("target", EntityArgument.entity())
                    .executes(ctx -> {
                        String cause = StringArgumentType.getString(ctx, "cause");
                        return run(ctx, "target", (p, _) -> p.triggerParonychiaBump(cause));
                    })
                )
            )
            .then(argument("target", EntityArgument.entity())
                .executes(ctx -> run(ctx, "target", (p, _) -> p.triggerParonychiaBump("命令触发")))
            );
        cmd.then(bumpCmd);

        // 4. /jr paronychia drain [target] — 🔪 切开引流
        LiteralArgumentBuilder<CommandSourceStack> drainCmd = literal("drain").requires(s -> JRUtil.hasPermissionLevel(s, 2));
        buildSelfAndTarget(drainCmd, (p, s) -> {
            if (p.getParonychia() <= 0) {
                s.sendSystemMessage(Component.literal("§e目标没有甲沟炎，无需引流。"));
            } else {
                p.drainParonychiaAbscess();
                int remaining = p.getParonychia();
                String days = String.format(Locale.ROOT, "%.1f", remaining / (20.0 * 60.0 * 20.0));
                s.sendSystemMessage(Component.literal("§e已执行切开引流，剩余病程约" + days + "天。"));
            }
        });
        cmd.then(drainCmd);

        // 5. /jr paronychia nail_remove [target] — 🏥 拔甲手术
        LiteralArgumentBuilder<CommandSourceStack> nailRemoveCmd = literal("nail_remove").requires(s -> JRUtil.hasPermissionLevel(s, 2));
        buildSelfAndTarget(nailRemoveCmd, (p, s) -> {
            if (p.getParonychia() <= 0 && !p.isNailRemoved()) {
                s.sendSystemMessage(Component.literal("§e目标不需要拔甲（既无甲沟炎，趾甲也完好）。"));
            } else {
                p.removeNail();
                s.sendSystemMessage(Component.literal("§e已执行拔甲手术，感染已清除。趾甲将在约7天后重新长出。"));
            }
        });
        cmd.then(nailRemoveCmd);

        // 6. /jr paronychia nail set <true/false> [target]
        //    /jr paronychia nail regrow set <ticks> [target]
        LiteralArgumentBuilder<CommandSourceStack> nailCmd = literal("nail");
        nailCmd.then(
            buildSetter("removed", BoolArgumentType.bool(), BoolArgumentType::getBool, Pregnant::setNailRemoved)
        );
        nailCmd.then(literal("regrow").then(
            buildSetter("ticks", IntegerArgumentType.integer(0), IntegerArgumentType::getInteger, Pregnant::setNailRegrowTime)
        ));
        cmd.then(nailCmd);

        // 7. /jr paronychia infect <probability> [target] — 🦠 尝试感染
        LiteralArgumentBuilder<CommandSourceStack> infectCmd = literal("infect")
            .requires(s -> JRUtil.hasPermissionLevel(s, 2))
            .then(argument("probability", FloatArgumentType.floatArg(0f, 1f))
                .executes(ctx -> {
                    float prob = FloatArgumentType.getFloat(ctx, "probability");
                    return run(ctx, null, (p, s) -> {
                        p.tryInfectParonychia(prob);
                        if (p.getParonychia() > 0) {
                            s.sendSystemMessage(Component.literal("§c目标感染了甲沟炎！"));
                        } else {
                            s.sendSystemMessage(Component.literal("§a运气不错，目标没有感染（概率: " + prob + "）。"));
                        }
                    });
                })
                .then(argument("target", EntityArgument.entity())
                    .executes(ctx -> {
                        float prob = FloatArgumentType.getFloat(ctx, "probability");
                        return run(ctx, "target", (p, s) -> {
                            p.tryInfectParonychia(prob);
                            if (p.getParonychia() > 0) {
                                s.sendSystemMessage(Component.literal("§c目标感染了甲沟炎！"));
                            } else {
                                s.sendSystemMessage(Component.literal("§a运气不错，目标没有感染（概率: " + prob + "）。"));
                            }
                        });
                    })
                )
            );
        cmd.then(infectCmd);

        // 挂载到主命令
        baseCmd.then(cmd);
    }

    // ====================================================
    // 可视化身体数值面板 (/jr ui [target] 与 /jr edit [target])
    // ====================================================
    private static void registerUi(LiteralArgumentBuilder<CommandSourceStack> baseCmd) {
        addHelp("ui", "可视化身体数值面板",
            "/jr ui [target] §7- 打开身体数值查看/编辑界面（管理员可直接编辑并指定目标）",
            "/jr edit [target] §7- 同 /jr ui，快速打开可视化编辑界面"
        );

        baseCmd.then(buildUiCommand("ui"));
        baseCmd.then(buildUiCommand("edit"));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> buildUiCommand(String literalName) {
        return literal(literalName)
            .executes(ctx -> {
                ServerPlayer player = ctx.getSource().getPlayer();
                if (player != null) {
                    BodyStatsController.sendSnapshot(player, player, true);
                    return 1;
                } else {
                    ctx.getSource().sendSystemMessage(Component.literal("§c仅玩家可打开可视化面板。"));
                    return 0;
                }
            })
            .then(argument("target", EntityArgument.entity())
                .requires(s -> JRUtil.hasPermissionLevel(s, 2) || PermissionUtil.has(s, "command.justarod"))
                .executes(ctx -> {
                    ServerPlayer player = ctx.getSource().getPlayer();
                    if (player != null) {
                        Entity target = EntityArgument.getEntity(ctx, "target");
                        return BodyStatsController.sendSnapshot(player, target, true) ? 1 : 0;
                    } else {
                        ctx.getSource().sendSystemMessage(Component.literal("§c仅玩家可打开可视化面板。"));
                        return 0;
                    }
                })
            );
    }
}
