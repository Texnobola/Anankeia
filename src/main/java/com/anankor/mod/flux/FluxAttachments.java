package com.anankor.mod.flux;

import com.anankor.mod.anankor;
import java.util.function.Supplier;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Registers NeoForge data attachments for player Flux.
 */
public final class FluxAttachments {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, anankor.MODID);

    public static final Supplier<AttachmentType<PlayerFluxData>> PLAYER_FLUX = ATTACHMENT_TYPES.register(
            "player_flux",
            () -> AttachmentType.builder(() -> PlayerFluxData.DEFAULT)
                    .serialize(PlayerFluxData.MAP_CODEC)
                    .copyOnDeath()
                    .sync((holder, to) -> holder == to, PlayerFluxData.STREAM_CODEC)
                    .build()
    );

    private FluxAttachments() {
    }
}
