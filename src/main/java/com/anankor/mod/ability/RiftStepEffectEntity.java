package com.anankor.mod.ability;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.function.DoubleSupplier;

/**
 * Temporary visual-only entity for Rift Step's departure and arrival spatial rifts.
 * Drives timing, restrained Astral particles, and sound cues while custom continuous mesh
 * geometry is rendered client-side. Has no collision, damage, or gameplay authority.
 */
public class RiftStepEffectEntity extends Entity {
    public static final int MAX_LIFETIME_TICKS = 20;
    public static final float DEPARTURE_DURATION_SECONDS = 0.72F;
    public static final float ARRIVAL_DURATION_SECONDS = 0.80F;

    private static final EntityDataAccessor<Boolean> DATA_ARRIVAL =
            SynchedEntityData.defineId(RiftStepEffectEntity.class, EntityDataSerializers.BOOLEAN);

    // Strict Astral Rift palette (no green, lime, or generic bright purple portal colors)
    private static final DustParticleOptions SILVER_BLUE_DUST = new DustParticleOptions(0xA9CDEB, 0.90F);
    private static final DustParticleOptions DEEP_INDIGO_DUST = new DustParticleOptions(0x24265E, 0.95F);
    private static final DustParticleOptions COLD_CYAN_DUST = new DustParticleOptions(0x72D7EE, 0.80F);

    private static DoubleSupplier particleScaleSupplier = () -> 1.0;

    private int age;

    public RiftStepEffectEntity(EntityType<? extends RiftStepEffectEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public static void setParticleScaleSupplier(DoubleSupplier supplier) {
        particleScaleSupplier = supplier;
    }

    public static RiftStepEffectEntity spawn(ServerLevel serverLevel, Vec3 position, float yaw, boolean arrival) {
        RiftStepEffectEntity effect = new RiftStepEffectEntity(AbilityEntities.RIFT_STEP_EFFECT.get(), serverLevel);
        effect.entityData.set(DATA_ARRIVAL, arrival);
        effect.snapTo(position.x, position.y, position.z, yaw, 0.0F);
        serverLevel.addFreshEntity(effect);
        return effect;
    }

    public boolean isArrival() {
        return this.entityData.get(DATA_ARRIVAL);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_ARRIVAL, false);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        this.age = input.getIntOr("Age", MAX_LIFETIME_TICKS);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.putInt("Age", this.age);
    }

    @Override
    public void tick() {
        super.tick();

        if (!this.level().isClientSide()) {
            this.age++;
            if (this.age >= MAX_LIFETIME_TICKS) {
                this.discard();
            }
            return;
        }

        this.tickClientEffects();
    }

    private void tickClientEffects() {
        Vec3 center = this.position().add(0.0, 1.18, 0.0);
        float jitter = (this.random.nextFloat() - 0.5F) * 0.08F;

        if (!this.isArrival()) {
            if (this.tickCount == 1) {
                this.level().playLocalSound(center.x, center.y, center.z,
                        SoundEvents.CHORUS_FRUIT_TELEPORT, SoundSource.PLAYERS, 0.55F, 1.25F + jitter, false);
                this.level().playLocalSound(center.x, center.y, center.z,
                        SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.42F, 1.10F + jitter, false);
                this.spawnDepartureParticles(center);
            } else if (this.tickCount == 7) {
                this.level().playLocalSound(center.x, center.y, center.z,
                        SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 0.35F, 1.45F + jitter, false);
                this.spawnDepartureFoldWisps(center);
            }
        } else {
            if (this.tickCount == 1) {
                this.level().playLocalSound(center.x, center.y, center.z,
                        SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.42F, 1.45F + jitter, false);
                this.level().playLocalSound(center.x, center.y, center.z,
                        SoundEvents.CHORUS_FRUIT_TELEPORT, SoundSource.PLAYERS, 0.42F, 1.55F + jitter, false);
                this.spawnArrivalStars(center);
            } else if (this.tickCount == 5) {
                this.level().playLocalSound(center.x, center.y, center.z,
                        SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.45F, 1.35F + jitter, false);
                this.level().playLocalSound(center.x, center.y, center.z,
                        SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.30F, 0.90F + jitter, false);
                this.spawnArrivalDisperse(center);
            }
        }
    }

    private int scaledCount(int baseCount) {
        double scale = particleScaleSupplier.getAsDouble();
        if (scale <= 0.0) {
            return 0;
        }
        return Math.max(1, (int) Math.round(baseCount * scale));
    }

    private void spawnDepartureParticles(Vec3 center) {
        int streaks = this.scaledCount(8);
        for (int i = 0; i < streaks; i++) {
            double theta = (Math.PI * 2.0 * i) / Math.max(1, streaks);
            double ox = Math.cos(theta) * 0.95;
            double oy = Math.sin(theta) * 1.15;
            DustParticleOptions dust = (i % 2 == 0) ? SILVER_BLUE_DUST : COLD_CYAN_DUST;
            this.level().addParticle(dust, center.x + ox, center.y + oy, center.z, -ox * 0.14, -oy * 0.10, 0.0);
        }

        int stars = this.scaledCount(3);
        for (int i = 0; i < stars; i++) {
            double ox = (this.random.nextDouble() - 0.5) * 1.1;
            double oy = (this.random.nextDouble() - 0.5) * 1.5;
            this.level().addParticle(ParticleTypes.END_ROD, center.x + ox, center.y + oy, center.z, -ox * 0.12, -oy * 0.10, 0.0);
        }
    }

    private void spawnDepartureFoldWisps(Vec3 center) {
        int wisps = this.scaledCount(5);
        for (int i = 0; i < wisps; i++) {
            double ox = (this.random.nextDouble() - 0.5) * 0.4;
            double oy = (this.random.nextDouble() - 0.5) * 0.8;
            this.level().addParticle(i % 2 == 0 ? DEEP_INDIGO_DUST : SILVER_BLUE_DUST, center.x + ox, center.y + oy, center.z, 0.0, 0.01, 0.0);
        }
    }

    private void spawnArrivalStars(Vec3 center) {
        int stars = this.scaledCount(4);
        for (int i = 0; i < stars; i++) {
            double ox = (this.random.nextDouble() - 0.5) * 0.8;
            double oy = (this.random.nextDouble() - 0.5) * 1.4;
            double oz = (this.random.nextDouble() - 0.5) * 0.8;
            this.level().addParticle(ParticleTypes.END_ROD, center.x + ox, center.y + oy, center.z + oz, ox * 0.07, oy * 0.04, oz * 0.07);
        }

        int sparks = this.scaledCount(6);
        for (int i = 0; i < sparks; i++) {
            double theta = (Math.PI * 2.0 * i) / Math.max(1, sparks);
            this.level().addParticle(COLD_CYAN_DUST, center.x, center.y, center.z, Math.cos(theta) * 0.09, (this.random.nextDouble() - 0.5) * 0.06, Math.sin(theta) * 0.09);
        }
    }

    private void spawnArrivalDisperse(Vec3 center) {
        int wisps = this.scaledCount(6);
        for (int i = 0; i < wisps; i++) {
            double theta = (Math.PI * 2.0 * i) / Math.max(1, wisps);
            this.level().addParticle(SILVER_BLUE_DUST, center.x + Math.cos(theta) * 0.4, center.y + Math.sin(theta) * 0.5, center.z, Math.cos(theta) * 0.07, 0.02, Math.sin(theta) * 0.07);
        }
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean isAttackable() {
        return false;
    }

    @Override
    public boolean canBeCollidedWith(@Nullable Entity entity) {
        return false;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 64.0 * 64.0;
    }
}
