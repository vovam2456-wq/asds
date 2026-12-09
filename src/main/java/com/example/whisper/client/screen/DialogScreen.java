package com.example.whisper.client.screen;

import com.example.whisper.client.dialog.DialogManager;
import com.example.whisper.client.dialog.DialogManager.Kind;
import com.example.whisper.client.dialog.DialogManager.Option;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Экран диалога в стиле экрана с именем: чёрный фон, печатающийся текст,
 * готовые варианты ответа и поле для своих слов (Enter — отправить, Esc — промолчать).
 */
public class DialogScreen extends Screen {

    private static final int OPTION_H = 18;

    private final Kind kind;
    private final List<Option> options;
    private final String prompt;
    private final Random rnd = new Random();

    private List<String> lines = new ArrayList<>();
    private int totalChars;
    private int promptChars;
    private int ticks;
    private int selected = -1;
    private String savedText = "";
    private TextFieldWidget field;

    private int promptTop, optionsTop, fieldY;

    public DialogScreen(Kind kind) {
        super(Text.literal(""));
        this.kind = kind;
        this.options = DialogManager.options(kind);
        this.prompt = DialogManager.prompt(kind);
    }

    @Override
    protected void init() {
        if (field != null) savedText = field.getText();

        // перенос строк вручную, чтобы текст печатался без «прыжков» слов
        lines = wrap(prompt, Math.min(width - 40, 260));
        totalChars = 0;
        for (String l : lines) totalChars += l.length();

        int blockH = lines.size() * 12 + 14 + options.size() * OPTION_H + 12 + 22;
        promptTop = Math.max(20, height / 2 - blockH / 2);
        optionsTop = promptTop + lines.size() * 12 + 14;
        fieldY = optionsTop + options.size() * OPTION_H + 12;

        field = new TextFieldWidget(textRenderer, width / 2 - 90, fieldY, 180, 18, Text.empty());
        field.setMaxLength(60);
        field.setDrawsBackground(false);
        field.setText(savedText);
        boolean ready = promptChars >= totalChars;
        field.setVisible(ready);
        field.setEditable(ready);
        addDrawableChild(field);
        setInitialFocus(field);

        if (ticks == 0) {
            client.getSoundManager().stopSounds(null, SoundCategory.AMBIENT);
            client.getSoundManager().stopSounds(null, SoundCategory.MUSIC);
            boolean finale = kind == Kind.FINALE;
            client.getSoundManager().play(
                    PositionedSoundInstance.master(SoundEvents.ENTITY_WARDEN_HEARTBEAT, 0.6f, finale ? 1.0f : 0.8f));
        }
    }

    private List<String> wrap(String text, int maxWidth) {
        List<String> out = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        for (String word : text.split(" ")) {
            String test = cur.length() == 0 ? word : cur + " " + word;
            if (cur.length() > 0 && textRenderer.getWidth(test) > maxWidth) {
                out.add(cur.toString());
                cur = new StringBuilder(word);
            } else {
                cur = new StringBuilder(test);
            }
        }
        if (cur.length() > 0) out.add(cur.toString());
        return out;
    }

    @Override public boolean shouldCloseOnEsc() { return true; }
    @Override public boolean shouldPause() { return false; }

    @Override
    public void close() {
        DialogManager.onSilence(kind);
        super.close();
    }

    private boolean ready() { return promptChars >= totalChars; }

    @Override
    public void tick() {
        ticks++;
        if (kind == Kind.FINALE) finaleSounds();
        int typeStep = kind == Kind.FINALE ? 1 : 2; // в финале текст бьёт быстрее
        if (ticks % typeStep == 0 && promptChars < totalChars) {
            promptChars++;
            if (promptChars >= totalChars) {
                field.setVisible(true);
                field.setEditable(true);
                setFocused(field);
            }
        }
    }

    /** Сердцебиение учащается, изредка — дыхание из темноты. */
    private void finaleSounds() {
        int beat = Math.max(14, 32 - ticks / 15);
        if (ticks % beat == 0) {
            client.getSoundManager().play(PositionedSoundInstance.master(
                    SoundEvents.ENTITY_WARDEN_HEARTBEAT, 0.7f + Math.min(0.3f, ticks / 600f), 1.0f));
        }
        if (ticks % 120 == 60) {
            client.getSoundManager().play(PositionedSoundInstance.master(
                    SoundEvents.ENTITY_WARDEN_NEARBY_CLOSE, 0.7f, 0.5f));
        }
    }

