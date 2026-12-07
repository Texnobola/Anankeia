package com.anankor.mod.debug;

import com.anankor.mod.anankor;
import com.anankor.mod.ability.ChainLightningAbility;
import com.anankor.mod.ability.CursebrandAbility;
import com.anankor.mod.ability.FireballAbility;
import com.anankor.mod.ability.RadiantLanceAbility;
import com.anankor.mod.ability.RiftStepAbility;
import com.anankor.mod.ability.StoneGuardAbility;
import com.anankor.mod.ability.WaterWhipAbility;
import com.anankor.mod.flux.FluxApi;
import com.anankor.mod.flux.PlayerFluxData;
import com.anankor.mod.nature.Nature;
import com.anankor.mod.nature.NatureAssignmentService;
import com.anankor.mod.nature.PlayerNatureData;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.Arrays;
import java.util.Locale;

/**
 * Server-side debug and testing commands registered under {@code /anankor debug}.
 * Requires permission level 2 (gamemaster) or higher.
 */
@EventBusSubscriber(modid = anankor.MODID)
public final class AnankorDebugCommands {
    private static final DynamicCommandExceptionType INVALID_NATURE_EXCEPTION = new DynamicCommandExceptionType(
            id -> Component.literal("Unknown Nature '" + id + "'. Valid values: fire, water, earth, space, electricity, light, dark")
    );
    private static final DynamicCommandExceptionType INVALID_FLUX_EXCEPTION = new DynamicCommandExceptionType(
            value -> Component.literal("Invalid Flux amount: " + value)
    );
    private static final SimpleCommandExceptionType CLEAR_CONFIRM_REQUIRED_EXCEPTION = new SimpleCommandExceptionType(
            Component.literal("Clearing a Nature deletes the player's assignment. Run '/anankor debug nature clear confirm [<player>]' to proceed.")
    );
    private static final DynamicCommandExceptionType NO_NATURE_FOR_REVEAL_EXCEPTION = new DynamicCommandExceptionType(
            playerName -> Component.literal(playerName + " has no assigned Nature to reveal.")
    );

