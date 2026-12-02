package com.hyrostudio.hyromenus;

import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.function.Supplier;

/** Datos guardados en cada jugador (progreso de misiones). Se conservan al morir. */
public final class ModAttachments {
    private ModAttachments() {}

    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, HyroMenus.MODID);

    public static final Supplier<AttachmentType<PlayerQuestData>> QUEST_DATA = ATTACHMENTS.register(
            "quest_data",
            () -> AttachmentType.builder(() -> new PlayerQuestData())
                    .serialize(PlayerQuestData.CODEC)
                    .copyOnDeath()
                    .build());
}
