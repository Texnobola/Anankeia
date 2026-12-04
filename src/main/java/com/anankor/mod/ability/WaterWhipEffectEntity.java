package com.anankor.mod.ability;

import com.geckolib.animatable.GeoEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.animation.state.KeyFrameEvent;
import com.geckolib.cache.animation.keyframeevent.ParticleKeyframeData;
import com.geckolib.cache.animation.keyframeevent.SoundKeyframeData;
import com.geckolib.util.GeckoLibUtil;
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

/**
 * Temporary visual-only GeckoLib entity representing the Water Whip 3D curved water ribbon.
 * Has no collision or gameplay impact and automatically removes itself once its animation finishes.
 */
public class WaterWhipEffectEntity extends Entity implements GeoEntity {
    public static final int MAX_LIFETIME_TICKS = 14;
    private static final RawAnimation LASH_ANIMATION =
            RawAnimation.begin().thenPlay("animation.water_whip_effect.lash");

    private static final EntityDataAccessor<Integer> DATA_OWNER_ID =
            SynchedEntityData.defineId(WaterWhipEffectEntity.class, EntityDataSerializers.INT);

    private static final DustParticleOptions CYAN_HIGHLIGHT_DUST = new DustParticleOptions(0x42E6FF, 1.0F);
    private static final DustParticleOptions FOAM_WHITE_DUST = new DustParticleOptions(0xE6FBFF, 0.9F);
    private static final DustParticleOptions SPLASH_AQUA_DUST = new DustParticleOptions(0x9EF5FF, 1.25F);

    private final AnimatableInstanceCache animatableCache = GeckoLibUtil.createInstanceCache(this);
    private int age;

    public WaterWhipEffectEntity(EntityType<? extends WaterWhipEffectEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public static WaterWhipEffectEntity spawnForCaster(ServerLevel serverLevel, ServerPlayer caster) {
        WaterWhipEffectEntity effect = new WaterWhipEffectEntity(AbilityEntities.WATER_WHIP_EFFECT.get(), serverLevel);
        float yaw = caster.getYRot();
        float pitch = caster.getXRot();
        effect.entityData.set(DATA_OWNER_ID, caster.getId());
        Vec3 anchor = computeMainHandAnchor(caster.getEyePosition(), yaw, pitch);
        effect.snapTo(anchor.x, anchor.y, anchor.z, yaw, pitch);
        serverLevel.addFreshEntity(effect);
        return effect;
    }

    private static Vec3 computeMainHandAnchor(Vec3 eyePos, float yawDegrees, float pitchDegrees) {
        Vec3 forward = Vec3.directionFromRotation(pitchDegrees, yawDegrees).normalize();
        Vec3 worldUp = new Vec3(0.0, 1.0, 0.0);
        Vec3 right = forward.cross(worldUp);
        if (right.lengthSqr() < 1.0E-5) {
            right = new Vec3(1.0, 0.0, 0.0);
        } else {
            right = right.normalize();
        }
        Vec3 up = right.cross(forward).normalize();
        return eyePos
                .add(right.scale(0.28))
                .add(up.scale(-0.24))
                .add(forward.scale(0.32));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_OWNER_ID, -1);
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

        Entity owner = this.getOwnerEntity();
        if (!this.level().isClientSide()) {
            this.age++;
            if (this.age >= MAX_LIFETIME_TICKS || owner == null || !owner.isAlive() || owner.isRemoved() || owner.level() != this.level()) {
                this.discard();
                return;
            }
        }

        if (owner != null && owner.isAlive()) {
            Vec3 anchor = computeMainHandAnchor(owner.getEyePosition(), this.getYRot(), this.getXRot());
            this.setPos(anchor.x, anchor.y, anchor.z);
        }
    }

