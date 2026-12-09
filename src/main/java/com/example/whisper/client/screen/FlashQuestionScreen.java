package com.example.whisper.client.screen;

import com.example.whisper.NameState;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;

import java.util.Random;

/** Вспышка: на секунду всё чернеет и в темноте появляется маленький вопрос. */
public class FlashQuestionScreen extends Screen {

    private static final String[] QUESTIONS = {
            "Ты слышишь?",
            "Ты тоже это видел?",
            "Сколько нас было?",
            "Кто был последним?",
            "Почему ты не оборачиваешься?"
    };

    private static final int SHOW_FROM = 18;
    private static final int END_AT = 100;

    private final String question;
    private int ticks;

    public FlashQuestionScreen() {
        super(Text.literal(""));
        Random r = new Random();
        String own = NameState.randomWord(r);
        question = (own != null && r.nextInt(3) == 0)
                ? "«" + own + "» — это сказал ты?"
                : QUESTIONS[r.nextInt(QUESTIONS.length)];
    }

    @Override public boolean shouldCloseOnEsc() { return true; }
    @Override public boolean shouldPause() { return false; }

    @Override
    protected void init() {
        if (ticks == 0) {
            client.getSoundManager().play(
                    PositionedSoundInstance.master(SoundEvents.AMBIENT_CAVE.value(), 0.5f, 0.9f));
        }
    }

    @Override
    public void tick() {
        ticks++;
        if (ticks >= END_AT) client.setScreen(null);
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        ctx.fill(0, 0, width, height, 0xFF000000);
        if (ticks < SHOW_FROM) return;

        int in = Math.min(255, (ticks - SHOW_FROM) * 10);
        int out = ticks > END_AT - 25 ? Math.max(0, (END_AT - ticks) * 10) : 255;
        int a = Math.max(12, Math.min(in, out));
        ctx.drawCenteredTextWithShadow(textRenderer, question, width / 2, height / 2 - 4, (a << 24) | 0xBBBBBB);
    }
}
