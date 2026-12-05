package com.hyrostudio.hyromenus.client.screen;

import com.google.gson.JsonObject;
import com.hyrostudio.hyromenus.client.ClientData;
import com.hyrostudio.hyromenus.client.ClientEvento;
import com.hyrostudio.hyromenus.evento.EventoAcciones;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Calendario de 7 dias (estilo "Upcoming Event"): cabecera roja con anillas y casillas con el icono de cada dia.
 * Los dias que aun no se activan se ven como "Día N ??".
 */
public class CalendarioScreen extends Screen implements ClientEvento.Refrescable {
    private static final int W = 290, H = 150;

    public CalendarioScreen() {
        super(Component.literal("Calendario"));
    }

    @Override
    public void refrescar() {}

    private int x0() { return (width - W) / 2; }
    private int y0() { return (height - H) / 2 - 22; }

    @Override
    protected void init() {
        int y = y0() + H + 44;
        if (ClientEvento.bool("op")) {
            addRenderableWidget(Button.builder(Component.literal("Panel de staff"),
                    b -> HyroScreen.send(EventoAcciones.ABRIR, "staff")).bounds(width / 2 - 104, y, 100, 20).build());
            addRenderableWidget(Button.builder(Component.literal("Cerrar"), b -> onClose()).bounds(width / 2 + 4, y, 100, 20).build());
        } else {
            addRenderableWidget(Button.builder(Component.literal("Cerrar"), b -> onClose()).bounds(width / 2 - 50, y, 100, 20).build());
        }
    }

    private int[] slot(int dia) {
        // fila 1: dias 1-4, fila 2: dias 5-7 (centrados)
        int i = dia - 1;
        int fila = i < 4 ? 0 : 1;
        int col = i < 4 ? i : i - 4;
        int n = fila == 0 ? 4 : 3;
        int s = 46, gap = 8;
        int totalW = n * s + (n - 1) * gap;
        int x = x0() + (W - totalW) / 2 + col * (s + gap);
        int y = y0() + 42 + fila * (s + 6);
        return new int[]{x, y, s};
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        int x = x0(), y = y0();
        int diaActual = ClientEvento.num("dia", 0);

        // sombra y cuerpo gris
        g.fill(x + 4, y + 4, x + W + 4, y + H + 4, 0xAA000000);
        g.fill(x, y, x + W, y + H, 0xFF2B2B2B);
        g.fill(x + 1, y + 1, x + W - 1, y + H - 1, 0xFFF4F4F4);
        g.fill(x + 3, y + 30, x + W - 3, y + H - 3, 0xFFC6C6C6);
        // cabecera roja
        g.fill(x + 1, y + 1, x + W - 1, y + 30, 0xFFE3333B);
        g.fill(x + 1, y + 26, x + W - 1, y + 30, 0xFFB8222A);
        // anillas
        for (int i = 0; i < 16; i++) {
            int ax = x + 12 + i * ((W - 24) / 15);
            g.fill(ax - 2, y - 6, ax + 2, y + 6, 0xFFEDEDED);
            g.fill(ax - 2, y + 4, ax + 2, y + 6, 0xFF9A9A9A);
        }
        g.pose().pushPose();
        g.pose().translate(x + 12, y + 10, 0);
        g.pose().scale(1.5F, 1.5F, 1F);
        g.drawString(font, "Calendario del evento", 0, 0, 0xFFFFFFFF, true);
        g.pose().popPose();

        List<Component> tip = new ArrayList<>();
        for (int dia = 1; dia <= 7; dia++) {
            int[] s = slot(dia);
            int sx = s[0], sy = s[1], sz = s[2];
            boolean visible = ClientEvento.activado(dia) || dia == diaActual;
            boolean hoy = dia == diaActual;
            // casilla estilo inventario
            g.fill(sx - 1, sy - 1, sx + sz + 1, sy + sz + 1, hoy ? 0xFFFFC21A : 0xFF8B8B8B);
            g.fill(sx, sy, sx + sz, sy + sz, 0xFF373737);
            g.fill(sx + 1, sy + 1, sx + sz, sy + sz, 0xFFFFFFFF);
            g.fill(sx + 1, sy + 1, sx + sz - 1, sy + sz - 1, visible ? 0xFF8B8B8B : 0xFF6E6E6E);
            JsonObject info = ClientEvento.infoDia(dia);
            if (visible) {
                ItemStack icono = ClientData.icon(info.has("icono") ? info.get("icono").getAsString() : "", "");
                g.pose().pushPose();
                g.pose().translate(sx + sz / 2F - 16, sy + sz / 2F - 17, 0);
                g.pose().scale(2F, 2F, 1F);
                g.renderItem(icono, 0, 0);
                g.pose().popPose();
                if (!hoy) g.drawString(font, "✔", sx + 3, sy + 3, 0xFF55FF55, true);
            } else {
                g.pose().pushPose();
                g.pose().translate(sx + sz / 2F, sy + sz / 2F - 9, 300);
                g.pose().scale(2.2F, 2.2F, 1F);
                g.drawCenteredString(font, "?", 0, 0, 0xFFDDDDDD);
                g.pose().popPose();
            }
            String num = visible ? String.valueOf(dia) : dia + "??";
            g.pose().pushPose();
            g.pose().translate(0, 0, 300);
            g.drawString(font, num, sx + sz - 2 - font.width(num), sy + sz - 10, 0xFFFFFFFF, true);
            g.pose().popPose();
            if (mx >= sx && mx < sx + sz && my >= sy && my < sy + sz) {
                if (visible) {
                    tip.add(Component.literal("§6§lDía " + dia + (hoy ? " §a(hoy)" : "")));
                    if (info.has("titulo")) tip.add(Component.literal("§f" + info.get("titulo").getAsString()));
                } else {
                    tip.add(Component.literal("§7Día " + dia + " ??"));
                    tip.add(Component.literal("§8Todavía no se ha revelado"));
                }
            }
        }

        // informacion bajo el calendario
        int iy = y + H + 6;
        String hoyTxt = diaActual > 0
                ? "§6Hoy: Día " + diaActual + " §7— §f" + (ClientEvento.infoDia(diaActual).has("titulo") ? ClientEvento.infoDia(diaActual).get("titulo").getAsString() : "")
                : ClientEvento.bool("eventoIniciado") ? "§7Ahora no hay ningún día activo." : "§7El evento todavía no ha empezado.";
        g.drawCenteredString(font, hoyTxt, width / 2, iy, 0xFFFFFFFF);
        int vidas = ClientEvento.num("vidas", 3), max = ClientEvento.num("vidasMax", 3);
        g.drawCenteredString(font, "§7Vidas doradas: §6" + "❤".repeat(Math.max(0, vidas)) + "§8" + "❤".repeat(Math.max(0, max - vidas))
                + (ClientEvento.bool("pvp") ? "   §c⚔ PvP activo" : ""), width / 2, iy + 12, 0xFFFFFFFF);
        JsonObject gl = ClientEvento.global();
        if (gl != null) {
            g.drawCenteredString(font, "§cMisión global: §f" + ClientEvento.texto(gl, "tarea") + " §e"
                    + ClientEvento.reloj(ClientEvento.segundos(gl.get("segundos").getAsLong())), width / 2, iy + 24, 0xFFFFFFFF);
        }
        if (!tip.isEmpty()) g.renderComponentTooltip(font, tip, mx, my);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
