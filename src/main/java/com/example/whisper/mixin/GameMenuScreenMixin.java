package com.example.whisper.mixin;

import com.example.whisper.client.exit.ExitTrap;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.GameMenuScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Перехват «Сохранить и выйти». В 1.20.1 кнопка вызывает приватный {@code GameMenuScreen.disconnect()}
 * (и после окна черновика жалобы, если оно есть), поэтому перехват в самом методе ловит оба пути.
 */
@Mixin(GameMenuScreen.class)
public abstract class GameMenuScreenMixin {

    @Inject(method = "disconnect", at = @At("HEAD"), cancellable = true)
    private void whisper$trapExit(CallbackInfo ci) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (ExitTrap.shouldTrap(mc)) {
            ci.cancel();
            ExitTrap.begin(mc);
        }
    }
}
