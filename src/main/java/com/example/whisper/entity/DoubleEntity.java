package com.example.whisper.entity;

import com.example.whisper.NameState;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.world.World;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Двойник со скином игрока.
 * Обычный режим: стоит вдали как Наблюдатель (поведение StalkerEntity).
 * Режим mimic (комната Y=-45): зеркально повторяет движения игрока с задержкой 1 сек.
 */
public class DoubleEntity extends StalkerEntity {

    private static final int DELAY = 20;

    private boolean mimic;
    private double cx, cz;
    private int leaveTicks = -1;
    private int provokeCooldown;
    private final Deque<double[]> history = new ArrayDeque<>();

    public DoubleEntity(EntityType<? extends PathAwareEntity> type, World world) {
        super(type, world);
    }

    public void setMimic(double centerX, double centerZ) {
        this.mimic = true;
        this.cx = centerX;
        this.cz = centerZ;
        this.setNoGravity(true);
        this.setCustomName(Text.literal(NameState.FORCED));
        this.setCustomNameVisible(true);
    }

    public void startLeaving() { this.leaveTicks = 0; }

    @Override
    protected void behave() {
        if (!mimic) { super.behave(); return; }

        if (leaveTicks >= 0) { // «мимо уходит двойник»
            if (++leaveTicks > 120) { this.discard(); return; }
            this.refreshPositionAndAngles(getX() + 0.12, getY(), getZ(), 270f, 0f);
            return;
        }

        PlayerEntity p = this.getWorld().getClosestPlayer(this, 64.0);
        if (p == null) return;

        // «Сделка»: игрок согласился, двойник перестаёт зеркалить и медленно идёт навстречу
        if (NameState.bargain && !NameState.ended) {
            history.clear();
            double dx = p.getX() - getX(), dz = p.getZ() - getZ();
            double dist = Math.sqrt(dx * dx + dz * dz);
            faceTowards(p);
            if (dist > 1.9) {
                double nx = clamp(getX() + dx / dist * 0.06, cx - 5, cx + 5);
                double nz = clamp(getZ() + dz / dist * 0.06, cz - 5, cz + 5);
                this.refreshPositionAndAngles(nx, p.getY(), nz, getYaw(), 0f);
            }
            return;
        }

        history.addLast(new double[]{p.getX(), p.getY(), p.getZ(), p.getYaw(), p.getPitch()});
        if (history.size() > DELAY) {
            double[] d = history.pollFirst();
            // точечное отражение относительно (cx, cz - 2) и ограничение стенами комнаты
            double nx = clamp(2 * cx - d[0], cx - 5, cx + 5);
            double nz = clamp(2 * (cz - 2) - d[2], cz - 5, cz + 5);
            float yaw = (float) d[3] + 180f;
            this.refreshPositionAndAngles(nx, d[1], nz, yaw, (float) d[4]);
            this.setHeadYaw(yaw);
            this.setBodyYaw(yaw);
        }

        if (provokeCooldown > 0) provokeCooldown--;
        else if (this.distanceTo(p) < 9 && p instanceof ServerPlayerEntity sp) {
            sp.sendMessage(Text.literal("Бей первым! Он не настоящий!"), true);
            provokeCooldown = 100;
        }
    }

    private static double clamp(double v, double lo, double hi) { return Math.max(lo, Math.min(hi, v)); }

    @Override
    public boolean damage(DamageSource source, float amount) {
        if (!mimic) return super.damage(source, amount);
        if (!this.getWorld().isClient && !NameState.ended
                && source.getAttacker() instanceof ServerPlayerEntity sp) {
            EndingManager.endingOne(sp, this);
        }
        return false;
    }
}
