package com.example.whisper.mixin;

import com.example.whisper.NameState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.client.sound.SoundManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Чем глубже, тем тише: ниже Y=-30 пропадают шаги и звуки блоков. */
@Mixin(SoundManager.class)
public abstract class SoundManagerMixin {

    @Inject(method = "play(Lnet/minecraft/client/sound/SoundInstance;)V", at = @At("HEAD"), cancellable = true)
    private void whisper$hush(SoundInstance sound, CallbackInfo ci) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || !NameState.seized || mc.player.getY() > -30) return;
        String path = sound.getId().getPath();
        if (path.contains(".step") || path.contains(".break") || path.contains(".place")
                || path.contains(".hit") || path.contains(".fall")) {
            ci.cancel();
        }
    }
}
