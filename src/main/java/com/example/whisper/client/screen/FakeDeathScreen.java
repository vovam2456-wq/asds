package com.example.whisper.client.screen;

import com.example.whisper.NameState;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;

/**
 * Ложный экран смерти: выглядит как настоящий, но игрок жив.
 * Через 3 секунды экран «ломается» и на чёрном появляется «Ты ещё не умер.».
 */
public class FakeDeathScreen extends Screen {

    private static final int GLITCH_AT = 60;
    private static final int BLACK_UNTIL = 66;
    private static final int END_AT = 140;

    private int ticks;

    public FakeDeathScreen() {
        super(Text.literal(""));
    }

    @Override public boolean shouldCloseOnEsc() { return true; }
    @Override public boolean shouldPause() { return false; }

    @Override
    protected void init() {
        if (ticks == 0) {
            client.getSoundManager().play(
                    PositionedSoundInstance.master(SoundEvents.ENTITY_PLAYER_DEATH, 0.9f, 0.7f));
        }
    }

    @Override
    public void tick() {
        ticks++;
        if (ticks == BLACK_UNTIL) {
            client.getSoundManager().play(
                    PositionedSoundInstance.master(SoundEvents.ENTITY_WARDEN_HEARTBEAT, 0.9f, 0.6f));
        }
        if (ticks >= END_AT) client.setScreen(null);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        // нажатие на «Возродиться» ломает экран раньше времени
        if (ticks < GLITCH_AT && button == 0) {
            int cx = width / 2;
            if (mx >= cx - 100 && mx <= cx + 100 && my >= height / 4.0 + 72 && my <= height / 4.0 + 112) {
                ticks = GLITCH_AT;
            }
        }
        return true;
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        int cx = width / 2, cy = height / 2;

        if (ticks >= GLITCH_AT) {
            ctx.fill(0, 0, width, height, 0xFF000000);
            if (ticks >= BLACK_UNTIL) {
                int a = Math.min(255, (ticks - BLACK_UNTIL) * 12);
                int fade = ticks > END_AT - 20 ? Math.max(0, (END_AT - ticks) * 12) : 255;
                a = Math.max(12, Math.min(a, fade));
                ctx.drawCenteredTextWithShadow(textRenderer, "Ты ещё не умер.", cx, cy - 4, (a << 24) | 0xAA0000);
            }
            return;
        }

        // «настоящий» экран смерти
        ctx.fillGradient(0, 0, width, height, 0x60500000, 0xA0803030);

        MatrixStack m = ctx.getMatrices();
        m.push();
        m.translate(cx, 30, 0);
        m.scale(2f, 2f, 1f);
        ctx.drawCenteredTextWithShadow(textRenderer, "Ты умер!", 0, 0, 0xFFFFFFFF);
        m.pop();

        ctx.drawCenteredTextWithShadow(textRenderer, NameState.forced() + " упал с большой высоты", cx, 85, 0xFFFFFFFF);
        ctx.drawCenteredTextWithShadow(textRenderer, "Счёт: 0", cx, 100, 0xFFFFFFFF);

        // ненастоящие кнопки
        drawButton(ctx, cx, height / 4 + 72, "Возродиться", mouseX, mouseY);
        drawButton(ctx, cx, height / 4 + 96, "Выйти в главное меню", mouseX, mouseY);

        // перед сбоем экран на мгновение дёргается
        if (ticks > GLITCH_AT - 4) ctx.fill(0, 0, width, height, 0x66000000);
    }

    private void drawButton(DrawContext ctx, int cx, int y, String label, int mx, int my) {
        boolean hover = mx >= cx - 100 && mx <= cx + 100 && my >= y && my <= y + 20;
        ctx.fill(cx - 100, y, cx + 100, y + 20, 0xFF000000);
        ctx.fill(cx - 99, y + 1, cx + 99, y + 19, hover ? 0xFF6F6FA0 : 0xFF6F6F6F);
        ctx.drawCenteredTextWithShadow(textRenderer, label, cx, y + 6, 0xFFFFFFFF);
    }
}
