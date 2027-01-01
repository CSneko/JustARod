package org.cneko.justarod.roach;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.RandomSource;
import org.cneko.justarod.sound.JRSounds;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * 蟑螂娘（曲奇 / 绯缎）头顶气泡多变体台词库。
 *
 * <p>每个事件均准备 3~4 条风格一致的变体台词，配合 {@link #pick} 避免连续重复同一句；
 * 纯角色对白统一走头顶会话气泡，不挤占聊天框。
 */
public final class RoachDialogue {

    private RoachDialogue() {
    }

    public static String pick(CockroachEntity roach, String[] cookiePool, String[] ribbonPool) {
        return pick(roach, roach.isRibbon() ? ribbonPool : cookiePool);
    }

    public static String pick(CockroachEntity roach, String[] pool) {
        if (pool == null || pool.length == 0) {
            return "";
        }
        if (pool.length == 1) {
            return pool[0];
        }
        RandomSource random = roach.getRandom();
        String last = roach.getLastSpokenLine();
        String chosen = pool[random.nextInt(pool.length)];
        for (int i = 0; i < 4 && chosen.equals(last); i++) {
            chosen = pool[random.nextInt(pool.length)];
        }
        return chosen;
    }

    public static String[] pickSleepBickerSet(RandomSource random) {
        return SLEEP_BICKER_SETS[random.nextInt(SLEEP_BICKER_SETS.length)];
    }

    // ===== 1. 蹲姿喂食探头 =====
    public static final String[] CHEST_PEEK_FEED_COOKIE = {
            "§e「杂鱼人类居然主动上供曲奇？嘿嘿，真好骗呀~」",
            "§e「唔姆唔姆~ 看在你这么乖的份上，今天就不咬你袜子啦♡」",
            "§e「嘶溜——！还有没有呀？再多拿一点出来嘛~」",
            "§e「算你懂事！偷偷塞进来，不许告诉老姐哦♡」"
    };
    public static final String[] CHEST_PEEK_FEED_RIBBON = {
            "§d「……哼，算你这笨蛋还挺识相。」",
            "§d「别、别以为一块零食就能收买我……味道还行就是了。」",
            "§d「放那儿就行了，不准盯着箱缝看！」",
            "§d「……拿过来了。下次记得选没那么甜的。」"
    };

    // ===== 2. 驯服成功（固定高光台词，精准原声配音） =====
    public static final String[] TAME_SUCCESS_COOKIE = {
            "§e「哼哼~ 杂鱼主人以后可要天天准备饼干哦！不准赶我们走啦♡」"
    };
    public static final String[] TAME_SUCCESS_RIBBON = {
            "§d「别误会！只是看你一个人住这破屋子太可怜了，才勉强留下来而已！」"
    };

    // ===== 3. 野生喂食 =====
    public static final String[] WILD_FEED_COOKIE = {
            "§e「哇啊，笨蛋人类真的乖乖进贡甜点啦♡」",
            "§e「咔嚓咔嚓~ 甜丝丝的，你其实也没那么讨厌嘛~」",
            "§e「再、再来一块嘛！曲奇就勉强记住你的脸哦♡」",
            "§e「好香哦~ 要不要再多贿赂曲奇一点呀？」"
    };
    public static final String[] WILD_FEED_RIBBON = {
            "§d「……哼，味道勉强还行吧。」",
            "§d「无事献殷勤……不过既然递过来了，我就收下了。」",
            "§d「别靠那么近！吃是吃了，不代表我信任你。」",
            "§d「……比箱子角落里的纸片好吃一点点。」"
    };

    // ===== 4. 驯服后日常喂食 =====
    public static final String[] TAMED_FEED_COOKIE = {
            "§e「唔姆唔姆~ 杂鱼主人喂的东西最甜啦♡」",
            "§e「嚼嚼~ 主人自己吃了吗？曲奇分你一半好不好？」",
            "§e「啊呜！曲奇好幸福呀~」"
    };
    public static final String[] TAMED_FEED_RIBBON = {
            "§d「……谢谢。你别光顾着喂我啊，笨蛋。」",
            "§d「哼，今天的手艺倒是挺合胃口的。」",
            "§d「……就吃这一口。别一直盯着我看啦。」"
    };

    // ===== 5. 满羁绊家人喂食 =====
    public static final String[] FAMILY_FEED_COOKIE = {
            "§e「嘿嘿~ 最喜欢杂鱼主人啦，以后每天都要一起吃曲奇哦♡」",
            "§e「啊呜~ 和主人待在一起，连空气都是甜丝丝的呢♡」",
            "§e「要是有一天没吃上主人给的曲奇，曲奇会闹脾气的哦~」",
            "§e「主人亲手递过来的味道，怎么吃都吃不够啦♡」"
    };
    public static final String[] FAMILY_FEED_RIBBON = {
            "§d「……谢、谢谢。下次你也记得留一份给自己啊，笨蛋。」",
            "§d「每天被你这么惯着，我都快离不开了……你要负责的。」",
            "§d「……嗯，好吃。因为是你给的。」",
            "§d「笨蛋，少拿零食讨好我……不过，今天我很开心。」"
    };

    // ===== 6. 温柔摸头（普通驯服） =====
    public static final String[] PET_NORMAL_COOKIE = {
            "§e「嘿嘿~ 杂鱼主人的手好暖和，再多摸一会儿嘛♡」",
            "§e「呜哇~ 触角根被摸得酥酥麻麻的啦……」",
            "§e「呼噜噜~ 不许停！再摸两下嘛♡」",
            "§e「嘿嘿，曲奇今天是不是最乖的小可爱呀~」"
    };
    public static final String[] PET_NORMAL_RIBBON = {
            "§d「喂、喂！别随便摸女孩子的头啊笨蛋……」",
            "§d「……就、就允许你碰三秒钟哦。手别乱动。」",
            "§d「哼，头发都要被你揉乱了……不过还不算讨厌。」",
            "§d「笨蛋，触角很敏感的啦……别笑了！」"
    };

    // ===== 7. 温柔摸头（真正的家人） =====
    public static final String[] PET_FAMILY_COOKIE = {
            "§e「最喜欢主人摸曲奇的头了~ 触角都要软掉啦♡」",
            "§e「呼噜噜~ 主人的掌心是曲奇最安心的地方哦♡」",
            "§e「再靠近一点嘛~ 曲奇想一直闻着主人的味道♡」",
            "§e「全世界只有主人可以这样摸曲奇的触角哦！」"
    };
    public static final String[] PET_FAMILY_RIBBON = {
            "§d「……就给你摸一下下，不许告诉曲奇。笨蛋。」",
            "§d「……真拿你没办法。把手借我靠一会儿。」",
            "§d「只要是你的话，一直这么摸也没关系……才不是撒娇。」",
            "§d「……好暖和。别突然把手拿开啊。」"
    };

    // ===== 8. 摸头哄好醋意 =====
    public static final String[] PET_SOOTHE_JEALOUS_COOKIE = {
            "§e「嘿嘿~ 主人还是最在意曲奇嘛♡ 刚才的账一笔勾销啦~」",
            "§e「唔……再多摸两下！不然曲奇还要记小本本哦♡」",
            "§e「知道错就好啦~ 以后眼里只准装下曲奇一个人哦♡」",
            "§e「呼噜~ 被主人好好哄着，刚才的小脾气一下就没啦♡」"
    };
    public static final String[] PET_SOOTHE_JEALOUS_RIBBON = {
            "§d「……哼，算你识相。记住，你只能对我一个人这么温柔。」",
            "§d「下次再当着我的面乱看别处，就没这么好哄了……笨蛋。」",
            "§d「……知道来哄我了？哼，那我就勉强原谅你这一次。」",
            "§d「别松手……再陪我多待一会儿，我就消气。」"
    };

    // ===== 9. 羁绊突破 100 高光（固定高光台词，精准原声配音） =====
    public static final String[] FAMILY_MILESTONE_COOKIE = {
            "§e「耶！曲奇和主人现在是真正的一家人啦♡ 永远不分开哦！」"
    };
    public static final String[] FAMILY_MILESTONE_RIBBON = {
            "§d「……真是拿你没办法。以后这里就是我们的家了，笨蛋。」"
    };

    // ===== 10. 钻被窝争床位拌嘴（三句成套） =====
    public static final String[][] SLEEP_BICKER_SETS = {
            {
                    "§e「老姐让开！今天轮到曲奇睡里面贴着主人啦♡」",
                    "§d「哈？你昨晚踢被子差点把人踹下去！我睡外侧才不是想挨着笨蛋！」",
                    "§e「哼~ 姐姐耳朵都红透了还在嘴硬♡」"
            },
            {
                    "§e「嘻嘻，左边的位置已经写上曲奇的名字啦~」",
                    "§d「那右边归我，半夜有响动我方便挡在前面……不许靠太近。」",
                    "§e「那曲奇可要钻到主人怀里把姐姐挤走咯♡」"
            },
            {
                    "§e「主人睡中间好暖和呀~ 老姐你别跟我抢被角！」",
                    "§d「明明是你先抢的！……算了，笨蛋，别着凉了。」",
                    "§e「嘿嘿，三个人挤在一起才像一家人嘛♡」"
            }
    };

    // ===== 11. 单人陪睡 =====
    public static final String[] SLEEP_SOLO_COOKIE = {
            "§e「嘻嘻，姐姐不在的话，主人的被窝归曲奇独享啦♡」",
            "§e「晚安呀杂鱼主人~ 曲奇会紧紧抓着你衣角睡的哦♡」",
            "§e「呼呼~ 贴着主人睡最舒服了，梦里也要给曲奇留位置哦♡」"
    };
    public static final String[] SLEEP_SOLO_RIBBON = {
            "§d「……别误会，只是晚上地板太凉了。你不许乱动。」",
            "§d「今晚我来守着你睡……闭上眼睛吧，笨蛋。」",
            "§d「……才不是怕你做噩梦。睡着了就不准踢被子。」"
    };

    // ===== 12. 清晨早安 =====
    public static final String[] WAKE_UP_COOKIE = {
            "§e「早安呀懒虫主人~ 枕边放了暖乎乎的早安曲奇哦♡」",
            "§e「太阳晒屁股啦！快吃曲奇给你烤的早点吧~」",
            "§e「主人昨晚睡得像小猪一样呢~ 呼呼，早安♡」",
            "§e「醒啦？今天也要平平安安回来找曲奇哦♡」"
    };
    public static final String[] WAKE_UP_RIBBON = {
            "§d「……起床了？桌上的曲奇只是烤多了而已，快吃。」",
            "§d「早安，笨蛋。昨晚没着凉吧？」",
            "§d「……刚热好的，趁暖吃掉再出门。」",
            "§d「睡醒了就精神点，别在外面迷糊受伤了。」"
    };

    // ===== 13. 等你回家（平时） =====
    public static final String[] HOMECOMING_NORMAL_COOKIE = {
            "§e「欢迎回来主人♡ 曲奇才没有想你呢……只是有点无聊啦！」",
            "§e「终于回来啦~ 曲奇的触角老远就闻到你的味道咯♡」",
            "§e「主人回家啦！快让曲奇蹭蹭充充电~」",
            "§e「叮咚~ 欢迎回到只属于我们的家♡」"
    };
    public static final String[] HOMECOMING_NORMAL_RIBBON = {
            "§d「哼，舍得回来了？屋里帮你留了吃的，别饿死了。」",
            "§d「……欢迎回来。下次出门早点说一声啊，笨蛋。」",
            "§d「才不是特意在门口等的……只是顺路检查一下门锁。」",
            "§d「回来了就好。快把外头的灰拍掉进来歇着。」"
    };

    // ===== 14. 等你回家（雨夜） =====
    public static final String[] HOMECOMING_RAIN_NIGHT_COOKIE = {
            "§e「淋成落汤鸡的主人终于回来啦~ 曲奇等你好久呢♡」",
            "§e「外面好黑好吵呀，幸好主人平安回到曲奇身边了♡」",
            "§e「呼——听到脚步声我就冲过来啦！快进来擦擦雨水吧~」",
            "§e「这么晚才回来，曲奇差点担心得睡不着觉了啦♡」"
    };
    public static final String[] HOMECOMING_RAIN_NIGHT_RIBBON = {
            "§d「……才不是在等你。外面雨声太吵了，快去烤火吧笨蛋。」",
            "§d「淋得湿漉漉的像什么样子……快进屋，别感冒了。」",
            "§d「黑灯瞎火跑外面那么久，真让人操心……回来了就好。」",
            "§d「快点坐下来暖暖身子，炉子的火我刚给你添过。」"
    };

    // ===== 15. 等你回家（残血受伤） =====
    public static final String[] HOMECOMING_INJURED_COOKIE = {
            "§e「笨蛋怎么受伤了呀！快吃曲奇塞给你的暖心曲奇啦！」",
            "§e「呜哇！好多伤……主人快坐下，曲奇好心疼哦♡」",
            "§e「谁欺负主人了？曲奇叫姐姐去撕碎它！先吃块曲奇嘛~」",
            "§e「快张嘴啊呜——吃了曲奇就不疼啦，不许再逞强了哦！」"
    };
    public static final String[] HOMECOMING_INJURED_RIBBON = {
            "§d「搞得浑身是伤的笨蛋……快回屋歇着，今晚门口我来守！」",
            "§d「……你怎么总是不知道爱惜自己？坐着别动，我看着你。」",
            "§d「伤成这样还乱跑……下次出门把我也带上，听见没？」",
            "§d「真是的，让人一点也放不下心……快点好起来啊。」"
    };

    // ===== 16. 陌生床铺味道 =====
    public static final String[] HOMECOMING_STRANGER_BED_COOKIE = {
            "§e「咦？主人身上怎么有陌生床铺的味道呀？昨晚睡在哪啦♡」",
            "§e「嗅嗅……不是家里的味道！主人丢下曲奇去哪儿啦♡」",
            "§e「哼~ 身上沾了外面的气味呢，今晚必须双倍补给曲奇哦♡」"
    };
    public static final String[] HOMECOMING_STRANGER_BED_RIBBON = {
            "§d「在外面野够了才想起回家？下次再这样就把你的床搬我眼皮底下。」",
            "§d「……闻到了陌生的被窝味。说吧，昨晚在哪儿过夜的？」",
            "§d「家里的床不够软吗，非要跑去别处睡……真欠管教。」"
    };

    // ===== 17. 离家超久执念 =====
    public static final String[] HOMECOMING_LONG_AWAY_COOKIE = {
            "§e「主人消失好久呢……再晚点，曲奇就要钻矿洞把你拖回来啦♡」",
            "§e「等得好想好想你呀~ 下次不准把曲奇一个人丢下这么久咯♡」",
            "§e「抓到你啦！跑那么远，曲奇的小心脏都快数不清秒数了呢♡」"
    };
    public static final String[] HOMECOMING_LONG_AWAY_RIBBON = {
            "§d「你知不知道我守在门口数了多久？……真想让你哪儿也去不了。」",
            "§d「再不回来我就要沿路去找你了……笨蛋，别让我等那么久。」",
            "§d「……总算回来了。这次不准再轻易走出我的视线了。」"
    };

    // ===== 18. 吃醋抢镜头 =====
    public static final String[] JEALOUS_OTHER_MOB_COOKIE = {
            "§e「刚才在摸谁呀？……曲奇的手感难道不够软吗♡」",
            "§e「喂喂，不许冷落曲奇嘛！再看别处就要闹脾气咯♡」",
            "§e「哼哼~ 记小本本啦！主人刚才笑了好开心呢♡」",
            "§e「曲奇明明就在这里呀，主人干嘛摸别的家伙嘛~」"
    };
    public static final String[] JEALOUS_OTHER_MOB_RIBBON = {
            "§d「那种家伙有什么好看的？……喂，眼神别乱飘，看我这边。」",
            "§d「……手挺闲的啊，笨蛋。怎么不去多摸摸曲奇和我？」",
            "§d「哼，走开点，别离我的人那么近。」",
            "§d「……你最好只是随手逗一下而已。不然我会很不开心的。」"
    };

    // ===== 18b. 与其他同族蟑螂娘建立关系吃醋（允许 1 曲奇 + 1 绯缎） =====
    public static final String[] JEALOUS_OTHER_ROACH_COOKIE = {
            "§e「喂！你已经有曲奇了，还去喂别的曲奇干嘛！？笨蛋花心鬼♡」",
            "§e「明明曲奇才是你的第一个妹妹呀……不准给外面的小家伙吃饼干啦！」",
            "§e「哼！再多看那只蟑螂娘一眼，我就把你箱子里的曲奇全藏起来哦♡」",
            "§e「有了曲奇和老姐还不够吗？主人好坏呀，曲奇要记仇咯♡」"
    };
    public static final String[] JEALOUS_OTHER_ROACH_RIBBON = {
            "§d「……哈？有了我和曲奇还不够，还在外面招惹别的同族？」",
            "§d「居然当着我的面去哄别的蟑螂娘……笨蛋，你真是不怕死啊。」",
            "§d「家里有我们姐妹俩就够了。不许再带第三只回来了。」",
            "§d「……花心笨蛋。把递给那家伙的手给我收回来。」"
    };

    // ===== 19. 对敌微病娇护主 =====
    public static final String[] GUARD_OWNER_COOKIE = {
            "§e「把主人弄疼的坏东西交给姐姐撕碎就好啦♡ 你看着我~」",
            "§e「不许伤害曲奇的主人！快吃曲奇回回血♡」",
            "§e「谁敢碰主人一根手指头，就别想好过啦♡」",
            "§e「主人躲到曲奇身后嘛，曲奇护着你哦♡」"
    };
    public static final String[] GUARD_OWNER_RIBBON = {
            "§d「……居然敢把我的笨蛋弄伤？把你的脏手拿开！」",
            "§d「弄伤他的人，一个都别想活着离开。」",
            "§d「敢动我的人……你找死吗！」",
            "§d「退后，交给我。谁也不能碰你。」"
    };

    // ===== 20. 开箱与躲箱 =====
    public static final String[] CHEST_SCURRY_COOKIE = {
            "§e「略略略~ 抓不到我吧杂鱼！」",
            "§e「呀啊！被发现了——曲奇溜咯！」",
            "§e「哼哼，这箱零食我先笑纳一半啦~」",
            "§e「哇！别突然掀盖子呀，吓掉一块饼干渣了！」"
    };
    public static final String[] CHEST_JUMPSCARE_RIBBON = {
            "§c「唰啦啦——！」§d「偷窥女孩子的箱子？给我滚远点！」",
            "§d「吓到了吗笨蛋？谁让你不打招呼就开箱！」",
            "§d「哈！居然敢惊动本小姐的午睡！」",
            "§d「看什么看，快把盖子关回去！」"
    };
    public static final String[] CHEST_FLASHBANG_COOKIE = {
            "§e「呜哇啊！好刺眼！曲奇翻肚皮晕掉啦……」",
            "§e「眼睛要瞎掉啦！关灯关灯！」",
            "§e「强光攻击太犯规了啦……（装死中）」"
    };
    public static final String[] CHEST_FLASHBANG_RIBBON = {
            "§d「唔！拿开那破火把，晃死人了！」",
            "§d「卑鄙小人……居然偷袭用闪光弹！」",
            "§d「呜……先晕一会儿给你看好了。」"
    };
    public static final String[] CHEST_SLIPPER_LOCK_COOKIE = {
            "§e「唔唔！休想拿着拖鞋打开！曲奇死死按住咯！」",
            "§e「才不开呢！把那个蓝白色的坏东西收起来啦！」",
            "§e「呜哇，盖子借曲奇锁一下下嘛！」"
    };
    public static final String[] CHEST_SLIPPER_LOCK_RIBBON = {
            "§d「想拿拖鞋偷袭？门都没有！给我老实关着！」",
            "§d「先把手里那破拖鞋扔了再说！」",
            "§d「死死按住——你以为我会乖乖掀开让你拍吗？」"
    };
    public static final String[] CHEST_TAMED_SURPRISE_COOKIE = {
            "§e「抓到啦~ 不管打开哪个箱子，曲奇都会看着你哦♡」",
            "§e「惊喜~ 主人一开箱就先见到曲奇开心吗♡」",
            "§e「嘿嘿，曲奇其实一直偷偷躲在这里等你打开呢~」",
            "§e「箱子好暖和呀，不过主人过来我就让位啦♡」"
    };
    public static final String[] CHEST_TAMED_SURPRISE_RIBBON = {
            "§d「……别露出那副吓一跳的表情。我只是顺便帮你盯着箱子。」",
            "§d「打开了？……里面没藏奇怪的东西，放心吧。」",
            "§d「哼，我就知道你这时候会来翻箱子。」",
            "§d「只是借你的箱子眯一会儿……我坐盖子上就是了。」"
    };
    public static final String[] CHEST_ENTER_CATBED_COOKIE = {
            "§e「呼呼，这个箱子当曲奇的秘密猫窝刚刚好~」",
            "§e「那曲奇先钻进去午睡啦，想我了就来敲箱盖哦♡」",
            "§e「钻进去咯~ 记得留一点点零食在里面嘛！」"
    };
    public static final String[] CHEST_ENTER_CATBED_RIBBON = {
            "§d「……黑漆漆的挺舒服，借我躲一会儿。」",
            "§d「我进里面待着了，要找我就轻轻开盖。」",
            "§d「哼，比外面安静多了……有事叫我。」"
    };

    // ===== 21. 拖鞋整活 =====
    public static final String[] SLIPPER_WILD_SQUASH_COOKIE = {
            "§e「啪叽！曲奇被拍扁成小饼干片啦……但根本拍不死！」",
            "§e「呜哇~ 扁掉啦！等我弹起来看你往哪逃！」",
            "§e「哼，这点力气连曲奇的壳都拍不裂哦！」"
    };
    public static final String[] SLIPPER_WILD_SQUASH_RIBBON = {
            "§c「啪叽！」§d「……你居然敢拍本小姐？三秒后你就完蛋了！」",
            "§d「好痛！等着吧，一会儿飞起来啄死你！」",
            "§d「可恶……根本拍不死，你给我记住！」"
    };
    public static final String[] SLIPPER_FAMILY_PLAY_COOKIE = {
            "§e「嘿嘿~ 杂鱼主人想拿拖鞋跟曲奇玩吗♡」",
            "§e「啪叽~ 哎呀一点都不疼，主人是在给我挠痒痒吗♡」",
            "§e「曲奇知道主人肯定舍不得真拍我哒♡」",
            "§e「再用力一点嘛……反正拍一下也要贴着你♡」"
    };
    public static final String[] SLIPPER_FAMILY_PLAY_RIBBON = {
            "§d「都一家人了，还拿破拖鞋吓唬人，幼稚不幼稚啊？」",
            "§d「哼，我知道你只是闹着玩……但下次改摸头啊笨蛋。」",
            "§d「别拿这个晃来晃去了，要拍不如拍拍你自己的脑袋。」",
            "§d「……真拿你没办法，陪你玩一下就是了。」"
    };
    public static final String[] SLIPPER_JEALOUS_PLAY_COOKIE = {
            "§e「主人用拖鞋打曲奇，是在叫曲奇贴得更紧一点吗♡」",
            "§e「哼~ 拍完曲奇就不能再去摸别的家伙了哦♡」",
            "§e「就算拿拖鞋拍，曲奇也绝对不会走开的♡」",
            "§e「嘻嘻，主人的注意力果然都在曲奇身上啦♡」"
    };
    public static final String[] SLIPPER_JEALOUS_PLAY_RIBBON = {
            "§d「拿拖鞋赶我走？真可惜，不管怎么拍我都不会松手的。」",
            "§d「……有功夫吓唬我，不如解释一下刚才在看谁。」",
            "§d「拍吧拍吧，反正我哪儿也不去，就粘着你。」",
            "§d「哼，别以为这样就能甩掉我，笨蛋。」"
    };

    // ===== 22. 杀虫喷雾进化 =====
    public static final String[] SPRAY_LV0_COOKIE = {
            "§a「咳咳！好呛啊……曲奇要翻肚皮抽搐啦……」",
            "§a「呜哇！这是什么味道——晕乎乎的……」",
            "§a「咳……下次……曲奇肯定不怕它了！」"
    };
    public static final String[] SPRAY_LV0_RIBBON = {
            "§a「唔……咳！卑鄙……居然用毒雾……」",
            "§a「该死，呛得翅膀都张不开了……」",
            "§a「咳咳……别得意，很快就不会管用了。」"
    };
    public static final String[] SPRAY_LV1_COOKIE = {
            "§e「唔……好像没刚才那么晕了呢，晃晃触角~」",
            "§e「阿嚏！味道有点冲，不过曲奇习惯一点点了哦！」",
            "§e「哼，这点小喷雾已经困不住曲奇啦！」"
    };
    public static final String[] SPRAY_LV1_RIBBON = {
            "§e「啧……没刚才管用了吗。再来试试？」",
            "§e「唔，只是有点头晕而已，别想赶走我。」",
            "§e「抗药性觉醒中……笨蛋，放弃吧。」"
    };
    public static final String[] SPRAY_LV2_COOKIE = {
            "§c「阿嚏！就打了个小喷嚏，下次彻底不怕啦~」",
            "§c「嘻嘻，越来越像奇怪的薄荷味咯！」",
            "§c「再来喷一下嘛，曲奇马上就要完全免疫啦~」"
    };
    public static final String[] SPRAY_LV2_RIBBON = {
            "§c「……阿嚏。这种东西已经快失效了哦。」",
            "§c「哼，再喷一次试试，就当给我喷香水了。」",
            "§c「已经没用了，省点力气吧。」"
    };
    public static final String[] SPRAY_IMMUNE_WILD_COOKIE = {
            "§a「好香呀，还有吗？♡」",
            "§a「深呼吸~ 浑身都精神起来啦！」",
            "§a「嘻嘻，谢谢主人的新香水呀~」"
    };
    public static final String[] SPRAY_IMMUNE_WILD_RIBBON = {
            "§d「啊~ 是熟悉的新香水呢♪」",
            "§d「嗯？喷得挺匀的，刚好当体香补给。」",
            "§d「彻底免疫了哦，感觉甚至比刚才更有精神。」"
    };
    public static final String[] SPRAY_IMMUNE_FAMILY_COOKIE = {
            "§e「早就变成香水的味道啦♡ 不管怎么赶，曲奇都在你身边哦！」"
    };
    public static final String[] SPRAY_IMMUNE_FAMILY_RIBBON = {
            "§d「杀虫剂早没用了哦，连毒药都赶不走我们……还想逃吗？」"
    };

    // ===== 23. 粘虫板 =====
    public static final String[] GLUE_RESCUE_SELF_COOKIE = {
            "§e「才、才不是在谢谢杂鱼人类呢……手这么轻，原谅你一次啦♡」",
            "§e「呜哇~ 终于脱困了！谢谢你没有欺负曲奇呀♡」",
            "§e「吸溜~ 被轻轻抱下来好安心哦，你其实是个好人嘛！」"
    };
    public static final String[] GLUE_RESCUE_SELF_RIBBON = {
            "§d「别以为帮了我一次我就会感激你……不过，谢谢。」",
            "§d「……哼，这次算我欠你一个人情。」",
            "§d「没想到你手还挺轻的……谢谢了，笨蛋。」"
    };
    public static final String[] GLUE_RESCUE_SOFTEN_RIBBON = {
            "§d「……哼，算你这笨蛋还有点良心，没欺负她。」",
            "§d「看在你轻轻放下妹妹的份上……我就少防备你一点吧。」",
            "§d「……谢啦。刚才没对曲奇下手，算你过关。」"
    };
    public static final String[] GLUE_RIBBON_TEAR = {
            "§d「想抓我妹妹？门都没有！」",
            "§d「放开曲奇！这破板子给我碎！」",
            "§d「曲奇别怕，姐姐来救你了！」"
    };

    // ===== 24. 坐下 / 跟随 =====
    public static final String[] SIT_DOWN_COOKIE = {
            "§e「收到~ 曲奇乖乖坐在这里等你哦♡」",
            "§e「晃晃小腿~ 主人忙完记得回来找我呀！」",
            "§e「好哒！不许跑太远丢下曲奇哦~」"
    };
    public static final String[] SIT_DOWN_RIBBON = {
            "§d「行吧，我就在这儿待着。别走太远。」",
            "§d「坐下了……有事喊我一声就行。」",
            "§d「哼，顺便帮你看着这个角落好了。」"
    };
    public static final String[] FOLLOW_UP_COOKIE = {
            "§e「好耶~ 跟紧杂鱼主人出发咯♡」",
            "§e「哒哒哒~ 主人走慢一点嘛，等等曲奇！」",
            "§e「曲奇的触角随时锁定主人啦♡」"
    };
    public static final String[] FOLLOW_UP_RIBBON = {
            "§d「走吧，我跟着你就是了，免得你又乱惹麻烦。」",
            "§d「……别走太快，笨蛋。」",
            "§d「跟上来了，前面有怪交给我。」"
    };

    // ===== 25. 绯缎抱飞 / 滑翔 / 空中救援 =====
    public static final String[] CARRY_START_RIBBON = {
            "§d「抓、抓紧了！掉下去我可不管你……才怪。」",
            "§d「哼，真拿你没办法。上来吧，本小姐带你飞一程。」",
            "§d「……手别乱动，笨蛋！抱稳了再看风景。」",
            "§d「别以为谁都能让我抱着飞……就只带你一个人。」"
    };
    public static final String[] CARRY_RESCUE_RIBBON = {
            "§d「接、接住了！笨蛋你怎么敢从那么高摔下来！」",
            "§d「吓死我了……！不许松手，再这样我真生气了！」",
            "§d「真是让人一刻也离不开眼……抓牢我的肩膀！」",
            "§d「还好赶上了！以后不准一个人乱跳高台了，听见没？」"
    };
    public static final String[] CARRY_DISMOUNT_RIBBON = {
            "§d「……好了，站稳了。下次想飞再喊我。」",
            "§d「放你下来了。哼，手倒是挺暖和的……」",
            "§d「……不许说我很重，明明是我把你抱起来的好不好！」",
            "§d「落地啦，笨蛋。别一走开就忘了抓着我的感觉。」"
    };

    // ===== 26. 绝境救援电影级四段演出（破防冲刺 / 岩浆拉升 / 落地后怕 / 曲奇联动 / 摸头安抚） =====
    public static final String[] RESCUE_SPRINT_RIBBON = {
            "§d「喂——笨蛋！！！抓紧别乱动，我马上过来！！！」"
    };
    public static final String[] CARRY_LAVA_RESCUE_RIBBON = {
            "§d「不许松手！！哪怕翅膀烧焦了我也绝不会丢下你！」"
    };
    public static final String[] RESCUE_AFTERMATH_1_RIBBON = {
            "§d「接、接住了……呼……笨蛋你差点吓死我知不知道！」",
            "§d「呼、呼……腿都软了……你刚才真的差点就……」",
            "§d「……心脏快跳出来了。再晚半秒就真的来不及了……」"
    };
    public static final String[] RESCUE_AFTERMATH_2_RIBBON = {
            "§d「你要是真摔死了我怎么办啊……以后不准离开我十步以外，听见没有！」"
    };
    public static final String[] RESCUE_AFTERMATH_COOKIE = {
            "§e「呜哇主人你吓死曲奇啦！快吃压惊曲奇，不许再乱跳了！」"
    };
    public static final String[] RESCUE_COMFORT_RIBBON = {
            "§d「……哼，手好暖和。这次就原谅你，下次不准再让我那么害怕了，笨蛋。」"
    };

    // ===== 27. 绯缎膝枕（枕在姐姐腿上 / 轻声哄睡 / 起身 / 曲奇吃醋嘟嘴） =====
    public static final String[] LAP_PILLOW_START_RIBBON = {
            "§d「……就这一次哦。快躺下来吧，别动来动去的，笨蛋。」"
    };
    public static final String[] LAP_PILLOW_IDLE_RIBBON = {
            "§d「……头发乱糟糟的，帮理一理而已，别误会。」",
            "§d「这样安安静静待在我腿上，哪里也不准去……挺好的。」",
            "§d「……呼吸放轻一点，我帮你挡着风呢。」",
            "§d「笨蛋，累了的话就干脆睡一会儿吧，我会一直看着你的。」"
    };
    public static final String[] LAP_PILLOW_END_RIBBON = {
            "§d「……起来了？腿都快被你枕麻了，笨蛋。」",
            "§d「精神好点了没？想再靠一会儿随时过来就是了。」",
            "§d「……哼，下次别忘了再来找我。」"
    };
    public static final String[] LAP_PILLOW_COOKIE_POUT = {
            "§e「呜哇！老姐太狡猾啦，下次轮到曲奇当主人的枕头♡」",
            "§e「哼~ 曲奇也想摸主人的头嘛，老姐不许霸占这么久！」",
            "§e「明明曲奇的腿也软乎乎的呀~ 主人偏心！」"
    };
    public static final String[] LAP_PILLOW_SNUGGLE_RIBBON = {
            "§d「唔呀！别、别突然往腿里蹭啊笨蛋……好痒……」",
            "§d「喂！头发蹭得我腿好痒……再蹭就不让你起来了哦♡」",
            "§d「……真拿你没办法，像只黏人的小猫一样。」",
            "§d「哼、哼……就只允许你这么撒娇，不许对别人也这样。」"
    };

    // ===== 28. 曲奇反向膝枕（曲奇枕在玩家腿上让玩家宠爱 / 摸头顺毛 / 起身 / 绯缎傲娇反应） =====
    public static final String[] COOKIE_LAP_START = {
            "§e「嘿嘿~ 主人的腿软乎乎的好暖和！今天轮到主人好好宠爱曲奇啦♡」"
    };
    public static final String[] COOKIE_LAP_PET = {
            "§e「呼噜噜~ 主人的手再往触角根那边摸摸嘛♡ 好舒服……」",
            "§e「嘿嘿~ 最喜欢被主人这么温柔地顺毛啦，触角都要融化了♡」",
            "§e「呜哇~ 手心好暖好舒服呀！不许停，再多宠曲奇一会儿♡」",
            "§e「蹭蹭~ 杂鱼主人的膝盖和手掌，都是曲奇最喜欢的地方哦♡」"
    };
    public static final String[] COOKIE_LAP_IDLE = {
            "§e「能一直枕在主人腿上，曲奇就是全世界最幸福的小家伙啦♡」",
            "§e「主人的心跳声噗通噗通的，听着好安心呀……」",
            "§e「唔……好想时间就这样停下来，一直赖在主人腿上不下去♡」",
            "§e「偷偷仰头看主人~ 主人现在笑得好好看哦♡」"
    };
    public static final String[] COOKIE_LAP_END = {
            "§e「唔……充饱电啦！下次主人也要这样陪曲奇躺一会儿哦♡」",
            "§e「嘿嘿，谢谢主人宠曲奇~ 腿麻了的话，曲奇帮你捏捏嘛♡」",
            "§e「要起来啦？真舍不得……不过曲奇会一直贴着你的哦♡」"
    };
    public static final String[] COOKIE_LAP_RIBBON_REACT = {
            "§d「……喂曲奇，别把口水蹭到笨蛋裤子上！……才、才不是我也想靠！」",
            "§d「真是的，多大的人了还往人家腿上赖……（小声）位置给我留一半。」",
            "§d「哼，笨蛋也真是的，把曲奇惯得这么黏人……别忘了我就在旁边。」"
    };

    // ===== 29. 吃掉姐妹命名食物双向闭环 =====
    public static final String[] EAT_CARE_SNACK_COOKIE = {
            "§e「嘿嘿~ 主人把曲奇留的饼干吃掉啦！好吃吗好吃吗♡」",
            "§e「唔哇！看到主人全部吃光光，曲奇超级开心哒♡」",
            "§e「专门加了双倍甜味哦~ 吃完今天也要平平安安的呀♡」"
    };
    public static final String[] EAT_CARE_SNACK_RIBBON = {
            "§d「……哼，算你没浪费我的心意。下次饿了记得说，笨蛋。」",
            "§d「……味道还行吧？以后每天都给你留一份就是了。」",
            "§d「别、别用那种眼神看我啦！只是顺手烤多了而已……你喜欢就好。」"
    };

    // ===== 30. 偷偷做家务被主人撞见 =====
    public static final String[] CAUGHT_COAL_RIBBON = {
            "§d「才、才不是怕你屋里冷！只是顺手清理多余的煤炭而已，笨蛋！」",
            "§d「呜哇！怎么突然看过来了……我只是检查一下熔炉有没有熄火！」",
            "§d「……看什么看，快去歇着，炉子的火我看着就行。」"
    };
    public static final String[] CAUGHT_SNACK_COOKIE = {
            "§e「呀啊！被主人抓包啦~ 曲奇只是在偷偷给你藏小甜点嘛♡」",
            "§e「嘿嘿，本来想等主人回来再给你惊喜的~ 记得趁甜吃掉哦♡」",
            "§e「嘘——别拆穿曲奇啦！箱子里的饼干全都留给主人一个人哦♡」"
    };
    public static final String[] CAUGHT_SNACK_RIBBON = {
            "§d「……被看见了吗。里面那份不准扔，饿了记得拿出来吃。」",
            "§d「哼，才不是特意为你留的……只是放在箱子里占地方罢了。」",
            "§d「……撞见就撞见吧，记得吃光，不许饿着自己。」"
    };

    // ===== 31. 主动喂饥饿主人 & 发呆/淋雨微关心 & 送花双向奔赴 =====
    public static final String[] FEED_HUNGRY_OWNER_COOKIE = {
            "§e「笨蛋主人又忘了吃饭对不对？快张嘴啊呜——曲奇喂你♡」",
            "§e「肚子都咕咕叫啦！先吃块曲奇垫垫肚子，不准硬撑嘛♡」",
            "§e「嘻嘻，曲奇随时都替主人备着零食呢！快吃快吃~」"
    };
    public static final String[] FEED_HUNGRY_OWNER_RIBBON = {
            "§d「……连饭都忘了吃，真是个让人操心的笨蛋。快吃掉！」",
            "§d「听见你肚子叫了……拿着，别晕倒在外面害我担心。」",
            "§d「哼，干活再忙也得填饱肚子啊。吃完再继续。」"
    };
    public static final String[] IDLE_CARE_COOKIE = {
            "§e「主人发什么呆呀~ 累了的话就坐下来，让曲奇枕腿上陪陪你嘛♡」",
            "§e「蹭蹭~ 忙累了吗？摸摸曲奇的头充充电吧♡」",
            "§e「喂喂，主人看过来嘛~ 陪曲奇发会儿呆也好呀♡」"
    };
    public static final String[] IDLE_CARE_RIBBON = {
            "§d「……发什么呆呢笨蛋。累了的话，靠我腿上歇会儿也不是不行。」",
            "§d「站着发愣像什么样子……想休息就直说，我会陪着你的。」",
            "§d「……真拿你没办法。过来坐会儿吧，别硬撑了。」"
    };
    public static final String[] RAIN_CARE_COOKIE = {
            "§e「下雨啦主人~ 头发都湿答答的，快回屋里让曲奇陪着你吧♡」",
            "§e「呼哇，雨点好凉呀！主人快靠近一点，曲奇给你暖暖身子♡」",
            "§e「外面湿漉漉的会感冒哒，快和曲奇回家喝热热的吧♡」"
    };
    public static final String[] RAIN_CARE_RIBBON = {
            "§d「……傻站在雨里干什么笨蛋？快进屋，我的翅膀帮你挡一点好了。」",
            "§d「淋感冒了可没人照顾你……赶紧回去擦干，听见没有！」",
            "§d「雨越下越大了，站近一点。……别发呆，走吧。」"
    };
    public static final String[] GIFT_FLOWER_COOKIE = {
            "§e「哇啊啊！是送给曲奇的花花吗♡ 曲奇要别在触角旁边炫耀一整天！」",
            "§e「嘿嘿~ 收到主人的花啦！最喜欢最喜欢主人啦♡」",
            "§e「香喷喷的~ 主人这么温柔，曲奇的心跳都要飞起来啦♡」"
    };
    public static final String[] GIFT_FLOWER_RIBBON = {
            "§d「给、给我的？……哼，算你这笨蛋还有点眼光，我就勉强收下了。」",
            "§d「……突然送花干什么啊，耳朵都要红了……谢、谢谢。」",
            "§d「……我会好好收起来的。你这家伙，偶尔还挺犯规的嘛。」"
    };

    // ===== 32. 粘虫板自然引导 =====
    public static final String[] TRAPPED_HINT_COOKIE = {
            "§e「呜哇黏住啦！别拿拖鞋拍我……蹲下来轻轻抱曲奇下去嘛♡」",
            "§e「动不了啦……呜，你不会趁机欺负我吧？蹲下空手抱抱我嘛~」",
            "§e「救命呀！这破板子好黏……轻一点把曲奇抱下来好不好？」"
    };
    public static final String[] TRAPPED_HINT_RIBBON = {
            "§d「啧，居然踩到这种破板子……别光站着看，蹲下来空手帮我一下！」",
            "§d「……不许笑！要是你肯温柔地把我弄下来，我就少防备你一点。」",
            "§d「可恶，粘得太紧了……喂笨蛋，别拿拖鞋凑过来啊！」"
    };

    // ===== 33. 《病娇蛔虫娘》跨界吃醋彩蛋（固定高光台词，精准原声配音） =====
    public static final String[] CROSSOVER_ASCARIS_COOKIE = {
            "§e「主、主人！那个粉白长条怪是谁呀！？曲奇不准她钻进你身体里抢走你啦♡」"
    };
    public static final String[] CROSSOVER_ASCARIS_RIBBON = {
            "§d「……哼，肚子里藏着一条粉白长条怪还敢回家？笨蛋，我这就去拿阿苯达唑片！」"
    };

    // ===== 34. 病娇系统：双翼锁怀 / 箱子瞬移伏击 / 背后凝视秒装乖 / 床边凝视 / 迎武器逼近 =====
    public static final String[] YANDERE_LOCK_START_RIBBON = {
            "§c「嘘——别说话。我的翅膀合上了，现在你只能看着我一个人♡」"
    };
    public static final String[] YANDERE_LOCK_PINCER_COOKIE = {
            "§e「嘻嘻~ 另一边曲奇也堵住咯♡ 主人今天只能属于我们姐妹俩！」",
            "§e「唔姆~ 抓紧啦！老姐锁住前面，曲奇从后面抱紧，看你怎么逃♡」",
            "§e「嘿嘿，不要露出那种表情嘛~ 被爱得窒息不是最幸福的事吗♡」"
    };
    public static final String[] YANDERE_LOCK_TIGHTEN_RIBBON = {
            "§c「想逃去哪儿？……再乱动的话，双翼就会抱得更紧哦♡」",
            "§c「不许挣扎……你心跳跳得好快呀，全都在我怀里听得清清楚楚♡」",
            "§c「越推开我，我就越不会松手……笨蛋，放弃逃跑乖乖看着我吧♡」"
    };
    public static final String[] YANDERE_LOCK_CALM_STEP_RIBBON = {
            "§d「唔……突、突然这么温柔干什么……再摸一下……」",
            "§d「……手好暖和。别停下来……再哄我一次，我就考虑松开一点点……」",
            "§d「……哼，明明只要这样对我笑就好了，为什么总爱乱跑啊。」"
    };
    public static final String[] YANDERE_LOCK_MELT_RIBBON = {
            "§d「……笨蛋，早这样乖乖哄我不就好了……害我那么害怕你会丢下我。」"
    };
    public static final String[] YANDERE_LOCK_BROKEN_RIBBON = {
            "§c「……还是想逃走吗？没关系，下次我会抓得更紧的♡」",
            "§c「推开我了呢……呵呵，没关系哦，不管跑多远你终究会回到我身边的♡」",
            "§c「……笨蛋，真以为松手就能摆脱我的视线了吗？」"
    };
    public static final String[] YANDERE_CHEST_AMBUSH_COOKIE = {
            "§e「抓到啦~ 不管躲去哪里、打开哪个箱子，曲奇的触角永远能找到你哦♡」"
    };
    public static final String[] YANDERE_CHEST_AMBUSH_RIBBON = {
            "§c「……以为关上门换个箱子，我就找不到你了吗，笨蛋？♡」",
            "§c「抓住了哦。不管打开哪个箱子，最先见到的都只会是我♡」",
            "§c「躲来躲去的真不乖……乖乖抬头看着我，不许移开视线。」"
    };
    public static final String[] YANDERE_BEHIND_CAUGHT_COOKIE = {
            "§e「咦？主人回头看曲奇了呀~ 刚才……才没有一直在盯着你的背影数心跳呢♡」"
    };
    public static final String[] YANDERE_BEHIND_CAUGHT_RIBBON = {
            "§d「……看什么看？我只是顺路站在你背后而已……别自作多情了笨蛋。」",
            "§d「咳……刚、刚才没在盯你。只是在替你留意背后有没有危险而已！」",
            "§d「……转头这么快干什么。……好吧，只是想多看你一眼而已。」"
    };
    public static final String[] YANDERE_BED_STARE_COOKIE = {
            "§c「睡着的主人最乖了……不会乱跑，也不会去看别人♡ 晚安哦~」",
            "§c「呼吸好平稳呀……真想就这么一直盯着主人到天亮呢♡」",
            "§c「嘻嘻，睁眼的时候要第一个看到曲奇哦……永远永远♡」"
    };
    public static final String[] YANDERE_BED_STARE_RIBBON = {
            "§c「……闭上眼睡吧，笨蛋。你哪儿也去不了，一整晚都在我眼皮底下♡」",
            "§c「睡着的时候一点防备都没有呢……真想把你永远留在这个被窝里♡」",
            "§c「放心睡吧……要是敢在梦里喊别人的名字，天亮我就咬你哦♡」"
    };
    public static final String[] YANDERE_WAKE_INNOCENT_COOKIE = {
            "§e「早安呀主人~ 昨晚睡得香不香？曲奇一直都很乖地陪着你哦♡」",
            "§e「呀，睁眼啦！枕边的早安曲奇还热乎着呢，快吃吧♡」",
            "§e「嘿嘿，昨晚当然什么奇怪的事都没发生过啦~ 早安♡」"
    };
    public static final String[] YANDERE_WAKE_INNOCENT_RIBBON = {
            "§d「……早安，笨蛋。我可没一直盯着你睡哦，快把曲奇吃掉吧。」",
            "§d「醒了？只是刚好坐在这儿而已……别胡思乱想，快吃早饭。」",
            "§d「……咳，昨晚睡得挺老实的嘛。喏，早安曲奇，趁暖吃。」"
    };
    public static final String[] YANDERE_APPROACH_WEAPON_COOKIE = {
            "§c「拖鞋和毒药早就没用了哦……拍吧，反正怎么赶曲奇都不会松手的♡」",
            "§c「嘻嘻，举着那种东西发抖的主人真可爱~ 再靠过来一点嘛♡」",
            "§c「打我也没有用哦，曲奇死都会赖在主人身边的♡」"
    };
    public static final String[] YANDERE_APPROACH_WEAPON_RIBBON = {
            "§c「……还想拿拖鞋赶我走吗？可惜，你越想甩掉我，我就越想贴紧你♡」",
            "§c「喷雾和拖鞋都吓不到我了哦，笨蛋。不如乖乖把它们放下，过来抱我？」",
            "§c「步步后退干什么？……我不会伤你的，我只是不会再让你逃开了而已♡」"
    };

    // ===== 35. 病娇高空抛下 → 反悔极限救下 → 哭腔道歉（固定高光台词，精准原声配音） =====
    public static final String[] YANDERE_SKY_DROP_LIFT_RIBBON = {
            "§c「挣脱了？……既然这么想逃，那就从高空自己飞下去好了♡」"
    };
    public static final String[] YANDERE_SKY_DROP_CATCH_RIBBON = {
            "§d「不行……我还是舍不得！！笨蛋，抓紧我！！」"
    };
    public static final String[] YANDERE_SKY_DROP_SORRY_RIBBON = {
            "§d「对不起对不起……我只是太生气了，我真的不是想伤害你的……以后不许再推开我了……」"
    };

    // ===== 19 条高光固定台词与一对一原声配音映射 =====
    private static final Map<String, SoundEvent> EXACT_LINE_VOICES = Map.ofEntries(
            Map.entry(TAME_SUCCESS_COOKIE[0], JRSounds.ROACH_LINE_COOKIE_TAME),
            Map.entry(FAMILY_MILESTONE_COOKIE[0], JRSounds.ROACH_LINE_COOKIE_FAMILY),
            Map.entry(RESCUE_AFTERMATH_COOKIE[0], JRSounds.ROACH_LINE_COOKIE_RESCUE_AFTER),
            Map.entry(COOKIE_LAP_START[0], JRSounds.ROACH_LINE_COOKIE_LAP_START),
            Map.entry(YANDERE_CHEST_AMBUSH_COOKIE[0], JRSounds.ROACH_LINE_COOKIE_YANDERE_CHEST),
            Map.entry(SPRAY_IMMUNE_FAMILY_COOKIE[0], JRSounds.ROACH_LINE_COOKIE_SPRAY_IMMUNE),
            Map.entry(CROSSOVER_ASCARIS_COOKIE[0], JRSounds.ROACH_LINE_COOKIE_CROSSOVER),

            Map.entry(TAME_SUCCESS_RIBBON[0], JRSounds.ROACH_LINE_RIBBON_TAME),
            Map.entry(FAMILY_MILESTONE_RIBBON[0], JRSounds.ROACH_LINE_RIBBON_FAMILY),
            Map.entry(RESCUE_SPRINT_RIBBON[0], JRSounds.ROACH_LINE_RIBBON_RESCUE_SPRINT),
            Map.entry(CARRY_LAVA_RESCUE_RIBBON[0], JRSounds.ROACH_LINE_RIBBON_RESCUE_LAVA),
            Map.entry(RESCUE_AFTERMATH_2_RIBBON[0], JRSounds.ROACH_LINE_RIBBON_RESCUE_AFTER),
            Map.entry(RESCUE_COMFORT_RIBBON[0], JRSounds.ROACH_LINE_RIBBON_RESCUE_COMFORT),
            Map.entry(LAP_PILLOW_START_RIBBON[0], JRSounds.ROACH_LINE_RIBBON_LAP_START),
            Map.entry(YANDERE_LOCK_START_RIBBON[0], JRSounds.ROACH_LINE_RIBBON_YANDERE_LOCK),
            Map.entry(YANDERE_LOCK_MELT_RIBBON[0], JRSounds.ROACH_LINE_RIBBON_YANDERE_MELT),
            Map.entry(SPRAY_IMMUNE_FAMILY_RIBBON[0], JRSounds.ROACH_LINE_RIBBON_SPRAY_IMMUNE),
            Map.entry(CROSSOVER_ASCARIS_RIBBON[0], JRSounds.ROACH_LINE_RIBBON_CROSSOVER),
            Map.entry(YANDERE_SKY_DROP_LIFT_RIBBON[0], JRSounds.ROACH_LINE_RIBBON_SKY_DROP_LIFT),
            Map.entry(YANDERE_SKY_DROP_CATCH_RIBBON[0], JRSounds.ROACH_LINE_RIBBON_SKY_DROP_CATCH),
            Map.entry(YANDERE_SKY_DROP_SORRY_RIBBON[0], JRSounds.ROACH_LINE_RIBBON_SKY_DROP_SORRY)
    );

    @Nullable
    public static SoundEvent voiceFor(@Nullable String line) {
        if (line == null || line.isEmpty()) {
            return null;
        }
        return EXACT_LINE_VOICES.get(line);
    }
}
