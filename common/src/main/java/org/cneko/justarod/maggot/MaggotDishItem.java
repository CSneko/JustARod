package org.cneko.justarod.maggot;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import org.cneko.justarod.effect.JREffects;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * 活烹蛆娘料理物品（清炖浓汤 / 铁板嫩煎排 / 活造刺身拼盘 / 温泉特调奶冻）：
 * <ul>
 *   <li>完整继承下锅前活体蛆娘的变体、风味育肥、胃容物爆浆类型、清洁度、羁绊命名与锅内配菜；</li>
 *   <li>出锅自动接入「开锅抽卡」系统（R / SR / SSR / UR 隐藏款 / 暗黑歪卡），带附魔流光、彩色前缀与 1~3 条随机盲盒词条；</li>
 *   <li>全面长效化（3 ~ 20 分钟复合 Buff + 本模组专属暖腹/强化等状态 + 词条现场触发），彻底告别短效平庸！</li>
 * </ul>
 */
public class MaggotDishItem extends Item {

    public static final String METHOD_SIMMER = "simmer";
    public static final String METHOD_SKILLET = "skillet";
    public static final String METHOD_SASHIMI = "sashimi";
    public static final String METHOD_ONSEN = "onsen";

    private final String defaultMethod;
    private final boolean returnsBowl;

    public MaggotDishItem(Properties properties, String defaultMethod, boolean returnsBowl) {
        super(properties);
        this.defaultMethod = defaultMethod;
        this.returnsBowl = returnsBowl;
    }

    public static ItemStack createDish(Item dishItem, MaggotEntity maggot, String method) {
        return createDish(dishItem, maggot, method, null);
    }

    public static ItemStack createDish(Item dishItem, MaggotEntity maggot, String method,
                                       @Nullable MaggotCulinaryGacha.Rarity forcedRarity) {
        ItemStack stack = new ItemStack(dishItem);
        CompoundTag tag = new CompoundTag();
        boolean wild = maggot.isWild();
        int clean = maggot.getCleanliness();
        int flavor = maggot.getFlavorType();
        int stomach = maggot.getStomachContent();
        List<String> seasonings = new ArrayList<>(maggot.getCookingSeasonings());

        // 若锅里加了蜂蜜/荧光/紫颂果，自动升级料理风味
        if (flavor == MaggotEntity.FLAVOR_NONE) {
            if (seasonings.contains("honey")) flavor = MaggotEntity.FLAVOR_HONEY;
            else if (seasonings.contains("glow")) flavor = MaggotEntity.FLAVOR_GLOW;
            else if (seasonings.contains("chorus")) flavor = MaggotEntity.FLAVOR_CHORUS;
        }

        int stars = computeStars(wild, clean, flavor, stomach, seasonings, method);
        boolean hasRot = seasonings.contains("rot") || stomach == MaggotEntity.STOMACH_ROT_GREEN;

        RandomSource rand = maggot.getRandom();
        UUID chefUuid = maggot.getCookingChefUuid();
        MaggotCulinaryGacha.Rarity rarity = forcedRarity != null
                ? forcedRarity
                : MaggotCulinaryGacha.rollRarity(rand, chefUuid, wild, clean, flavor, stomach, seasonings, method);
        List<MaggotCulinaryGacha.Trait> traits = MaggotCulinaryGacha.rollTraits(rand, rarity, flavor, method, hasRot);

        tag.putBoolean("Wild", wild);
        tag.putInt("Cleanliness", clean);
        tag.putInt("Flavor", flavor);
        tag.putInt("Stomach", stomach);
        tag.putBoolean("Tamed", maggot.isTame());
        tag.putString("Method", method);
        tag.putInt("Stars", stars);
        if (maggot.hasCustomName() && maggot.getCustomName() != null) {
            tag.putString("PetName", maggot.getCustomName().getString());
        }
        if (!seasonings.isEmpty()) {
            tag.putString("Seasonings", String.join(",", seasonings));
        }
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        MaggotCulinaryGacha.applyGachaToDish(stack, rarity, traits);
        return stack;
    }

