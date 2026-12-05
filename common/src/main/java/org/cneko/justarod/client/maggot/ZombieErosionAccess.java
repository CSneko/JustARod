package org.cneko.justarod.client.maggot;

/**
 * 挂在 {@code ZombieRenderState} 上的侵蚀程度读取接口：由服务端同步下来的血量与贴附蛆娘数量在客户端实时推算。
 */
public interface ZombieErosionAccess {
    float justarod$getErosion();
    void justarod$setErosion(float erosion);
    int justarod$getMaggotCount();
    void justarod$setMaggotCount(int count);
}
