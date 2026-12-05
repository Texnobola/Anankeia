package com.anankor.mod.ability;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.UUID;
import java.util.function.DoubleSupplier;

/**
 * Temporary visual-only entity carrying the occult Cursebrand sigil and corruption mark
 * attached smoothly to a cursed target, playing subtle smoky particles, periodic pulse cues,
 * and a stronger detonation burst only when the curse completes naturally.
 */
public class CursebrandEffectEntity extends Entity {
    public static final int PULSE_FLASH_DURATION_TICKS = 6;
    public static final int DETONATION_DURATION_TICKS = 8;

    private static final EntityDataAccessor<Integer> DATA_TARGET_ID =
            SynchedEntityData.defineId(CursebrandEffectEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ELAPSED_TICKS =
            SynchedEntityData.defineId(CursebrandEffectEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_PULSE_FLASH_TICKS =
            SynchedEntityData.defineId(CursebrandEffectEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_DETONATING =
            SynchedEntityData.defineId(CursebrandEffectEntity.class, EntityDataSerializers.BOOLEAN);

    // Strict Dark Nature palette
    private static final DustParticleOptions OBSIDIAN_DUST = new DustParticleOptions(0x100D18, 1.05F);
    private static final DustParticleOptions ABYSSAL_VIOLET_DUST = new DustParticleOptions(0x38204F, 1.00F);
    private static final DustParticleOptions UMBRAL_PURPLE_DUST = new DustParticleOptions(0x70458B, 0.92F);
    private static final DustParticleOptions MUTED_AMETHYST_DUST = new DustParticleOptions(0xA982C9, 0.88F);
    private static final DustParticleOptions PALE_AMETHYST_DUST = new DustParticleOptions(0xC4A5E5, 0.82F);
    private static final DustParticleOptions SMOKY_SILVER_DUST = new DustParticleOptions(0xD7CBE3, 0.78F);

    private static DoubleSupplier particleScaleSupplier = () -> 1.0;

    private @Nullable UUID casterUuid;
    private @Nullable UUID targetUuid;
    private int detonationTicks;
    private boolean clientDetonationPlayed;
    private int lastClientPulseAge = -100;

    public CursebrandEffectEntity(EntityType<? extends CursebrandEffectEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public static void setParticleScaleSupplier(DoubleSupplier supplier) {
        particleScaleSupplier = supplier;
    }

    public static CursebrandEffectEntity spawnForTarget(
            ServerLevel serverLevel,
            ServerPlayer caster,
            LivingEntity target
    ) {
        CursebrandEffectEntity effect =
                new CursebrandEffectEntity(AbilityEntities.CURSEBRAND_EFFECT.get(), serverLevel);
        effect.casterUuid = caster.getUUID();
        effect.targetUuid = target.getUUID();
        effect.entityData.set(DATA_TARGET_ID, target.getId());
        effect.entityData.set(DATA_ELAPSED_TICKS, 0);
        effect.entityData.set(DATA_PULSE_FLASH_TICKS, 0);
        effect.entityData.set(DATA_DETONATING, false);
        effect.snapTo(target.getX(), target.getY() + target.getBbHeight() * 0.55, target.getZ(), 0.0F, 0.0F);
        serverLevel.addFreshEntity(effect);
        return effect;
    }

    public void setElapsedTicks(int ticks) {
        this.entityData.set(DATA_ELAPSED_TICKS, Math.clamp(ticks, 0, CursebrandAbility.DURATION_TICKS));
    }

    public int getElapsedTicks() {
        return this.entityData.get(DATA_ELAPSED_TICKS);
    }

    public void triggerPulseFlash() {
        if (!this.isDetonating()) {
            this.entityData.set(DATA_PULSE_FLASH_TICKS, PULSE_FLASH_DURATION_TICKS);
        }
    }

    public void beginFinalDetonation() {
        if (!this.entityData.get(DATA_DETONATING)) {
            this.entityData.set(DATA_DETONATING, true);
            this.entityData.set(DATA_PULSE_FLASH_TICKS, 0);
            this.detonationTicks = 0;
        }
    }

    public boolean isDetonating() {
        return this.entityData.get(DATA_DETONATING);
    }

    public int getDetonationTicks() {
        return this.detonationTicks;
    }

    public float getPulseFlashIntensity() {
        int remaining = this.entityData.get(DATA_PULSE_FLASH_TICKS);
        return remaining <= 0 ? 0.0F : Math.min(1.0F, (float) remaining / PULSE_FLASH_DURATION_TICKS);
    }

    public @Nullable Entity getTargetEntity() {
        int targetId = this.entityData.get(DATA_TARGET_ID);
        return targetId >= 0 ? this.level().getEntity(targetId) : null;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_TARGET_ID, -1);
        builder.define(DATA_ELAPSED_TICKS, 0);
        builder.define(DATA_PULSE_FLASH_TICKS, 0);
        builder.define(DATA_DETONATING, false);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
    }

    @Override
    public void tick() {
        super.tick();

        Entity target = this.getTargetEntity();

        if (!this.level().isClientSide()) {
            int flash = this.entityData.get(DATA_PULSE_FLASH_TICKS);
            if (flash > 0) {
                this.entityData.set(DATA_PULSE_FLASH_TICKS, flash - 1);
            }

            if (this.isDetonating()) {
                if (target != null && target.isAlive() && !target.isRemoved() && target.level() == this.level()) {
                    this.setPos(target.getX(), target.getY() + target.getBbHeight() * 0.55, target.getZ());
                }
                this.detonationTicks++;
                if (this.detonationTicks >= DETONATION_DURATION_TICKS) {
                    this.discard();
                }
                return;
            }

            if (target == null
                    || !target.isAlive()
                    || target.isRemoved()
                    || target.level() != this.level()
                    || this.casterUuid == null
                    || this.targetUuid == null
                    || !CursebrandAbility.isCurseActive(this.casterUuid, this.targetUuid)) {
                this.discard();
                return;
            }

            this.setPos(target.getX(), target.getY() + target.getBbHeight() * 0.55, target.getZ());
            return;
        }

        if (target != null && target.isAlive()) {
            this.setPos(target.getX(), target.getY() + target.getBbHeight() * 0.55, target.getZ());
        }

        if (this.isDetonating()) {
            this.detonationTicks++;
        }

        this.tickClientEffects(target);
    }

    private void tickClientEffects(@Nullable Entity target) {
        Vec3 center = this.position();
        double halfHeight = target != null ? Math.max(0.4, target.getBbHeight() * 0.5) : 0.8;
        float jitter = (this.random.nextFloat() - 0.5F) * 0.08F;

        if (this.tickCount == 1 && !this.isDetonating()) {
            this.level().playLocalSound(center.x, center.y, center.z,
                    SoundEvents.ILLUSIONER_CAST_SPELL, SoundSource.PLAYERS, 0.55F, 0.85F + jitter, false);
            this.level().playLocalSound(center.x, center.y, center.z,
                    SoundEvents.TRIAL_SPAWNER_OMINOUS_ACTIVATE, SoundSource.PLAYERS, 0.48F, 1.25F + jitter, false);
            this.spawnBrandParticles(center);
        }

        if (this.isDetonating()) {
            if (!this.clientDetonationPlayed) {
                this.clientDetonationPlayed = true;
                this.level().playLocalSound(center.x, center.y, center.z,
                        SoundEvents.RESPAWN_ANCHOR_SET_SPAWN, SoundSource.PLAYERS, 0.55F, 1.15F + jitter, false);
                this.level().playLocalSound(center.x, center.y, center.z,
                        SoundEvents.ILLUSIONER_CAST_SPELL, SoundSource.PLAYERS, 0.65F, 0.72F + jitter, false);
                this.level().playLocalSound(center.x, center.y, center.z,
                        SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 0.45F, 0.85F + jitter, false);
                this.spawnDetonationParticles(center);
            }
            return;
        }

        int pulseFlash = this.entityData.get(DATA_PULSE_FLASH_TICKS);
        if (pulseFlash == PULSE_FLASH_DURATION_TICKS && (this.tickCount - this.lastClientPulseAge) >= 10) {
            this.lastClientPulseAge = this.tickCount;
            this.level().playLocalSound(center.x, center.y, center.z,
                    SoundEvents.SCULK_BLOCK_CHARGE, SoundSource.PLAYERS, 0.42F, 0.90F + jitter, false);
            this.level().playLocalSound(center.x, center.y, center.z,
                    SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 0.36F, 1.35F + jitter, false);
            this.spawnPulseParticles(center);
        }

        if (this.tickCount % 4 == 0) {
            this.spawnAmbientSmoke(center, halfHeight);
        }
    }

    private int scaledCount(int baseCount) {
        double scale = particleScaleSupplier.getAsDouble();
        if (scale <= 0.0) {
            return 0;
        }
        return Math.max(1, (int) Math.round(baseCount * scale));
    }

    private void spawnBrandParticles(Vec3 center) {
        int count = this.scaledCount(8);
        for (int i = 0; i < count; i++) {
            double angle = (Math.PI * 2.0 * i) / Math.max(1, count);
            double rx = Math.cos(angle) * 0.55;
            double rz = Math.sin(angle) * 0.55;
            DustParticleOptions dust = (i % 3 == 0) ? PALE_AMETHYST_DUST : (i % 3 == 1 ? UMBRAL_PURPLE_DUST : OBSIDIAN_DUST);
            this.level().addParticle(dust, center.x + rx, center.y, center.z + rz, -rx * 0.10, 0.02, -rz * 0.10);
        }
    }

    private void spawnAmbientSmoke(Vec3 center, double halfHeight) {
        int count = this.scaledCount(2);
        for (int i = 0; i < count; i++) {
            double angle = this.random.nextDouble() * Math.PI * 2.0;
            double r = 0.42 + this.random.nextDouble() * 0.25;
            double oy = (this.random.nextDouble() - 0.6) * halfHeight;
            DustParticleOptions dust = (i % 2 == 0) ? OBSIDIAN_DUST : ABYSSAL_VIOLET_DUST;
            this.level().addParticle(dust, center.x + Math.cos(angle) * r, center.y + oy, center.z + Math.sin(angle) * r,
                    0.0, 0.025, 0.0);
        }
    }

    private void spawnPulseParticles(Vec3 center) {
        int count = this.scaledCount(6);
        for (int i = 0; i < count; i++) {
            double angle = (Math.PI * 2.0 * i) / Math.max(1, count);
            DustParticleOptions dust = (i % 2 == 0) ? MUTED_AMETHYST_DUST : SMOKY_SILVER_DUST;
            this.level().addParticle(dust, center.x, center.y, center.z,
                    Math.cos(angle) * 0.12, 0.02, Math.sin(angle) * 0.12);
        }
    }

    private void spawnDetonationParticles(Vec3 center) {
        int count = this.scaledCount(14);
        for (int i = 0; i < count; i++) {
            double angle = (Math.PI * 2.0 * i) / Math.max(1, count);
            double speed = 0.16 + this.random.nextDouble() * 0.12;
            DustParticleOptions dust = switch (i % 5) {
                case 0 -> OBSIDIAN_DUST;
                case 1 -> ABYSSAL_VIOLET_DUST;
                case 2 -> UMBRAL_PURPLE_DUST;
                case 3 -> PALE_AMETHYST_DUST;
                default -> SMOKY_SILVER_DUST;
            };
            this.level().addParticle(
                    dust,
                    center.x,
                    center.y,
                    center.z,
                    Math.cos(angle) * speed,
                    (this.random.nextDouble() - 0.35) * 0.16,
                    Math.sin(angle) * speed
            );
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
