package com.hyrostudio.naves.red;

import com.hyrostudio.naves.NaveEntity;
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

/** Cliente -> servidor: el piloto pulsa "Despegar" en el panel. */
public record DespegarPayload(int naveId) implements CustomPacketPayload {
    public static final Type<DespegarPayload> TYPE = new Type<>(NavesMod.id("despegar"));
    public static final StreamCodec<ByteBuf, DespegarPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, DespegarPayload::naveId, DespegarPayload::new);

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

        private static void recibir(DespegarPayload msg, IPayloadContext ctx) {
            ctx.enqueueWork(() -> {
                if (ctx.player() instanceof ServerPlayer p
                        && p.level().getEntity(msg.naveId()) instanceof NaveEntity nave
                        && p.getVehicle() == nave) {
                    nave.solicitarDespegue(p);
                }
            });
        }
    }
}
