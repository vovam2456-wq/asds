package com.example.whisper.client.reaction;

import com.example.whisper.BlockBreakFeed;
import com.example.whisper.NameState;
import com.example.whisper.client.context.PlayerContext;
import com.example.whisper.client.context.PlayerContext.Action;
import com.example.whisper.client.thought.ThoughtManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.resource.language.I18n;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

import java.util.Random;

/**
 * Реакции «голоса» на действия игрока: добыча блоков (категории, конкретные блоки, счётчики,
 * копание в одной точке), вода и плавание, замирание на месте.
 * Каждое действие также записывается в {@link PlayerContext}.
 */
public final class ActionReactions {

    private static final Random RND = new Random();

    private static final SoundEvent[] WATER_SOUNDS = {
            SoundEvents.ENTITY_PLAYER_SWIM,
            SoundEvents.BLOCK_WATER_AMBIENT,
            SoundEvents.ENTITY_PLAYER_BREATH
    };

    private static long age;
    private static long nextMineSay;
    private static long lastBreakAge = -100000;

    // копание в одной точке
    private static BlockPos spot;
    private static int spotCount;
    private static int spotTier;
    private static long lastSpotAge;

    // замирание
    private static double lastX, lastY, lastZ;
    private static int still;

    // вода
    private static int wetTicks, swimTicks, outTicks;
    private static long nextAir, nextSplash;

    private ActionReactions() {}

    public static void reset() {
        age = 0; nextMineSay = 0; lastBreakAge = -100000;
        spot = null; spotCount = 0; spotTier = 0; lastSpotAge = 0;
        still = 0;
        wetTicks = 0; swimTicks = 0; outTicks = 0; nextAir = 0; nextSplash = 0;
        PlayerContext.reset();
        BlockBreakFeed.clear();
    }

    private static boolean active() {
        return NameState.seized && NameState.introDone && !NameState.ended;
    }

    public static void tick(MinecraftClient mc) {
        age++;
        PlayerContext.tick();

        boolean live = mc.player != null && mc.world != null && active();

        // очередь добытых блоков нужно опустошать всегда
        BlockBreakFeed.Broken b;
        while ((b = BlockBreakFeed.poll()) != null) {
            if (live) onBroken(mc, b);
        }
        if (!live) { still = 0; return; }
        if (mc.currentScreen != null) { still = 0; return; }

        tickStill(mc);
        tickWater(mc);
    }

    // ---------- добыча ----------

    private static void onBroken(MinecraftClient mc, BlockBreakFeed.Broken b) {
        String path = b.id().getPath();
        BlockCategory cat = BlockCategory.classify(path);
        PlayerContext.onBlockBroken(cat, path);
        lastBreakAge = age;
        trackSpot(b.pos());

        if (age < nextMineSay) return;

        boolean deep = mc.player.getY() < 0;
        int total = PlayerContext.minedTotal();
        int streak = PlayerContext.streak();
        String line, id;
        int cooldown = -1;

        String milestone = ReactionLines.milestone(total);
        if (milestone != null) {
            line = milestone;
            id = "mined_" + total;
        } else if (PlayerContext.breaksIn(600) >= 14) {
            line = ReactionLines.pick(ReactionLines.FREQ, RND);
            id = "freq";
            cooldown = 3600;
        } else if (streak == 8 || streak == 20 || streak == 40) {
            line = String.format(ReactionLines.pick(ReactionLines.REPEAT, RND), blockName(b.id()));
            id = "repeat_" + path + "_" + streak;
        } else {
            if (RND.nextInt(100) >= (deep ? 30 : 20)) return;
            String specific = RND.nextBoolean() ? ReactionLines.specific(path, RND) : null;
            line = specific != null ? specific : ReactionLines.category(cat, deep, RND);
            if (line == null) return;
            id = "mine_" + cat;
            cooldown = 1200;
        }
        nextMineSay = age + 400;
        ThoughtManager.say(id, cooldown, line);
    }

    private static String blockName(Identifier id) {
        return I18n.translate("block." + id.getNamespace() + "." + id.getPath().replace('/', '.'));
    }

