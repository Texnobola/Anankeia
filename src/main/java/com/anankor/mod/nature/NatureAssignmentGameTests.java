package com.anankor.mod.nature;

import com.anankor.mod.ability.FireballAbility;
import com.anankor.mod.anankor;
import com.anankor.mod.flux.FluxApi;
import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.serialization.DataResult;
import io.netty.buffer.Unpooled;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.permissions.PermissionSet;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.connection.ConnectionType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Stream;

/**
 * Automated NeoForge GameTests verifying canonical Nature assignment rules,
 * persistence, service validation, debug commands, reveal gating, ability integration,
 * and death/respawn preservation.
 */
@EventBusSubscriber(modid = anankor.MODID)
public final class NatureAssignmentGameTests {
    public static final DeferredRegister<Consumer<GameTestHelper>> TEST_FUNCTIONS =
            DeferredRegister.create(Registries.TEST_FUNCTION, anankor.MODID);

    private static final Identifier ENV_ID = Identifier.fromNamespaceAndPath(anankor.MODID, "nature_assignment_env");
    private static final Identifier EMPTY_STRUCTURE = Identifier.withDefaultNamespace("empty");

    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LOGIN_UNASSIGNED =
            registerFn("nature_login_stays_unassigned", NatureAssignmentGameTests::testLoginStaysUnassigned);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RECONNECT_PRESERVES =
            registerFn("nature_reconnect_preserves_existing", NatureAssignmentGameTests::testReconnectPreservesExisting);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SERIALIZATION_CODEC =
            registerFn("nature_serialization_and_codec", NatureAssignmentGameTests::testSerializationAndCodec);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SERVICE_VALIDATION =
            registerFn("nature_service_validation_and_protection", NatureAssignmentGameTests::testServiceValidation);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DEBUG_COMMANDS =
            registerFn("nature_debug_commands_and_permissions", NatureAssignmentGameTests::testDebugCommands);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> REVEAL_GATING =
            registerFn("nature_reveal_only_on_request", NatureAssignmentGameTests::testRevealGating);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RESPAWN_AND_ABILITY =
            registerFn("nature_respawn_and_ability_integration", NatureAssignmentGameTests::testRespawnAndAbility);

    private NatureAssignmentGameTests() {
    }

    private static DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> registerFn(
            String name,
            Consumer<GameTestHelper> fn
    ) {
        return TEST_FUNCTIONS.register(name, () -> fn);
    }

    @SubscribeEvent
    public static void registerGameTests(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> env = event.registerEnvironment(
                ENV_ID,
                new TestEnvironmentDefinition.AllOf(List.of())
        );

        registerTest(event, env, LOGIN_UNASSIGNED);
        registerTest(event, env, RECONNECT_PRESERVES);
        registerTest(event, env, SERIALIZATION_CODEC);
        registerTest(event, env, SERVICE_VALIDATION);
        registerTest(event, env, DEBUG_COMMANDS);
        registerTest(event, env, REVEAL_GATING);
        registerTest(event, env, RESPAWN_AND_ABILITY);
    }

    private static void registerTest(
            RegisterGameTestsEvent event,
            Holder<TestEnvironmentDefinition<?>> env,
            DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> fnHolder
    ) {
        ResourceKey<Consumer<GameTestHelper>> fnKey = fnHolder.getKey();
        if (fnKey == null) {
            return;
        }
        event.registerTest(
                fnHolder.getId(),
                new FunctionGameTestInstance(
                        fnKey,
                        new TestData<>(env, EMPTY_STRUCTURE, 20, 0, true)
                )
        );
    }

    private static ServerPlayer createTestPlayer(ServerLevel level, String name) {
        GameProfile profile = new GameProfile(UUID.randomUUID(), name);
        return new ServerPlayer(level.getServer(), level, profile, ClientInformation.createDefault());
    }

