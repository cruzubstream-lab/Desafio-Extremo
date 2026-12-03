package com.hyrostudio.hyroteams.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.hyrostudio.hyroteams.TeamColors;
import com.hyrostudio.hyroteams.TeamsLogic;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import org.lwjgl.glfw.GLFW;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.UUID;

/**
 * Menú de equipos (tecla J), con el estilo del menú de clanes de la foto: marco morado, cabecera con el icono,
 * nombre y miembros, pestañas, chat privado y lista de jugadores. Ocupa el 65 % de la pantalla.
 * Todo se dibuja en un lienzo virtual de 420 x 262 que se escala al tamaño de la pantalla.
 */
public class TeamsScreen extends Screen {
    static final int VW = 420, VH = 262;
    public static final float SIZE = 0.65f;

    static final int BG = 0xF2140E1C, PANEL = 0xFF0F0B16, BORDER = 0xFF4E3868, BORDER_HI = 0xFF9B79C8, ACCENT = 0xFFC9A6FF,
            TEXT = 0xFFEDE6F5, SUB = 0xFFA898B8, GOLD = 0xFFFFC94A, GREEN = 0xFF66E08A, RED = 0xFFFF6B6B, TAB = 0xFF1E1530,
            TAB_ON = 0xFF3A2650;

    private float k = 1;
    private int ox, oy;
    private int tab = 0;
    private EditBox nameBox, chatBox;
    private int selColor = -1;
    private int chatScroll = 0;
    private long disbandConfirm = 0;
    private final List<Component> tooltip = new ArrayList<>();
    private final SimpleDateFormat hhmm = new SimpleDateFormat("HH:mm");

    public TeamsScreen() {
        super(Component.literal("Equipos"));
    }

    // ------------------------------------------------------------------ datos

    JsonObject team() {
        return ClientTeams.state.has("team") && ClientTeams.state.get("team").isJsonObject() ? ClientTeams.state.getAsJsonObject("team") : null;
    }

    static JsonArray arr(JsonObject o, String k) {
        return o != null && o.has(k) && o.get(k).isJsonArray() ? o.getAsJsonArray(k) : new JsonArray();
    }

    static String str(JsonObject o, String k) { return o != null && o.has(k) ? o.get(k).getAsString() : ""; }

    boolean isOwner() {
        JsonObject t = team();
        return t != null && minecraft.player != null && str(t, "owner").equals(minecraft.player.getUUID().toString());
    }

    String usedBy(int color) {
        JsonObject used = ClientTeams.state.has("used") ? ClientTeams.state.getAsJsonObject("used") : new JsonObject();
        return used.has(String.valueOf(color)) ? used.get(String.valueOf(color)).getAsString() : null;
    }

    String[] tabs() {
        if (team() != null) return new String[]{"Principal", "Invitar", "Gestión"};
        int n = arr(ClientTeams.state, "invites").size();
        return new String[]{"Crear equipo", "Invitaciones" + (n > 0 ? " (" + n + ")" : "")};
    }

    public void onData() {
        if (tab >= tabs().length) tab = 0;
        JsonObject t = team();
        if (t != null && !nameBox.isFocused()) nameBox.setValue(str(t, "name"));
        if (t != null) selColor = t.get("color").getAsInt();
    }

    // ------------------------------------------------------------------ tamaño

    @Override
    protected void init() {
        float raw = Math.min(width * SIZE / VW, height * SIZE / VH);
        k = Math.max(0.5f, (float) Math.floor(raw * 4f) / 4f);
        ox = Math.round((width - VW * k) / 2f);
        oy = Math.round((height - VH * k) / 2f);
        String keepName = nameBox != null ? nameBox.getValue() : "";
        String keepChat = chatBox != null ? chatBox.getValue() : "";
        nameBox = new EditBox(font, 14, 112, 200, 16, Component.literal("Nombre"));
        nameBox.setMaxLength(TeamsLogic.MAX_NAME);
        nameBox.setHint(Component.literal("Nombre del equipo (cualquier letra)"));
        nameBox.setValue(keepName);
        chatBox = new EditBox(font, 14, 228, 196, 16, Component.literal("Mensaje"));
        chatBox.setMaxLength(200);
        chatBox.setHint(Component.literal("Mensaje para tu equipo"));
        chatBox.setValue(keepChat);
        if (ClientTeams.loaded) onData();
    }