    private static int computeStars(boolean wild, int clean, int flavor, int stomach,
                                    List<String> seasonings, String method) {
        if (METHOD_ONSEN.equals(method)) return 5;
        int score = wild ? 2 : 3;
        if (clean >= 85) score++;
        else if (clean < 30) score--;
        if (flavor != MaggotEntity.FLAVOR_NONE) score++;
        if (stomach == MaggotEntity.STOMACH_SWEET_PINK) score++;
        if (seasonings.contains("gold") || seasonings.contains("gel") || seasonings.contains("honey") || seasonings.contains("milk")) {
            score++;
        }
        if (seasonings.size() >= 2 && !seasonings.contains("rot")) score++;
        if (seasonings.contains("rot") || stomach == MaggotEntity.STOMACH_ROT_GREEN) score--;
        return Math.max(1, Math.min(5, score));
    }

    public static int getStarRating(ItemStack stack) {
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return tag.getIntOr("Stars", 3);
    }

    @Override
    public Component getName(ItemStack stack) {
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        String petName = tag.getStringOr("PetName", "");
        String method = tag.getStringOr("Method", defaultMethod);
        boolean wild = tag.getBooleanOr("Wild", false);
        int flavor = tag.getIntOr("Flavor", MaggotEntity.FLAVOR_NONE);
        boolean hasGacha = tag.contains("Rarity");
        MaggotCulinaryGacha.Rarity rarity = MaggotCulinaryGacha.readRarity(stack);
        String badge = hasGacha ? (rarity.color + "[" + rarity.badge + "] ") : "";
        String suffix = (hasGacha && rarity == MaggotCulinaryGacha.Rarity.UR) ? " §e✦" : "";

        String baseName;
        if (METHOD_ONSEN.equals(method)) {
            baseName = !petName.isEmpty()
                    ? "「" + petName + "」的温泉特调奶冻"
                    : super.getName(stack).getString();
        } else {
            String prefix = switch (flavor) {
                case MaggotEntity.FLAVOR_HONEY -> "蜜汁";
                case MaggotEntity.FLAVOR_GLOW -> "荧光";
                case MaggotEntity.FLAVOR_CHORUS -> "紫颂爆浆";
                default -> wild ? "野味" : "";
            };
            if (!petName.isEmpty()) {
                baseName = switch (method) {
                    case METHOD_SKILLET -> "铁板香煎「" + petName + "」";
                    case METHOD_SASHIMI -> "活造「" + petName + "」刺身拼盘";
                    default -> "热气腾腾的" + prefix + "清炖「" + petName + "」";
                };
            } else {
                baseName = !prefix.isEmpty() ? (prefix + super.getName(stack).getString()) : super.getName(stack).getString();
            }
        }
        if (hasGacha && rarity == MaggotCulinaryGacha.Rarity.UR) {
            baseName = "绝世蛆皇·" + baseName;
        }
        return Component.literal(badge + baseName + suffix);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        MaggotCulinaryGacha.Rarity rarity = MaggotCulinaryGacha.readRarity(stack);
        List<MaggotCulinaryGacha.Trait> traits = MaggotCulinaryGacha.readTraits(stack);

        ItemStack result = super.finishUsingItem(stack, level, entity);
        if (!level.isClientSide() && level instanceof ServerLevel sl) {
            boolean wild = tag.getBooleanOr("Wild", false);
            int clean = tag.getIntOr("Cleanliness", wild ? 25 : 100);
            int flavor = tag.getIntOr("Flavor", MaggotEntity.FLAVOR_NONE);
            int stomach = tag.getIntOr("Stomach", MaggotEntity.STOMACH_EMPTY);
            int stars = tag.getIntOr("Stars", 3);
            boolean tamed = tag.getBooleanOr("Tamed", false);
            String petName = tag.getStringOr("PetName", "");
            String method = tag.getStringOr("Method", defaultMethod);
            String seasonings = tag.getStringOr("Seasonings", "");
            boolean hasRot = seasonings.contains("rot") || stomach == MaggotEntity.STOMACH_ROT_GREEN;

            // 按分钟计数的长效持续时间系数（R=3~5min, SR=6~8min, SSR=10~14min, UR=18~20min！）
            float starMult = 0.85f + stars * 0.12f;
            float durMult = rarity.durationMultiplier * starMult;
            int baseLong = Math.round(3600 * durMult);   // R≈3分钟起，UR≈12~16分钟+
            int baseRegen = Math.round(1200 * durMult);  // R≈1分钟起，UR≈4~5分钟再生
            int ampTier = switch (rarity) {
                case UR -> 2;
                case SSR, CURSED -> 1;
                default -> 0;
            };

            // 1. 按料理定位 + 稀有度赋予强力长效主 Buff
            if (METHOD_ONSEN.equals(method)) {
                entity.removeEffect(MobEffects.POISON);
                entity.removeEffect(MobEffects.WITHER);
                entity.removeEffect(MobEffects.HUNGER);
                entity.removeEffect(MobEffects.NAUSEA);
                entity.removeEffect(MobEffects.WEAKNESS);
                entity.addEffect(new MobEffectInstance(MobEffects.REGENERATION, Math.round(baseRegen * 1.4f), Math.min(2, ampTier + 1)));
                entity.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, Math.round(baseLong * 1.25f), Math.min(3, ampTier + 1)));
                entity.addEffect(new MobEffectInstance(MobEffects.SATURATION, 100, 0));
                entity.addEffect(new MobEffectInstance(JREffects.Companion.getWARM_BELLY_EFFECT(), Math.round(baseLong * 1.3f), 0));
                entity.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, baseLong, ampTier >= 2 ? 1 : 0));
            } else if (METHOD_SKILLET.equals(method)) {
                // 战斗猛男流：超长力量 + 抗性 + 抗火 + 肾宝强化
                entity.addEffect(new MobEffectInstance(MobEffects.STRENGTH, baseLong, Math.min(2, ampTier + (stars >= 4 ? 1 : 0))));
                entity.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, baseLong, ampTier >= 2 ? 1 : 0));
                entity.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, baseLong, 0));
                entity.addEffect(new MobEffectInstance(JREffects.Companion.getSTRONG_EFFECT(), baseLong, Math.min(2, ampTier + 1)));
                entity.addEffect(new MobEffectInstance(MobEffects.REGENERATION, baseRegen, ampTier >= 2 ? 1 : 0));
            } else if (METHOD_SASHIMI.equals(method)) {
                // 探索机动流：超长速度 II + 急迫 II + 跳跃 + 幸运 + 夜视
                entity.addEffect(new MobEffectInstance(MobEffects.SPEED, baseLong, Math.min(2, ampTier + 1)));
                entity.addEffect(new MobEffectInstance(MobEffects.HASTE, baseLong, Math.min(2, ampTier + 1)));
                entity.addEffect(new MobEffectInstance(MobEffects.LUCK, baseLong, Math.min(2, ampTier + 1)));
                entity.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, baseLong, 0));
                entity.addEffect(new MobEffectInstance(MobEffects.REGENERATION, baseRegen, ampTier >= 2 ? 1 : 0));
            } else {
                // 清炖浓汤（生存续航流）：长效再生 + 高额吸收护盾 + 暖腹余温 + 抗性
                entity.removeEffect(MobEffects.HUNGER);
                if (!wild || clean >= 70) {
                    entity.removeEffect(MobEffects.POISON);
                }
                entity.addEffect(new MobEffectInstance(MobEffects.REGENERATION, baseRegen, ampTier >= 1 ? 1 : 0));
                entity.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, baseLong, Math.min(3, ampTier + (stars >= 4 ? 1 : 0))));
                entity.addEffect(new MobEffectInstance(JREffects.Companion.getWARM_BELLY_EFFECT(), baseLong, 0));
                entity.addEffect(new MobEffectInstance(MobEffects.HEALTH_BOOST, baseLong, ampTier));
            }

            // UR 绝世蛆皇额外全能神级加成（20 分钟全buff满配！）
            if (rarity == MaggotCulinaryGacha.Rarity.UR) {
                entity.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 24000, 3));
                entity.addEffect(new MobEffectInstance(MobEffects.LUCK, 24000, 2));
                entity.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 24000, 1));
                entity.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 6000, 1));
                sl.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, entity.getX(), entity.getY() + 1.0, entity.getZ(), 28, 0.5, 0.6, 0.5, 0.25);
                sl.playSound(null, entity.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.9f, 1.35f);
            }

            // 2. 活体腌制风味长效加成
            if (flavor == MaggotEntity.FLAVOR_HONEY) {
                entity.removeEffect(MobEffects.POISON);
                entity.addEffect(new MobEffectInstance(MobEffects.SPEED, baseLong, 0));
                entity.addEffect(new MobEffectInstance(MobEffects.REGENERATION, baseRegen, 0));
            } else if (flavor == MaggotEntity.FLAVOR_GLOW) {
                entity.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, Math.max(baseLong, 9600), 0));
                entity.addEffect(new MobEffectInstance(MobEffects.GLOWING, 1200, 0));
            } else if (flavor == MaggotEntity.FLAVOR_CHORUS) {
                entity.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, baseLong, 0));
                entity.addEffect(new MobEffectInstance(MobEffects.JUMP_BOOST, baseLong, 1));
            }

            // 3. 暗黑歪卡 / 腐肉 / 野生未洗净的高风险高回报狂暴爆发
            if (rarity == MaggotCulinaryGacha.Rarity.CURSED || hasRot || (wild && clean < 35)) {
                entity.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 160, 0));
                entity.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 9600, 2));
                entity.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 9600, 0));
                entity.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 9600, 0));
            }
            if (seasonings.contains("gold")) {
                entity.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, Math.max(baseLong, 7200), 2));
            }

            // 4. 触发所有抽卡盲盒趣味词条！
            String traitNotes = MaggotCulinaryGacha.applyTraitsOnConsume(sl, entity, traits);

            // 5. 展示反差美食评语 + 词条触发结果
            if (entity instanceof ServerPlayer sp) {
                String review = buildReviewMessage(rarity, method, wild, clean, stomach, flavor, stars, tamed, petName, hasRot);
                sp.sendOverlayMessage(Component.literal(review));
                if (!traitNotes.isEmpty()) {
                    sp.sendSystemMessage(Component.literal(rarity.formattedTag() + " §f盲盒词条触发：" + traitNotes));
                }
                if (METHOD_SASHIMI.equals(method)) {
                    sl.playSound(null, sp.blockPosition(), SoundEvents.SLIME_SQUISH_SMALL, SoundSource.PLAYERS, 0.7f, 1.55f);
                }
            }
        }

        // 返还木碗（生存模式）
        if (returnsBowl && entity instanceof Player player && !player.getAbilities().instabuild) {
            if (result.isEmpty()) {
                return new ItemStack(Items.BOWL);
            }
            ItemStack bowl = new ItemStack(Items.BOWL);
            if (!player.getInventory().add(bowl)) {
                player.drop(bowl, false);
            }
        }
        return result;
    }

    private static String buildReviewMessage(MaggotCulinaryGacha.Rarity rarity, String method, boolean wild, int clean,
                                             int stomach, int flavor, int stars, boolean tamed, String petName, boolean hasRot) {
        if (rarity == MaggotCulinaryGacha.Rarity.UR) {
            return "§e✦ 天降神珍！一口下去万道金光直冲天灵盖，长达 20 分钟的全能神级加持涌遍全身！";
        }
        if (rarity == MaggotCulinaryGacha.Rarity.CURSED) {
            return "§2☠ 呕……但这股地狱暗黑爆发力也太猛了！反胃散去后浑身涌出狂暴力量 III！";
        }
        if (METHOD_ONSEN.equals(method)) {
            return "§d♨ 奶香四溢、入口即化！而且泡完温泉的她就在旁边圆滚滚地晃着尾巴看你喝~♡";
        }
        if (!petName.isEmpty()) {
            return "§c你咬下了一口「" + petName + "」……鲜美得令人窒息，但耳边仿佛还回荡着她刚才在锅里发抖时的小铃铛声。";
        }
        if (METHOD_SASHIMI.equals(method)) {
            return "§d冰凉 Q 弹的肉片滑过喉咙——吞下去的瞬间，舌尖好像还感受到了一丝极其微弱的抽动……";
        }
        if (hasRot) {
            return "§2浓郁的腐肉发酵暗黑爆浆直冲天灵盖，却诡异地让你浑身充满狂暴力量！（" + stars + "★）";
        }
        if (stomach == MaggotEntity.STOMACH_SWEET_PINK) {
            return "§d✦ 咬开瞬间竟爆出温热的草莓奶油夹心！那是她生前刚偷吃过的蛋糕馅料！（" + stars + "★）";
        }
        if (METHOD_SKILLET.equals(method)) {
            return wild
                    ? "§6嘎嘣脆！外皮烤得焦香酥脆，内里爆出浓烈野味肉汁，战意狂飙！（" + stars + "★）"
                    : "§6外焦里嫩、滋滋爆汁！高蛋白奶冻口感堪比米其林三星嫩煎鹅肝！（" + stars + "★）";
        }
        if (stars >= 5 || rarity == MaggotCulinaryGacha.Rarity.SSR) {
            return "§6★★★★★ 传说珍馐！入口如顶级热布丁般鲜美滑嫩，长达十余分钟的暖意流遍全身！";
        }
        if (tamed) {
            return "§e鲜美得令人发指……你一边擦嘴一边想起几分钟前她还在你头顶撒娇的模样。";
        }
        return wild && clean < 40
                ? "§7带着泥土与草根的粗犷野味在口腔炸开，越嚼越上头……（下次记得先帮她洗个澡）"
                : "§d温热软糯的高蛋白浓汤滑入胃里，反差感拉满却意外地好吃！（" + stars + "★）";
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> adder, TooltipFlag flag) {
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        MaggotCulinaryGacha.Rarity rarity = MaggotCulinaryGacha.readRarity(stack);
        List<MaggotCulinaryGacha.Trait> traits = MaggotCulinaryGacha.readTraits(stack);
        int stars = tag.getIntOr("Stars", 3);
        boolean wild = tag.getBooleanOr("Wild", false);
        int clean = tag.getIntOr("Cleanliness", wild ? 30 : 100);
        int stomach = tag.getIntOr("Stomach", MaggotEntity.STOMACH_EMPTY);
        int flavor = tag.getIntOr("Flavor", MaggotEntity.FLAVOR_NONE);
        String method = tag.getStringOr("Method", defaultMethod);
        String seasonings = tag.getStringOr("Seasonings", "");

        int estMinutes = Math.max(3, Math.round(3.0f * rarity.durationMultiplier * (0.85f + stars * 0.12f)));
        String starLine = "§6" + "★".repeat(stars) + "§8" + "☆".repeat(Math.max(0, 5 - stars));

        adder.accept(Component.literal("§7抽卡品质：" + rarity.formattedTag() + " §7| " + starLine));
        adder.accept(Component.literal("§a✦ 长效主菜续航：约 §e" + estMinutes + " 分钟 §7（" + methodRoleLabel(method) + "）"));

        if (!traits.isEmpty()) {
            adder.accept(Component.literal("§f── 盲盒抽卡词条 ──"));
            for (MaggotCulinaryGacha.Trait t : traits) {
                adder.accept(Component.literal(t.displayName + " §7- " + t.desc));
            }
        }

        if (METHOD_ONSEN.equals(method)) {
            adder.accept(Component.literal("§d♨ 无伤温泉泡澡彩蛋出品：净化全负面 + 超级续航"));
            return;
        }

        adder.accept(Component.literal("§7主材：" + (wild ? "§8野生灰白蛆娘" : "§d无菌粉白蛆娘")
                + " §7| 净度 §e" + clean + "%"));
        if (flavor != MaggotEntity.FLAVOR_NONE) {
            String fName = switch (flavor) {
                case MaggotEntity.FLAVOR_HONEY -> "§6蜂蜜甘甜";
                case MaggotEntity.FLAVOR_GLOW -> "§b荧光夜视";
                case MaggotEntity.FLAVOR_CHORUS -> "§5紫颂轻盈";
                default -> "";
            };
            adder.accept(Component.literal("§7活体腌制风味：" + fName));
        }
        if (stomach == MaggotEntity.STOMACH_SWEET_PINK) {
            adder.accept(Component.literal("§d✦ 爆浆内馅：生前偷吃的甜蛋糕奶油"));
        } else if (stomach == MaggotEntity.STOMACH_ROT_GREEN) {
            adder.accept(Component.literal("§2✦ 暗黑爆浆：生前啃食的腐肉发酵汁"));
        }
        if (!seasonings.isEmpty()) {
            StringBuilder sb = new StringBuilder("§7配菜：");
            String[] arr = seasonings.split(",");
            for (int i = 0; i < arr.length; i++) {
                if (i > 0) sb.append("、");
                sb.append(MaggotCookingCompat.seasoningDisplayName(arr[i]));
            }
            adder.accept(Component.literal(sb.toString()));
        }
        if (METHOD_SASHIMI.equals(method)) {
            adder.accept(Component.literal("§c※ 警告：盘中的切段似乎还在微微抽动……"));
        }
    }

    private static String methodRoleLabel(String method) {
        return switch (method) {
            case METHOD_SKILLET -> "战斗爆发·力量/抗性/抗火/强化";
            case METHOD_SASHIMI -> "探索机动·速度/急迫/幸运/夜视";
            case METHOD_ONSEN -> "顶级治愈·净化/再生II/护盾/暖腹";
            default -> "生存续航·再生/生命提升/护盾/暖腹";
        };
    }
}