    private AnankorDebugCommands() {
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(
                Commands.literal("anankor")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.literal("debug")
                                .then(Commands.literal("nature")
                                        .then(Commands.literal("set")
                                                .then(Commands.argument("nature", StringArgumentType.word())
                                                        .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(
                                                                Arrays.stream(Nature.values()).map(Nature::getId),
                                                                builder
                                                        ))
                                                        .executes(ctx -> setNature(
                                                                ctx.getSource(),
                                                                ctx.getSource().getPlayerOrException(),
                                                                StringArgumentType.getString(ctx, "nature"),
                                                                false
                                                        ))
                                                        .then(Commands.literal("reveal")
                                                                .executes(ctx -> setNature(
                                                                        ctx.getSource(),
                                                                        ctx.getSource().getPlayerOrException(),
                                                                        StringArgumentType.getString(ctx, "nature"),
                                                                        true
                                                                ))
                                                        )
                                                        .then(Commands.argument("player", EntityArgument.player())
                                                                .executes(ctx -> setNature(
                                                                        ctx.getSource(),
                                                                        EntityArgument.getPlayer(ctx, "player"),
                                                                        StringArgumentType.getString(ctx, "nature"),
                                                                        false
                                                                ))
                                                                .then(Commands.literal("reveal")
                                                                        .executes(ctx -> setNature(
                                                                                ctx.getSource(),
                                                                                EntityArgument.getPlayer(ctx, "player"),
                                                                                StringArgumentType.getString(ctx, "nature"),
                                                                                true
                                                                        ))
                                                                )
                                                        )
                                                )
                                        )
                                        .then(Commands.literal("get")
                                                .executes(ctx -> getNature(
                                                        ctx.getSource(),
                                                        ctx.getSource().getPlayerOrException()
                                                ))
                                                .then(Commands.argument("player", EntityArgument.player())
                                                        .executes(ctx -> getNature(
                                                                ctx.getSource(),
                                                                EntityArgument.getPlayer(ctx, "player")
                                                        ))
                                                )
                                        )
                                        .then(Commands.literal("reveal")
                                                .executes(ctx -> revealNature(
                                                        ctx.getSource(),
                                                        ctx.getSource().getPlayerOrException()
                                                ))
                                                .then(Commands.argument("player", EntityArgument.player())
                                                        .executes(ctx -> revealNature(
                                                                ctx.getSource(),
                                                                EntityArgument.getPlayer(ctx, "player")
                                                        ))
                                                )
                                        )
                                        .then(Commands.literal("clear")
                                                .executes(ctx -> {
                                                    throw CLEAR_CONFIRM_REQUIRED_EXCEPTION.create();
                                                })
                                                .then(Commands.literal("confirm")
                                                        .executes(ctx -> clearNature(
                                                                ctx.getSource(),
                                                                ctx.getSource().getPlayerOrException()
                                                        ))
                                                        .then(Commands.argument("player", EntityArgument.player())
                                                                .executes(ctx -> clearNature(
                                                                        ctx.getSource(),
                                                                        EntityArgument.getPlayer(ctx, "player")
                                                                ))
                                                        )
                                                )
                                        )
                                )
                                .then(Commands.literal("flux")
                                        .then(Commands.literal("inspect")
                                                .executes(ctx -> inspectFlux(
                                                        ctx.getSource(),
                                                        ctx.getSource().getPlayerOrException()
                                                ))
                                                .then(Commands.argument("player", EntityArgument.player())
                                                        .executes(ctx -> inspectFlux(
                                                                ctx.getSource(),
                                                                EntityArgument.getPlayer(ctx, "player")
                                                        ))
                                                )
                                        )
                                        .then(Commands.literal("set")
                                                .then(Commands.argument("amount", FloatArgumentType.floatArg(0.0F))
                                                        .executes(ctx -> setFlux(
                                                                ctx.getSource(),
                                                                ctx.getSource().getPlayerOrException(),
                                                                FloatArgumentType.getFloat(ctx, "amount")
                                                        ))
                                                        .then(Commands.argument("player", EntityArgument.player())
                                                                .executes(ctx -> setFlux(
                                                                        ctx.getSource(),
                                                                        EntityArgument.getPlayer(ctx, "player"),
                                                                        FloatArgumentType.getFloat(ctx, "amount")
                                                                ))
                                                        )
                                                )
                                        )
                                        .then(Commands.literal("fill")
                                                .executes(ctx -> fillFlux(
                                                        ctx.getSource(),
                                                        ctx.getSource().getPlayerOrException()
                                                ))
                                                .then(Commands.argument("player", EntityArgument.player())
                                                        .executes(ctx -> fillFlux(
                                                                ctx.getSource(),
                                                                EntityArgument.getPlayer(ctx, "player")
                                                        ))
                                                )
                                        )
                                        .then(Commands.literal("empty")
                                                .executes(ctx -> emptyFlux(
                                                        ctx.getSource(),
                                                        ctx.getSource().getPlayerOrException()
                                                ))
                                                .then(Commands.argument("player", EntityArgument.player())
                                                        .executes(ctx -> emptyFlux(
                                                                ctx.getSource(),
                                                                EntityArgument.getPlayer(ctx, "player")
                                                        ))
                                                )
                                        )
                                        .then(Commands.literal("gen")
                                                .then(Commands.literal("set")
                                                        .then(Commands.argument("rate", FloatArgumentType.floatArg(0.0F))
                                                                .executes(ctx -> setBaseGeneration(
                                                                        ctx.getSource(),
                                                                        ctx.getSource().getPlayerOrException(),
                                                                        FloatArgumentType.getFloat(ctx, "rate")
                                                                ))
                                                                .then(Commands.argument("player", EntityArgument.player())
                                                                        .executes(ctx -> setBaseGeneration(
                                                                                ctx.getSource(),
                                                                                EntityArgument.getPlayer(ctx, "player"),
                                                                                FloatArgumentType.getFloat(ctx, "rate")
                                                                        ))
                                                                )
                                                        )
                                                )
                                                .then(Commands.literal("bonus")
                                                        .then(Commands.argument("rate", FloatArgumentType.floatArg())
                                                                .executes(ctx -> setBonusGeneration(
                                                                        ctx.getSource(),
                                                                        ctx.getSource().getPlayerOrException(),
                                                                        FloatArgumentType.getFloat(ctx, "rate")
                                                                ))
                                                                .then(Commands.argument("player", EntityArgument.player())
                                                                        .executes(ctx -> setBonusGeneration(
                                                                                ctx.getSource(),
                                                                                EntityArgument.getPlayer(ctx, "player"),
                                                                                FloatArgumentType.getFloat(ctx, "rate")
                                                                        ))
                                                                )
                                                        )
                                                )
                                        )
                                        .then(Commands.literal("cap")
                                                .then(Commands.literal("base")
                                                        .then(Commands.argument("amount", FloatArgumentType.floatArg(0.0F))
                                                                .executes(ctx -> setBaseCapacity(
                                                                        ctx.getSource(),
                                                                        ctx.getSource().getPlayerOrException(),
                                                                        FloatArgumentType.getFloat(ctx, "amount")
                                                                ))
                                                                .then(Commands.argument("player", EntityArgument.player())
                                                                        .executes(ctx -> setBaseCapacity(
                                                                                ctx.getSource(),
                                                                                EntityArgument.getPlayer(ctx, "player"),
                                                                                FloatArgumentType.getFloat(ctx, "amount")
                                                                        ))
                                                                )
                                                        )
                                                )
                                                .then(Commands.literal("bonus")
                                                        .then(Commands.argument("amount", FloatArgumentType.floatArg())
                                                                .executes(ctx -> setBonusCapacity(
                                                                        ctx.getSource(),
                                                                        ctx.getSource().getPlayerOrException(),
                                                                        FloatArgumentType.getFloat(ctx, "amount")
                                                                ))
                                                                .then(Commands.argument("player", EntityArgument.player())
                                                                        .executes(ctx -> setBonusCapacity(
                                                                                ctx.getSource(),
                                                                                EntityArgument.getPlayer(ctx, "player"),
                                                                                FloatArgumentType.getFloat(ctx, "amount")
                                                                        ))
                                                                )
                                                        )
                                                )
                                        )
                                )
                                .then(Commands.literal("cooldowns")
                                        .then(Commands.literal("clear")
                                                .executes(ctx -> clearCooldowns(ctx.getSource()))
                                        )
                                )
                                .then(Commands.literal("status")
                                        .executes(ctx -> showStatus(ctx.getSource()))
                                )
                        )
        );
    }

    private static int setNature(
            CommandSourceStack source,
            ServerPlayer target,
            String natureId,
            boolean triggerReveal
    ) throws CommandSyntaxException {
        Nature targetNature = NatureAssignmentService.parseNatureId(natureId)
                .orElseThrow(() -> INVALID_NATURE_EXCEPTION.create(natureId));

        NatureAssignmentService.AssignmentOutcome outcome =
                NatureAssignmentService.assignDebugNature(target, targetNature, triggerReveal);

        source.sendSuccess(
                () -> Component.literal("[Debug Assignment] Set " + target.getScoreboardName() + "'s Nature to ")
                        .append(Component.translatable(targetNature.getTranslationKey()))
                        .append(outcome.revealSent() ? " (reveal triggered)" : ""),
                false
        );
        return Command.SINGLE_SUCCESS;
    }

    private static int getNature(CommandSourceStack source, ServerPlayer target) {
        PlayerNatureData data = NatureAssignmentService.getNatureData(target);
        if (!data.hasNature()) {
            source.sendSuccess(
                    () -> Component.literal(target.getScoreboardName()
                            + "'s Nature: Unassigned (canonical Birth/Race/Fate/Lineage formula not yet finalized)."),
                    false
            );
            return Command.SINGLE_SUCCESS;
        }

        Nature primary = data.primaryNature().orElseThrow();
        source.sendSuccess(
                () -> Component.literal(target.getScoreboardName() + "'s Nature: ")
                        .append(Component.translatable(primary.getTranslationKey()))
                        .append(" (" + primary.getId() + ")"),
                false
        );
        return Command.SINGLE_SUCCESS;
    }

    private static int revealNature(CommandSourceStack source, ServerPlayer target) throws CommandSyntaxException {
        if (!NatureAssignmentService.getAssignedNature(target).isPresent()) {
            throw NO_NATURE_FOR_REVEAL_EXCEPTION.create(target.getScoreboardName());
        }
        boolean sent = NatureAssignmentService.triggerRevealIfAssigned(target);
        source.sendSuccess(
                () -> Component.literal(sent
                        ? "[Debug] Triggered Nature Reveal for " + target.getScoreboardName() + "."
                        : "[Debug] Player has an assigned Nature, but no active reveal channel on this connection."),
                false
        );
        return Command.SINGLE_SUCCESS;
    }

    private static int clearNature(CommandSourceStack source, ServerPlayer target) {
        NatureAssignmentService.AssignmentOutcome outcome = NatureAssignmentService.clearNature(target, true);
        if (outcome.status() == NatureAssignmentService.Status.NOT_ASSIGNED) {
            source.sendSuccess(
                    () -> Component.literal("[Debug] " + target.getScoreboardName() + " is already unassigned."),
                    false
            );
        } else {
            source.sendSuccess(
                    () -> Component.literal("[Debug] Cleared Nature assignment for " + target.getScoreboardName() + " (now unassigned)."),
                    false
            );
        }
        return Command.SINGLE_SUCCESS;
    }

    private static int inspectFlux(CommandSourceStack source, ServerPlayer target) {
        PlayerFluxData data = FluxApi.getData(target);
        source.sendSuccess(
                () -> Component.literal(String.format(
                        Locale.ROOT,
                        "[Debug Flux] %s | Current: %.1f / Max: %.1f (Base Cap: %.1f, Bonus Cap: %.1f) | Effective Gen: %.2f/s (Base: %.2f/s, Bonus: %.2f/s)",
                        target.getScoreboardName(),
                        data.currentFlux(),
                        data.maxFlux(),
                        data.baseMaxFlux(),
                        data.bonusMaxFlux(),
                        data.effectiveGenerationPerSecond(),
                        data.baseGenerationPerSecond(),
                        data.bonusGenerationPerSecond()
                )),
                false
        );
        return Command.SINGLE_SUCCESS;
    }

    private static int setFlux(CommandSourceStack source, ServerPlayer target, float amount) throws CommandSyntaxException {
        if (!Float.isFinite(amount) || amount < 0.0F) {
            throw INVALID_FLUX_EXCEPTION.create(amount);
        }

        FluxApi.setCurrentFlux(target, amount);
        PlayerFluxData updated = FluxApi.getData(target);
        source.sendSuccess(
                () -> Component.literal(String.format(
                        Locale.ROOT,
                        "[Debug Flux] Set %s's Flux to %.1f / %.1f",
                        target.getScoreboardName(),
                        updated.currentFlux(),
                        updated.maxFlux()
                )),
                false
        );
        return Command.SINGLE_SUCCESS;
    }

    private static int fillFlux(CommandSourceStack source, ServerPlayer target) {
        float maxFlux = FluxApi.getMaxFlux(target);
        FluxApi.setCurrentFlux(target, maxFlux);
        PlayerFluxData updated = FluxApi.getData(target);
        source.sendSuccess(
                () -> Component.literal(String.format(
                        Locale.ROOT,
                        "[Debug Flux] Filled %s's Flux to %.1f / %.1f",
                        target.getScoreboardName(),
                        updated.currentFlux(),
                        updated.maxFlux()
                )),
                false
        );
        return Command.SINGLE_SUCCESS;
    }

    private static int emptyFlux(CommandSourceStack source, ServerPlayer target) {
        FluxApi.setCurrentFlux(target, 0.0F);
        PlayerFluxData updated = FluxApi.getData(target);
        source.sendSuccess(
                () -> Component.literal(String.format(
                        Locale.ROOT,
                        "[Debug Flux] Emptied %s's Flux to %.1f / %.1f",
                        target.getScoreboardName(),
                        updated.currentFlux(),
                        updated.maxFlux()
                )),
                false
        );
        return Command.SINGLE_SUCCESS;
    }

    private static int setBaseGeneration(CommandSourceStack source, ServerPlayer target, float rate) throws CommandSyntaxException {
        if (!Float.isFinite(rate) || rate < 0.0F) {
            throw INVALID_FLUX_EXCEPTION.create(rate);
        }

        FluxApi.setBaseGenerationPerSecond(target, rate);
        PlayerFluxData updated = FluxApi.getData(target);
        source.sendSuccess(
                () -> Component.literal(String.format(
                        Locale.ROOT,
                        "[Debug Flux] Set %s's base generation to %.2f/s (Effective: %.2f/s)",
                        target.getScoreboardName(),
                        updated.baseGenerationPerSecond(),
                        updated.effectiveGenerationPerSecond()
                )),
                false
        );
        return Command.SINGLE_SUCCESS;
    }

    private static int setBonusGeneration(CommandSourceStack source, ServerPlayer target, float rate) throws CommandSyntaxException {
        if (!Float.isFinite(rate)) {
            throw INVALID_FLUX_EXCEPTION.create(rate);
        }

        FluxApi.setBonusGenerationPerSecond(target, rate);
        PlayerFluxData updated = FluxApi.getData(target);
        source.sendSuccess(
                () -> Component.literal(String.format(
                        Locale.ROOT,
                        "[Debug Flux] Set %s's bonus generation to %.2f/s (Effective: %.2f/s)",
                        target.getScoreboardName(),
                        updated.bonusGenerationPerSecond(),
                        updated.effectiveGenerationPerSecond()
                )),
                false
        );
        return Command.SINGLE_SUCCESS;
    }

    private static int setBaseCapacity(CommandSourceStack source, ServerPlayer target, float amount) throws CommandSyntaxException {
        if (!Float.isFinite(amount) || amount < 0.0F) {
            throw INVALID_FLUX_EXCEPTION.create(amount);
        }

        FluxApi.setBaseMaxFlux(target, amount);
        PlayerFluxData updated = FluxApi.getData(target);
        source.sendSuccess(
                () -> Component.literal(String.format(
                        Locale.ROOT,
                        "[Debug Flux] Set %s's base capacity to %.1f (Max: %.1f, Current: %.1f)",
                        target.getScoreboardName(),
                        updated.baseMaxFlux(),
                        updated.maxFlux(),
                        updated.currentFlux()
                )),
                false
        );
        return Command.SINGLE_SUCCESS;
    }

    private static int setBonusCapacity(CommandSourceStack source, ServerPlayer target, float amount) throws CommandSyntaxException {
        if (!Float.isFinite(amount)) {
            throw INVALID_FLUX_EXCEPTION.create(amount);
        }

        FluxApi.setBonusMaxFlux(target, amount);
        PlayerFluxData updated = FluxApi.getData(target);
        source.sendSuccess(
                () -> Component.literal(String.format(
                        Locale.ROOT,
                        "[Debug Flux] Set %s's bonus capacity to %.1f (Max: %.1f, Current: %.1f)",
                        target.getScoreboardName(),
                        updated.bonusMaxFlux(),
                        updated.maxFlux(),
                        updated.currentFlux()
                )),
                false
        );
        return Command.SINGLE_SUCCESS;
    }

    private static int clearCooldowns(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        FireballAbility.clearCooldown(player);
        WaterWhipAbility.clearCooldown(player);
        StoneGuardAbility.clearCooldown(player);
        RiftStepAbility.clearCooldown(player);
        ChainLightningAbility.clearCooldown(player);
        RadiantLanceAbility.clearCooldown(player);
        CursebrandAbility.clearCooldown(player);
        source.sendSuccess(() -> Component.literal("Cleared all ability cooldowns."), false);
        return Command.SINGLE_SUCCESS;
    }

    private static int showStatus(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        PlayerNatureData natureData = NatureAssignmentService.getNatureData(player);
        PlayerFluxData fluxData = FluxApi.getData(player);
        int fireballCd = FireballAbility.getRemainingCooldownTicks(player);
        int waterWhipCd = WaterWhipAbility.getRemainingCooldownTicks(player);
        int stoneGuardCd = StoneGuardAbility.getRemainingCooldownTicks(player);
        int stoneGuardActive = StoneGuardAbility.getRemainingActiveTicks(player);
        int riftStepCd = RiftStepAbility.getRemainingCooldownTicks(player);
        int chainLightningCd = ChainLightningAbility.getRemainingCooldownTicks(player);
        int radiantLanceCd = RadiantLanceAbility.getRemainingCooldownTicks(player);
        boolean radiantCharging = RadiantLanceAbility.isCharging(player);
        int radiantChargeTicks = RadiantLanceAbility.getCurrentChargeTicks(player);
        int cursebrandCd = CursebrandAbility.getRemainingCooldownTicks(player);
        boolean cursebrandActive = CursebrandAbility.isActive(player);
        int cursebrandRemaining = CursebrandAbility.getRemainingActiveTicks(player);

        Component natureComponent = natureData.primaryNature()
                .<Component>map(n -> Component.translatable(n.getTranslationKey()))
                .orElse(Component.literal("Unassigned"));

        String stoneGuardDuration = stoneGuardActive > 0
                ? String.format(Locale.ROOT, "%dt (%.1fs)", stoneGuardActive, stoneGuardActive / 20.0F)
                : "Inactive";

        String radiantChargeState;
        if (!radiantCharging) {
            radiantChargeState = "Idle";
        } else if (radiantChargeTicks >= RadiantLanceAbility.MAX_CHARGE_TICKS) {
            radiantChargeState = String.format(Locale.ROOT, "Max (%d/%dt)", radiantChargeTicks, RadiantLanceAbility.MAX_CHARGE_TICKS);
        } else {
            radiantChargeState = String.format(Locale.ROOT, "Charging (%d/%dt)", radiantChargeTicks, RadiantLanceAbility.MAX_CHARGE_TICKS);
        }

        String cursebrandDuration = cursebrandActive
                ? String.format(Locale.ROOT, "%dt (%.1fs)", cursebrandRemaining, cursebrandRemaining / 20.0F)
                : "Inactive";

        source.sendSuccess(
                () -> Component.literal("Anankor Status | Nature: ")
                        .append(natureComponent)
                        .append(String.format(
                                Locale.ROOT,
                                " | Flux: %.1f / %.1f (Base: %.1f, Bonus: %.1f) | Gen: %.2f/s (Base: %.2f, Bonus: %.2f) | Fireball: %s | Water Whip: %s | Stone Guard: %s (Active: %s) | Rift Step: %s | Chain Lightning: %s | Radiant Lance: %s (%s) | Cursebrand: %s (Active: %s)",
                                fluxData.currentFlux(),
                                fluxData.maxFlux(),
                                fluxData.baseMaxFlux(),
                                fluxData.bonusMaxFlux(),
                                fluxData.effectiveGenerationPerSecond(),
                                fluxData.baseGenerationPerSecond(),
                                fluxData.bonusGenerationPerSecond(),
                                formatCooldown(fireballCd),
                                formatCooldown(waterWhipCd),
                                formatCooldown(stoneGuardCd),
                                stoneGuardDuration,
                                formatCooldown(riftStepCd),
                                formatCooldown(chainLightningCd),
                                formatCooldown(radiantLanceCd),
                                radiantChargeState,
                                formatCooldown(cursebrandCd),
                                cursebrandDuration
                        )),
                false
        );
        return Command.SINGLE_SUCCESS;
    }

    private static String formatCooldown(int ticks) {
        if (ticks <= 0) {
            return "Ready";
        }
        return String.format(Locale.ROOT, "%dt (%.1fs)", ticks, ticks / 20.0F);
    }
}
