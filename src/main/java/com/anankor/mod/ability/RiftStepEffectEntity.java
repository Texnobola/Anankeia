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

import java.util.function.DoubleSupplier;

/**
 * Temporary visual-only GeckoLib entity for Rift Step's departure and arrival spatial rifts.
 * Styled strictly in Astral Silver-Blue, Deep Indigo, Cold Cyan, Astral White, and Muted Violet.
 * Has no collision, damage, or gameplay authority.
 */
public class RiftStepEffectEntity extends Entity implements GeoEntity {
    public static final int MAX_LIFETIME_TICKS = 20;

    private static final RawAnimation DEPARTURE_ANIM =
            RawAnimation.begin().thenPlay("animation.rift_step_effect.departure");
    private static final RawAnimation ARRIVAL_ANIM =
            RawAnimation.begin().thenPlay("animation.rift_step_effect.arrival");

    private static final EntityDataAccessor<Boolean> DATA_ARRIVAL =
            SynchedEntityData.defineId(RiftStepEffectEntity.class, EntityDataSerializers.BOOLEAN);

    // Strict Astral Rift palette (no green, lime, or generic bright purple portal colors)
    private static final DustParticleOptions SILVER_BLUE_DUST = new DustParticleOptions(0xA9CDEB, 1.05F);
    private static final DustParticleOptions DEEP_INDIGO_DUST = new DustParticleOptions(0x24265E, 1.15F);
    private static final DustParticleOptions COLD_CYAN_DUST = new DustParticleOptions(0x72D7EE, 0.90F);
    private static final DustParticleOptions ASTRAL_WHITE_DUST = new DustParticleOptions(0xE8F2FA, 0.85F);
    private static final DustParticleOptions MUTED_VIOLET_DUST = new DustParticleOptions(0x7776C8, 0.90F);

    private static DoubleSupplier particleScaleSupplier = () -> 1.0;

    private final AnimatableInstanceCache animatableCache = GeckoLibUtil.createInstanceCache(this);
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

    private int scaledCount(int baseCount) {
        double scale = particleScaleSupplier.getAsDouble();
        if (scale <= 0.0) {
            return 0;
        }
        return Math.max(1, (int) Math.round(baseCount * scale));
    }

