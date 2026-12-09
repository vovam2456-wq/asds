package com.example.whisper.client.screen;

import com.example.whisper.client.book.RulesBookText;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.List;
import java.util.Random;

/** Книжка «Правила безопасности»: тёмная страница, перелистывание стрелками, A/D или кликом. */
public class RulesBookScreen extends Screen {

    private static final int PAGE_W = 180;
    private static final int PAGE_H = 150;

    private final Random rnd = new Random();
    private List<String> pages;
    private int page;
    private int ticks;

    public RulesBookScreen() {
        super(Text.literal(""));
    }

    @Override
    protected void init() {
        if (pages == null) pages = RulesBookText.pages(client);
        if (page >= pages.size()) page = pages.size() - 1;
    }

    @Override public boolean shouldCloseOnEsc() { return true; }
    @Override public boolean shouldPause() { return false; }

    @Override
    public void tick() { ticks++; }

    private void turn(int d) {
        int n = Math.max(0, Math.min(pages.size() - 1, page + d));
        if (n == page) return;
        page = n;
        client.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.ITEM_BOOK_PAGE_TURN, 1.0f, 0.7f));
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == 263 || keyCode == 65) { turn(-1); return true; } // ← / A
        if (keyCode == 262 || keyCode == 68) { turn(1); return true; }  // → / D
        if (client.options.inventoryKey.matchesKey(keyCode, scanCode)) { close(); return true; }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int cx = width / 2, cy = height / 2;
        if (button == 0) {
            if (mx >= cx - PAGE_W / 2.0 && mx < cx && my >= cy + PAGE_H / 2.0 - 16) { turn(-1); return true; }
            if (mx >= cx && mx <= cx + PAGE_W / 2.0 && my >= cy + PAGE_H / 2.0 - 16) { turn(1); return true; }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double amount) {
        turn(amount < 0 ? 1 : -1);
        return true;
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        ctx.fill(0, 0, width, height, 0xE0000000);
        int cx = width / 2, cy = height / 2;
        int x0 = cx - PAGE_W / 2, y0 = cy - PAGE_H / 2;

        // страница
        ctx.fill(x0 - 1, y0 - 1, x0 + PAGE_W + 1, y0 + PAGE_H + 1, 0xFF444444);
        ctx.fill(x0, y0, x0 + PAGE_W, y0 + PAGE_H, 0xFF0D0D0D);

        String raw = pages.get(page);
        boolean twisted = raw.contains("!");
        MatrixStack m = ctx.getMatrices();
        m.push();
        // искажённые страницы изредка «дрожат»
        if (twisted && ticks % 50 < 3) m.translate(rnd.nextInt(3) - 1, rnd.nextInt(3) - 1, 0);

        int y = y0 + 10;
        char cur = ' '; // текущий стиль: '~' зачёркнуто, '!' красным, ' ' обычный; действует до пустой строки
        for (String line : raw.split("\n", -1)) {
            if (line.isEmpty()) { y += 6; cur = ' '; continue; }
            String body = line;
            char c0 = line.charAt(0);
            if (c0 == '~' || c0 == '!' || c0 == '=') {
                cur = c0 == '=' ? ' ' : c0;
                body = line.substring(1);
            }
            Text t;
            int color;
            if (cur == '~') {
                t = Text.literal(body).formatted(Formatting.STRIKETHROUGH);
                color = 0xFF666666;
            } else if (cur == '!') {
                t = Text.literal(body);
                color = (ticks / 4 % 40 == 0) ? 0xFFFFFFFF : 0xFFBB2222;
            } else {
                t = Text.literal(body);
                color = 0xFFBBBBBB;
            }
            List<OrderedText> wrapped = textRenderer.wrapLines(t, PAGE_W - 20);
            for (OrderedText ot : wrapped) {
                ctx.drawTextWithShadow(textRenderer, ot, x0 + 10, y, color);
                y += 10;
            }
        }
        m.pop();

        // стрелки и номер страницы
        int by = y0 + PAGE_H - 13;
        ctx.drawTextWithShadow(textRenderer, "‹", x0 + 8, by, page > 0 ? 0xFF888888 : 0xFF2A2A2A);
        ctx.drawTextWithShadow(textRenderer, "›", x0 + PAGE_W - 14, by, page < pages.size() - 1 ? 0xFF888888 : 0xFF2A2A2A);
        ctx.drawCenteredTextWithShadow(textRenderer, (page + 1) + " / " + pages.size(), cx, by, 0xFF555555);

        super.render(ctx, mouseX, mouseY, delta);
    }
}
