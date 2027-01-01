package org.cneko.justarod.client.screen;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.cneko.justarod.packet.MatePayload;
import org.cneko.toneko.common.mod.client.screens.INekoScreen;
import org.cneko.toneko.common.mod.entities.NekoEntity;

import java.util.Locale;

// 交配... （只和自己交配过）（小声）
// 和自己交配不了算是什么 -NT
// 26.x：Screen#render(GuiGraphics) 改为 Screen#extractRenderState(GuiGraphicsExtractor, ...)，
// drawString/drawCenteredString 改为 text/centeredText。
public class MateScreen extends Screen implements INekoScreen {
    public final NekoEntity nekoEntity;
    private AmountSliderWidget amountSlider;
    private TimeSliderWidget timeSlider;
    private Button doneButton;

    // 存储滑块值
    private double amountValue = 1.0;
    private int timeValue = 10;

    public MateScreen(NekoEntity nekoEntity) {
        super(Component.empty());
        this.nekoEntity = nekoEntity;
    }

    @Override
    protected void init() {
        super.init();

        // 数量滑块 (1.0-5.0)
        AmountSliderWidget amount = new AmountSliderWidget(
            width / 2 - 100, height / 2 - 30,
            200, 20,
            Component.translatable("gui.justarod.amount"),
            (float) amountValue
        );
        this.amountSlider = amount;
        addRenderableWidget(amount);

        // 时间滑块 (10-60分钟)
        TimeSliderWidget time = new TimeSliderWidget(
            width / 2 - 100, height / 2,
            200, 20,
            Component.translatable("gui.justarod.time"),
            timeValue
        );
        this.timeSlider = time;
        addRenderableWidget(time);

        // 完成按钮
        Button done = Button.builder(Component.translatable("gui.justarod.done"), _ -> onDone())
            .bounds(width / 2 - 100, height / 2 + 30, 200, 20)
            .build();
        this.doneButton = done;
        addRenderableWidget(done);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        super.extractRenderState(context, mouseX, mouseY, delta);

        // 渲染标题
        context.centeredText(
            font,
            Component.translatable("gui.justarod.mate_settings"),
            width / 2, height / 2 - 60,
            0xFFFFFFFF
        );

        // 渲染滑块提示文字
        context.text(
            font,
            Component.translatable("gui.justarod.amount_hint", String.format(Locale.ROOT, "%.1f", amountValue)),
            width / 2 + 110, height / 2 - 25,
            0xFFAAAAAA
        );

        context.text(
            font,
            Component.translatable("gui.justarod.time_hint", timeValue),
            width / 2 + 110, height / 2 + 5,
            0xFFAAAAAA
        );
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        // 不渲染背景
    }

    private void onDone() {
        ClientPlayNetworking.send(new MatePayload(nekoEntity.getUUID().toString(), amountValue, timeValue));
        onClose();
    }

    @Override
    public NekoEntity getNeko() {
        return nekoEntity;
    }

    // 自定义数量滑块
    private class AmountSliderWidget extends AbstractSliderButton {
        AmountSliderWidget(int x, int y, int width, int height, Component text, float value) {
            super(x, y, width, height, text, (value - 1.0f) / 4.0f);
        }

        @Override
        protected void updateMessage() {
            this.setMessage(Component.translatable("gui.justarod.amount", String.format(Locale.ROOT, "%.1f", this.value * 4 + 1.0f)));
        }

        @Override
        protected void applyValue() {
            amountValue = this.value * 4 + 1.0f;
        }
    }

    // 自定义时间滑块
    private class TimeSliderWidget extends AbstractSliderButton {
        TimeSliderWidget(int x, int y, int width, int height, Component text, int value) {
            super(x, y, width, height, text, (value - 10) / 50.0f);
        }

        @Override
        protected void updateMessage() {
            int minutes = (int) (this.value * 50 + 10);
            this.setMessage(Component.translatable("gui.justarod.time", minutes));
        }

        @Override
        protected void applyValue() {
            timeValue = (int) (this.value * 50 + 10);
        }
    }
}
