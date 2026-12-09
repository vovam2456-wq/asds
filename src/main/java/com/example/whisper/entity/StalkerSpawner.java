package com.example.whisper.entity;

import com.example.whisper.NameState;
import com.example.whisper.world.BlockUtil;
import com.example.whisper.world.HutBuilder;
import com.example.whisper.world.WorldDressing;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.world.LightType;

import java.util.Random;

/** Появление Наблюдателя / Двойника и «обстановка» мира (таблички, следы, хижина). */
public final class StalkerSpawner {

    private static final Random RND = new Random();
    private static long cooldownUntil;

    private StalkerSpawner() {}

    public static void tick(MinecraftServer server) {
        if (!NameState.seized || NameState.localUuid == null) return;
        if (server.getTicks() % 40 != 0) return;

        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            if (!p.getUuid().equals(NameState.localUuid)) continue;
            ServerWorld world = p.getServerWorld();

            boolean deep = p.getY() < 0;
            boolean underground = p.getY() < 50 || !world.isSkyVisible(p.getBlockPos());

            // первая ночь -> этап 2
            if (!NameState.nightSeen && world.isNight()) {
                NameState.nightSeen = true;
                NameState.save();
            }
            if (NameState.nightSeen && !NameState.hutBuilt && !underground) {
                HutBuilder.tryBuild(world, p);
            }
            if (NameState.nightSeen && underground && server.getTicks() % 600 == 0 && RND.nextInt(3) == 0) {
                WorldDressing.place(world, p, RND);
            }

            // появление существ
            if (server.getTicks() < cooldownUntil) continue;
            if (!underground && !world.isNight()) continue;
            if (RND.nextInt(deep ? 10 : 25) != 0) continue;

            Box area = p.getBoundingBox().expand(200);
            if (!world.getEntitiesByType(ModEntities.STALKER, area, e -> true).isEmpty()) continue;
            if (!world.getEntitiesByType(ModEntities.DOUBLE, area, e -> true).isEmpty()) continue;

            BlockPos pos = BlockUtil.findNear(world, p, 20, 32, underground, RND);
            if (pos == null || world.getLightLevel(LightType.BLOCK, pos) >= 8) continue;

            // на поверхности часто виден силуэт со СКИНОМ игрока
            boolean horizonDouble = !underground && RND.nextInt(100) < 35;
            EntityType<? extends Entity> type = horizonDouble ? ModEntities.DOUBLE : ModEntities.STALKER;
            Entity e = type.create(world);
            if (e == null) continue;
            e.refreshPositionAndAngles(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0f, 0f);
            world.spawnEntity(e);
            cooldownUntil = server.getTicks() + (deep ? 1800 : 3600);
        }
    }
}
