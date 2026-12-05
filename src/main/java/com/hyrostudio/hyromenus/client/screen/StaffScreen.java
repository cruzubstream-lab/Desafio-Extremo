package com.hyrostudio.hyromenus.client.screen;

import com.hyrostudio.hyromenus.client.ClientEvento;
import com.hyrostudio.hyromenus.evento.EventoAcciones;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Panel de staff: activar/desactivar dias, PvP, misiones globales, guia, bloqueos y vidas. */
public class StaffScreen extends Screen implements ClientEvento.Refrescable {
    private boolean confirmarVidas = false;

    public StaffScreen() {
        super(Component.literal("Panel de staff"));
    }

    @Override
    public void refrescar() {
        rebuildWidgets();
    }

    private static void enviar(int accion, String dato) {
        HyroScreen.send(accion, dato);
    }

    @Override
    protected void init() {
        int cx = width / 2, y = height / 2 - 86;
        int actual = ClientEvento.num("dia", 0);
        // dias
        for (int d = 1; d <= 7; d++) {
            int dia = d;
            boolean hoy = d == actual;
            boolean visto = ClientEvento.activado(d);
            String txt = hoy ? "§a▶ Día " + d : visto ? "§7Día " + d + " ✔" : "Día " + d;
            int bx = cx - 150 + (d - 1) * 43;
            Button b = Button.builder(Component.literal(txt), x -> enviar(hoy ? EventoAcciones.DIA_OFF : EventoAcciones.DIA_ON, String.valueOf(dia)))
                    .bounds(bx, y + 14, 41, 20)
                    .tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(hoy
                            ? "Día activo. Clic para terminar la sesión de hoy."
                            : "Activar el día " + d + ": empiezan sus misiones globales, el PvP aleatorio y los 10 cambios de dificultad.")))
                    .build();
            addRenderableWidget(b);
        }
        int y2 = y + 54;
        addRenderableWidget(Button.builder(Component.literal("Siguiente misión global ya"), b -> enviar(EventoAcciones.GLOBAL_SIG, ""))
                .bounds(cx - 150, y2, 148, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Cancelar misión global"), b -> enviar(EventoAcciones.GLOBAL_CANCEL, ""))
                .bounds(cx + 2, y2, 148, 20).build());
        addRenderableWidget(Button.builder(Component.literal("§cActivar PvP"), b -> enviar(EventoAcciones.PVP_ON, ""))
                .bounds(cx - 150, y2 + 24, 148, 20).build());
        addRenderableWidget(Button.builder(Component.literal("§aDesactivar PvP"), b -> enviar(EventoAcciones.PVP_OFF, ""))
                .bounds(cx + 2, y2 + 24, 148, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Invocar guía de misiones aquí"), b -> enviar(EventoAcciones.GUIA, ""))
                .bounds(cx - 150, y2 + 48, 148, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Editar misiones globales"), b -> enviar(EventoAcciones.ABRIR, "globales"))
                .bounds(cx + 2, y2 + 48, 148, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Bloqueos (dimensiones/objetos)"), b -> enviar(EventoAcciones.ABRIR, "bloqueos"))
                .bounds(cx - 150, y2 + 72, 148, 20).build());
        addRenderableWidget(Button.builder(Component.literal(confirmarVidas ? "§c¿Seguro? Clic otra vez" : "Reiniciar vidas de todos"), b -> {
            if (confirmarVidas) {
                enviar(EventoAcciones.REVIVIR_TODOS, "");
                confirmarVidas = false;
            } else {
                confirmarVidas = true;
            }
            rebuildWidgets();
        }).bounds(cx + 2, y2 + 72, 148, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Volver al calendario"), b -> enviar(EventoAcciones.ABRIR, "calendario"))
                .bounds(cx - 75, y2 + 104, 150, 20).build());
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        int cx = width / 2, y = height / 2 - 86;
        g.fill(cx - 158, y - 22, cx + 158, y + 186, 0x66000000);
        g.drawCenteredString(font, "§6§lPANEL DE STAFF §7— Desafío Extremo", cx, y - 14, 0xFFFFFFFF);
        g.drawString(font, "§eDías §7(clic para activar; el activo se termina con otro clic)", cx - 150, y + 2, 0xFFFFFFFF, false);
        int actual = ClientEvento.num("dia", 0);
        String estado;
        if (actual == 0) estado = "§7Ningún día activo.";
        else {
            var gl = ClientEvento.global();
            estado = "§aDía " + actual + " activo  §7· PvP: " + (ClientEvento.bool("pvp") ? "§cON" : "§aOFF")
                    + " §7(cambia en " + ClientEvento.reloj(ClientEvento.segundos(ClientEvento.num("pvpCambio", 0))) + ")"
                    + (gl != null ? "  §7· Global en curso" : "  §7· Próxima global en " + ClientEvento.reloj(ClientEvento.segundos(ClientEvento.num("proximaGlobal", 0))));
        }
        g.drawCenteredString(font, estado, cx, y + 40, 0xFFFFFFFF);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
