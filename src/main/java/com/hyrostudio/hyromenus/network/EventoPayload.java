package com.hyrostudio.hyromenus.network;

import com.hyrostudio.hyromenus.HyroMenus;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Servidor -> cliente: estado del evento (dia, vidas, mision global, PvP...) y orden de abrir un menu. */
public record EventoPayload(String json) implements CustomPacketPayload {
    public static final Type<EventoPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HyroMenus.MODID, "evento"));
    public static final StreamCodec<ByteBuf, EventoPayload> STREAM_CODEC =
            StreamCodec.composite(ByteBufCodecs.stringUtf8(1 << 20), EventoPayload::json, EventoPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
