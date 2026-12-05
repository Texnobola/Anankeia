package com.anankor.mod.ability;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.IEntityWithComplexSpawn;
import org.jspecify.annotations.Nullable;

import java.util.function.DoubleSupplier;

/**
 * Temporary visual-only entity representing the fired Radiant Lance solar beam.
 * Syncs exact server-determined origin, endpoint, charge scaling fraction, and hit type
 * to nearby clients for procedural geometry rendering, sound cues, and particles.
 */
public class RadiantLanceBeamEffectEntity extends Entity implements IEntityWithComplexSpawn {
    public static final int MAX_LIFETIME_TICKS = 10;
    public static final float VISUAL_DURATION_SECONDS = 0.42F;

    // Strict Light Nature palette
    private static final DustParticleOptions IVORY_WHITE_DUST = new DustParticleOptions(0xFFFDF4, 1.00F);
    private static final DustParticleOptions BRILLIANT_GOLD_DUST = new DustParticleOptions(0xFFD76A, 1.05F);
    private static final DustParticleOptions PALE_SUNLIGHT_DUST = new DustParticleOptions(0xFFF0B5, 0.95F);
    private static final DustParticleOptions WARM_AMBER_DUST = new DustParticleOptions(0xEFB64F, 0.95F);
    private static final DustParticleOptions CRYSTAL_BLUE_DUST = new DustParticleOptions(0xC5E8F7, 0.85F);

    private static DoubleSupplier particleScaleSupplier = () -> 1.0;

    private int age;
    private Vec3 startPos = Vec3.ZERO;
    private Vec3 endPos = Vec3.ZERO;
    private float chargeFraction;
    private boolean hitEntity;
    private boolean hitBlock;
    private long beamSeed;

