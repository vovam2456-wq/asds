package com.example.whisper.world;

import com.example.whisper.NameState;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

import java.util.Random;

/** Таблички с «твоим почерком», ложный «ВЫХОД», чужие следы. */
public final class WorldDressing {
    private WorldDressing() {}

    public static void place(ServerWorld w, ServerPlayerEntity p, Random rnd) {
        BlockPos spot = BlockUtil.findNear(w, p, 10, 25, true, rnd);
        if (spot == null) return;

        switch (rnd.nextInt(5)) {
            case 0 -> BlockUtil.placeSign(w, spot, rnd.nextInt(16),
                    "Где я?..", "Я вообще не", "помню, как", "создавал этот мир.");
            case 1 -> BlockUtil.placeSign(w, spot, rnd.nextInt(16),
                    "«Заблудший_04»?", "Что за бред...", "это не мой ник.", "");
            case 2 -> { // ложная помощь: «выход» ведёт в тупик
                int ax = (int) p.getX() + rnd.nextInt(121) - 60;
                int az = (int) p.getZ() + rnd.nextInt(121) - 60;
                BlockUtil.placeSign(w, spot, rnd.nextInt(16),
                        "ВЫХОД ТУТ", "x " + ax, "y " + ((int) p.getY() - 6), "z " + az);
            }
            case 4 -> { // твои собственные слова из диалогов, написанные «твоим почерком»
                String word = NameState.randomWord(rnd);
                if (word == null) trail(w, spot, rnd);
                else BlockUtil.placeSign(w, spot, rnd.nextInt(16), wrap(word));
            }
            default -> trail(w, spot, rnd);
        }
    }

    /** Режет фразу на 4 строки по ~13 символов для таблички. */
    private static String[] wrap(String text) {
        String[] out = {"", "", "", ""};
        int line = 0;
        for (String word : text.split(" ")) {
            if (word.length() > 13) word = word.substring(0, 13);
            if (!out[line].isEmpty() && out[line].length() + 1 + word.length() > 13) {
                if (++line > 3) break;
            }
            out[line] = out[line].isEmpty() ? word : out[line] + " " + word;
        }
        return out;
    }

    /** Цепочка брошенных вещей, которая заканчивается стойкой «Заблудший_02». */
    private static void trail(ServerWorld w, BlockPos start, Random rnd) {
        int dirX = rnd.nextBoolean() ? 1 : -1;
        int dirZ = rnd.nextBoolean() ? 1 : -1;
        boolean alongX = rnd.nextBoolean();
        BlockPos last = start;
        int placed = 0;
        for (int i = 0; i < 6; i++) {
            BlockPos pos = alongX ? start.add(dirX * i * 2, 0, 0) : start.add(0, 0, dirZ * i * 2);
            BlockPos feet = null;
            for (int dy = 2; dy >= -2 && feet == null; dy--) {
                BlockPos c = pos.up(dy);
                if (BlockUtil.fits(w, c)) feet = c;
            }
            if (feet == null) break;
            Object[] drops = {Items.WOODEN_PICKAXE, Items.BREAD, Items.STICK, Items.BONE, Items.COBBLESTONE, Items.COAL};
            ItemEntity ie = new ItemEntity(w, feet.getX() + 0.5, feet.getY() + 0.2, feet.getZ() + 0.5,
                    new ItemStack((net.minecraft.item.Item) drops[rnd.nextInt(drops.length)]));
            ie.setVelocity(0, 0, 0);
            ie.setNeverDespawn();
            w.spawnEntity(ie);
            last = feet;
            placed++;
        }
        if (placed >= 3) {
            ArmorStandEntity stand = new ArmorStandEntity(w, last.getX() + 0.5, last.getY(), last.getZ() + 0.5);
            stand.setCustomName(Text.literal("Заблудший_02"));
            stand.setCustomNameVisible(true);
            w.spawnEntity(stand);
        }
    }
}
