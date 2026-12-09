package com.example.whisper.entity;

import com.example.whisper.EndingState;
import com.example.whisper.NameState;
import com.example.whisper.item.ModItems;
import com.example.whisper.world.BlockUtil;
import com.example.whisper.world.ChamberBuilder;
import net.minecraft.block.Blocks;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.message.SignedMessage;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;

import java.util.Random;

/** Комната на Y = -45, двойник и четыре концовки. */
public final class EndingManager {

    private static final Random RND = new Random();
    private static final int BARGAIN_STAND_TICKS = 80; // 4 секунды рядом с двойником, не ударив

    private static final String[] LOCKED_CHAT = {
            "Я наверху. Всё в порядке.",
            "Не ищите меня.",
            "Здесь так тихо. Мне нравится.",
            "Не копайте вниз.",
            "Не спускайтесь. Там пусто.",
            "Кто-нибудь, подойдите к спавну.",
            "Я вернулся. Правда.",
            "Кто-то ещё слышит стук?"
    };

    private static boolean hintGiven;
    private static int nearTicks;
    private static long nextLockedChat;

    private EndingManager() {}

    public static void tick(MinecraftServer server) {
        if (NameState.localUuid == null) return;

        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            if (!p.getUuid().equals(NameState.localUuid)) continue;
            ServerWorld world = p.getServerWorld();

            giveBook(p);

            // концовка 4 уже случилась: игрок заперт, наверху «живёт» двойник
            if (NameState.ending4) {
                tickLocked(server, p);
                continue;
            }

            if (!NameState.seized || NameState.ended) continue;

            // 1) игрок достиг Y = -45: мир перестраивается вокруг него
            if (!NameState.roomBuilt && p.getY() <= -45 && p.isOnGround()) {
                int floorY = p.getBlockY() - 1;
                NameState.roomX = p.getBlockX();
                NameState.roomY = floorY;
                NameState.roomZ = p.getBlockZ();
                ChamberBuilder.build(world, NameState.roomX, floorY, NameState.roomZ);

                DoubleEntity d = ModEntities.DOUBLE.create(world);
                if (d != null) {
                    d.setMimic(NameState.roomX + 0.5, NameState.roomZ + 0.5);
                    d.refreshPositionAndAngles(NameState.roomX + 0.5, floorY + 1, NameState.roomZ - 3.5, 0f, 0f);
                    world.spawnEntity(d);
                }
                NameState.roomBuilt = true;
                NameState.save();
                p.sendMessage(Text.literal("Бей первым! Он не настоящий!"), true);
                continue;
            }

            // 2) концовка 4: игрок согласился на сделку и стоит рядом с двойником, не ударяя
            if (NameState.roomBuilt && NameState.bargain) {
                tickBargain(p, world);
            }

            // 3) концовка 2: подняться наверх без вещей и без света
            if (NameState.roomBuilt && p.getY() > NameState.roomY + 10) {
                boolean empty = inventoryEmptyExceptBook(p);
                boolean dark = !ChamberBuilder.hasTorches(world, NameState.roomX, NameState.roomY, NameState.roomZ);
                if (empty && dark) {
                    endingTwo();
                } else if (!hintGiven) {
                    hintGiven = true;
                    p.sendMessage(Text.literal("Он видит всё, что ты несёшь."), true);
                }
            }
        }
    }

    // ---------- книжка «Правила безопасности» ----------

    private static void giveBook(ServerPlayerEntity p) {
        if (!NameState.introDone || NameState.bookGiven) return;
        NameState.bookGiven = true;
        NameState.save();
        ItemStack book = new ItemStack(ModItems.RULES_BOOK);
        if (!p.getInventory().insertStack(book)) p.dropItem(book, false);
    }

    /** Книжка не считается «вещью»: иначе концовка 2 стала бы недостижимой. */
    private static boolean inventoryEmptyExceptBook(ServerPlayerEntity p) {
        for (int i = 0; i < p.getInventory().size(); i++) {
            ItemStack s = p.getInventory().getStack(i);
            if (!s.isEmpty() && !s.isOf(ModItems.RULES_BOOK)) return false;
        }
        return true;
    }

    // ---------- концовка 4 «Сделка» ----------

    private static void tickBargain(ServerPlayerEntity p, ServerWorld world) {
        DoubleEntity near = null;
        for (DoubleEntity d : world.getEntitiesByType(ModEntities.DOUBLE, p.getBoundingBox().expand(4.0), e -> true)) {
            near = d;
            break;
        }
        if (near != null && p.distanceTo(near) < 3.2) {
            nearTicks++;
            if (nearTicks == 20) p.sendMessage(Text.literal("Просто стой."), true);
            if (nearTicks >= BARGAIN_STAND_TICKS) endingFour(p, world);
        } else {
            nearTicks = Math.max(0, nearTicks - 2);
        }
    }

    /** Концовка 4 «Сделка»: игрок остаётся внизу, наверху его место занимает двойник. */
    public static void endingFour(ServerPlayerEntity p, ServerWorld world) {
        if (NameState.ended) return;
        NameState.ended = true;
        NameState.ending4 = true;
        NameState.save();
        nearTicks = 0;
        nextLockedChat = 0;

        int cx = NameState.roomX, fy = NameState.roomY, cz = NameState.roomZ;

        // двойник «уходит наверх»
        Box roomBox = new Box(cx - 8, fy - 2, cz - 8, cx + 9, fy + 6, cz + 9);
        for (DoubleEntity d : world.getEntitiesByType(ModEntities.DOUBLE, roomBox, e -> true)) d.discard();

        sealRoom(world, cx, fy, cz);
        claimStand(world, cx, fy, cz);

        p.requestTeleport(cx + 0.5, fy + 1, cz + 0.5);
        p.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, 200, 0, false, false, false));
        p.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 200, 9, false, false, false));
        EndingState.pending = 4;
    }

    /** Пол, потолок и проход в шахту становятся бедроком: выхода нет. */
    private static void sealRoom(ServerWorld w, int cx, int fy, int cz) {
        int r = ChamberBuilder.R;
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                w.setBlockState(new BlockPos(cx + dx, fy - 1, cz + dz), Blocks.BEDROCK.getDefaultState());
                w.setBlockState(new BlockPos(cx + dx, fy + 4, cz + dz), Blocks.BEDROCK.getDefaultState());
            }
        }
        w.setBlockState(new BlockPos(cx, fy + 5, cz), Blocks.BEDROCK.getDefaultState());
    }

    /** Пустая четвёртая стойка получает имя игрока: он стал экспонатом. */
    private static void claimStand(ServerWorld w, int cx, int fy, int cz) {
        String name = NameState.chatName();
        Box box = new Box(cx + 3.5 - 1.2, fy, cz - 3.5 - 1.2, cx + 3.5 + 1.2, fy + 3, cz - 3.5 + 1.2);
        for (ArmorStandEntity stand : w.getEntitiesByType(EntityType.ARMOR_STAND, box, e -> true)) {
            stand.setCustomName(Text.literal(name));
            stand.setCustomNameVisible(true);
            stand.equipStack(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
            stand.equipStack(EquipmentSlot.CHEST, new ItemStack(Items.LEATHER_CHESTPLATE));
        }
        BlockUtil.placeSign(w, new BlockPos(cx + 3, fy + 1, cz - 3), 0, name, "День ?", "остался", "");
    }

    /** После концовки 4: игрок заперт, а двойник пишет в чат его именем. */
    private static void tickLocked(MinecraftServer server, ServerPlayerEntity p) {
        int cx = NameState.roomX, fy = NameState.roomY, cz = NameState.roomZ;
        double lim = ChamberBuilder.R - 0.5;
        if (Math.abs(p.getX() - (cx + 0.5)) > lim || Math.abs(p.getZ() - (cz + 0.5)) > lim
                || p.getY() > fy + 4 || p.getY() < fy - 1) {
            p.requestTeleport(cx + 0.5, fy + 1, cz + 0.5);
        }

        long t = server.getTicks();
        if (nextLockedChat == 0) nextLockedChat = t + 500;
        if (t < nextLockedChat) return;
        nextLockedChat = t + 900 + RND.nextInt(1800);

        String line = LOCKED_CHAT[RND.nextInt(LOCKED_CHAT.length)];
        String own = RND.nextInt(3) == 0 ? NameState.randomWord(RND) : null; // слова самого игрока
        if (own != null) line = own;
        server.getPlayerManager().broadcast(Text.literal("<" + NameState.chatName() + "> " + line), false);
    }

    // ---------- остальные концовки ----------

    /** Концовка 1 «Подмена»: ударил двойника. */
    public static void endingOne(ServerPlayerEntity p, DoubleEntity d) {
        if (NameState.ended) return;
        NameState.ended = true;
        NameState.ending1 = true;
        NameState.save();

        p.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 1200, 9, false, false, false));
        p.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, 1200, 0, false, false, false));
        p.requestTeleport(NameState.roomX + 3.5, NameState.roomY + 1, NameState.roomZ - 3.5); // место пустой стойки
        d.startLeaving();
        EndingState.pending = 1;
    }

    /** Концовка 2 «Побег вслепую»: возвращается настоящее имя. */
    public static void endingTwo() {
        if (NameState.ended) return;
        NameState.ended = true;
        NameState.seized = false;
        NameState.save();
        EndingState.pending = 2;
    }

    /** Концовка 3 «Нарушитель»: в чат написано настоящее имя. Возвращает true, если сработала. */
    public static boolean onChat(SignedMessage message, ServerPlayerEntity sender) {
        if (!NameState.seized || NameState.ended || !NameState.roomBuilt) return false;
        if (NameState.localUuid == null || !sender.getUuid().equals(NameState.localUuid)) return false;
        String real = NameState.realName;
        if (real == null || !message.getSignedContent().trim().equalsIgnoreCase(real.trim())) return false;

        NameState.rememberedName = real;       // «...я запомню» (глобально, для всех миров)
        NameState.saveGlobal();
        NameState.resetWorldFlags();           // интро в этом мире пройдёт заново
        EndingState.pending = 3;
        return true;
    }
}
