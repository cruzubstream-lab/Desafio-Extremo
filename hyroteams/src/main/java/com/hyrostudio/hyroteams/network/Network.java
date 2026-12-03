package com.hyrostudio.hyroteams.network;

import com.hyrostudio.hyroteams.HyroTeams;
import com.hyrostudio.hyroteams.TeamsLogic;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

@EventBusSubscriber(modid = HyroTeams.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class Network {
    private Network() {}

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar r = event.registrar("1");
        r.playToClient(JsonPayload.TYPE, JsonPayload.STREAM_CODEC, Network::onJson);
        r.playToServer(ActionPayload.TYPE, ActionPayload.STREAM_CODEC, Network::onAction);
    }

    private static void onJson(JsonPayload p, IPayloadContext ctx) {
        // solo cliente: la clase ClientTeams nunca se carga en el servidor
        ctx.enqueueWork(() -> com.hyrostudio.hyroteams.client.ClientTeams.receive(p.kind(), p.json()));
    }

    private static void onAction(ActionPayload p, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer player) TeamsLogic.handle(player, p.action(), p.arg());
        });
    }
}
