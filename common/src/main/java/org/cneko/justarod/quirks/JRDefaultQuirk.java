package org.cneko.justarod.quirks;

import net.minecraft.network.chat.Component;
import org.cneko.toneko.common.mod.quirks.Quirk;
import org.cneko.toneko.common.mod.quirks.QuirkRegister;
import org.jetbrains.annotations.Nullable;

public class JRDefaultQuirk extends Quirk {
    public JRDefaultQuirk(String id) {
        super(id);
    }

    @Override
    public int getInteractionValue() {
        return 1;
    }

    @Override
    public @Nullable Component getTooltip() {
        return Component.translatable("quirk.toneko." + getId() + ".des");
    }

    /**
     * Not a good code, Don't use it
     */
    public static void of(String id) {
        QuirkRegister.register(new JRDefaultQuirk(id));
    }
}
