package com.hyrostudio.naves.dragon;

import com.hyrostudio.naves.NavesMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Cliente -> servidor: botón del menú del dragón (0 entregar pedido, 1 sentar/seguir, 2 pasajeros, 3 renombrar). */
public record DragonAccionPayload(int dragonId, int accion, String texto) implements CustomPacketPayload {
    public static final Type<DragonAccionPayload> TYPE = new Type<>(NavesMod.id("dragon_accion"));
    public static final StreamCodec<ByteBuf, DragonAccionPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, DragonAccionPayload::dragonId,
            ByteBufCodecs.VAR_INT, DragonAccionPayload::accion,
            ByteBufCodecs.STRING_UTF8, DragonAccionPayload::texto,
            DragonAccionPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    @EventBusSubscriber(modid = NavesMod.MODID, bus = EventBusSubscriber.Bus.MOD)
    public static final class Registro {
        @SubscribeEvent
        public static void registrar(RegisterPayloadHandlersEvent event) {
            event.registrar("1").playToServer(TYPE, CODEC, Registro::recibir);
        }

        private static void recibir(DragonAccionPayload msg, IPayloadContext ctx) {
            ctx.enqueueWork(() -> {
                if (ctx.player() instanceof ServerPlayer p
                        && p.level().getEntity(msg.dragonId()) instanceof DragonEntity d
                        && d.isOwnedBy(p) && p.distanceToSqr(d) < 24 * 24) {
                    d.accion(p, msg.accion(), msg.texto());
                }
            });
        }
    }
}
