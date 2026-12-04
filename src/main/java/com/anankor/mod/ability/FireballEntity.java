package com.anankor.mod.ability;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;

/**
 * Authoritative Fire Nature fireball projectile.
 * Travels forward at consistent speed without destroying blocks or igniting terrain.
 */
public class FireballEntity extends Projectile {
    public static final float IMPACT_DAMAGE = 6.0F;
    public static final int BURN_TICKS = 60;
    public static final float TRAVEL_SPEED = 1.25F;
    private static final int MAX_LIFETIME_TICKS = 100;

    private int age;

    public FireballEntity(EntityType<? extends FireballEntity> type, Level level) {
        super(type, level);
    }

    public FireballEntity(Level level, LivingEntity owner) {
        this(AbilityEntities.FIREBALL.get(), level);
        this.setOwner(owner);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("Age", this.age);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.age = input.getIntOr("Age", 0);
    }

    @Override
    public void tick() {
        super.tick();

        if (!this.level().isClientSide()) {
            this.age++;
            if (this.age >= MAX_LIFETIME_TICKS || !this.level().hasChunkAt(this.blockPosition())) {
                this.discard();
                return;
            }
        }

        HitResult hitResult = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity, ClipContext.Block.COLLIDER);
        boolean impacted = hitResult.getType() != HitResult.Type.MISS;
        if (impacted && !this.level().isClientSide()) {
            impacted = !EventHooks.onProjectileImpact(this, hitResult);
        }

        Vec3 nextPosition = impacted ? hitResult.getLocation() : this.position().add(this.getDeltaMovement());
        ProjectileUtil.rotateTowardsMovement(this, 1.0F);
        this.setPos(nextPosition);
        this.applyEffectsFromBlocks();

        if (impacted && this.isAlive()) {
            if (!this.level().isClientSide()) {
                this.hitTargetOrDeflectSelf(hitResult);
            }
            return;
        }

        if (this.level().isClientSide()) {
            this.spawnTrailParticles();
        }
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        if (!super.canHitEntity(entity) || entity.noPhysics) {
            return false;
        }
        Entity owner = this.getOwner();
        return owner == null || (!entity.equals(owner) && !owner.isPassengerOfSameVehicle(entity));
    }

    @Override
    protected void onHitEntity(EntityHitResult hitResult) {
        super.onHitEntity(hitResult);
        if (!(this.level() instanceof ServerLevel serverLevel)) {
            return;
        }

        Entity target = hitResult.getEntity();
        Entity owner = this.getOwner();
        if (owner != null && target.equals(owner)) {
            return;
        }

        int previousFireTicks = target.getRemainingFireTicks();
        target.igniteForTicks(BURN_TICKS);

        DamageSource damageSource = this.damageSources().source(
                owner != null ? DamageTypes.FIREBALL : DamageTypes.UNATTRIBUTED_FIREBALL,
                this,
                owner
        );
        if (!target.hurtServer(serverLevel, damageSource, IMPACT_DAMAGE)) {
            target.setRemainingFireTicks(previousFireTicks);
        } else {
            EnchantmentHelper.doPostAttackEffects(serverLevel, target, damageSource);
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult hitResult) {
        // Deliberately do not ignite blocks or place fire on block impact.
    }

    @Override
    protected void onHit(HitResult hitResult) {
        super.onHit(hitResult);
        if (this.level() instanceof ServerLevel serverLevel) {
            Vec3 pos = hitResult.getLocation();
            serverLevel.sendParticles(ParticleTypes.FLAME, pos.x, pos.y, pos.z, 18, 0.2, 0.2, 0.2, 0.08);
            serverLevel.sendParticles(ParticleTypes.LAVA, pos.x, pos.y, pos.z, 6, 0.14, 0.14, 0.14, 0.05);
            serverLevel.sendParticles(ParticleTypes.SMALL_FLAME, pos.x, pos.y, pos.z, 12, 0.24, 0.24, 0.24, 0.10);
            serverLevel.playSound(null, pos.x, pos.y, pos.z, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.9F, 0.95F);
            this.discard();
        }
    }

    private void spawnTrailParticles() {
        Vec3 movement = this.getDeltaMovement();
        double cx = this.getX() - movement.x * 0.25;
        double cy = this.getY() + this.getBbHeight() * 0.5 - movement.y * 0.25;
        double cz = this.getZ() - movement.z * 0.25;

        this.level().addParticle(
                ParticleTypes.FLAME,
                cx + (this.random.nextDouble() - 0.5) * 0.12,
                cy + (this.random.nextDouble() - 0.5) * 0.12,
                cz + (this.random.nextDouble() - 0.5) * 0.12,
                0.0,
                0.005,
                0.0
        );
        if (this.random.nextInt(2) == 0) {
            this.level().addParticle(
                    ParticleTypes.SMALL_FLAME,
                    cx + (this.random.nextDouble() - 0.5) * 0.16,
                    cy + (this.random.nextDouble() - 0.5) * 0.16,
                    cz + (this.random.nextDouble() - 0.5) * 0.16,
                    0.0,
                    0.0,
                    0.0
            );
        }
        if (this.random.nextInt(3) == 0) {
            this.level().addParticle(
                    ParticleTypes.SMOKE,
                    cx,
                    cy,
                    cz,
                    0.0,
                    0.01,
                    0.0
            );
        }
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        double size = this.getBoundingBox().getSize() * 4.0;
        if (Double.isNaN(size)) {
            size = 4.0;
        }
        size *= 64.0;
        return distance < size * size;
    }

    @Override
    public boolean isOnFire() {
        return false;
    }
}
