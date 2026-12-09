package com.example.whisper.client.dialog;

import com.example.whisper.NameState;
import com.example.whisper.client.context.PlayerContext;
import com.example.whisper.client.screen.DialogScreen;
import com.example.whisper.client.thought.ThoughtManager;
import com.example.whisper.entity.ModEntities;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.Box;

import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * Диалоги «голоса»: тексты, триггеры, ключевые слова и ветка концовки 4 («Сделка»).
 * Свободные ответы игрока сохраняются в NameState.words и потом всплывают в мире.
 */
public final class DialogManager {

    public enum Kind { CALL, DEPTH, STALKER, ROOM, FINALE }

    public enum Effect { NONE, BARGAIN, REFUSE }

    public record Option(String label, String reply, Effect effect) {}

    private static final Random RND = new Random();

    /** Корни слов согласия: «сделка», «согласен», «останусь», «забери», «возьми» ... */
    private static final String[] DEAL_STEMS = {
            "сделк", "соглас", "останусь", "остаюсь", "забери", "возьми", "бери", "договор", "обмен", "займи"};
    /** Корни слов отказа. Слово «нет» сравнивается целиком. */
    private static final String[] REFUSE_STEMS = {"отказ", "уходи", "никогда", "проваливай"};

    private static final String[] GENERIC_REPLIES = {
            "Я запомню.",
            "Повтори это ещё раз. Тише.",
            "Ты уверен, что это сказал ты?",
            "Это не твой голос.",
            "Хорошо. Продолжай."
    };

    /** Напряжённый диалог перед развязкой: глубже этой отметки и после достаточной добычи (или совсем у комнаты). */
    private static final int FINALE_Y = -38;
    private static final int FINALE_Y_HARD = -42;
    private static final int FINALE_MINED = 30;

    private static final String[] FINALE_OPEN = {
            "Осталось совсем немного. Слышишь? Это я стучу изнутри.",
            "Ты почти дошёл. Дальше не нужны ни кирка, ни свет.",
            "Тише. Теперь я говорю прямо."
    };

    private static long age;
    private static boolean depthShown;
    private static boolean finaleShown;
    private static long stalkerCooldown;
    private static int roomGrace;

    private DialogManager() {}

    public static void reset() {
        age = 0;
        depthShown = false;
        finaleShown = false;
        stalkerCooldown = 0;
        roomGrace = 0;
    }

    // ---------- тексты ----------

    public static String prompt(Kind k) {
        return switch (k) {
            case CALL -> withContext("Кто здесь?..");
            case DEPTH -> withContext("Ты спустился глубоко. Ты ведь не хочешь наверх?");
            case FINALE -> finalePrompt();
            case STALKER -> "Оно смотрит на тебя. А ты на него?";
            case ROOM -> "Он — это ты. Здесь нужен только один. Останется тот, кто согласится.";
        };
    }

    /** К обычным репликам добавляется упоминание того, что игрок делал только что. */
    private static String withContext(String base) {
        String tail = PlayerContext.promptTail();
        return tail == null ? base : base + " " + tail;
    }

    /** Финальная реплика собирается из контекста: недавние действия, любимые блоки, прежние слова игрока. */
    private static String finalePrompt() {
        StringBuilder sb = new StringBuilder(FINALE_OPEN[RND.nextInt(FINALE_OPEN.length)]);
        String ctx = PlayerContext.finaleLine();
        if (ctx != null) sb.append(' ').append(ctx);
        String own = NameState.randomWord(RND);
        if (own != null && RND.nextBoolean()) {
            sb.append(" Ты говорил: «").append(own).append("». Это правда?");
        } else {
            sb.append(" Ты ведь знаешь, зачем пришёл?");
        }
        return sb.toString();
    }

