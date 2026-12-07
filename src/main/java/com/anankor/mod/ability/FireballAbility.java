package com.anankor.mod.ability;

import com.anankor.mod.anankor;
import com.anankor.mod.flux.FluxApi;
import com.anankor.mod.flux.FluxUsageContext;
import com.anankor.mod.nature.Nature;
import com.anankor.mod.nature.NatureAttachments;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Authoritative server-side logic for the Fire Nature Fireball ability.
 */
@EventBusSubscriber(modid = anankor.MODID)
public final class FireballAbility {
    public static final Identifier FLUX_SOURCE_ID = Identifier.fromNamespaceAndPath(anankor.MODID, "fireball");
    public static final float FLUX_COST = 15.0F;
    public static final FluxUsageContext FLUX_USAGE_CONTEXT =
            FluxUsageContext.abilityActivation(FLUX_SOURCE_ID, FLUX_COST);
    public static final int COOLDOWN_TICKS = 40;
    private static final double SPAWN_FORWARD_OFFSET = 0.85;

    private static final Map<UUID, Integer> COOLDOWN_UNTIL_TICK = new HashMap<>();

    private FireballAbility() {
    }

    /**
     * Validates Nature, server-side cooldown, and available Flux before consuming Flux
     * and launching a Fireball along the player's authoritative look vector.
     */
    public static void tryActivate(ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator() || !(player.level() instanceof ServerLevel serverLevel)) {
            return;
        }

        Nature assignedNature = player.getData(NatureAttachments.PLAYER_NATURE).primaryNature().orElse(null);
        if (assignedNature != Nature.FIRE) {
            return;
        }

        int currentTick = serverLevel.getServer().getTickCount();
        int cooldownUntil = COOLDOWN_UNTIL_TICK.getOrDefault(player.getUUID(), Integer.MIN_VALUE);
        if (currentTick < cooldownUntil) {
            return;
        }

        if (!FluxApi.canAfford(player, FLUX_USAGE_CONTEXT)) {
            return;
        }

        if (!FluxApi.consumeFlux(player, FLUX_USAGE_CONTEXT).succeeded()) {
            return;
        }

        COOLDOWN_UNTIL_TICK.put(player.getUUID(), currentTick + COOLDOWN_TICKS);

        Vec3 look = player.getLookAngle();
        if (look.lengthSqr() < 1.0E-6) {
            look = Vec3.directionFromRotation(player.getXRot(), player.getYRot());
        } else {
            look = look.normalize();
        }

        FireballEntity fireball = new FireballEntity(serverLevel, player);
        Vec3 eyePos = player.getEyePosition();
        Vec3 spawnTarget = eyePos.add(look.scale(SPAWN_FORWARD_OFFSET));
        BlockHitResult wallCheck = serverLevel.clip(new ClipContext(
                eyePos, spawnTarget, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        Vec3 spawnCenter;
        if (wallCheck.getType() != HitResult.Type.MISS) {
            double hitDist = eyePos.distanceTo(wallCheck.getLocation());
            spawnCenter = eyePos.add(look.scale(Math.max(0.1, hitDist - 0.25)));
        } else {
            spawnCenter = spawnTarget;
        }
        fireball.setPos(spawnCenter.x, spawnCenter.y - fireball.getBbHeight() * 0.5, spawnCenter.z);
        fireball.shoot(look.x, look.y, look.z, FireballEntity.TRAVEL_SPEED, 0.0F);
        serverLevel.addFreshEntity(fireball);

        serverLevel.playSound(
                null,
                player.getX(),
                player.getY(),
                player.getZ(),
                SoundEvents.BLAZE_SHOOT,
                SoundSource.PLAYERS,
                0.85F,
                1.0F + (serverLevel.getRandom().nextFloat() - 0.5F) * 0.15F
        );
    }

    public static int getRemainingCooldownTicks(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel serverLevel)) {
            return 0;
        }
        int currentTick = serverLevel.getServer().getTickCount();
        int cooldownUntil = COOLDOWN_UNTIL_TICK.getOrDefault(player.getUUID(), Integer.MIN_VALUE);
        return Math.max(0, cooldownUntil - currentTick);
    }

    public static void clearCooldown(ServerPlayer player) {
        COOLDOWN_UNTIL_TICK.remove(player.getUUID());
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        COOLDOWN_UNTIL_TICK.clear();
    }
}