    /** Красная пульсирующая рамка по краям экрана (только финал). */
    private void drawFinaleVignette(DrawContext ctx) {
        float pulse = (float) (Math.sin(ticks * 0.2) + 1) / 2f;
        int a = 18 + (int) (pulse * 42);
        int c = (a << 24) | 0x550000;
        int t = 22;
        ctx.fill(0, 0, width, t, c);
        ctx.fill(0, height - t, width, height, c);
        ctx.fill(0, t, t, height - t, c);
        ctx.fill(width - t, t, width, height - t, c);
    }

    private void choose(int i) {
        if (i < 0 || i >= options.size()) return;
        DialogManager.answer(kind, options.get(i));
        client.setScreen(null);
    }

    private void submitFree() {
        String t = field.getText().trim();
        if (t.isEmpty()) return;
        DialogManager.say(kind, t);
        client.setScreen(null);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (ready()) {
            if (keyCode == 257 || keyCode == 335) { // Enter
                if (!field.getText().trim().isEmpty()) submitFree();
                else if (selected >= 0) choose(selected);
                return true;
            }
            if (keyCode == 265) { selected = selected <= 0 ? options.size() - 1 : selected - 1; return true; } // вверх
            if (keyCode == 264) { selected = (selected + 1) % options.size(); return true; }                  // вниз
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private int optionAt(double mx, double my) {
        int cx = width / 2;
        for (int i = 0; i < options.size(); i++) {
            int y = optionsTop + i * OPTION_H;
            if (mx >= cx - 110 && mx <= cx + 110 && my >= y - 2 && my < y + OPTION_H - 4) return i;
        }
        return -1;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (ready() && button == 0) {
            int i = optionAt(mx, my);
            if (i >= 0) { choose(i); return true; }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public void mouseMoved(double mx, double my) {
        if (ready()) {
            int i = optionAt(mx, my);
            if (i >= 0) selected = i;
        }
        super.mouseMoved(mx, my);
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        ctx.fill(0, 0, width, height, 0xFF000000);
        int cx = width / 2;
        MatrixStack m = ctx.getMatrices();
        boolean finale = kind == Kind.FINALE;
        if (finale) drawFinaleVignette(ctx);

        m.push();
        if (ticks < 6) m.translate(rnd.nextInt(7) - 3, rnd.nextInt(7) - 3, 0); // резкий вход
        else if (finale && ticks % 45 < 2) m.translate(rnd.nextInt(5) - 2, rnd.nextInt(3) - 1, 0); // редкая дрожь

        // печатающийся текст
        int left = promptChars;
        int promptColor = kind == Kind.ROOM ? 0xFFCC4444 : 0xFFBBBBBB;
        if (finale) promptColor = ticks % 53 < 3 ? 0xFF661111 : 0xFFCC3333; // мерцающий тёмно-красный
        for (int i = 0; i < lines.size() && left > 0; i++) {
            String l = lines.get(i);
            String shown = l.substring(0, Math.min(left, l.length()));
            left -= l.length();
            if (left <= 0 && !ready() && ticks / 10 % 2 == 0) shown += "_";
            ctx.drawCenteredTextWithShadow(textRenderer, shown, cx, promptTop + i * 12, promptColor);
        }

        if (ready()) {
            for (int i = 0; i < options.size(); i++) {
                boolean hot = i == selected;
                String label = (hot ? "› " : "  ") + options.get(i).label();
                ctx.drawCenteredTextWithShadow(textRenderer, label, cx, optionsTop + i * OPTION_H,
                        hot ? 0xFFAA0000 : 0xFF888888);
            }

            ctx.fill(cx - 92, fieldY + 12, cx + 92, fieldY + 13, 0xFF444444);
            if (field.getText().isEmpty()) {
                ctx.drawTextWithShadow(textRenderer, "...или своими словами", cx - 86, fieldY, 0xFF444444);
            }
            ctx.drawCenteredTextWithShadow(textRenderer, "Enter — сказать   Esc — промолчать",
                    cx, fieldY + 22, 0xFF333333);
        }
        m.pop();

        super.render(ctx, mouseX, mouseY, delta);
    }
}