    private static void testLoginStaysUnassigned(GameTestHelper helper) {
        ServerPlayer player = createTestPlayer(helper.getLevel(), "test_unassigned");
        helper.assertFalse(
                NatureAssignmentService.getNatureData(player).hasNature(),
                "New player should start unassigned"
        );
        helper.assertTrue(
                NatureAssignmentService.getAssignedNature(player).isEmpty(),
                "New player primaryNature should be empty"
        );

        for (int i = 0; i < 5; i++) {
            PlayerNatureEvents.onPlayerLoggedIn(new PlayerEvent.PlayerLoggedInEvent(player));
            helper.assertFalse(
                    NatureAssignmentService.getNatureData(player).hasNature(),
                    "Login must not randomly assign a Nature (iteration " + i + ")"
            );
        }

        helper.succeed();
    }

    private static void testReconnectPreservesExisting(GameTestHelper helper) {
        ServerPlayer player = createTestPlayer(helper.getLevel(), "test_reconnect");
        NatureAssignmentService.AssignmentOutcome assigned =
                NatureAssignmentService.assignDebugNature(player, Nature.SPACE, false);
        helper.assertTrue(assigned.success(), "Initial debug assignment should succeed");

        for (int i = 0; i < 3; i++) {
            PlayerNatureEvents.onPlayerLoggedIn(new PlayerEvent.PlayerLoggedInEvent(player));
            Optional<Nature> current = NatureAssignmentService.getAssignedNature(player);
            helper.assertTrue(
                    current.isPresent() && current.get() == Nature.SPACE,
                    "Reconnect must preserve SPACE without rerolling"
            );
        }

        helper.succeed();
    }

    private static void testSerializationAndCodec(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();

        // Empty round-trip
        DataResult<Tag> emptyTag = PlayerNatureData.MAP_CODEC.codec().encodeStart(NbtOps.INSTANCE, PlayerNatureData.EMPTY);
        helper.assertTrue(emptyTag.result().isPresent(), "EMPTY PlayerNatureData should encode");
        PlayerNatureData decodedEmpty = PlayerNatureData.MAP_CODEC.codec()
                .parse(NbtOps.INSTANCE, emptyTag.result().orElseThrow())
                .result()
                .orElseThrow();
        helper.assertFalse(decodedEmpty.hasNature(), "Decoded EMPTY must stay unassigned");

        // All seven canonical Natures NBT & Stream round-trip
        for (Nature nature : Nature.values()) {
            PlayerNatureData original = PlayerNatureData.of(nature);
            Tag nbt = PlayerNatureData.MAP_CODEC.codec().encodeStart(NbtOps.INSTANCE, original).result().orElseThrow();
            PlayerNatureData decoded = PlayerNatureData.MAP_CODEC.codec().parse(NbtOps.INSTANCE, nbt).result().orElseThrow();
            helper.assertTrue(
                    decoded.primaryNature().orElse(null) == nature,
                    "NBT codec round-trip failed for " + nature.getId()
            );

            RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(
                    Unpooled.buffer(),
                    level.registryAccess(),
                    ConnectionType.NEOFORGE
            );
            PlayerNatureData.STREAM_CODEC.encode(buf, original);
            PlayerNatureData streamDecoded = PlayerNatureData.STREAM_CODEC.decode(buf);
            helper.assertTrue(
                    streamDecoded.primaryNature().orElse(null) == nature,
                    "StreamCodec round-trip failed for " + nature.getId()
            );
            buf.release();
        }

        // Invalid legacy / non-canonical Nature id rejection ("ice")
        Tag invalidNbt = NbtOps.INSTANCE.createMap(Map.of(
                NbtOps.INSTANCE.createString("natures"),
                NbtOps.INSTANCE.createList(Stream.of(NbtOps.INSTANCE.createString("ice")))
        ));
        DataResult<PlayerNatureData> invalidParse = PlayerNatureData.MAP_CODEC.codec().parse(NbtOps.INSTANCE, invalidNbt);
        helper.assertTrue(invalidParse.isError(), "Non-canonical Nature 'ice' must be rejected by MAP_CODEC");

        helper.succeed();
    }

