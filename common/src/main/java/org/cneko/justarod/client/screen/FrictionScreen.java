package org.cneko.justarod.client.screen;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.cneko.justarod.packet.FullHeatPayload;
import org.joml.Matrix3x2fStack;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

// 好奇芦管是什么感觉
// 解释不了怎么办
// 26.x：Screen#render(GuiGraphics) → extractRenderState(GuiGraphicsExtractor,...)；
// 鼠标事件参数改为 MouseButtonEvent；GuiGraphics.pose() 返回 Matrix3x2fStack。
public class FrictionScreen extends Screen {
    private float heat = 0.0f;
    private float sliderPosition = 0.5f; // 初始位置在中间
    private boolean sliderDragging = false;
    private final List<Particle> particles = new ArrayList<>();
    private float lastSliderPosition = 0.5f; // 记录上次滑块位置

    // 常量
    private final float maxHeat = 3000f;
    private final float heatWarningThreshold = 0.7f * maxHeat; // 粒子开始生成的阈值
    private final float shakeThreshold = 0.8f * maxHeat; // 屏幕开始抖动的阈值

    // 屏幕抖动相关
    private float shakeOffsetX = 0f;
    private float shakeOffsetY = 0f;
    private long lastShakeTime = 0L;

    public FrictionScreen() {
        super(Component.empty());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        // 更新热力值
        updateHeat(delta);

        // 更新粒子
        updateParticles(delta);

        // 应用屏幕抖动
        Matrix3x2fStack matrices = context.pose();
        matrices.pushMatrix();
        if (heat > shakeThreshold) {
            float shakeIntensity = (heat - shakeThreshold) / (maxHeat - shakeThreshold); // 0-1之间的强度
            long currentTime = System.currentTimeMillis();
            if (currentTime - lastShakeTime > 50) { // 每50ms更新一次抖动
                ThreadLocalRandom random = ThreadLocalRandom.current();
                shakeOffsetX = random.nextFloat() * 10f * shakeIntensity - 5f * shakeIntensity;
                shakeOffsetY = random.nextFloat() * 10f * shakeIntensity - 5f * shakeIntensity;
                lastShakeTime = currentTime;
            }
            matrices.translate(shakeOffsetX, shakeOffsetY);
        } else {
            shakeOffsetX = 0f;
            shakeOffsetY = 0f;
        }

        int width = this.width;
        int height = this.height;

        // 绘制热力条背景
        float barWidth = width * 0.8f;
        float barHeight = 20f;
        float barX = (width - barWidth) / 2;
        float barY = height * 0.3f;

        context.fill((int) barX, (int) barY, (int) (barX + barWidth), (int) (barY + barHeight), 0xFF333333);

        // 绘制热力条（颜色从红到白渐变）
        float heatWidth = barWidth * (heat / maxHeat);
        for (int i = 0; i < (int) heatWidth; i++) {
            float progress = i / barWidth;
            int red = 255;
            int green = (int) (255 * progress);
            int blue = (int) (255 * progress);
            int color = (0xFF << 24) | (red << 16) | (green << 8) | blue;
            context.fill((int) (barX + i), (int) barY, (int) (barX + i + 1), (int) (barY + barHeight), color);
        }

        // 绘制滑动条
        float baseSliderWidth = 100f;
        float sliderWidth;
        if (heat > maxHeat * 0.5f) {
            float progress = (heat - 0.5f * maxHeat) / (0.5f * maxHeat); // 50%-100% 范围内映射为 0-1
            sliderWidth = baseSliderWidth * (1f + progress); // 从1倍到2倍
        } else {
            sliderWidth = baseSliderWidth;
        }

        float sliderHeight = 20f;
        float sliderX = (width - sliderWidth) / 2;
        float sliderY = height * 0.5f;
        float sliderThumbX = sliderX + sliderPosition * sliderWidth;

        // 滑动条轨道
        context.fill((int) sliderX, (int) (sliderY + sliderHeight / 2 - 2),
            (int) (sliderX + sliderWidth), (int) (sliderY + sliderHeight / 2 + 2), 0xFFAAAAAA);

        // 使用纸张物品渲染滑块
        ItemStack stack = new ItemStack(Items.PAPER);
        int itemX = (int) (sliderThumbX - 8);
        int itemY = (int) (sliderY - 4);
        context.item(stack, itemX, itemY);

        // 绘制粒子
        for (Particle particle : particles) {
            context.fill((int) particle.x, (int) particle.y,
                (int) (particle.x + particle.size), (int) (particle.y + particle.size), 0xFFFFFFFF);
        }

        matrices.popMatrix();

        super.extractRenderState(context, mouseX, mouseY, delta);
    }

