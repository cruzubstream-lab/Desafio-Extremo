package com.hyrostudio.hyroteams.network;

import com.hyrostudio.hyroteams.HyroTeams;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Cliente → servidor: una acción del menú de equipos. */
public record ActionPayload(int action, String arg) implements CustomPacketPayload {
    public static final Type<ActionPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HyroTeams.MODID, "action"));

    public static final StreamCodec<ByteBuf, ActionPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ActionPayload::action,
            ByteBufCodecs.stringUtf8(4096), ActionPayload::arg,
            ActionPayload::new);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