    double vx(double mx) { return (mx - ox) / k; }
    double vy(double my) { return (my - oy) / k; }

    static boolean in(double x, double y, int rx, int ry, int rw, int rh) { return x >= rx && x < rx + rw && y >= ry && y < ry + rh; }

    // ------------------------------------------------------------------ dibujo

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float pt) {
        renderBackground(g, mouseX, mouseY, pt);
        tooltip.clear();
        int mx = (int) Math.floor(vx(mouseX)), my = (int) Math.floor(vy(mouseY));
        g.pose().pushPose();
        g.pose().translate(ox, oy, 0);
        g.pose().scale(k, k, 1);

        frame(g);
        header(g, mx, my);
        tabsRow(g, mx, my);
        if (!ClientTeams.loaded) {
            center(g, "Cargando...", VW / 2, 150, SUB);
        } else if (team() != null) {
            switch (tab) {
                case 0 -> mainTab(g, mx, my, pt);
                case 1 -> inviteTab(g, mx, my);
                default -> manageTab(g, mx, my, pt);
            }
        } else {
            if (tab == 0) createTab(g, mx, my, pt); else invitesTab(g, mx, my);
        }
        // mensaje del servidor
        long age = Util.getMillis() - ClientTeams.messageTime;
        if (!ClientTeams.message.isEmpty() && age < 4000) center(g, ClientTeams.message, VW / 2, VH - 11, ClientTeams.messageOk ? GREEN : RED);

        g.pose().popPose();
        if (!tooltip.isEmpty()) g.renderComponentTooltip(font, tooltip, mouseX, mouseY);
    }

    void frame(GuiGraphics g) {
        box(g, 0, 0, VW, VH, BORDER, BG);
        g.fill(2, 2, VW - 2, 3, 0x44FFFFFF);
        // esquinas decoradas
        int[][] c = {{0, 0}, {VW - 8, 0}, {0, VH - 8}, {VW - 8, VH - 8}};
        for (int[] p : c) { g.fill(p[0], p[1], p[0] + 8, p[1] + 2, BORDER_HI); g.fill(p[0], p[1], p[0] + 2, p[1] + 8, BORDER_HI); }
        g.fill(VW - 8, 0, VW, 2, BORDER_HI); g.fill(VW - 2, 0, VW, 8, BORDER_HI);
        g.fill(0, VH - 2, 8, VH, BORDER_HI); g.fill(VW - 8, VH - 2, VW, VH, BORDER_HI); g.fill(VW - 2, VH - 8, VW, VH, BORDER_HI);
    }

    void header(GuiGraphics g, int mx, int my) {
        JsonObject t = team();
        int color = t != null ? 0xFF000000 | TeamColors.rgb(t.get("color").getAsInt()) : ACCENT;
        // icono del equipo: cuadro con su color y la inicial
        box(g, 10, 9, 38, 38, color, PANEL);
        String nm = t != null ? str(t, "name") : "";
        String ini = nm.isEmpty() ? "+" : new String(Character.toChars(nm.codePointAt(0))).toUpperCase();
        scaled(g, ini, 29, 20, 2f, color, true);
        text(g, "EQUIPOS · DESAFÍO EXTREMO", 56, 10, SUB);
        if (t != null) {
            scaled(g, str(t, "name"), 56, 21, 1.25f, color, false);
            int online = 0, total = 0;
            for (JsonElement e : arr(t, "members")) { total++; if (e.getAsJsonObject().get("online").getAsBoolean()) online++; }
            text(g, online + " en línea · " + total + (total == 1 ? " miembro" : " miembros") + " · máx. " + ClientTeams.state.get("max").getAsInt(), 56, 36, SUB);
        } else {
            scaled(g, "Sin equipo", 56, 21, 1.25f, TEXT, false);
            text(g, "Crea tu equipo o acepta una invitación", 56, 36, SUB);
        }
        boolean hov = in(mx, my, VW - 24, 9, 14, 14);
        box(g, VW - 24, 9, 14, 14, hov ? ACCENT : BORDER, PANEL);
        center(g, "✕", VW - 17, 12, hov ? ACCENT : TEXT);
    }

    void tabsRow(GuiGraphics g, int mx, int my) {
        String[] names = tabs();
        int x = 10, w = (VW - 20 - (names.length - 1) * 4) / names.length;
        for (int i = 0; i < names.length; i++) {
            int tx = x + i * (w + 4);
            boolean on = i == tab, hov = in(mx, my, tx, 54, w, 18);
            box(g, tx, 54, w, 18, on ? BORDER_HI : hov ? ACCENT : BORDER, on ? TAB_ON : TAB);
            center(g, names[i], tx + w / 2, 59, on ? TEXT : hov ? ACCENT : SUB);
        }
    }

    // ---- pestaña Principal: chat + jugadores
    void mainTab(GuiGraphics g, int mx, int my, float pt) {
        JsonObject t = team();
        box(g, 10, 78, 254, 172, BORDER, PANEL);
        text(g, "Chat privado del equipo", 16, 84, TEXT);
        g.fill(14, 95, 260, 96, BORDER);
        List<FormattedCharSequence> lines = new ArrayList<>();
        List<Integer> colors = new ArrayList<>();
        for (JsonElement e : arr(t, "chat")) {
            JsonObject m = e.getAsJsonObject();
            String n = str(m, "n");
            String time = hhmm.format(new Date(m.get("t").getAsLong()));
            if (n.isEmpty()) {
                for (FormattedCharSequence l : font.split(Component.literal("• " + str(m, "m") + "  " + time), 240)) { lines.add(l); colors.add(SUB); }
            } else {
                lines.add(Component.literal(n + "  " + time).getVisualOrderText()); colors.add(GOLD);
                for (FormattedCharSequence l : font.split(Component.literal(str(m, "m")), 240)) { lines.add(l); colors.add(TEXT); }
            }
        }
        int visible = 12, maxScroll = Math.max(0, lines.size() - visible);
        chatScroll = Math.max(0, Math.min(chatScroll, maxScroll));
        int start = Math.max(0, lines.size() - visible - chatScroll);
        int y = 99;
        if (lines.isEmpty()) text(g, "Todavía no hay mensajes. ¡Saluda!", 16, y, SUB);
        for (int i = start; i < Math.min(lines.size(), start + visible); i++, y += 10) g.drawString(font, lines.get(i), 16, y, colors.get(i), true);
        chatBox.render(g, mx, my, pt);
        button(g, "Enviar", 214, 228, 46, 16, mx, my, true);

        box(g, 270, 78, 140, 172, BORDER, PANEL);
        text(g, "Jugadores", 276, 84, TEXT);
        g.fill(274, 95, 406, 96, BORDER);
        int ry = 99;
        for (JsonElement e : arr(t, "members")) {
            JsonObject m = e.getAsJsonObject();
            UUID u = UUID.fromString(str(m, "uuid"));
            boolean online = m.get("online").getAsBoolean(), owner = str(t, "owner").equals(u.toString());
            boolean hov = in(mx, my, 274, ry - 2, 132, 14);
            if (hov) g.fill(274, ry - 2, 406, ry + 12, 0x22FFFFFF);
            face(g, u, 276, ry, 10);
            text(g, fitStr(str(m, "name"), 70), 290, ry + 1, online ? TEXT : 0xFF6E6478);
            g.fill(400, ry + 3, 404, ry + 7, online ? GREEN : 0xFF55505C);
            if (hov && isOwner() && !owner) {
                boolean kh = in(mx, my, 362, ry - 1, 34, 12);
                box(g, 362, ry - 1, 34, 12, kh ? RED : 0xFF7A2E3A, 0xFF2A1218);
                center(g, "Echar", 379, ry + 1, kh ? 0xFFFFFFFF : RED);
            } else {
                String role = owner ? "Líder" : "Miembro";
                text(g, role, 396 - font.width(role), ry + 1, owner ? GOLD : SUB);
            }
            g.fill(274, ry + 12, 406, ry + 13, 0xFF241A33);
            ry += 15;
        }
    }

    // ---- pestaña Invitar
    void inviteTab(GuiGraphics g, int mx, int my) {
        box(g, 10, 78, VW - 20, 172, BORDER, PANEL);
        text(g, "Jugadores conectados sin equipo", 16, 84, TEXT);
        g.fill(14, 95, VW - 14, 96, BORDER);
        if (!isOwner()) { text(g, "Solo el líder del equipo puede invitar.", 16, 102, SUB); return; }
        JsonArray free = arr(ClientTeams.state, "free");
        if (free.isEmpty()) { text(g, "No hay jugadores libres conectados ahora mismo.", 16, 102, SUB); return; }
        int ry = 100;
        for (JsonElement e : free) {
            if (ry > 232) break;
            JsonObject p = e.getAsJsonObject();
            face(g, UUID.fromString(str(p, "uuid")), 16, ry, 10);
            text(g, str(p, "name"), 30, ry + 1, TEXT);
            boolean invited = p.get("invited").getAsBoolean();
            button(g, invited ? "Invitado ✓" : "Invitar", VW - 84, ry - 2, 66, 14, mx, my, !invited);
            ry += 17;
        }
    }

    // ---- pestaña Gestión
    void manageTab(GuiGraphics g, int mx, int my, float pt) {
        JsonObject t = team();
        box(g, 10, 78, VW - 20, 172, BORDER, PANEL);
        if (isOwner()) {
            text(g, "Nombre del equipo", 16, 100, SUB);
            nameBox.render(g, mx, my, pt);
            button(g, "Guardar", 220, 112, 54, 16, mx, my, true);
            text(g, "Color del equipo (✕ = ya lo usa otro equipo)", 16, 134, SUB);
            colorGrid(g, mx, my, 16, 146);
            boolean confirm = Util.getMillis() - disbandConfirm < 3000;
            button(g, confirm ? "¿Seguro? Pulsa otra vez" : "Disolver equipo", 286, 228, 118, 16, mx, my, true, RED);
            button(g, "Salir del equipo", 286, 208, 118, 16, mx, my, true);
        } else {
            text(g, "Solo el líder puede cambiar el nombre y el color.", 16, 100, SUB);
            button(g, "Salir del equipo", 286, 228, 118, 16, mx, my, true, RED);
        }
        // vista previa del nombre sobre la cabeza
        int c = 0xFF000000 | TeamColors.rgb(t.get("color").getAsInt());
        text(g, "Así te ven los demás:", 286, 100, SUB);
        preview(g, "(Team " + str(t, "name") + ") ", c);
        text(g, "Color: " + TeamColors.name(t.get("color").getAsInt()), 286, 134, c);
    }

    // ---- sin equipo: crear
    void createTab(GuiGraphics g, int mx, int my, float pt) {
        box(g, 10, 78, VW - 20, 172, BORDER, PANEL);
        text(g, "Nombre del equipo", 16, 100, SUB);
        nameBox.render(g, mx, my, pt);
        text(g, "Elige un color libre (✕ = ocupado)", 16, 134, SUB);
        colorGrid(g, mx, my, 16, 146);
        text(g, "Vista previa:", 286, 100, SUB);
        String n = TeamsLogic.clean(nameBox.getValue());
        int c = selColor >= 0 ? 0xFF000000 | TeamColors.rgb(selColor) : SUB;
        preview(g, n.isEmpty() ? "" : "(Team " + n + ") ", c);
        if (selColor >= 0) text(g, "Color: " + TeamColors.name(selColor), 286, 134, c);
        button(g, "Crear equipo", 286, 228, 118, 16, mx, my, !n.isEmpty() && selColor >= 0);
    }

    /** Nombre sobre la cabeza tal como lo verán los demás; se encoge si no cabe en el recuadro. */
    void preview(GuiGraphics g, String tag, int color) {
        String me = minecraft.player != null ? minecraft.player.getGameProfile().getName() : "Tú";
        box(g, 286, 112, 118, 16, BORDER, 0xFF000000);
        int tw = font.width(tag) + font.width(me);
        float sc = Math.min(1f, 110f / Math.max(1, tw));
        g.pose().pushPose();
        g.pose().translate(345, 120, 0);
        g.pose().scale(sc, sc, 1);
        int sx = -tw / 2;
        g.drawString(font, tag, sx, -4, color, true);
        g.drawString(font, me, sx + font.width(tag), -4, TEXT, true);
        g.pose().popPose();
    }

    // ---- sin equipo: invitaciones
    void invitesTab(GuiGraphics g, int mx, int my) {
        box(g, 10, 78, VW - 20, 172, BORDER, PANEL);
        text(g, "Invitaciones recibidas", 16, 84, TEXT);
        g.fill(14, 95, VW - 14, 96, BORDER);
        JsonArray inv = arr(ClientTeams.state, "invites");
        if (inv.isEmpty()) { text(g, "No tienes invitaciones. Pide a un líder que te invite.", 16, 102, SUB); return; }
        int ry = 100;
        for (JsonElement e : inv) {
            if (ry > 232) break;
            JsonObject o = e.getAsJsonObject();
            int c = 0xFF000000 | TeamColors.rgb(o.get("color").getAsInt());
            text(g, "(Team " + str(o, "name") + ")", 16, ry + 1, c);
            text(g, o.get("members").getAsInt() + " miembro(s)", 200, ry + 1, SUB);
            button(g, "Aceptar", VW - 150, ry - 2, 60, 14, mx, my, true, GREEN);
            button(g, "Rechazar", VW - 84, ry - 2, 66, 14, mx, my, true, RED);
            ry += 17;
        }
    }

    // ---- cuadrícula de 50 colores (10 x 5)
    static final int SW = 24, SH = 16, SG = 2;

    void colorGrid(GuiGraphics g, int mx, int my, int x0, int y0) {
        JsonObject t = team();
        int mine = t != null ? t.get("color").getAsInt() : -1;
        for (int i = 0; i < TeamColors.count(); i++) {
            int x = x0 + (i % 10) * (SW + SG), y = y0 + (i / 10) * (SH + SG);
            String owner = usedBy(i);
            boolean taken = owner != null && i != mine, sel = i == selColor, hov = in(mx, my, x, y, SW, SH);
            g.fill(x, y, x + SW, y + SH, sel ? 0xFFFFFFFF : hov && !taken ? ACCENT : 0xFF000000);
            g.fill(x + 1, y + 1, x + SW - 1, y + SH - 1, 0xFF000000 | TeamColors.rgb(i));
            if (taken) {
                g.fill(x + 1, y + 1, x + SW - 1, y + SH - 1, 0xAA000000);
                center(g, "✕", x + SW / 2, y + 4, 0xFFBBBBBB);
            }
            if (hov) {
                tooltip.add(Component.literal(TeamColors.name(i)).withColor(TeamColors.rgb(i)));
                if (taken) tooltip.add(Component.literal("§cEn uso por el equipo " + owner + " — elige otro"));
                else if (i == mine) tooltip.add(Component.literal("§7Color actual de tu equipo"));
            }
        }
    }

    int colorAt(double mx, double my, int x0, int y0) {
        for (int i = 0; i < TeamColors.count(); i++) {
            int x = x0 + (i % 10) * (SW + SG), y = y0 + (i / 10) * (SH + SG);
            if (in(mx, my, x, y, SW, SH)) return i;
        }
        return -1;
    }

    // ------------------------------------------------------------------ helpers de dibujo

    void box(GuiGraphics g, int x, int y, int w, int h, int border, int fill) {
        g.fill(x, y, x + w, y + h, border);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, fill);
    }

    void text(GuiGraphics g, String s, int x, int y, int color) { g.drawString(font, s, x, y, color, true); }

    void center(GuiGraphics g, String s, int cx, int y, int color) { g.drawString(font, s, cx - font.width(s) / 2, y, color, true); }

    void scaled(GuiGraphics g, String s, int x, int y, float sc, int color, boolean centered) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(sc, sc, 1);
        g.drawString(font, s, centered ? -font.width(s) / 2 : 0, 0, color, true);
        g.pose().popPose();
    }

    String fitStr(String s, int w) { return font.width(s) <= w ? s : font.plainSubstrByWidth(s, w - font.width("…")) + "…"; }

    void button(GuiGraphics g, String label, int x, int y, int w, int h, int mx, int my, boolean enabled) {
        button(g, label, x, y, w, h, mx, my, enabled, ACCENT);
    }

    void button(GuiGraphics g, String label, int x, int y, int w, int h, int mx, int my, boolean enabled, int accent) {
        boolean hov = enabled && in(mx, my, x, y, w, h);
        box(g, x, y, w, h, hov ? accent : enabled ? BORDER_HI : BORDER, hov ? TAB_ON : TAB);
        center(g, label, x + w / 2, y + (h - 8) / 2, enabled ? (hov ? 0xFFFFFFFF : TEXT) : 0xFF6E6478);
    }

    void face(GuiGraphics g, UUID u, int x, int y, int size) {
        PlayerInfo info = minecraft.getConnection() != null ? minecraft.getConnection().getPlayerInfo(u) : null;
        PlayerFaceRenderer.draw(g, info != null ? info.getSkin() : DefaultPlayerSkin.get(u), x, y, size);
    }

    // ------------------------------------------------------------------ entrada

    @Override
    public boolean mouseClicked(double rmx, double rmy, int button) {
        double mx = vx(rmx), my = vy(rmy);
        if (in(mx, my, VW - 24, 9, 14, 14)) { click(); onClose(); return true; }
        String[] names = tabs();
        int w = (VW - 20 - (names.length - 1) * 4) / names.length;
        for (int i = 0; i < names.length; i++) {
            if (in(mx, my, 10 + i * (w + 4), 54, w, 18)) { click(); tab = i; nameBox.setFocused(false); chatBox.setFocused(false); return true; }
        }
        if (!ClientTeams.loaded) return false;
        JsonObject t = team();
        if (t != null && tab == 0) {
            chatBox.setFocused(chatBox.isMouseOver(mx, my));
            if (chatBox.isFocused()) return chatBox.mouseClicked(mx, my, button);
            if (in(mx, my, 214, 228, 46, 16)) { click(); sendChat(); return true; }
            int ry = 99;
            for (JsonElement e : arr(t, "members")) {
                JsonObject m = e.getAsJsonObject();
                if (isOwner() && !str(t, "owner").equals(str(m, "uuid")) && in(mx, my, 362, ry - 1, 34, 12)) {
                    click();
                    ClientTeams.send(TeamsLogic.KICK, str(m, "uuid"));
                    return true;
                }
                ry += 15;
            }
        } else if (t != null && tab == 1 && isOwner()) {
            int ry = 100;
            for (JsonElement e : arr(ClientTeams.state, "free")) {
                JsonObject p = e.getAsJsonObject();
                if (!p.get("invited").getAsBoolean() && in(mx, my, VW - 84, ry - 2, 66, 14)) { click(); ClientTeams.send(TeamsLogic.INVITE, str(p, "name")); return true; }
                ry += 17;
            }
        } else if (t != null && tab == 2) {
            if (isOwner()) {
                nameBox.setFocused(nameBox.isMouseOver(mx, my));
                if (nameBox.isFocused()) return nameBox.mouseClicked(mx, my, button);
                if (in(mx, my, 220, 112, 54, 16)) { click(); ClientTeams.send(TeamsLogic.RENAME, nameBox.getValue()); return true; }
                int c = colorAt(mx, my, 16, 146);
                if (c >= 0) {
                    click();
                    if (usedBy(c) != null && c != t.get("color").getAsInt()) {
                        ClientTeams.message = "Ese color ya lo usa el equipo " + usedBy(c) + ". Elige otro.";
                        ClientTeams.messageOk = false;
                        ClientTeams.messageTime = Util.getMillis();
                    } else ClientTeams.send(TeamsLogic.COLOR, String.valueOf(c));
                    return true;
                }
                if (in(mx, my, 286, 208, 118, 16)) { click(); ClientTeams.send(TeamsLogic.LEAVE, ""); return true; }
                if (in(mx, my, 286, 228, 118, 16)) {
                    click();
                    if (Util.getMillis() - disbandConfirm < 3000) { ClientTeams.send(TeamsLogic.DISBAND, ""); disbandConfirm = 0; }
                    else disbandConfirm = Util.getMillis();
                    return true;
                }
            } else if (in(mx, my, 286, 228, 118, 16)) { click(); ClientTeams.send(TeamsLogic.LEAVE, ""); return true; }
        } else if (t == null && tab == 0) {
            nameBox.setFocused(nameBox.isMouseOver(mx, my));
            if (nameBox.isFocused()) return nameBox.mouseClicked(mx, my, button);
            int c = colorAt(mx, my, 16, 146);
            if (c >= 0) {
                click();
                if (usedBy(c) != null) {
                    ClientTeams.message = "Ese color ya lo usa el equipo " + usedBy(c) + ". Elige otro.";
                    ClientTeams.messageOk = false;
                    ClientTeams.messageTime = Util.getMillis();
                } else selColor = c;
                return true;
            }
            if (in(mx, my, 286, 228, 118, 16)) { click(); create(); return true; }
        } else if (t == null && tab == 1) {
            int ry = 100;
            for (JsonElement e : arr(ClientTeams.state, "invites")) {
                String id = e.getAsJsonObject().get("id").getAsString();
                if (in(mx, my, VW - 150, ry - 2, 60, 14)) { click(); ClientTeams.send(TeamsLogic.ACCEPT, id); tab = 0; return true; }
                if (in(mx, my, VW - 84, ry - 2, 66, 14)) { click(); ClientTeams.send(TeamsLogic.DECLINE, id); return true; }
                ry += 17;
            }
        }
        return super.mouseClicked(rmx, rmy, button);
    }

    void create() {
        JsonObject o = new JsonObject();
        o.addProperty("name", nameBox.getValue());
        o.addProperty("color", selColor);
        ClientTeams.send(TeamsLogic.CREATE, o.toString());
    }

    void sendChat() {
        String s = chatBox.getValue().trim();
        if (s.isEmpty()) return;
        ClientTeams.send(TeamsLogic.CHAT, s);
        chatBox.setValue("");
        chatScroll = 0;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (team() != null && tab == 0) { chatScroll += sy > 0 ? 1 : -1; return true; }
        return super.mouseScrolled(mx, my, sx, sy);
    }

    EditBox focused() {
        if (chatBox.isFocused() && team() != null && tab == 0) return chatBox;
        if (nameBox.isFocused()) return nameBox;
        return null;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        EditBox f = focused();
        if (f != null) {
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
                if (f == chatBox) sendChat();
                else if (team() != null) ClientTeams.send(TeamsLogic.RENAME, nameBox.getValue());
                else create();
                return true;
            }
            if (key == GLFW.GLFW_KEY_ESCAPE) { f.setFocused(false); return true; }
            if (f.keyPressed(key, scan, mods)) return true;
            if (key != GLFW.GLFW_KEY_ESCAPE) return true; // mientras escribe, ninguna otra tecla cierra el menú
        }
        if (ClientTeams.OPEN.matches(key, scan)) { onClose(); return true; }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean charTyped(char c, int mods) {
        EditBox f = focused();
        return f != null ? f.charTyped(c, mods) : super.charTyped(c, mods);
    }

    @Override
    public boolean isPauseScreen() { return false; }

    void click() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    // ---- para la prueba automática
    public void testSetTab(int t) { tab = t; }
    public void testSetName(String n) { nameBox.setValue(n); }
    public void testSetColor(int c) { selColor = c; }
}