    private static void testServiceValidation(GameTestHelper helper) {
        ServerPlayer player = createTestPlayer(helper.getLevel(), "test_validation");

        // Parse validation
        helper.assertTrue(NatureAssignmentService.parseNatureId("ice").isEmpty(), "'ice' must be rejected");
        helper.assertTrue(NatureAssignmentService.parseNatureId("unknown").isEmpty(), "'unknown' must be rejected");
        helper.assertTrue(NatureAssignmentService.parseNatureId("").isEmpty(), "Empty id must be rejected");
        for (Nature nature : Nature.values()) {
            helper.assertTrue(
                    NatureAssignmentService.parseNatureId(nature.getId()).orElse(null) == nature,
                    "Canonical Nature id must parse: " + nature.getId()
            );
        }

        // Null Nature rejected
        NatureAssignmentService.AssignmentOutcome nullOutcome = NatureAssignmentService.assignNature(
                player, null, NatureAssignmentService.AssignmentSource.DEBUG, true, false
        );
        helper.assertTrue(
                nullOutcome.status() == NatureAssignmentService.Status.REJECTED_INVALID_NATURE,
                "Null Nature must be rejected"
        );

        // Canonical auto-assignment rejected while canon formula is unimplemented
        NatureAssignmentService.AssignmentOutcome canonAttempt = NatureAssignmentService.assignNature(
                player, Nature.LIGHT, NatureAssignmentService.AssignmentSource.CANONICAL, false, false
        );
        helper.assertTrue(
                canonAttempt.status() == NatureAssignmentService.Status.REJECTED_UNAUTHORIZED,
                "CANONICAL source must be rejected until Birth/Race/Fate/Lineage formula exists"
        );
        helper.assertFalse(NatureAssignmentService.getNatureData(player).hasNature(), "Player must remain unassigned");

        // Deliberate assignment succeeds
        NatureAssignmentService.AssignmentOutcome initial = NatureAssignmentService.assignNature(
                player, Nature.FIRE, NatureAssignmentService.AssignmentSource.DEBUG, false, false
        );
        helper.assertTrue(
                initial.success() && initial.status() == NatureAssignmentService.Status.ASSIGNED,
                "Initial deliberate assignment should succeed"
        );

        // Silent overwrite refused
        NatureAssignmentService.AssignmentOutcome overwriteBlocked = NatureAssignmentService.assignNature(
                player, Nature.WATER, NatureAssignmentService.AssignmentSource.DEBUG, false, false
        );
        helper.assertTrue(
                !overwriteBlocked.success() && overwriteBlocked.status() == NatureAssignmentService.Status.ALREADY_ASSIGNED,
                "Silent overwrite without replaceExisting must be refused"
        );
        helper.assertTrue(
                NatureAssignmentService.getAssignedNature(player).orElse(null) == Nature.FIRE,
                "Existing FIRE assignment must remain untouched"
        );

        // Authorized overwrite succeeds
        NatureAssignmentService.AssignmentOutcome replaced = NatureAssignmentService.assignNature(
                player, Nature.WATER, NatureAssignmentService.AssignmentSource.DEBUG, true, false
        );
        helper.assertTrue(
                replaced.success() && replaced.status() == NatureAssignmentService.Status.REASSIGNED,
                "Authorized replacement should succeed"
        );
        helper.assertTrue(
                NatureAssignmentService.getAssignedNature(player).orElse(null) == Nature.WATER,
                "Nature should now be WATER"
        );

        // Unconfirmed clear rejected; confirmed clear succeeds
        NatureAssignmentService.AssignmentOutcome unconfirmedClear = NatureAssignmentService.clearNature(player, false);
        helper.assertTrue(
                !unconfirmedClear.success() && unconfirmedClear.status() == NatureAssignmentService.Status.REJECTED_UNAUTHORIZED,
                "Unconfirmed clear must be refused"
        );
        helper.assertTrue(
                NatureAssignmentService.getAssignedNature(player).orElse(null) == Nature.WATER,
                "Unconfirmed clear must preserve WATER"
        );

        NatureAssignmentService.AssignmentOutcome confirmedClear = NatureAssignmentService.clearNature(player, true);
        helper.assertTrue(
                confirmedClear.success() && confirmedClear.status() == NatureAssignmentService.Status.CLEARED,
                "Confirmed clear must succeed"
        );
        helper.assertFalse(NatureAssignmentService.getNatureData(player).hasNature(), "Player must be unassigned after clear");

        helper.succeed();
    }

