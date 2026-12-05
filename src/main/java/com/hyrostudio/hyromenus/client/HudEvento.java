package com.hyrostudio.hyromenus.client;

import com.google.gson.JsonObject;
import com.hyrostudio.hyromenus.HyroMenus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/** HUD del evento: tarjeta de la mision global en curso (arriba a la derecha). */
@EventBusSubscriber(modid = HyroMenus.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class HudEvento {
    private HudEvento() {}

    @SubscribeEvent
    public static void registrar(RegisterGuiLayersEvent e) {
        e.registerAbove(VanillaGuiLayers.SCOREBOARD_SIDEBAR, ResourceLocation.fromNamespaceAndPath(HyroMenus.MODID, "evento"), HudEvento::dibujar);
    }

    /** Mision diaria fijada por el jugador (Mayus+clic en el menu de misiones). */
    private static void fijada(GuiGraphics g, Font f, int w, int y) {
        if (ClientEvento.fijada.isEmpty()) return;
        ClientData.Mission m = null;
        for (ClientData.Mission x : ClientData.MISSIONS) if (x.id().equals(ClientEvento.fijada)) m = x;
        if (m == null) return;
        String t = m.name();
        String sub = m.description().isEmpty() ? m.progress() + "/" + m.amount() : m.description();
        int cw = Math.max(120, Math.max(f.width(t), f.width(sub)) + 30);
        int x = w - cw - 2;
        g.fill(x, y, w - 2, y + 36, 0xAA000000);
        g.fill(x, y, x + 2, y + 36, m.complete() ? 0xFF55FF55 : 0xFF33C6D6);
        g.renderItem(m.icon(), x + 5, y + 4);
        g.drawString(f, "§b" + t, x + 24, y + 4, 0xFFFFFFFF, true);
        g.drawString(f, "§7" + sub, x + 24, y + 14, 0xFFFFFFFF, true);
        int bw = cw - 30;
        g.fill(x + 24, y + 26, x + 24 + bw, y + 31, 0xFF333333);
        g.fill(x + 24, y + 26, x + 24 + (int) (bw * Math.min(1F, m.progress() / (float) m.amount())), y + 31, m.complete() ? 0xFF55FF55 : 0xFF1AA9B0);
        String pt = m.claimed() ? "✔" : m.complete() ? "§a¡Reclamar!" : m.progress() + "/" + m.amount();
        g.drawString(f, pt, w - 6 - f.width(pt), y + 4, 0xFFFFFFFF, true);
    }

    private static void dibujar(GuiGraphics g, net.minecraft.client.DeltaTracker dt) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null || mc.screen != null && !(mc.screen instanceof net.minecraft.client.gui.screens.ChatScreen)) return;
        
        Font f = mc.font;
        int w = g.guiWidth();
        int y = 4;
        // las vidas doradas y el PvP ya los dibuja LivesHud (arriba al centro)
        JsonObject gl = ClientEvento.global();
        int yFij = gl == null ? y : y + 46;
        fijada(g, f, w, yFij);
        if (gl == null) return;
        String tarea = ClientEvento.texto(gl, "tarea");
        int prog = gl.get("progreso").getAsInt(), cant = Math.max(1, gl.get("cantidad").getAsInt());
        boolean hecha = gl.get("completada").getAsBoolean();
        long seg = ClientEvento.segundos(gl.get("segundos").getAsLong());
        int cw = Math.max(130, Math.max(f.width(tarea), f.width(gl.get("nombre").getAsString())) + 12);
        int x = w - cw - 2;
        g.fill(x, y, w - 2, y + 40, 0xAA000000);
        g.fill(x, y, x + 2, y + 40, hecha ? 0xFF55FF55 : 0xFFFF5555);
        g.drawString(f, "§c§lMISIÓN GLOBAL §e" + ClientEvento.reloj(seg), x + 6, y + 3, 0xFFFFFFFF, true);
        g.drawString(f, "§f" + tarea, x + 6, y + 14, 0xFFFFFFFF, true);
        int bw = cw - 12;
        g.fill(x + 6, y + 27, x + 6 + bw, y + 34, 0xFF333333);
        g.fill(x + 6, y + 27, x + 6 + (int) (bw * Math.min(1F, prog / (float) cant)), y + 34, hecha ? 0xFF55FF55 : 0xFFFFAA00);
        String pt = hecha ? "§a✔ ¡Hecha!" : prog + "/" + cant;
        g.drawString(f, pt, x + 6 + bw - f.width(pt), y + 27 - 0, 0xFFFFFFFF, true);
    }
}
