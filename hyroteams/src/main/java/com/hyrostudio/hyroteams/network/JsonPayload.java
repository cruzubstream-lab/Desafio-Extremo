package com.hyrostudio.hyroteams.network;

import com.hyrostudio.hyroteams.HyroTeams;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Servidor → cliente. kind 0 = estado del jugador (su equipo, invitaciones...), kind 1 = etiquetas de todos. */
public record JsonPayload(int kind, String json) implements CustomPacketPayload {
    public static final Type<JsonPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HyroTeams.MODID, "state"));

    public static final StreamCodec<ByteBuf, JsonPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, JsonPayload::kind,
            ByteBufCodecs.stringUtf8(1 << 20), JsonPayload::json,
            JsonPayload::new);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