    private void updateHeat(float delta) {
        // 如果大于95%，则晕倒
        if (heat > 0.95f * maxHeat) {
            ClientPlayNetworking.send(new FullHeatPayload("full"));
            Minecraft.getInstance().setScreen(null);
        }
        // 计算滑块位置的变化量
        float positionChange = Math.abs(sliderPosition - lastSliderPosition);

        // 只有当位置有明显变化时才加热
        if (sliderDragging && positionChange > 0.001f) {
            float friction = Math.abs(sliderPosition - 0.5f) * 2 + positionChange * 10; // 摩擦值
            heat += friction * delta * 5f; // 热力增加
        }

        // 记录当前滑块位置用于下次计算
        lastSliderPosition = sliderPosition;

        // 限制热力值范围
        heat = Math.max(0f, Math.min(maxHeat, heat));

        // 自然冷却
        float coolingRate = heat > heatWarningThreshold ? 0.0005f * maxHeat : 0.0002f * maxHeat;
        heat = Math.max(0f, heat - coolingRate * delta);
    }

    private void updateParticles(float delta) {
        if (heat > heatWarningThreshold) {
            // 添加新粒子
            float spawnChance = ((heat - heatWarningThreshold) / (maxHeat - heatWarningThreshold)) * delta * 200;
            int particlesToAdd = (int) (spawnChance * 3);
            ThreadLocalRandom random = ThreadLocalRandom.current();

            for (int i = 0; i < particlesToAdd; i++) {
                float barWidth = width * 0.8f;
                float barX = (width - barWidth) / 2;
                float barY = height * 0.3f;

                // 随机决定粒子是上升还是下降
                boolean isRising = random.nextBoolean();
                float baseSpeedY = isRising ? -50f : 30f;

                particles.add(new Particle(
                    barX + barWidth * (heat / maxHeat),
                    barY + random.nextFloat() * 20f,
                    1f + random.nextFloat() * 4f,
                    50f + random.nextFloat() * 150f,
                    baseSpeedY + random.nextFloat() * (isRising ? 40f : 30f), // 上升或下降趋势
                    0.5f + random.nextFloat() * 3f,
                    isRising
                ));
            }
        }

        // 更新现有粒子
        Iterator<Particle> iterator = particles.iterator();
        while (iterator.hasNext()) {
            Particle particle = iterator.next();
            particle.x += particle.speedX * delta;
            particle.y += particle.speedY * delta;
            particle.life -= delta;

            // 根据粒子类型调整运动（上升或下降）
            if (particle.isRising) {
                particle.speedY -= 10f * delta; // 上升粒子会减速
            } else {
                particle.speedY += 10f * delta; // 下降粒子会加速
            }

            if (particle.life <= 0 || particle.x > width || particle.y > height || particle.y < 0) {
                iterator.remove();
            }
        }
    }

    // 26.x：鼠标事件参数改为 MouseButtonEvent
    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        float sliderWidth = 100f;
        float sliderHeight = 20f;
        float sliderX = (width - sliderWidth) / 2;
        float sliderY = height * 0.5f;
        double mouseX = event.x();
        double mouseY = event.y();

        if (mouseX >= sliderX && mouseX <= sliderX + sliderWidth &&
            mouseY >= sliderY && mouseY <= sliderY + sliderHeight) {
            sliderDragging = true;
            updateSliderPosition((float) mouseX);
            return true;
        }

        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        sliderDragging = false;
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double deltaX, double deltaY) {
        if (sliderDragging) {
            updateSliderPosition((float) event.x());
            return true;
        }
        return super.mouseDragged(event, deltaX, deltaY);
    }

    private void updateSliderPosition(float mouseX) {
        float sliderWidth = 100f;
        float sliderX = (width - sliderWidth) / 2;
        sliderPosition = Math.clamp((mouseX - sliderX) / sliderWidth, 0f, 1f);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
    }

    private static class Particle {
        float x;
        float y;
        final float size;
        final float speedX;
        float speedY;
        float life;
        final boolean isRising;

        Particle(float x, float y, float size, float speedX, float speedY, float life, boolean isRising) {
            this.x = x;
            this.y = y;
            this.size = size;
            this.speedX = speedX;
            this.speedY = speedY;
            this.life = life;
            this.isRising = isRising;
        }
    }
}
