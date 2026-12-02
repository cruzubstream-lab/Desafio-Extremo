package com.hyrostudio.hyromenus.network;

import com.hyrostudio.hyromenus.HyroMenus;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Cliente -> servidor: pedir datos (0), reclamar mision (1), intercambiar (2), craftear receta (3). */
public record ActionPayload(int action, String id) implements CustomPacketPayload {
    public static final Type<ActionPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HyroMenus.MODID, "action"));

    public static final StreamCodec<ByteBuf, ActionPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ActionPayload::action,
            ByteBufCodecs.STRING_UTF8, ActionPayload::id,
            ActionPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
