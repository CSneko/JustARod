package org.cneko.justarod.scale;

import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import org.cneko.justarod.JRAttributes;
import org.cneko.justarod.Justarod;
import org.cneko.justarod.body.BodyWorld;
import org.cneko.justarod.config.JRConfig;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 玩家「萌态体型」(justarod:player.cute_scale) 统一物理控制器：
 * - 不修改头身比例（尊重前置模组自带体型模型），仅做丝滑缩放插值与符合直觉的物理曲线联动；
 * - 解决原版直接改 minecraft:scale 时视角狂晃、速度过快/过慢、跳跃失衡、卡半砖、第三人称相机过远等痛点；
 * - 所有衍生修改均为瞬态修饰符（TRANSIENT），恢复 1.0 后自动完全卸载、零残留。
 */
public final class CuteScaleController {

    public static final float MIN_SCALE = 0.25f;
    public static final float MAX_SCALE = 4.0f;
    private static final double BODY_MIN_SCALE = 1.0;
    private static final double BODY_MAX_SCALE = 1.10;
    /** 体型 <= 此阈值时，可被粉白蛔虫娘捧起安放在胸口上 */
    public static final float CHEST_RIDE_MAX_SCALE = 0.65f;
    /** 骑在胸口上时若长大超过此阈值则自动温柔放回地面 */
    public static final float CHEST_RIDE_DISMOUNT_SCALE = 0.72f;

    private static final Identifier MOD_SCALE = id("cute_scale_size");
    private static final Identifier MOD_BODY_SCALE = id("inside_body_size");
    private static final Identifier MOD_REBIRTH_SCALE = id("rebirth_newborn_size");
    private static final Identifier MOD_SEQUENCE_SCALE = id("body_entry_sequence_size");
    private static final Identifier MOD_SPEED = id("cute_scale_speed");
    private static final Identifier MOD_JUMP = id("cute_scale_jump");
    private static final Identifier MOD_GRAVITY = id("cute_scale_gravity");
    private static final Identifier MOD_STEP = id("cute_scale_step");
    private static final Identifier MOD_FALL_DMG = id("cute_scale_fall_dmg");
    private static final Identifier MOD_SAFE_FALL = id("cute_scale_safe_fall");
    private static final Identifier MOD_BLOCK_REACH = id("cute_scale_block_reach");
    private static final Identifier MOD_ENTITY_REACH = id("cute_scale_entity_reach");
    private static final Identifier MOD_CAMERA_DIST = id("cute_scale_camera_dist");

    private static final Map<UUID, Float> SMOOTH_SCALE = new ConcurrentHashMap<>();
    private static final Map<UUID, NewbornScaleState> NEWBORN_SCALES = new ConcurrentHashMap<>();
    private static final Map<UUID, Float> SEQUENCE_SCALES = new ConcurrentHashMap<>();

    private static final class NewbornScaleState {
        final float targetMultiplier;
        int remainingTicks;

        NewbornScaleState(float targetMultiplier, int remainingTicks) {
            this.targetMultiplier = targetMultiplier;
            this.remainingTicks = remainingTicks;
        }
    }

    private CuteScaleController() {
    }

    /** 赋予再分娩后的临时迷你「新生体型」（瞬态修饰符，不影响玩家原 cute_scale，可随时 /body grow 解除）。 */
    public static void applyNewbornScale(Player player, float targetMultiplier, int durationTicks) {
        if (player == null || durationTicks <= 0) return;
        float clamped = Mth.clamp(targetMultiplier, 0.45f, 0.95f);
        NEWBORN_SCALES.put(player.getUUID(), new NewbornScaleState(clamped, durationTicks));
        refreshBodyScale(player);
    }

    public static boolean clearNewbornScale(Player player) {
        if (player == null) return false;
        boolean removed = NEWBORN_SCALES.remove(player.getUUID()) != null;
        if (removed) {
            removeModifier(player, Attributes.SCALE, MOD_REBIRTH_SCALE);
            refreshBodyScale(player);
        }
        return removed;
    }

    public static boolean hasNewbornScale(UUID uuid) {
        return NEWBORN_SCALES.containsKey(uuid);
    }

    /** 进入动画期间的临时瞬态缩放覆盖（不改动玩家原本的 cute_scale，动画结束立即卸载）。 */
    public static void setSequenceScale(Player player, float targetMultiplier) {
        if (player == null) return;
        SEQUENCE_SCALES.put(player.getUUID(), Mth.clamp(targetMultiplier, 0.28f, 1.0f));
        refreshBodyScale(player);
    }

