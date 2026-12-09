package com.example.whisper;

import net.minecraft.entity.player.PlayerEntity;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

public final class NameState {
    public static final String FORCED = "Заблудший_04";
    public static final String FORCED_2 = "Заблудший_05";

    private static final String WORD_SEP = "¦";
    private static final int MAX_WORDS = 12;

    public static volatile boolean seized;
    public static volatile boolean ended;
    public static volatile boolean ending1;
    public static volatile boolean ending4;       // концовка 4 «Сделка»
    public static volatile boolean bargainOffered; // диалог в комнате уже показывали
    public static volatile boolean bargain;       // игрок согласился на сделку
    public static volatile boolean bookGiven;     // «Правила безопасности» выданы
    public static volatile boolean fakeDeathShown;
    public static volatile boolean nightSeen;
    public static volatile boolean roomBuilt;
    public static volatile boolean hutBuilt;
    public static volatile boolean introDone;
    public static volatile int roomX, roomY, roomZ; // roomY = Y пола комнаты

    /** Свободные ответы игрока из диалогов. Переиспользуются в табличках, мыслях и чате двойника. */
    public static final List<String> words = new CopyOnWriteArrayList<>();

    public static String realName;
    public static String launcher;
    public static String rememberedName; // глобально: имя, которое «запомнили» (концовка 3)
    public static UUID localUuid;

    private static Path file;
    private static Path globalFile;

    private NameState() {}

    /** Какой ник сейчас навязан. После концовки 1 в этом мире ты уже «Заблудший_05». */
    public static String forced() { return ending1 ? FORCED_2 : FORCED; }

    public static boolean isLocal(PlayerEntity p) {
        return seized && localUuid != null && localUuid.equals(p.getUuid());
    }

    /** Имя, от которого «пишет» двойник после концовки 4. */
    public static String chatName() {
        if (realName != null && !realName.isBlank()) return realName;
        if (launcher != null && !launcher.isBlank()) return launcher;
        return "Игрок";
    }

    /** Сохраняет свободный ответ игрока (очищенный и укороченный). */
    public static void addWord(String raw) {
        if (raw == null) return;
        String s = raw.replace(WORD_SEP, " ").replace('\n', ' ').replace('\r', ' ').trim();
        if (s.length() < 2) return;
        if (s.length() > 60) s = s.substring(0, 60);
        words.add(s);
        while (words.size() > MAX_WORDS) words.remove(0);
        save();
    }

    /** Случайный сохранённый ответ или null, если игрок ещё ничего не говорил. */
    public static String randomWord(Random rnd) {
        if (words.isEmpty()) return null;
        try {
            return words.get(rnd.nextInt(words.size()));
        } catch (IndexOutOfBoundsException e) {
            return null;
        }
    }

    public static void load(Path configDir, String key) {
        seized = false; ended = false; ending1 = false; nightSeen = false;
        roomBuilt = false; hutBuilt = false; introDone = false;
        ending4 = false; bargainOffered = false; bargain = false; bookGiven = false; fakeDeathShown = false;
        words.clear();
        roomX = roomY = roomZ = 0; realName = null; launcher = null;

        Path dir = configDir.resolve("whisper");
        file = dir.resolve(key.replaceAll("[^\\w.-]", "_") + ".properties");
        globalFile = dir.resolve("_global.properties");

        Properties g = read(globalFile);
        rememberedName = g.getProperty("rememberedName");

        Properties p = read(file);
        seized = b(p, "seized"); ended = b(p, "ended"); ending1 = b(p, "ending1");
        nightSeen = b(p, "nightSeen"); roomBuilt = b(p, "roomBuilt"); hutBuilt = b(p, "hutBuilt");
        introDone = b(p, "introDone");
        ending4 = b(p, "ending4"); bargainOffered = b(p, "bargainOffered"); bargain = b(p, "bargain");
        bookGiven = b(p, "bookGiven"); fakeDeathShown = b(p, "fakeDeathShown");
        roomX = i(p, "roomX"); roomY = i(p, "roomY"); roomZ = i(p, "roomZ");
        realName = p.getProperty("realName");
        launcher = p.getProperty("launcher");

        String w = p.getProperty("words");
        if (w != null && !w.isEmpty()) {
            for (String part : w.split(WORD_SEP)) {
                if (!part.isBlank()) words.add(part);
            }
        }
    }

    public static void save() {
        if (file == null) return;
        Properties p = new Properties();
        p.setProperty("seized", String.valueOf(seized));
        p.setProperty("ended", String.valueOf(ended));
        p.setProperty("ending1", String.valueOf(ending1));
        p.setProperty("ending4", String.valueOf(ending4));
        p.setProperty("bargainOffered", String.valueOf(bargainOffered));
        p.setProperty("bargain", String.valueOf(bargain));
        p.setProperty("bookGiven", String.valueOf(bookGiven));
        p.setProperty("fakeDeathShown", String.valueOf(fakeDeathShown));
        p.setProperty("nightSeen", String.valueOf(nightSeen));
        p.setProperty("roomBuilt", String.valueOf(roomBuilt));
        p.setProperty("hutBuilt", String.valueOf(hutBuilt));
        p.setProperty("introDone", String.valueOf(introDone));
        p.setProperty("roomX", String.valueOf(roomX));
        p.setProperty("roomY", String.valueOf(roomY));
        p.setProperty("roomZ", String.valueOf(roomZ));
        if (realName != null) p.setProperty("realName", realName);
        if (launcher != null) p.setProperty("launcher", launcher);
        if (!words.isEmpty()) p.setProperty("words", String.join(WORD_SEP, words));
        write(file, p);
    }

    public static void saveGlobal() {
        if (globalFile == null) return;
        Properties g = new Properties();
        if (rememberedName != null) g.setProperty("rememberedName", rememberedName);
        write(globalFile, g);
    }

    /** Полный сброс мира (после концовки 3): интро пройдёт заново. */
    public static void resetWorldFlags() {
        seized = false; ended = false; ending1 = false; nightSeen = false;
        roomBuilt = false; hutBuilt = false; introDone = false;
        ending4 = false; bargainOffered = false; bargain = false; bookGiven = false; fakeDeathShown = false;
        words.clear();
        realName = null;
        save();
    }

    /** Файл состояния текущего мира (null вне мира). Нужен, чтобы стереть его вместе с сохранением. */
    public static Path stateFile() { return file; }

    public static void reset() { localUuid = null; file = null; globalFile = null; }

    private static boolean b(Properties p, String k) { return Boolean.parseBoolean(p.getProperty(k, "false")); }
    private static int i(Properties p, String k) {
        try { return Integer.parseInt(p.getProperty(k, "0")); } catch (NumberFormatException e) { return 0; }
    }

    private static Properties read(Path f) {
        Properties p = new Properties();
        try {
            if (f != null && Files.exists(f)) {
                try (var in = Files.newInputStream(f)) {
                    p.load(new InputStreamReader(in, StandardCharsets.UTF_8));
                }
            }
        } catch (IOException ignored) {}
        return p;
    }

    private static void write(Path f, Properties p) {
        try {
            Files.createDirectories(f.getParent());
            try (var out = Files.newBufferedWriter(f, StandardCharsets.UTF_8)) { p.store(out, null); }
        } catch (IOException ignored) {}
    }
}
