package com.hyrostudio.hyromenus.client.screen;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.hyrostudio.hyromenus.client.ClientData;
import com.hyrostudio.hyromenus.evento.EventoAcciones;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;

import java.util.ArrayList;
import java.util.List;

/** Editor de una mision global: objetivo desde la mano, tipo, cantidad, minutos, dia y premios desde la mano. */
public class GlobalEditorScreen extends Screen {
    private static final String[] TIPOS = {"craft", "mine", "kill", "collect"};
    private final Screen padre;
    private final String id;
    private String nombre = "", objetivo = "", tipo = "collect", cantidad = "1", minutos = "20";
    private int dia;
    private boolean corazon = true;
    private final List<JsonObject> premios = new ArrayList<>();
    private int xp = 0;

    public GlobalEditorScreen(Screen padre, JsonObject g, int dia) {
        super(Component.literal("Misión global"));
        this.padre = padre;
        this.dia = dia;
        if (g != null) {
            id = g.get("id").getAsString();
            nombre = str(g, "name");
            objetivo = str(g, "target");
            tipo = g.has("type") ? g.get("type").getAsString() : "collect";
            cantidad = String.valueOf(g.has("amount") ? g.get("amount").getAsInt() : 1);
            minutos = String.valueOf(g.has("minutos") ? g.get("minutos").getAsInt() : 20);
            this.dia = g.has("dia") ? g.get("dia").getAsInt() : dia;
            corazon = !g.has("corazon") || g.get("corazon").getAsBoolean();
            if (g.has("rewards")) for (JsonElement e : g.getAsJsonArray("rewards")) {
                JsonObject r = e.getAsJsonObject();
                if (r.has("xp")) xp += r.get("xp").getAsInt();
                else premios.add(r.deepCopy());
            }
        } else {
            id = "";
        }
    }

    private static String str(JsonObject o, String k) {
        return o.has(k) ? o.get(k).getAsString() : "";
    }

    private EditBox caja(int x, int y, int w, String v, int max, java.util.function.Consumer<String> set) {
        EditBox b = new EditBox(font, x, y, w, 18, Component.empty());
        b.setMaxLength(max);
        b.setValue(v);
        b.setResponder(set);
        addRenderableWidget(b);
        return b;
    }

    private ItemStack mano() {
        return minecraft != null && minecraft.player != null ? minecraft.player.getMainHandItem() : ItemStack.EMPTY;
    }

