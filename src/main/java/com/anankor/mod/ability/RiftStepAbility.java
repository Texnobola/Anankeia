package com.anankor.mod.ability;

import com.anankor.mod.anankor;
import com.anankor.mod.flux.FluxApi;
import com.anankor.mod.flux.FluxUsageContext;
import com.anankor.mod.nature.Nature;
import com.anankor.mod.nature.NatureAttachments;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Authoritative server-side implementation of the Space Nature Rift Step spatial mobility ability.
 */
@EventBusSubscriber(modid = anankor.MODID)
public final class RiftStepAbility {
    public static final Identifier FLUX_SOURCE_ID = Identifier.fromNamespaceAndPath(anankor.MODID, "rift_step");
    public static final float FLUX_COST = 20.0F;
    public static final FluxUsageContext FLUX_USAGE_CONTEXT =
            FluxUsageContext.abilityActivation(FLUX_SOURCE_ID, FLUX_COST);
    public static final int COOLDOWN_TICKS = 100;
    public static final double MAX_TELEPORT_DISTANCE = 6.0;

    private static final double MIN_TELEPORT_DISTANCE = 0.6;
    private static final double SEARCH_STEP = 0.25;
    private static final double MAX_SLIGHT_STEP_UP = 0.55;

    private static final Map<UUID, Integer> COOLDOWN_UNTIL_TICK = new HashMap<>();

    private RiftStepAbility() {
    }

    /**
     * Validates player state, SPACE Nature, cooldown, Flux, and destination safety server-side.
     * Consumes Flux and starts cooldown only once a safe destination is confirmed.
     */
    public static void tryActivate(ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator() || !(player.level() instanceof ServerLevel serverLevel)) {
            return;
        }

        Nature assignedNature = player.getData(NatureAttachments.PLAYER_NATURE).primaryNature().orElse(null);
        if (assignedNature != Nature.SPACE) {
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

        Vec3 look = player.getLookAngle();
        if (look.lengthSqr() < 1.0E-6) {
            look = Vec3.directionFromRotation(player.getXRot(), player.getYRot());
        } else {
            look = look.normalize();
        }

        Vec3 startPos = player.position();
        Vec3 safeDestination = findSafeDestination(serverLevel, player, startPos, look);
        if (safeDestination == null) {
            return;
        }

        if (!FluxApi.consumeFlux(player, FLUX_USAGE_CONTEXT).succeeded()) {
            return;
        }

        COOLDOWN_UNTIL_TICK.put(player.getUUID(), currentTick + COOLDOWN_TICKS);

        float yaw = player.getYRot();
        RiftStepEffectEntity.spawn(serverLevel, startPos, yaw, false);

        if (player.isPassenger()) {
            player.stopRiding();
        }
        if (player.isSleeping()) {
            player.stopSleepInBed(true, true);
        }

        player.teleportTo(safeDestination.x, safeDestination.y, safeDestination.z);

        RiftStepEffectEntity.spawn(serverLevel, safeDestination, yaw, true);
    }

    private static @Nullable Vec3 findSafeDestination(
            ServerLevel level,
            ServerPlayer player,
            Vec3 startPos,
            Vec3 forward
    ) {
        Vec3 eyePos = player.getEyePosition();
        Vec3 chestPos = startPos.add(0.0, player.getBbHeight() * 0.45, 0.0);

        double maxClearDist = MAX_TELEPORT_DISTANCE;
        BlockHitResult eyeHit = level.clip(new ClipContext(
                eyePos, eyePos.add(forward.scale(MAX_TELEPORT_DISTANCE)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player
        ));
        if (eyeHit.getType() != HitResult.Type.MISS) {
            maxClearDist = Math.min(maxClearDist, Math.max(0.0, eyePos.distanceTo(eyeHit.getLocation()) - 0.15));
        }

        BlockHitResult chestHit = level.clip(new ClipContext(
                chestPos, chestPos.add(forward.scale(MAX_TELEPORT_DISTANCE)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player
        ));
        if (chestHit.getType() != HitResult.Type.MISS) {
            maxClearDist = Math.min(maxClearDist, Math.max(0.0, chestPos.distanceTo(chestHit.getLocation()) - 0.15));
        }

        for (double d = maxClearDist; d >= MIN_TELEPORT_DISTANCE; d -= SEARCH_STEP) {
            Vec3 candidate = startPos.add(forward.scale(d));
            if (isSafePosition(level, player, startPos, candidate)) {
                return candidate;
            }

            // Allow slight step-up onto slabs/stairs when grazing terrain without climbing solid walls
            Vec3 steppedUp = candidate.add(0.0, MAX_SLIGHT_STEP_UP, 0.0);
            if (isSafePosition(level, player, startPos, steppedUp)) {
                return steppedUp;
            }
        }

        return null;
    }

    private static boolean isSafePosition(ServerLevel level, ServerPlayer player, Vec3 startPos, Vec3 candidateFeet) {
        AABB candidateBox = player.getBoundingBox().move(candidateFeet.subtract(startPos));

        if (candidateBox.minY < level.getMinY() || candidateBox.maxY > level.getMaxY()) {
            return false;
        }
        if (!level.getWorldBorder().isWithinBounds(candidateBox)) {
            return false;
        }
        if (!level.noCollision(player, candidateBox)) {
            return false;
        }

        Vec3 startMid = startPos.add(0.0, player.getBbHeight() * 0.5, 0.0);
        Vec3 destMid = candidateFeet.add(0.0, player.getBbHeight() * 0.5, 0.0);
        BlockHitResult pathCheck = level.clip(new ClipContext(
                startMid, destMid, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player
        ));
        return pathCheck.getType() == HitResult.Type.MISS;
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
