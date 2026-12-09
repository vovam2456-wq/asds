package com.example.whisper.client.screen;

import com.example.whisper.NameState;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;

import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.regex.Pattern;

public class IntroScreen extends Screen {

    private enum Phase { ASK, LIE, SEIZE_STRIKE, SEIZE_ERASE, SEIZE_TYPE, FINISH }

    private static final String PROMPT_1 = "Как тебя зовут?..";
    private static final String PROMPT_2 = "Попробуешь ещё раз?";
    private static final String SEIZED_TEXT = "Тут не выбирают";
    private static final String LIE_TEXT = "ЛОЖЬ";

    private static final List<String> CREEPY = List.of(
            "herobrine", "null", "entity303", "admin", "entity_303", "steve", "notch",
            "alex", "player", "игрок", "тест", "test", "me", "я", "никто", "nobody", "anonymous",
            "аноним", "bot", "бот", "ai", "claude", "chatgpt", "minecraft", "майнкрафт", "mojang");
    private static final List<String> KEYBOARD_MASH = List.of(
            "qwer", "asdf", "zxcv", "wasd", "йцук", "фыва", "ячсм", "ытуку", "лолол", "хахах",
            "ахах", "ррр", "abcd", "абвг", "1234", "uuuu");
    private static final Pattern VALID = Pattern.compile("^[\\p{L}0-9_ ]{3,16}$");

    private final Runnable onDone;
    private final Random rnd = new Random();

    private Phase phase = Phase.ASK;
    private String prompt = NameState.rememberedName != null
            ? "Ты вернулся, " + NameState.rememberedName + "?.."
            : PROMPT_1;
    private int promptChars;
    private int ticks;
    private int attempts;
    private int lieAttempt;
    private int typedForced;
    private String savedText = "";
    private String lastTried = "";
    private TextFieldWidget field;

    public IntroScreen(Runnable onDone) {
        super(Text.literal(""));
        this.onDone = onDone;
    }

    @Override
    protected void init() {
        if (field != null) savedText = field.getText();
        field = new TextFieldWidget(textRenderer, width / 2 - 90, height / 2 + 8, 180, 18, Text.empty());
        field.setMaxLength(32);
        field.setDrawsBackground(false);
        field.setText(savedText);
        field.setVisible(phase != Phase.LIE);
        field.setEditable(phase == Phase.ASK);
        addDrawableChild(field);
        setInitialFocus(field);
        silenceWorld();
    }

    @Override public boolean shouldCloseOnEsc() { return false; }
    @Override public boolean shouldPause() { return true; }

    private void silenceWorld() {
        client.getSoundManager().stopSounds(null, SoundCategory.AMBIENT);
        client.getSoundManager().stopSounds(null, SoundCategory.MUSIC);
        client.getSoundManager().stopSounds(null, SoundCategory.WEATHER);
        client.getMusicTracker().stop();
    }

    @Override
    public void tick() {
        ticks++;
        if (ticks % 10 == 0) silenceWorld();

        switch (phase) {
            case ASK -> {
                if (ticks % 2 == 0 && promptChars < prompt.length()) promptChars++;
            }
            case LIE -> {
                if (ticks >= 40) {
                    phase = Phase.ASK;
                    prompt = PROMPT_2;
                    promptChars = 0;
                    ticks = 0;
                    field.setText("");
                    field.setVisible(true);
                    field.setEditable(true);
                    setFocused(field);
                }
            }
            case SEIZE_STRIKE -> {
                if (ticks >= 45) { phase = Phase.SEIZE_ERASE; ticks = 0; }
            }
            case SEIZE_ERASE -> {
                String t = field.getText();
                if (!t.isEmpty()) field.setText(t.substring(0, t.length() - 1));
                else if (ticks > 10) { phase = Phase.SEIZE_TYPE; ticks = 0; }
            }
            case SEIZE_TYPE -> {
                if (ticks % 4 == 0 && typedForced < NameState.FORCED.length()) {
                    typedForced++;
                    field.setText(NameState.FORCED.substring(0, typedForced));
                } else if (typedForced >= NameState.FORCED.length() && ticks > 50) {
                    phase = Phase.FINISH;
                }
            }
            case FINISH -> finish();
        }
    }