    @Override
    protected void init() {
        int cx = width / 2, y = height / 2 - 100;
        caja(cx - 150, y + 12, 300, nombre, 60, v -> nombre = v).setHint(Component.literal("Nombre (ej: Cazadores de zombis)"));
        int bx = cx - 150;
        for (String t : TIPOS) {
            addRenderableWidget(Button.builder(Component.literal((t.equals(tipo) ? "§e" : "") + MissionsScreen.typeName(t)), b -> { tipo = t; rebuildWidgets(); })
                    .bounds(bx, y + 36, 73, 20).build());
            bx += 76;
        }
        caja(cx - 150, y + 62, 200, objetivo, 100, v -> objetivo = v).setHint(Component.literal("minecraft:zombie / minecraft:iron_ore"));
        addRenderableWidget(Button.builder(Component.literal("Objeto de la mano"), b -> {
            ItemStack m = mano();
            if (m.isEmpty()) return;
            if (m.getItem() instanceof SpawnEggItem egg) {
                objetivo = BuiltInRegistries.ENTITY_TYPE.getKey(egg.getType(m)).toString();
                tipo = "kill";
            } else {
                objetivo = BuiltInRegistries.ITEM.getKey(m.getItem()).toString();
                if (tipo.equals("kill")) tipo = m.getItem() instanceof BlockItem ? "mine" : "collect";
            }
            if (nombre.isBlank()) nombre = m.getHoverName().getString();
            rebuildWidgets();
        }).bounds(cx + 54, y + 61, 96, 20).build());
        caja(cx - 150, y + 96, 60, cantidad, 5, v -> cantidad = v);
        caja(cx - 60, y + 96, 60, minutos, 4, v -> minutos = v);
        addRenderableWidget(Button.builder(Component.literal("-"), b -> { dia = Math.max(1, dia - 1); rebuildWidgets(); }).bounds(cx + 30, y + 95, 20, 20).build());
        addRenderableWidget(Button.builder(Component.literal("+"), b -> { dia = Math.min(7, dia + 1); rebuildWidgets(); }).bounds(cx + 96, y + 95, 20, 20).build());
        addRenderableWidget(Button.builder(Component.literal("❤ " + (corazon ? "§aSÍ" : "§7NO")), b -> { corazon = !corazon; rebuildWidgets(); })
                .bounds(cx + 120, y + 95, 30, 20).build());
        addRenderableWidget(Button.builder(Component.literal("+ Premio de la mano"), b -> {
            ItemStack m = mano();
            if (m.isEmpty() || premios.size() >= 6) return;
            JsonObject r = new JsonObject();
            r.addProperty("item", BuiltInRegistries.ITEM.getKey(m.getItem()).toString());
            r.addProperty("count", m.getCount());
            premios.add(r);
            rebuildWidgets();
        }).bounds(cx - 150, y + 128, 120, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Quitar"), b -> { premios.clear(); xp = 0; rebuildWidgets(); })
                .bounds(cx - 26, y + 128, 50, 20).build());
        addRenderableWidget(Button.builder(Component.literal("-"), b -> { xp = Math.max(0, xp - 1); rebuildWidgets(); }).bounds(cx + 30, y + 128, 20, 20).build());
        addRenderableWidget(Button.builder(Component.literal("§aXP " + xp), b -> { xp = Math.min(30, xp + 1); rebuildWidgets(); }).bounds(cx + 52, y + 128, 74, 20).build());
        addRenderableWidget(Button.builder(Component.literal("+"), b -> { xp = Math.min(30, xp + 1); rebuildWidgets(); }).bounds(cx + 128, y + 128, 20, 20).build());
        addRenderableWidget(Button.builder(Component.literal("§aGuardar"), b -> guardar()).bounds(cx - 104, y + 180, 100, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Cancelar"), b -> onClose()).bounds(cx + 4, y + 180, 100, 20).build());
    }

    private void guardar() {
        JsonObject o = new JsonObject();
        if (!id.isEmpty()) o.addProperty("id", id);
        o.addProperty("name", nombre.trim());
        o.addProperty("type", tipo);
        o.addProperty("target", objetivo.trim());
        o.addProperty("icon", tipo.equals("kill") ? "" : objetivo.trim());
        o.addProperty("amount", parse(cantidad, 1, 1, 9999));
        o.addProperty("minutos", parse(minutos, 20, 1, 360));
        o.addProperty("dia", dia);
        o.addProperty("corazon", corazon);
        JsonArray r = new JsonArray();
        premios.forEach(r::add);
        if (xp > 0) {
            JsonObject x = new JsonObject();
            x.addProperty("xp", xp);
            r.add(x);
        }
        o.add("rewards", r);
        HyroScreen.send(EventoAcciones.GLOBAL_GUARDAR, o.toString());
        // el servidor responde reabriendo la lista
    }

    private static int parse(String s, int def, int min, int max) {
        try { return Math.max(min, Math.min(max, Integer.parseInt(s.trim()))); } catch (Exception e) { return def; }
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        int cx = width / 2, y = height / 2 - 100;
        g.fill(cx - 160, y - 18, cx + 160, y + 206, 0x66000000);
        g.drawCenteredString(font, "§6§l" + (id.isEmpty() ? "NUEVA MISIÓN GLOBAL" : "EDITAR MISIÓN GLOBAL"), cx, y - 10, 0xFFFFFFFF);
        g.drawString(font, "§7Objetivo (pon el objeto en la mano; huevo de spawn = matar ese mob)", cx - 150, y + 84 - 34 + 8 + 24 - 26, 0xFFFFFFFF, false);
        g.drawString(font, "§7Cantidad", cx - 150, y + 86, 0xFFFFFFFF, false);
        g.drawString(font, "§7Minutos", cx - 60, y + 86, 0xFFFFFFFF, false);
        g.drawString(font, "§7Día", cx + 30, y + 86, 0xFFFFFFFF, false);
        g.drawCenteredString(font, "§f" + dia, cx + 73, y + 101, 0xFFFFFFFF);
        g.drawString(font, "§7Premios (máx. 6) — al cumplirla también da +1 ❤ si está en SÍ", cx - 150, y + 152, 0xFFFFFFFF, false);
        int px = cx - 150;
        for (JsonObject r : premios) {
            ItemStack st = ClientData.icon(str(r, "item"), "");
            st.setCount(Math.max(1, r.has("count") ? r.get("count").getAsInt() : 1));
            g.renderItem(st, px, y + 162);
            g.renderItemDecorations(font, st, px, y + 162);
            px += 20;
        }
        if (xp > 0) g.drawString(font, "§a+ " + xp + " niveles de XP", px + 4, y + 166, 0xFFFFFFFF, false);
        else if (premios.isEmpty()) g.drawString(font, "§8(sin premios)", cx - 150, y + 166, 0xFFFFFFFF, false);
        if (!objetivo.isBlank() && !tipo.equals("kill")) g.renderItem(ClientData.icon(objetivo, objetivo), cx + 132, y - 14);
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
