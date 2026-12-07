package com.hyrostudio.hyromenus.evento;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.hyrostudio.hyromenus.ServerLogic;
import com.hyrostudio.hyromenus.network.EventoPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

/** Manda a cada jugador el estado del evento (para el HUD, el calendario y los menus de staff). */
public final class EventoSync {
    private EventoSync() {}

    public static void todos(MinecraftServer server) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) enviar(p, null);
    }

    public static void enviar(ServerPlayer p, String abrir) {
        EventoState s = EventoState.get(p.server);
        boolean op = p.hasPermissions(2);
        JsonObject o = new JsonObject();
        o.addProperty("dia", s.diaActual);
        JsonArray act = new JsonArray();
        s.diasActivados.forEach(act::add);
        o.add("activados", act);
        o.addProperty("op", op);
        o.addProperty("vidas", com.hyrostudio.hyromenus.Lives.get(p));
        o.addProperty("vidasMax", EventoManager.vidasMax());
        o.addProperty("corazones", s.corazones(p.getUUID()));
        o.addProperty("pvp", com.hyrostudio.hyromenus.Pvp.isOn());
        o.addProperty("eventoIniciado", !s.diasActivados.isEmpty());
        JsonObject g = EventoManager.globalActual(s);
        if (g != null) {
            JsonObject gl = new JsonObject();
            gl.addProperty("nombre", ServerLogic.str(g, "name", ""));
            gl.addProperty("tarea", net.minecraft.network.chat.Component.Serializer.toJson(EventoManager.tarea(g), p.registryAccess()));
            gl.addProperty("icono", ServerLogic.str(g, "icon", ""));
            gl.addProperty("cantidad", ServerLogic.num(g, "amount", 1));
            gl.addProperty("progreso", s.globalProgreso.getOrDefault(p.getUUID(), 0));
            gl.addProperty("completada", s.globalCompletada.contains(p.getUUID()));
            gl.addProperty("segundos", Math.max(0, (s.globalFin - EventoManager.ahora()) / 1000));
            gl.addProperty("premio", net.minecraft.network.chat.Component.Serializer.toJson(EventoManager.premios(g), p.registryAccess()));
            o.add("global", gl);
        }
        if (abrir != null) {
            o.addProperty("abrir", abrir);
            o.add("dias", EventoConfig.dias().deepCopy());
            if (op) {
                o.add("globales", EventoConfig.globales().deepCopy());
                o.add("desbloqueos", EventoConfig.desbloqueos().deepCopy());
                JsonArray hechas = new JsonArray();
                s.globalesHechas.forEach(hechas::add);
                o.add("hechas", hechas);
                o.addProperty("proximaGlobal", Math.max(0, (s.proximaGlobalEn - EventoManager.ahora()) / 1000));
                o.addProperty("pvpCambio", com.hyrostudio.hyromenus.Pvp.segundosRestantes());
                o.addProperty("diaAlcanzado", Bloqueos.diaAlcanzado(p.server));
                o.add("staff", com.hyrostudio.hyromenus.staff.Staff.datos(p.server));
            }
        }
        PacketDistributor.sendToPlayer(p, new EventoPayload(o.toString()));
    }
}
