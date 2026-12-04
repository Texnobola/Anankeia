package com.anankor.mod.nature;

import com.anankor.mod.anankor;
import java.util.function.Supplier;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Registers NeoForge data attachments for player Natures.
 */
public final class NatureAttachments {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, anankor.MODID);

    public static final Supplier<AttachmentType<PlayerNatureData>> PLAYER_NATURE = ATTACHMENT_TYPES.register(
            "player_nature",
            () -> AttachmentType.builder(() -> PlayerNatureData.EMPTY)
                    .serialize(PlayerNatureData.MAP_CODEC)
                    .copyOnDeath()
                    .sync((holder, to) -> holder == to, PlayerNatureData.STREAM_CODEC)
                    .build()
    );

    private NatureAttachments() {
    }
}
