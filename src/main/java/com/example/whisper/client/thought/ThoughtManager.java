package com.example.whisper.client.thought;

import com.example.whisper.NameState;
import com.example.whisper.client.screen.IntroScreen;
import com.example.whisper.entity.ModEntities;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.Box;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

public final class ThoughtManager {

    public enum Stage { SURFACE, TRACES, DEPTH }

    private record Line(Text text, int holdTicks) {}

    private static final Deque<Line> QUEUE = new ArrayDeque<>();
    private static final Map<String, Long> LAST_FIRED = new HashMap<>();
    private static final Random RND = new Random();

    private static final String[] FAKE_ADVICE = {
            "Копай дальше. Там тупик — это нормально.",
            "Факелы больше не нужны.",
            "Не оборачивайся.",
            "Вниз. Только вниз.",
            "Тебя ждут внизу."
    };
    private static final String[] LIAR = {
            "Здесь безопасно.",
            "Рядом никого нет.",
            "Можно спокойно отдохнуть."
    };
    private static final String[] GHOST_CHAT = {
            "не копай вниз",
            "он читает твои мысли",
            "ты ведь тоже не помнишь?",
            "не верь строке над хотбаром",
            "он уже стоит за тобой"
    };
    private static final SoundEvent[] ODD_SOUNDS = {
            SoundEvents.ENTITY_PLAYER_BREATH,
            SoundEvents.BLOCK_WOODEN_DOOR_OPEN,
            SoundEvents.BLOCK_STONE_BUTTON_CLICK_ON
    };

    /** Сколько тиков рисовать «лишний слот» хотбара (HudGlitch). */
    public static int glitchTicks;

    private static long age;
    private static int wait;
    private static boolean nightSeen;
    private static boolean depthEntered;
    private static Perspective lastPerspective;
    private static long nextFake = 600;
    private static long nextChat = 3000;
    private static long nextLiar = 4500;
    private static long nextSound = 1800;
    private static long nextShot = 0;
    private static long liarSoundAt = -1;
    private static long relapseAt = -1;
    private static double lastX, lastZ, winY;
    private static int idle, winTicks;

    private ThoughtManager() {}

    public static void reset() {
        QUEUE.clear(); LAST_FIRED.clear();
        age = 0; wait = 0; nightSeen = false; depthEntered = false;
        lastPerspective = null; nextFake = 600; nextChat = 3000; nextLiar = 4500;
        nextSound = 1800; nextShot = 0; liarSoundAt = -1; relapseAt = -1;
        idle = 0; winTicks = 0; glitchTicks = 0;
    }

    public static Stage stage(MinecraftClient mc) {
        if (mc.player != null && mc.player.getY() < 0) return Stage.DEPTH;
        return nightSeen ? Stage.TRACES : Stage.SURFACE;
    }

    public static void say(String id, int cooldown, String text) {
        say(id, cooldown, text, null, null);
    }

    public static void say(String id, int cooldown, String text, String cut, String twisted) {
        Long last = LAST_FIRED.get(id);
        if (last != null && (cooldown < 0 || age - last < cooldown)) return;
        LAST_FIRED.put(id, age);

        MinecraftClient mc = MinecraftClient.getInstance();
        if (cut != null && twisted != null && stage(mc) == Stage.DEPTH) {
            QUEUE.add(new Line(Text.literal(cut), 35));
            QUEUE.add(new Line(Text.literal(twisted), 80));
        } else {
            QUEUE.add(new Line(Text.literal(text), 80));
        }
    }

    /** Концовка 2: текст рассыпается на символы, затем звучит настоящее имя. */
    public static void crumble(String text) {
        QUEUE.clear(); wait = 0;
        String glyphs = "░▒▓#%@&";
        for (int step = 1; step <= 8; step++) {
            StringBuilder sb = new StringBuilder();
            for (char c : text.toCharArray()) {
                if (c == ' ') sb.append(c);
                else sb.append(RND.nextInt(8) < step ? glyphs.charAt(RND.nextInt(glyphs.length())) : c);
            }
            QUEUE.add(new Line(Text.literal(sb.toString()), 5));
        }
        QUEUE.add(new Line(Text.literal(""), 25));
        String real = NameState.realName == null ? "" : NameState.realName;
        QUEUE.add(new Line(Text.literal("Меня зовут " + real + "."), 100));
        relapseAt = age + 400 + 200; // возможный «откат» через ~30 секунд
    }

