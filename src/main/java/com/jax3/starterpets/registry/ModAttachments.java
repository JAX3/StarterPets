package com.jax3.starterpets.registry;

import com.jax3.starterpets.StarterPets;
import com.jax3.starterpets.companion.CompanionData;
import com.jax3.starterpets.companion.PlayerCompanions;
import java.util.function.Supplier;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class ModAttachments {
    public static final DeferredRegister<AttachmentType<?>> REGISTER = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, StarterPets.MOD_ID);

    /** Makes a mob someone's companion. Saved with the mob while it has an owner, and synced to clients (names, screens). */
    public static final Supplier<AttachmentType<CompanionData>> COMPANION = REGISTER.register("companion",
            () -> AttachmentType.builder(CompanionData::none)
                    .serialize(CompanionData.CODEC.fieldOf("companion"), CompanionData::isCompanion)
                    .sync(CompanionData.STREAM_CODEC)
                    .build());

    /** A player's companions and whether they've claimed their starter. Saved, and kept when the player dies. */
    public static final Supplier<AttachmentType<PlayerCompanions>> PLAYER_COMPANIONS = REGISTER.register("player_companions",
            () -> AttachmentType.builder(PlayerCompanions::empty)
                    .serialize(PlayerCompanions.CODEC.fieldOf("companions"), p -> !p.isEmpty())
                    .copyOnDeath()
                    .build());

    private ModAttachments() {}
}
