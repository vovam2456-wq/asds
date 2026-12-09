package com.example.whisper;

import com.example.whisper.entity.EndingManager;
import com.example.whisper.entity.ModEntities;
import com.example.whisper.entity.StalkerSpawner;
import com.example.whisper.item.ModItems;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;

public class WhisperMod implements ModInitializer {
    @Override
    public void onInitialize() {
        ModEntities.register();
        ModItems.register();
        BlockBreakFeed.register();
        ServerTickEvents.END_SERVER_TICK.register(StalkerSpawner::tick);
        ServerTickEvents.END_SERVER_TICK.register(EndingManager::tick);

        // концовка 3: игрок написал в чат своё настоящее имя
        ServerMessageEvents.ALLOW_CHAT_MESSAGE.register((message, sender, params) -> {
            EndingManager.onChat(message, sender);
            return true; // сообщение всё равно уходит в чат
        });
    }
}
