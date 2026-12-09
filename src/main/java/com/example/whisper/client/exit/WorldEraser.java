package com.example.whisper.client.exit;

import com.example.whisper.NameState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.server.integrated.IntegratedServer;
import net.minecraft.util.WorldSavePath;
import net.minecraft.world.level.storage.LevelStorage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;

/**
 * Удаление папки сохранения после выхода из мира.
 *
 * Порядок безопасности:
 *  1. ДО выхода (сервер ещё жив) строится {@link Plan}: папка мира должна лежать ровно на один уровень
 *     внутри {@code <gameDir>/saves}, не быть символьной ссылкой и содержать level.dat.
 *  2. Мир закрывается как при обычном «Сохранить и выйти».
 *  3. В фоновом потоке ждём, пока интегрированный сервер отпустит session.lock
 *     (пока он держит замок, {@code LevelStorage.createSession} не получится).
 *  4. Путь проверяется повторно и только потом удаляется дерево файлов (ссылки не разворачиваются).
 *  5. Файл состояния мира в config/whisper удаляется, только если папка мира реально исчезла.
 *
 * Для разработки: JVM-флаг {@code -Dwhisper.noerase=true} отключает удаление.
 */
public final class WorldEraser {

    public record Plan(Path saves, Path world) {}

    private static final Logger LOG = LoggerFactory.getLogger("whisper-eraser");
    private static final int LOCK_ATTEMPTS = 80;     // 80 * 500 мс = 40 секунд ожидания закрытия сервера
    private static final int DELETE_ATTEMPTS = 6;

    private WorldEraser() {}

    /** Вызывать до закрытия мира. null — удалять нельзя (или отключено флагом). */
    public static Plan plan(MinecraftClient mc) {
        if (Boolean.getBoolean("whisper.noerase")) {
            LOG.info("whisper.noerase=true: сохранение не удаляется");
            return null;
        }
        try {
            IntegratedServer server = mc.getServer();
            if (server == null) return null;

            Path saves = mc.runDirectory.toPath().resolve("saves").toRealPath();
            Path world = server.getSavePath(WorldSavePath.ROOT).toAbsolutePath().normalize();
            if (Files.isSymbolicLink(world)) return refuse("папка мира — символьная ссылка: " + world);

            Path realWorld = world.toRealPath();
            if (!isDirectChild(saves, realWorld)) return refuse(realWorld + " не лежит прямо в " + saves);
            if (!Files.isRegularFile(realWorld.resolve("level.dat"))) return refuse("нет level.dat в " + realWorld);
            return new Plan(saves, realWorld);
        } catch (Exception e) {
            return refuse("ошибка проверки пути: " + e);
        }
    }

    private static Plan refuse(String why) {
        LOG.warn("Сохранение не будет удалено: {}", why);
        return null;
    }

    private static boolean isDirectChild(Path saves, Path world) {
        return world.startsWith(saves) && saves.equals(world.getParent());
    }

    /** Вызывать после {@code client.disconnect(...)}. Работает в фоновом потоке, клиент не блокируется. */
    public static void eraseAsync(Plan plan, Path stateFile, LevelStorage storage) {
        if (plan == null) return;
        Thread t = new Thread(() -> run(plan, stateFile, storage), "whisper-eraser");
        t.start();
    }

    private static void run(Plan plan, Path stateFile, LevelStorage storage) {
        String folder = plan.world().getFileName().toString();

        // 3) ждём, пока сервер полностью закроет мир и отпустит session.lock
        boolean released = false;
        for (int i = 0; i < LOCK_ATTEMPTS && !released; i++) {
            try (LevelStorage.Session ignored = storage.createSession(folder)) {
                released = true;
            } catch (Throwable e) {
                sleep(500);
            }
        }
        if (!released) {
            LOG.warn("Сервер не отпустил мир {} за отведённое время: удаление отменено", folder);
            return;
        }

        // 4) повторная проверка пути прямо перед удалением
        try {
            if (Files.isSymbolicLink(plan.world())
                    || !Files.isDirectory(plan.world(), LinkOption.NOFOLLOW_LINKS)
                    || !isDirectChild(plan.saves(), plan.world().toRealPath())) {
                LOG.warn("Путь {} не прошёл повторную проверку: удаление отменено", plan.world());
                return;
            }
        } catch (IOException e) {
            LOG.warn("Не удалось проверить путь {}: {}", plan.world(), e.toString());
            return;
        }

        for (int i = 0; i < DELETE_ATTEMPTS && Files.exists(plan.world(), LinkOption.NOFOLLOW_LINKS); i++) {
            try {
                deleteTree(plan.world());
            } catch (IOException e) {
                LOG.info("Попытка удаления {} не удалась: {}", i + 1, e.toString());
                sleep(500);
            }
        }

        if (Files.exists(plan.world(), LinkOption.NOFOLLOW_LINKS)) {
            LOG.warn("Папка {} не удалена полностью", plan.world());
            return;
        }
        LOG.info("Сохранение {} удалено", folder);

        // 5) состояние мира в config/whisper
        deleteStateFile(stateFile);
    }

    private static void deleteTree(Path root) throws IOException {
        Files.walkFileTree(root, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                Files.delete(file);   // ссылка удаляется сама, по ней не ходим
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult postVisitDirectory(Path dir, IOException exc) throws IOException {
                if (exc != null) throw exc;
                Files.delete(dir);
                return FileVisitResult.CONTINUE;
            }
        });
    }

    private static void deleteStateFile(Path stateFile) {
        if (stateFile == null) return;
        try {
            Path parent = stateFile.getParent();
            if (parent == null || parent.getFileName() == null
                    || !parent.getFileName().toString().equals("whisper")) return;
            Files.deleteIfExists(stateFile);
        } catch (IOException e) {
            LOG.info("Не удалось удалить файл состояния {}: {}", stateFile, e.toString());
        }
    }

    private static void sleep(long ms) {
        try { Thread.sleep(ms); } catch (InterruptedException ignored) { Thread.currentThread().interrupt(); }
    }

    /** Нужен ExitTrap: путь к файлу состояния текущего мира (до DISCONNECT, который обнуляет NameState). */
    public static Path currentStateFile() { return NameState.stateFile(); }
}
