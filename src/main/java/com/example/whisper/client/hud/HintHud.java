package com.example.whisper.client.hud;

import com.example.whisper.NameState;
import com.example.whisper.client.context.PlayerContext;
import com.example.whisper.client.dialog.DialogManager;
import com.example.whisper.client.dialog.DialogManager.Kind;
import com.example.whisper.client.thought.ThoughtManager;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.sound.SoundEvents;
import org.lwjgl.glfw.GLFW;

import java.util.Locale;
import java.util.Random;

/** Клавиша M («Заговорить») и подсказка «[M] Заговорить» в левом нижнем углу. */
public final class HintHud {

    private static final int COOLDOWN = 600;   // 30 секунд
    private static final int FADE_IN = 40;

    private static final Random RND = new Random();
    private static final String[] WHISPERS = {
            "Мне показалось, кто-то ответил...",
            "Тишина. Слишком громкая тишина.",
            "Я говорю сам с собой. Ведь так?",
            "...",
            "Эхо вернулось не сразу. И не моим голосом.",
            "Никто не ответил. Но кто-то услышал."
    };

    public static KeyBinding KEY;

    private static long age;
    private static long cooldownUntil;

    private HintHud() {}

    public static void register() {
        KEY = KeyBindingHelper.registerKeyBinding(
                new KeyBinding("key.whisper.speak", GLFW.GLFW_KEY_M, "key.categories.whisper"));
    }

    public static void reset() {
        age = 0;
        cooldownUntil = 0;
    }

    public static void tick(MinecraftClient mc) {
        age++;
        if (KEY == null) return;
        while (KEY.wasPressed()) {
            if (mc.player != null && mc.world != null && mc.currentScreen == null) onPress(mc);
        }
    }

    private static boolean active(MinecraftClient mc) {
        return mc.player != null && NameState.introDone;
    }

    private static void onPress(MinecraftClient mc) {
        if (!active(mc)) return;
        if (age < cooldownUntil) return;
        cooldownUntil = age + COOLDOWN;

        // после «Сделки» его никто не слышит
        if (NameState.ending4) {
            ThoughtManager.say("m_locked_" + age, -1, "Тебя никто не слышит. Наверху уже говорят за тебя.");
            return;
        }

        Kind k = DialogManager.situation(mc);
        boolean canTalk = NameState.seized && !NameState.ended;

        if (k == Kind.ROOM && canTalk) {
            DialogManager.open(mc, Kind.ROOM);                      // в комнате он всегда отвечает
        } else if (k != null && canTalk && RND.nextInt(100) < 75) {
            DialogManager.open(mc, k);                              // в напряжённый момент
        } else if (k == null && canTalk && RND.nextInt(100) < 20) {
            DialogManager.open(mc, Kind.CALL);                      // редко и на поверхности
        } else {
            whisper(mc);
        }
    }

    private static void whisper(MinecraftClient mc) {
        mc.player.playSound(SoundEvents.ENTITY_PLAYER_BREATH, 0.6f, 0.7f);
        String line = WHISPERS[RND.nextInt(WHISPERS.length)];
        // контекст последнего действия (добыча, вода, замирание) важнее общих фраз
        String ctx = RND.nextInt(100) < 65 ? PlayerContext.whisperLine(RND) : null;
        String own = RND.nextInt(3) == 0 ? NameState.randomWord(RND) : null;
        if (ctx != null) line = ctx;
        else if (own != null) line = "Ты говорил: «" + own + "»";
        ThoughtManager.say("m_whisper_" + age, -1, line);
    }

    public static void render(DrawContext ctx, MinecraftClient mc) {
        if (KEY == null || !active(mc) || mc.currentScreen != null || mc.options.hudHidden) return;
        if (NameState.ending4) return;
        if (age < cooldownUntil) return; // кулдаун: подсказка прячется

        Kind k = DialogManager.situation(mc);
        boolean deep = mc.player.getY() < 0;

        float base = deep ? 0.85f : (ThoughtManager.stage(mc) == ThoughtManager.Stage.TRACES ? 0.6f : 0.4f);
        float fade = Math.min(1f, (age - cooldownUntil) / (float) FADE_IN);
        float pulse = 0.78f + 0.22f * (float) Math.sin(age * 0.12);
        float alpha = base * Math.max(fade, 0.15f) * pulse;
        if (k == Kind.ROOM || k == Kind.STALKER) alpha = Math.min(1f, alpha * 1.3f);
        int a = Math.max(12, Math.min(255, (int) (alpha * 255)));

        int rgb = (k == Kind.ROOM || k == Kind.STALKER) ? 0xCC3333 : 0xBBBBBB;
        String key = KEY.getBoundKeyLocalizedText().getString().toUpperCase(Locale.ROOT);
        String text = "[" + key + "] " + PlayerContext.hintLabel("Заговорить");

        // на глубине подсказка иногда «сбоит»
        if (deep && (age / 6) % 90 == 0) text = "[" + key + "] Не говори";

        int y = ctx.getScaledWindowHeight() - 14;
        ctx.drawTextWithShadow(mc.textRenderer, text, 6, y, (a << 24) | rgb);
    }
}
