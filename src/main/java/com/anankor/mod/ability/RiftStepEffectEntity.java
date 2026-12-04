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
 * Temporary visual-only GeckoLib entity for Rift Step's departure and arrival spatial rifts.
 * Styled with an Astral Silver-Blue and Deep Indigo palette; has no collision or gameplay authority.
 */
public class RiftStepEffectEntity extends Entity implements GeoEntity {
    public static final int MAX_LIFETIME_TICKS = 11;

    private static final RawAnimation DEPARTURE_ANIM =
            RawAnimation.begin().thenPlay("animation.rift_step_effect.departure");
    private static final RawAnimation ARRIVAL_ANIM =
            RawAnimation.begin().thenPlay("animation.rift_step_effect.arrival");

    private static final EntityDataAccessor<Boolean> DATA_ARRIVAL =
            SynchedEntityData.defineId(RiftStepEffectEntity.class, EntityDataSerializers.BOOLEAN);

    // Strict Astral Silver-Blue / Deep Indigo / Cold Cyan / Astral White / Muted Violet palette
    private static final DustParticleOptions SILVER_BLUE_DUST = new DustParticleOptions(0xA9CDEB, 1.0F);
    private static final DustParticleOptions DEEP_INDIGO_DUST = new DustParticleOptions(0x24265E, 1.1F);
    private static final DustParticleOptions COLD_CYAN_DUST = new DustParticleOptions(0x72D7EE, 0.9F);
    private static final DustParticleOptions ASTRAL_WHITE_DUST = new DustParticleOptions(0xE8F2FA, 0.85F);
    private static final DustParticleOptions MUTED_VIOLET_DUST = new DustParticleOptions(0x7776C8, 0.85F);

    private final AnimatableInstanceCache animatableCache = GeckoLibUtil.createInstanceCache(this);
    private int age;

    public RiftStepEffectEntity(EntityType<? extends RiftStepEffectEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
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
        }
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<RiftStepEffectEntity>(
                "rift_controller",
                0,
                test -> test.setAndContinue(this.isArrival() ? ARRIVAL_ANIM : DEPARTURE_ANIM)
        )
                .setParticleKeyframeHandler(this::handleParticleKeyframe)
                .setSoundKeyframeHandler(this::handleSoundKeyframe));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.animatableCache;
    }

    private void handleParticleKeyframe(KeyFrameEvent<RiftStepEffectEntity, ParticleKeyframeData> event) {
        if (!this.level().isClientSide()) {
            return;
        }

        String effect = event.keyframeData().getEffect();
        Vec3 center = this.position().add(0.0, 1.05, 0.0);

        switch (effect) {
            case "depart_inward" -> {
                for (int i = 0; i < 14; i++) {
                    double theta = this.random.nextDouble() * Math.PI * 2.0;
                    double dy = (this.random.nextDouble() - 0.5) * 1.4;
                    double radius = 0.85 + this.random.nextDouble() * 0.45;
                    double ox = Math.cos(theta) * radius;
                    double oz = Math.sin(theta) * radius;
                    DustParticleOptions dust = switch (i % 4) {
                        case 0 -> SILVER_BLUE_DUST;
                        case 1 -> COLD_CYAN_DUST;
                        case 2 -> MUTED_VIOLET_DUST;
                        default -> ASTRAL_WHITE_DUST;
                    };
                    this.level().addParticle(dust, center.x + ox, center.y + dy, center.z + oz, -ox * 0.16, -dy * 0.12, -oz * 0.16);
                }
                for (int i = 0; i < 5; i++) {
                    double ox = (this.random.nextDouble() - 0.5) * 1.1;
                    double oy = (this.random.nextDouble() - 0.5) * 1.1;
                    double oz = (this.random.nextDouble() - 0.5) * 1.1;
                    this.level().addParticle(ParticleTypes.END_ROD, center.x + ox, center.y + oy, center.z + oz, -ox * 0.14, -oy * 0.14, -oz * 0.14);
                }
            }
            case "depart_pinch" -> {
                for (int i = 0; i < 10; i++) {
                    double ox = (this.random.nextDouble() - 0.5) * 0.45;
                    double oy = (this.random.nextDouble() - 0.5) * 0.9;
                    double oz = (this.random.nextDouble() - 0.5) * 0.45;
                    this.level().addParticle(i % 2 == 0 ? DEEP_INDIGO_DUST : ASTRAL_WHITE_DUST, center.x + ox, center.y + oy, center.z + oz, 0.0, 0.01, 0.0);
                }
            }
            case "arrive_burst" -> {
                for (int i = 0; i < 16; i++) {
                    double theta = (Math.PI * 2.0 * i) / 16.0 + this.random.nextDouble() * 0.25;
                    double speed = 0.08 + this.random.nextDouble() * 0.12;
                    double dy = (this.random.nextDouble() - 0.5) * 0.8;
                    DustParticleOptions dust = switch (i % 5) {
                        case 0 -> SILVER_BLUE_DUST;
                        case 1 -> COLD_CYAN_DUST;
                        case 2 -> ASTRAL_WHITE_DUST;
                        case 3 -> DEEP_INDIGO_DUST;
                        default -> MUTED_VIOLET_DUST;
                    };
                    this.level().addParticle(dust, center.x, center.y + dy * 0.4, center.z, Math.cos(theta) * speed, dy * 0.06, Math.sin(theta) * speed);
                }
            }
            case "arrive_starfield" -> {
                for (int i = 0; i < 8; i++) {
                    double ox = (this.random.nextDouble() - 0.5) * 0.9;
                    double oy = (this.random.nextDouble() - 0.5) * 1.2;
                    double oz = (this.random.nextDouble() - 0.5) * 0.9;
                    this.level().addParticle(ParticleTypes.END_ROD, center.x + ox, center.y + oy, center.z + oz, ox * 0.07, oy * 0.04, oz * 0.07);
                    this.level().addParticle(i % 2 == 0 ? SILVER_BLUE_DUST : COLD_CYAN_DUST, center.x + ox * 1.1, center.y + oy * 0.9, center.z + oz * 1.1, 0.0, 0.01, 0.0);
                }
            }
            default -> {
            }
        }
    }

    private void handleSoundKeyframe(KeyFrameEvent<RiftStepEffectEntity, SoundKeyframeData> event) {
        if (!this.level().isClientSide()) {
            return;
        }

        String sound = event.keyframeData().getSound();
        Vec3 pos = this.position().add(0.0, 1.0, 0.0);
        float jitter = (this.random.nextFloat() - 0.5F) * 0.08F;
        switch (sound) {
            case "depart_rift" -> {
                this.level().playLocalSound(
                        pos.x, pos.y, pos.z,
                        SoundEvents.CHORUS_FRUIT_TELEPORT, SoundSource.PLAYERS, 0.6F, 1.35F + jitter, false
                );
                this.level().playLocalSound(
                        pos.x, pos.y, pos.z,
                        SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.5F, 1.25F + jitter, false
                );
            }
            case "arrive_rift" -> {
                this.level().playLocalSound(
                        pos.x, pos.y, pos.z,
                        SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.45F, 1.45F + jitter, false
                );
                this.level().playLocalSound(
                        pos.x, pos.y, pos.z,
                        SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.55F, 1.4F + jitter, false
                );
            }
            case "arrive_close" -> this.level().playLocalSound(
                    pos.x, pos.y, pos.z,
                    SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.35F, 0.95F + jitter, false
            );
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
