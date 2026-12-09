package com.hyrostudio.hyromenus.client.screen;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.hyrostudio.hyromenus.client.ClientEvento;
import com.hyrostudio.hyromenus.evento.EventoAcciones;
import com.hyrostudio.hyromenus.staff.Staff;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/** Menu de staff con todo por secciones (/staff, /staffdj, /dj). */
public class StaffHubScreen extends Screen implements ClientEvento.Refrescable {
    static final String[] SECCIONES = {"Evento", "Servidor", "PvP", "Misiones", "Cambios", "Vidas", "Jugadores", "Troll", "Sanciones", "Voz", "Reportes"};

    public static int indice(String nombre) {
        for (int i = 0; i < SECCIONES.length; i++) if (SECCIONES[i].equals(nombre)) return i;
        return 0;
    }
    public static int seccion = 0;
    static String sel = "";
    static String razon = "Spam";
    static String tiempo = "1h";
    static final String[] RAZONES = {"Spam", "Usar hacks", "X-Ray", "Faltar el respeto", "Romper las reglas", "Lenguaje ofensivo", "Grief / robo", "Abuso de bugs"};
    static final String[] CORTAS = {"Spam", "Hacks", "X-Ray", "Respeto", "Reglas", "Lenguaje", "Grief/robo", "Abuso bugs"};
    static final String[][] TIEMPOS = {{"1 hora", "1h"}, {"2 horas", "2h"}, {"3 horas", "3h"}, {"4 horas", "4h"}, {"1 día", "1d"}, {"2 días", "2d"}, {"Permanente", "perm"}};
    private EditBox custom;
    private boolean confirmarReinicio = false;

    public StaffHubScreen() {
        super(Component.literal("Staff"));
    }

    @Override
    public void refrescar() {
        rebuildWidgets();
    }

    private static JsonObject st() {
        return ClientEvento.datos.has("staff") ? ClientEvento.datos.getAsJsonObject("staff") : new JsonObject();
    }

    private static boolean b(String k) {
        JsonObject s = st();
        return s.has(k) && s.get(k).getAsBoolean();
    }

    private static JsonArray arr(String k) {
        JsonObject s = st();
        return s.has(k) ? s.getAsJsonArray(k) : new JsonArray();
    }

    private static List<JsonObject> jugadores() {
        List<JsonObject> l = new ArrayList<>();
        for (JsonElement e : arr("jugadores")) l.add(e.getAsJsonObject());
        return l;
    }

    private static void mandar(int accion, String dato) {
        HyroScreen.send(accion, dato);
    }

    private static String conJugador(String extra) {
        JsonObject o = new JsonObject();
        o.addProperty("jugador", sel);
        if (extra != null) o.addProperty("tipo", extra);
        return o.toString();
    }

    private int x0() { return width / 2 - 190; }
    private int y0() { return height / 2 - 105; }

    private Button boton(String t, int x, int y, int w, Runnable r) {
        return addRenderableWidget(Button.builder(Component.literal(t), b -> r.run()).bounds(x, y, w, 20).build());
    }

