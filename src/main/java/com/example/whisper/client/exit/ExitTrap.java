package com.example.whisper.client.exit;

import com.example.whisper.client.screen.ExitTrapScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.MessageScreen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.util.Window;
import net.minecraft.text.Text;
import net.minecraft.world.level.storage.LevelStorage;

import java.nio.file.Path;

/** Перехват выхода из мира: чёрный экран «Друг, уже уходишь?» и удаление сохранения. */
public final class ExitTrap {

    private static boolean active;

    private ExitTrap() {}

    /** Сброс на входе в мир: если экран-ловушка оборвался (вылет, кик), флаг не должен «залипнуть». */
    public static void reset() { active = false; }

    /** Перехватываем выход только из одиночной игры, и только один раз за выход. */
    public static boolean shouldTrap(MinecraftClient mc) {
        return !active && mc.world != null && mc.isInSingleplayer() && mc.getServer() != null;
    }

    /** Вызывается из миксина вместо обычного выхода: полный экран и чёрный экран-ловушка. */
    public static void begin(MinecraftClient mc) {
        active = true;
        boolean wasFullscreen = mc.getWindow().isFullscreen();
        if (!wasFullscreen) setFullscreen(mc, true);
        mc.setScreen(new ExitTrapScreen(wasFullscreen));
    }

    /** Игрок нажал «Скоро вернусь!»: закрываем мир как «Сохранить и выйти», затем стираем сохранение. */
    public static void finish(MinecraftClient mc, boolean wasFullscreen) {
        // всё, что нужно для удаления, берём ДО закрытия мира
        WorldEraser.Plan plan = WorldEraser.plan(mc);
        Path stateFile = WorldEraser.currentStateFile();
        LevelStorage storage = mc.getLevelStorage();

        if (mc.world != null) mc.world.disconnect();
        mc.disconnect(new MessageScreen(Text.translatable("menu.savingLevel")));
        mc.setScreen(new TitleScreen());

        if (!wasFullscreen) setFullscreen(mc, false);
        active = false;

        WorldEraser.eraseAsync(plan, stateFile, storage);
    }

    private static void setFullscreen(MinecraftClient mc, boolean on) {
        Window w = mc.getWindow();
        if (w.isFullscreen() != on) w.toggleFullscreen();
        mc.options.getFullscreen().setValue(w.isFullscreen());
    }
}
