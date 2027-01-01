package org.cneko.justarod.quirks;

import org.cneko.toneko.common.mod.quirks.QuirkRegister;

/*
人类的xp不可以那么奇怪的喵呜~
 */
public class JRQuirks {
    public static final YuriQuirk YURI_QUIRK = new YuriQuirk();

    public static void init() {
        QuirkRegister.register(new EndRodQuirk());
        QuirkRegister.register(new CCBQuirk());
        QuirkRegister.register(YURI_QUIRK);
    }
}
