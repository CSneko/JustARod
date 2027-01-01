package org.cneko.justarod.client.tooltip;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import org.cneko.justarod.item.tooltip.ChemicalStructureTooltipData;

/**
 * 26.x：ClientTooltipComponent 的 renderImage(GuiGraphics) 改为
 * extractImage(Font, x, y, width, height, GuiGraphicsExtractor)；getHeight 也需要 Font 参数。
 */
public class ChemicalStructureTooltipComponent implements ClientTooltipComponent {
    private static final int MAX_BOX_WIDTH = 60;
    private static final int MAX_BOX_HEIGHT = 40;

    private final Identifier texture;

    // 图片本身的原始尺寸
    private final int origWidth;
    private final int origHeight;

    // 实际要渲染的图片尺寸
    private final int imageRenderWidth;
    private final int imageRenderHeight;

    public ChemicalStructureTooltipComponent(ChemicalStructureTooltipData data) {
        this.texture = data.texture();

        // 读取图片的原始尺寸（带防崩溃保护）
        StructureTextureCache.Size size = StructureTextureCache.getOriginalSize(texture);
        this.origWidth = Math.max(1, size.width());
        this.origHeight = Math.max(1, size.height());

        // 计算图片如果等比例缩小，需要缩放多少
        double scaleW = MAX_BOX_WIDTH / (double) origWidth;
        double scaleH = MAX_BOX_HEIGHT / (double) origHeight;

        // 限制最大缩放倍数为 1.0（意思是：大图会被缩小，但小图不会被强行放大变模糊）
        double scale = Math.min(1.0, Math.min(scaleW, scaleH));

        // 计算出图片在框框里应该占据的实际大小
        this.imageRenderWidth = Math.max(1, (int) (origWidth * scale));
        this.imageRenderHeight = Math.max(1, (int) (origHeight * scale));
    }

    // === 核心：限制 Tooltip 框框的大小 ===

    @Override
    public int getWidth(Font textRenderer) {
        // 框框的宽度：直接使用图片缩放后的宽度
        return imageRenderWidth;
    }

    @Override
    public int getHeight(Font textRenderer) {
        // 26.x：getHeight 现在带 Font 参数
        // 框框的高度：使用图片缩放后的高度 + 4 像素边距
        return imageRenderHeight + 4;
    }

    // === 核心：在框框内渲染图片 ===

    @Override
    public void extractImage(Font textRenderer, int x, int y, int width, int height, GuiGraphicsExtractor context) {
        if (imageRenderWidth <= 0 || imageRenderHeight <= 0) {
            return;
        }

        // 计算居中的偏移量 (如果图片比框框小，让它在框框的正中间)
        int offsetX = (getWidth(textRenderer) - imageRenderWidth) / 2;
        int offsetY = ((getHeight(textRenderer) - 4) - imageRenderHeight) / 2;

        int drawX = x + offsetX;
        int drawY = y + offsetY + 2; // +2 是为了上下留一点空隙

        // 26.x：blit 需要 RenderPipeline 参数，使用拉伸重载把整张贴图缩放进目标区域
        context.blit(
            RenderPipelines.GUI_TEXTURED,
            texture,
            drawX, drawY,                        // 在屏幕上的坐标
            0f, 0f,                              // UV 坐标
            imageRenderWidth, imageRenderHeight, // 在屏幕上画多大
            origWidth, origHeight,               // 读取原图的区域大小
            origWidth, origHeight                // 原图文件的真实宽高
        );
    }
}
