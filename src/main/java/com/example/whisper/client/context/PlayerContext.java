package com.example.whisper.client.context;

import com.example.whisper.client.reaction.BlockCategory;

import java.util.ArrayDeque;
import java.util.Random;

/**
 * Память «голоса» о последних действиях игрока: что и сколько добыто, плавал ли, замирал ли.
 * Из неё берут контекст подсказка по M, обычные диалоги и напряжённый финальный диалог.
 * Все методы вызываются из клиентского потока.
 */
public final class PlayerContext {

    public enum Action {
        NONE, MINE_ORE, MINE_DEEPSLATE, MINE_STONE, MINE_EARTH, MINE_WOOD, MINE_RARE,
        SWIM, LOW_AIR, FREEZE, DIG_SPOT
    }

    /** Насколько «свежим» считается действие: для реплик, подсказки и финала. */
    private static final long FRESH = 1200;       // 60 секунд
    private static final long HINT_FRESH = 600;   // 30 секунд
    private static final long FINALE_FRESH = 3600; // 3 минуты

    private static long now;
    private static Action last = Action.NONE;
    private static long lastAt = -100000;
    private static String lastBlock = "";
    private static int streak;
    private static int total;
    private static final int[] BY_CATEGORY = new int[BlockCategory.values().length];
    private static final ArrayDeque<Long> BREAKS = new ArrayDeque<>();

    private PlayerContext() {}

    public static void reset() {
        now = 0;
        last = Action.NONE;
        lastAt = -100000;
        lastBlock = "";
        streak = 0;
        total = 0;
        java.util.Arrays.fill(BY_CATEGORY, 0);
        BREAKS.clear();
    }

    public static void tick() { now++; }

    // ---------- запись ----------

    public static void record(Action a) {
        last = a;
        lastAt = now;
    }

    public static void onBlockBroken(BlockCategory cat, String path) {
        total++;
        BY_CATEGORY[cat.ordinal()]++;
        if (path.equals(lastBlock)) streak++;
        else { lastBlock = path; streak = 1; }

        BREAKS.addLast(now);
        while (!BREAKS.isEmpty() && now - BREAKS.peekFirst() > 1200) BREAKS.pollFirst();

        switch (cat) {
            case ORE -> record(Action.MINE_ORE);
            case DEEPSLATE -> record(Action.MINE_DEEPSLATE);
            case STONE -> record(Action.MINE_STONE);
            case EARTH -> record(Action.MINE_EARTH);
            case WOOD -> record(Action.MINE_WOOD);
            case RARE -> record(Action.MINE_RARE);
            default -> {}
        }
    }

    // ---------- счётчики ----------

    public static int minedTotal() { return total; }

    /** Сколько одинаковых блоков подряд. */
    public static int streak() { return streak; }

    /** Сколько блоков сломано за последние {@code ticks} тиков. */
    public static int breaksIn(int ticks) {
        int n = 0;
        for (long t : BREAKS) if (now - t <= ticks) n++;
        return n;
    }

    // ---------- чтение ----------

    private static boolean fresh(long window) {
        return last != Action.NONE && now - lastAt <= window;
    }

    /** Последнее действие, если оно ещё свежее. */
    public static Action lastAction() {
        return fresh(FRESH) ? last : Action.NONE;
    }

    private static String phrase(Action a) {
        return switch (a) {
            case MINE_ORE -> "добывал руду";
            case MINE_DEEPSLATE -> "ломал глубинный сланец";
            case MINE_STONE -> "ломал камень";
            case MINE_EARTH -> "копал землю";
            case MINE_WOOD -> "рубил дерево";
            case MINE_RARE -> "тронул то, что трогать нельзя";
            case SWIM -> "плавал под землёй";
            case LOW_AIR -> "задыхался в воде";
            case FREEZE -> "стоял и не двигался";
            case DIG_SPOT -> "копал в одной точке";
            default -> null;
        };
    }

    /** «добывал руду» / «плавал под землёй» ... или null, если ничего свежего. */
    public static String recentPhrase() {
        return phrase(lastAction());
    }

    /** Хвост для обычных диалогов («Кто здесь?..», «Ты спустился глубоко...») или null. */
    public static String promptTail() {
        String p = recentPhrase();
        if (p == null) return null;
        return (now % 2 == 0) ? "Ты только что " + p + ". Я видел." : "Я следил, как ты " + p + ".";
    }