    public static List<Option> options(Kind k) {
        return switch (k) {
            case CALL -> List.of(
                    new Option("Это я.", "Я знаю.", Effect.NONE),
                    new Option("Уходи.", "Он не уйдёт. Ты — тоже.", Effect.NONE),
                    new Option("Помоги мне.", "Я помогаю. Продолжай копать.", Effect.NONE));
            case DEPTH -> List.of(
                    new Option("Хочу.", "Тогда почему ты идёшь вниз?", Effect.NONE),
                    new Option("Не знаю.", "Никто не знает. Поэтому остаются.", Effect.NONE),
                    new Option("Кто ты?", "Тот, кто остался раньше.", Effect.NONE));
            case STALKER -> List.of(
                    new Option("Отвернуться", "Оно запомнило, что ты отвернулся.", Effect.NONE),
                    new Option("Смотреть", "Хорошо. Не моргай.", Effect.NONE),
                    new Option("Заговорить с ним", "Оно не умеет отвечать. Оно умеет слушать.", Effect.NONE));
            case FINALE -> List.of(
                    new Option("Я иду дальше.", "Хорошо. Он уже ждёт. Не оглядывайся.", Effect.NONE),
                    new Option("Я хочу наверх.", "Наверх? Ты столько прошёл. Там для тебя больше нет места.", Effect.NONE),
                    new Option("Это ты меня привёл?", "Я только слушал, как ты копаешь. Каждый удар был шагом ко мне.", Effect.NONE));
            case ROOM -> List.of(
                    new Option("Согласиться", "Подойди к нему. И не поднимай руку.", Effect.BARGAIN),
                    new Option("Отказаться", "Тогда бей. Это тоже ответ.", Effect.REFUSE),
                    new Option("Ударить его", "Тогда сделай это.", Effect.NONE));
        };
    }

    // ---------- ситуация ----------

    public static boolean inRoom(MinecraftClient mc) {
        if (mc.player == null || !NameState.roomBuilt) return false;
        double dx = Math.abs(mc.player.getX() - (NameState.roomX + 0.5));
        double dz = Math.abs(mc.player.getZ() - (NameState.roomZ + 0.5));
        double y = mc.player.getY();
        return dx <= 6 && dz <= 6 && y >= NameState.roomY && y <= NameState.roomY + 5;
    }

    public static boolean stalkerNear(MinecraftClient mc, double range) {
        if (mc.player == null || mc.world == null) return false;
        Box box = mc.player.getBoundingBox().expand(range);
        return !mc.world.getEntitiesByType(ModEntities.STALKER, box, e -> true).isEmpty();
    }

    /** Какая ситуация сейчас; null — спокойная поверхность. */
    public static Kind situation(MinecraftClient mc) {
        if (mc.player == null) return null;
        if (!NameState.ended && inRoom(mc)) return Kind.ROOM;
        if (stalkerNear(mc, 40)) return Kind.STALKER;
        if (mc.player.getY() < -20) return Kind.DEPTH;
        return null;
    }

    // ---------- открытие и ответы ----------

    public static void open(MinecraftClient mc, Kind k) {
        if (mc.currentScreen != null) return;
        if (k == Kind.ROOM) {
            NameState.bargainOffered = true;
            NameState.save();
        }
        mc.setScreen(new DialogScreen(k));
    }

    /** Игрок нажал готовую кнопку. */
    public static void answer(Kind k, Option o) {
        apply(o.effect());
        ThoughtManager.say("dlg_" + age + "_" + RND.nextInt(1000), -1, o.reply());
        if (k == Kind.FINALE) echo();
    }

    /** Молчание (Esc) в финальном диалоге — тоже ответ. */
    public static void onSilence(Kind k) {
        if (k != Kind.FINALE) return;
        ThoughtManager.say("dlg_silence_" + age, -1, "Молчишь? Тоже ответ. Я его запомнил.");
        echo();
    }

    private static void echo() {
        String e = PlayerContext.finaleEcho();
        if (e != null) ThoughtManager.say("dlg_echo_" + age, -1, e);
    }

