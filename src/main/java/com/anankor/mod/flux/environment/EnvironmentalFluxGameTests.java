package com.anankor.mod.flux.environment;

import com.anankor.mod.anankor;
import com.anankor.mod.flux.FluxApi;
import com.anankor.mod.flux.FluxConsumptionPolicy;
import com.anankor.mod.flux.FluxLeakageContext;
import com.anankor.mod.flux.PlayerFluxData;
import com.anankor.mod.nature.Nature;
import com.anankor.mod.nature.NatureAssignmentService;
import com.anankor.mod.nature.PlayerNatureData;
import com.mojang.authlib.GameProfile;
import com.mojang.serialization.DataResult;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

/**
 * Automated NeoForge GameTests verifying Environmental Flux concentration tiers,
 * sample invariants, provider registration/reset behavior, spatial forwarding,
 * and complete isolation from Personal Flux and Nature assignments.
 */
@EventBusSubscriber(modid = anankor.MODID)
public final class EnvironmentalFluxGameTests {
    public static final DeferredRegister<Consumer<GameTestHelper>> TEST_FUNCTIONS =
            DeferredRegister.create(Registries.TEST_FUNCTION, anankor.MODID);

    private static final Identifier ENV_ID =
            Identifier.fromNamespaceAndPath(anankor.MODID, "environmental_flux_env");
    private static final Identifier EMPTY_STRUCTURE = Identifier.withDefaultNamespace("empty");

    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CONCENTRATION_TIERS =
            registerFn("env_flux_concentration_tiers", EnvironmentalFluxGameTests::testConcentrationTiers);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SAMPLE_INVARIANTS =
            registerFn("env_flux_sample_invariants", EnvironmentalFluxGameTests::testSampleInvariants);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PROVIDER_AND_SERVICE =
            registerFn("env_flux_provider_and_service", EnvironmentalFluxGameTests::testProviderAndService);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> AUTHORITY_AND_SEPARATION =
            registerFn("env_flux_authority_and_separation", EnvironmentalFluxGameTests::testAuthorityAndSeparation);

