package com.example.whisper.mixin;

import com.example.whisper.NameState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerEntity.class)
public abstract class PlayerEntityNameMixin {

    @Inject(method = "getName", at = @At("HEAD"), cancellable = true)
    private void whisper$name(CallbackInfoReturnable<Text> cir) {
        PlayerEntity self = (PlayerEntity) (Object) this;
        if (NameState.isLocal(self)) cir.setReturnValue(Text.literal(NameState.forced()));
    }

    @Inject(method = "getDisplayName", at = @At("HEAD"), cancellable = true)
    private void whisper$display(CallbackInfoReturnable<Text> cir) {
        PlayerEntity self = (PlayerEntity) (Object) this;
        if (NameState.isLocal(self)) cir.setReturnValue(Text.literal(NameState.forced()));
    }
}