    private static void testDebugCommands(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        ServerPlayer playerOne = createTestPlayer(level, "anankor_test_1");
        ServerPlayer playerTwo = createTestPlayer(level, "anankor_test_2");
        server.getPlayerList().getPlayers().add(playerOne);
        server.getPlayerList().getPlayers().add(playerTwo);
        try {
            CommandDispatcher<CommandSourceStack> dispatcher = server.getCommands().getDispatcher();

            // Unauthorized non-op client blocked
            CommandSourceStack unprivileged = playerOne.createCommandSourceStack().withPermission(PermissionSet.NO_PERMISSIONS);
            boolean unauthorizedFailed = false;
            try {
                dispatcher.execute("anankor debug nature set fire", unprivileged);
            } catch (CommandSyntaxException expected) {
                unauthorizedFailed = true;
            }
            helper.assertTrue(unauthorizedFailed, "Non-gamemaster command execution must fail");
            helper.assertFalse(
                    NatureAssignmentService.getNatureData(playerOne).hasNature(),
                    "Unauthorized command must not assign Nature"
            );

            // Op debug commands targeting playerOne must not overwrite playerTwo
            CommandSourceStack opSource = server.createCommandSourceStack().withPermission(LevelBasedPermissionSet.GAMEMASTER);
            for (Nature nature : Nature.values()) {
                try {
                    dispatcher.execute(
                            "anankor debug nature set " + nature.getId() + " " + playerOne.getStringUUID(),
                            opSource
                    );
                } catch (CommandSyntaxException e) {
                    helper.fail("Failed debug nature set for " + nature.getId() + ": " + e.getMessage());
                    return;
                }
                helper.assertTrue(
                        NatureAssignmentService.getAssignedNature(playerOne).orElse(null) == nature,
                        "Debug set failed for " + nature.getId()
                );
                helper.assertFalse(
                        NatureAssignmentService.getNatureData(playerTwo).hasNature(),
                        "Setting playerOne must not affect playerTwo"
                );
            }

            // Debug get command succeeds
            try {
                dispatcher.execute("anankor debug nature get " + playerOne.getStringUUID(), opSource);
            } catch (CommandSyntaxException e) {
                helper.fail("Debug nature get failed: " + e.getMessage());
                return;
            }

            // Invalid nature rejected
            boolean invalidCmdFailed = false;
            try {
                dispatcher.execute("anankor debug nature set ice", opSource);
            } catch (CommandSyntaxException expected) {
                invalidCmdFailed = true;
            }
            helper.assertTrue(invalidCmdFailed, "Invalid nature command argument 'ice' must fail");

            // Unconfirmed clear rejected
            boolean clearWithoutConfirmFailed = false;
            try {
                dispatcher.execute("anankor debug nature clear", opSource);
            } catch (CommandSyntaxException expected) {
                clearWithoutConfirmFailed = true;
            }
            helper.assertTrue(clearWithoutConfirmFailed, "Unconfirmed 'clear' without 'confirm' must fail");
            helper.assertTrue(
                    NatureAssignmentService.getNatureData(playerOne).hasNature(),
                    "playerOne Nature must survive unconfirmed clear"
            );

            // Confirmed clear succeeds for target player only
            try {
                dispatcher.execute("anankor debug nature clear confirm " + playerOne.getStringUUID(), opSource);
            } catch (CommandSyntaxException e) {
                helper.fail("Confirmed clear failed: " + e.getMessage());
                return;
            }
            helper.assertFalse(
                    NatureAssignmentService.getNatureData(playerOne).hasNature(),
                    "Confirmed clear must remove playerOne's assignment"
            );

            helper.succeed();
        } finally {
            server.getPlayerList().getPlayers().remove(playerOne);
            server.getPlayerList().getPlayers().remove(playerTwo);
        }
    }