    private void submit() {
        String raw = field.getText().trim();
        if (raw.isEmpty() || phase != Phase.ASK || promptChars < prompt.length()) return;

        attempts++;
        if (NameState.realName == null) NameState.realName = raw;
        boolean sameAsBefore = raw.equalsIgnoreCase(lastTried);
        lastTried = raw;

        // повторить то же самое имя после «ЛОЖЬ» — тоже ложь
        if ((isSuspicious(raw) || sameAsBefore) && attempts < 3) startLie(attempts);
        else startSeize();
    }

    private boolean isSuspicious(String name) {
        // любой символ, который не буква (цифры, _, пробел, точка, дефис и т.д.) -> ЛОЖЬ
        for (int i = 0; i < name.length(); i++) {
            if (!Character.isLetter(name.charAt(i))) return true;
        }
        String n = name.toLowerCase(Locale.ROOT);

        // слишком короткое имя (1-2 буквы)
        if (name.length() < 3) return true;
        // слишком длинное для ника
        if (name.length() > 16) return true;
        // латиница и кириллица вперемешку
        boolean latin = false, cyr = false;
        for (char c : name.toCharArray()) {
            if (c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z') latin = true;
            else if (c >= 'а' && c <= 'я' || c >= 'А' && c <= 'Я' || c == 'ё' || c == 'Ё') cyr = true;
        }
        if (latin && cyr) return true;
        // КРИК: всё имя заглавными
        if (name.length() >= 4 && name.equals(name.toUpperCase(Locale.ROOT))) return true;
        // чЕрЕдОвАнИе рЕгИсТрА или заглавная буква в середине
        for (int i = 1; i < name.length(); i++) {
            if (Character.isUpperCase(name.charAt(i))) return true;
        }
        // одна и та же буква 3+ раза подряд (аааа, Мишшша)
        if (n.matches(".*(.)\\1{2,}.*")) return true;
        // одна буква на всё имя (аааа) или всего 1-2 разных буквы (абаба)
        if (n.chars().distinct().count() <= 2) return true;
        // мусор с клавиатуры
        for (String junk : KEYBOARD_MASH) if (n.contains(junk)) return true;
        // повтор слога: мимими, хахаха
        if (n.matches("^(.{1,3})\\1{2,}$")) return true;

        if (CREEPY.contains(n)) return true;
        if (client != null && client.getSession() != null
                && n.equals(client.getSession().getUsername().toLowerCase(Locale.ROOT))) return true;
        if (!VALID.matcher(name).matches()) return true;
        if (!n.matches(".*[aeiouyаеёиоуыэюя].*")) return true;
        if (n.matches(".*[^aeiouyаеёиоуыэюя\\d_ ]{5,}.*")) return true;
        return false;
    }

    private void startLie(int n) {
        phase = Phase.LIE;
        lieAttempt = n;
        ticks = 0;
        field.setText("");
        field.setVisible(false);
        field.setEditable(false);
        goFullscreen();
        if (n == 1) playSound(SoundEvents.AMBIENT_CAVE.value(), 0.55f, 0.8f);
        else playSound(SoundEvents.BLOCK_GRINDSTONE_USE, 0.5f, 0.7f);
    }

    /** Разворачивает Майнкрафт на весь экран (если ещё не развёрнут). */
    private void goFullscreen() {
        try {
            if (!client.getWindow().isFullscreen()) {
                client.getWindow().toggleFullscreen();
            }
            // синхронизируем настройку, чтобы режим сохранился
            if (!client.options.getFullscreen().getValue()) {
                client.options.getFullscreen().setValue(true);
            }
        } catch (Throwable ignored) {}
    }

    private void startSeize() {
        phase = Phase.SEIZE_STRIKE;
        ticks = 0;
        field.setEditable(false);
        playSound(SoundEvents.ENTITY_WARDEN_HEARTBEAT, 1.0f, 0.6f);
    }

    private void finish() {
        NameState.seized = true;
        NameState.introDone = true;
        NameState.save();
        client.setScreen(null);
        if (onDone != null) onDone.run();
    }

    private void playSound(SoundEvent ev, float volume, float pitch) {
        client.getSoundManager().play(PositionedSoundInstance.master(ev, pitch, volume));
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == 257 || keyCode == 335) {
            submit();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        ctx.fill(0, 0, width, height, 0xFF000000);

        int cx = width / 2, cy = height / 2;
        MatrixStack m = ctx.getMatrices();

        boolean shake = (phase == Phase.LIE && ticks < 8) || (phase == Phase.SEIZE_STRIKE && ticks < 6);
        m.push();
        if (shake) m.translate(rnd.nextInt(7) - 3, rnd.nextInt(7) - 3, 0);

        if (phase == Phase.LIE) {
            renderLie(ctx, cx, cy);
        } else {
            String shown = prompt.substring(0, Math.min(promptChars, prompt.length()));
            if (phase == Phase.ASK && promptChars < prompt.length() && ticks / 10 % 2 == 0) shown += "_";
            if (phase.ordinal() >= Phase.SEIZE_STRIKE.ordinal()) shown = prompt;
            ctx.drawCenteredTextWithShadow(textRenderer, shown, cx, cy - 24, 0xFFBBBBBB);

            ctx.fill(cx - 92, cy + 20, cx + 92, cy + 21, 0xFF444444);

            if (phase == Phase.SEIZE_STRIKE || phase == Phase.SEIZE_ERASE) {
                int w = Math.max(textRenderer.getWidth(field.getText()), 40);
                int x1 = cx - 92;
                int x2 = Math.min(x1 + w + 6, cx + 92);
                int prog = phase == Phase.SEIZE_STRIKE ? Math.min(ticks * (x2 - x1) / 15, x2 - x1) : x2 - x1;
                ctx.fill(x1, cy + 12, x1 + prog, cy + 14, 0xFFCC0000);
            }
            if (phase.ordinal() >= Phase.SEIZE_STRIKE.ordinal() && phase != Phase.FINISH) {
                ctx.drawCenteredTextWithShadow(textRenderer, SEIZED_TEXT, cx, cy + 40, 0xFFAA0000);
            }
        }
        m.pop();

        super.render(ctx, mouseX, mouseY, delta);
    }

    private void renderLie(DrawContext ctx, int cx, int cy) {
        // ярко-красный, лишь к концу немного темнеет
        int red = Math.max((int) (255 * Math.max(0f, 1f - ticks / 60f)), 150);
        int color = 0xFF000000 | (red << 16);

        // буквы на весь экран: масштаб подбирается под размер окна
        float scale = Math.min(width * 0.94f / textRenderer.getWidth(LIE_TEXT),
                               height * 0.9f / textRenderer.fontHeight);

        MatrixStack m = ctx.getMatrices();
        m.push();
        m.translate(cx, cy, 0);
        m.scale(scale, scale, 1f);
        ctx.drawCenteredTextWithShadow(textRenderer, LIE_TEXT, 0, -textRenderer.fontHeight / 2, color);
        m.pop();

        if (lieAttempt >= 2 && ticks >= 6 && ticks < 10) {
            ctx.fill(cx - 28, cy - 70, cx + 28, cy + 40, 0x22FFFFFF);
            ctx.fill(cx - 18, cy - 52, cx - 6, cy - 46, 0x99FFFFFF);
            ctx.fill(cx + 6, cy - 52, cx + 18, cy - 46, 0x99FFFFFF);
        }
    }
}
