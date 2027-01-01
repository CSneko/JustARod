package org.cneko.justarod.item.medical;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import net.minecraft.world.entity.monster.skeleton.WitherSkeleton;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.item.component.TooltipDisplay;
import org.cneko.justarod.JREnchantments;
import org.cneko.justarod.JRIds;
import org.cneko.justarod.JRUtil;
import org.cneko.justarod.effect.JREffects;
import org.cneko.justarod.entity.Pregnant;
import org.cneko.justarod.item.JRItems;
import org.cneko.toneko.common.mod.util.TickTaskQueue;

import java.util.Objects;
import java.util.function.Consumer;

// 继承自 MedicalItem
public class ScalpelItem extends MedicalItem {

    public ScalpelItem(Properties properties) {
        super(JRIds.itemProps("scalpel").stacksTo(1).durability(4));
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            Item.TooltipContext context,
            TooltipDisplay display,
            Consumer<Component> adder,
            TooltipFlag type
    ) {
        super.appendHoverText(stack, context, display, adder, type);
        if (JRUtil.containsEnchantment(stack, JREnchantments.HYSTERECTOMY)) {
            adder.accept(Component.literal("§c使用它可进行子宫切除"));
            adder.accept(Component.literal("§c此操作会永久切除子宫，请谨慎使用！"));
        } else if (JRUtil.containsEnchantment(stack, JREnchantments.UTERUS_INSTALLATION)) {
            adder.accept(Component.literal("§a使用它可以安装子宫"));
        } else if (JRUtil.containsEnchantment(stack, JREnchantments.MASTECTOMY)) {
            adder.accept(Component.literal("§c使用它可以进行乳房切除"));
        } else if (JRUtil.containsEnchantment(stack, JREnchantments.ORCHIECTOMY)) {
            adder.accept(Component.literal("§a想练此功，必先自宫"));
        } else if (JRUtil.containsEnchantment(stack, JREnchantments.AMPUTATING)) {
            adder.accept(Component.literal("§c使用它可以进行截肢"));
            adder.accept(Component.literal("§d嗯... 你应该不是病娇吧？"));
        } else if (JRUtil.containsEnchantment(stack, JREnchantments.BEHEADING)) {
            adder.accept(Component.literal("§c使用它可以进行斩首"));
            adder.accept(Component.literal("§d这样做的话... 嗯... 小心点哦~"));
        } else if (JRUtil.containsEnchantment(stack, JREnchantments.HEMORRHOIDECTOMY)) {
            adder.accept(Component.literal("§c使用它可进行痔疮切除术"));
            adder.accept(Component.literal("§7彻底解决难言之隐"));
        } else if (JRUtil.containsEnchantment(stack, JREnchantments.HYMENOTOMY)) {
            adder.accept(Component.literal("§c使用它可进行处女膜切开术"));
            adder.accept(Component.literal("§a用来切除闭锁问题"));
            adder.accept(Component.literal("§7当然你也可以选择放弃处的身份"));
        } else if (JRUtil.containsEnchantment(stack, JREnchantments.LAPAROSCOPY)) {
            adder.accept(Component.literal("§c使用它可进行腹腔镜微创手术"));
            adder.accept(Component.literal("§a用于修补黄体破裂及清理腹腔积血"));
        } else if (JRUtil.containsEnchantment(stack, JREnchantments.CATARACT_SURGERY)) {
            adder.accept(Component.literal("§c使用它可进行白内障手术（晶状体置换）"));
            adder.accept(Component.literal("§a撕开浑浊的晶状体，换上一片崭新的人工晶体"));
        }
    }