    @Override
    protected void init() {
        int x = x0(), y = y0();
        for (int i = 0; i < SECCIONES.length; i++) {
            int k = i;
            boton((k == seccion ? "§e▶ " : "") + SECCIONES[i], x, y + i * 21, 80, () -> { seccion = k; confirmarReinicio = false; rebuildWidgets(); });
        }
        int cx = x + 90, cy = y + 14, w = 290;
        switch (SECCIONES[seccion]) {
            case "Evento" -> {
                int actual = ClientEvento.num("dia", 0);
                for (int d = 1; d <= 7; d++) {
                    int dia = d;
                    boolean hoy = d == actual;
                    boton((hoy ? "§a▶" : ClientEvento.activado(d) ? "§7" : "") + "Día " + d, cx + (d - 1) * 41, cy, 39,
                            () -> mandar(hoy ? EventoAcciones.DIA_OFF : EventoAcciones.DIA_ON, String.valueOf(dia)));
                }
                boton("Terminar el día de hoy", cx, cy + 24, 143, () -> mandar(EventoAcciones.DIA_OFF, ""));
                boton("Calendario", cx + 147, cy + 24, 143, () -> mandar(EventoAcciones.ABRIR, "calendario"));
                boton("Bloqueos (dimensiones/objetos)", cx, cy + 48, 290, () -> mandar(EventoAcciones.ABRIR, "bloqueos"));
                boton("Invocar guía de misiones aquí", cx, cy + 72, 290, () -> mandar(EventoAcciones.GUIA, ""));
                boton(confirmarReinicio ? "§c¿SEGURO? Clic otra vez para reiniciar TODO" : "§cReiniciar el evento (empezar de cero)", cx, cy + 108, 290, () -> {
                    if (confirmarReinicio) { mandar(Staff.COMANDO, "evento reiniciar confirmar"); confirmarReinicio = false; }
                    else { confirmarReinicio = true; rebuildWidgets(); }
                });
            }
            case "Servidor" -> {
                boolean cerrado = b("cerrado");
                boton(cerrado ? "§aABRIR el servidor (entra la whitelist)" : "§cCERRAR el servidor (solo staff)", cx, cy + 40, 290, () -> mandar(Staff.CERRAR, ""));
            }
            case "PvP" -> {
                boton("§cActivar PvP ahora", cx, cy, 143, () -> mandar(EventoAcciones.PVP_ON, ""));
                boton("§aDesactivar PvP ahora", cx + 147, cy, 143, () -> mandar(EventoAcciones.PVP_OFF, ""));
                boton("PvP automático: " + (b("pvpAuto") ? "§aSÍ" : "§cNO"), cx, cy + 24, 290, () -> mandar(Staff.PVP_AUTO, ""));
            }
            case "Misiones" -> {
                boton("Siguiente misión global ya", cx, cy, 143, () -> mandar(EventoAcciones.GLOBAL_SIG, ""));
                boton("Cancelar misión global", cx + 147, cy, 143, () -> mandar(EventoAcciones.GLOBAL_CANCEL, ""));
                boton("Editar misiones globales", cx, cy + 24, 290, () -> mandar(EventoAcciones.ABRIR, "globales"));
                boton("Misiones diarias (editar con clic derecho)", cx, cy + 48, 290, () -> minecraft.setScreen(new MissionsScreen(this)));
            }
            case "Cambios" -> {
                boton("Cambios automáticos: " + (b("cambiosAuto") ? "§aSÍ" : "§cNO"), cx, cy, 290, () -> mandar(Staff.CAMBIOS_AUTO, ""));
                boton("Activar el siguiente cambio ya", cx, cy + 24, 290, () -> mandar(Staff.CAMBIO_SIG, ""));
                boton("Ver / activar cambios (clic derecho)", cx, cy + 48, 290, () -> minecraft.setScreen(new ChangesScreen(this)));
                boton("§cQuitar todos los cambios", cx, cy + 72, 290, () -> mandar(Staff.CAMBIOS_RESET, ""));
            }
            case "Vidas" -> {
                int i = 0;
                for (JsonObject j : jugadores()) {
                    if (i >= 7) break;
                    String n = j.get("n").getAsString();
                    int ry = cy + i * 22;
                    boton("-", cx + 170, ry, 20, () -> { sel = n; mandar(Staff.VIDA_MENOS, conJugador(null)); });
                    boton("+", cx + 194, ry, 20, () -> { sel = n; mandar(Staff.VIDA_MAS, conJugador(null)); });
                    boton("Revivir", cx + 218, ry, 72, () -> { sel = n; mandar(Staff.REVIVIR, conJugador(null)); });
                    i++;
                }
            }
            case "Jugadores", "Troll", "Sanciones" -> {
                selector(cx, cy);
                int by = cy + 50;
                if (SECCIONES[seccion].equals("Jugadores")) {
                    boton("Ver inventario (invsee)", cx, by, 143, () -> mandar(Staff.INVSEE, conJugador(null)));
                    boton("Ver cofre de ender", cx + 147, by, 143, () -> mandar(Staff.ENDERSEE, conJugador(null)));
                    boton("Ir hacia él", cx, by + 24, 143, () -> mandar(Staff.IR, conJugador(null)));
                    boton("Traerlo aquí", cx + 147, by + 24, 143, () -> mandar(Staff.TRAER, conJugador(null)));
                    boton("Expulsar (kick)", cx, by + 48, 143, () -> mandar(Staff.KICK, conJugador(null)));
                    boton("Modo espectador/survival", cx + 147, by + 48, 143, () -> mandar(Staff.COMANDO, "gamemode " + (espectador(sel) ? "survival " : "spectator ") + sel));
                } else if (SECCIONES[seccion].equals("Troll")) {
                    String[][] t = {{"Lanzar al cielo", "lanzar"}, {"Rayo (sin daño)", "rayo"}, {"Susto de creeper", "creeper"}, {"Hacerlo girar", "girar"},
                            {"Congelar 6 s", "congelar"}, {"Mareo", "mareo"}, {"Baneo falso", "baneo"}, {"Soltar lo de la mano", "soltar"},
                            {"Telaraña", "telarana"}, {"Lluvia de gallinas", "gallinas"}};
                    for (int i = 0; i < t.length; i++) {
                        String tipo = t[i][1];
                        boton(t[i][0], cx + (i % 2) * 147, by + (i / 2) * 22, 143, () -> mandar(Staff.TROLL, conJugador(tipo)));
                    }
                } else {
                    for (int i = 0; i < RAZONES.length; i++) {
                        String r = RAZONES[i];
                        boton((r.equals(razon) ? "§e" : "") + CORTAS[i], cx + (i % 4) * 73, by + (i / 4) * 21, 71, () -> { razon = r; rebuildWidgets(); });
                    }
                    for (int i = 0; i < TIEMPOS.length; i++) {
                        String tt = TIEMPOS[i][1];
                        boton((tt.equals(tiempo) ? "§e" : "") + TIEMPOS[i][0], cx + (i % 4) * 73, by + 46 + (i / 4) * 21, 71, () -> { tiempo = tt; if (custom != null) custom.setValue(""); rebuildWidgets(); });
                    }
                    custom = new EditBox(font, cx + 219, by + 67, 71, 20, Component.literal("custom"));
                    custom.setHint(Component.literal("ej: 3d, 6h"));
                    custom.setTooltip(Tooltip.create(Component.literal("Tiempo a tu gusto: 30m (minutos), 6h (horas), 3d (días) o perm")));
                    addRenderableWidget(custom);
                    boton("§c⚠ Banear", cx, by + 94, 95, () -> sancion(Staff.BAN));
                    boton("§6✖ Silenciar", cx + 98, by + 94, 95, () -> sancion(Staff.MUTE));
                    boton("Ver lista", cx + 196, by + 94, 94, () -> { seccion = indice("Reportes"); rebuildWidgets(); });
                }
            }
            case "Voz" -> {
                boton(b("vozSoloStaff") ? "§6Voz: SOLO STAFF (clic para abrir a todos)" : "§aVoz: TODOS pueden hablar (clic: solo staff)", cx, cy, 290,
                        () -> mandar(Staff.VOZ_SOLO_STAFF, ""));
                int i = 0;
                for (JsonObject j : jugadores()) {
                    if (i >= 7) break;
                    if (j.get("op").getAsBoolean()) continue;
                    String n = j.get("n").getAsString();
                    boolean puede = j.get("voz").getAsBoolean();
                    boton(puede ? "§a♪ Puede hablar" : "§c✖ Silenciado", cx + 170, cy + 28 + i * 22, 120, () -> { sel = n; mandar(Staff.VOZ_JUGADOR, conJugador(null)); });
                    i++;
                }
            }
            case "Reportes" -> {
                int i = 0;
                for (JsonElement e : arr("baneos")) {
                    if (i >= 4) break;
                    String n = e.getAsJsonObject().get("n").getAsString();
                    boton("Revivir", cx + 166, cy + 12 + i * 21, 50, () -> { sel = n; mandar(Staff.REVIVIR, conJugador(null)); });
                    boton("Desbanear", cx + 218, cy + 12 + i * 21, 72, () -> mandar(Staff.UNBAN, n));
                    i++;
                }
                int k = 0;
                for (JsonElement e : arr("silenciados")) {
                    if (k >= 3) break;
                    String n = e.getAsJsonObject().get("n").getAsString();
                    boton("Quitar", cx + 218, cy + 112 + k * 21, 72, () -> mandar(Staff.UNMUTE, n));
                    k++;
                }
                boton("Borrar", cx + 218, cy + 186, 72, () -> mandar(Staff.HELPOP_BORRAR, ""));
            }
            default -> {}
        }
        boton("Cerrar", x + 90 + 105, y + 222, 80, this::onClose);
    }

