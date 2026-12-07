package com.anankor.mod.flux;

import com.anankor.mod.ability.ChainLightningAbility;
import com.anankor.mod.ability.CursebrandAbility;
import com.anankor.mod.ability.FireballAbility;
import com.anankor.mod.ability.RadiantLanceAbility;
import com.anankor.mod.ability.RiftStepAbility;
import com.anankor.mod.ability.StoneGuardAbility;
import com.anankor.mod.ability.WaterWhipAbility;
import com.anankor.mod.anankor;
import com.anankor.mod.nature.Nature;
import com.anankor.mod.nature.NatureAssignmentService;
import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.Connection;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.permissions.PermissionSet;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.attachment.AttachmentSync;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.connection.ConnectionType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Automated NeoForge GameTests verifying personal Flux data compatibility,
 * capacity/generation independence, per-player generation rates, atomic consumption,
 * ability integration, debug command security, and attachment synchronization contracts.
 */
@EventBusSubscriber(modid = anankor.MODID)
public final class FluxSystemGameTests {
    public static final DeferredRegister<Consumer<GameTestHelper>> TEST_FUNCTIONS =
            DeferredRegister.create(Registries.TEST_FUNCTION, anankor.MODID);

    private static final Identifier ENV_ID = Identifier.fromNamespaceAndPath(anankor.MODID, "flux_system_env");
    private static final Identifier EMPTY_STRUCTURE = Identifier.withDefaultNamespace("empty");

    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DEFAULTS_AND_LEGACY =
            registerFn("flux_defaults_and_legacy_load", FluxSystemGameTests::testDefaultsAndLegacyLoad);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SERIALIZATION_AND_STREAM =
            registerFn("flux_serialization_and_stream_codec", FluxSystemGameTests::testSerializationAndStreamCodec);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CAPACITY_GEN_INDEPENDENCE =
            registerFn("flux_capacity_generation_independence", FluxSystemGameTests::testCapacityAndGenerationIndependence);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MULTIPLAYER_GEN_AND_CAP =
            registerFn("flux_multiplayer_generation_and_cap", FluxSystemGameTests::testMultiplayerGenerationAndCap);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> INVALID_RATES_AND_CONSUMPTION =
            registerFn("flux_invalid_rates_and_no_overdraft", FluxSystemGameTests::testInvalidRatesAndNoOverdraft);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ABILITIES_COMPATIBILITY =
            registerFn("flux_all_abilities_compatibility", FluxSystemGameTests::testAbilitiesCompatibility);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COMMANDS_SYNC_AND_RESPAWN =
            registerFn("flux_debug_commands_sync_and_respawn", FluxSystemGameTests::testCommandsSyncAndRespawn);

