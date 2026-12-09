package com.example.whisper.world;

import net.minecraft.block.Blocks;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

/** Комната из бедрока и глубинного сланца: 3 занятые стойки + одна пустая. R = 6. */
public final class ChamberBuilder {
    public static final int R = 6;
    private ChamberBuilder() {}

    /** floorY — Y верхнего блока пола (игрок стоит на floorY + 1). */
    public static void build(ServerWorld w, int cx, int floorY, int cz) {
        for (int dx = -R; dx <= R; dx++) {
            for (int dz = -R; dz <= R; dz++) {
                boolean edge = Math.abs(dx) == R || Math.abs(dz) == R;
                for (int dy = -1; dy <= 4; dy++) {
                    BlockPos pos = new BlockPos(cx + dx, floorY + dy, cz + dz);
                    if (dy == -1) {
                        w.setBlockState(pos, Blocks.DEEPSLATE_BRICKS.getDefaultState());
                    } else if (dy == 4) {
                        // потолок; над центром оставляем проход (шахта игрока)
                        if (dx == 0 && dz == 0) continue;
                        w.setBlockState(pos, Blocks.DEEPSLATE_BRICKS.getDefaultState());
                    } else if (edge) {
                        w.setBlockState(pos, Blocks.BEDROCK.getDefaultState());
                    } else {
                        w.setBlockState(pos, Blocks.AIR.getDefaultState());
                    }
                }
            }
        }

        // 4 стойки вдоль северной стены + таблички перед ними
        String[] names = {"Заблудший_01", "Заблудший_02", "Заблудший_03", null};
        String[] days = {"День 4", "День 9", "День 13", "День ?"};
        String[] times = {"03:12", "22:47", "05:30", ""};
        int[] xs = {-3, -1, 1, 3};
        for (int i = 0; i < 4; i++) {
            double sx = cx + xs[i] + 0.5, sz = cz - 4 + 0.5;
            ArmorStandEntity stand = new ArmorStandEntity(w, sx, floorY + 1, sz);
            if (names[i] != null) {
                stand.setCustomName(Text.literal(names[i]));
                stand.setCustomNameVisible(true);
                stand.equipStack(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
                stand.equipStack(EquipmentSlot.CHEST, new ItemStack(Items.LEATHER_CHESTPLATE));
            }
            w.spawnEntity(stand);

            BlockPos sign = new BlockPos(cx + xs[i], floorY + 1, cz - 3);
            if (names[i] != null) BlockUtil.placeSign(w, sign, 0, names[i], days[i], times[i], "");
            else BlockUtil.placeSign(w, sign, 0, "04", "", days[i], "");
        }

        // факелы по углам (их нужно будет сломать)
        int c = R - 1;
        for (int sx : new int[]{-c, c}) {
            for (int sz : new int[]{-c, c}) {
                w.setBlockState(new BlockPos(cx + sx, floorY + 1, cz + sz), Blocks.TORCH.getDefaultState());
            }
        }
    }

    public static boolean hasTorches(ServerWorld w, int cx, int floorY, int cz) {
        for (int dx = -R + 1; dx <= R - 1; dx++)
            for (int dz = -R + 1; dz <= R - 1; dz++)
                for (int dy = 1; dy <= 3; dy++) {
                    var b = w.getBlockState(new BlockPos(cx + dx, floorY + dy, cz + dz)).getBlock();
                    if (b == Blocks.TORCH || b == Blocks.WALL_TORCH
                            || b == Blocks.SOUL_TORCH || b == Blocks.SOUL_WALL_TORCH) return true;
                }
        return false;
    }
}
