package com.example.whisper.client.screen;

import com.example.whisper.client.thought.ThoughtManager;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.MessageScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.text.Text;

/** Чёрный экран концовок 1 («Подмена»), 3 («Нарушитель») и 4 («Сделка»). После 1 и 3 выход в главное меню, после 4 игрок остаётся в мире. */
public class EndingScreen extends Screen {

    private final int mode;
    private int ticks;

    public EndingScreen(int mode) {
        super(Text.literal(""));
        this.mode = mode;
    }

    @Override public boolean shouldCloseOnEsc() { return false; }
    @Override public boolean shouldPause() { return false; }

    @Override
    public void tick() {
        ticks++;
        if (mode == 4) {
            // «Сделка»: игрок не выходит из мира, он остаётся запертым внизу
            if (ticks > 250) {
                client.setScreen(null);
                ThoughtManager.say("bargain_done", -1, "Наверху кто-то ходит. Моими шагами.");
            }
            return;
        }
        if (ticks > 260) leave();
    }

    private void leave() {
        if (client.world != null) client.world.disconnect();
        client.disconnect(new MessageScreen(Text.translatable("menu.savingLevel")));
        client.setScreen(new TitleScreen());
    }

    private static String typed(String s, int ticksSinceStart) {
        int n = Math.max(0, Math.min(s.length(), ticksSinceStart / 2));
        return s.substring(0, n);
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        ctx.fill(0, 0, width, height, 0xFF000000);
        int cx = width / 2, cy = height / 2;

        if (mode == 4) {
            ctx.drawCenteredTextWithShadow(textRenderer,
                    typed("Хорошая сделка.", ticks - 30), cx, cy - 12, 0xFFBBBBBB);
            ctx.drawCenteredTextWithShadow(textRenderer,
                    typed("Наверх пойду я.", ticks - 110), cx, cy + 8, 0xFFAA0000);
        } else if (mode == 1) {
            ctx.drawCenteredTextWithShadow(textRenderer,
                    typed("Спасибо. Теперь моя очередь.", ticks - 50), cx, cy, 0xFFBBBBBB);
        } else {
            ctx.drawCenteredTextWithShadow(textRenderer,
                    typed("Как тебя зовут?..", ticks - 20), cx, cy - 12, 0xFFBBBBBB);
            ctx.drawCenteredTextWithShadow(textRenderer,
                    typed("...я запомню.", ticks - 110), cx, cy + 8, 0xFFAA0000);
        }
    }
}
