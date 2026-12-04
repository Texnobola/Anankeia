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
import net.minecraft.core.particles.BlockParticleOption;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Temporary visual-only GeckoLib entity representing Stone Guard's orbiting slate/stone plates.
 * Follows its owner with no collision or gameplay authority and shatters when protection expires.
 */
public class StoneGuardEffectEntity extends Entity implements GeoEntity {
    public static final int SHATTER_DURATION_TICKS = 8;
    private static final int FLASH_DURATION_TICKS = 6;
    private static final int MAX_SAFETY_TICKS = StoneGuardAbility.DURATION_TICKS + SHATTER_DURATION_TICKS + 10;

    private static final String MAIN_CONTROLLER = "main_controller";
    private static final String HIT_CONTROLLER = "hit_controller";

    private static final RawAnimation FORM_AND_IDLE = RawAnimation.begin()
            .thenPlay("animation.stone_guard_effect.form")
            .thenLoop("animation.stone_guard_effect.idle");
    private static final RawAnimation SHATTER_ANIM = RawAnimation.begin()
            .thenPlay("animation.stone_guard_effect.shatter");
    private static final RawAnimation HIT_ANIM = RawAnimation.begin()
            .thenPlay("animation.stone_guard_effect.hit");

    private static final EntityDataAccessor<Integer> DATA_OWNER_ID =
            SynchedEntityData.defineId(StoneGuardEffectEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_SHATTERING =
            SynchedEntityData.defineId(StoneGuardEffectEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_FLASH_TICKS =
            SynchedEntityData.defineId(StoneGuardEffectEntity.class, EntityDataSerializers.INT);

    private static final BlockParticleOption DEEPSLATE_PARTICLE =
            new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DEEPSLATE.defaultBlockState());
    private static final BlockParticleOption STONE_PARTICLE =
            new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState());
    private static final DustParticleOptions GOLD_VEIN_SPARK = new DustParticleOptions(0xF5C242, 0.9F);

    private final AnimatableInstanceCache animatableCache = GeckoLibUtil.createInstanceCache(this);
    private int age;
    private int shatterTicks;

    public StoneGuardEffectEntity(EntityType<? extends StoneGuardEffectEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public static StoneGuardEffectEntity spawnForOwner(ServerLevel serverLevel, ServerPlayer owner) {
        StoneGuardEffectEntity effect = new StoneGuardEffectEntity(AbilityEntities.STONE_GUARD_EFFECT.get(), serverLevel);
        effect.entityData.set(DATA_OWNER_ID, owner.getId());
        effect.entityData.set(DATA_SHATTERING, false);
        effect.entityData.set(DATA_FLASH_TICKS, 0);
        effect.snapTo(owner.getX(), owner.getY(), owner.getZ(), 0.0F, 0.0F);
        serverLevel.addFreshEntity(effect);
        return effect;
    }

    public void beginShatter() {
        if (!this.entityData.get(DATA_SHATTERING)) {
            this.entityData.set(DATA_SHATTERING, true);
            this.shatterTicks = 0;
        }
    }

    public void triggerDefensiveImpactFlash() {
        this.entityData.set(DATA_FLASH_TICKS, FLASH_DURATION_TICKS);
        this.triggerAnim(HIT_CONTROLLER, "hit");
    }

    public float getFlashIntensity() {
        int remaining = this.entityData.get(DATA_FLASH_TICKS);
        return remaining <= 0 ? 0.0F : Math.min(1.0F, (float) remaining / FLASH_DURATION_TICKS);
    }

    public boolean isShattering() {
        return this.entityData.get(DATA_SHATTERING);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_OWNER_ID, -1);
        builder.define(DATA_SHATTERING, false);
        builder.define(DATA_FLASH_TICKS, 0);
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

            int flash = this.entityData.get(DATA_FLASH_TICKS);
            if (flash > 0) {
                this.entityData.set(DATA_FLASH_TICKS, flash - 1);
            }

            if (owner == null || !owner.isAlive() || owner.isRemoved() || owner.level() != this.level() || this.age >= MAX_SAFETY_TICKS) {
                this.discard();
                return;
            }

            if (this.isShattering()) {
                this.shatterTicks++;
                if (this.shatterTicks >= SHATTER_DURATION_TICKS) {
                    this.discard();
                    return;
                }
            }
        }

