package com.example.whisper.item;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;

/**
 * «Правила безопасности». Правый клик открывает экран с книжкой (только на клиенте).
 * Экран подключается через openHook, чтобы общий код не ссылался на клиентские классы.
 */
public class RulesBookItem extends Item {

    /** Устанавливается в WhisperClient. */
    public static Runnable openHook;

    public RulesBookItem(Settings settings) {
        super(settings);
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);
        if (world.isClient && openHook != null) openHook.run();
        return TypedActionResult.success(stack, world.isClient);
    }
}
