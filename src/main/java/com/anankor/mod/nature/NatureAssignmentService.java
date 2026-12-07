package com.anankor.mod.nature;

import com.anankor.mod.anankor;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jspecify.annotations.Nullable;

import java.util.Locale;
import java.util.Optional;
import java.util.function.BiConsumer;

/**
 * Authoritative server-side service governing player Nature eligibility, assignment,
 * attachment persistence/synchronization, and optional reveal triggering.
 *
 * <p>Canonical player Nature compatibility (involving Birth, Race, Fate, and Lineage) is
 * intentionally isolated and unimplemented until those canon rules are finalized.
 * Ordinary players without an existing assignment remain unassigned.
 */
public final class NatureAssignmentService {
    private static final String UNRESOLVED_CANON_REASON =
            "Canonical Birth/Race/Fate/Lineage Nature assignment rules are not yet finalized.";

    private static @Nullable BiConsumer<ServerPlayer, Boolean> revealObserverForTesting;

    private NatureAssignmentService() {
    }

    // -------------------------------------------------------------------------
    // A. Eligibility
    // -------------------------------------------------------------------------

    /**
     * Evaluates whether a player is currently eligible for canonical automatic assignment.
     * Always returns ineligible until the canonical Birth/Race/Fate/Lineage formula is implemented.
     */
    public static EligibilityResult evaluateCanonicalEligibility(ServerPlayer player) {
        if (player.getData(NatureAttachments.PLAYER_NATURE).hasNature()) {
            return new EligibilityResult(false, "Player already has an assigned Nature.");
        }
        return new EligibilityResult(false, UNRESOLVED_CANON_REASON);
    }

    public static PlayerNatureData getNatureData(Player player) {
        return player.getData(NatureAttachments.PLAYER_NATURE);
    }

    public static Optional<Nature> getAssignedNature(Player player) {
        return getNatureData(player).primaryNature();
    }

    // -------------------------------------------------------------------------
    // B. Validation & Assignment
    // -------------------------------------------------------------------------

    public static boolean isCanonicalNature(@Nullable Nature nature) {
        if (nature == null) {
            return false;
        }
        for (Nature candidate : Nature.values()) {
            if (candidate == nature) {
                return true;
            }
        }
        return false;
    }

    /**
     * Parses one of the seven canonical Nature identifiers (case-insensitive).
     * Non-canonical inputs such as "ice" or unknown strings return empty.
     */
    public static Optional<Nature> parseNatureId(@Nullable String rawId) {
        if (rawId == null || rawId.isBlank()) {
            return Optional.empty();
        }
        String normalized = rawId.trim().toLowerCase(Locale.ROOT);
        for (Nature nature : Nature.values()) {
            if (nature.getId().equals(normalized)) {
                return Optional.of(nature);
            }
        }
        return Optional.empty();
    }

    /**
     * Assigns a canonical Nature on the logical server using explicit authority rules.
     *
     * @param player          target server player
     * @param nature          canonical Nature to assign
     * @param source          provenance of this assignment ({@link AssignmentSource})
     * @param replaceExisting if false, refuses to silently overwrite an existing assignment
     * @param triggerReveal   if true, dispatches {@link NatureRevealPayload} to the owning client after persisting
     */
    public static AssignmentOutcome assignNature(
            ServerPlayer player,
            @Nullable Nature nature,
            AssignmentSource source,
            boolean replaceExisting,
            boolean triggerReveal
    ) {
        if (player.level().isClientSide()) {
            return new AssignmentOutcome(false, Status.REJECTED_UNAUTHORIZED, null, false,
                    "Nature assignment is server-authoritative and cannot run on the client.");
        }
        if (!isCanonicalNature(nature)) {
            return new AssignmentOutcome(false, Status.REJECTED_INVALID_NATURE, null, false,
                    "Rejected non-canonical or null Nature.");
        }
        if (source == AssignmentSource.CANONICAL) {
            EligibilityResult eligibility = evaluateCanonicalEligibility(player);
            if (!eligibility.eligible()) {
                return new AssignmentOutcome(false, Status.REJECTED_UNAUTHORIZED, null, false,
                        eligibility.reason());
            }
        }

        PlayerNatureData current = player.getData(NatureAttachments.PLAYER_NATURE);
        boolean hadNature = current.hasNature();
        if (hadNature && !replaceExisting) {
            return new AssignmentOutcome(false, Status.ALREADY_ASSIGNED, current.primaryNature().orElse(null), false,
                    "Player already has an assigned Nature and silent overwrite is disallowed.");
        }

        applyAndSync(player, PlayerNatureData.of(nature));
        Status outcomeStatus = hadNature ? Status.REASSIGNED : Status.ASSIGNED;

        boolean revealSent = false;
        if (triggerReveal) {
            revealSent = sendReveal(player);
        }

        anankor.LOGGER.debug("Nature assignment [{} -> {}] for {} ({}), revealSent={}",
                outcomeStatus, nature.getId(), player.getScoreboardName(), source, revealSent);
        return new AssignmentOutcome(true, outcomeStatus, nature, revealSent,
                hadNature ? "Reassigned Nature to " + nature.getId() : "Assigned Nature " + nature.getId());
    }