    public static void clearSequenceScale(Player player) {
        if (player == null) return;
        if (SEQUENCE_SCALES.remove(player.getUUID()) != null) {
            removeModifier(player, Attributes.SCALE, MOD_SEQUENCE_SCALE);
            refreshBodyScale(player);
        }
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(Justarod.MODID, path);
    }

    /** 读取玩家当前的萌态体型属性值（非玩家生物回退原版 scale） */
    public static float getCuteScale(LivingEntity entity) {
        if (entity == null) return 1.0f;
        if (entity instanceof Player) {
            AttributeInstance attr = entity.getAttribute(JRAttributes.Companion.getPLAYER_CUTE_SCALE());
            if (attr != null) {
                return Mth.clamp((float) attr.getValue(), MIN_SCALE, MAX_SCALE);
            }
        }
        return entity.getScale();
    }

    /** 是否足够娇小，可以被蛔虫娘捧到胸口上 */
    public static boolean isSmallEnoughForChest(LivingEntity entity) {
        if (entity == null) return false;
        return getCuteScale(entity) <= CHEST_RIDE_MAX_SCALE || entity.getScale() <= CHEST_RIDE_MAX_SCALE;
    }

    /** 供客户端防抖混合器使用：当前实际生效的体型比例 */
    public static float getEffectiveClientScale(Player player) {
        if (player == null) return 1.0f;
        AttributeInstance attr = player.getAttribute(JRAttributes.Companion.getPLAYER_CUTE_SCALE());
        if (attr != null && Math.abs(attr.getValue() - 1.0) > 0.005) {
            return Mth.clamp(player.getScale(), MIN_SCALE, MAX_SCALE);
        }
        return player.getScale();
    }

    /** 服务端每 Tick 丝滑插值并同步联动全部物理修饰符 */
    public static void tickPlayer(Player player) {
        if (player.level().isClientSide()) return;
        NewbornScaleState nb = NEWBORN_SCALES.get(player.getUUID());
        if (nb != null) {
            if (!player.isAlive() || --nb.remainingTicks <= 0) {
                NEWBORN_SCALES.remove(player.getUUID());
                removeModifier(player, Attributes.SCALE, MOD_REBIRTH_SCALE);
                if (player instanceof net.minecraft.server.level.ServerPlayer sp && sp.isAlive()) {
                    sp.sendOverlayMessage(net.minecraft.network.chat.Component.literal(
                            "§d「新生余韵」渐渐褪去，你暖融融地恢复了原本的体型~"));
                }
            }
        }
        AttributeInstance cuteAttr = player.getAttribute(JRAttributes.Companion.getPLAYER_CUTE_SCALE());
        if (cuteAttr == null) return;

        float target = Mth.clamp((float) cuteAttr.getValue(), MIN_SCALE, MAX_SCALE);
        float current = SMOOTH_SCALE.getOrDefault(player.getUUID(), target);

        // 丝滑过渡，避免单次注射生长/逆生长剂时眼高与碰撞箱瞬间跳变
        float diff = target - current;
        if (Math.abs(diff) <= 0.004f) {
            current = target;
        } else {
            float step = Mth.clamp(diff * 0.22f, -0.055f, 0.055f);
            if (Math.abs(step) < 0.004f) {
                step = Math.copySign(0.004f, diff);
            }
            current += step;
        }
        SMOOTH_SCALE.put(player.getUUID(), current);

        if (Math.abs(current - 1.0f) < 0.003f && Math.abs(target - 1.0f) < 0.003f) {
            SMOOTH_SCALE.remove(player.getUUID());
            current = 1.0f;
        }
        applyScale(player, current);
    }

    /** 立即设置基础值并立刻对齐（供测试与指令使用） */
    public static void setCuteScaleImmediate(Player player, double targetScale) {
        AttributeInstance cuteAttr = player.getAttribute(JRAttributes.Companion.getPLAYER_CUTE_SCALE());
        if (cuteAttr == null) return;
        float clamped = Mth.clamp((float) targetScale, MIN_SCALE, MAX_SCALE);
        cuteAttr.setBaseValue(clamped);
        SMOOTH_SCALE.put(player.getUUID(), clamped);
        if (Math.abs(clamped - 1.0f) < 0.003f) {
            SMOOTH_SCALE.remove(player.getUUID());
            clamped = 1.0f;
        }
        applyScale(player, clamped);
    }

