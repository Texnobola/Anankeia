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
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.attachment.AttachmentSync;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.connection.ConnectionType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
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
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PIPELINE_AND_REJECTIONS =
            registerFn("flux_consumption_pipeline_and_rejections", FluxSystemGameTests::testConsumptionPipelineAndRejections);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CONTEXTUAL_SOURCES_AND_HOOKS =
            registerFn("flux_contextual_ability_sources_and_extensions", FluxSystemGameTests::testContextualAbilitySourcesAndExtensions);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> REFINEMENT_ISOLATION_AND_AUTHORITY =
            registerFn("flux_refinement_isolation_and_server_authority", FluxSystemGameTests::testRefinementIsolationAndServerAuthority);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ACCOUNTING_AND_PREVIEW_SEMANTICS =
            registerFn("flux_accounting_and_preview_semantics", FluxSystemGameTests::testAccountingAndPreviewSemantics);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RADIANT_LANCE_REFUND_SEMANTICS =
            registerFn("flux_radiant_lance_refund_semantics", FluxSystemGameTests::testRadiantLanceRefundSemantics);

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
        registerTest(event, env, PIPELINE_AND_REJECTIONS);
        registerTest(event, env, CONTEXTUAL_SOURCES_AND_HOOKS);
        registerTest(event, env, REFINEMENT_ISOLATION_AND_AUTHORITY);
        registerTest(event, env, ACCOUNTING_AND_PREVIEW_SEMANTICS);
        registerTest(event, env, RADIANT_LANCE_REFUND_SEMANTICS, 60);
    }

    private static void registerTest(
            RegisterGameTestsEvent event,
            Holder<TestEnvironmentDefinition<?>> env,
            DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> fnHolder
    ) {
        registerTest(event, env, fnHolder, 20);
    }

    private static void registerTest(
            RegisterGameTestsEvent event,
            Holder<TestEnvironmentDefinition<?>> env,
            DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> fnHolder,
            int maxTicks
    ) {
        ResourceKey<Consumer<GameTestHelper>> fnKey = fnHolder.getKey();
        if (fnKey == null) {
            return;
        }
        event.registerTest(
                fnHolder.getId(),
                new FunctionGameTestInstance(
                        fnKey,
                        new TestData<>(env, EMPTY_STRUCTURE, maxTicks, 0, true)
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

    private static void testConsumptionPipelineAndRejections(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = createTestPlayer(level, "flux_pipeline");
        FluxApi.resetPipelineDefaults();

        try {
            // Neutral defaults check
            FluxRefinementProvider.FluxEfficiencyProfile neutralProfile =
                    FluxApi.getRefinementProvider().getEfficiencyProfile(player, FireballAbility.FLUX_USAGE_CONTEXT);
            helper.assertFalse(neutralProfile.configured(), "Neutral refinement profile must start unconfigured");
            assertApprox(helper, neutralProfile.wasteFactor(), 0.0F, "Neutral waste factor");
            helper.assertFalse(
                    FluxApi.canPerceiveLeakage(
                            player,
                            new FluxLeakageContext(
                                    player,
                                    level,
                                    Vec3.ZERO,
                                    FireballAbility.FLUX_USAGE_CONTEXT,
                                    1.0F,
                                    FluxLeakageContext.EnvironmentalReception.UNSPECIFIED
                            )
                    ),
                    "Unconfigured sensory policy must hide leakage"
            );

            // Default policy preserves original cost and does not trigger leakage
            List<FluxLeakageContext> unexpectedLeakage = new ArrayList<>();
            FluxApi.setLeakageSink(unexpectedLeakage::add);
            FluxApi.setCurrentFlux(player, 50.0F);

            FluxConsumptionResult okResult = FluxApi.consumeFlux(player, FireballAbility.FLUX_USAGE_CONTEXT);
            helper.assertTrue(okResult.succeeded(), "Valid contextual consume must succeed");
            assertApprox(helper, okResult.requestedBaseCost(), 15.0F, "requestedBaseCost");
            assertApprox(helper, okResult.calculatedCharge(), 15.0F, "calculatedCharge");
            assertApprox(helper, okResult.actualConsumed(), 15.0F, "actualConsumed");
            assertApprox(helper, okResult.leakedFlux(), 0.0F, "neutral leakedFlux");
            helper.assertFalse(okResult.hasLeakage(), "Neutral policy must report no leakage");
            helper.assertTrue(okResult.rejectionReason() == null, "Successful result must have null rejectionReason");
            assertApprox(helper, FluxApi.getCurrentFlux(player), 35.0F, "remaining Flux after contextual consume");
            helper.assertTrue(unexpectedLeakage.isEmpty(), "Neutral policy must not invoke leakage sink");

            // Backward-compatible legacy consumeFlux behaves identically
            helper.assertTrue(FluxApi.consumeFlux(player, 5.0F), "Legacy consumeFlux must deduct 5.0");
            assertApprox(helper, FluxApi.getCurrentFlux(player), 30.0F, "remaining Flux after legacy consume");

            // Zero cost succeeds without deducting
            FluxConsumptionResult zeroResult = FluxApi.consumeFlux(player, FluxUsageContext.unspecified(0.0F));
            helper.assertTrue(zeroResult.succeeded(), "Zero cost consume must succeed");
            assertApprox(helper, zeroResult.actualConsumed(), 0.0F, "zero actualConsumed");
            assertApprox(helper, FluxApi.getCurrentFlux(player), 30.0F, "Flux unchanged for zero cost");

            // Insufficient Flux rejected cleanly
            FluxConsumptionResult insufficient = FluxApi.consumeFlux(
                    player,
                    FluxUsageContext.abilityActivation(RiftStepAbility.FLUX_SOURCE_ID, 40.0F)
            );
            helper.assertFalse(insufficient.succeeded(), "Insufficient Flux must reject");
            helper.assertTrue(
                    insufficient.rejectionReason() == FluxConsumptionResult.RejectionReason.INSUFFICIENT_FLUX,
                    "Insufficient rejection reason"
            );
            assertApprox(helper, insufficient.requestedBaseCost(), 40.0F, "rejected requestedBaseCost");
            assertApprox(helper, insufficient.calculatedCharge(), 40.0F, "rejected calculatedCharge");
            assertApprox(helper, insufficient.actualConsumed(), 0.0F, "rejected actualConsumed");
            helper.assertFalse(insufficient.hasLeakage(), "Rejected consume cannot have leakage");
            assertApprox(helper, FluxApi.getCurrentFlux(player), 30.0F, "Flux untouched on insufficient rejection");

            // Negative, NaN, and infinite costs rejected cleanly
            for (float badCost : new float[]{-1.0F, Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY}) {
                FluxConsumptionResult badResult = FluxApi.consumeFlux(
                        player,
                        FluxUsageContext.abilityActivation(FireballAbility.FLUX_SOURCE_ID, badCost)
                );
                helper.assertFalse(badResult.succeeded(), "Invalid cost must reject: " + badCost);
                helper.assertTrue(
                        badResult.rejectionReason() == FluxConsumptionResult.RejectionReason.INVALID_COST,
                        "Invalid cost rejection reason for " + badCost
                );
                assertApprox(helper, badResult.actualConsumed(), 0.0F, "no consumption on invalid cost");
            }
            assertApprox(helper, FluxApi.getCurrentFlux(player), 30.0F, "Flux untouched after invalid costs");

            // Null player/context rejected with INVALID_CONTEXT
            FluxConsumptionResult nullContext = FluxApi.consumeFlux(player, (FluxUsageContext) null);
            helper.assertFalse(nullContext.succeeded(), "Null context must reject");
            helper.assertTrue(
                    nullContext.rejectionReason() == FluxConsumptionResult.RejectionReason.INVALID_CONTEXT,
                    "Null context rejection reason"
            );

            // Bad policy output (negative or NaN charge) rejected safely
            FluxConsumptionResult badPolicyResult = FluxApi.consumeFlux(
                    player,
                    FireballAbility.FLUX_USAGE_CONTEXT,
                    (p, ctx, prof) -> new FluxConsumptionPolicy.Calculation(-5.0F, 0.0F),
                    FluxRefinementProvider.NEUTRAL,
                    FluxLeakageSink.NO_OP
            );
            helper.assertFalse(badPolicyResult.succeeded(), "Negative policy calculation must reject");
            helper.assertTrue(
                    badPolicyResult.rejectionReason() == FluxConsumptionResult.RejectionReason.INVALID_COST,
                    "Negative policy output rejection reason"
            );
            assertApprox(helper, FluxApi.getCurrentFlux(player), 30.0F, "Flux untouched after rejected policy output");

            helper.succeed();
        } finally {
            FluxApi.resetPipelineDefaults();
        }
    }

    private static void testContextualAbilitySourcesAndExtensions(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer caster = createTestPlayer(level, "flux_sources");
        caster.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new net.minecraft.core.BlockPos(2, 2, 2))));
        caster.setXRot(0.0F);
        caster.setYRot(0.0F);

        // Verify exact source identifiers across all 7 abilities
        helper.assertTrue(FireballAbility.FLUX_SOURCE_ID.toString().equals("anankor:fireball"), "fireball sourceId");
        helper.assertTrue(WaterWhipAbility.FLUX_SOURCE_ID.toString().equals("anankor:water_whip"), "water_whip sourceId");
        helper.assertTrue(StoneGuardAbility.FLUX_SOURCE_ID.toString().equals("anankor:stone_guard"), "stone_guard sourceId");
        helper.assertTrue(RiftStepAbility.FLUX_SOURCE_ID.toString().equals("anankor:rift_step"), "rift_step sourceId");
        helper.assertTrue(ChainLightningAbility.FLUX_SOURCE_ID.toString().equals("anankor:chain_lightning"), "chain_lightning sourceId");
        helper.assertTrue(RadiantLanceAbility.FLUX_SOURCE_ID.toString().equals("anankor:radiant_lance"), "radiant_lance sourceId");
        helper.assertTrue(CursebrandAbility.FLUX_SOURCE_ID.toString().equals("anankor:cursebrand"), "cursebrand sourceId");

        // Verify all 7 contextual descriptors directly
        List<FluxUsageContext> sevenContexts = List.of(
                FireballAbility.FLUX_USAGE_CONTEXT,
                WaterWhipAbility.FLUX_USAGE_CONTEXT,
                StoneGuardAbility.FLUX_USAGE_CONTEXT,
                RiftStepAbility.FLUX_USAGE_CONTEXT,
                ChainLightningAbility.FLUX_USAGE_CONTEXT,
                RadiantLanceAbility.FLUX_CHARGE_TICK_CONTEXT,
                CursebrandAbility.FLUX_USAGE_CONTEXT
        );
        helper.assertTrue(
                RadiantLanceAbility.FLUX_CHARGE_TICK_CONTEXT.usageKind() == FluxUsageContext.UsageKind.CHANNELED_TICK,
                "Radiant Lance uses CHANNELED_TICK usageKind"
        );
        for (FluxUsageContext ctx : sevenContexts) {
            FluxApi.setCurrentFlux(caster, 100.0F);
            FluxConsumptionResult res = FluxApi.consumeFlux(caster, ctx);
            helper.assertTrue(res.succeeded() && res.context().sourceId().equals(ctx.sourceId()),
                    "Contextual consumption preserves sourceId " + ctx.sourceId());
            assertApprox(helper, res.actualConsumed(), ctx.requestedBaseCost(), "Neutral charge for " + ctx.sourceId());
        }

        // Capture live source IDs emitted by executing abilities through the installed policy
        List<Identifier> observedSources = new ArrayList<>();
        FluxApi.setConsumptionPolicy((p, ctx, provider) -> {
            observedSources.add(ctx.sourceId());
            return FluxConsumptionPolicy.NEUTRAL.calculate(p, ctx, provider);
        });

        Zombie lightningTarget = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
        Zombie curseTarget = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
        try {
            if (lightningTarget != null) {
                Vec3 ahead = caster.getEyePosition().add(caster.getLookAngle().normalize().scale(4.0));
                lightningTarget.setPos(ahead.x, caster.getY(), ahead.z);
                level.addFreshEntity(lightningTarget);
            }

            FluxApi.setCurrentFlux(caster, 100.0F);
            NatureAssignmentService.assignDebugNature(caster, Nature.FIRE, false);
            FireballAbility.tryActivate(caster);
            FireballAbility.clearCooldown(caster);

            NatureAssignmentService.assignDebugNature(caster, Nature.WATER, false);
            WaterWhipAbility.tryActivate(caster);
            WaterWhipAbility.clearCooldown(caster);

            NatureAssignmentService.assignDebugNature(caster, Nature.EARTH, false);
            StoneGuardAbility.tryActivate(caster);
            StoneGuardAbility.clearCooldown(caster);

            FluxApi.setCurrentFlux(caster, 100.0F);
            NatureAssignmentService.assignDebugNature(caster, Nature.SPACE, false);
            RiftStepAbility.tryActivate(caster);
            RiftStepAbility.clearCooldown(caster);

            if (lightningTarget != null) {
                Vec3 aheadNow = caster.getEyePosition().add(caster.getLookAngle().normalize().scale(4.0));
                lightningTarget.setPos(aheadNow.x, caster.getY(), aheadNow.z);
            }
            NatureAssignmentService.assignDebugNature(caster, Nature.ELECTRICITY, false);
            ChainLightningAbility.tryActivate(caster);
            ChainLightningAbility.clearCooldown(caster);

            NatureAssignmentService.assignDebugNature(caster, Nature.LIGHT, false);
            RadiantLanceAbility.startCharge(caster);
            caster.tickCount = 1;
            RadiantLanceAbility.onPlayerTickPost(new PlayerTickEvent.Post(caster));
            RadiantLanceAbility.releaseCharge(caster);
            RadiantLanceAbility.clearCooldown(caster);

            if (curseTarget != null) {
                Vec3 aheadCurse = caster.getEyePosition().add(caster.getLookAngle().normalize().scale(4.0));
                curseTarget.setPos(aheadCurse.x, caster.getY(), aheadCurse.z);
                level.addFreshEntity(curseTarget);
            }
            NatureAssignmentService.assignDebugNature(caster, Nature.DARK, false);
            CursebrandAbility.tryActivate(caster);
            CursebrandAbility.clearCooldown(caster);

            Set<Identifier> distinctObserved = Set.copyOf(observedSources);
            helper.assertTrue(distinctObserved.contains(FireballAbility.FLUX_SOURCE_ID), "Fireball emitted sourceId");
            helper.assertTrue(distinctObserved.contains(WaterWhipAbility.FLUX_SOURCE_ID), "WaterWhip emitted sourceId");
            helper.assertTrue(distinctObserved.contains(StoneGuardAbility.FLUX_SOURCE_ID), "StoneGuard emitted sourceId");
            helper.assertTrue(distinctObserved.contains(RiftStepAbility.FLUX_SOURCE_ID), "RiftStep emitted sourceId");
            helper.assertTrue(distinctObserved.contains(ChainLightningAbility.FLUX_SOURCE_ID), "ChainLightning emitted sourceId");
            helper.assertTrue(distinctObserved.contains(RadiantLanceAbility.FLUX_SOURCE_ID), "RadiantLance emitted sourceId");
            helper.assertTrue(distinctObserved.contains(CursebrandAbility.FLUX_SOURCE_ID), "Cursebrand emitted sourceId");

            // Dependency-injected non-neutral test policy verifying leakage context metadata without touching live defaults
            List<FluxLeakageContext> capturedLeakage = new ArrayList<>();
            FluxApi.setCurrentFlux(caster, 100.0F);
            FluxConsumptionResult customResult = FluxApi.consumeFlux(
                    caster,
                    FireballAbility.FLUX_USAGE_CONTEXT,
                    (p, ctx, provider) -> {
                        FluxRefinementProvider.FluxEfficiencyProfile prof = provider.getEfficiencyProfile(p, ctx);
                        float leaked = prof.configured() ? ctx.requestedBaseCost() * prof.wasteFactor() : 0.0F;
                        return new FluxConsumptionPolicy.Calculation(ctx.requestedBaseCost() + leaked, leaked);
                    },
                    (p, ctx) -> new FluxRefinementProvider.FluxEfficiencyProfile(true, 0.10F),
                    capturedLeakage::add
            );
            helper.assertTrue(customResult.succeeded() && customResult.hasLeakage(), "Custom policy reports leakage");
            assertApprox(helper, customResult.actualConsumed(), 16.5F, "custom actualConsumed");
            assertApprox(helper, customResult.leakedFlux(), 1.5F, "custom leakedFlux");
            helper.assertTrue(capturedLeakage.size() == 1, "Leakage sink notified once");
            FluxLeakageContext leaked = capturedLeakage.getFirst();
            helper.assertTrue(
                    leaked.sourcePlayer() == caster
                            && leaked.level() == level
                            && leaked.sourceId().equals(FireballAbility.FLUX_SOURCE_ID)
                            && leaked.environmentalReception() == FluxLeakageContext.EnvironmentalReception.UNSPECIFIED,
                    "Leakage context captures player, level, sourceId, and unspecified reception"
            );
            helper.assertFalse(
                    FluxApi.canPerceiveLeakage(caster, leaked),
                    "Unconfigured sensory policy hides leakage even when custom leakage occurs"
            );

            helper.succeed();
        } finally {
            FluxApi.resetPipelineDefaults();
            if (lightningTarget != null) {
                lightningTarget.discard();
            }
            if (curseTarget != null) {
                curseTarget.discard();
            }
        }
    }

    private static void testRefinementIsolationAndServerAuthority(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = createTestPlayer(level, "flux_refinement_iso");
        FluxGenerationService.resetGenerationRefinementHook();

        try {
            // Generation hook fires without changing capacity, generation rate, or usage efficiency
            AtomicInteger hookCalls = new AtomicInteger();
            FluxGenerationService.setGenerationRefinementHook((p, ticks) -> {
                if (p == player && ticks == 10) {
                    hookCalls.incrementAndGet();
                }
            });

            FluxApi.setCurrentFlux(player, 20.0F);
            FluxApi.setBaseMaxFlux(player, 150.0F);
            FluxApi.setBaseGenerationPerSecond(player, 8.0F);
            float added = FluxGenerationService.applyGenerationForTicks(player, 10);
            assertApprox(helper, added, 4.0F, "10 ticks at 8/s generates 4.0");
            helper.assertTrue(hookCalls.get() == 1, "Generation refinement hook invoked once");

            // Usage efficiency consumption remains separate from generation & capacity
            FluxConsumptionResult consumed = FluxApi.consumeFlux(player, WaterWhipAbility.FLUX_USAGE_CONTEXT);
            helper.assertTrue(consumed.succeeded(), "Water Whip contextual consume succeeds");
            PlayerFluxData dataAfter = FluxApi.getData(player);
            assertApprox(helper, dataAfter.currentFlux(), 12.0F, "currentFlux after generation + consume");
            assertApprox(helper, dataAfter.baseMaxFlux(), 150.0F, "capacity preserved");
            assertApprox(helper, dataAfter.baseGenerationPerSecond(), 8.0F, "generation rate preserved");

            // Client-side rejection representation remains explicit and zero-deduction
            FluxConsumptionResult clientRejected = FluxConsumptionResult.rejected(
                    FireballAbility.FLUX_USAGE_CONTEXT,
                    0.0F,
                    FluxConsumptionResult.RejectionReason.CLIENT_SIDE
            );
            helper.assertFalse(clientRejected.succeeded(), "Client-side rejection must report failure");
            helper.assertTrue(
                    clientRejected.rejectionReason() == FluxConsumptionResult.RejectionReason.CLIENT_SIDE,
                    "Client-side rejection reason preserved"
            );
            assertApprox(helper, clientRejected.actualConsumed(), 0.0F, "Client-side rejection consumes nothing");

            helper.succeed();
        } finally {
            FluxGenerationService.resetGenerationRefinementHook();
            FluxApi.resetPipelineDefaults();
        }
    }

    private static void testAccountingAndPreviewSemantics(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = createTestPlayer(level, "flux_accounting_preview");
        FluxApi.resetPipelineDefaults();

        try {
            // 1. Neutral policy accounting: 0 leakage, refundable == actualConsumed
            FluxApi.setCurrentFlux(player, 100.0F);
            FluxConsumptionResult neutral = FluxApi.consumeFlux(player, FireballAbility.FLUX_USAGE_CONTEXT);
            helper.assertTrue(neutral.succeeded(), "Neutral consume must succeed");
            assertApprox(helper, neutral.requestedBaseCost(), 15.0F, "neutral requestedBaseCost");
            assertApprox(helper, neutral.calculatedCharge(), 15.0F, "neutral calculatedCharge");
            assertApprox(helper, neutral.actualConsumed(), 15.0F, "neutral actualConsumed");
            assertApprox(helper, neutral.leakedFlux(), 0.0F, "neutral leakedFlux");
            assertApprox(helper, neutral.refundableAmount(), 15.0F, "neutral refundableAmount");
            assertApprox(helper, FluxApi.getCurrentFlux(player), 85.0F, "Flux remaining after neutral consume");

            // 2. Positive leakage is part of actualConsumed, not an extra charge on top
            FluxConsumptionPolicy leakagePolicy = (p, ctx, provider) ->
                    new FluxConsumptionPolicy.Calculation(20.0F, 3.0F);
            List<FluxLeakageContext> sinkEvents = new ArrayList<>();
            FluxApi.setCurrentFlux(player, 100.0F);

            // Preview first with active leakage policy installed: no mutation, no leakage sink invocation
            FluxApi.setConsumptionPolicy(leakagePolicy);
            FluxApi.setLeakageSink(sinkEvents::add);

            FluxConsumptionPreview validPreview = FluxApi.previewConsumption(player, FireballAbility.FLUX_USAGE_CONTEXT);
            helper.assertTrue(validPreview.affordable(), "Preview must report affordable");
            helper.assertTrue(validPreview.hasProjectedLeakage(), "Preview carries projected leakage when policy defines it");
            assertApprox(helper, validPreview.requestedBaseCost(), 15.0F, "preview requestedBaseCost");
            assertApprox(helper, validPreview.calculatedCharge(), 20.0F, "preview calculatedCharge");
            assertApprox(helper, validPreview.projectedLeakage(), 3.0F, "preview projectedLeakage");
            assertApprox(helper, validPreview.projectedNonLeakedFlux(), 17.0F, "preview projectedNonLeakedFlux");
            helper.assertTrue(validPreview.rejectionReason() == null, "Affordable preview has null rejectionReason");
            assertApprox(helper, FluxApi.getCurrentFlux(player), 100.0F, "Preview must NOT change stored Flux");
            helper.assertTrue(sinkEvents.isEmpty(), "Preview must NOT invoke leakage sink");
            helper.assertTrue(FluxApi.canAfford(player, FireballAbility.FLUX_USAGE_CONTEXT), "canAfford delegates cleanly");

            // Execute actual consumption under the same policy: 20.0 deducted (NOT 23.0), refundable == 17.0
            FluxConsumptionResult leakedResult = FluxApi.consumeFlux(player, FireballAbility.FLUX_USAGE_CONTEXT);
            helper.assertTrue(leakedResult.succeeded() && leakedResult.hasLeakage(), "Leaked consume must succeed");
            assertApprox(helper, leakedResult.calculatedCharge(), 20.0F, "leaked calculatedCharge");
            assertApprox(helper, leakedResult.actualConsumed(), 20.0F, "leaked actualConsumed");
            assertApprox(helper, leakedResult.leakedFlux(), 3.0F, "leaked leakedFlux");
            assertApprox(helper, leakedResult.refundableAmount(), 17.0F, "refundable = actualConsumed - leakedFlux");
            assertApprox(helper, FluxApi.getCurrentFlux(player), 80.0F, "Leakage is included in deduction, not added on top");
            helper.assertTrue(sinkEvents.size() == 1, "Consume dispatches leakage sink once");

            // 3. Rejection & invalid leakage accounting guards
            FluxApi.setCurrentFlux(player, 10.0F);
            FluxConsumptionPreview unaffordablePreview = FluxApi.previewConsumption(player, FireballAbility.FLUX_USAGE_CONTEXT);
            helper.assertFalse(unaffordablePreview.affordable(), "Insufficient Flux preview must reject");
            helper.assertFalse(unaffordablePreview.hasProjectedLeakage(), "Rejected preview has zero projected leakage");
            assertApprox(helper, unaffordablePreview.calculatedCharge(), 20.0F, "unaffordable preview calculatedCharge");
            assertApprox(helper, unaffordablePreview.projectedLeakage(), 0.0F, "unaffordable preview projectedLeakage");
            helper.assertTrue(
                    unaffordablePreview.rejectionReason() == FluxConsumptionResult.RejectionReason.INSUFFICIENT_FLUX,
                    "unaffordable preview rejectionReason"
            );
            assertApprox(helper, FluxApi.getCurrentFlux(player), 10.0F, "Rejected preview leaves Flux unchanged");

            FluxConsumptionPreview invalidCostPreview = FluxApi.previewConsumption(
                    player,
                    FluxUsageContext.abilityActivation(FireballAbility.FLUX_SOURCE_ID, Float.NaN)
            );
            helper.assertFalse(invalidCostPreview.affordable(), "NaN preview must reject");
            helper.assertTrue(
                    invalidCostPreview.rejectionReason() == FluxConsumptionResult.RejectionReason.INVALID_COST,
                    "NaN preview rejectionReason"
            );

            FluxConsumptionResult insufficientConsume = FluxApi.consumeFlux(player, FireballAbility.FLUX_USAGE_CONTEXT);
            helper.assertFalse(insufficientConsume.succeeded(), "Insufficient consume rejects");
            assertApprox(helper, insufficientConsume.actualConsumed(), 0.0F, "rejected actualConsumed == 0");
            assertApprox(helper, insufficientConsume.leakedFlux(), 0.0F, "rejected leakedFlux == 0");
            assertApprox(helper, insufficientConsume.refundableAmount(), 0.0F, "rejected refundableAmount == 0");

            // Malformed leakage calculations (leaked > effectiveCharge, negative leaked, NaN leaked)
            for (FluxConsumptionPolicy.Calculation badCalc : List.of(
                    new FluxConsumptionPolicy.Calculation(10.0F, 12.0F),
                    new FluxConsumptionPolicy.Calculation(10.0F, -1.0F),
                    new FluxConsumptionPolicy.Calculation(10.0F, Float.NaN)
            )) {
                FluxConsumptionPolicy badPolicy = (p, ctx, prof) -> badCalc;
                FluxConsumptionPreview badPreview = FluxApi.previewConsumption(
                        player, FireballAbility.FLUX_USAGE_CONTEXT, badPolicy, FluxRefinementProvider.NEUTRAL);
                FluxConsumptionResult badResult = FluxApi.consumeFlux(
                        player, FireballAbility.FLUX_USAGE_CONTEXT, badPolicy, FluxRefinementProvider.NEUTRAL, FluxLeakageSink.NO_OP);
                helper.assertFalse(badPreview.affordable(), "Invalid leakage preview rejected");
                helper.assertTrue(badPreview.rejectionReason() == FluxConsumptionResult.RejectionReason.INVALID_COST,
                        "Invalid leakage preview reason");
                helper.assertFalse(badResult.succeeded(), "Invalid leakage consume rejected");
                helper.assertTrue(badResult.rejectionReason() == FluxConsumptionResult.RejectionReason.INVALID_COST,
                        "Invalid leakage consume reason");
                assertApprox(helper, badResult.refundableAmount(), 0.0F, "Rejected invalid leakage has 0 refundable");
            }

            // Direct malformed FluxConsumptionResult / FluxConsumptionPreview invariant checks
            boolean threwMalformedResult = false;
            try {
                FluxConsumptionResult.succeeded(FireballAbility.FLUX_USAGE_CONTEXT, 10.0F, 10.0F, 11.0F);
            } catch (IllegalArgumentException expected) {
                threwMalformedResult = true;
            }
            helper.assertTrue(threwMalformedResult, "Malformed result claiming leakedFlux > actualConsumed must throw");

            boolean threwMalformedPreview = false;
            try {
                FluxConsumptionPreview.affordable(FireballAbility.FLUX_USAGE_CONTEXT, 10.0F, 11.0F);
            } catch (IllegalArgumentException expected) {
                threwMalformedPreview = true;
            }
            helper.assertTrue(threwMalformedPreview, "Malformed preview claiming projectedLeakage > calculatedCharge must throw");

            helper.succeed();
        } finally {
            FluxApi.resetPipelineDefaults();
        }
    }

    private static void testRadiantLanceRefundSemantics(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer caster = createTestPlayer(level, "flux_radiant_refund");
        caster.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new net.minecraft.core.BlockPos(2, 2, 2))));
        caster.setXRot(0.0F);
        caster.setYRot(0.0F);

        // Policy charging 0.50 per tick where 0.10 is leaked (0.40 refundable per tick)
        FluxConsumptionPolicy leakyChargePolicy = (p, ctx, provider) ->
                new FluxConsumptionPolicy.Calculation(ctx.requestedBaseCost(), ctx.requestedBaseCost() * 0.20F);

        var sequence = helper.startSequence();

        // Phase 1: Incomplete release with leakage refunds ONLY refundable Flux (3 * 0.40 = 1.20), not leaked (0.30)
        sequence.thenExecute(() -> {
            FluxApi.resetPipelineDefaults();
            FluxApi.setConsumptionPolicy(leakyChargePolicy);
            NatureAssignmentService.assignDebugNature(caster, Nature.LIGHT, false);
            FluxApi.setCurrentFlux(caster, 100.0F);
            RadiantLanceAbility.clearCooldown(caster);
            RadiantLanceAbility.startCharge(caster);
        });
        for (int i = 0; i < 3; i++) {
            sequence.thenExecuteAfter(1, () -> RadiantLanceAbility.onPlayerTickPost(new PlayerTickEvent.Post(caster)));
        }
        sequence.thenExecute(() -> {
            assertApprox(helper, FluxApi.getCurrentFlux(caster), 98.5F, "Phase 1 deducted 1.50 over 3 ticks");
            RadiantLanceAbility.releaseCharge(caster);
            assertApprox(helper, FluxApi.getCurrentFlux(caster), 99.7F, "Phase 1 refunds only 1.20 refundable Flux");
            helper.assertTrue(RadiantLanceAbility.getRemainingCooldownTicks(caster) == 0, "Phase 1 starts no cooldown");
        });

        // Phase 2: Neutral policy preserves full incomplete cancellation refund
        sequence.thenExecute(() -> {
            FluxApi.resetPipelineDefaults();
            FluxApi.setCurrentFlux(caster, 100.0F);
            RadiantLanceAbility.startCharge(caster);
        });
        for (int i = 0; i < 2; i++) {
            sequence.thenExecuteAfter(1, () -> RadiantLanceAbility.onPlayerTickPost(new PlayerTickEvent.Post(caster)));
        }
        sequence.thenExecute(() -> {
            assertApprox(helper, FluxApi.getCurrentFlux(caster), 99.0F, "Phase 2 neutral deducted 1.00 over 2 ticks");
            RadiantLanceAbility.releaseCharge(caster);
            assertApprox(helper, FluxApi.getCurrentFlux(caster), 100.0F, "Phase 2 neutral refunds full 1.00");
        });

        // Phase 3: Losing LIGHT Nature mid-charge refunds ONLY refundable Flux (2 * 0.40 = 0.80)
        sequence.thenExecute(() -> {
            FluxApi.setConsumptionPolicy(leakyChargePolicy);
            NatureAssignmentService.assignDebugNature(caster, Nature.LIGHT, false);
            FluxApi.setCurrentFlux(caster, 100.0F);
            RadiantLanceAbility.startCharge(caster);
        });
        for (int i = 0; i < 2; i++) {
            sequence.thenExecuteAfter(1, () -> RadiantLanceAbility.onPlayerTickPost(new PlayerTickEvent.Post(caster)));
        }
        sequence.thenExecute(() -> {
            assertApprox(helper, FluxApi.getCurrentFlux(caster), 99.0F, "Phase 3 deducted 1.00 before Nature loss");
            NatureAssignmentService.assignDebugNature(caster, Nature.FIRE, false);
        });
        sequence.thenExecuteAfter(1, () -> {
            RadiantLanceAbility.onPlayerTickPost(new PlayerTickEvent.Post(caster));
            helper.assertFalse(RadiantLanceAbility.isCharging(caster), "Phase 3 Nature loss cancels active session");
            assertApprox(helper, FluxApi.getCurrentFlux(caster), 99.8F, "Phase 3 refunds only 0.80 refundable Flux");
        });

        // Phase 4: Dimension-change cancellation refunds ONLY refundable Flux (2 * 0.40 = 0.80)
        sequence.thenExecute(() -> {
            NatureAssignmentService.assignDebugNature(caster, Nature.LIGHT, false);
            FluxApi.setCurrentFlux(caster, 100.0F);
            RadiantLanceAbility.startCharge(caster);
        });
        for (int i = 0; i < 2; i++) {
            sequence.thenExecuteAfter(1, () -> RadiantLanceAbility.onPlayerTickPost(new PlayerTickEvent.Post(caster)));
        }
        sequence.thenExecute(() -> {
            assertApprox(helper, FluxApi.getCurrentFlux(caster), 99.0F, "Phase 4 deducted 1.00 before dimension change");
            RadiantLanceAbility.onPlayerChangedDimension(
                    new PlayerEvent.PlayerChangedDimensionEvent(caster, Level.OVERWORLD, Level.NETHER));
            helper.assertFalse(RadiantLanceAbility.isCharging(caster), "Phase 4 dimension change cancels session");
            helper.assertTrue(RadiantLanceAbility.getRemainingCooldownTicks(caster) == 0, "Phase 4 starts no cooldown");
            assertApprox(helper, FluxApi.getCurrentFlux(caster), 99.8F, "Phase 4 refunds only 0.80 refundable Flux");
        });

        // Phase 5: Reaching MIN_CHARGE_TICKS (10) and firing gives ZERO cancellation refund
        sequence.thenExecute(() -> {
            FluxApi.setCurrentFlux(caster, 100.0F);
            RadiantLanceAbility.startCharge(caster);
        });
        for (int i = 0; i < RadiantLanceAbility.MIN_CHARGE_TICKS; i++) {
            sequence.thenExecuteAfter(1, () -> RadiantLanceAbility.onPlayerTickPost(new PlayerTickEvent.Post(caster)));
        }
        sequence.thenExecute(() -> {
            assertApprox(helper, FluxApi.getCurrentFlux(caster), 95.0F, "Phase 5 deducted 5.00 over 10 ticks");
            RadiantLanceAbility.releaseCharge(caster);
            helper.assertTrue(
                    RadiantLanceAbility.getRemainingCooldownTicks(caster) == RadiantLanceAbility.COOLDOWN_TICKS,
                    "Phase 5 firing starts cooldown"
            );
            assertApprox(helper, FluxApi.getCurrentFlux(caster), 95.0F, "Phase 5 firing gives zero refund");
            RadiantLanceAbility.clearCooldown(caster);
            FluxApi.resetPipelineDefaults();
        });

        sequence.thenSucceed();
    }
}
