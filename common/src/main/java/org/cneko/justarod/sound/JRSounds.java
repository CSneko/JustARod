package org.cneko.justarod.sound;

import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import org.cneko.justarod.Justarod;

/**
 * 本模组自己的音效事件。
 *
 * <p>26.x 里不需要（也没有）独立的 SoundEvent 注册表：{@code SoundEvent} 只是
 * 「id + 传播距离」的载体，客户端拿到 id 后去 {@code assets/justarod/sounds.json} 查文件。
 * 所以这里用 {@code createVariableRangeEvent} 构造，服务端播给客户端时只发 id。
 *
 * <p>对应资源：{@code assets/justarod/sounds/slime_swallow.ogg}
 * （用 {@code .tmp/slime_sound/gen_swallow.py} 合成的湿黏吞咽声）。
 */
public final class JRSounds {

    /**
     * 手动「吞噬」技能的音效：黏糊糊的吞咽声。
     *
     * <p>刻意不用 {@code ENTITY_GENERIC_EAT} 那类「嚼东西」的声音——需求要的是
     * 「被一层胶质吸进去」的湿声（吸吮 + 咕嘟 + 黏泡破裂 + 收尾闷响）。
     */
    public static final SoundEvent SLIME_SWALLOW =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "slime_swallow"));

    public static final SoundEvent DOLL_SQUEEZE =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "doll_squeeze"));

    public static final SoundEvent PET_PURR = SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "pet_purr"));
    public static final SoundEvent PET_NEKO_VOICE = SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "pet_neko_voice"));

    // ===== 蛔虫感染 / 粉白蛔虫娘 =====
    public static final SoundEvent ASCARIS_BELL =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "ascaris_bell"));
    public static final SoundEvent ASCARIS_RUMBLE =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "ascaris_rumble"));
    public static final SoundEvent ASCARIS_SLITHER =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "ascaris_slither"));
    public static final SoundEvent ASCARIS_GIGGLE =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "ascaris_giggle"));
    public static final SoundEvent ASCARIS_HEARTBEAT =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "ascaris_heartbeat"));

    // ===== 粉白蛔虫娘语气词语音（11 组 / 26 变体） =====
    public static final SoundEvent ASCARIS_VOICE_GREET =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "ascaris_voice_greet"));
    public static final SoundEvent ASCARIS_VOICE_HAPPY =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "ascaris_voice_happy"));
    public static final SoundEvent ASCARIS_VOICE_CURIOUS =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "ascaris_voice_curious"));
    public static final SoundEvent ASCARIS_VOICE_HOP =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "ascaris_voice_hop"));
    public static final SoundEvent ASCARIS_VOICE_SLEEPY =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "ascaris_voice_sleepy"));
    public static final SoundEvent ASCARIS_VOICE_HISS =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "ascaris_voice_hiss"));
    public static final SoundEvent ASCARIS_VOICE_HURT =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "ascaris_voice_hurt"));
    public static final SoundEvent ASCARIS_VOICE_WHIMPER =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "ascaris_voice_whimper"));
    public static final SoundEvent ASCARIS_VOICE_YANDERE_GIGGLE =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "ascaris_voice_yandere_giggle"));
    public static final SoundEvent ASCARIS_VOICE_YANDERE_CLING =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "ascaris_voice_yandere_cling"));
    public static final SoundEvent ASCARIS_VOICE_JEALOUS =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "ascaris_voice_jealous"));

    // ===== 蛆娘专属听觉反差音效（湿润口钩刮擦 / 群聚蠕动 / 围蛹液化 / 温热反刍 / 纯真微铃） =====
    public static final SoundEvent MAGGOT_HOOK_SCRAPE =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "maggot_hook_scrape"));
    public static final SoundEvent MAGGOT_SWARM_WRIGGLE =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "maggot_swarm_wriggle"));
    public static final SoundEvent MAGGOT_PUPATION_LIQUEFY =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "maggot_pupation_liquefy"));
    public static final SoundEvent MAGGOT_REGURGITATE =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "maggot_regurgitate"));
    public static final SoundEvent MAGGOT_PURE_CHIME =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "maggot_pure_chime"));

    public enum MaggotVoice {
        CURIOUS("curious"),
        FEED("feed"),
        CLIMB_HEAD("climb_head"),
        FALL("fall"),
        GET_UP("get_up");

        private final SoundEvent pink;
        private final SoundEvent gray;

        MaggotVoice(String action) {
            pink = SoundEvent.createVariableRangeEvent(
                    Identifier.fromNamespaceAndPath(Justarod.MODID, "maggot_voice_pink_" + action));
            gray = SoundEvent.createVariableRangeEvent(
                    Identifier.fromNamespaceAndPath(Justarod.MODID, "maggot_voice_gray_" + action));
        }

        public SoundEvent sound(boolean wild) {
            return wild ? gray : pink;
        }
    }

    // ===== 蟑螂娘精选配音：6 类极简短语气词 + 19 条高光固定台词一对一原声 =====
    public static final SoundEvent ROACH_COOKIE_GIGGLE =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "roach_cookie_giggle"));
    public static final SoundEvent ROACH_COOKIE_HMPH =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "roach_cookie_hmph"));
    public static final SoundEvent ROACH_COOKIE_STARTLE =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "roach_cookie_startle"));
    public static final SoundEvent ROACH_RIBBON_HMPH =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "roach_ribbon_hmph"));
    public static final SoundEvent ROACH_RIBBON_SHY =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "roach_ribbon_shy"));
    public static final SoundEvent ROACH_RIBBON_STARTLE =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "roach_ribbon_startle"));

    public static final SoundEvent ROACH_LINE_COOKIE_TAME =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "roach_line_cookie_tame"));
    public static final SoundEvent ROACH_LINE_COOKIE_FAMILY =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "roach_line_cookie_family"));
    public static final SoundEvent ROACH_LINE_COOKIE_RESCUE_AFTER =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "roach_line_cookie_rescue_after"));
    public static final SoundEvent ROACH_LINE_COOKIE_LAP_START =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "roach_line_cookie_lap_start"));
    public static final SoundEvent ROACH_LINE_COOKIE_YANDERE_CHEST =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "roach_line_cookie_yandere_chest"));
    public static final SoundEvent ROACH_LINE_COOKIE_SPRAY_IMMUNE =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "roach_line_cookie_spray_immune"));
    public static final SoundEvent ROACH_LINE_COOKIE_CROSSOVER =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "roach_line_cookie_crossover"));

    public static final SoundEvent ROACH_LINE_RIBBON_TAME =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "roach_line_ribbon_tame"));
    public static final SoundEvent ROACH_LINE_RIBBON_FAMILY =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "roach_line_ribbon_family"));
    public static final SoundEvent ROACH_LINE_RIBBON_RESCUE_SPRINT =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "roach_line_ribbon_rescue_sprint"));
    public static final SoundEvent ROACH_LINE_RIBBON_RESCUE_LAVA =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "roach_line_ribbon_rescue_lava"));
    public static final SoundEvent ROACH_LINE_RIBBON_RESCUE_AFTER =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "roach_line_ribbon_rescue_after"));
    public static final SoundEvent ROACH_LINE_RIBBON_RESCUE_COMFORT =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "roach_line_ribbon_rescue_comfort"));
    public static final SoundEvent ROACH_LINE_RIBBON_LAP_START =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "roach_line_ribbon_lap_start"));
    public static final SoundEvent ROACH_LINE_RIBBON_YANDERE_LOCK =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "roach_line_ribbon_yandere_lock"));
    public static final SoundEvent ROACH_LINE_RIBBON_YANDERE_MELT =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "roach_line_ribbon_yandere_melt"));
    public static final SoundEvent ROACH_LINE_RIBBON_SPRAY_IMMUNE =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "roach_line_ribbon_spray_immune"));
    public static final SoundEvent ROACH_LINE_RIBBON_CROSSOVER =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "roach_line_ribbon_crossover"));
    public static final SoundEvent ROACH_LINE_RIBBON_SKY_DROP_LIFT =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "roach_line_ribbon_sky_drop_lift"));
    public static final SoundEvent ROACH_LINE_RIBBON_SKY_DROP_CATCH =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "roach_line_ribbon_sky_drop_catch"));
    public static final SoundEvent ROACH_LINE_RIBBON_SKY_DROP_SORRY =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "roach_line_ribbon_sky_drop_sorry"));

    // ===== 玩家体内生殖道 / 子宫 ASMR 氛围音效 =====
    public static final SoundEvent BODY_WOMB_AMBIENCE =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "body_womb_ambience"));
    public static final SoundEvent BODY_WOMB_HEARTBEAT =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "body_womb_heartbeat"));
    public static final SoundEvent BODY_WOMB_CONTRACTION =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "body_womb_contraction"));
    public static final SoundEvent BODY_CERVIX_DILATE =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "body_cervix_dilate"));

    // ===== 玩家体内呼吸道 / 双肺生理声景 =====
    public static final SoundEvent BODY_LUNG_INHALE =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "body_lung_inhale"));
    public static final SoundEvent BODY_LUNG_EXHALE =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "body_lung_exhale"));
    public static final SoundEvent BODY_LUNG_COUGH =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "body_lung_cough"));
    public static final SoundEvent BODY_VOCAL_HUM =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "body_vocal_hum"));

    // ===== 玩家体内泌尿道 / 膀胱收缩与排尿声景 =====
    public static final SoundEvent BODY_BLADDER_DRIP =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "body_bladder_drip"));
    public static final SoundEvent BODY_BLADDER_CONTRACT =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "body_bladder_contract"));
    public static final SoundEvent BODY_URINATION_STREAM =
            SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Justarod.MODID, "body_urination_stream"));

    private JRSounds() {
    }
}