    public static void tick(MinecraftClient mc) {
        if (mc.player == null || mc.world == null || mc.currentScreen instanceof IntroScreen) return;
        age++;
        boolean active = NameState.seized;

        if (glitchTicks > 0) glitchTicks--;

        // очередь Action Bar
        if (wait > 0) wait--;
        else if (!QUEUE.isEmpty()) {
            Line l = QUEUE.poll();
            mc.inGameHud.setOverlayMessage(l.text(), false);
            wait = l.holdTicks();
        }

        // ложный откат после концовки 2 (идея: «имя вернулось на секунду»)
        if (relapseAt > 0 && age >= relapseAt) {
            relapseAt = -1;
            if (RND.nextInt(100) < 35) {
                NameState.seized = true;
                NameState.save();
                say("relapse", -1, "Ты думал, это всё?");
            }
        }

        // название окна игры
        if (active && age % 100 == 0) mc.getWindow().setTitle(NameState.forced());

        Perspective p = mc.options.getPerspective();
        if (lastPerspective != null && p != lastPerspective && p != Perspective.FIRST_PERSON) {
            say("f5", 2400, "Такое чувство, будто кто-то стоит прямо за спиной...");
        }
        lastPerspective = p;

        long t = mc.world.getTimeOfDay() % 24000L;
        if (!nightSeen && t >= 13000 && t < 23000) {
            nightSeen = true;
            say("night", -1, "Я не могу уснуть. Я точно слышу, как кто-то дышит за стеной.");
        }

        if (!depthEntered && mc.player.getY() < 0) {
            depthEntered = true;
            QUEUE.clear(); wait = 0;
            say("depth_enter", -1,
                    "Здесь слишком тихо. Нужно вернуться наверх.",
                    "Здесь слишком тихо. Нужно вернуться на...",
                    "...глубже. Он ждёт внизу.");
        }

        if (!active) return;

        Stage st = stage(mc);

        // ложные советы на глубине
        if (st == Stage.DEPTH && age > nextFake) {
            nextFake = age + 700 + RND.nextInt(900);
            say("fake_" + age, -1, FAKE_ADVICE[RND.nextInt(FAKE_ADVICE.length)]);
        }

        // реакции на действия игрока
        double dx = mc.player.getX() - lastX, dz = mc.player.getZ() - lastZ;
        idle = (dx * dx + dz * dz < 0.0004) ? idle + 1 : 0;
        lastX = mc.player.getX(); lastZ = mc.player.getZ();
        if (idle == 400) say("idle", 3000, "Почему ты остановился?");

        if (++winTicks >= 200) {
            double dy = mc.player.getY() - winY;
            if (dy <= -8 && mc.player.getPitch() > 45) say("dig", 3000, "Правильно.");
            else if (dy >= 10 && mc.player.getY() < 0) {
                QUEUE.clear(); wait = 0;
                QUEUE.add(new Line(Text.literal("Не..."), 40));
            }
            winY = mc.player.getY();
            winTicks = 0;
        }

        // «Заблудший_03» пишет в чат
        if (st != Stage.SURFACE && age > nextChat) {
            nextChat = age + 3000 + RND.nextInt(3000);
            mc.inGameHud.getChatHud().addMessage(
                    Text.literal("<Заблудший_03> " + GHOST_CHAT[RND.nextInt(GHOST_CHAT.length)]));
        }

        // ложное спокойствие, а потом дыхание за спиной
        if (st != Stage.SURFACE && age > nextLiar) {
            nextLiar = age + 3600 + RND.nextInt(3000);
            say("liar_" + age, -1, LIAR[RND.nextInt(LIAR.length)]);
            liarSoundAt = age + 160;
        }
        if (liarSoundAt > 0 && age >= liarSoundAt) {
            liarSoundAt = -1;
            playNearby(mc, SoundEvents.ENTITY_PLAYER_BREATH, 0.8f);
        }

        // звуки без источника: чем глубже, тем громче
        if (st == Stage.DEPTH && age > nextSound) {
            nextSound = age + 1200 + RND.nextInt(1200);
            float depth = (float) Math.min(1.0, -mc.player.getY() / 45.0);
            playNearby(mc, ODD_SOUNDS[RND.nextInt(ODD_SOUNDS.length)], 0.3f + 0.7f * depth);
        }

        // сбой интерфейса: лишний пустой слот хотбара
        if (st == Stage.DEPTH && glitchTicks == 0 && RND.nextInt(1500) == 0) glitchTicks = 20;

        // «скриншот, которого ты не делал»: когда рядом Наблюдатель
        if (age > nextShot && age % 20 == 0) {
            Box box = mc.player.getBoundingBox().expand(48);
            if (!mc.world.getEntitiesByType(ModEntities.STALKER, box, e -> true).isEmpty()
                    || !mc.world.getEntitiesByType(ModEntities.DOUBLE, box, e -> true).isEmpty()) {
                nextShot = age + 6000;
                ScreenshotRecorder.saveScreenshot(mc.runDirectory, mc.getFramebuffer(), msg -> {});
            }
        }
    }

    public static void playNearby(MinecraftClient mc, SoundEvent ev, float vol) {
        double ang = RND.nextDouble() * Math.PI * 2;
        double x = mc.player.getX() + Math.cos(ang) * 7;
        double z = mc.player.getZ() + Math.sin(ang) * 7;
        mc.world.playSound(x, mc.player.getY(), z, ev, SoundCategory.AMBIENT,
                vol, 0.8f + RND.nextFloat() * 0.4f, false);
    }

    // ---------- события ----------

    public static void onSpawn() {
        say("spawn", -1, "Где я?.. Я вообще не помню, как создавал этот мир.");
    }

    public static void onInventoryOpen() {
        if (NameState.seized) {
            say("inventory", -1, "«" + NameState.forced() + "»? Что за бред... это не мой ник.");
        }
    }

    public static void onBedUse(long worldTime) {
        long t = worldTime % 24000L;
        if (t >= 12500 && t < 23500) {
            say("bed", 1200, "Я не могу уснуть. Я точно слышу, как кто-то дышит за стеной.");
        }
    }

    public static void onTorchUse() {
        say("torch", 600,
                "Надо осветить проход, чтобы не заблудиться.",
                "Надо осветить проход, чтобы...",
                "...чтобы он сразу увидел, где ты стоишь.");
    }
}
