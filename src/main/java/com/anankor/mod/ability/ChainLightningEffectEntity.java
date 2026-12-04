package com.anankor.mod.ability;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.RegistryFriendlyByteBuf;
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
import net.neoforged.neoforge.entity.IEntityWithComplexSpawn;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.DoubleSupplier;

/**
 * Temporary visual-only entity carrying the server-authoritative Chain Lightning hit chain
 * to nearby clients, driving jagged procedural bolt rendering, impact flashes, electrical sparks,
 * and layered crackle audio without influencing damage or targeting.
 */
public class ChainLightningEffectEntity extends Entity implements IEntityWithComplexSpawn {
    public static final int MAX_LIFETIME_TICKS = 11;
    public static final float VISUAL_DURATION_SECONDS = 0.50F;

    // Strict Electricity Nature palette (no green, lime, or emerald)
    private static final DustParticleOptions ASTRAL_WHITE_DUST = new DustParticleOptions(0xF7FBFF, 0.95F);
    private static final DustParticleOptions PALE_BLUE_DUST = new DustParticleOptions(0xA9DDF7, 1.05F);
    private static final DustParticleOptions ELECTRIC_VIOLET_DUST = new DustParticleOptions(0x8B5CF6, 1.00F);
    private static final DustParticleOptions MYSTIC_PINK_DUST = new DustParticleOptions(0xE879F9, 0.90F);
    private static final DustParticleOptions HOT_PINK_DUST = new DustParticleOptions(0xFF75B8, 0.85F);

    private static DoubleSupplier particleScaleSupplier = () -> 1.0;

    private int age;
    private long boltSeed;
    private final List<Vec3> chainPoints = new ArrayList<>(4);

