package com.example.whisper.client.anomaly;

import com.example.whisper.NameState;
import com.example.whisper.client.dialog.DialogManager;
import com.example.whisper.client.screen.FakeDeathScreen;
import com.example.whisper.client.screen.FlashQuestionScreen;
import com.example.whisper.client.thought.ThoughtManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

import java.util.Random;

/**
 * Редкие тонкие аномалии:
 *  - ложный экран смерти (один раз за мир);
 *  - вспышка с вопросом в темноте;
 *  - крошечный глаз рядом с прицелом;
 *  - заголовок окна на секунду меняется;
 *  - в чате появляется «твоя» реплика, которую ты не писал (из сохранённых ответов).
 */
public final class Anomalies {

    private static final Random RND = new Random();
    private static final String[] TITLES = {"Не оборачивайся", "Тебя здесь нет", "Он читает это окно"};

    private static long age;
    private static long nextFlash;
    private static long nextEcho;
    private static long titleRestoreAt = -1;
    private static int eyeTicks;

    private Anomalies() {}

    public static void reset() {
        age = 0;
        nextFlash = 6000;
        nextEcho = 5000;
        titleRestoreAt = -1;
        eyeTicks = 0;
    }

    public static void tick(MinecraftClient mc) {
        age++;
        if (eyeTicks > 0) eyeTicks--;
        if (titleRestoreAt > 0 && age >= titleRestoreAt) {
            titleRestoreAt = -1;
            mc.getWindow().setTitle(NameState.forced());
        }

        if (mc.player == null || mc.world == null) return;
        if (!NameState.seized || !NameState.introDone || NameState.ended) return;

        boolean depth = mc.player.getY() < -10;
        boolean calm = mc.currentScreen == null;

        // крошечный глаз у прицела
        if (depth && eyeTicks == 0 && RND.nextInt(2400) == 0) eyeTicks = 14;

        // заголовок окна
        if (titleRestoreAt < 0 && (depth || NameState.nightSeen) && RND.nextInt(3000) == 0) {
            mc.getWindow().setTitle(TITLES[RND.nextInt(TITLES.length)]);
            titleRestoreAt = age + 70;
        }

        // «твои» слова в чате, которых ты не писал
        if (depth && age > nextEcho && !NameState.words.isEmpty() && RND.nextInt(1200) == 0) {
            nextEcho = age + 9000;
            String w = NameState.randomWord(RND);
            if (w != null) {
                mc.inGameHud.getChatHud().addMessage(Text.literal("<" + NameState.forced() + "> " + w));
            }
        }

        if (!calm || DialogManager.inRoom(mc)) return;

        // вспышка с вопросом
        if (depth && age > nextFlash && RND.nextInt(2000) == 0) {
            nextFlash = age + 8000;
            mc.setScreen(new FlashQuestionScreen());
            return;
        }

        // ложный экран смерти: один раз за мир, глубоко внизу
        if (!NameState.fakeDeathShown && mc.player.getY() < -30 && RND.nextInt(2600) == 0) {
            NameState.fakeDeathShown = true;
            NameState.save();
            mc.setScreen(new FakeDeathScreen());
        }
    }

    public static void render(DrawContext ctx, MinecraftClient mc) {
        if (eyeTicks <= 0 || mc.currentScreen != null) return;
        int cx = ctx.getScaledWindowWidth() / 2;
        int cy = ctx.getScaledWindowHeight() / 2;
        int x = cx - 5, y = cy + 18;
        int white = 0x99DDDDDD;
        ctx.fill(x + 2, y, x + 9, y + 1, white);
        ctx.fill(x, y + 1, x + 11, y + 4, white);
        ctx.fill(x + 2, y + 4, x + 9, y + 5, white);
        int shift = (eyeTicks / 5) % 3 - 1; // зрачок косится
        ctx.fill(x + 4 + shift, y + 1, x + 7 + shift, y + 4, 0xFF000000);
        ctx.fill(x + 5 + shift, y + 2, x + 6 + shift, y + 3, 0xFFCC0000);
    }
}