    private void handleParticleKeyframe(KeyFrameEvent<RiftStepEffectEntity, ParticleKeyframeData> event) {
        if (!this.level().isClientSide()) {
            return;
        }

        String effect = event.keyframeData().getEffect();
        Vec3 center = this.position().add(0.0, 1.18, 0.0);

        switch (effect) {
            case "depart_gather" -> {
                int ringCount = this.scaledCount(12);
                for (int i = 0; i < ringCount; i++) {
                    double theta = (Math.PI * 2.0 * i) / Math.max(1, ringCount);
                    double radius = 1.05 + this.random.nextDouble() * 0.25;
                    double ox = Math.cos(theta) * radius;
                    double oy = (this.random.nextDouble() - 0.5) * 1.6;
                    double oz = Math.sin(theta) * radius;
                    DustParticleOptions dust = (i % 3 == 0) ? COLD_CYAN_DUST : SILVER_BLUE_DUST;
                    this.level().addParticle(dust, center.x + ox, center.y + oy, center.z + oz, -ox * 0.14, -oy * 0.10, -oz * 0.14);
                }
                int starCount = this.scaledCount(4);
                for (int i = 0; i < starCount; i++) {
                    double ox = (this.random.nextDouble() - 0.5) * 1.4;
                    double oy = (this.random.nextDouble() - 0.5) * 1.8;
                    double oz = (this.random.nextDouble() - 0.5) * 1.4;
                    this.level().addParticle(ParticleTypes.END_ROD, center.x + ox, center.y + oy, center.z + oz, -ox * 0.12, -oy * 0.12, -oz * 0.12);
                }
            }
            case "depart_stream" -> {
                int streakCount = this.scaledCount(10);
                for (int i = 0; i < streakCount; i++) {
                    double ox = (this.random.nextDouble() - 0.5) * 1.3;
                    double oy = (this.random.nextDouble() - 0.5) * 1.7;
                    double oz = (this.random.nextDouble() - 0.5) * 1.3;
                    DustParticleOptions dust = switch (i % 3) {
                        case 0 -> COLD_CYAN_DUST;
                        case 1 -> DEEP_INDIGO_DUST;
                        default -> MUTED_VIOLET_DUST;
                    };
                    this.level().addParticle(dust, center.x + ox, center.y + oy, center.z + oz, -ox * 0.18, -oy * 0.14, -oz * 0.18);
                }
            }
            case "depart_collapse" -> {
                int pinchCount = this.scaledCount(8);
                for (int i = 0; i < pinchCount; i++) {
                    double ox = (this.random.nextDouble() - 0.5) * 0.45;
                    double oy = (this.random.nextDouble() - 0.5) * 1.1;
                    double oz = (this.random.nextDouble() - 0.5) * 0.45;
                    this.level().addParticle(i % 2 == 0 ? ASTRAL_WHITE_DUST : DEEP_INDIGO_DUST, center.x + ox, center.y + oy, center.z + oz, 0.0, 0.01, 0.0);
                }
            }
            case "arrive_slit" -> {
                int slitCount = this.scaledCount(8);
                for (int i = 0; i < slitCount; i++) {
                    double oy = -0.9 + (1.8 * i) / Math.max(1, slitCount - 1);
                    this.level().addParticle(i % 2 == 0 ? DEEP_INDIGO_DUST : ASTRAL_WHITE_DUST, center.x, center.y + oy, center.z, 0.0, 0.01, 0.0);
                }
            }
            case "arrive_burst" -> {
                int burstCount = this.scaledCount(14);
                for (int i = 0; i < burstCount; i++) {
                    double theta = (Math.PI * 2.0 * i) / Math.max(1, burstCount);
                    double speed = 0.09 + this.random.nextDouble() * 0.09;
                    double dy = (this.random.nextDouble() - 0.5) * 1.1;
                    DustParticleOptions dust = switch (i % 4) {
                        case 0 -> SILVER_BLUE_DUST;
                        case 1 -> COLD_CYAN_DUST;
                        case 2 -> ASTRAL_WHITE_DUST;
                        default -> DEEP_INDIGO_DUST;
                    };
                    this.level().addParticle(dust, center.x, center.y + dy * 0.4, center.z, Math.cos(theta) * speed, dy * 0.05, Math.sin(theta) * speed);
                }
            }
            case "arrive_starfield" -> {
                int glintCount = this.scaledCount(6);
                for (int i = 0; i < glintCount; i++) {
                    double ox = (this.random.nextDouble() - 0.5) * 1.5;
                    double oy = (this.random.nextDouble() - 0.5) * 1.8;
                    double oz = (this.random.nextDouble() - 0.5) * 1.5;
                    this.level().addParticle(ParticleTypes.END_ROD, center.x + ox, center.y + oy, center.z + oz, ox * 0.06, oy * 0.03, oz * 0.06);
                    this.level().addParticle(i % 2 == 0 ? SILVER_BLUE_DUST : MUTED_VIOLET_DUST, center.x + ox, center.y + oy, center.z + oz, 0.0, 0.01, 0.0);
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
        Vec3 pos = this.position().add(0.0, 1.1, 0.0);
        float jitter = (this.random.nextFloat() - 0.5F) * 0.08F;
        switch (sound) {
            case "depart_open" -> {
                this.level().playLocalSound(
                        pos.x, pos.y, pos.z,
                        SoundEvents.CHORUS_FRUIT_TELEPORT, SoundSource.PLAYERS, 0.55F, 1.25F + jitter, false
                );
                this.level().playLocalSound(
                        pos.x, pos.y, pos.z,
                        SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.45F, 1.10F + jitter, false
                );
            }
            case "depart_fold" -> this.level().playLocalSound(
                    pos.x, pos.y, pos.z,
                    SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 0.40F, 1.45F + jitter, false
            );
            case "arrive_tear" -> {
                this.level().playLocalSound(
                        pos.x, pos.y, pos.z,
                        SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.45F, 1.45F + jitter, false
                );
                this.level().playLocalSound(
                        pos.x, pos.y, pos.z,
                        SoundEvents.CHORUS_FRUIT_TELEPORT, SoundSource.PLAYERS, 0.45F, 1.55F + jitter, false
                );
            }
            case "arrive_resonate" -> {
                this.level().playLocalSound(
                        pos.x, pos.y, pos.z,
                        SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.50F, 1.35F + jitter, false
                );
                this.level().playLocalSound(
                        pos.x, pos.y, pos.z,
                        SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.35F, 0.90F + jitter, false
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
