package org.cneko.justarod.maggot;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.DustParticleOptions;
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
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.phys.Vec3;
import org.cneko.justarod.effect.JREffects;
import org.cneko.justarod.entity.JREntities;
import org.cneko.justarod.item.JRItems;
import org.cneko.justarod.sound.JRSounds;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 活体蛆娘料理「开锅抽卡 & 盲盒趣味词条」核心引擎：
 * <ul>
 *   <li>5 档出货稀有度：{@link Rarity#R}、{@link Rarity#SR}、{@link Rarity#SSR}、{@link Rarity#UR}、{@link Rarity#CURSED}（暗黑歪卡）；</li>
 *   <li>支持「垫池子 / 定向 UP」与厨师个人隐性保底（洗香香、甜食育肥、加金苹果/粉白凝胶/牛奶蜂蜜显著提升出金出彩概率）；</li>
 *   <li>12 种差异化趣味词条（含吐出迷你小蛆娘、复眼全图透视、果冻肉垫抗摔、紫颂乱闪、香飘十里团奶、金胃吐宝、腐胺核爆，以及 JustARod 经典整活词条）。</li>
 * </ul>
 */
public final class MaggotCulinaryGacha {

    private static final DustParticleOptions GOLD_DUST = new DustParticleOptions(0xFFD740, 1.15f);
    private static final DustParticleOptions PURPLE_DUST = new DustParticleOptions(0xD580FF, 1.05f);
    private static final DustParticleOptions CURSED_DUST = new DustParticleOptions(0x63C132, 1.15f);
    private static final DustParticleOptions PINK_DUST = new DustParticleOptions(0xFF88BE, 1.05f);

    /** 每位厨师的隐性保底计数（连续未出 SSR/UR 次数） */
    private static final Map<UUID, Integer> PITY_COUNTER = new HashMap<>();

    public enum Rarity {
        R("r", "R", "§b", "家常风味", 1.0f, 0, false),
        SR("sr", "SR", "§d", "主厨严选", 1.55f, 1, false),
        SSR("ssr", "SSR", "§6", "传说珍馐", 2.3f, 2, true),
        UR("ur", "UR", "§e✦", "绝世蛆皇", 3.2f, 3, true),
        CURSED("cursed", "暗黑歪卡", "§2☠", "生化奇观", 1.75f, 2, true);

        public final String id;
        public final String badge;
        public final String color;
        public final String title;
        public final float durationMultiplier;
        public final int guaranteedTraits;
        public final boolean glint;

        Rarity(String id, String badge, String color, String title, float durationMultiplier, int guaranteedTraits, boolean glint) {
            this.id = id;
            this.badge = badge;
            this.color = color;
            this.title = title;
            this.durationMultiplier = durationMultiplier;
            this.guaranteedTraits = guaranteedTraits;
            this.glint = glint;
        }

        public String formattedTag() {
            return color + "[" + badge + "·" + title + "]";
        }

        public static Rarity byId(String id) {
            for (Rarity r : values()) {
                if (r.id.equalsIgnoreCase(id)) return r;
            }
            return R;
        }
    }

    public enum Trait {
        MINI_SPAWN("mini_spawn", "§d【活体彩蛋·嗝出幼体】", "吃完打嗝吐出无菌蛆卵，有概率直接蹦出一只迷你粉白幼体认你当妈！", false),
        COMPOUND_RADAR("compound_radar", "§b【复眼洞察】", "28 格内所有生物高亮透视 25 秒 + 6 分钟夜视", false),
        JELLY_CUSHION("jelly_cushion", "§a【果冻肉垫】", "8 分钟缓降 + 跳跃提升 II，像蛆娘尾巴一样 Q 弹抗摔", false),
        CHORUS_BLINK("chorus_blink", "§5【紫颂乱闪】", "瞬间无伤小范围闪现 + 8 分钟速度 II 与跳跃提升", false),
        AROMA_FEAST("aroma_feast", "§e【香飘十里】", "10 格内所有队友共享回血、护盾与暖腹余温", false),
        GOLDEN_TREASURE("golden_treasure", "§6【金胃吐宝】", "吐出闪亮金锭/绿宝石 + 10 分钟幸运 II 与村庄英雄", false),
        STINK_NOVA("stink_nova", "§2【腐胺核爆】", "8 格内敌对怪物全员中毒/虚弱/失明并击退，自身获 8 分钟力量 II", true),
        SPEED_FRENZY("speed_frenzy", "§3【极速暴食】", "10 分钟速度 II + 急迫 II + 海豚的恩惠", false),
        LILY_AURA("lily_aura", "§d【百合花香】", "散发 5 分钟百合费洛蒙 + 再生 II 与漫天樱花爱心", true),
        SILKY_GLIDE("silky_glide", "§f【丝滑润体】", "5 分钟全身丝滑润滑 + 速度 II 与抗性提升", true),
        FEVER_RUSH("fever_rush", "§c【炽热发情】", "3 分钟躁动发情 + 8 分钟肾宝强化与力量 II", true),
        SAGE_ENLIGHTEN("sage_enlighten", "§9【贤者顿悟】", "3 分钟贤者时间 + 10 分钟夜视 + 护盾 III + 顿悟大量经验", true);

        public final String id;
        public final String displayName;
        public final String desc;
        public final boolean quirky;

        Trait(String id, String displayName, String desc, boolean quirky) {
            this.id = id;
            this.displayName = displayName;
            this.desc = desc;
            this.quirky = quirky;
        }

        @Nullable
        public static Trait byId(String id) {
            for (Trait t : values()) {
                if (t.id.equalsIgnoreCase(id)) return t;
            }
            return null;
        }
    }

    private MaggotCulinaryGacha() {
    }

    public static int getPityCount(@Nullable UUID chefUuid) {
        return chefUuid == null ? 0 : PITY_COUNTER.getOrDefault(chefUuid, 0);
    }

    public static void resetPity(@Nullable UUID chefUuid) {
        if (chefUuid != null) PITY_COUNTER.put(chefUuid, 0);
    }

    /** 根据活体食材养成度、配菜与厨师保底，抽取本次出锅稀有度！ */
    public static Rarity rollRarity(RandomSource rand, @Nullable UUID chefUuid,
                                    boolean wild, int clean, int flavor, int stomach,
                                    List<String> seasonings, String method) {
        int pity = getPityCount(chefUuid);
        boolean hasRot = seasonings.contains("rot") || stomach == MaggotEntity.STOMACH_ROT_GREEN;

        // 暗黑歪卡权重：腐肉 / 野生未洗净大幅提升歪卡概率
        int wCursed = 4;
        if (hasRot) wCursed += 34;
        if (wild && clean < 40) wCursed += 22;
        if (MaggotDishItem.METHOD_ONSEN.equals(method)) wCursed = 0;

        // 优质养成 & 珍稀配菜定向 UP
        int bonus = 0;
        if (!wild) bonus += 8;
        if (clean >= 85) bonus += 10;
        if (flavor != MaggotEntity.FLAVOR_NONE) bonus += 10;
        if (stomach == MaggotEntity.STOMACH_SWEET_PINK) bonus += 12;
        if (seasonings.contains("gold")) bonus += 24;
        if (seasonings.contains("gel")) bonus += 14;
        if (seasonings.contains("honey") || seasonings.contains("milk")) bonus += 8;
        if (MaggotDishItem.METHOD_ONSEN.equals(method)) bonus += 22;

        // 隐性软保底：5 抽不出金开始飙升，8 抽必出 SSR/UR！
        int pityBoost = Math.max(0, pity - 3) * 14;
        if (pity >= 7) {
            Rarity guaranteed = (rand.nextInt(100) < (24 + bonus / 2)) ? Rarity.UR : Rarity.SSR;
            resetPity(chefUuid);
            return guaranteed;
        }

        int wUR = Math.min(28, 3 + bonus / 4 + pityBoost / 3);
        int wSSR = Math.min(45, 11 + bonus / 2 + pityBoost);
        int wSR = 30 + bonus / 3;
        int wR = Math.max(8, 52 - bonus / 2 - pityBoost);

        int total = wUR + wSSR + wSR + wR + wCursed;
        int roll = rand.nextInt(Math.max(1, total));
        Rarity result;
        if (roll < wUR) result = Rarity.UR;
        else if (roll < wUR + wSSR) result = Rarity.SSR;
        else if (roll < wUR + wSSR + wSR) result = Rarity.SR;
        else if (roll < wUR + wSSR + wSR + wCursed) result = Rarity.CURSED;
        else result = Rarity.R;

        if (chefUuid != null) {
            if (result == Rarity.SSR || result == Rarity.UR) {
                PITY_COUNTER.put(chefUuid, 0);
            } else {
                PITY_COUNTER.put(chefUuid, pity + 1);
            }
        }
        return result;
    }

    /** 为指定稀有度与食材抽取不重复的随机趣味词条列表 */
    public static List<Trait> rollTraits(RandomSource rand, Rarity rarity, int flavor, String method, boolean hasRot) {
        int count = rarity.guaranteedTraits;
        if (rarity == Rarity.R && rand.nextFloat() < 0.40f) {
            count = 1; // R 卡也有 40% 小惊喜词条！
        }
        if (count <= 0) return Collections.emptyList();

        List<Trait> pool = new ArrayList<>();
        Collections.addAll(pool, Trait.values());
        List<Trait> picked = new ArrayList<>();

        // 定向风味优先触发对应标志性词条
        if (rarity == Rarity.CURSED || hasRot) {
            picked.add(Trait.STINK_NOVA);
            pool.remove(Trait.STINK_NOVA);
        } else if (flavor == MaggotEntity.FLAVOR_CHORUS && rand.nextFloat() < 0.65f) {
            picked.add(Trait.CHORUS_BLINK);
            pool.remove(Trait.CHORUS_BLINK);
        } else if (flavor == MaggotEntity.FLAVOR_GLOW && rand.nextFloat() < 0.65f) {
            picked.add(Trait.COMPOUND_RADAR);
            pool.remove(Trait.COMPOUND_RADAR);
        } else if (MaggotDishItem.METHOD_SASHIMI.equals(method) && rand.nextFloat() < 0.55f) {
            picked.add(Trait.MINI_SPAWN);
            pool.remove(Trait.MINI_SPAWN);
        }

        while (picked.size() < count && !pool.isEmpty()) {
            // 暗黑歪卡更偏向整活奇异词条，UR/SSR 兼顾顶级实用与惊喜
            int idx = rand.nextInt(pool.size());
            Trait candidate = pool.get(idx);
            if (rarity == Rarity.CURSED && !candidate.quirky && rand.nextFloat() < 0.55f) {
                continue;
            }
            picked.add(pool.remove(idx));
        }
        return picked;
    }

    /** 将稀有度、词条与附魔流光写入料理物品 */
    public static void applyGachaToDish(ItemStack stack, Rarity rarity, List<Trait> traits) {
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        tag.putString("Rarity", rarity.id);
        if (!traits.isEmpty()) {
            List<String> ids = new ArrayList<>();
            for (Trait t : traits) ids.add(t.id);
            tag.putString("Traits", String.join(",", ids));
        } else {
            tag.remove("Traits");
        }
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        if (rarity.glint) {
            stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        }
    }

    public static Rarity readRarity(ItemStack stack) {
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return Rarity.byId(tag.getStringOr("Rarity", "r"));
    }

    public static List<Trait> readTraits(ItemStack stack) {
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        String s = tag.getStringOr("Traits", "");
        if (s.isEmpty()) return Collections.emptyList();
        List<Trait> out = new ArrayList<>();
        for (String part : s.split(",")) {
            Trait t = Trait.byId(part.trim());
            if (t != null) out.add(t);
        }
        return out;
    }

    /** 开锅瞬间光柱、烟花粒子、音效与出金全服播报演出！ */
    public static void playOpenPotReveal(ServerLevel level, BlockPos pos, Rarity rarity,
                                         ItemStack dish, @Nullable Player chef) {
        double cx = pos.getX() + 0.5;
        double cy = pos.getY() + 0.85;
        double cz = pos.getZ() + 0.5;

        switch (rarity) {
            case UR -> {
                // 七彩冲天光柱 + 图腾音 + 附赠无菌蛆卵！
                for (int i = 0; i < 14; i++) {
                    double y = cy + i * 0.28;
                    level.sendParticles(ParticleTypes.END_ROD, cx, y, cz, 4, 0.25, 0.08, 0.25, 0.04);
                    level.sendParticles(GOLD_DUST, cx, y, cz, 3, 0.32, 0.10, 0.32, 0.03);
                    level.sendParticles(PINK_DUST, cx, y, cz, 3, 0.32, 0.10, 0.32, 0.03);
                }
                level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, cx, cy + 0.8, cz, 42, 0.5, 0.6, 0.5, 0.35);
                level.playSound(null, pos, SoundEvents.TOTEM_USE, SoundSource.BLOCKS, 0.65f, 1.35f);
                level.playSound(null, pos, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 1.0f, 1.25f);
                dropBonus(level, pos, new ItemStack(JRItems.Companion.getMAGGOT_EGG(), 1));
                dropBonus(level, pos, new ItemStack(Items.GOLD_INGOT, 2));
                broadcastNearby(level, pos, 48.0,
                        "§e✦✦✦ 【出彩啦！】" + chefName(chef) + " 开锅抽出隐藏款 §e§l[UR·绝世蛆皇] §r"
                                + dish.getHoverName().getString() + " §e✦✦✦");
            }
            case SSR -> {
                // 金色冲天光柱 + 升级音效 + 附赠粉白营养凝胶与金粒！
                for (int i = 0; i < 10; i++) {
                    double y = cy + i * 0.26;
                    level.sendParticles(GOLD_DUST, cx, y, cz, 5, 0.28, 0.08, 0.28, 0.03);
                    level.sendParticles(ParticleTypes.END_ROD, cx, y, cz, 2, 0.2, 0.06, 0.2, 0.02);
                }
                level.sendParticles(ParticleTypes.FIREWORK, cx, cy + 0.8, cz, 24, 0.4, 0.4, 0.4, 0.14);
                level.playSound(null, pos, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 0.95f, 1.35f);
                level.playSound(null, pos, JRSounds.MAGGOT_PURE_CHIME, SoundSource.BLOCKS, 0.9f, 1.2f);
                dropBonus(level, pos, new ItemStack(JRItems.Companion.getMAGGOT_NUTRIENT_GEL(), 1));
                dropBonus(level, pos, new ItemStack(Items.GOLD_NUGGET, 5));
                broadcastNearby(level, pos, 36.0,
                        "§6★ 【出金啦！】" + chefName(chef) + " 开锅抽出 §6§l[SSR·传说珍馐] §r"
                                + dish.getHoverName().getString() + " §6★");
            }
            case SR -> {
                for (int i = 0; i < 6; i++) {
                    level.sendParticles(PURPLE_DUST, cx, cy + i * 0.24, cz, 4, 0.25, 0.08, 0.25, 0.02);
                }
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER, cx, cy + 0.5, cz, 12, 0.35, 0.25, 0.35, 0.03);
                level.playSound(null, pos, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.95f, 1.4f);
                level.playSound(null, pos, JRSounds.MAGGOT_PURE_CHIME, SoundSource.BLOCKS, 0.7f, 1.3f);
            }
            case CURSED -> {
                for (int i = 0; i < 8; i++) {
                    level.sendParticles(CURSED_DUST, cx, cy + i * 0.24, cz, 5, 0.32, 0.08, 0.32, 0.03);
                }
                level.sendParticles(ParticleTypes.WITCH, cx, cy + 0.6, cz, 22, 0.4, 0.35, 0.4, 0.08);
                level.playSound(null, pos, SoundEvents.WITCH_AMBIENT, SoundSource.BLOCKS, 0.85f, 1.15f);
                level.playSound(null, pos, SoundEvents.SLIME_SQUISH, SoundSource.BLOCKS, 0.9f, 0.7f);
                broadcastNearby(level, pos, 32.0,
                        "§2☠ 【歪出暗黑锅！】" + chefName(chef) + " 锅里冒出冲天毒雾，炼成了 §2§l[暗黑歪卡] §r"
                                + dish.getHoverName().getString() + "§2！");
            }
            case R -> {
                level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, cx, cy + 0.3, cz, 8, 0.2, 0.15, 0.2, 0.02);
                level.playSound(null, pos, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.75f, 1.25f);
            }
        }
    }

    /** 玩家吃下料理或挖餐桌盛宴时，触发所有抽出的趣味词条！ */
    public static String applyTraitsOnConsume(ServerLevel level, LivingEntity entity, List<Trait> traits) {
        if (traits.isEmpty()) return "";
        RandomSource rand = level.getRandom();
        StringBuilder notes = new StringBuilder();

        for (Trait trait : traits) {
            if (!notes.isEmpty()) notes.append(" §7| ");
            switch (trait) {
                case MINI_SPAWN -> {
                    if (rand.nextFloat() < 0.45f) {
                        MaggotEntity baby = JREntities.MAGGOT.create(level, EntitySpawnReason.BREEDING);
                        if (baby != null) {
                            baby.configureAsArtificial();
                            baby.setVisualScale(0.60f);
                            if (entity instanceof Player p) {
                                baby.tame(p);
                                baby.setTrust(100);
                            }
                            Vec3 fwd = entity.getLookAngle().multiply(1, 0, 1);
                            if (fwd.lengthSqr() < 0.01) fwd = new Vec3(0, 0, 1);
                            Vec3 spawn = entity.position().add(fwd.normalize().scale(1.1));
                            baby.setPos(spawn.x, entity.getY() + 0.35, spawn.z);
                            baby.playTransientPose(MaggotPoseState.HAPPY, 55);
                            level.addFreshEntity(baby);
                            level.sendParticles(ParticleTypes.HEART, spawn.x, spawn.y + 0.6, spawn.z, 10, 0.3, 0.25, 0.3, 0.03);
                            level.playSound(null, entity.blockPosition(), JRSounds.MAGGOT_PURE_CHIME, SoundSource.PLAYERS, 0.85f, 1.55f);
                            notes.append("§d嗝！嘴里居然蹦出一只迷你粉白小蛆娘叫你妈妈！");
                        }
                    } else {
                        ItemStack egg = new ItemStack(JRItems.Companion.getMAGGOT_EGG(), 1);
                        if (entity instanceof Player p && p.getInventory().add(egg)) {
                            // added to inventory
                        } else {
                            dropBonus(level, entity.blockPosition(), egg);
                        }
                        level.playSound(null, entity.blockPosition(), SoundEvents.CHICKEN_EGG, SoundSource.PLAYERS, 0.8f, 1.35f);
                        notes.append("§d嗝！从嘴里吐出一颗完好无损的无菌粉白蛆卵！");
                    }
                }
                case COMPOUND_RADAR -> {
                    int lit = 0;
                    for (LivingEntity mob : level.getEntitiesOfClass(LivingEntity.class,
                            entity.getBoundingBox().inflate(28.0), e -> e != entity && e.isAlive())) {
                        mob.addEffect(new MobEffectInstance(MobEffects.GLOWING, 500, 0, false, false));
                        lit++;
                    }
                    entity.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 7200, 0));
                    level.playSound(null, entity.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.8f, 1.4f);
                    notes.append("§b复眼洞察开启！透视标记了周围 ").append(lit).append(" 个生物");
                }
                case JELLY_CUSHION -> {
                    entity.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 9600, 0));
                    entity.addEffect(new MobEffectInstance(MobEffects.JUMP_BOOST, 9600, 1));
                    level.playSound(null, entity.blockPosition(), SoundEvents.SLIME_SQUISH, SoundSource.PLAYERS, 0.75f, 1.3f);
                    notes.append("§a身体变得像果冻尾巴般 Q 弹抗摔（8 分钟）");
                }
                case CHORUS_BLINK -> {
                    entity.addEffect(new MobEffectInstance(MobEffects.SPEED, 9600, 1));
                    entity.addEffect(new MobEffectInstance(MobEffects.JUMP_BOOST, 9600, 1));
                    double ang = rand.nextDouble() * Math.PI * 2.0;
                    double dist = 3.0 + rand.nextDouble() * 3.0;
                    double tx = entity.getX() + Math.cos(ang) * dist;
                    double tz = entity.getZ() + Math.sin(ang) * dist;
                    BlockPos dest = BlockPos.containing(tx, entity.getY(), tz);
                    if (level.getBlockState(dest).isAir() && level.getBlockState(dest.above()).isAir()) {
                        entity.teleportTo(tx, entity.getY(), tz);
                        level.sendParticles(ParticleTypes.PORTAL, tx, entity.getY() + 0.9, tz, 22, 0.4, 0.6, 0.4, 0.1);
                        level.playSound(null, dest, SoundEvents.CHORUS_FRUIT_TELEPORT, SoundSource.PLAYERS, 0.8f, 1.15f);
                    }
                    notes.append("§5嗖！紫颂风味让你原地闪现了一下！");
                }
                case AROMA_FEAST -> {
                    int shared = 0;
                    for (Player ally : level.getEntitiesOfClass(Player.class, entity.getBoundingBox().inflate(10.0), Player::isAlive)) {
                        ally.heal(6.0f);
                        ally.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 1200, 1));
                        ally.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 3600, 1));
                        ally.addEffect(new MobEffectInstance(JREffects.Companion.getWARM_BELLY_EFFECT(), 4800, 0));
                        level.sendParticles(ParticleTypes.HEART, ally.getX(), ally.getY() + 1.2, ally.getZ(), 8, 0.4, 0.3, 0.4, 0.03);
                        shared++;
                    }
                    notes.append("§e香飘十里！周围 ").append(shared).append(" 位同伴共享暖腹回血护盾");
                }
                case GOLDEN_TREASURE -> {
                    entity.addEffect(new MobEffectInstance(MobEffects.LUCK, 12000, 1));
                    entity.addEffect(new MobEffectInstance(MobEffects.HERO_OF_THE_VILLAGE, 6000, 0));
                    ItemStack loot = rand.nextBoolean()
                            ? new ItemStack(Items.GOLD_INGOT, 2 + rand.nextInt(3))
                            : new ItemStack(Items.EMERALD, 1 + rand.nextInt(3));
                    if (entity instanceof Player p && p.getInventory().add(loot)) {
                        // added
                    } else {
                        dropBonus(level, entity.blockPosition(), loot);
                    }
                    level.playSound(null, entity.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.9f, 1.5f);
                    notes.append("§6叮当！从金胃里吃出了 ").append(loot.getCount()).append(" 个").append(loot.getHoverName().getString());
                }
                case STINK_NOVA -> {
                    entity.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 9600, 1));
                    int hit = 0;
                    for (LivingEntity mob : level.getEntitiesOfClass(LivingEntity.class,
                            entity.getBoundingBox().inflate(8.0), e -> e != entity && e.isAlive() && e instanceof Enemy)) {
                        mob.addEffect(new MobEffectInstance(MobEffects.POISON, 260, 1));
                        mob.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 300, 1));
                        mob.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 140, 0));
                        Vec3 push = mob.position().subtract(entity.position()).multiply(1, 0, 1);
                        if (push.lengthSqr() > 0.01) {
                            Vec3 v = push.normalize().scale(0.85);
                            mob.setDeltaMovement(v.x, 0.35, v.z);
                            mob.hurtMarked = true;
                        }
                        hit++;
                    }
                    level.sendParticles(CURSED_DUST, entity.getX(), entity.getY() + 0.9, entity.getZ(), 32, 1.8, 0.6, 1.8, 0.06);
                    level.playSound(null, entity.blockPosition(), SoundEvents.SLIME_SQUISH, SoundSource.PLAYERS, 1.0f, 0.55f);
                    notes.append("§2腐胺核爆震退了周围 ").append(hit).append(" 只怪物！");
                }
                case SPEED_FRENZY -> {
                    entity.addEffect(new MobEffectInstance(MobEffects.SPEED, 12000, 1));
                    entity.addEffect(new MobEffectInstance(MobEffects.HASTE, 12000, 1));
                    entity.addEffect(new MobEffectInstance(MobEffects.DOLPHINS_GRACE, 6000, 0));
                    notes.append("§3极速暴食：10 分钟移速/挖掘全开！");
                }
                case LILY_AURA -> {
                    entity.addEffect(new MobEffectInstance(JREffects.Companion.getLILY_PHEROMONE_EFFECT(), 6000, 0));
                    entity.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 1800, 1));
                    level.sendParticles(ParticleTypes.CHERRY_LEAVES, entity.getX(), entity.getY() + 1.1, entity.getZ(), 24, 0.8, 0.6, 0.8, 0.04);
                    notes.append("§d散发浓郁百合花香（5 分钟）");
                }
                case SILKY_GLIDE -> {
                    entity.addEffect(new MobEffectInstance(JREffects.Companion.getLUBRICATING_EFFECT(), 6000, 0));
                    entity.addEffect(new MobEffectInstance(MobEffects.SPEED, 6000, 1));
                    entity.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 6000, 0));
                    notes.append("§f全身丝滑润滑，闪避感拉满（5 分钟）");
                }
                case FEVER_RUSH -> {
                    entity.addEffect(new MobEffectInstance(JREffects.Companion.getESTRUS_EFFECT(), 3600, 0));
                    entity.addEffect(new MobEffectInstance(JREffects.Companion.getSTRONG_EFFECT(), 9600, 1));
                    entity.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 9600, 1));
                    level.sendParticles(ParticleTypes.HEART, entity.getX(), entity.getY() + 1.2, entity.getZ(), 14, 0.5, 0.4, 0.5, 0.03);
                    notes.append("§c浑身燥热沸腾，战力暴涨（8 分钟）");
                }
                case SAGE_ENLIGHTEN -> {
                    entity.addEffect(new MobEffectInstance(JREffects.Companion.getKENJA_TIME_EFFECT(), 3600, 0));
                    entity.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 12000, 0));
                    entity.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 6000, 2));
                    ExperienceOrb.award(level, entity.position(), 35);
                    notes.append("§9进入贤者顿悟状态并获得大量经验！");
                }
            }
        }
        return notes.toString();
    }

    private static void dropBonus(ServerLevel level, BlockPos pos, ItemStack stack) {
        ItemEntity ent = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.95, pos.getZ() + 0.5, stack);
        ent.setDeltaMovement((level.getRandom().nextDouble() - 0.5) * 0.16, 0.34, (level.getRandom().nextDouble() - 0.5) * 0.16);
        level.addFreshEntity(ent);
    }

    private static void broadcastNearby(ServerLevel level, BlockPos pos, double radius, String msg) {
        Component comp = Component.literal(msg);
        for (ServerPlayer sp : level.getPlayers(p -> p.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= radius * radius)) {
            sp.sendSystemMessage(comp);
        }
    }

    private static String chefName(@Nullable Player chef) {
        return chef != null ? chef.getDisplayName().getString() : "神秘大厨";
    }
}