    private @Nullable Entity getOwnerEntity() {
        int ownerId = this.entityData.get(DATA_OWNER_ID);
        return ownerId >= 0 ? this.level().getEntity(ownerId) : null;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<WaterWhipEffectEntity>(
                "whip_controller",
                0,
                test -> test.setAndContinue(LASH_ANIMATION)
        )
                .setParticleKeyframeHandler(this::handleParticleKeyframe)
                .setSoundKeyframeHandler(this::handleSoundKeyframe));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.animatableCache;
    }

    private void handleParticleKeyframe(KeyFrameEvent<WaterWhipEffectEntity, ParticleKeyframeData> event) {
        if (!this.level().isClientSide()) {
            return;
        }

        String effect = event.keyframeData().getEffect();
        Vec3 forward = Vec3.directionFromRotation(this.getXRot(), this.getYRot()).normalize();
        Vec3 worldUp = new Vec3(0.0, 1.0, 0.0);
        Vec3 right = forward.cross(worldUp);
        if (right.lengthSqr() < 1.0E-5) {
            right = new Vec3(1.0, 0.0, 0.0);
        } else {
            right = right.normalize();
        }
        Vec3 origin = this.position();

        switch (effect) {
            case "gather_droplets" -> {
                for (int i = 0; i < 6; i++) {
                    double ox = (this.random.nextDouble() - 0.5) * 0.35;
                    double oy = (this.random.nextDouble() - 0.5) * 0.35;
                    double oz = (this.random.nextDouble() - 0.5) * 0.35;
                    this.level().addParticle(ParticleTypes.FALLING_WATER, origin.x + ox, origin.y + oy, origin.z + oz, 0.0, -0.02, 0.0);
                }
                this.level().addParticle(CYAN_HIGHLIGHT_DUST, origin.x, origin.y, origin.z, 0.0, 0.02, 0.0);
            }
            case "lash_foam" -> {
                for (int i = 0; i < 10; i++) {
                    double dist = 0.8 + i * 0.34;
                    double arc = -0.35 + i * 0.05;
                    Vec3 p = origin.add(forward.scale(dist)).add(right.scale(arc * dist * 0.35));
                    this.level().addParticle(FOAM_WHITE_DUST, p.x, p.y, p.z, -right.x * 0.04, 0.02, -right.z * 0.04);
                    if (i % 2 == 0) {
                        this.level().addParticle(ParticleTypes.FALLING_WATER, p.x, p.y, p.z, 0.0, -0.04, 0.0);
                    }
                }
            }
            case "cyan_highlights" -> {
                for (int i = 0; i < 12; i++) {
                    double dist = 1.1 + i * 0.28;
                    Vec3 p = origin.add(forward.scale(dist)).add(right.scale((this.random.nextDouble() - 0.5) * 0.6));
                    this.level().addParticle(CYAN_HIGHLIGHT_DUST, p.x, p.y + (this.random.nextDouble() - 0.5) * 0.2, p.z, 0.0, 0.01, 0.0);
                    if (i % 3 == 0) {
                        this.level().addParticle(ParticleTypes.BUBBLE_POP, p.x, p.y, p.z, 0.0, 0.03, 0.0);
                    }
                }
            }
            case "secondary_splash" -> {
                for (int i = 0; i < 10; i++) {
                    double dist = 1.8 + this.random.nextDouble() * 2.4;
                    Vec3 p = origin.add(forward.scale(dist)).add(right.scale((this.random.nextDouble() - 0.5) * 1.1));
                    this.level().addParticle(ParticleTypes.SPLASH, p.x, p.y, p.z, right.x * 0.08, 0.06, right.z * 0.08);
                }
            }
            case "impact_splash" -> {
                Vec3 tipPos = origin.add(forward.scale(4.0)).add(right.scale(0.65));
                for (int i = 0; i < 18; i++) {
                    double vx = (this.random.nextDouble() - 0.5) * 0.22;
                    double vy = 0.04 + this.random.nextDouble() * 0.16;
                    double vz = (this.random.nextDouble() - 0.5) * 0.22;
                    this.level().addParticle(ParticleTypes.SPLASH, tipPos.x, tipPos.y, tipPos.z, vx, vy, vz);
                }
                for (int i = 0; i < 8; i++) {
                    double ox = (this.random.nextDouble() - 0.5) * 0.6;
                    double oy = (this.random.nextDouble() - 0.5) * 0.45;
                    double oz = (this.random.nextDouble() - 0.5) * 0.6;
                    this.level().addParticle(SPLASH_AQUA_DUST, tipPos.x + ox, tipPos.y + oy, tipPos.z + oz, 0.0, 0.02, 0.0);
                    this.level().addParticle(ParticleTypes.BUBBLE_POP, tipPos.x + ox * 0.7, tipPos.y + oy * 0.7, tipPos.z + oz * 0.7, 0.0, 0.03, 0.0);
                }
            }
            default -> {
            }
        }
    }

    private void handleSoundKeyframe(KeyFrameEvent<WaterWhipEffectEntity, SoundKeyframeData> event) {
        if (!this.level().isClientSide()) {
            return;
        }

        String sound = event.keyframeData().getSound();
        Vec3 pos = this.position();
        float jitter = (this.random.nextFloat() - 0.5F) * 0.1F;
        switch (sound) {
            case "gather" -> this.level().playLocalSound(
                    pos.x, pos.y, pos.z,
                    SoundEvents.PLAYER_SWIM, SoundSource.PLAYERS, 0.45F, 1.4F + jitter, false
            );
            case "lash" -> this.level().playLocalSound(
                    pos.x, pos.y, pos.z,
                    SoundEvents.TRIDENT_RIPTIDE_1.value(), SoundSource.PLAYERS, 0.85F, 1.35F + jitter, false
            );
            case "splash" -> {
                Vec3 forward = Vec3.directionFromRotation(this.getXRot(), this.getYRot()).normalize();
                Vec3 tip = pos.add(forward.scale(3.6));
                this.level().playLocalSound(
                        tip.x, tip.y, tip.z,
                        SoundEvents.PLAYER_SPLASH, SoundSource.PLAYERS, 0.75F, 1.2F + jitter, false
                );
            }
            default -> {
            }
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
