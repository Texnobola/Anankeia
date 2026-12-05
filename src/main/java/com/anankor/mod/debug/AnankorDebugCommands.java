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
import com.anankor.mod.nature.NatureAttachments;
import com.anankor.mod.nature.PlayerNatureData;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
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
                                                                StringArgumentType.getString(ctx, "nature")
                                                        ))
                                                )
                                        )
                                )
                                .then(Commands.literal("flux")
                                        .then(Commands.literal("set")
                                                .then(Commands.argument("amount", FloatArgumentType.floatArg(0.0F))
                                                        .executes(ctx -> setFlux(
                                                                ctx.getSource(),
                                                                FloatArgumentType.getFloat(ctx, "amount")
                                                        ))
                                                )
                                        )
                                        .then(Commands.literal("fill")
                                                .executes(ctx -> fillFlux(ctx.getSource()))
                                        )
                                        .then(Commands.literal("empty")
                                                .executes(ctx -> emptyFlux(ctx.getSource()))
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

    private static int setNature(CommandSourceStack source, String natureId) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        String normalized = natureId.toLowerCase(Locale.ROOT);
        Nature targetNature = null;
        for (Nature value : Nature.values()) {
            if (value.getId().equals(normalized)) {
                targetNature = value;
                break;
            }
        }
        if (targetNature == null) {
            throw INVALID_NATURE_EXCEPTION.create(natureId);
        }

        player.setData(NatureAttachments.PLAYER_NATURE, PlayerNatureData.of(targetNature));
        final Nature applied = targetNature;
        source.sendSuccess(
                () -> Component.literal("Set Nature to ").append(Component.translatable(applied.getTranslationKey())),
                false
        );
        return Command.SINGLE_SUCCESS;
    }

    private static int setFlux(CommandSourceStack source, float amount) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        if (!Float.isFinite(amount) || amount < 0.0F) {
            throw INVALID_FLUX_EXCEPTION.create(amount);
        }

        FluxApi.setCurrentFlux(player, amount);
        PlayerFluxData updated = FluxApi.getData(player);
        source.sendSuccess(
                () -> Component.literal(String.format(
                        Locale.ROOT,
                        "Set Flux to %.1f / %.1f",
                        updated.currentFlux(),
                        updated.maxFlux()
                )),
                false
        );
        return Command.SINGLE_SUCCESS;
    }

    private static int fillFlux(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        float maxFlux = FluxApi.getMaxFlux(player);
        FluxApi.setCurrentFlux(player, maxFlux);
        PlayerFluxData updated = FluxApi.getData(player);
        source.sendSuccess(
                () -> Component.literal(String.format(
                        Locale.ROOT,
                        "Filled Flux to %.1f / %.1f",
                        updated.currentFlux(),
                        updated.maxFlux()
                )),
                false
        );
        return Command.SINGLE_SUCCESS;
    }

    private static int emptyFlux(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        FluxApi.setCurrentFlux(player, 0.0F);
        PlayerFluxData updated = FluxApi.getData(player);
        source.sendSuccess(
                () -> Component.literal(String.format(
                        Locale.ROOT,
                        "Emptied Flux to %.1f / %.1f",
                        updated.currentFlux(),
                        updated.maxFlux()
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
        PlayerNatureData natureData = player.getData(NatureAttachments.PLAYER_NATURE);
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
                                " | Flux: %.1f / %.1f | Fireball: %s | Water Whip: %s | Stone Guard: %s (Active: %s) | Rift Step: %s | Chain Lightning: %s | Radiant Lance: %s (%s) | Cursebrand: %s (Active: %s)",
                                fluxData.currentFlux(),
                                fluxData.maxFlux(),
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
