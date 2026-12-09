package com.example.whisper.client.book;

import com.example.whisper.NameState;
import com.example.whisper.client.thought.ThoughtManager;
import net.minecraft.client.MinecraftClient;

import java.util.ArrayList;
import java.util.List;

/**
 * Текст «Правил безопасности». Страницы зависят от глубины, прогресса и концовок.
 * Разметка: «~» — зачёркнуто, «!» — красным (дописано чужой рукой), «=» — обычный текст.
 * Стиль действует до пустой строки или следующего значка.
 */
public final class RulesBookText {

    private RulesBookText() {}

    public static List<String> pages(MinecraftClient mc) {
        List<String> pages = new ArrayList<>();
        double y = mc.player == null ? 64 : mc.player.getY();
        boolean depth = y < 0;
        boolean traces = ThoughtManager.stage(mc) != ThoughtManager.Stage.SURFACE;

        // концовки переписывают книгу целиком
        if (NameState.ending4) return ending4();
        if (NameState.ending1) return ending1();
        if (!NameState.seized && NameState.ended) return ending2();

        if (depth) {
            pages.add("!ПРАВИЛА БЕЗОПАСНОСТИ\n\n~1. Не копайте вниз.\n!1. Только вниз.\n~2. Не оставайтесь в темноте.\n!2. Темнота — это укрытие.\n~3. Носите факелы.\n!3. Факелы показывают, где ты.");
            pages.add("~4. Не отвечайте, если слышите своё имя.\n!4. Отвечай. Он ждёт.\n~5. Не называйте имя вслух.\n!5. Назови. Один раз.\n\n~6. Спите ночью.\n!6. Ты больше не спишь.");
            pages.add("!Двойник боится\nпервого удара.\n\n!Но удар — тоже ответ.\n\n!После него остаёшься\nне ты.");
            pages.add("!Выйти можно только\nпустым и слепым.\n\n!Ничего не нести.\n!Ничего не освещать.\n\n(Эта книга не считается.)");
            if (NameState.roomBuilt) {
                pages.add("!Назови своё настоящее\nимя. Не ему — в чат.\n\n!Тогда тебя запомнят.\nИ начнут сначала.");
                if (NameState.bargainOffered) {
                    pages.add("!Он предложит остаться.\n\n!Если согласишься —\nподойди и стой.\nНе поднимай руку.\n\n!Четыре секунды.\n\n[M] — ответить ему.");
                } else {
                    pages.add("!Иногда нужно просто\nстоять рядом.\n\n!Не двигаться.\nНе бить.\n\n!Он заговорит сам.\n[M]");
                }
            }
        } else if (traces) {
            pages.add("ПРАВИЛА БЕЗОПАСНОСТИ\n\n1. Не копайте вниз.\n2. Не оставайтесь в темноте.\n~3. Носите с собой факелы.\n!3. Факелы видно издалека.");
            pages.add("~4. Не отвечайте, если слышите своё имя.\n!4. Если слышишь имя — подойди.\n=5. Не называйте имя вслух.\n=6. Спите ночью.\n!Ты не спал. Я вижу.");
            pages.add("Если вы нарушили правило —\nне паникуйте.\n\n!Он уже знает.\n\nСообщите об этом наверху.\n!Наверху никого нет.");
        } else {
            pages.add("ПРАВИЛА БЕЗОПАСНОСТИ\n(выдаются каждому новому жителю)\n\n1. Не копайте вниз.\n2. Не оставайтесь в темноте.\n3. Всегда носите с собой факелы.");
            pages.add("4. Не отвечайте, если слышите своё имя.\n5. Не называйте своё имя вслух.\n6. Ночью спите. Только ночью.\n\nАдминистрация.");
            pages.add("Если вы нарушили правило —\nне паникуйте.\n\nСообщите об этом наверху.\n\n[M] — позвать на помощь.");
        }
        return pages;
    }

    private static List<String> ending1() {
        return List.of(
                "~ПРАВИЛА БЕЗОПАСНОСТИ\n\n!Правила теперь пишет\n" + NameState.FORCED_2 + ".",
                "!Ты ударил первым.\n\n!Теперь первым будет он.\n\n!Не оборачивайся.");
    }

    private static List<String> ending2() {
        return List.of(
                "~1. ~2. ~3. ~4. ~5. ~6.\n\n!Правила больше не нужны.\n\n!Ты вышел.",
                "!Но имя\nможет вернуться.\n\n!Не говори его\nвслух слишком громко.");
    }

    private static List<String> ending4() {
        return List.of(
                "~ПРАВИЛА БЕЗОПАСНОСТИ\n\n!Хорошая сделка.\n\n!Правила больше не нужны:\nты — часть правил.",
                "!7. Не искать " + NameState.chatName() + ".\n\n!Он наверху.\nОн пишет за тебя.\n\n!Ты — пункт 04.",
                "!Если станет тихо —\nэто он спит.\n\n!Если услышишь стук —\nэто он ходит.");
    }
}