    /** Подпись у клавиши M в левом нижнем углу. */
    public static String hintLabel(String fallback) {
        if (!fresh(HINT_FRESH)) return fallback;
        return switch (last) {
            case MINE_ORE, MINE_DEEPSLATE, MINE_STONE, MINE_EARTH, MINE_WOOD -> "Спросить, зачем";
            case MINE_RARE -> "Не трогай";
            case SWIM, LOW_AIR -> "Позвать";
            case FREEZE -> "Не молчи";
            case DIG_SPOT -> "Остановиться?";
            default -> fallback;
        };
    }

    /** Реплика на нажатие M с учётом последнего действия или null. */
    public static String whisperLine(Random r) {
        if (!fresh(HINT_FRESH)) return null;
        String[] pool = switch (last) {
            case MINE_ORE, MINE_DEEPSLATE, MINE_STONE, MINE_EARTH, MINE_WOOD -> new String[]{
                    "Ты спрашиваешь, зачем? Я тоже. Продолжай.",
                    "Каждый удар отдаётся внизу. Он считает.",
                    "Ты ломаешь, а оно не заживает."};
            case MINE_RARE -> new String[]{
                    "Тише. Ты ещё держишь это в руках.",
                    "Это не твоё. Но ты уже взял."};
            case SWIM -> new String[]{
                    "Вода хорошо слышит. Лучше, чем земля.",
                    "Ты звал под водой. Звук ушёл не наверх."};
            case LOW_AIR -> new String[]{
                    "Дыши. Или не дыши. Здесь это не важно.",
                    "Ты звал, а ответили пузыри."};
            case FREEZE -> new String[]{
                    "Ты стоишь, а я смотрю. Нам обоим нечего сказать?",
                    "Молчание слышно дальше, чем крик."};
            case DIG_SPOT -> new String[]{
                    "Ты копаешь одно и то же место. Я там.",
                    "Остановись. Нет, не останавливайся."};
            default -> null;
        };
        return pool == null ? null : pool[r.nextInt(pool.length)];
    }

    // ---------- финал ----------

    private static String dominantPhrase() {
        int best = -1, bestN = 9;
        for (BlockCategory c : BlockCategory.values()) {
            if (c == BlockCategory.OTHER) continue;
            if (BY_CATEGORY[c.ordinal()] > bestN) { bestN = BY_CATEGORY[c.ordinal()]; best = c.ordinal(); }
        }
        if (best < 0) return null;
        return switch (BlockCategory.values()[best]) {
            case ORE -> "руду";
            case DEEPSLATE -> "глубинный сланец";
            case STONE -> "камень";
            case EARTH -> "землю";
            case WOOD -> "дерево";
            case RARE -> "то, что трогать нельзя";
            default -> null;
        };
    }

    /** Предложение про недавние действия для финального диалога или null. */
    public static String finaleLine() {
        if (fresh(FINALE_FRESH)) {
            switch (last) {
                case MINE_ORE: return "Ты рвал из земли руду, как будто она могла тебя спасти.";
                case MINE_DEEPSLATE: return "Ты ломал тёмный камень и слушал, как он отвечает.";
                case MINE_STONE: return "Ты прошёл сквозь стену за стеной, и ни одна не была лишней.";
                case MINE_EARTH: return "Ты копал землю, как тот, кто прячется.";
                case MINE_WOOD: return "Ты рубил дерево, будто собирался остаться.";
                case MINE_RARE: return "Ты тронул то, что трогать нельзя. И не остановился.";
                case SWIM: return "Ты плавал в воде, где не должно быть воды.";
                case LOW_AIR: return "Ты задыхался под водой и всё равно шёл ко мне.";
                case FREEZE: return "Ты стоял и не двигался. Я смотрел и ждал.";
                case DIG_SPOT: return "Ты копал на одном месте, как будто тебя там звали.";
                default: break;
            }
        }
        String dom = dominantPhrase();
        if (dom != null) return "Больше всего ты ломал " + dom + ". Я слышал каждый удар.";
        if (total > 0) return "Ты сломал " + total + " блоков. Я считал каждый.";
        return null;
    }

    /** Эхо после ответа в финальном диалоге или null. */
    public static String finaleEcho() {
        if (fresh(FINALE_FRESH)) {
            String p = phrase(last);
            if (p != null) return "А ещё я помню, как ты " + p + ".";
        }
        if (total > 0) return "Ты сломал " + total + " блоков. Ни одного не вернул.";
        return null;
    }
}
