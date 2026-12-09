package com.example.whisper;

import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * Мост «сервер -> клиент» для добытых блоков (одиночная игра: одна JVM).
 * Событие приходит с серверного потока, клиент забирает очередь в своём тике.
 * В очередь попадают только блоки, сломанные локальным игроком.
 */
public final class BlockBreakFeed {

    public record Broken(Identifier id, BlockPos pos) {}

    private static final int MAX = 256;
    private static final Queue<Broken> QUEUE = new ConcurrentLinkedQueue<>();

    private BlockBreakFeed() {}

    public static void register() {
        PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, blockEntity) -> {
            if (NameState.localUuid == null || !NameState.localUuid.equals(player.getUuid())) return;
            if (QUEUE.size() >= MAX) return;
            QUEUE.add(new Broken(Registries.BLOCK.getId(state.getBlock()), pos.toImmutable()));
        });
    }

    /** Следующий добытый блок или null. Вызывать из клиентского тика. */
    public static Broken poll() { return QUEUE.poll(); }

    public static void clear() { QUEUE.clear(); }
}