        if (owner != null && owner.isAlive()) {
            this.setPos(owner.getX(), owner.getY(), owner.getZ());
        }
    }

    private @Nullable Entity getOwnerEntity() {
        int ownerId = this.entityData.get(DATA_OWNER_ID);
        return ownerId >= 0 ? this.level().getEntity(ownerId) : null;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<StoneGuardEffectEntity>(
                MAIN_CONTROLLER,
                2,
                test -> test.setAndContinue(this.isShattering() ? SHATTER_ANIM : FORM_AND_IDLE)
        )
                .setParticleKeyframeHandler(this::handleParticleKeyframe)
                .setSoundKeyframeHandler(this::handleSoundKeyframe));

        controllers.add(new AnimationController<StoneGuardEffectEntity>(
                HIT_CONTROLLER,
                0,
                test -> com.geckolib.animation.object.PlayState.STOP
        )
                .additiveAnimations()
                .receiveTriggeredAnimations()
                .triggerableAnim("hit", HIT_ANIM)
                .setParticleKeyframeHandler(this::handleParticleKeyframe)
                .setSoundKeyframeHandler(this::handleSoundKeyframe));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.animatableCache;
    }

    private void handleParticleKeyframe(KeyFrameEvent<StoneGuardEffectEntity, ParticleKeyframeData> event) {
        if (!this.level().isClientSide()) {
            return;
        }

        String effect = event.keyframeData().getEffect();
        Vec3 center = this.position().add(0.0, 1.15, 0.0);

        switch (effect) {
            case "form_dust" -> {
                for (int i = 0; i < 10; i++) {
                    double angle = (Math.PI * 2.0 * i) / 10.0;
                    double rx = Math.cos(angle) * 0.9;
                    double rz = Math.sin(angle) * 0.9;
                    this.level().addParticle(DEEPSLATE_PARTICLE, this.getX() + rx, this.getY() + 0.15, this.getZ() + rz, 0.0, 0.10, 0.0);
                }
            }
            case "form_sparks" -> {
                for (int i = 0; i < 8; i++) {
                    double angle = (Math.PI * 2.0 * i) / 8.0;
                    double rx = Math.cos(angle) * 0.85;
                    double rz = Math.sin(angle) * 0.85;
                    this.level().addParticle(GOLD_VEIN_SPARK, center.x + rx, center.y + (this.random.nextDouble() - 0.5) * 0.4, center.z + rz, 0.0, 0.02, 0.0);
                }
            }
            case "hit_impact" -> {
                for (int i = 0; i < 10; i++) {
                    double angle = this.random.nextDouble() * Math.PI * 2.0;
                    double radius = 0.75 + this.random.nextDouble() * 0.25;
                    double px = center.x + Math.cos(angle) * radius;
                    double py = center.y + (this.random.nextDouble() - 0.5) * 0.6;
                    double pz = center.z + Math.sin(angle) * radius;
                    this.level().addParticle(i % 2 == 0 ? DEEPSLATE_PARTICLE : STONE_PARTICLE, px, py, pz, Math.cos(angle) * 0.08, 0.04, Math.sin(angle) * 0.08);
                    if (i % 2 == 0) {
                        this.level().addParticle(GOLD_VEIN_SPARK, px, py, pz, Math.cos(angle) * 0.05, 0.03, Math.sin(angle) * 0.05);
                    }
                }
            }
            case "shatter_debris" -> {
                for (int i = 0; i < 14; i++) {
                    double angle = (Math.PI * 2.0 * i) / 14.0;
                    double radius = 0.85 + this.random.nextDouble() * 0.2;
                    double px = center.x + Math.cos(angle) * radius;
                    double py = center.y + (this.random.nextDouble() - 0.5) * 0.6;
                    double pz = center.z + Math.sin(angle) * radius;
                    this.level().addParticle(i % 3 == 0 ? STONE_PARTICLE : DEEPSLATE_PARTICLE, px, py, pz, Math.cos(angle) * 0.14, 0.05, Math.sin(angle) * 0.14);
                    if (i % 3 == 0) {
                        this.level().addParticle(GOLD_VEIN_SPARK, px, py, pz, Math.cos(angle) * 0.06, 0.01, Math.sin(angle) * 0.06);
                    }
                }
            }
            default -> {
            }
        }
    }

    private void handleSoundKeyframe(KeyFrameEvent<StoneGuardEffectEntity, SoundKeyframeData> event) {
        if (!this.level().isClientSide()) {
            return;
        }

        String sound = event.keyframeData().getSound();
        Vec3 pos = this.position().add(0.0, 1.0, 0.0);
        float jitter = (this.random.nextFloat() - 0.5F) * 0.1F;
        switch (sound) {
            case "form_rumble" -> this.level().playLocalSound(
                    pos.x, pos.y, pos.z,
                    SoundEvents.DEEPSLATE_PLACE, SoundSource.PLAYERS, 0.85F, 0.75F + jitter, false
            );
            case "form_lock" -> this.level().playLocalSound(
                    pos.x, pos.y, pos.z,
                    SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.55F, 0.85F + jitter, false
            );
            case "hit_clang" -> {
                this.level().playLocalSound(
                        pos.x, pos.y, pos.z,
                        SoundEvents.DEEPSLATE_HIT, SoundSource.PLAYERS, 0.85F, 0.85F + jitter, false
                );
                this.level().playLocalSound(
                        pos.x, pos.y, pos.z,
                        SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.35F, 1.15F + jitter, false
                );
            }
            case "shatter" -> this.level().playLocalSound(
                    pos.x, pos.y, pos.z,
                    SoundEvents.DEEPSLATE_BREAK, SoundSource.PLAYERS, 0.85F, 0.8F + jitter, false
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
