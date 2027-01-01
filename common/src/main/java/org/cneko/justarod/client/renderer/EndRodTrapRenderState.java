package org.cneko.justarod.client.renderer;

import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.world.level.block.state.BlockState;

/** 末地烛陷阱的渲染状态：客户端要知道它伪装成了什么方块。 */
public class EndRodTrapRenderState extends BlockEntityRenderState {
    public BlockState disguise;
    public final BlockModelRenderState model = new BlockModelRenderState();
}
