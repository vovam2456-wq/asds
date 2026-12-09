package com.example.whisper.world;

import com.example.whisper.NameState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtString;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;

import java.util.Random;

/** Этап 2: заброшенная хижина с пустым сундуком, табличкой 03 и дневником Заблудший_03. */
public final class HutBuilder {
    private static final Random RND = new Random();

    private static final String[] DIARY = {
            "День 2. Мир появился сам. Я не помню, как его создавал.",
            "Ник над головой изменился. Теперь я Заблудший_03. Это не моё имя.",
            "Оно подменяет текст. Мысли над хотбаром не мои. Если фраза обрывается, не верь продолжению.",
            "Внизу есть комната. Там четыре стойки. Три заняты. Он видит свет. Он видит всё, что ты несёшь.",
            "Не бей двойника. Просто поднимайся."
    };

    private HutBuilder() {}

    public static void tryBuild(ServerWorld world, ServerPlayerEntity p) {
        for (int attempt = 0; attempt < 12; attempt++) {
            double ang = RND.nextDouble() * Math.PI * 2;
            double r = 30 + RND.nextDouble() * 15;
            int cx = (int) Math.floor(p.getX() + Math.cos(ang) * r);
            int cz = (int) Math.floor(p.getZ() + Math.sin(ang) * r);
            int g = world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, cx, cz);
            BlockPos below = new BlockPos(cx, g - 1, cz);
            if (!world.getBlockState(below).isSolidBlock(world, below)
                    || !world.getFluidState(below).isEmpty()) continue;

            build(world, cx, g, cz);
            NameState.hutBuilt = true;
            NameState.save();
            p.sendMessage(Text.literal("Вдалеке что-то темнеет."), true);
            return;
        }
    }

    private static void build(ServerWorld w, int cx, int g, int cz) {
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                boolean wall = Math.abs(dx) == 2 || Math.abs(dz) == 2;
                w.setBlockState(new BlockPos(cx + dx, g - 1, cz + dz), Blocks.COBBLESTONE.getDefaultState());
                for (int dy = 0; dy <= 2; dy++) {
                    BlockPos pos = new BlockPos(cx + dx, g + dy, cz + dz);
                    w.setBlockState(pos, wall ? Blocks.SPRUCE_PLANKS.getDefaultState() : Blocks.AIR.getDefaultState());
                }
                w.setBlockState(new BlockPos(cx + dx, g + 3, cz + dz), Blocks.SPRUCE_PLANKS.getDefaultState());
            }
        }
        // вход и «выбитое окно»
        w.setBlockState(new BlockPos(cx, g, cz + 2), Blocks.AIR.getDefaultState());
        w.setBlockState(new BlockPos(cx, g + 1, cz + 2), Blocks.AIR.getDefaultState());
        w.setBlockState(new BlockPos(cx - 2, g + 1, cz), Blocks.AIR.getDefaultState());
        // паутина по углам
        w.setBlockState(new BlockPos(cx + 1, g + 2, cz + 1), Blocks.COBWEB.getDefaultState());
        w.setBlockState(new BlockPos(cx - 1, g + 2, cz - 1), Blocks.COBWEB.getDefaultState());

        // сундук с дневником
        BlockPos chest = new BlockPos(cx - 1, g, cz - 1);
        w.setBlockState(chest, Blocks.CHEST.getDefaultState());
        if (w.getBlockEntity(chest) instanceof ChestBlockEntity ce) ce.setStack(13, diary());

        // табличка «03»
        BlockUtil.placeSign(w, new BlockPos(cx + 1, g, cz - 1), 0, "03", "", "", "");
    }

    private static ItemStack diary() {
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        NbtCompound tag = book.getOrCreateNbt();
        tag.putString("title", "Дневник");
        tag.putString("author", "Заблудший_03");
        NbtList pages = new NbtList();
        for (String s : DIARY) pages.add(NbtString.of(Text.Serializer.toJson(Text.literal(s))));
        tag.put("pages", pages);
        return book;
    }
}