    public ChainLightningEffectEntity(EntityType<? extends ChainLightningEffectEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public static void setParticleScaleSupplier(DoubleSupplier supplier) {
        particleScaleSupplier = supplier;
    }

    public static ChainLightningEffectEntity spawn(ServerLevel serverLevel, List<Vec3> points, long seed) {
        ChainLightningEffectEntity effect =
                new ChainLightningEffectEntity(AbilityEntities.CHAIN_LIGHTNING_EFFECT.get(), serverLevel);
        effect.boltSeed = seed;
        effect.chainPoints.clear();
        effect.chainPoints.addAll(points);
        Vec3 origin = points.isEmpty() ? Vec3.ZERO : points.get(0);
        effect.snapTo(origin.x, origin.y, origin.z, 0.0F, 0.0F);
        serverLevel.addFreshEntity(effect);
        return effect;
    }

    public long getBoltSeed() {
        return this.boltSeed;
    }

    public List<Vec3> getChainPoints() {
        return Collections.unmodifiableList(this.chainPoints);
    }

    @Override
    public void writeSpawnData(RegistryFriendlyByteBuf buffer) {
        buffer.writeLong(this.boltSeed);
        int count = Math.min(this.chainPoints.size(), ChainLightningAbility.MAX_TARGETS + 1);
        buffer.writeVarInt(count);
        for (int i = 0; i < count; i++) {
            Vec3 p = this.chainPoints.get(i);
            buffer.writeDouble(p.x);
            buffer.writeDouble(p.y);
            buffer.writeDouble(p.z);
        }
    }

    @Override
    public void readSpawnData(RegistryFriendlyByteBuf additionalData) {
        this.boltSeed = additionalData.readLong();
        int count = Math.clamp(additionalData.readVarInt(), 0, ChainLightningAbility.MAX_TARGETS + 1);
        this.chainPoints.clear();
        for (int i = 0; i < count; i++) {
            double x = additionalData.readDouble();
            double y = additionalData.readDouble();
            double z = additionalData.readDouble();
            this.chainPoints.add(new Vec3(x, y, z));
        }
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
        if (this.chainPoints.size() < 2) {
            return;
        }

        Vec3 origin = this.chainPoints.get(0);
        Vec3 initialTarget = this.chainPoints.get(1);
        float jitter = (this.random.nextFloat() - 0.5F) * 0.14F;

        if (this.tickCount == 1) {
            // Sharp electrical discharge snap at caster hand
            this.level().playLocalSound(origin.x, origin.y, origin.z,
                    SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 0.55F, 1.68F + jitter, false);
            this.level().playLocalSound(origin.x, origin.y, origin.z,
                    SoundEvents.BREEZE_SHOOT, SoundSource.PLAYERS, 0.45F, 1.58F + jitter, false);
            this.level().playLocalSound(origin.x, origin.y, origin.z,
                    SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 0.48F, 1.85F + jitter, false);

            // Stronger primary strike punch on initial target
            this.level().playLocalSound(initialTarget.x, initialTarget.y, initialTarget.z,
                    SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 0.36F, 1.48F + jitter, false);
            this.level().playLocalSound(initialTarget.x, initialTarget.y, initialTarget.z,
                    SoundEvents.FIREWORK_ROCKET_TWINKLE, SoundSource.PLAYERS, 0.65F, 1.52F + jitter, false);

            this.spawnCastSparks(origin);
            this.spawnImpactSparks(initialTarget, true);
            this.spawnArcTrailSparks(origin, initialTarget, 5);
        } else if (this.tickCount == 2 && this.chainPoints.size() >= 3) {
            Vec3 secondTarget = this.chainPoints.get(2);
            this.level().playLocalSound(secondTarget.x, secondTarget.y, secondTarget.z,
                    SoundEvents.BREEZE_DEFLECT, SoundSource.PLAYERS, 0.48F, 1.70F + jitter, false);
            this.level().playLocalSound(secondTarget.x, secondTarget.y, secondTarget.z,
                    SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.42F, 1.75F + jitter, false);
            this.spawnImpactSparks(secondTarget, false);
            this.spawnArcTrailSparks(initialTarget, secondTarget, 3);
        } else if (this.tickCount == 3 && this.chainPoints.size() >= 4) {
            Vec3 thirdTarget = this.chainPoints.get(3);
            this.level().playLocalSound(thirdTarget.x, thirdTarget.y, thirdTarget.z,
                    SoundEvents.FIREWORK_ROCKET_TWINKLE, SoundSource.PLAYERS, 0.50F, 1.78F + jitter, false);
            this.level().playLocalSound(thirdTarget.x, thirdTarget.y, thirdTarget.z,
                    SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 0.38F, 1.95F + jitter, false);
            this.spawnImpactSparks(thirdTarget, false);
            this.spawnArcTrailSparks(this.chainPoints.get(2), thirdTarget, 3);
        } else if (this.tickCount == 5) {
            // Brief electrical aftershock crackle
            this.level().playLocalSound(initialTarget.x, initialTarget.y, initialTarget.z,
                    SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.30F, 1.88F + jitter, false);
            for (int i = 1; i < this.chainPoints.size(); i++) {
                this.spawnAftershockSparks(this.chainPoints.get(i));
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

    private void spawnCastSparks(Vec3 origin) {
        int count = this.scaledCount(5);
        for (int i = 0; i < count; i++) {
            double vx = (this.random.nextDouble() - 0.5) * 0.22;
            double vy = (this.random.nextDouble() - 0.5) * 0.22;
            double vz = (this.random.nextDouble() - 0.5) * 0.22;
            DustParticleOptions dust = (i % 2 == 0) ? PALE_BLUE_DUST : ELECTRIC_VIOLET_DUST;
            this.level().addParticle(dust, origin.x, origin.y, origin.z, vx, vy, vz);
        }
    }

    private void spawnImpactSparks(Vec3 pos, boolean primaryHit) {
        int flashes = this.scaledCount(primaryHit ? 6 : 3);
        for (int i = 0; i < flashes; i++) {
            double vx = (this.random.nextDouble() - 0.5) * (primaryHit ? 0.34 : 0.24);
            double vy = (this.random.nextDouble() - 0.3) * (primaryHit ? 0.28 : 0.20);
            double vz = (this.random.nextDouble() - 0.5) * (primaryHit ? 0.34 : 0.24);
            if (i % 2 == 0) {
                this.level().addParticle(ParticleTypes.END_ROD, pos.x, pos.y, pos.z, vx * 0.45, vy * 0.45, vz * 0.45);
            } else {
                this.level().addParticle(ASTRAL_WHITE_DUST, pos.x, pos.y, pos.z, vx, vy, vz);
            }
        }

        int sparks = this.scaledCount(primaryHit ? 10 : 6);
        for (int i = 0; i < sparks; i++) {
            double angle = this.random.nextDouble() * Math.PI * 2.0;
            double speed = (primaryHit ? 0.24 : 0.16) + this.random.nextDouble() * 0.14;
            double ox = (this.random.nextDouble() - 0.5) * 0.25;
            double oy = (this.random.nextDouble() - 0.5) * 0.35;
            double oz = (this.random.nextDouble() - 0.5) * 0.25;
            DustParticleOptions dust = switch (i % 4) {
                case 0 -> PALE_BLUE_DUST;
                case 1 -> ELECTRIC_VIOLET_DUST;
                case 2 -> MYSTIC_PINK_DUST;
                default -> HOT_PINK_DUST;
            };
            this.level().addParticle(
                    dust,
                    pos.x + ox,
                    pos.y + oy,
                    pos.z + oz,
                    Math.cos(angle) * speed,
                    (this.random.nextDouble() - 0.4) * 0.18,
                    Math.sin(angle) * speed
            );
        }
    }

    private void spawnArcTrailSparks(Vec3 start, Vec3 end, int baseCount) {
        int count = this.scaledCount(baseCount);
        for (int i = 0; i < count; i++) {
            double t = (i + 0.5) / Math.max(1, count);
            Vec3 p = start.lerp(end, t).add(
                    (this.random.nextDouble() - 0.5) * 0.35,
                    (this.random.nextDouble() - 0.5) * 0.35,
                    (this.random.nextDouble() - 0.5) * 0.35
            );
            DustParticleOptions dust = (i % 3 == 0) ? ASTRAL_WHITE_DUST : (i % 3 == 1 ? PALE_BLUE_DUST : ELECTRIC_VIOLET_DUST);
            this.level().addParticle(dust, p.x, p.y, p.z, 0.0, 0.02, 0.0);
        }
    }

    private void spawnAftershockSparks(Vec3 pos) {
        int count = this.scaledCount(3);
        for (int i = 0; i < count; i++) {
            double ox = (this.random.nextDouble() - 0.5) * 0.45;
            double oy = (this.random.nextDouble() - 0.5) * 0.55;
            double oz = (this.random.nextDouble() - 0.5) * 0.45;
            DustParticleOptions dust = (i % 2 == 0) ? MYSTIC_PINK_DUST : ELECTRIC_VIOLET_DUST;
            this.level().addParticle(dust, pos.x + ox, pos.y + oy, pos.z + oz, ox * 0.12, 0.04, oz * 0.12);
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
