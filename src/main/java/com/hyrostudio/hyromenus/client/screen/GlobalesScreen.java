package com.hyrostudio.hyromenus.client.screen;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.hyrostudio.hyromenus.client.ClientData;
import com.hyrostudio.hyromenus.client.ClientEvento;
import com.hyrostudio.hyromenus.evento.EventoAcciones;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/** Lista de misiones globales por dia (solo staff): ver, editar, borrar y crear nuevas. */
public class GlobalesScreen extends Screen implements ClientEvento.Refrescable {
    private static final int POR_PAGINA = 7;
    private final Screen padre;
    private int dia;
    private int pagina = 0;

    public GlobalesScreen(Screen padre) {
        super(Component.literal("Misiones globales"));
        this.padre = padre;
        this.dia = Math.max(1, ClientEvento.num("dia", 1));
    }

    @Override
    public void refrescar() {
        rebuildWidgets();
    }

    private List<JsonObject> delDia() {
        List<JsonObject> out = new ArrayList<>();
        for (JsonElement e : ClientEvento.arr("globales")) {
            JsonObject o = e.getAsJsonObject();
            if (o.has("dia") && o.get("dia").getAsInt() == dia) out.add(o);
        }
        return out;
    }

    private boolean hecha(String id) {
        for (JsonElement e : ClientEvento.arr("hechas")) if (e.getAsString().equals(id)) return true;
        return false;
    }

    @Override
    protected void init() {
        int cx = width / 2, y = height / 2 - 100;
        for (int d = 1; d <= 7; d++) {
            int dd = d;
            addRenderableWidget(Button.builder(Component.literal((d == dia ? "§e" : "") + "Día " + d), b -> { dia = dd; pagina = 0; rebuildWidgets(); })
                    .bounds(cx - 160 + (d - 1) * 46, y, 44, 20).build());
        }
        List<JsonObject> lista = delDia();
        int paginas = Math.max(1, (lista.size() + POR_PAGINA - 1) / POR_PAGINA);
        if (pagina >= paginas) pagina = paginas - 1;
        for (int i = 0; i < POR_PAGINA; i++) {
            int idx = pagina * POR_PAGINA + i;
            if (idx >= lista.size()) break;
            JsonObject o = lista.get(idx);
            int ry = y + 26 + i * 22;
            addRenderableWidget(Button.builder(Component.literal("Editar"), b -> minecraft.setScreen(new GlobalEditorScreen(this, o, dia)))
                    .bounds(cx + 76, ry, 50, 20).build());
            addRenderableWidget(Button.builder(Component.literal("§cX"), b -> HyroScreen.send(EventoAcciones.GLOBAL_BORRAR, o.get("id").getAsString()))
                    .bounds(cx + 130, ry, 20, 20).build());
        }
        int by = y + 26 + POR_PAGINA * 22 + 4;
        addRenderableWidget(Button.builder(Component.literal("◀"), b -> { pagina = Math.max(0, pagina - 1); rebuildWidgets(); }).bounds(cx - 160, by, 20, 20).build());
        addRenderableWidget(Button.builder(Component.literal("▶"), b -> { pagina = Math.min(paginas - 1, pagina + 1); rebuildWidgets(); }).bounds(cx + 140, by, 20, 20).build());
        addRenderableWidget(Button.builder(Component.literal("§a+ Nueva misión global"), b -> minecraft.setScreen(new GlobalEditorScreen(this, null, dia)))
                .bounds(cx - 70, by, 140, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Volver"), b -> HyroScreen.send(EventoAcciones.ABRIR, "staff"))
                .bounds(cx - 50, by + 24, 100, 20).build());
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        int cx = width / 2, y = height / 2 - 100;
        g.fill(cx - 168, y - 16, cx + 168, y + 26 + POR_PAGINA * 22 + 52, 0x66000000);
        JsonArray todas = ClientEvento.arr("globales");
        List<JsonObject> lista = delDia();
        g.drawCenteredString(font, "§6§lMISIONES GLOBALES §7(" + todas.size() + " en total, " + lista.size() + " el día " + dia + ")", cx, y - 11, 0xFFFFFFFF);
        for (int i = 0; i < POR_PAGINA; i++) {
            int idx = pagina * POR_PAGINA + i;
            if (idx >= lista.size()) break;
            JsonObject o = lista.get(idx);
            int ry = y + 26 + i * 22;
            g.renderItem(ClientData.icon(o.has("icon") ? o.get("icon").getAsString() : "", o.has("target") ? o.get("target").getAsString() : ""), cx - 160, ry + 2);
            String nombre = o.has("name") ? o.get("name").getAsString() : "?";
            if (font.width(nombre) > 150) nombre = font.plainSubstrByWidth(nombre, 146) + "…";
            g.drawString(font, (hecha(o.get("id").getAsString()) ? "§8✔ " : "§f") + nombre, cx - 140, ry + 2, 0xFFFFFFFF, true);
            String det = MissionsScreen.typeName(o.has("type") ? o.get("type").getAsString() : "craft") + " x" + (o.has("amount") ? o.get("amount").getAsInt() : 1)
                    + " · " + (o.has("minutos") ? o.get("minutos").getAsInt() : 20) + " min";
            g.drawString(font, "§7" + det, cx - 140, ry + 11, 0xFFFFFFFF, false);
        }
    }

    @Override
    public void onClose() {
        minecraft.setScreen(padre);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