    private FluxSystemGameTests() {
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

        registerTest(event, env, DEFAULTS_AND_LEGACY);
        registerTest(event, env, SERIALIZATION_AND_STREAM);
        registerTest(event, env, CAPACITY_GEN_INDEPENDENCE);
        registerTest(event, env, MULTIPLAYER_GEN_AND_CAP);
        registerTest(event, env, INVALID_RATES_AND_CONSUMPTION);
        registerTest(event, env, ABILITIES_COMPATIBILITY);
        registerTest(event, env, COMMANDS_SYNC_AND_RESPAWN);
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
        MinecraftServer server = level.getServer();
        GameProfile profile = new GameProfile(UUID.randomUUID(), name);
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(profile, false);
        ServerPlayer player = new ServerPlayer(server, level, profile, cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        player.connection = new ServerGamePacketListenerImpl(server, connection, player, cookie);
        return player;
    }

    private static void assertApprox(GameTestHelper helper, float actual, float expected, String label) {
        helper.assertTrue(
                Math.abs(actual - expected) < 0.001F,
                label + " expected " + expected + " but was " + actual
        );
    }

    private static void testDefaultsAndLegacyLoad(GameTestHelper helper) {
        ServerPlayer player = createTestPlayer(helper.getLevel(), "flux_default");
        PlayerFluxData initial = FluxApi.getData(player);
        assertApprox(helper, initial.currentFlux(), 100.0F, "default currentFlux");
        assertApprox(helper, initial.baseMaxFlux(), 100.0F, "default baseMaxFlux");
        assertApprox(helper, initial.bonusMaxFlux(), 0.0F, "default bonusMaxFlux");
        assertApprox(helper, initial.maxFlux(), 100.0F, "default maxFlux");
        assertApprox(helper, initial.baseGenerationPerSecond(), 5.0F, "default baseGen");
        assertApprox(helper, initial.bonusGenerationPerSecond(), 0.0F, "default bonusGen");
        assertApprox(helper, initial.effectiveGenerationPerSecond(), 5.0F, "default effectiveGen");

        // Legacy NBT without base_generation_per_second / bonus_generation_per_second
        Tag legacyNbt = NbtOps.INSTANCE.createMap(Map.of(
                NbtOps.INSTANCE.createString("current_flux"), NbtOps.INSTANCE.createFloat(42.5F),
                NbtOps.INSTANCE.createString("base_max_flux"), NbtOps.INSTANCE.createFloat(150.0F),
                NbtOps.INSTANCE.createString("bonus_max_flux"), NbtOps.INSTANCE.createFloat(25.0F)
        ));
        PlayerFluxData legacyLoaded = PlayerFluxData.MAP_CODEC.codec()
                .parse(NbtOps.INSTANCE, legacyNbt)
                .result()
                .orElseThrow();
        assertApprox(helper, legacyLoaded.currentFlux(), 42.5F, "legacy currentFlux");
        assertApprox(helper, legacyLoaded.baseMaxFlux(), 150.0F, "legacy baseMaxFlux");
        assertApprox(helper, legacyLoaded.bonusMaxFlux(), 25.0F, "legacy bonusMaxFlux");
        assertApprox(helper, legacyLoaded.maxFlux(), 175.0F, "legacy maxFlux");
        assertApprox(helper, legacyLoaded.baseGenerationPerSecond(), 5.0F, "legacy fallback baseGen");
        assertApprox(helper, legacyLoaded.bonusGenerationPerSecond(), 0.0F, "legacy fallback bonusGen");
        assertApprox(helper, legacyLoaded.effectiveGenerationPerSecond(), 5.0F, "legacy fallback effectiveGen");

        helper.succeed();
    }

    private static void testSerializationAndStreamCodec(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        PlayerFluxData original = new PlayerFluxData(62.5F, 180.0F, 40.0F, 8.25F, 1.75F);

        Tag nbt = PlayerFluxData.MAP_CODEC.codec().encodeStart(NbtOps.INSTANCE, original).result().orElseThrow();
        PlayerFluxData nbtDecoded = PlayerFluxData.MAP_CODEC.codec().parse(NbtOps.INSTANCE, nbt).result().orElseThrow();
        helper.assertTrue(nbtDecoded.equals(original), "NBT MAP_CODEC round-trip must preserve all 5 fields");

        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(
                Unpooled.buffer(),
                level.registryAccess(),
                ConnectionType.NEOFORGE
        );
        try {
            PlayerFluxData.STREAM_CODEC.encode(buf, original);
            PlayerFluxData streamDecoded = PlayerFluxData.STREAM_CODEC.decode(buf);
            helper.assertTrue(streamDecoded.equals(original), "STREAM_CODEC round-trip must preserve all 5 fields");
        } finally {
            buf.release();
        }

        helper.succeed();
    }

    private static void testCapacityAndGenerationIndependence(GameTestHelper helper) {
        ServerPlayer player = createTestPlayer(helper.getLevel(), "flux_indep");
        FluxApi.setCurrentFlux(player, 50.0F);

        // Changing generation does not touch capacity or current Flux
        FluxApi.setBaseGenerationPerSecond(player, 12.0F);
        FluxApi.setBonusGenerationPerSecond(player, 3.5F);
        PlayerFluxData afterGenChange = FluxApi.getData(player);
        assertApprox(helper, afterGenChange.effectiveGenerationPerSecond(), 15.5F, "updated effectiveGen");
        assertApprox(helper, afterGenChange.baseMaxFlux(), 100.0F, "baseMax unchanged by gen edit");
        assertApprox(helper, afterGenChange.bonusMaxFlux(), 0.0F, "bonusMax unchanged by gen edit");
        assertApprox(helper, afterGenChange.maxFlux(), 100.0F, "maxFlux unchanged by gen edit");
        assertApprox(helper, afterGenChange.currentFlux(), 50.0F, "currentFlux unchanged by gen edit");

        // Changing capacity does not touch generation
        FluxApi.setBaseMaxFlux(player, 220.0F);
        FluxApi.setBonusMaxFlux(player, 30.0F);
        PlayerFluxData afterCapChange = FluxApi.getData(player);
        assertApprox(helper, afterCapChange.maxFlux(), 250.0F, "updated maxFlux");
        assertApprox(helper, afterCapChange.baseGenerationPerSecond(), 12.0F, "baseGen unchanged by cap edit");
        assertApprox(helper, afterCapChange.bonusGenerationPerSecond(), 3.5F, "bonusGen unchanged by cap edit");
        assertApprox(helper, afterCapChange.effectiveGenerationPerSecond(), 15.5F, "effectiveGen unchanged by cap edit");

        helper.succeed();
    }

    private static void testMultiplayerGenerationAndCap(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer slowPlayer = createTestPlayer(level, "flux_slow");
        ServerPlayer fastPlayer = createTestPlayer(level, "flux_fast");

        FluxApi.setCurrentFlux(slowPlayer, 0.0F);
        FluxApi.setBaseGenerationPerSecond(slowPlayer, 2.0F);

        FluxApi.setCurrentFlux(fastPlayer, 0.0F);
        FluxApi.setBaseMaxFlux(fastPlayer, 12.0F);
        FluxApi.setBaseGenerationPerSecond(fastPlayer, 10.0F);

        // Simulate 20 ticks (1 second) through PlayerFluxEvents -> FluxGenerationService
        for (int tick = 1; tick <= 20; tick++) {
            slowPlayer.tickCount = tick;
            fastPlayer.tickCount = tick;
            PlayerFluxEvents.onPlayerTickPost(new PlayerTickEvent.Post(slowPlayer));
            PlayerFluxEvents.onPlayerTickPost(new PlayerTickEvent.Post(fastPlayer));
        }

        assertApprox(helper, FluxApi.getCurrentFlux(slowPlayer), 2.0F, "slowPlayer after 20 ticks");
        assertApprox(helper, FluxApi.getCurrentFlux(fastPlayer), 10.0F, "fastPlayer after 20 ticks");

        // Another 20 ticks caps fastPlayer cleanly at maxFlux (12.0)
        for (int tick = 21; tick <= 40; tick++) {
            fastPlayer.tickCount = tick;
            PlayerFluxEvents.onPlayerTickPost(new PlayerTickEvent.Post(fastPlayer));
        }
        assertApprox(helper, FluxApi.getCurrentFlux(fastPlayer), 12.0F, "fastPlayer capped at maxFlux");

        helper.succeed();
    }

    private static void testInvalidRatesAndNoOverdraft(GameTestHelper helper) {
        // Direct record validation rejects negative, NaN, and Infinity
        PlayerFluxData sanitized = new PlayerFluxData(Float.NaN, -10.0F, Float.POSITIVE_INFINITY, -3.0F, Float.NaN);
        assertApprox(helper, sanitized.currentFlux(), 0.0F, "sanitized NaN currentFlux");
        assertApprox(helper, sanitized.baseMaxFlux(), 0.0F, "sanitized negative baseMaxFlux");
        assertApprox(helper, sanitized.bonusMaxFlux(), 0.0F, "sanitized infinite bonusMaxFlux");
        assertApprox(helper, sanitized.baseGenerationPerSecond(), 0.0F, "sanitized negative baseGen");
        assertApprox(helper, sanitized.bonusGenerationPerSecond(), 0.0F, "sanitized NaN bonusGen");
        assertApprox(helper, sanitized.effectiveGenerationPerSecond(), 0.0F, "sanitized effectiveGen");

        // Negative bonus generation cannot drive effective rate below zero
        PlayerFluxData negNetGen = new PlayerFluxData(50.0F, 100.0F, 0.0F, 5.0F, -20.0F);
        assertApprox(helper, negNetGen.effectiveGenerationPerSecond(), 0.0F, "clamped negative effectiveGen");
        assertApprox(helper, FluxGenerationService.calculateGenerationForTicks(negNetGen, 20), 0.0F, "zero generation for negative net rate");
        assertApprox(helper, FluxGenerationService.calculateGenerationForTicks(PlayerFluxData.DEFAULT, 0), 0.0F, "zero generation for 0 ticks");
        assertApprox(helper, FluxGenerationService.calculateGenerationForTicks(PlayerFluxData.DEFAULT, -5), 0.0F, "zero generation for negative ticks");

        ServerPlayer player = createTestPlayer(helper.getLevel(), "flux_guard");
        FluxApi.setCurrentFlux(player, 10.0F);
        FluxApi.setBaseGenerationPerSecond(player, -4.0F);
        FluxApi.setBaseGenerationPerSecond(player, Float.NaN);
        FluxApi.setBaseGenerationPerSecond(player, Float.POSITIVE_INFINITY);
        FluxApi.setBonusGenerationPerSecond(player, Float.NEGATIVE_INFINITY);
        assertApprox(helper, FluxApi.getBaseGenerationPerSecond(player), 5.0F, "invalid baseGen ignored");
        assertApprox(helper, FluxApi.getBonusGenerationPerSecond(player), 0.0F, "invalid bonusGen ignored");

        // Insufficient consumption rejected atomically without overdraft
        helper.assertFalse(FluxApi.consumeFlux(player, 25.0F), "Insufficient Flux consumption must be rejected");
        helper.assertFalse(FluxApi.consumeFlux(player, -1.0F), "Negative Flux consumption must be rejected");
        helper.assertFalse(FluxApi.consumeFlux(player, Float.NaN), "NaN Flux consumption must be rejected");
        assertApprox(helper, FluxApi.getCurrentFlux(player), 10.0F, "currentFlux preserved after rejected consumption");

        helper.succeed();
    }

    private static void testAbilitiesCompatibility(GameTestHelper helper) {
        // Verify preserved cost constants across all seven abilities
        assertApprox(helper, FireballAbility.FLUX_COST, 15.0F, "Fireball cost");
        assertApprox(helper, WaterWhipAbility.FLUX_COST, 12.0F, "Water Whip cost");
        assertApprox(helper, StoneGuardAbility.FLUX_COST, 16.0F, "Stone Guard cost");
        assertApprox(helper, RiftStepAbility.FLUX_COST, 20.0F, "Rift Step cost");
        assertApprox(helper, ChainLightningAbility.FLUX_COST, 18.0F, "Chain Lightning cost");
        assertApprox(helper, RadiantLanceAbility.FLUX_PER_CHARGE_TICK, 0.5F, "Radiant Lance per-tick cost");
        assertApprox(helper, CursebrandAbility.FLUX_COST, 14.0F, "Cursebrand cost");

        ServerPlayer player = createTestPlayer(helper.getLevel(), "flux_abilities");
        FluxApi.setCurrentFlux(player, 100.0F);

        // Unassigned player must not spend Flux on any of the seven abilities
        FireballAbility.tryActivate(player);
        WaterWhipAbility.tryActivate(player);
        StoneGuardAbility.tryActivate(player);
        RiftStepAbility.tryActivate(player);
        ChainLightningAbility.tryActivate(player);
        RadiantLanceAbility.startCharge(player);
        CursebrandAbility.tryActivate(player);
        assertApprox(helper, FluxApi.getCurrentFlux(player), 100.0F, "unassigned player cannot consume Flux");

        // Assigned FIRE casts Fireball (15 Flux); wrong-Nature abilities still do not spend Flux
        NatureAssignmentService.assignDebugNature(player, Nature.FIRE, false);
        WaterWhipAbility.tryActivate(player);
        assertApprox(helper, FluxApi.getCurrentFlux(player), 100.0F, "wrong Nature blocked");
        FireballAbility.tryActivate(player);
        assertApprox(helper, FluxApi.getCurrentFlux(player), 85.0F, "FIRE player consumed 15 Flux");
        FireballAbility.clearCooldown(player);

        // Assigned WATER casts Water Whip (12 Flux)
        NatureAssignmentService.assignDebugNature(player, Nature.WATER, false);
        WaterWhipAbility.tryActivate(player);
        assertApprox(helper, FluxApi.getCurrentFlux(player), 73.0F, "WATER player consumed 12 Flux");
        WaterWhipAbility.clearCooldown(player);

        // Assigned EARTH with < 16 Flux blocked for Stone Guard
        NatureAssignmentService.assignDebugNature(player, Nature.EARTH, false);
        FluxApi.setCurrentFlux(player, 10.0F);
        StoneGuardAbility.tryActivate(player);
        assertApprox(helper, FluxApi.getCurrentFlux(player), 10.0F, "Stone Guard blocked when Flux < 16");

        helper.succeed();
    }

    private static void testCommandsSyncAndRespawn(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        ServerPlayer playerOne = createTestPlayer(level, "flux_cmd_1");
        ServerPlayer playerTwo = createTestPlayer(level, "flux_cmd_2");
        CommandDispatcher<CommandSourceStack> dispatcher = server.getCommands().getDispatcher();

        // Permission enforcement
        CommandSourceStack noPerm = playerOne.createCommandSourceStack().withPermission(PermissionSet.NO_PERMISSIONS);
        for (String cmd : List.of(
                "anankor debug flux inspect",
                "anankor debug flux gen set 9",
                "anankor debug flux gen bonus 2",
                "anankor debug flux cap base 150",
                "anankor debug flux cap bonus 25"
        )) {
            boolean blocked = false;
            try {
                dispatcher.execute(cmd, noPerm);
            } catch (CommandSyntaxException expected) {
                blocked = true;
            }
            helper.assertTrue(blocked, "Unauthorized debug command must fail: " + cmd);
        }

        // Op debug commands succeed and remain isolated per target
        CommandSourceStack opSource = playerOne.createCommandSourceStack().withPermission(LevelBasedPermissionSet.GAMEMASTER);
        try {
            dispatcher.execute("anankor debug flux gen set 7.5 @s", opSource);
            dispatcher.execute("anankor debug flux gen bonus 2.5 @s", opSource);
            dispatcher.execute("anankor debug flux cap base 150 @s", opSource);
            dispatcher.execute("anankor debug flux cap bonus 50 @s", opSource);
            dispatcher.execute("anankor debug flux set 80 @s", opSource);
            dispatcher.execute("anankor debug flux inspect @s", opSource);
            dispatcher.execute("anankor debug flux inspect", opSource);
        } catch (CommandSyntaxException e) {
            helper.fail("Debug flux command failed: " + e.getMessage());
            return;
        }

        PlayerFluxData p1 = FluxApi.getData(playerOne);
        PlayerFluxData p2 = FluxApi.getData(playerTwo);
        assertApprox(helper, p1.baseGenerationPerSecond(), 7.5F, "p1 baseGen");
        assertApprox(helper, p1.bonusGenerationPerSecond(), 2.5F, "p1 bonusGen");
        assertApprox(helper, p1.effectiveGenerationPerSecond(), 10.0F, "p1 effectiveGen");
        assertApprox(helper, p1.maxFlux(), 200.0F, "p1 maxFlux");
        assertApprox(helper, p1.currentFlux(), 80.0F, "p1 currentFlux");
        assertApprox(helper, p2.effectiveGenerationPerSecond(), 5.0F, "p2 unaffected effectiveGen");
        assertApprox(helper, p2.maxFlux(), 100.0F, "p2 unaffected maxFlux");

        // Sync registry contract & death/respawn copy preservation
        helper.assertTrue(
                AttachmentSync.SYNCED_ATTACHMENT_TYPES.containsKey(Identifier.fromNamespaceAndPath(anankor.MODID, "player_flux")),
                "player_flux attachment must be registered for client sync"
        );

        ServerPlayer respawned = createTestPlayer(level, "flux_respawn");
        respawned.copyAttachmentsFrom(playerOne, true);
        PlayerFluxData cloned = FluxApi.getData(respawned);
        helper.assertTrue(cloned.equals(p1), "Death clone must preserve existing copyOnDeath Flux attributes");

        helper.succeed();
    }
}
