package com.hyrostudio.hyromenus.client.screen;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.hyrostudio.hyromenus.client.ClientEvento;
import com.hyrostudio.hyromenus.evento.EventoAcciones;
import com.hyrostudio.hyromenus.staff.Staff;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/** Vidas doradas de todos: quién sigue vivo, cuántas vidas le quedan y quién está eliminado. El staff puede revivir. */
public class VidasScreen extends Screen implements ClientEvento.Refrescable {
    private static final int POR_PAGINA = 10;
    private int pagina = 0;

    public VidasScreen() {
        super(Component.literal("Vidas"));
    }

    @Override
    public void refrescar() {
        rebuildWidgets();
    }

    private static List<JsonObject> lista() {
        List<JsonObject> l = new ArrayList<>();
        for (JsonElement e : ClientEvento.arr("todos")) l.add(e.getAsJsonObject());
        return l;
    }

    @Override
    protected void init() {
        List<JsonObject> l = lista();
        int paginas = Math.max(1, (l.size() + POR_PAGINA - 1) / POR_PAGINA);
        if (pagina >= paginas) pagina = paginas - 1;
        int cx = width / 2, y = height / 2 - 100;
        boolean op = ClientEvento.bool("op");
        if (op) {
            for (int i = 0; i < POR_PAGINA; i++) {
                int idx = pagina * POR_PAGINA + i;
                if (idx >= l.size()) break;
                JsonObject j = l.get(idx);
                String n = j.get("n").getAsString();
                addRenderableWidget(Button.builder(Component.literal(j.get("eliminado").getAsBoolean() ? "§6Revivir" : "§7Revivir"), b -> {
                    JsonObject o = new JsonObject();
                    o.addProperty("jugador", n);
                    HyroScreen.send(Staff.REVIVIR, o.toString());
                    HyroScreen.send(EventoAcciones.ABRIR, "vidas");
                }).bounds(cx + 104, y + 20 + i * 17, 56, 15).build());
            }
        } else if (ClientEvento.num("mis_vidas", 0) >= 2) {
            // jugadores: revivir a un eliminado regalándole 1 de tus vidas doradas
            for (int i = 0; i < POR_PAGINA; i++) {
                int idx = pagina * POR_PAGINA + i;
                if (idx >= l.size()) break;
                JsonObject j = l.get(idx);
                if (!j.get("eliminado").getAsBoolean()) continue;
                String n = j.get("n").getAsString();
                addRenderableWidget(Button.builder(Component.literal("§6Dar 1 vida"), b -> HyroScreen.send(EventoAcciones.DAR_VIDA, n))
                        .bounds(cx + 100, y + 20 + i * 17, 62, 15).build());
            }
        }
        int by = y + 20 + POR_PAGINA * 17 + 6;
        addRenderableWidget(Button.builder(Component.literal("◀"), b -> { pagina = Math.max(0, pagina - 1); rebuildWidgets(); }).bounds(cx - 160, by, 20, 20).build());
        addRenderableWidget(Button.builder(Component.literal("▶"), b -> { pagina = Math.min(paginas - 1, pagina + 1); rebuildWidgets(); }).bounds(cx + 140, by, 20, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Actualizar"), b -> HyroScreen.send(EventoAcciones.ABRIR, "vidas")).bounds(cx - 104, by, 100, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Cerrar"), b -> onClose()).bounds(cx + 4, by, 100, 20).build());
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        List<JsonObject> l = lista();
        int cx = width / 2, y = height / 2 - 100;
        g.fill(cx - 168, y - 14, cx + 168, y + 20 + POR_PAGINA * 17 + 32, 0xAA000000);
        long vivos = l.stream().filter(j -> !j.get("eliminado").getAsBoolean()).count();
        g.drawCenteredString(font, "§6§lVIDAS DORADAS §7— " + vivos + " vivos · " + (l.size() - vivos) + " eliminados", cx, y - 6, 0xFFFFFFFF);
        g.drawString(font, "§8Jugador", cx - 160, y + 8, 0xFFFFFFFF, false);
        g.drawString(font, "§8Vidas", cx - 40, y + 8, 0xFFFFFFFF, false);
        g.drawString(font, "§8Estado", cx + 40, y + 8, 0xFFFFFFFF, false);
        int max = ClientEvento.num("vidasMax", 3);
        for (int i = 0; i < POR_PAGINA; i++) {
            int idx = pagina * POR_PAGINA + i;
            if (idx >= l.size()) break;
            JsonObject j = l.get(idx);
            int ry = y + 24 + i * 17;
            boolean elim = j.get("eliminado").getAsBoolean();
            int v = Math.max(0, j.get("vidas").getAsInt());
            if (i % 2 == 0) g.fill(cx - 164, ry - 4, cx + 100, ry + 12, 0x22FFFFFF);
            g.drawString(font, (j.get("en_linea").getAsBoolean() ? "§a● " : "§8● ") + (elim ? "§7§m" : "§f") + j.get("n").getAsString(), cx - 160, ry, 0xFFFFFFFF, false);
            g.drawString(font, "§6" + "❤".repeat(Math.min(v, 10)) + "§8" + "❤".repeat(Math.max(0, max - v)), cx - 40, ry, 0xFFFFFFFF, false);
            g.drawString(font, elim ? "§c☠ Eliminado" : v == 1 ? "§e¡Última vida!" : "§aVivo", cx + 40, ry, 0xFFFFFFFF, false);
        }
        if (l.isEmpty()) g.drawCenteredString(font, "§7Todavía no hay jugadores.", cx, y + 40, 0xFFFFFFFF);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