    private EnvironmentalFluxGameTests() {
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

        registerTest(event, env, CONCENTRATION_TIERS);
        registerTest(event, env, SAMPLE_INVARIANTS);
        registerTest(event, env, PROVIDER_AND_SERVICE);
        registerTest(event, env, AUTHORITY_AND_SEPARATION);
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

    private static void testConcentrationTiers(GameTestHelper helper) {
        EnvironmentalFluxConcentration[] values = EnvironmentalFluxConcentration.values();
        helper.assertTrue(values.length == 5, "Exactly five concentration tiers must exist");
        helper.assertTrue(
                List.of(values).equals(List.of(
                        EnvironmentalFluxConcentration.LOW,
                        EnvironmentalFluxConcentration.NORMAL,
                        EnvironmentalFluxConcentration.HIGH,
                        EnvironmentalFluxConcentration.EXTREME,
                        EnvironmentalFluxConcentration.CRITICAL
                )),
                "Tier ordering must match canonical LOW..CRITICAL sequence"
        );

        List<String> expectedIds = List.of("low", "normal", "high", "extreme", "critical");
        for (int i = 0; i < values.length; i++) {
            EnvironmentalFluxConcentration tier = values[i];
            String expectedId = expectedIds.get(i);
            helper.assertTrue(tier.getId().equals(expectedId), "Lowercase ID mismatch for " + tier);
            helper.assertTrue(tier.getSerializedName().equals(expectedId), "Serialized name mismatch for " + tier);
            helper.assertTrue(
                    EnvironmentalFluxConcentration.fromId(expectedId).orElse(null) == tier,
                    "Parsing lowercase ID failed for " + expectedId
            );

            Tag encoded = EnvironmentalFluxConcentration.CODEC.encodeStart(NbtOps.INSTANCE, tier)
                    .result()
                    .orElseThrow();
            EnvironmentalFluxConcentration decoded = EnvironmentalFluxConcentration.CODEC.parse(NbtOps.INSTANCE, encoded)
                    .result()
                    .orElseThrow();
            helper.assertTrue(decoded == tier, "Codec round-trip failed for " + tier);
        }

        for (String invalidId : List.of("", "   ", "none", "empty", "unavailable", "medium", "unknown")) {
            Optional<EnvironmentalFluxConcentration> parsed = EnvironmentalFluxConcentration.fromId(invalidId);
            helper.assertTrue(parsed.isEmpty(), "Invalid identifier must return empty: '" + invalidId + "'");

            DataResult<EnvironmentalFluxConcentration> codecResult = EnvironmentalFluxConcentration.CODEC.parse(
                    NbtOps.INSTANCE,
                    NbtOps.INSTANCE.createString(invalidId)
            );
            helper.assertTrue(codecResult.error().isPresent(), "Codec must reject invalid identifier: " + invalidId);
        }
        helper.assertTrue(
                EnvironmentalFluxConcentration.fromId(null).isEmpty(),
                "Null identifier must return empty without defaulting to NORMAL"
        );

        helper.succeed();
    }

    private static void testSampleInvariants(GameTestHelper helper) {
        EnvironmentalFluxSample unavailable = EnvironmentalFluxSample.unavailable();
        helper.assertFalse(unavailable.available(), "Unavailable sample must report available=false");
        helper.assertTrue(unavailable.concentration() == null, "Unavailable sample must have null tier");
        helper.assertTrue(
                unavailable.concentrationOptional().isEmpty(),
                "Unavailable sample must not convert to NORMAL"
        );

        for (EnvironmentalFluxConcentration tier : EnvironmentalFluxConcentration.values()) {
            EnvironmentalFluxSample sample = EnvironmentalFluxSample.of(tier);
            helper.assertTrue(sample.available(), "Available sample must report available=true");
            helper.assertTrue(sample.concentration() == tier, "Available sample must preserve exact tier " + tier);
            helper.assertTrue(
                    sample.concentrationOptional().orElse(null) == tier,
                    "Optional accessor must match tier " + tier
            );
        }

        helper.assertTrue(throwsIllegalArgument(() -> new EnvironmentalFluxSample(true, null)),
                "Available sample with null concentration must fail");
        helper.assertTrue(throwsIllegalArgument(() -> new EnvironmentalFluxSample(false, EnvironmentalFluxConcentration.NORMAL)),
                "Unavailable sample with non-null concentration must fail");
        helper.assertTrue(throwsIllegalArgument(() -> EnvironmentalFluxSample.of(null)),
                "Factory of(null) must reject rather than fallback to NORMAL");

        helper.succeed();
    }

    private static void testProviderAndService(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(3, 2, 4));
        EnvironmentalFluxService.resetProvider();

        try {
            // Default unconfigured provider always returns unavailable
            helper.assertFalse(EnvironmentalFluxService.isConfigured(), "Default provider must be unconfigured");
            EnvironmentalFluxSample defaultSample = EnvironmentalFluxService.queryConcentration(level, pos);
            helper.assertFalse(defaultSample.available(), "Unconfigured service must return unavailable");
            helper.assertTrue(defaultSample.concentration() == null, "Unconfigured service must never assume NORMAL");

            // Injected fake provider returns each of the 5 tiers and receives exact level & immutable position
            AtomicReference<ResourceKey<Level>> capturedDim = new AtomicReference<>();
            AtomicReference<BlockPos> capturedPos = new AtomicReference<>();
            AtomicReference<EnvironmentalFluxConcentration> activeTier =
                    new AtomicReference<>(EnvironmentalFluxConcentration.LOW);

            EnvironmentalFluxService.setProvider((queriedLevel, queriedPos) -> {
                capturedDim.set(queriedLevel.dimension());
                capturedPos.set(queriedPos);
                return EnvironmentalFluxSample.of(activeTier.get());
            });
            helper.assertTrue(EnvironmentalFluxService.isConfigured(), "Injected provider must mark configured=true");

            BlockPos.MutableBlockPos mutablePos = pos.mutable();
            for (EnvironmentalFluxConcentration tier : EnvironmentalFluxConcentration.values()) {
                activeTier.set(tier);
                mutablePos.set(pos);
                EnvironmentalFluxSample queried = EnvironmentalFluxService.queryConcentration(level, mutablePos);
                // Mutating caller BlockPos after query must not affect captured immutable BlockPos
                mutablePos.move(10, 10, 10);
                helper.assertTrue(queried.available() && queried.concentration() == tier,
                        "Service must return injected tier " + tier);
                helper.assertTrue(level.dimension().equals(capturedDim.get()),
                        "Provider must receive queried ServerLevel dimension");
                helper.assertTrue(pos.equals(capturedPos.get()),
                        "Provider must receive exact immutable BlockPos");
            }

            // Null/invalid input safety & buggy null-returning provider coercion
            helper.assertFalse(EnvironmentalFluxService.queryConcentration((ServerLevel) null, pos).available(),
                    "Null ServerLevel must return unavailable");
            helper.assertFalse(EnvironmentalFluxService.queryConcentration((Level) null, pos).available(),
                    "Null Level must return unavailable");
            helper.assertFalse(EnvironmentalFluxService.queryConcentration(level, null).available(),
                    "Null BlockPos must return unavailable");
            helper.assertFalse(EnvironmentalFluxService.queryConcentration(level, pos, null).available(),
                    "Null explicit provider must return unavailable");
            helper.assertFalse(
                    EnvironmentalFluxService.queryConcentration(level, pos, (lvl, p) -> null).available(),
                    "Null provider return must safely coerce to unavailable"
            );

            // Reset restores neutral unconfigured implementation
            EnvironmentalFluxService.resetProvider();
            helper.assertFalse(EnvironmentalFluxService.isConfigured(), "Reset must clear active provider");
            EnvironmentalFluxSample afterReset = EnvironmentalFluxService.queryConcentration(level, pos);
            helper.assertFalse(afterReset.available(), "Reset service must return unavailable");
            helper.assertTrue(afterReset.concentration() == null, "Reset service must not default to NORMAL");

            helper.succeed();
        } finally {
            EnvironmentalFluxService.resetProvider();
        }
    }

