package com.hyrostudio.hyromenus;

import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import com.mojang.serialization.Codec;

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

    /** Vidas del jugador (-1 = aún sin asignar → vidas iniciales). Se conservan al morir. */
    public static final Supplier<AttachmentType<Integer>> LIVES = ATTACHMENTS.register(
            "lives",
            () -> AttachmentType.builder(() -> -1)
                    .serialize(Codec.INT)
                    .copyOnDeath()
                    .build());

    /** Corazones extra ganados con el Corazón Hardcore. Se conservan al morir. */
    public static final Supplier<AttachmentType<Integer>> EXTRA_HEARTS = ATTACHMENTS.register(
            "extra_hearts",
            () -> AttachmentType.builder(() -> 0)
                    .serialize(Codec.INT)
                    .copyOnDeath()
                    .build());
}