    /**
     * 检查手术刀是否可用的所有先决条件
     */
    @Override
    public boolean canApply(Player user, LivingEntity target, ItemStack stack, InteractionHand hand) {
        // 通用检查：物品损坏或目标必须存活
        if (stack.getDamageValue() >= stack.getMaxDamage()) return false; // 物品损坏
        if (target.isDeadOrDying() || !target.isAlive()) return false;

        // 如果是斩首，允许对任何存活的实体使用（不必实现 Pregnant）
        if (JRUtil.containsEnchantment(stack, JREnchantments.BEHEADING)) {
            return true;
        }

        // 其余手术仍要求目标实现 Pregnant 接口
        if (!(target instanceof Pregnant p)) return false; // 目标必须是实现了Pregnant接口

        // 根据附魔检查特定条件
        if (JRUtil.containsEnchantment(stack, JREnchantments.HYSTERECTOMY)) {
            return p.hasUterus(); // 目标尚未切除子宫
        } else if (JRUtil.containsEnchantment(stack, JREnchantments.UTERUS_INSTALLATION)) {
            ItemStack offhandStack = user.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
            return !p.hasUterus() && offhandStack.is(JRItems.UTERUS); // 目标需要安装，且使用者副手持有子宫
        } else if (JRUtil.containsEnchantment(stack, JREnchantments.ARTIFICIAL_ABORTION)) {
            return p.getPregnant() > 0 && p.isFemale();
        } else if (JRUtil.containsEnchantment(stack, JREnchantments.MASTECTOMY)) {
            return p.isFemale();
        } else if (JRUtil.containsEnchantment(stack, JREnchantments.ORCHIECTOMY)) {
            return p.isMale() && !p.isOrchiectomy();
        } else if (JRUtil.containsEnchantment(stack, JREnchantments.AMPUTATING)) {
            return !p.isAmputated();
        } else if (JRUtil.containsEnchantment(stack, JREnchantments.HEMORRHOIDECTOMY)) {
            return p.getHemorrhoids() > 0;
        } else if (JRUtil.containsEnchantment(stack, JREnchantments.HYMENOTOMY)) {
            return p.isImperforateHymen() || p.hasHymen();
        } else if (JRUtil.containsEnchantment(stack, JREnchantments.LAPAROSCOPY)) {
            return p.getCorpusLuteumRupture() > 0;
        } else if (JRUtil.containsEnchantment(stack, JREnchantments.CATARACT_SURGERY)) {
            return p.getCataract() > 0;
        }

        return false; // 没有对应附魔，无法使用
    }

    /**
     * 根据失败的条件提供具体消息
     */
    @Override
    public Component getFailureMessage(Player user, LivingEntity target, ItemStack stack) {
        if (stack.getDamageValue() >= stack.getMaxDamage()) return Component.literal("§c手术刀已损坏！");
        if (!(target instanceof Pregnant) && !JRUtil.containsEnchantment(stack, JREnchantments.BEHEADING)) {
            return Component.literal("§c只能对可进行此手术的玩家使用！");
        }
        if (target instanceof Pregnant p) {
            if (JRUtil.containsEnchantment(stack, JREnchantments.HYSTERECTOMY)) {
                if (!p.hasUterus()) {
                    return Objects.equals(user, target) ? Component.literal("§c你已经切除过了！") : Component.literal("§c对方已经切除过了！");
                }
            } else if (JRUtil.containsEnchantment(stack, JREnchantments.UTERUS_INSTALLATION)) {
                if (p.hasUterus()) {
                    return Objects.equals(user, target) ? Component.literal("§c你不需要安装子宫！") : Component.literal("§c对方不需要安装子宫！");
                }
                ItemStack offhandStack = user.getItemInHand(InteractionHand.OFF_HAND);
                if (!offhandStack.is(JRItems.UTERUS)) return Component.literal("§c你的副手必须持有子宫才能执行此操作！");
            } else if (JRUtil.containsEnchantment(stack, JREnchantments.ARTIFICIAL_ABORTION)) {
                return Objects.equals(user, target) ? Component.literal("§c你没有怀孕！") : Component.literal("§c对方没有怀孕");
            } else if (JRUtil.containsEnchantment(stack, JREnchantments.ORCHIECTOMY)) {
                if (p.isOrchiectomy()) {
                    return Objects.equals(user, target) ? Component.literal("§c你已经切除过了！") : Component.literal("§c对方已经切除过了！");
                }
            } else if (JRUtil.containsEnchantment(stack, JREnchantments.AMPUTATING)) {
                if (p.isAmputated()) {
                    return Objects.equals(user, target) ? Component.literal("§c你已经截肢过了！") : Component.literal("§c对方已经截肢过了！");
                }
            } else if (JRUtil.containsEnchantment(stack, JREnchantments.HEMORRHOIDECTOMY)) {
                return Objects.equals(user, target) ? Component.literal("§c你没有痔疮！") : Component.literal("§c对方没有痔疮！");
            } else if (JRUtil.containsEnchantment(stack, JREnchantments.HYMENOTOMY)) {
                if (!p.isImperforateHymen() && !p.hasHymen()) {
                    return Objects.equals(user, target) ? Component.literal("§c你没有处女膜！") : Component.literal("§c对方没有处女膜！");
                }
            } else if (JRUtil.containsEnchantment(stack, JREnchantments.LAPAROSCOPY)) {
                return Objects.equals(user, target)
                        ? Component.literal("§c你没有发生黄体破裂或腹腔内出血，无需进行此手术！")
                        : Component.literal("§c对方未发生腹腔内出血，无需进行此手术！");
            } else if (JRUtil.containsEnchantment(stack, JREnchantments.CATARACT_SURGERY)) {
                return Objects.equals(user, target)
                        ? Component.literal("§c你的眼睛还清澈得很，不需要换晶状体！")
                        : Component.literal("§c对方没有白内障，无需进行此手术！");
            }
        }

        return Component.literal("§c不满足使用条件。"); // 默认失败消息
    }

