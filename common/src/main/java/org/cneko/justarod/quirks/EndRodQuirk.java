package org.cneko.justarod.quirks;

// 原来你也喜欢被查吗
public class EndRodQuirk extends JRDefaultQuirk {
    public EndRodQuirk() {
        super("end_rod");
    }

    @Override
    public int getInteractionValue() {
        return 5;
    }
}