    private static boolean espectador(String n) {
        for (JsonObject j : jugadores()) if (j.get("n").getAsString().equals(n)) return j.get("espectador").getAsBoolean();
        return false;
    }

    private void sancion(int accion) {
        if (sel.isEmpty()) return;
        JsonObject o = new JsonObject();
        o.addProperty("jugador", sel);
        o.addProperty("razon", razon);
        o.addProperty("tiempo", custom != null && !custom.getValue().isBlank() ? custom.getValue() : tiempo);
        mandar(accion, o.toString());
    }

    /** Fila de jugadores para elegir a quien se aplica la accion. */
    private void selector(int cx, int cy) {
        List<JsonObject> js = jugadores();
        if (sel.isEmpty() && !js.isEmpty()) sel = js.get(0).get("n").getAsString();
        int i = 0;
        for (JsonObject j : js) {
            if (i >= 8) break;
            String n = j.get("n").getAsString();
            String txt = (n.equals(sel) ? "§e▶" : "") + (n.length() > 9 ? n.substring(0, 9) : n);
            boton(txt, cx + (i % 4) * 73, cy + (i / 4) * 21, 71, () -> { sel = n; rebuildWidgets(); });
            i++;
        }
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        int x = x0(), y = y0(), cx = x + 90, cy = y + 14;
        g.fill(x - 6, y - 22, x + 386, y + 248, 0x66000000);
        g.drawString(font, "§6§lPANEL DE STAFF §7— " + SECCIONES[seccion], x, y - 14, 0xFFFFFFFF, true);
        switch (SECCIONES[seccion]) {
            case "Evento" -> {
                int d = ClientEvento.num("dia", 0);
                g.drawString(font, d == 0 ? "§7Ningún día activo" : "§aDía " + d + " activo", cx, cy - 11, 0xFFFFFFFF, false);
                g.drawString(font, "§7Cada día a las 5 PM: activa su día. A las 11 PM: termínalo.", cx, cy + 96, 0xFFFFFFFF, false);
            }
            case "Servidor" -> {
                boolean cerrado = b("cerrado");
                g.drawString(font, "Estado: " + (cerrado ? "§c§lCERRADO §7(solo entran los OP)" : "§a§lABIERTO §7(entra la whitelist)"), cx, cy + 4, 0xFFFFFFFF, false);
                g.drawString(font, "§7Al cerrar, los jugadores sin OP que estén dentro", cx, cy + 70, 0xFFFFFFFF, false);
                g.drawString(font, "§7salen con el aviso «El servidor está cerrado».", cx, cy + 81, 0xFFFFFFFF, false);
                g.drawString(font, "§7Mientras esté cerrado, nadie sin OP puede entrar.", cx, cy + 92, 0xFFFFFFFF, false);
                g.drawString(font, "§7Comandos: §f/servidor cerrar §7· §f/servidor abrir", cx, cy + 110, 0xFFFFFFFF, false);
            }
            case "PvP" -> {
                g.drawString(font, "PvP ahora: " + (b("pvp") ? "§cACTIVO" : "§aAPAGADO"), cx, cy - 11, 0xFFFFFFFF, false);
                g.drawString(font, "§7Quien se desconecte en combate (10 s tras", cx, cy + 52, 0xFFFFFFFF, false);
                g.drawString(font, "§7un golpe entre jugadores) muere y pierde 1 vida.", cx, cy + 63, 0xFFFFFFFF, false);
            }
            case "Cambios" -> g.drawString(font, "§7Cambios activos: §f" + st().get("cambiosActivos"), cx, cy - 11, 0xFFFFFFFF, false);
            case "Vidas" -> {
                g.drawString(font, "§7Vidas de los conectados. Revivir = vuelve con 1 vida.", cx, cy - 11, 0xFFFFFFFF, false);
                int i = 0;
                for (JsonObject j : jugadores()) {
                    if (i >= 7) break;
                    int v = j.get("vidas").getAsInt();
                    g.drawString(font, "§f" + j.get("n").getAsString() + " §6" + "❤".repeat(Math.max(0, Math.min(10, v))) + (v == 0 ? "§8(eliminado)" : ""),
                            cx, cy + 6 + i * 22, 0xFFFFFFFF, false);
                    i++;
                }
            }
            case "Jugadores", "Troll", "Sanciones" -> {
                g.drawString(font, "§7Jugador: §e" + (sel.isEmpty() ? "(nadie conectado)" : sel), cx, cy - 11, 0xFFFFFFFF, false);
                if (SECCIONES[seccion].equals("Sanciones")) {
                    g.drawString(font, "§7Motivo: §f" + razon + "   §7Tiempo: §f" + (custom != null && !custom.getValue().isBlank() ? custom.getValue() : tiempo),
                            cx, cy + 170, 0xFFFFFFFF, false);
                }
            }
            case "Voz" -> {
                g.drawString(font, b("vozConectado") ? "§aSimple Voice Chat conectado" : "§cSimple Voice Chat no detectado", cx, cy - 11, 0xFFFFFFFF, false);
                int i = 0;
                for (JsonObject j : jugadores()) {
                    if (i >= 7) break;
                    if (j.get("op").getAsBoolean()) continue;
                    g.drawString(font, "§f" + j.get("n").getAsString() + (j.get("mute").getAsBoolean() ? " §7(silenciado)" : ""), cx, cy + 34 + i * 22, 0xFFFFFFFF, false);
                    i++;
                }
                if (i == 0) g.drawString(font, "§7No hay jugadores (sin OP) conectados.", cx, cy + 34, 0xFFFFFFFF, false);
            }
            case "Reportes" -> {
                g.drawString(font, "§cBaneados:", cx, cy, 0xFFFFFFFF, false);
                int i = 0;
                for (JsonElement e : arr("baneos")) {
                    if (i >= 4) break;
                    JsonObject o = e.getAsJsonObject();
                    String linea = "§f" + o.get("n").getAsString() + " §7" + o.get("razon").getAsString() + " · " + o.get("hasta").getAsString();
                    if (font.width(linea) > 160) linea = font.plainSubstrByWidth(linea, 156) + "…";
                    g.drawString(font, linea, cx, cy + 18 + i * 21, 0xFFFFFFFF, false);
                    i++;
                }
                g.drawString(font, "§6Silenciados:", cx, cy + 100, 0xFFFFFFFF, false);
                int k = 0;
                for (JsonElement e : arr("silenciados")) {
                    if (k >= 3) break;
                    JsonObject o = e.getAsJsonObject();
                    g.drawString(font, "§f" + o.get("n").getAsString() + " §7" + o.get("razon").getAsString() + " · " + o.get("hasta").getAsString(), cx, cy + 118 + k * 21, 0xFFFFFFFF, false);
                    k++;
                }
                g.drawString(font, "§b/helpop:", cx, cy + 176, 0xFFFFFFFF, false);
                int h = 0;
                for (JsonElement e : arr("helpops")) {
                    if (h >= 2) break;
                    String t = e.getAsString();
                    if (font.width(t) > 210) t = font.plainSubstrByWidth(t, 205) + "…";
                    g.drawString(font, "§f" + t, cx, cy + 188 + h * 10, 0xFFFFFFFF, false);
                    h++;
                }
            }
            default -> {}
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