    /**
     * Convenience entry point for development/debug assignment commands.
     */
    public static AssignmentOutcome assignDebugNature(
            ServerPlayer player,
            @Nullable Nature nature,
            boolean triggerReveal
    ) {
        return assignNature(player, nature, AssignmentSource.DEBUG, true, triggerReveal);
    }

    /**
     * Clears an assigned Nature only when explicitly confirmed to protect against accidental data loss.
     */
    public static AssignmentOutcome clearNature(ServerPlayer player, boolean confirmDestructiveClear) {
        if (player.level().isClientSide()) {
            return new AssignmentOutcome(false, Status.REJECTED_UNAUTHORIZED, null, false,
                    "Nature clearing is server-authoritative.");
        }
        if (!confirmDestructiveClear) {
            return new AssignmentOutcome(false, Status.REJECTED_UNAUTHORIZED, null, false,
                    "Clearing a Nature requires explicit confirmation.");
        }

        PlayerNatureData current = player.getData(NatureAttachments.PLAYER_NATURE);
        if (!current.hasNature()) {
            return new AssignmentOutcome(false, Status.NOT_ASSIGNED, null, false,
                    "Player is already unassigned.");
        }

        applyAndSync(player, PlayerNatureData.EMPTY);
        anankor.LOGGER.debug("Cleared Nature assignment for {}", player.getScoreboardName());
        return new AssignmentOutcome(true, Status.CLEARED, null, false,
                "Cleared Nature assignment; player is now unassigned.");
    }

    // -------------------------------------------------------------------------
    // C. Persistence & Synchronization
    // -------------------------------------------------------------------------

    /**
     * Ensures the player's Nature attachment exists (defaulting to EMPTY if absent)
     * and synchronizes it to the owning client without mutating or rerolling valid data.
     */
    public static void ensureLoadedAndSync(ServerPlayer player) {
        if (player.level().isClientSide()) {
            return;
        }
        // Initializes PlayerNatureData.EMPTY if absent; preserves any existing attachment intact.
        player.getData(NatureAttachments.PLAYER_NATURE);
        syncToClient(player);
    }

    public static void syncToClient(ServerPlayer player) {
        if (player.level().isClientSide() || player.connection == null) {
            return;
        }
        player.syncData(NatureAttachments.PLAYER_NATURE);
    }

    private static void applyAndSync(ServerPlayer player, PlayerNatureData updated) {
        player.setData(NatureAttachments.PLAYER_NATURE, updated);
        syncToClient(player);
    }

    // -------------------------------------------------------------------------
    // D. Presentation
    // -------------------------------------------------------------------------

    /**
     * Triggers the Nature Reveal screen on the owning client only when explicitly requested
     * and the player actually holds an assigned Nature.
     */
    public static boolean triggerRevealIfAssigned(ServerPlayer player) {
        if (player.level().isClientSide()) {
            return false;
        }
        if (!player.getData(NatureAttachments.PLAYER_NATURE).hasNature()) {
            return false;
        }
        syncToClient(player);
        return sendReveal(player);
    }

    private static boolean sendReveal(ServerPlayer player) {
        boolean delivered = false;
        if (player.connection != null && player.connection.hasChannel(NatureRevealPayload.TYPE)) {
            PacketDistributor.sendToPlayer(player, NatureRevealPayload.INSTANCE);
            delivered = true;
        }
        if (revealObserverForTesting != null) {
            revealObserverForTesting.accept(player, delivered);
        }
        return delivered;
    }

    static void setRevealObserverForTesting(@Nullable BiConsumer<ServerPlayer, Boolean> observer) {
        revealObserverForTesting = observer;
    }

    public enum AssignmentSource {
        CANONICAL,
        DEBUG,
        ADMIN
    }

    public enum Status {
        ASSIGNED,
        REASSIGNED,
        ALREADY_ASSIGNED,
        REJECTED_INVALID_NATURE,
        REJECTED_UNAUTHORIZED,
        CLEARED,
        NOT_ASSIGNED
    }

    public record EligibilityResult(boolean eligible, String reason) {
    }

    public record AssignmentOutcome(
            boolean success,
            Status status,
            @Nullable Nature assignedNature,
            boolean revealSent,
            String message
    ) {
    }
}