    /** Много сломанных блоков в радиусе ~4 клеток: «ты копаешь одно и то же место». */
    private static void trackSpot(BlockPos pos) {
        if (spot == null || age - lastSpotAge > 1200 || spot.getSquaredDistance(pos) > 16) {
            spot = pos;
            spotCount = 1;
            spotTier = 0;
        } else {
            spotCount++;
        }
        lastSpotAge = age;

        String[] pool = null;
        if (spotTier == 0 && spotCount >= 20) { spotTier = 1; pool = ReactionLines.DIG1; }
        else if (spotTier == 1 && spotCount >= 45) { spotTier = 2; pool = ReactionLines.DIG2; }
        if (pool != null) {
            ThoughtManager.say("dig_" + age, -1, ReactionLines.pick(pool, RND));
            PlayerContext.record(Action.DIG_SPOT);
            nextMineSay = age + 600;
        }
    }

    // ---------- замирание ----------

    private static void tickStill(MinecraftClient mc) {
        ClientPlayerEntity p = mc.player;
        double dx = p.getX() - lastX, dy = p.getY() - lastY, dz = p.getZ() - lastZ;
        lastX = p.getX(); lastY = p.getY(); lastZ = p.getZ();

        boolean moved = dx * dx + dz * dz > 0.0004 || Math.abs(dy) > 0.02;
        boolean busy = age - lastBreakAge < 100 || mc.options.attackKey.isPressed()
                || p.isTouchingWater() || p.isSleeping();
        if (moved || busy) { still = 0; return; }

        still++;
        // 400 тиков уже занято репликой «Почему ты остановился?» из ThoughtManager
        int tier = still == 240 ? 1 : still == 900 ? 2 : still == 2400 ? 3 : 0;
        if (tier == 0) return;

        String[] pool = tier == 1 ? ReactionLines.FREEZE1 : tier == 2 ? ReactionLines.FREEZE2 : ReactionLines.FREEZE3;
        ThoughtManager.say("freeze_" + age, -1, ReactionLines.pick(pool, RND));
        PlayerContext.record(Action.FREEZE);
        if (tier >= 2) ThoughtManager.playNearby(mc, SoundEvents.ENTITY_PLAYER_BREATH, tier == 3 ? 0.9f : 0.5f);
    }

    // ---------- вода ----------

    private static void tickWater(MinecraftClient mc) {
        ClientPlayerEntity p = mc.player;
        boolean wet = p.isTouchingWater();
        boolean submerged = p.isSubmergedInWater();

        if (!wet) {
            if (++outTicks > 40) {
                if (wetTicks >= 300) {
                    ThoughtManager.say("leave_water", 3000, "Я выбрался. Но вода ещё помнит, что я в ней был.");
                }
                wetTicks = 0;
                swimTicks = 0;
            }
            return;
        }
        outTicks = 0;
        wetTicks++;
        if (p.isSwimming() || submerged) swimTicks++;

        boolean underground = p.getY() < 50 && !mc.world.isSkyVisible(p.getBlockPos());
        if (underground && wetTicks == 30) {
            ThoughtManager.say("lake", 2400, ReactionLines.pick(ReactionLines.LAKE, RND));
            PlayerContext.record(Action.SWIM);
        }

        if (swimTicks > 0 && swimTicks % 400 == 100) {
            ThoughtManager.say("swim_" + age, -1, ReactionLines.pick(ReactionLines.SWIM, RND));
            PlayerContext.record(Action.SWIM);
        }

        // нехватка воздуха
        if (submerged && p.getAir() < p.getMaxAir() * 0.45f && age >= nextAir) {
            nextAir = age + 360;
            ThoughtManager.say("air_" + age, -1, ReactionLines.pick(ReactionLines.AIR, RND));
            ThoughtManager.playNearby(mc, SoundEvents.ENTITY_WARDEN_HEARTBEAT, 0.8f);
            PlayerContext.record(Action.LOW_AIR);
        }

        // «кто-то рядом»: плеск и дыхание без источника
        if (submerged && swimTicks > 160 && age >= nextSplash) {
            nextSplash = age + 500 + RND.nextInt(600);
            ThoughtManager.playNearby(mc, WATER_SOUNDS[RND.nextInt(WATER_SOUNDS.length)], 0.8f);
            if (RND.nextBoolean()) {
                ThoughtManager.say("splash_" + age, -1, ReactionLines.pick(ReactionLines.NEARBY, RND));
            }
            PlayerContext.record(Action.SWIM);
        }
    }
}
