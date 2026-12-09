package com.example.whisper;

import com.example.whisper.client.EndingClient;
import com.example.whisper.client.anomaly.Anomalies;
import com.example.whisper.client.dialog.DialogManager;
import com.example.whisper.client.exit.ExitTrap;
import com.example.whisper.client.reaction.ActionReactions;
import com.example.whisper.client.hud.HintHud;
import com.example.whisper.client.screen.RulesBookScreen;
import com.example.whisper.item.RulesBookItem;
import net.minecraft.client.MinecraftClient;
import com.example.whisper.client.render.DoubleRenderer;
import com.example.whisper.client.render.StalkerRenderer;
import com.example.whisper.client.screen.IntroScreen;
import com.example.whisper.client.thought.ThoughtManager;
import com.example.whisper.entity.ModEntities;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.block.BedBlock;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.item.Items;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;

public class WhisperClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {

        EntityRendererRegistry.register(ModEntities.STALKER, StalkerRenderer::new);
        EntityRendererRegistry.register(ModEntities.DOUBLE, DoubleRenderer::new);

        // клавиша M («Заговорить») и книжка «Правила безопасности»
        HintHud.register();
        RulesBookItem.openHook = () -> MinecraftClient.getInstance().setScreen(new RulesBookScreen());

        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            ThoughtManager.reset();
            DialogManager.reset();
            HintHud.reset();
            Anomalies.reset();
            ActionReactions.reset();   // заодно сбрасывает PlayerContext и очередь добытых блоков
            ExitTrap.reset();

            String key = client.isInSingleplayer() && client.getServer() != null
                    ? client.getServer().getSaveProperties().getLevelName()
                    : String.valueOf(handler.getConnection().getAddress());
            NameState.load(FabricLoader.getInstance().getConfigDir(), key);
            NameState.localUuid = handler.getProfile().getId();

            // игрок сменил ник/скин в лаунчере
            String launcherName = client.getSession().getUsername();
            if (NameState.seized && NameState.launcher != null && !NameState.launcher.equals(launcherName)) {
                ThoughtManager.say("rename", -1, "Ты думал, это поможет?");
            }
            NameState.launcher = launcherName;
            NameState.save();

            // повторный вход после концовки 1
            if (NameState.ending1) {
                ThoughtManager.say("again", -1, NameState.FORCED_2 + "... Опять?");
            }

            if (!NameState.introDone) {
                client.execute(() -> client.setScreen(new IntroScreen(ThoughtManager::onSpawn)));
            }
        });

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            NameState.save();
            NameState.reset();
            ThoughtManager.reset();
            DialogManager.reset();
            HintHud.reset();
            Anomalies.reset();
            ActionReactions.reset();
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            ThoughtManager.tick(client);
            EndingClient.tick(client);
            ActionReactions.tick(client);   // до DialogManager: финальный диалог читает счётчики добычи
            DialogManager.tick(client);
            HintHud.tick(client);
            Anomalies.tick(client);
        });

        // подсказка «[M] Заговорить» и редкие аномалии интерфейса
        HudRenderCallback.EVENT.register((ctx, tickDelta) -> {
            MinecraftClient mc = MinecraftClient.getInstance();
            HintHud.render(ctx, mc);
            Anomalies.render(ctx, mc);
        });

        // сбой интерфейса: на секунду появляется лишний пустой слот хотбара
        HudRenderCallback.EVENT.register((ctx, tickDelta) -> {
            if (ThoughtManager.glitchTicks <= 0) return;
            int w = ctx.getScaledWindowWidth(), h = ctx.getScaledWindowHeight();
            int x = w / 2 + 91 + 6, y = h - 22;
            ctx.fill(x, y, x + 22, y + 22, 0xCC000000);
            ctx.fill(x, y, x + 22, y + 1, 0xFF777777);
            ctx.fill(x, y + 21, x + 22, y + 22, 0xFF777777);
            ctx.fill(x, y, x + 1, y + 22, 0xFF777777);
            ctx.fill(x + 21, y, x + 22, y + 22, 0xFF777777);
        });

        net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (screen instanceof InventoryScreen) ThoughtManager.onInventoryOpen();
        });

        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            if (!world.isClient || hand != Hand.MAIN_HAND) return ActionResult.PASS;
            if (world.getBlockState(hit.getBlockPos()).getBlock() instanceof BedBlock) {
                ThoughtManager.onBedUse(world.getTimeOfDay());
            } else if (player.getStackInHand(hand).isOf(Items.TORCH)) {
                ThoughtManager.onTorchUse();
            }
            return ActionResult.PASS;
        });
    }
}
