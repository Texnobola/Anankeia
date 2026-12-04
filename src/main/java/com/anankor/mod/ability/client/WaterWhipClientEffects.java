package com.anankor.mod.ability.client;

import com.anankor.mod.ability.WaterWhipAbility;
import com.anankor.mod.ability.WaterWhipVisualPayload;
import com.anankor.mod.anankor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Client-side curved sweeping water-whip visual particle renderer synchronized across nearby players.
 * Purely visual presentation; does not affect targeting or damage.
 */
@EventBusSubscriber(modid = anankor.MODID, value = Dist.CLIENT)
public final class WaterWhipClientEffects {
    private static final int SWEEP_TICKS = 4;
    private static final int SWEEP_SUBSTEPS_PER_TICK = 4;
    private static final int RADIAL_SEGMENTS = 10;
    private static final float MAX_SWEEP_HALF_ANGLE_RAD = 0.82F;

    private static final DustParticleOptions CORE_BLUE_WATER = new DustParticleOptions(0x289EFF, 1.05F);
    private static final DustParticleOptions CREST_CYAN_WATER = new DustParticleOptions(0x6AF2FF, 0.85F);

    private static final List<ActiveWhip> ACTIVE_WHIPS = new ArrayList<>();

    private WaterWhipClientEffects() {
    }

    @SubscribeEvent
    public static void registerClientPayloads(RegisterClientPayloadHandlersEvent event) {
        event.register(WaterWhipVisualPayload.TYPE, (payload, context) -> startWhipEffect(payload));
    }

    private static void startWhipEffect(WaterWhipVisualPayload payload) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }

        Vec3 origin = new Vec3(payload.originX(), payload.originY(), payload.originZ());
        Vec3 forward = Vec3.directionFromRotation(payload.pitchDegrees(), payload.yawDegrees()).normalize();
        Vec3 worldUp = new Vec3(0.0, 1.0, 0.0);
        Vec3 right = forward.cross(worldUp);
        if (right.lengthSqr() < 1.0E-5) {
            right = new Vec3(1.0, 0.0, 0.0);
        } else {
            right = right.normalize();
        }
        Vec3 up = right.cross(forward).normalize();

        ActiveWhip whip = new ActiveWhip(origin, forward, right, up);
        spawnSweepTick(level, whip);
        whip.tick++;
        ACTIVE_WHIPS.add(whip);
    }

    @SubscribeEvent
    public static void onClientTickPost(ClientTickEvent.Post event) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            ACTIVE_WHIPS.clear();
            return;
        }
        if (ACTIVE_WHIPS.isEmpty()) {
            return;
        }

        Iterator<ActiveWhip> it = ACTIVE_WHIPS.iterator();
        while (it.hasNext()) {
            ActiveWhip whip = it.next();
            if (whip.tick >= SWEEP_TICKS) {
                it.remove();
                continue;
            }
            spawnSweepTick(level, whip);
            whip.tick++;
            if (whip.tick >= SWEEP_TICKS) {
                it.remove();
            }
        }
    }

    @SubscribeEvent
    public static void onClientLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        ACTIVE_WHIPS.clear();
    }

    private static void spawnSweepTick(ClientLevel level, ActiveWhip whip) {
        int totalSubsteps = SWEEP_TICKS * SWEEP_SUBSTEPS_PER_TICK;
        int startStep = whip.tick * SWEEP_SUBSTEPS_PER_TICK;

        for (int s = 0; s < SWEEP_SUBSTEPS_PER_TICK; s++) {
            float progress = (startStep + s) / (float) Math.max(1, totalSubsteps - 1);
            float baseAngle = Mth.lerp(progress, MAX_SWEEP_HALF_ANGLE_RAD, -MAX_SWEEP_HALF_ANGLE_RAD);

            for (int rIdx = 0; rIdx < RADIAL_SEGMENTS; rIdx++) {
                float reachFraction = rIdx / (float) (RADIAL_SEGMENTS - 1);
                double distance = 0.55 + reachFraction * (WaterWhipAbility.RANGE - 0.55);

                // Lag the tip slightly behind the base to form an unmistakable curved water lash
                float curvedAngle = baseAngle + 0.36F * (1.0F - reachFraction);
                double verticalWave = -0.14 + Math.sin(reachFraction * Math.PI) * 0.22 - (progress - 0.5) * 0.16;

                Vec3 rayDir = whip.forward.scale(Math.cos(curvedAngle))
                        .add(whip.right.scale(Math.sin(curvedAngle)))
                        .normalize();
                Vec3 point = whip.origin.add(rayDir.scale(distance)).add(whip.up.scale(verticalWave));

                DustParticleOptions dust = (rIdx >= RADIAL_SEGMENTS - 3 || s == SWEEP_SUBSTEPS_PER_TICK - 1)
                        ? CREST_CYAN_WATER
                        : CORE_BLUE_WATER;

                level.addParticle(
                        dust,
                        point.x,
                        point.y,
                        point.z,
                        whip.right.x * -0.04,
                        0.01,
                        whip.right.z * -0.04
                );

                if (reachFraction > 0.45F && (rIdx + s) % 2 == 0) {
                    level.addParticle(
                            ParticleTypes.SPLASH,
                            point.x,
                            point.y,
                            point.z,
                            rayDir.x * 0.08 - whip.right.x * 0.06,
                            0.04,
                            rayDir.z * 0.08 - whip.right.z * 0.06
                    );
                }

                if (rIdx == RADIAL_SEGMENTS - 1 && s % 2 == 0) {
                    level.addParticle(ParticleTypes.BUBBLE_POP, point.x, point.y, point.z, 0.0, 0.02, 0.0);
                } else if (reachFraction > 0.3F && (rIdx + s) % 4 == 0) {
                    level.addParticle(ParticleTypes.FALLING_WATER, point.x, point.y, point.z, 0.0, -0.03, 0.0);
                }
            }
        }
    }

    private static final class ActiveWhip {
        final Vec3 origin;
        final Vec3 forward;
        final Vec3 right;
        final Vec3 up;
        int tick;

        ActiveWhip(Vec3 origin, Vec3 forward, Vec3 right, Vec3 up) {
            this.origin = origin;
            this.forward = forward;
            this.right = right;
            this.up = up;
        }
    }
}
