package org.cneko.justarod.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.cneko.justarod.entity.BDSMable;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

public class BDSMCommand {
    public static void init() {
        CommandRegistrationCallback.EVENT.register((dispatcher, _, _) -> {
            dispatcher.register(literal("bdsm")
                .then(literal("ballmouth")
                    .executes(context -> {
                        Entity entity = context.getSource().getEntity();
                        if (entity instanceof BDSMable bdsm && entity instanceof Player player) {
                            player.sendSystemMessage(Component.literal("§a口球剩余时间：" + (bdsm.getBallMouth() / 20) + "秒~"));
                        }
                        return 1;
                    })
                    .then(argument("target", EntityArgument.entity())
                        .executes(context -> {
                            var source = context.getSource();
                            Entity target = EntityArgument.getEntity(context, "target");
                            if (target instanceof BDSMable bdsm) {
                                source.sendSystemMessage(Component.literal("§a对方口球剩余时间：" + (bdsm.getBallMouth() / 20) + "秒~"));
                            }
                            return 1;
                        })
                    )
                    .then(literal("set")
                        .then(argument("time", IntegerArgumentType.integer())
                            .executes(context -> {
                                Entity source = context.getSource().getEntity();
                                if (source instanceof BDSMable bdsm) {
                                    int time = IntegerArgumentType.getInteger(context, "time");
                                    bdsm.setBallMouth(time);
                                }
                                return 1;
                            })
                            .then(argument("target", EntityArgument.entity())
                                .executes(context -> {
                                    Entity target = EntityArgument.getEntity(context, "target");
                                    if (target instanceof BDSMable bdsm) {
                                        int time = IntegerArgumentType.getInteger(context, "time");
                                        bdsm.setBallMouth(time);
                                    }
                                    return 1;
                                })
                            )
                        )
                    )
                )
                .then(literal("ElectricShock")
                    .executes(context -> {
                        Entity source = context.getSource().getEntity();
                        if (source instanceof BDSMable bdsm && source instanceof Player player) {
                            player.sendSystemMessage(Component.literal("§a电击剩余时间：" + (bdsm.getElectricShock() / 20) + "秒~"));
                        }
                        return 1;
                    })
                    .then(argument("target", EntityArgument.entity())
                        .executes(context -> {
                            Entity target = EntityArgument.getEntity(context, "target");
                            if (target instanceof BDSMable bdsm && target instanceof Player player) {
                                player.sendSystemMessage(Component.literal("§a电击剩余时间：" + (bdsm.getElectricShock() / 20) + "秒~"));
                            }
                            return 1;
                        })
                    )
                    .then(literal("set")
                        .then(argument("time", IntegerArgumentType.integer())
                            .executes(context -> {
                                Entity source = context.getSource().getEntity();
                                if (source instanceof BDSMable bdsm) {
                                    int time = IntegerArgumentType.getInteger(context, "time");
                                    bdsm.setElectricShock(time);
                                }
                                return 1;
                            })
                            .then(argument("target", EntityArgument.entity())
                                .executes(context -> {
                                    Entity target = EntityArgument.getEntity(context, "target");
                                    if (target instanceof BDSMable bdsm) {
                                        int time = IntegerArgumentType.getInteger(context, "time");
                                        bdsm.setElectricShock(time);
                                    }
                                    return 1;
                                })
                            )
                        )
                    )
                )
                .then(literal("bundled")
                    .executes(context -> {
                        Entity source = context.getSource().getEntity();
                        if (source instanceof BDSMable bdsm && source instanceof Player player) {
                            player.sendSystemMessage(Component.literal("§a捆绑剩余时间：" + (bdsm.getBundled() / 20) + "秒~"));
                        }
                        return 1;
                    })
                    .then(argument("target", EntityArgument.entity())
                        .executes(context -> {
                            Entity target = EntityArgument.getEntity(context, "target");
                            if (target instanceof BDSMable bdsm && target instanceof Player player) {
                                player.sendSystemMessage(Component.literal("§a捆绑剩余时间：" + (bdsm.getBundled() / 20) + "秒~"));
                            }
                            return 1;
                        })
                    )
                    .then(literal("set")
                        .then(argument("time", IntegerArgumentType.integer())
                            .executes(context -> {
                                Entity source = context.getSource().getEntity();
                                if (source instanceof BDSMable bdsm) {
                                    int time = IntegerArgumentType.getInteger(context, "time");
                                    bdsm.setBundled(time);
                                }
                                return 1;
                            })
                            .then(argument("target", EntityArgument.entity())
                                .executes(context -> {
                                    Entity target = EntityArgument.getEntity(context, "target");
                                    if (target instanceof BDSMable bdsm) {
                                        int time = IntegerArgumentType.getInteger(context, "time");
                                        bdsm.setBundled(time);
                                    }
                                    return 1;
                                })
                            )
                        )
                    )
                )
                .then(literal("EyePatch")
                    .executes(context -> {
                        Entity entity = context.getSource().getEntity();
                        if (entity instanceof BDSMable bdsm && entity instanceof Player player) {
                            player.sendSystemMessage(Component.literal("§a眼罩剩余时间：" + (bdsm.getEyePatch() / 20) + "秒~"));
                        }
                        return 1;
                    })
                    .then(argument("target", EntityArgument.entity())
                        .executes(context -> {
                            Entity target = EntityArgument.getEntity(context, "target");
                            if (target instanceof BDSMable bdsm && target instanceof Player player) {
                                player.sendSystemMessage(Component.literal("§a眼罩剩余时间：" + (bdsm.getEyePatch() / 20) + "秒~"));
                            }
                            return 1;
                        })
                    )
                    .then(literal("set")
                        .then(argument("time", IntegerArgumentType.integer())
                            .executes(context -> {
                                Entity source = context.getSource().getEntity();
                                if (source instanceof BDSMable bdsm) {
                                    int time = IntegerArgumentType.getInteger(context, "time");
                                    bdsm.setEyePatch(time);
                                }
                                return 1;
                            })
                            .then(argument("target", EntityArgument.entity())
                                .executes(context -> {
                                    Entity target = EntityArgument.getEntity(context, "target");
                                    if (target instanceof BDSMable bdsm) {
                                        int time = IntegerArgumentType.getInteger(context, "time");
                                        bdsm.setEyePatch(time);
                                    }
                                    return 1;
                                })
                            )
                        )
                    )
                )
                .then(literal("earplug")
                    .executes(context -> {
                        Entity entity = context.getSource().getEntity();
                        if (entity instanceof BDSMable bdsm && entity instanceof Player player) {
                            player.sendSystemMessage(Component.literal("§a耳塞剩余时间：" + (bdsm.getEarplug() / 20) + "秒~"));
                        }
                        return 1;
                    })
                    .then(argument("target", EntityArgument.entity())
                        .executes(context -> {
                            Entity target = EntityArgument.getEntity(context, "target");
                            if (target instanceof BDSMable bdsm && target instanceof Player player) {
                                player.sendSystemMessage(Component.literal("§a耳塞剩余时间：" + (bdsm.getEarplug() / 20) + "秒~"));
                            }
                            return 1;
                        })
                    )
                    .then(literal("set")
                        .then(argument("time", IntegerArgumentType.integer())
                            .executes(context -> {
                                Entity source = context.getSource().getEntity();
                                if (source instanceof BDSMable bdsm) {
                                    int time = IntegerArgumentType.getInteger(context, "time");
                                    bdsm.setEarplug(time);
                                }
                                return 1;
                            })
                            .then(argument("target", EntityArgument.entity())
                                .executes(context -> {
                                    Entity target = EntityArgument.getEntity(context, "target");
                                    if (target instanceof BDSMable bdsm) {
                                        int time = IntegerArgumentType.getInteger(context, "time");
                                        bdsm.setEarplug(time);
                                    }
                                    return 1;
                                })
                            )
                        )
                    )
                )
                .then(literal("handcuffed")
                    .executes(context -> {
                        Entity entity = context.getSource().getEntity();
                        if (entity instanceof BDSMable bdsm && entity instanceof Player player) {
                            player.sendSystemMessage(Component.literal("§a手铐剩余时间：" + (bdsm.getHandcuffed() / 20) + "秒~"));
                        }
                        return 1;
                    })
                    .then(argument("target", EntityArgument.entity())
                        .executes(context -> {
                            Entity target = EntityArgument.getEntity(context, "target");
                            if (target instanceof BDSMable bdsm && target instanceof Player player) {
                                player.sendSystemMessage(Component.literal("§a手铐剩余时间：" + (bdsm.getHandcuffed() / 20) + "秒~"));
                            }
                            return 1;
                        })
                    )
                    .then(literal("set")
                        .then(argument("time", IntegerArgumentType.integer())
                            .executes(context -> {
                                Entity source = context.getSource().getEntity();
                                if (source instanceof BDSMable bdsm) {
                                    int time = IntegerArgumentType.getInteger(context, "time");
                                    bdsm.setHandcuffed(time);
                                }
                                return 1;
                            })
                            .then(argument("target", EntityArgument.entity())
                                .executes(context -> {
                                    Entity target = EntityArgument.getEntity(context, "target");
                                    if (target instanceof BDSMable bdsm) {
                                        int time = IntegerArgumentType.getInteger(context, "time");
                                        bdsm.setHandcuffed(time);
                                    }
                                    return 1;
                                })
                            )
                        )
                    )
                )
                .then(literal("shackled")
                    .executes(context -> {
                        Entity entity = context.getSource().getEntity();
                        if (entity instanceof BDSMable bdsm && entity instanceof Player player) {
                            player.sendSystemMessage(Component.literal("§a脚镣剩余时间：" + (bdsm.getShackled() / 20) + "秒~"));
                        }
                        return 1;
                    })
                    .then(argument("target", EntityArgument.entity())
                        .executes(context -> {
                            Entity target = EntityArgument.getEntity(context, "target");
                            if (target instanceof BDSMable bdsm && target instanceof Player player) {
                                player.sendSystemMessage(Component.literal("§a脚镣剩余时间：" + (bdsm.getShackled() / 20) + "秒~"));
                            }
                            return 1;
                        })
                    )
                    .then(literal("set")
                        .then(argument("time", IntegerArgumentType.integer())
                            .executes(context -> {
                                Entity source = context.getSource().getEntity();
                                if (source instanceof BDSMable bdsm) {
                                    int time = IntegerArgumentType.getInteger(context, "time");
                                    bdsm.setShackled(time);
                                }
                                return 1;
                            })
                            .then(argument("target", EntityArgument.entity())
                                .executes(context -> {
                                    Entity target = EntityArgument.getEntity(context, "target");
                                    if (target instanceof BDSMable bdsm) {
                                        int time = IntegerArgumentType.getInteger(context, "time");
                                        bdsm.setShackled(time);
                                    }
                                    return 1;
                                })
                            )
                        )
                    )
                )
                .then(literal("noMatingPlz")
                    .executes(context -> {
                        Entity entity = context.getSource().getEntity();
                        if (entity instanceof BDSMable bdsm && entity instanceof Player player) {
                            player.sendSystemMessage(Component.literal("§a禁交剩余时间：" + (bdsm.getNoMatingPlz() / 20) + "秒~"));
                        }
                        return 1;
                    })
                    .then(argument("target", EntityArgument.entity())
                        .executes(context -> {
                            Entity target = EntityArgument.getEntity(context, "target");
                            if (target instanceof BDSMable bdsm) {
                                context.getSource().sendSystemMessage(Component.literal("§a对方禁交剩余时间：" + (bdsm.getNoMatingPlz() / 20) + "秒~"));
                            }
                            return 1;
                        })
                    )
                    .then(literal("set")
                        .then(argument("time", IntegerArgumentType.integer())
                            .executes(context -> {
                                Entity source = context.getSource().getEntity();
                                if (source instanceof BDSMable bdsm && source instanceof Player player) {
                                    int time = IntegerArgumentType.getInteger(context, "time");
                                    bdsm.setNoMatingPlz(time);
                                    player.sendSystemMessage(Component.literal("§a已设置禁交时间：" + (time / 20) + "秒~"));
                                }
                                return 1;
                            })
                            .then(argument("target", EntityArgument.entity())
                                .executes(context -> {
                                    Entity target = EntityArgument.getEntity(context, "target");
                                    if (target instanceof BDSMable bdsm) {
                                        int time = IntegerArgumentType.getInteger(context, "time");
                                        bdsm.setNoMatingPlz(time);
                                        context.getSource().sendSystemMessage(Component.literal("§a已为目标设置禁交时间：" + (time / 20) + "秒~"));
                                    }
                                    return 1;
                                })
                            )
                        )
                    )
                )
            );
        });
    }
}
