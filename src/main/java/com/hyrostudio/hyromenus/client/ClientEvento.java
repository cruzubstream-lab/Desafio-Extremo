package com.hyrostudio.hyromenus.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.hyrostudio.hyromenus.client.screen.BloqueosScreen;
import com.hyrostudio.hyromenus.client.screen.CalendarioScreen;
import com.hyrostudio.hyromenus.client.screen.GlobalesScreen;
import com.hyrostudio.hyromenus.client.screen.StaffScreen;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;

/** Estado del evento recibido del servidor (solo cliente). */
public final class ClientEvento {
    private ClientEvento() {}

    public static JsonObject datos = new JsonObject();
    /** Mision diaria fijada en la pantalla (la elige cada jugador). */
    public static String fijada = "";
    public static long recibido = 0L;

    /** Las pantallas que se refrescan solas al llegar datos nuevos. */
    public interface Refrescable {
        void refrescar();
    }

    public static void recibir(String json) {
        JsonObject o = JsonParser.parseString(json).getAsJsonObject();
        // las listas grandes solo llegan al abrir un menu: se conservan las anteriores
        for (String k : new String[]{"dias", "globales", "desbloqueos", "hechas", "proximaGlobal", "pvpCambio", "diaAlcanzado", "staff", "todos", "mis_vidas"}) {
            if (!o.has(k) && datos.has(k)) o.add(k, datos.get(k));
        }
        datos = o;
        recibido = Util.getMillis();
        Minecraft mc = Minecraft.getInstance();
        if (o.has("abrir")) {
            switch (o.get("abrir").getAsString()) {
                case "staff", "staffhub" -> {
                    if (mc.screen instanceof com.hyrostudio.hyromenus.client.screen.StaffHubScreen r) r.refrescar();
                    else mc.setScreen(new com.hyrostudio.hyromenus.client.screen.StaffHubScreen());
                }
                case "bloqueos" -> mc.setScreen(new BloqueosScreen());
                case "vidas" -> {
                    if (mc.screen instanceof com.hyrostudio.hyromenus.client.screen.VidasScreen r) r.refrescar();
                    else mc.setScreen(new com.hyrostudio.hyromenus.client.screen.VidasScreen());
                }
                case "globales" -> mc.setScreen(new GlobalesScreen(new StaffScreen()));
                default -> mc.setScreen(new CalendarioScreen());
            }
            return;
        }
        if (mc.screen instanceof Refrescable r) r.refrescar();
    }

    // ------------------------------------------------------------------ lectura comoda

    public static int num(String k, int def) {
        try { return datos.has(k) ? datos.get(k).getAsInt() : def; } catch (Exception e) { return def; }
    }

    public static boolean bool(String k) {
        try { return datos.has(k) && datos.get(k).getAsBoolean(); } catch (Exception e) { return false; }
    }

    public static JsonArray arr(String k) {
        return datos.has(k) && datos.get(k).isJsonArray() ? datos.getAsJsonArray(k) : new JsonArray();
    }

    public static boolean activado(int dia) {
        for (JsonElement e : arr("activados")) if (e.getAsInt() == dia) return true;
        return false;
    }

    public static JsonObject infoDia(int dia) {
        for (JsonElement e : arr("dias")) {
            JsonObject o = e.getAsJsonObject();
            if (o.has("dia") && o.get("dia").getAsInt() == dia) return o;
        }
        return new JsonObject();
    }

    public static JsonObject global() {
        return datos.has("global") ? datos.getAsJsonObject("global") : null;
    }

    /** Segundos restantes descontando el tiempo desde que llegaron los datos. */
    public static long segundos(long base) {
        return Math.max(0, base - (Util.getMillis() - recibido) / 1000);
    }

    /** Texto traducible que manda el servidor (se ve en el idioma del jugador). */
    public static String texto(JsonObject o, String k) {
        if (!o.has(k)) return "";
        try {
            var mc = Minecraft.getInstance();
            var c = net.minecraft.network.chat.Component.Serializer.fromJson(o.get(k).getAsString(),
                    mc.level != null ? mc.level.registryAccess() : net.minecraft.core.RegistryAccess.EMPTY);
            return c == null ? "" : c.getString();
        } catch (Exception e) {
            return o.get(k).getAsString();
        }
    }

    public static String reloj(long seg) {
        return String.format("%d:%02d", seg / 60, seg % 60);
    }
}
