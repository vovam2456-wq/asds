package com.example.whisper.client;

import com.example.whisper.EndingState;
import com.example.whisper.NameState;
import com.example.whisper.client.screen.EndingScreen;
import com.example.whisper.client.thought.ThoughtManager;
import net.minecraft.client.MinecraftClient;

/** Принимает сигналы концовок от сервера (одиночная игра). */
public final class EndingClient {
    private EndingClient() {}

    public static void tick(MinecraftClient mc) {
        int e = EndingState.pending;
        if (e == 0 || mc.player == null) return;
        EndingState.pending = 0;
        switch (e) {
            case 1, 3, 4 -> mc.setScreen(new EndingScreen(e));
            case 2 -> ThoughtManager.crumble(NameState.forced());
            default -> {}
        }
    }
}