    public RadiantLanceBeamEffectEntity(EntityType<? extends RadiantLanceBeamEffectEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public static void setParticleScaleSupplier(DoubleSupplier supplier) {
        particleScaleSupplier = supplier;
    }

    public static RadiantLanceBeamEffectEntity spawn(
            ServerLevel serverLevel,
            Vec3 start,
            Vec3 end,
            float chargeFraction,
            boolean hitEntity,
            boolean hitBlock,
            long seed
    ) {
        RadiantLanceBeamEffectEntity effect =
                new RadiantLanceBeamEffectEntity(AbilityEntities.RADIANT_LANCE_BEAM_EFFECT.get(), serverLevel);
        effect.startPos = start;
        effect.endPos = end;
        effect.chargeFraction = Mth.clamp(chargeFraction, 0.0F, 1.0F);
        effect.hitEntity = hitEntity;
        effect.hitBlock = hitBlock;
        effect.beamSeed = seed;
        effect.snapTo(start.x, start.y, start.z, 0.0F, 0.0F);
        serverLevel.addFreshEntity(effect);
        return effect;
    }

    public Vec3 getStartPos() {
        return this.startPos;
    }

    public Vec3 getEndPos() {
        return this.endPos;
    }

    public float getChargeFraction() {
        return this.chargeFraction;
    }

    public boolean isHitEntity() {
        return this.hitEntity;
    }

    public boolean isHitBlock() {
        return this.hitBlock;
    }

    public long getBeamSeed() {
        return this.beamSeed;
    }

    @Override
    public void writeSpawnData(RegistryFriendlyByteBuf buffer) {
        buffer.writeDouble(this.startPos.x);
        buffer.writeDouble(this.startPos.y);
        buffer.writeDouble(this.startPos.z);
        buffer.writeDouble(this.endPos.x);
        buffer.writeDouble(this.endPos.y);
        buffer.writeDouble(this.endPos.z);
        buffer.writeFloat(this.chargeFraction);
        buffer.writeBoolean(this.hitEntity);
        buffer.writeBoolean(this.hitBlock);
        buffer.writeLong(this.beamSeed);
    }

    @Override
    public void readSpawnData(RegistryFriendlyByteBuf additionalData) {
        this.startPos = new Vec3(additionalData.readDouble(), additionalData.readDouble(), additionalData.readDouble());
        this.endPos = new Vec3(additionalData.readDouble(), additionalData.readDouble(), additionalData.readDouble());
        this.chargeFraction = Mth.clamp(additionalData.readFloat(), 0.0F, 1.0F);
        this.hitEntity = additionalData.readBoolean();
        this.hitBlock = additionalData.readBoolean();
        this.beamSeed = additionalData.readLong();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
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
        float jitter = (this.random.nextFloat() - 0.5F) * 0.10F;

        if (this.tickCount == 1) {
            float power = 0.45F + 0.35F * this.chargeFraction;
            this.level().playLocalSound(this.startPos.x, this.startPos.y, this.startPos.z,
                    SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, power, 1.48F + this.chargeFraction * 0.24F + jitter, false);
            this.level().playLocalSound(this.startPos.x, this.startPos.y, this.startPos.z,
                    SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 0.55F, 1.55F + jitter, false);
            this.level().playLocalSound(this.startPos.x, this.startPos.y, this.startPos.z,
                    SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 0.40F, 1.72F + jitter, false);

            if (this.hitEntity) {
                this.level().playLocalSound(this.endPos.x, this.endPos.y, this.endPos.z,
                        SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.60F + 0.25F * this.chargeFraction, 1.38F + jitter, false);
                this.level().playLocalSound(this.endPos.x, this.endPos.y, this.endPos.z,
                        SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 0.45F + 0.30F * this.chargeFraction, 1.45F + jitter, false);
                this.level().playLocalSound(this.endPos.x, this.endPos.y, this.endPos.z,
                        SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.48F, 1.65F + jitter, false);
            } else if (this.hitBlock) {
                this.level().playLocalSound(this.endPos.x, this.endPos.y, this.endPos.z,
                        SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 0.42F, 1.28F + jitter, false);
            }

            this.spawnMuzzleAndBeamParticles();
            if (this.hitEntity || this.hitBlock) {
                this.spawnEndpointImpactParticles();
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

    private void spawnMuzzleAndBeamParticles() {
        int muzzleCount = this.scaledCount(Math.round(Mth.lerp(this.chargeFraction, 3.0F, 7.0F)));
        for (int i = 0; i < muzzleCount; i++) {
            double vx = (this.random.nextDouble() - 0.5) * 0.18;
            double vy = (this.random.nextDouble() - 0.5) * 0.18;
            double vz = (this.random.nextDouble() - 0.5) * 0.18;
            DustParticleOptions dust = (i % 3 == 0) ? IVORY_WHITE_DUST : (i % 3 == 1 ? BRILLIANT_GOLD_DUST : CRYSTAL_BLUE_DUST);
            this.level().addParticle(dust, this.startPos.x, this.startPos.y, this.startPos.z, vx, vy, vz);
        }

        double len = this.startPos.distanceTo(this.endPos);
        int shaftCount = this.scaledCount(Math.max(2, Math.min(8, (int) Math.round(len * 0.45))));
        for (int i = 0; i < shaftCount; i++) {
            double t = (i + 0.5) / Math.max(1, shaftCount);
            Vec3 p = this.startPos.lerp(this.endPos, t).add(
                    (this.random.nextDouble() - 0.5) * 0.16,
                    (this.random.nextDouble() - 0.5) * 0.16,
                    (this.random.nextDouble() - 0.5) * 0.16
            );
            this.level().addParticle(i % 2 == 0 ? PALE_SUNLIGHT_DUST : CRYSTAL_BLUE_DUST, p.x, p.y, p.z, 0.0, 0.02, 0.0);
        }
    }

    private void spawnEndpointImpactParticles() {
        int flashStars = this.scaledCount(Math.round(Mth.lerp(this.chargeFraction, 3.0F, 7.0F)));
        for (int i = 0; i < flashStars; i++) {
            double vx = (this.random.nextDouble() - 0.5) * (0.20 + 0.16 * this.chargeFraction);
            double vy = (this.random.nextDouble() - 0.35) * (0.20 + 0.14 * this.chargeFraction);
            double vz = (this.random.nextDouble() - 0.5) * (0.20 + 0.16 * this.chargeFraction);
            this.level().addParticle(ParticleTypes.END_ROD, this.endPos.x, this.endPos.y, this.endPos.z, vx * 0.55, vy * 0.55, vz * 0.55);
        }

        int burstDust = this.scaledCount(Math.round(Mth.lerp(this.chargeFraction, 6.0F, 12.0F)));
        for (int i = 0; i < burstDust; i++) {
            double angle = this.random.nextDouble() * Math.PI * 2.0;
            double speed = (0.14 + 0.16 * this.chargeFraction) * (0.6 + 0.4 * this.random.nextDouble());
            DustParticleOptions dust = switch (i % 4) {
                case 0 -> IVORY_WHITE_DUST;
                case 1 -> BRILLIANT_GOLD_DUST;
                case 2 -> WARM_AMBER_DUST;
                default -> CRYSTAL_BLUE_DUST;
            };
            this.level().addParticle(
                    dust,
                    this.endPos.x,
                    this.endPos.y,
                    this.endPos.z,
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
        return distance < 96.0 * 96.0;
    }
}
