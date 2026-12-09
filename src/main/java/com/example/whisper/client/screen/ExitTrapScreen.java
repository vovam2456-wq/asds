package com.example.whisper.client.screen;

import com.example.whisper.client.exit.ExitTrap;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;

import java.util.Random;

/**
 * Перехват выхода: полностью чёрный экран, «Друг, уже уходишь?», криповые звуки
 * (гул, шёпот, помехи, сердцебиение — только стандартные звуки Minecraft) и одна кнопка «Скоро вернусь!».
 * Esc не закрывает экран. Мир на паузе, пока экран открыт.
 */
public class ExitTrapScreen extends Screen {

    private static final String TITLE = "Друг, уже уходишь?";
    private static final String BUTTON = "Скоро вернусь!";
    private static final String FAREWELL = "Я подожду.";

    private static final int TYPE_FROM = 30;
    private static final int TYPE_STEP = 3;
    private static final int BTN_W = 120;
    private static final int BTN_H = 20;
    private static final int LEAVE_DELAY = 50;

    private final boolean wasFullscreen;
    private final Random rnd = new Random();

    private boolean started;
    private int ticks;
    private int leaveAt = -1;
    private int staticUntil;

    public ExitTrapScreen(boolean wasFullscreen) {
        super(Text.literal(""));
        this.wasFullscreen = wasFullscreen;
    }

    @Override public boolean shouldCloseOnEsc() { return false; }
    @Override public boolean shouldPause() { return true; }

    private int typed() { return Math.max(0, Math.min(TITLE.length(), (ticks - TYPE_FROM) / TYPE_STEP)); }
    private int buttonFrom() { return TYPE_FROM + TITLE.length() * TYPE_STEP + 40; }
    private boolean buttonVisible() { return ticks >= buttonFrom() && leaveAt < 0; }

    private int btnX() { return width / 2 - BTN_W / 2; }
    private int btnY() { return height / 2 + 18; }

    private void play(SoundEvent ev, float pitch, float volume) {
        client.getSoundManager().play(PositionedSoundInstance.master(ev, pitch, volume));
    }

    @Override
    protected void init() {
        // init() вызывается и при смене разрешения (полный экран), поэтому свой флаг
        if (started) return;
        started = true;
        client.getSoundManager().stopSounds(null, SoundCategory.AMBIENT);
        client.getSoundManager().stopSounds(null, SoundCategory.MUSIC);
        play(SoundEvents.ENTITY_WARDEN_NEARBY_CLOSE, 0.6f, 0.8f);
    }

    @Override
    public void tick() {
        ticks++;

        // сердцебиение учащается
        int beat = Math.max(14, 30 - ticks / 25);
        if (ticks % beat == 0) play(SoundEvents.ENTITY_WARDEN_HEARTBEAT, 0.7f + rnd.nextFloat() * 0.2f, 0.9f);
        // низкий гул, шёпот, дыхание
        if (ticks % 110 == 20) play(SoundEvents.AMBIENT_CAVE.value(), 0.5f, 0.7f);
        if (ticks % 140 == 60) play(SoundEvents.ENTITY_WARDEN_AMBIENT, 0.5f, 0.35f);
        if (ticks % 170 == 100) play(SoundEvents.ENTITY_PLAYER_BREATH, 0.6f, 0.7f);
        // помехи: короткие щелчки и полосы на экране
        if (ticks % 95 == 70) {
            staticUntil = ticks + 6;
            play(SoundEvents.BLOCK_SCULK_SENSOR_CLICKING, 0.5f + rnd.nextFloat() * 0.3f, 0.6f);
        }

        if (leaveAt >= 0 && ticks >= leaveAt) ExitTrap.finish(client, wasFullscreen);
    }

    private void press() {
        if (!buttonVisible()) return;
        leaveAt = ticks + LEAVE_DELAY;
        play(SoundEvents.ENTITY_WARDEN_HEARTBEAT, 0.5f, 1.0f);
    }

    private boolean overButton(double mx, double my) {
        return mx >= btnX() && mx <= btnX() + BTN_W && my >= btnY() && my <= btnY() + BTN_H;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0 && buttonVisible() && overButton(mx, my)) {
            press();
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (buttonVisible() && (keyCode == 257 || keyCode == 335 || keyCode == 32)) { // Enter / Space
            press();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        ctx.fill(0, 0, width, height, 0xFF000000);
        int cx = width / 2, cy = height / 2;

        // полосы помех
        if (ticks < staticUntil) {
            for (int i = 0; i < 14; i++) {
                int y = rnd.nextInt(Math.max(1, height));
                int a = 20 + rnd.nextInt(50);
                ctx.fill(0, y, width, y + 1, (a << 24) | 0x888888);
            }
        }

        if (leaveAt >= 0) {
            int a = Math.min(255, (ticks - (leaveAt - LEAVE_DELAY)) * 12 + 12);
            ctx.drawCenteredTextWithShadow(textRenderer, FAREWELL, cx, cy - 4, (a << 24) | 0xAA0000);
            return;
        }

        // заголовок, иногда дёргается
        int n = typed();
        String shown = TITLE.substring(0, n);
        if (n < TITLE.length() && ticks >= TYPE_FROM && ticks / 10 % 2 == 0) shown += "_";
        int jx = ticks % 70 < 3 ? rnd.nextInt(5) - 2 : 0;
        int jy = ticks % 70 < 3 ? rnd.nextInt(5) - 2 : 0;
        ctx.drawCenteredTextWithShadow(textRenderer, shown, cx + jx, cy - 12 + jy, 0xFFBBBBBB);

        // кнопка появляется из темноты
        if (buttonVisible()) {
            int a = Math.max(12, Math.min(255, (ticks - buttonFrom()) * 13));
            boolean hot = overButton(mouseX, mouseY);
            int border = (a << 24) | (hot ? 0x880000 : 0x444444);
            int bx = btnX(), by = btnY();
            ctx.fill(bx, by, bx + BTN_W, by + 1, border);
            ctx.fill(bx, by + BTN_H - 1, bx + BTN_W, by + BTN_H, border);
            ctx.fill(bx, by, bx + 1, by + BTN_H, border);
            ctx.fill(bx + BTN_W - 1, by, bx + BTN_W, by + BTN_H, border);
            ctx.drawCenteredTextWithShadow(textRenderer, BUTTON, cx, by + 6, (a << 24) | (hot ? 0xAA0000 : 0x888888));
        }
    }
}
