package com.hyrostudio.hyromenus.network;

import com.hyrostudio.hyromenus.HyroMenus;
import com.hyrostudio.hyromenus.ServerLogic;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

@EventBusSubscriber(modid = HyroMenus.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class Network {
    private Network() {}

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToClient(SyncPayload.TYPE, SyncPayload.STREAM_CODEC, Network::onSync);
        registrar.playToClient(EventoPayload.TYPE, EventoPayload.STREAM_CODEC, Network::onEvento);
        registrar.playToClient(MutacionPayload.TYPE, MutacionPayload.STREAM_CODEC,
                (p, ctx) -> ctx.enqueueWork(() -> com.hyrostudio.hyromenus.client.navidad.ClienteMobs.mutacion(p.id(), p.color())));
        registrar.playToServer(ActionPayload.TYPE, ActionPayload.STREAM_CODEC, Network::onAction);
        registrar.playToClient(LivesPayload.TYPE, LivesPayload.STREAM_CODEC, Network::onLives);
        registrar.playToClient(PvpPayload.TYPE, PvpPayload.STREAM_CODEC, Network::onPvp);
    }

    private static void onSync(SyncPayload payload, IPayloadContext ctx) {
        // Solo se ejecuta en el cliente; la clase ClientData no se carga en el servidor.
        ctx.enqueueWork(() -> com.hyrostudio.hyromenus.client.ClientData.receive(payload.json()));
    }

    private static void onLives(LivesPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> com.hyrostudio.hyromenus.client.ClientData.receiveLives(payload.lives(), payload.max(), payload.enabled()));
    }

    private static void onPvp(PvpPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> com.hyrostudio.hyromenus.client.ClientData.receivePvp(payload.on(), payload.auto()));
    }

    private static void onEvento(EventoPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> com.hyrostudio.hyromenus.client.ClientEvento.recibir(payload.json()));
    }

    private static void onAction(ActionPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer player) {
                ServerLogic.handleAction(player, payload.action(), payload.id());
            }
        });
    }
}
