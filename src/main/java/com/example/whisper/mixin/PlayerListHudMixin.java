package com.example.whisper.mixin;

import com.example.whisper.NameState;
import net.minecraft.client.gui.hud.PlayerListHud;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerListHud.class)
public abstract class PlayerListHudMixin {

    @Inject(method = "getPlayerName", at = @At("HEAD"), cancellable = true)
    private void whisper$tab(PlayerListEntry entry, CallbackInfoReturnable<Text> cir) {
        if (NameState.seized && entry.getProfile().getId().equals(NameState.localUuid)) {
            cir.setReturnValue(Text.literal(NameState.forced()));
        }
    }
}
