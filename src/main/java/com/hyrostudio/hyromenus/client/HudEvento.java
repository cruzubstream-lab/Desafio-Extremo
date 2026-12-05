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

/** HUD del evento: vidas doradas, indicador de PvP y tarjeta de la mision global en curso. */
@EventBusSubscriber(modid = HyroMenus.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class HudEvento {
    private HudEvento() {}

    @SubscribeEvent
    public static void registrar(RegisterGuiLayersEvent e) {
        e.registerAbove(VanillaGuiLayers.SCOREBOARD_SIDEBAR, ResourceLocation.fromNamespaceAndPath(HyroMenus.MODID, "evento"), HudEvento::dibujar);
    }

    private static void dibujar(GuiGraphics g, net.minecraft.client.DeltaTracker dt) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null || mc.screen != null && !(mc.screen instanceof net.minecraft.client.gui.screens.ChatScreen)) return;
        if (!ClientEvento.bool("eventoIniciado")) return;
        Font f = mc.font;
        int w = g.guiWidth();
        int y = 4;
        // vidas doradas (arriba a la derecha)
        int vidas = ClientEvento.num("vidas", 3), max = ClientEvento.num("vidasMax", 3);
        String v = "§6" + "❤".repeat(Math.max(0, vidas)) + "§8" + "❤".repeat(Math.max(0, max - vidas));
        int vw = f.width("Vidas ") + f.width(v);
        g.fill(w - vw - 10, y - 2, w - 2, y + 10, 0x88000000);
        g.drawString(f, "§eVidas §r" + v, w - vw - 6, y, 0xFFFFFFFF, true);
        y += 14;
        if (ClientEvento.bool("pvp")) {
            String p = "§c§l⚔ PvP";
            g.fill(w - f.width(p) - 10, y - 2, w - 2, y + 10, 0x88400000);
            g.drawString(f, p, w - f.width(p) - 6, y, 0xFFFFFFFF, true);
            y += 14;
        }
        JsonObject gl = ClientEvento.global();
        if (gl == null) return;
        String tarea = gl.get("tarea").getAsString();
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