    /** Игрок ввёл свой текст. */
    public static void say(Kind k, String text) {
        String t = text == null ? "" : text.trim();
        if (t.isEmpty()) return;
        NameState.addWord(t);

        Effect e = keywordEffect(t);
        apply(e);

        String reply;
        if (e == Effect.BARGAIN) {
            reply = NameState.roomBuilt ? "Подойди к нему. И не поднимай руку."
                                        : "Я запомню, что ты согласился.";
        } else if (e == Effect.REFUSE) {
            reply = "Хорошо. Но я записал.";
        } else if (k == Kind.FINALE) {
            String shown = t.length() > 40 ? t.substring(0, 40) + "…" : t;
            reply = "«" + shown + "»... Вот что ты скажешь, когда дойдёшь. Я запомнил.";
        } else if (PlayerContext.recentPhrase() != null && RND.nextInt(100) < 35) {
            reply = "Ты " + PlayerContext.recentPhrase() + ", а теперь говоришь со мной. Я запомню.";
        } else if (RND.nextInt(5) < 2) {
            String shown = t.length() > 40 ? t.substring(0, 40) + "…" : t;
            reply = "«" + shown + "»... я запомню.";
        } else {
            reply = GENERIC_REPLIES[RND.nextInt(GENERIC_REPLIES.length)];
        }
        ThoughtManager.say("dlg_" + age + "_" + RND.nextInt(1000), -1, reply);
        if (k == Kind.FINALE) echo();
    }

    private static void apply(Effect e) {
        switch (e) {
            case BARGAIN -> { NameState.bargain = true; NameState.save(); }
            case REFUSE -> { NameState.bargain = false; NameState.save(); }
            default -> {}
        }
    }

    static Effect keywordEffect(String text) {
        String[] tokens = text.toLowerCase(Locale.ROOT).split("[^\\p{L}]+");
        boolean deal = false, refuse = false;
        for (String tok : tokens) {
            if (tok.isEmpty()) continue;
            for (String s : DEAL_STEMS) if (tok.startsWith(s)) deal = true;
            for (String s : REFUSE_STEMS) if (tok.startsWith(s)) refuse = true;
            if (tok.equals("нет")) refuse = true;
        }
        if (deal && !refuse) return Effect.BARGAIN;
        if (refuse && !deal) return Effect.REFUSE;
        return Effect.NONE;
    }

    // ---------- автоматические триггеры ----------

    public static void tick(MinecraftClient mc) {
        age++;
        if (mc.player == null || mc.world == null || mc.currentScreen != null) return;
        if (!NameState.seized || !NameState.introDone || NameState.ended) return;

        // триггер глубины: первый раз, когда игрок ушёл ниже Y = -25
        if (!depthShown && !NameState.roomBuilt && mc.player.getY() < -25) {
            depthShown = true;
            open(mc, Kind.DEPTH);
            return;
        }

        // напряжённый диалог ближе к развязке: глубоко, после заметной добычи (или уже у самой комнаты)
        if (!finaleShown && !NameState.roomBuilt && mc.player.getY() <= FINALE_Y
                && (PlayerContext.minedTotal() >= FINALE_MINED || mc.player.getY() <= FINALE_Y_HARD)) {
            finaleShown = true;
            open(mc, Kind.FINALE);
            return;
        }

        // встреча с Наблюдателем
        if (age % 10 == 0 && age > stalkerCooldown && !NameState.roomBuilt && stalkerNear(mc, 36)) {
            stalkerCooldown = age + 9000;
            open(mc, Kind.STALKER);
            return;
        }

        // в комнате на Y = -45: через 3 секунды «он» заговорит
        if (NameState.roomBuilt && !NameState.bargainOffered && inRoom(mc)) {
            if (++roomGrace > 60) {
                roomGrace = 0;
                open(mc, Kind.ROOM);
            }
        } else {
            roomGrace = 0;
        }
    }
}