    public static void refreshBodyScale(Player player) {
        float before = player.getScale();
        applyScale(player, SMOOTH_SCALE.getOrDefault(player.getUUID(), getCuteScale(player)));
        if (before != player.getScale()) player.refreshDimensions();
    }

    public static void onPlayerRemoved(UUID uuid) {
        SMOOTH_SCALE.remove(uuid);
        NEWBORN_SCALES.remove(uuid);
        SEQUENCE_SCALES.remove(uuid);
    }

    private static void applyScale(Player player, float scale) {
        if (scale == 1.0f) {
            removeModifier(player, Attributes.SCALE, MOD_SCALE);
        } else {
            putTransient(player, Attributes.SCALE, MOD_SCALE, scale - 1.0,
                    AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        }
        boolean insideBody = player.isAlive() && player.level().dimension().equals(BodyWorld.DIMENSION) && JRConfig.isInsideBodyEnabled();
        Float seqMult = insideBody ? null : SEQUENCE_SCALES.get(player.getUUID());
        if (seqMult != null) {
            putTransient(player, Attributes.SCALE, MOD_SEQUENCE_SCALE, seqMult - 1.0,
                    AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        } else {
            removeModifier(player, Attributes.SCALE, MOD_SEQUENCE_SCALE);
        }
        NewbornScaleState nb = (insideBody || seqMult != null) ? null : NEWBORN_SCALES.get(player.getUUID());
        if (nb != null) {
            putTransient(player, Attributes.SCALE, MOD_REBIRTH_SCALE, nb.targetMultiplier - 1.0,
                    AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        } else {
            removeModifier(player, Attributes.SCALE, MOD_REBIRTH_SCALE);
        }
        if (insideBody) {
            limitBodyScale(player);
            scale = player.getScale();
        } else {
            removeModifier(player, Attributes.SCALE, MOD_BODY_SCALE);
            if (nb != null || seqMult != null) {
                scale = player.getScale();
            }
        }
        if (Math.abs(scale - 1.0f) < 0.003f) {
            clearMovementModifiers(player);
        } else {
            applyDerivedModifiers(player, scale);
        }
    }

    private static void limitBodyScale(Player player) {
        AttributeInstance attribute = player.getAttribute(Attributes.SCALE);
        if (attribute == null) return;
        AttributeModifier current = attribute.getModifier(MOD_BODY_SCALE);
        double effective = attribute.getValue();
        if (current == null && effective >= BODY_MIN_SCALE && effective <= BODY_MAX_SCALE) return;

        // Match Minecraft's attribute order, excluding the temporary correction itself.
        double additive = attribute.getBaseValue();
        double baseMultiplier = 1.0;
        double totalMultiplier = 1.0;
        for (AttributeModifier modifier : attribute.getModifiers()) {
            if (modifier.is(MOD_BODY_SCALE)) continue;
            switch (modifier.operation()) {
                case ADD_VALUE -> additive += modifier.amount();
                case ADD_MULTIPLIED_BASE -> baseMultiplier += modifier.amount();
                case ADD_MULTIPLIED_TOTAL -> totalMultiplier *= 1.0 + modifier.amount();
            }
        }
        double multiplier = baseMultiplier * totalMultiplier;
        double naturalScale = additive * multiplier;
        double boundedScale = Mth.clamp(naturalScale, BODY_MIN_SCALE, BODY_MAX_SCALE);
        double correction = (boundedScale - naturalScale) / multiplier;
        if (naturalScale == boundedScale || !Double.isFinite(correction)) {
            if (current != null) attribute.removeModifier(MOD_BODY_SCALE);
        } else if (current == null || Math.abs(current.amount() - correction) > 1.0e-9) {
            attribute.addOrUpdateTransientModifier(new AttributeModifier(
                    MOD_BODY_SCALE, correction, AttributeModifier.Operation.ADD_VALUE));
        }
    }

    private static void applyDerivedModifiers(Player player, float s) {
        // 2. 移动速度：亚线性曲线 s^0.42（缩小时轻快可控不乱窜，放大时沉稳不龟速）
        double speedFactor = Math.pow(s, 0.42) - 1.0;
        putTransient(player, Attributes.MOVEMENT_SPEED, MOD_SPEED, speedFactor, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);

        // 3. 跳跃高度：s^0.30（缩小时不再一跳四层楼，保留轻巧跳跃感）
        double jumpFactor = Math.pow(s, 0.30) - 1.0;
        putTransient(player, Attributes.JUMP_STRENGTH, MOD_JUMP, jumpFactor, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);

        // 4. 重力微调：缩小时略微轻盈柔和（s^0.20）
        double gravFactor = Math.pow(s, 0.20) - 1.0;
        putTransient(player, Attributes.GRAVITY, MOD_GRAVITY, gravFactor, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);

        // 5. 跨步高度：缩小时保底 0.52（丝滑走上台阶与半砖不卡脚），放大时最高 2.2（巨人一步跨整格）
        double desiredStep = (s < 1.0f)
                ? Math.max(0.52, 0.6 * Math.pow(s, 0.18))
                : Math.min(2.2, 0.6 * Math.pow(s, 0.85));
        putTransient(player, Attributes.STEP_HEIGHT, MOD_STEP, desiredStep - 0.6, AttributeModifier.Operation.ADD_VALUE);

        // 6. 摔落伤害与安全摔落：娇小体型如小猫般轻盈耐摔
        double fallDmgFactor = Mth.clamp(Math.pow(s, 0.85) - 1.0, -0.78, 0.6);
        putTransient(player, Attributes.FALL_DAMAGE_MULTIPLIER, MOD_FALL_DMG, fallDmgFactor, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        double safeFallDelta = (s < 1.0f) ? (1.0 - s) * 1.6 : (s - 1.0) * 1.4;
        putTransient(player, Attributes.SAFE_FALL_DISTANCE, MOD_SAFE_FALL, safeFallDelta, AttributeModifier.Operation.ADD_VALUE);

        // 7. 方块/实体交互距离：柔和缩放 s^0.35（保留袖珍临场感又不至于摸不到箱子）
        double reachFactor = Math.pow(s, 0.35) - 1.0;
        putTransient(player, Attributes.BLOCK_INTERACTION_RANGE, MOD_BLOCK_REACH, reachFactor, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        putTransient(player, Attributes.ENTITY_INTERACTION_RANGE, MOD_ENTITY_REACH, reachFactor, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);

        // 8. 第三人称相机拉距：缩小时自动拉近（0.25x -> 约 1.5 格），主角清晰可见不再缩成一个小点
        double camFactor = Mth.clamp(Math.pow(s, 0.72) - 1.0, -0.65, 1.35);
        putTransient(player, Attributes.CAMERA_DISTANCE, MOD_CAMERA_DIST, camFactor, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
    }

    private static void clearMovementModifiers(Player player) {
        removeModifier(player, Attributes.MOVEMENT_SPEED, MOD_SPEED);
        removeModifier(player, Attributes.JUMP_STRENGTH, MOD_JUMP);
        removeModifier(player, Attributes.GRAVITY, MOD_GRAVITY);
        removeModifier(player, Attributes.STEP_HEIGHT, MOD_STEP);
        removeModifier(player, Attributes.FALL_DAMAGE_MULTIPLIER, MOD_FALL_DMG);
        removeModifier(player, Attributes.SAFE_FALL_DISTANCE, MOD_SAFE_FALL);
        removeModifier(player, Attributes.BLOCK_INTERACTION_RANGE, MOD_BLOCK_REACH);
        removeModifier(player, Attributes.ENTITY_INTERACTION_RANGE, MOD_ENTITY_REACH);
        removeModifier(player, Attributes.CAMERA_DISTANCE, MOD_CAMERA_DIST);
    }

    private static void putTransient(Player player, Holder<Attribute> attr, Identifier modId,
                                     double amount, AttributeModifier.Operation op) {
        AttributeInstance inst = player.getAttribute(attr);
        if (inst == null) return;
        AttributeModifier existing = inst.getModifier(modId);
        if (existing != null && Math.abs(existing.amount() - amount) < 0.0005 && existing.operation() == op) {
            return;
        }
        inst.addOrUpdateTransientModifier(new AttributeModifier(modId, amount, op));
    }

    private static void removeModifier(Player player, Holder<Attribute> attr, Identifier modId) {
        AttributeInstance inst = player.getAttribute(attr);
        if (inst != null && inst.hasModifier(modId)) {
            inst.removeModifier(modId);
        }
    }
}