    private static void testRevealGating(GameTestHelper helper) {
        ServerPlayer player = createTestPlayer(helper.getLevel(), "test_reveal");
        List<UUID> revealRequests = new ArrayList<>();
        NatureAssignmentService.setRevealObserverForTesting((target, delivered) -> revealRequests.add(target.getUUID()));
        try {
            // Login unassigned -> no reveal
            PlayerNatureEvents.onPlayerLoggedIn(new PlayerEvent.PlayerLoggedInEvent(player));
            helper.assertTrue(revealRequests.isEmpty(), "Unassigned login must not request reveal");

            // Assign without reveal -> no reveal
            NatureAssignmentService.assignDebugNature(player, Nature.LIGHT, false);
            helper.assertTrue(revealRequests.isEmpty(), "Assignment with triggerReveal=false must not request reveal");

            // Reconnect with existing assignment -> no reveal
            PlayerNatureEvents.onPlayerLoggedIn(new PlayerEvent.PlayerLoggedInEvent(player));
            helper.assertTrue(revealRequests.isEmpty(), "Reconnect with existing Nature must not replay reveal");

            // Explicit reveal assignment -> triggers exactly once for that player
            NatureAssignmentService.assignDebugNature(player, Nature.DARK, true);
            helper.assertTrue(
                    revealRequests.size() == 1 && revealRequests.getFirst().equals(player.getUUID()),
                    "Explicit triggerReveal=true must trigger reveal once for owning player"
            );

            // Clearing then calling triggerRevealIfAssigned -> must not trigger
            NatureAssignmentService.clearNature(player, true);
            boolean triggeredWhenUnassigned = NatureAssignmentService.triggerRevealIfAssigned(player);
            helper.assertFalse(triggeredWhenUnassigned, "Unassigned player must not reveal");
            helper.assertTrue(revealRequests.size() == 1, "Unassigned triggerRevealIfAssigned must not fire");

            helper.succeed();
        } finally {
            NatureAssignmentService.setRevealObserverForTesting(null);
        }
    }

    private static void testRespawnAndAbility(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer oldPlayer = createTestPlayer(level, "test_ability_old");
        FluxApi.setCurrentFlux(oldPlayer, 100.0F);

        // Unassigned player cannot cast Fireball
        FireballAbility.tryActivate(oldPlayer);
        helper.assertTrue(
                Math.abs(FluxApi.getCurrentFlux(oldPlayer) - 100.0F) < 0.01F,
                "Unassigned player must not consume Flux casting Fireball"
        );

        // Assigned FIRE player can cast Fireball
        NatureAssignmentService.assignDebugNature(oldPlayer, Nature.FIRE, false);
        FireballAbility.tryActivate(oldPlayer);
        helper.assertTrue(
                Math.abs(FluxApi.getCurrentFlux(oldPlayer) - (100.0F - FireballAbility.FLUX_COST)) < 0.01F,
                "FIRE player must activate Fireball and consume 15 Flux"
        );
        FireballAbility.clearCooldown(oldPlayer);

        // Death / Respawn clone copies assignment without erasing or duplicating
        NatureAssignmentService.assignDebugNature(oldPlayer, Nature.EARTH, false);
        ServerPlayer respawned = createTestPlayer(level, "test_ability_respawn");
        respawned.copyAttachmentsFrom(oldPlayer, true);
        PlayerNatureEvents.onPlayerRespawn(new PlayerEvent.PlayerRespawnEvent(respawned, false));

        PlayerNatureData copied = NatureAssignmentService.getNatureData(respawned);
        helper.assertTrue(
                copied.natures().size() == 1 && copied.primaryNature().orElse(null) == Nature.EARTH,
                "Death respawn must preserve single EARTH Nature without duplication"
        );

        // Unassigned death respawn stays unassigned
        ServerPlayer unassignedOld = createTestPlayer(level, "test_unassigned_old");
        ServerPlayer unassignedRespawn = createTestPlayer(level, "test_unassigned_respawn");
        unassignedRespawn.copyAttachmentsFrom(unassignedOld, true);
        PlayerNatureEvents.onPlayerRespawn(new PlayerEvent.PlayerRespawnEvent(unassignedRespawn, false));
        helper.assertFalse(
                NatureAssignmentService.getNatureData(unassignedRespawn).hasNature(),
                "Unassigned player must remain unassigned after death respawn"
        );

        helper.succeed();
    }
}