    private static void testAuthorityAndSeparation(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = createTestPlayer(level, "env_flux_separation");
        BlockPos pos = helper.absolutePos(new BlockPos(1, 2, 1));

        EnvironmentalFluxService.resetProvider();
        FluxApi.resetPipelineDefaults();

        try {
            // Configure distinctive Personal Flux & Nature state
            FluxApi.setBaseMaxFlux(player, 180.0F);
            FluxApi.setBonusMaxFlux(player, 20.0F);
            FluxApi.setCurrentFlux(player, 42.5F);
            FluxApi.setBaseGenerationPerSecond(player, 7.25F);
            FluxApi.setBonusGenerationPerSecond(player, 1.75F);
            NatureAssignmentService.assignDebugNature(player, Nature.SPACE, false);

            PlayerFluxData fluxBefore = FluxApi.getData(player);
            PlayerNatureData natureBefore = NatureAssignmentService.getNatureData(player);

            AtomicInteger policyInvocations = new AtomicInteger();
            List<FluxLeakageContext> leakageEvents = new ArrayList<>();
            FluxApi.setConsumptionPolicy((p, ctx, prof) -> {
                policyInvocations.incrementAndGet();
                return FluxConsumptionPolicy.NEUTRAL.calculate(p, ctx, prof);
            });
            FluxApi.setLeakageSink(leakageEvents::add);

            // Query Environmental Flux across all 5 concentration tiers (including HIGH / CRITICAL / EXTREME)
            for (EnvironmentalFluxConcentration tier : EnvironmentalFluxConcentration.values()) {
                EnvironmentalFluxService.setProvider((lvl, p) -> EnvironmentalFluxSample.of(tier));
                EnvironmentalFluxSample sample = EnvironmentalFluxService.queryConcentration((Level) level, pos);
                helper.assertTrue(sample.available() && sample.concentration() == tier,
                        "Level overload must forward ServerLevel cleanly for " + tier);
            }

            PlayerFluxData fluxAfter = FluxApi.getData(player);
            PlayerNatureData natureAfter = NatureAssignmentService.getNatureData(player);

            helper.assertTrue(fluxAfter.equals(fluxBefore),
                    "Environmental queries must not alter Personal Flux current, capacity, or generation");
            helper.assertTrue(natureAfter.equals(natureBefore),
                    "Environmental queries must not alter Nature assignment");
            helper.assertTrue(policyInvocations.get() == 0,
                    "Environmental queries must never trigger Flux consumption");
            helper.assertTrue(leakageEvents.isEmpty(),
                    "Environmental queries must never dispatch leakage events");

            helper.succeed();
        } finally {
            EnvironmentalFluxService.resetProvider();
            FluxApi.resetPipelineDefaults();
        }
    }

    private static boolean throwsIllegalArgument(Runnable action) {
        try {
            action.run();
            return false;
        } catch (IllegalArgumentException expected) {
            return true;
        }
    }
}
