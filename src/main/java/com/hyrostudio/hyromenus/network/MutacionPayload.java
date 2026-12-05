package com.hyrostudio.hyromenus.network;

import com.hyrostudio.hyromenus.HyroMenus;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Un mob mutado (color de su mutacion; 0 = ya no esta mutado). */
public record MutacionPayload(int id, int color) implements CustomPacketPayload {
    public static final Type<MutacionPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HyroMenus.MODID, "mutacion"));

    public static final StreamCodec<ByteBuf, MutacionPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, MutacionPayload::id,
            ByteBufCodecs.INT, MutacionPayload::color,
            MutacionPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
