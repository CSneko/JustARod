package org.cneko.justarod;

import org.cneko.justarod.api.NetWorkingRodData;
import org.cneko.justarod.block.JRBlocks;
import org.cneko.justarod.command.JRCommands;
import org.cneko.justarod.config.JRConfig;
import org.cneko.justarod.effect.JREffects;
import org.cneko.justarod.entity.JREntities;
import org.cneko.justarod.genetics.RodGenetics;
import org.cneko.justarod.event.*;
import org.cneko.justarod.item.JRItems;
import org.cneko.justarod.packet.JRPackets;
import org.cneko.justarod.quirks.JRQuirks;

/*
说实话，这个模组其实算不上难做，难的就是呢得把涩涩的感触做进游戏里
可是吧，涩涩的时候大脑都是被快感给占领了，想要记住细节其实很难的
没有这些细节的话呢，做出来的感觉很奇怪
还有就是，得要阅本量丰富才能做的炉火纯青
 */


/**
 * 平台无关的主入口，由各加载器子项目调用。
 */
public class Justarod {
    public static final String MODID = "justarod";

    public static void init() {
        // 配置文件（config/justarod.json），需在注册前加载
        JRConfig.load();

        NetWorkingRodData.Companion.init();
        JRItems.Companion.init();
        org.cneko.justarod.disassembly.DisassemblyItems.init();
        JRBlocks.init();
        // 方块实体必须在方块之后注册
        org.cneko.justarod.block.JRBlockEntities.INSTANCE.init();
        JREffects.Companion.init();
        JRAttributes.Companion.init();
        JRQuirks.Companion.init();
        EntityAttackEvent.init();
        MessagingEvent.Companion.init();
        JREntities.init();
        EndRodGunEvents.init();
        org.cneko.justarod.empathy.EmpathyDollEvents.init();
        TickEvent.Companion.init();
        JRCommands.init();
        JRPackets.init();
        org.cneko.justarod.pet.PetController.init();
        org.cneko.justarod.disassembly.DisassemblyController.init();
        org.cneko.justarod.body.BodyWorld.init();
        org.cneko.justarod.ascaris.AscarisInfectionController.init();
        org.cneko.justarod.maggot.MaggotEcologyController.init();
        org.cneko.justarod.maggot.MaggotCookingController.init();
        org.cneko.justarod.maggot.MaggotClingController.init();
        org.cneko.justarod.roach.ChestRoachController.init();
        org.cneko.justarod.roach.RoachFamilyController.init();
        JRNetWorkingEvents.init();
        JRCriteria.init();

        // ===== 驯服史莱姆系统 =====
        org.cneko.justarod.entity.slime.JRMenus.init();
        JRSlimeNetworking.init();

        EntityDeathEvent.init();
        EntityRespawnEvent.init();
        SleepEvents.init();
        GuideBookEvent.Companion.init();
        LactationInteractionEvents.Companion.init();
        RodGenetics.INSTANCE.init();
    }

}
