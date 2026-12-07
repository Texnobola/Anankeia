package com.anankor.mod.ability;

import com.anankor.mod.anankor;
import com.anankor.mod.flux.FluxApi;
import com.anankor.mod.flux.FluxUsageContext;
import com.anankor.mod.nature.Nature;
import com.anankor.mod.nature.NatureAttachments;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Authoritative server-side implementation of the Earth Nature Stone Guard defensive ability.
 */
@EventBusSubscriber(modid = anankor.MODID)
public final class StoneGuardAbility {
    public static final Identifier FLUX_SOURCE_ID = Identifier.fromNamespaceAndPath(anankor.MODID, "stone_guard");
    public static final float FLUX_COST = 16.0F;
    public static final FluxUsageContext FLUX_USAGE_CONTEXT =
            FluxUsageContext.abilityActivation(FLUX_SOURCE_ID, FLUX_COST);
    public static final int COOLDOWN_TICKS = 160;
    public static final int DURATION_TICKS = 60;
    public static final float DAMAGE_REDUCTION = 0.40F;

    private static final Map<UUID, Integer> COOLDOWN_UNTIL_TICK = new HashMap<>();
    private static final Map<UUID, Integer> ACTIVE_UNTIL_TICK = new HashMap<>();
    private static final Map<UUID, Integer> ACTIVE_EFFECT_ENTITY_IDS = new HashMap<>();

    private StoneGuardAbility() {
    }

    /**
     * Validates player state, EARTH Nature, cooldown, inactive guard, and Flux on the server
     * before consuming Flux, activating the 60-tick defense, and spawning the GeckoLib stone plates.
     */
    public static void tryActivate(ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator() || !(player.level() instanceof ServerLevel serverLevel)) {
            return;
        }

        Nature assignedNature = player.getData(NatureAttachments.PLAYER_NATURE).primaryNature().orElse(null);
        if (assignedNature != Nature.EARTH) {
            return;
        }

        if (isActive(player)) {
            return;
        }

        int currentTick = serverLevel.getServer().getTickCount();
        int cooldownUntil = COOLDOWN_UNTIL_TICK.getOrDefault(player.getUUID(), Integer.MIN_VALUE);
        if (currentTick < cooldownUntil) {
            return;
        }

        if (!FluxApi.canAfford(player, FLUX_USAGE_CONTEXT)
                || !FluxApi.consumeFlux(player, FLUX_USAGE_CONTEXT).succeeded()) {
            return;
        }

        COOLDOWN_UNTIL_TICK.put(player.getUUID(), currentTick + COOLDOWN_TICKS);
        ACTIVE_UNTIL_TICK.put(player.getUUID(), currentTick + DURATION_TICKS);

        cleanupExistingEntity(serverLevel, player.getUUID(), false);
        StoneGuardEffectEntity effect = StoneGuardEffectEntity.spawnForOwner(serverLevel, player);
        ACTIVE_EFFECT_ENTITY_IDS.put(player.getUUID(), effect.getId());
    }

    public static boolean isActive(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel serverLevel) || !player.isAlive() || player.isSpectator()) {
            return false;
        }
        int activeUntil = ACTIVE_UNTIL_TICK.getOrDefault(player.getUUID(), Integer.MIN_VALUE);
        return serverLevel.getServer().getTickCount() < activeUntil;
    }

    public static int getRemainingCooldownTicks(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel serverLevel)) {
            return 0;
        }
        int currentTick = serverLevel.getServer().getTickCount();
        int cooldownUntil = COOLDOWN_UNTIL_TICK.getOrDefault(player.getUUID(), Integer.MIN_VALUE);
        return Math.max(0, cooldownUntil - currentTick);
    }

    public static int getRemainingActiveTicks(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel serverLevel) || !player.isAlive() || player.isSpectator()) {
            return 0;
        }
        int currentTick = serverLevel.getServer().getTickCount();
        int activeUntil = ACTIVE_UNTIL_TICK.getOrDefault(player.getUUID(), Integer.MIN_VALUE);
        return Math.max(0, activeUntil - currentTick);
    }

    public static void clearCooldown(ServerPlayer player) {
        COOLDOWN_UNTIL_TICK.remove(player.getUUID());
    }

    @SubscribeEvent
    public static void onPlayerTickPost(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(player.level() instanceof ServerLevel serverLevel)) {
            return;
        }

        UUID uuid = player.getUUID();
        Integer activeUntil = ACTIVE_UNTIL_TICK.get(uuid);
        if (activeUntil == null) {
            return;
        }

        if (!player.isAlive() || player.isSpectator()) {
            ACTIVE_UNTIL_TICK.remove(uuid);
            cleanupExistingEntity(serverLevel, uuid, false);
            return;
        }

        if (serverLevel.getServer().getTickCount() >= activeUntil) {
            ACTIVE_UNTIL_TICK.remove(uuid);
            cleanupExistingEntity(serverLevel, uuid, true);
        }
    }

    @SubscribeEvent
    public static void onLivingDamagePre(LivingDamageEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.level().isClientSide()) {
            return;
        }
        if (event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return;
        }
        if (!isActive(player)) {
            return;
        }

        float currentDamage = event.getNewDamage();
        if (currentDamage > 0.0F) {
            event.setNewDamage(Math.max(0.0F, currentDamage * (1.0F - DAMAGE_REDUCTION)));
        }
    }

    @SubscribeEvent
    public static void onLivingDamagePost(LivingDamageEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(player.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        if (event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return;
        }
        if (!isActive(player)) {
            return;
        }
        if (event.getInflictedDamage() <= 0.0F) {
            return;
        }

        Integer entityId = ACTIVE_EFFECT_ENTITY_IDS.get(player.getUUID());
        if (entityId != null && serverLevel.getEntity(entityId) instanceof StoneGuardEffectEntity effect && !effect.isShattering()) {
            effect.triggerDefensiveImpactFlash();
        }
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(player.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        UUID uuid = player.getUUID();
        ACTIVE_UNTIL_TICK.remove(uuid);
        cleanupExistingEntity(serverLevel, uuid, false);
    }

    @SubscribeEvent
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(player.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        UUID uuid = player.getUUID();
        ACTIVE_UNTIL_TICK.remove(uuid);
        cleanupExistingEntity(serverLevel, uuid, false);
    }

    @SubscribeEvent
    public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(player.level() instanceof ServerLevel currentLevel)) {
            return;
        }
        UUID uuid = player.getUUID();
        ACTIVE_UNTIL_TICK.remove(uuid);
        ServerLevel fromLevel = currentLevel.getServer().getLevel(event.getFrom());
        if (fromLevel != null) {
            cleanupExistingEntity(fromLevel, uuid, false);
        } else {
            ACTIVE_EFFECT_ENTITY_IDS.remove(uuid);
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        COOLDOWN_UNTIL_TICK.clear();
        ACTIVE_UNTIL_TICK.clear();
        ACTIVE_EFFECT_ENTITY_IDS.clear();
    }

    private static void cleanupExistingEntity(ServerLevel serverLevel, UUID playerUuid, boolean shatter) {
        Integer entityId = ACTIVE_EFFECT_ENTITY_IDS.remove(playerUuid);
        if (entityId == null) {
            return;
        }
        Entity existing = serverLevel.getEntity(entityId);
        if (existing instanceof StoneGuardEffectEntity effect) {
            if (shatter) {
                effect.beginShatter();
            } else {
                effect.discard();
            }
        }
    }
}
