package com.example.whisper.world;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.SignBlockEntity;
import net.minecraft.block.entity.SignText;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.property.Properties;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;

import java.util.Random;

public final class BlockUtil {
    private BlockUtil() {}

    /** Свободное место для существа (пол, 3 блока воздуха). */
    public static boolean fits(World w, BlockPos feet) {
        return w.getBlockState(feet.down()).isSolidBlock(w, feet.down())
                && w.getBlockState(feet).isAir()
                && w.getBlockState(feet.up()).isAir()
                && w.getBlockState(feet.up(2)).isAir();
    }

    /** Ищет подходящую точку на расстоянии minR..maxR от игрока. */
    public static BlockPos findNear(ServerWorld w, PlayerEntity p, double minR, double maxR,
                                    boolean underground, Random rnd) {
        for (int attempt = 0; attempt < 16; attempt++) {
            double ang = rnd.nextDouble() * Math.PI * 2;
            double r = minR + rnd.nextDouble() * (maxR - minR);
            int x = (int) Math.floor(p.getX() + Math.cos(ang) * r);
            int z = (int) Math.floor(p.getZ() + Math.sin(ang) * r);
            if (underground) {
                int py = (int) p.getY();
                for (int y = py + 4; y >= py - 6; y--) {
                    BlockPos feet = new BlockPos(x, y, z);
                    if (fits(w, feet)) return feet;
                }
            } else {
                int y = w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z);
                BlockPos feet = new BlockPos(x, y, z);
                if (fits(w, feet)) return feet;
            }
        }
        return null;
    }

    public static void placeSign(ServerWorld w, BlockPos pos, int rotation, String... lines) {
        BlockState st = Blocks.OAK_SIGN.getDefaultState().with(Properties.ROTATION, rotation & 15);
        w.setBlockState(pos, st);
        if (w.getBlockEntity(pos) instanceof SignBlockEntity sbe) {
            SignText t = new SignText();
            for (int i = 0; i < Math.min(4, lines.length); i++) {
                t = t.withMessage(i, Text.literal(lines[i]));
            }
            sbe.setText(t, true);
            sbe.markDirty();
            w.updateListeners(pos, st, st, 3);
        }
    }
}
