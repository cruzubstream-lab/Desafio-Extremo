package com.hyrostudio.hyromenus.network;

import com.hyrostudio.hyromenus.HyroMenus;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Estado del PvP para el indicador de la pantalla. */
public record PvpPayload(boolean on, boolean auto) implements CustomPacketPayload {
    public static final Type<PvpPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HyroMenus.MODID, "pvp"));

    public static final StreamCodec<ByteBuf, PvpPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, PvpPayload::on,
            ByteBufCodecs.BOOL, PvpPayload::auto,
            PvpPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
