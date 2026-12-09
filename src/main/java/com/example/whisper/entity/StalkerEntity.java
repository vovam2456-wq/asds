package com.example.whisper.entity;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * «Наблюдатель»: высокий тёмный силуэт, который молча стоит вдали.
 * Не атакует. Пока на него не смотрят, подходит ближе; если смотреть
 * слишком долго или подойти вплотную, исчезает.
 */
public class StalkerEntity extends PathAwareEntity {

    protected int watchedTicks;
    protected int unseenTicks;
    protected int life;
    protected boolean announced;

    public StalkerEntity(EntityType<? extends PathAwareEntity> type, World world) {
        super(type, world);
        this.setPersistent();
    }

    public static DefaultAttributeContainer.Builder createStalkerAttributes() {
        return MobEntity.createMobAttributes()
                .add(EntityAttributes.GENERIC_MAX_HEALTH, 20.0)
                .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.0)
                .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 64.0);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.getWorld().isClient) return;
        behave();
    }

    /** Серверная логика поведения. Переопределяется в DoubleEntity. */
    protected void behave() {
        World world = this.getWorld();
        PlayerEntity player = world.getClosestPlayer(this, 128.0);
        if (player == null) {
            if (++life > 200) this.discard();
            return;
        }

        faceTowards(player);

        if (++life > 7200) { this.discard(); return; } // максимум 6 минут

        double dist = this.distanceTo(player);
        boolean watched = isWatchedBy(player);

        if (dist < 8.0) { vanish(player); return; }

        if (watched) {
            if (!announced) {
                announced = true;
                say(player, "Оно стоит слишком неподвижно.");
            }
            unseenTicks = 0;
            if (++watchedTicks > 80) { vanish(player); return; } // 4 секунды прямого взгляда
        } else {
            watchedTicks = Math.max(0, watchedTicks - 2);
            // пока не смотрят: бесшумно подходит ближе, но не ближе 12 блоков
            if (++unseenTicks % 100 == 0 && dist > 14.0) stepCloser(player);
        }
    }

    protected void faceTowards(PlayerEntity p) {
        double dx = p.getX() - this.getX();
        double dz = p.getZ() - this.getZ();
        float yaw = (float) (MathHelper.atan2(dz, dx) * 57.2957795) - 90.0f;
        this.setYaw(yaw);
        this.setHeadYaw(yaw);
        this.setBodyYaw(yaw);
        this.setPitch(0f);
    }

    protected boolean isWatchedBy(PlayerEntity p) {
        Vec3d toMe = this.getEyePos().subtract(p.getEyePos()).normalize();
        double dot = p.getRotationVec(1.0f).dotProduct(toMe);
        return dot > 0.96 && p.canSee(this);
    }

    protected void stepCloser(PlayerEntity p) {
        Vec3d dir = p.getPos().subtract(this.getPos()).multiply(1, 0, 1).normalize();
        double nx = this.getX() + dir.x * 3.0;
        double nz = this.getZ() + dir.z * 3.0;
        World world = this.getWorld();
        int baseY = MathHelper.floor(this.getY());
        for (int dy = 2; dy >= -3; dy--) {
            BlockPos feet = BlockPos.ofFloored(nx, baseY + dy, nz);
            if (world.getBlockState(feet.down()).isSolidBlock(world, feet.down())
                    && world.getBlockState(feet).isAir()
                    && world.getBlockState(feet.up()).isAir()
                    && world.getBlockState(feet.up(2)).isAir()) {
                this.requestTeleport(nx, feet.getY(), nz);
                return;
            }
        }
    }

    protected void vanish(PlayerEntity p) {
        p.getWorld().playSound(null, p.getBlockPos(), SoundEvents.AMBIENT_CAVE.value(),
                SoundCategory.AMBIENT, 0.8f, 0.6f);
        if (watchedTicks > 80) say(p, "Не смотри.");
        this.discard();
    }

    protected static void say(PlayerEntity p, String text) {
        if (p instanceof ServerPlayerEntity sp) sp.sendMessage(Text.literal(text), true); // Action Bar
    }

    // ---------- свойства ----------

    @Override
    public boolean damage(DamageSource source, float amount) {
        if (!this.getWorld().isClient) {
            PlayerEntity p = this.getWorld().getClosestPlayer(this, 64.0);
            if (p != null) vanish(p); else this.discard();
        }
        return false;
    }

    @Override public boolean isPushable() { return false; }
    @Override public boolean isFireImmune() { return true; }
    @Override public boolean cannotDespawn() { return true; }
}
