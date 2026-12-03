package com.hyrostudio.hyromenus.network;

import com.hyrostudio.hyromenus.HyroMenus;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Servidor → cliente: vidas actuales, máximo y si el sistema está activo. */
public record LivesPayload(int lives, int max, boolean enabled) implements CustomPacketPayload {
    public static final Type<LivesPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HyroMenus.MODID, "lives"));

    public static final StreamCodec<ByteBuf, LivesPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, LivesPayload::lives,
            ByteBufCodecs.VAR_INT, LivesPayload::max,
            ByteBufCodecs.BOOL, LivesPayload::enabled,
            LivesPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