    /**
     * 执行核心效果：改变状态、造成伤害、应用效果等
     */
    @Override
    public void applyEffect(Player user, LivingEntity target, ItemStack stack, InteractionHand hand) {
        // 先处理斩首
        if (JRUtil.containsEnchantment(stack, JREnchantments.BEHEADING)) {
            if (target.isDeadOrDying() || !target.isAlive()) return;
            if (target instanceof Player targetPlayer) {
                target.hurt(target.level().damageSources().generic(), 1000f);
                if (target.getRandom().nextBoolean()) {
                    ItemStack head = Items.PLAYER_HEAD.getDefaultInstance();
                    head.set(DataComponents.PROFILE, ResolvableProfile.createResolved(targetPlayer.getGameProfile()));
                    JRUtil.spawnItemAtLocation(target, head);
                } else {
                    JRUtil.spawnItemAtLocation(target, Items.BONE.getDefaultInstance());
                }
            } else {
                if (target instanceof WitherSkeleton) {
                    JRUtil.spawnItemAtLocation(target, Items.WITHER_SKELETON_SKULL.getDefaultInstance());
                } else if (target instanceof Skeleton) {
                    JRUtil.spawnItemAtLocation(target, Items.SKELETON_SKULL.getDefaultInstance());
                } else if (target instanceof Zombie) {
                    JRUtil.spawnItemAtLocation(target, Items.ZOMBIE_HEAD.getDefaultInstance());
                } else if (target instanceof Creeper) {
                    JRUtil.spawnItemAtLocation(target, Items.CREEPER_HEAD.getDefaultInstance());
                } else if (target instanceof EnderDragon) {
                    JRUtil.spawnItemAtLocation(target, Items.DRAGON_HEAD.getDefaultInstance());
                }
                target.hurt(target.level().damageSources().generic(), 1000f);
            }
            return;
        }

        // 目标必须实现 Pregnant 接口
        if (!(target instanceof Pregnant p)) return;

        // 通用效果：扣血和状态效果
        target.hurt(target.level().damageSources().generic(), 10f);
        target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 600, 1));
        target.addEffect(new MobEffectInstance(MobEffects.MINING_FATIGUE, 600, 1));
        target.addEffect(new MobEffectInstance(JREffects.FAINT_EFFECT, 300, 1));

        // 根据附魔执行特定效果
        if (JRUtil.containsEnchantment(stack, JREnchantments.HYSTERECTOMY)) {
            p.setHasUterus(false);
            JRUtil.spawnItemAtLocation(target, new ItemStack(JRItems.UTERUS));
        } else if (JRUtil.containsEnchantment(stack, JREnchantments.UTERUS_INSTALLATION)) {
            p.setHasUterus(true);
            ItemStack offhandStack = user.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
            if (offhandStack.is(JRItems.UTERUS)) {
                offhandStack.shrink(1);
            }
        } else if (JRUtil.containsEnchantment(stack, JREnchantments.ARTIFICIAL_ABORTION)) {
            int pre = p.getPregnant();
            if (pre > 20 * 60 * 20 * 5) {
                TickTaskQueue task = new TickTaskQueue();
                target.hurt(target.level().damageSources().generic(), 2f);
                for (int i = 1; i <= 10; i++) {
                    task.addTask(20 * i, () -> {
                        if (!target.isDeadOrDying()) {
                            target.hurt(target.level().damageSources().generic(), 2f);
                        }
                    });
                }
                if (target.getRandom().nextInt(5) == 0) {
                    p.setSterilization(true);
                    // 修复：原写法 addEffect(CONFUSION, 0, 20*15) 会被解析成"时长0、等级300"，
                    // 且依赖的 rod.addEffect 扩展在 mojmap 迁移后无法解析；改用标准 MobEffectInstance
                    target.addEffect(new MobEffectInstance(
                            MobEffects.NAUSEA, 20 * 15, 0
                    ));
                    String complicationMsg = "§c并发症！手术对你造成了永久性损伤！";
                    if (!Objects.equals(user, target)) {
                        user.sendSystemMessage(Component.literal("§e并发症发生了..."));
                    }
                    if (target instanceof Player targetPlayer) {
                        targetPlayer.sendSystemMessage(Component.literal(complicationMsg));
                    }
                }
            }
            p.setPregnant(0);
            JRUtil.spawnItemAtLocation(target, JRItems.MOLE.getDefaultInstance());
        } else if (JRUtil.containsEnchantment(stack, JREnchantments.MASTECTOMY)) {
            p.setBreastCancer(0);
            JRUtil.spawnItemAtLocation(target, Items.CHICKEN.getDefaultInstance());
        } else if (JRUtil.containsEnchantment(stack, JREnchantments.ORCHIECTOMY)) {
            p.setOrchiectomy(true);
            ItemStack eggs = Items.EGG.getDefaultInstance();
            eggs.setCount(2);
            JRUtil.spawnItemAtLocation(target, eggs);
            target.hurt(target.level().damageSources().generic(), 6f);
        } else if (JRUtil.containsEnchantment(stack, JREnchantments.AMPUTATING)) {
            p.setAmputated(true);
            target.hurt(target.level().damageSources().generic(), 8f);
            JRUtil.spawnItemAtLocation(target, Items.BONE.getDefaultInstance());
        } else if (JRUtil.containsEnchantment(stack, JREnchantments.HEMORRHOIDECTOMY)) {
            p.setHemorrhoids(0);
            JRUtil.spawnItemAtLocation(target, new ItemStack(JRItems.MOLE));
            target.hurt(target.level().damageSources().generic(), 4f);
            target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 1200, 0));
        } else if (JRUtil.containsEnchantment(stack, JREnchantments.HYMENOTOMY)) {
            p.performHymenotomy();
            target.hurt(target.level().damageSources().generic(), 2f);
        } else if (JRUtil.containsEnchantment(stack, JREnchantments.LAPAROSCOPY)) {
            // 调用治愈方法 (cure方法内部会给予瞬间恢复效果，正好抵消上面的通用10点扣血)
            p.cureCorpusLuteumRupture();
            // 掉落清理出来的腹腔积血 (血块)
            JRUtil.spawnItemAtLocation(target, JRItems.MOLE.getDefaultInstance());
        } else if (JRUtil.containsEnchantment(stack, JREnchantments.CATARACT_SURGERY)) {
            // 调用治愈方法 (cureCataract 内部会给予短暂的术后畏光失明，符合手术设定)
            p.cureCataract();
            // 掉落被摘除的浑浊晶状体
            JRUtil.spawnItemAtLocation(target, JRItems.MOLE.getDefaultInstance());
        }
    }

    /**
     * 消耗手术刀的耐久度
     */
    @Override
    public void consumeItem(Player user, LivingEntity target, ItemStack stack, InteractionHand hand) {
        if (!user.hasInfiniteMaterials()) {
            EquipmentSlot slot = hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND;
            stack.hurtAndBreak(1, user, slot);
        }
    }

    /**
     * 获取成功操作后的提示消息
     */
    @Override
    public ActionMessages getSuccessMessages(Player user, LivingEntity target, ItemStack stack) {
        boolean isSelf = Objects.equals(user, target);

        if (JRUtil.containsEnchantment(stack, JREnchantments.HYSTERECTOMY)) {
            return new ActionMessages(
                    isSelf ? Component.literal("§a你成功为自己进行了子宫切除！") : Component.literal("§a已为对方进行子宫切除！"),
                    isSelf ? null : Component.literal("§c你被进行了子宫切除手术！")
            );
        } else if (JRUtil.containsEnchantment(stack, JREnchantments.UTERUS_INSTALLATION)) {
            return new ActionMessages(
                    isSelf ? Component.literal("§a你成功为自己安装了子宫！") : Component.literal("§a已为对方安装子宫！"),
                    isSelf ? null : Component.literal("§a你被安装了子宫！")
            );
        } else if (JRUtil.containsEnchantment(stack, JREnchantments.MASTECTOMY)) {
            return new ActionMessages(
                    isSelf ? Component.literal("§a你成功切除了你自己的乳房") : Component.literal("§a已为对方进行乳房切除"),
                    isSelf ? null : Component.literal("§a你被进行了乳房切除！")
            );
        } else if (JRUtil.containsEnchantment(stack, JREnchantments.ORCHIECTOMY)) {
            return new ActionMessages(
                    isSelf ? Component.literal("§a你成功切除了你自己的魔丸") : Component.literal("§a已为对方进行切除魔丸！"),
                    isSelf ? null : Component.literal("§a你被进行了魔丸切除！")
            );
        } else if (JRUtil.containsEnchantment(stack, JREnchantments.AMPUTATING)) {
            return new ActionMessages(
                    isSelf ? Component.literal("§a你成功为自己进行了截肢！") : Component.literal("§a已为对方进行截肢！"),
                    isSelf ? null : Component.literal("§c你被进行了截肢手术！")
            );
        } else if (JRUtil.containsEnchantment(stack, JREnchantments.BEHEADING)) {
            return new ActionMessages(
                    isSelf ? Component.literal("§a你成功为自己进行了斩首（……）") : Component.literal("§a已为对方进行了斩首！"),
                    isSelf ? null : Component.literal("§c你被斩首了！")
            );
        } else if (JRUtil.containsEnchantment(stack, JREnchantments.HEMORRHOIDECTOMY)) {
            return new ActionMessages(
                    isSelf ? Component.literal("§a你成功切除了自己的痔疮！一身轻松！") : Component.literal("§a已为对方成功切除痔疮！"),
                    isSelf ? null : Component.literal("§a你的痔疮被切除了，屁股虽然痛但是很清爽！")
            );
        } else if (JRUtil.containsEnchantment(stack, JREnchantments.HYMENOTOMY)) {
            return new ActionMessages(
                    isSelf ? Component.literal("§a你成功为自己进行了处女膜切开术！") : Component.literal("§a已为对方进行了处女膜切开术！"),
                    isSelf ? null : Component.literal("§a你的处女膜被切开了！")
            );
        } else if (JRUtil.containsEnchantment(stack, JREnchantments.LAPAROSCOPY)) {
            return new ActionMessages(
                    isSelf ? Component.literal("§a你成功为自己进行了腹腔镜手术，清除了腹腔积血！") : Component.literal("§a已成功为对方进行腹腔镜微创手术，止住了内出血！"),
                    isSelf ? null : Component.literal("§a你接受了腹腔镜手术，黄体破裂已被修补！")
            );
        } else if (JRUtil.containsEnchantment(stack, JREnchantments.CATARACT_SURGERY)) {
            return new ActionMessages(
                    isSelf ? Component.literal("§a你成功为自己置换了人工晶状体，眼前的世界重新变得清晰！") : Component.literal("§a已成功为对方进行白内障手术，换上了崭新的人工晶状体！"),
                    isSelf ? null : Component.literal("§a你接受了白内障手术，眼睛又能看清了！")
            );
        }

        return new ActionMessages(Component.literal("操作完成。"), null);
    }
}
