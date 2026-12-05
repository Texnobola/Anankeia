package com.anankor.mod.ability;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.function.DoubleSupplier;

/**
 * Temporary visual-only entity attached to a player charging Radiant Lance.
 * Syncs owner ID and server-measured charge ticks to nearby clients, emitting progressive
 * golden, ivory, and crystalline-blue particles and audio cues without any gameplay authority.
 */
public class RadiantLanceChargeEffectEntity extends Entity {
    private static final int MAX_SAFETY_TICKS = RadiantLanceAbility.MAX_CHARGE_TICKS + 400;

    private static final EntityDataAccessor<Integer> DATA_OWNER_ID =
            SynchedEntityData.defineId(RadiantLanceChargeEffectEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_CHARGE_TICKS =
            SynchedEntityData.defineId(RadiantLanceChargeEffectEntity.class, EntityDataSerializers.INT);

    // Strict Light Nature palette
    private static final DustParticleOptions IVORY_WHITE_DUST = new DustParticleOptions(0xFFFDF4, 0.85F);
    private static final DustParticleOptions BRILLIANT_GOLD_DUST = new DustParticleOptions(0xFFD76A, 0.90F);
    private static final DustParticleOptions PALE_SUNLIGHT_DUST = new DustParticleOptions(0xFFF0B5, 0.80F);
    private static final DustParticleOptions WARM_AMBER_DUST = new DustParticleOptions(0xEFB64F, 0.90F);
    private static final DustParticleOptions CRYSTAL_BLUE_DUST = new DustParticleOptions(0xC5E8F7, 0.78F);

    private static DoubleSupplier particleScaleSupplier = () -> 1.0;

    private int age;
    private int clientMaxFlashAge = -1;
    private boolean clientMaxNotified;

    public RadiantLanceChargeEffectEntity(EntityType<? extends RadiantLanceChargeEffectEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public static void setParticleScaleSupplier(DoubleSupplier supplier) {
        particleScaleSupplier = supplier;
    }

    public static RadiantLanceChargeEffectEntity spawnForOwner(ServerLevel serverLevel, ServerPlayer owner) {
        RadiantLanceChargeEffectEntity effect =
                new RadiantLanceChargeEffectEntity(AbilityEntities.RADIANT_LANCE_CHARGE_EFFECT.get(), serverLevel);
        effect.entityData.set(DATA_OWNER_ID, owner.getId());
        effect.entityData.set(DATA_CHARGE_TICKS, 0);
        Vec3 hand = computeHandPos(owner);
        effect.snapTo(hand.x, hand.y, hand.z, 0.0F, 0.0F);
        serverLevel.addFreshEntity(effect);
        return effect;
    }

    public void setChargeTicks(int ticks) {
        this.entityData.set(DATA_CHARGE_TICKS, Math.clamp(ticks, 0, RadiantLanceAbility.MAX_CHARGE_TICKS));
    }

    public int getChargeTicks() {
        return this.entityData.get(DATA_CHARGE_TICKS);
    }

    public @Nullable Entity getOwnerEntity() {
        int ownerId = this.entityData.get(DATA_OWNER_ID);
        return ownerId >= 0 ? this.level().getEntity(ownerId) : null;
    }

    public int getClientMaxFlashAge() {
        return this.clientMaxFlashAge;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_OWNER_ID, -1);
        builder.define(DATA_CHARGE_TICKS, 0);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        this.age = input.getIntOr("Age", MAX_SAFETY_TICKS);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.putInt("Age", this.age);
    }

    @Override
    public void tick() {
        super.tick();

        Entity owner = this.getOwnerEntity();
        if (!this.level().isClientSide()) {
            this.age++;
            if (owner == null || !owner.isAlive() || owner.isRemoved() || owner.level() != this.level()
                    || this.age >= MAX_SAFETY_TICKS) {
                this.discard();
                return;
            }
            Vec3 hand = computeHandPos(owner);
            this.setPos(hand.x, hand.y, hand.z);
            return;
        }

        if (owner != null && owner.isAlive()) {
            Vec3 hand = computeHandPos(owner);
            this.setPos(hand.x, hand.y, hand.z);
        }

        this.tickClientEffects();
    }

    private void tickClientEffects() {
        int chargeTicks = this.getChargeTicks();
        Vec3 center = this.position();
        float jitter = (this.random.nextFloat() - 0.5F) * 0.08F;

        if (this.tickCount == 1) {
            this.level().playLocalSound(center.x, center.y, center.z,
                    SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.45F, 1.35F + jitter, false);
        }

        if (chargeTicks >= RadiantLanceAbility.MIN_CHARGE_TICKS && chargeTicks < RadiantLanceAbility.MAX_CHARGE_TICKS) {
            if (chargeTicks == RadiantLanceAbility.MIN_CHARGE_TICKS) {
                this.level().playLocalSound(center.x, center.y, center.z,
                        SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.40F, 1.45F + jitter, false);
            } else if (chargeTicks == 35) {
                this.level().playLocalSound(center.x, center.y, center.z,
                        SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.48F, 1.68F + jitter, false);
            }
        }

        if (chargeTicks >= RadiantLanceAbility.MAX_CHARGE_TICKS) {
            if (!this.clientMaxNotified) {
                this.clientMaxNotified = true;
                this.clientMaxFlashAge = this.tickCount;
                this.level().playLocalSound(center.x, center.y, center.z,
                        SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.58F, 1.55F, false);
                this.level().playLocalSound(center.x, center.y, center.z,
                        SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.55F, 1.78F, false);
                this.spawnMaxReachedBurst(center);
            } else if (this.tickCount % 3 == 0) {
                this.spawnStageParticles(center, chargeTicks);
            }
            return;
        }

        int interval = (chargeTicks < RadiantLanceAbility.MIN_CHARGE_TICKS) ? 3 : 2;
        if (this.tickCount % interval == 0) {
            this.spawnStageParticles(center, chargeTicks);
        }
    }

    private int scaledCount(int baseCount) {
        double scale = particleScaleSupplier.getAsDouble();
        if (scale <= 0.0) {
            return 0;
        }
        return Math.max(1, (int) Math.round(baseCount * scale));
    }

    private void spawnStageParticles(Vec3 center, int chargeTicks) {
        if (chargeTicks < RadiantLanceAbility.MIN_CHARGE_TICKS) {
            int count = this.scaledCount(2);
            for (int i = 0; i < count; i++) {
                double rx = (this.random.nextDouble() - 0.5) * 0.55;
                double ry = (this.random.nextDouble() - 0.5) * 0.55;
                double rz = (this.random.nextDouble() - 0.5) * 0.55;
                this.level().addParticle(
                        i % 2 == 0 ? BRILLIANT_GOLD_DUST : PALE_SUNLIGHT_DUST,
                        center.x + rx, center.y + ry, center.z + rz,
                        -rx * 0.14, -ry * 0.14, -rz * 0.14
                );
            }
        } else if (chargeTicks < RadiantLanceAbility.MAX_CHARGE_TICKS) {
            int count = this.scaledCount(3);
            for (int i = 0; i < count; i++) {
                double rx = (this.random.nextDouble() - 0.5) * 0.72;
                double ry = (this.random.nextDouble() - 0.5) * 0.72;
                double rz = (this.random.nextDouble() - 0.5) * 0.72;
                DustParticleOptions dust = switch (i % 3) {
                    case 0 -> BRILLIANT_GOLD_DUST;
                    case 1 -> IVORY_WHITE_DUST;
                    default -> CRYSTAL_BLUE_DUST;
                };
                this.level().addParticle(dust, center.x + rx, center.y + ry, center.z + rz,
                        -rx * 0.22, -ry * 0.22, -rz * 0.22);
            }
        } else {
            int count = this.scaledCount(3);
            for (int i = 0; i < count; i++) {
                double rx = (this.random.nextDouble() - 0.5) * 0.55;
                double ry = (this.random.nextDouble() - 0.5) * 0.55;
                double rz = (this.random.nextDouble() - 0.5) * 0.55;
                DustParticleOptions dust = (i % 3 == 0) ? IVORY_WHITE_DUST : (i % 3 == 1 ? WARM_AMBER_DUST : CRYSTAL_BLUE_DUST);
                this.level().addParticle(dust, center.x + rx * 0.4, center.y + ry * 0.4, center.z + rz * 0.4,
                        rx * 0.14, ry * 0.14, rz * 0.14);
            }
        }
    }

    private void spawnMaxReachedBurst(Vec3 center) {
        int ringCount = this.scaledCount(10);
        for (int i = 0; i < ringCount; i++) {
            double angle = (Math.PI * 2.0 * i) / Math.max(1, ringCount);
            double vx = Math.cos(angle) * 0.14;
            double vz = Math.sin(angle) * 0.14;
            DustParticleOptions dust = (i % 2 == 0) ? IVORY_WHITE_DUST : CRYSTAL_BLUE_DUST;
            this.level().addParticle(dust, center.x, center.y, center.z, vx, (this.random.nextDouble() - 0.5) * 0.08, vz);
        }
        int stars = this.scaledCount(3);
        for (int i = 0; i < stars; i++) {
            double ox = (this.random.nextDouble() - 0.5) * 0.35;
            double oy = (this.random.nextDouble() - 0.5) * 0.35;
            double oz = (this.random.nextDouble() - 0.5) * 0.35;
            this.level().addParticle(ParticleTypes.END_ROD, center.x + ox, center.y + oy, center.z + oz,
                    ox * 0.16, oy * 0.16, oz * 0.16);
        }
    }

    private static Vec3 computeHandPos(Entity owner) {
        Vec3 look = owner.getLookAngle();
        if (look.lengthSqr() < 1.0E-6) {
            look = Vec3.directionFromRotation(owner.getXRot(), owner.getYRot());
        } else {
            look = look.normalize();
        }
        return RadiantLanceAbility.computeCasterHandOrigin(owner.getEyePosition(), look);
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
