package com.hyrostudio.hyroteams.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.hyrostudio.hyroteams.HyroTeams;
import com.hyrostudio.hyroteams.TeamsLogic;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/**
 * Prueba automática de HyroTeams. Solo corre en la prueba de GitHub (-Dhyromenus.autotest=true) y empieza
 * cuando la prueba de HyroMenus termina (propiedad hyroteams.autotest.go). Nunca se activa en juego normal.
 */
@EventBusSubscriber(modid = HyroTeams.MODID, value = Dist.CLIENT)
public final class TeamsAutoTest {
    private TeamsAutoTest() {}

    private record Step(int at, Runnable action) {}
    private static List<Step> steps;
    private static int tick = -1, index = 0, t = 0;
    private static final List<String> REPORT = new ArrayList<>();

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("hyromenus.autotest") || !Boolean.getBoolean("hyroteams.autotest.go")) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        if (steps == null) steps = build(mc);
        tick++;
        while (index < steps.size() && tick >= steps.get(index).at()) {
            try { steps.get(index).action().run(); }
            catch (Throwable e) { fail("Excepción en el paso " + index + ": " + e); HyroTeams.LOGGER.error("[TeamsAutoTest]", e); }
            index++;
        }
    }

    static void at(List<Step> l, int delay, Runnable r) { t += delay; l.add(new Step(t, r)); }
    static void ok(String s) { REPORT.add("OK     " + s); HyroTeams.LOGGER.info("[TeamsAutoTest] OK {}", s); }
    static void fail(String s) { REPORT.add("FALLO  " + s); HyroTeams.LOGGER.error("[TeamsAutoTest] FALLO {}", s); }
    static void check(boolean c, String s) { if (c) ok(s); else fail(s); }
    static void cmd(Minecraft mc, String c) { mc.player.connection.sendCommand(c); }

    static void shot(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, name + ".png", mc.getMainRenderTarget(), c -> {});
        ok("Captura " + name);
    }

    static JsonObject team() {
        return ClientTeams.state.has("team") && ClientTeams.state.get("team").isJsonObject() ? ClientTeams.state.getAsJsonObject("team") : null;
    }

    static int members() {
        JsonObject tm = team();
        return tm == null ? 0 : tm.getAsJsonArray("members").size();
    }

    static boolean chatHas(String text) {
        JsonObject tm = team();
        if (tm == null) return false;
        for (JsonElement e : tm.getAsJsonArray("chat")) if (e.getAsJsonObject().get("m").getAsString().equals(text)) return true;
        return false;
    }

    static TeamsScreen open(Minecraft mc, int tab) {
        TeamsScreen s = new TeamsScreen();
        mc.setScreen(s);
        s.testSetTab(tab);
        ClientTeams.send(TeamsLogic.SYNC, "");
        return s;
    }

    static List<Step> build(Minecraft mc) {
        List<Step> s = new ArrayList<>();
        t = 0;
        String me = mc.player.getGameProfile().getName();
        at(s, 20, () -> { mc.setScreen(null); cmd(mc, "equipos crear Juanp3 6 Mafia"); });
        at(s, 30, () -> {
            TeamsScreen sc = open(mc, 0);
            sc.testSetName("Los Ñandúes ☆");
            sc.testSetColor(13);
        });
        at(s, 50, () -> {
            check(ClientTeams.loaded, "El servidor mandó los datos de equipos");
            check(team() == null, "Al empezar no tengo equipo");
            JsonObject used = ClientTeams.state.getAsJsonObject("used");
            check(used.has("5") && used.get("5").getAsString().equals("Mafia"), "El color Naranja (6) está en uso por Mafia");
            shot(mc, "t01_crear_equipo");
        });
        // intentar crear con un color ocupado
        at(s, 10, () -> {
            JsonObject o = new JsonObject();
            o.addProperty("name", "Copia");
            o.addProperty("color", 5);
            ClientTeams.send(TeamsLogic.CREATE, o.toString());
        });
        at(s, 30, () -> check(team() == null && ClientTeams.message.contains("ya lo usa"), "No deja usar un color ocupado (" + ClientTeams.message + ")"));
        // crear con letras especiales
        at(s, 10, () -> {
            JsonObject o = new JsonObject();
            o.addProperty("name", "Los Ñandúes ☆");
            o.addProperty("color", 13);
            ClientTeams.send(TeamsLogic.CREATE, o.toString());
        });
        at(s, 30, () -> {
            JsonObject tm = team();
            check(tm != null && tm.get("name").getAsString().equals("Los Ñandúes ☆"), "Equipo creado con cualquier letra: " + (tm == null ? "null" : tm.get("name").getAsString()));
            check(tm != null && tm.get("color").getAsInt() == 13, "Color Verde (14) asignado");
        });
        // nombre repetido
        at(s, 10, () -> ClientTeams.send(TeamsLogic.RENAME, "mafia"));
        at(s, 30, () -> check(ClientTeams.message.contains("Ya existe"), "No deja repetir el nombre de otro equipo"));
        // chat y miembros
        at(s, 10, () -> {
            ClientTeams.send(TeamsLogic.CHAT, "Buenas");
            ClientTeams.send(TeamsLogic.CHAT, "¿Listos para el Desafío Extremo?");
            mc.setScreen(null);
            cmd(mc, "equipos agregar Pepe Los Ñandúes ☆");
            cmd(mc, "equipos agregar Kenji99 Los Ñandúes ☆");
        });
        at(s, 40, () -> {
            check(chatHas("Buenas") && chatHas("¿Listos para el Desafío Extremo?"), "Chat privado del equipo");
            check(members() == 3, "3 miembros en el equipo (hay " + members() + ")");
            open(mc, 0);
        });
        at(s, 50, () -> shot(mc, "t02_principal"));
        // color ocupado al cambiarlo
        at(s, 10, () -> ClientTeams.send(TeamsLogic.COLOR, "5"));
        at(s, 30, () -> check(team() != null && team().get("color").getAsInt() == 13 && ClientTeams.message.contains("ya lo usa"),
                "Cambiar a un color ocupado: rechazado"));
        at(s, 10, () -> ClientTeams.send(TeamsLogic.COLOR, "28"));
        at(s, 30, () -> check(team() != null && team().get("color").getAsInt() == 28, "Color cambiado a Violeta (29)"));
        at(s, 10, () -> ClientTeams.send(TeamsLogic.RENAME, "Los Kitsune 狐"));
        at(s, 30, () -> {
            check(team() != null && team().get("name").getAsString().equals("Los Kitsune 狐"), "Renombrado con letras japonesas");
            open(mc, 2);
        });
        at(s, 50, () -> shot(mc, "t03_gestion_colores"));
        at(s, 10, () -> open(mc, 1));
        at(s, 50, () -> shot(mc, "t04_invitar"));
        // etiqueta sobre la cabeza y TAB
        at(s, 10, () -> {
            mc.setScreen(null);
            Component name = NameTags.coloredName(mc.player, Component.literal(me));
            check(name.getString().equals(me) && name.getStyle().getColor() != null,
                    "Sobre la cabeza: el nick \"" + name.getString() + "\" en el color del equipo");
            PlayerInfo info = mc.getConnection().getPlayerInfo(mc.player.getUUID());
            check(info != null && info.getTeam() == null && info.getTabListDisplayName() == null, "En el TAB NO sale el equipo");
            check(mc.level.getScoreboard().getPlayersTeam(me) == null, "No se usa el scoreboard de vanilla");
            cmd(mc, "equipos lista");
        });
        at(s, 30, () -> shot(mc, "t05_chat_lista"));
        // ver el nombre de 3 líneas desde delante (cámara F5 de frente; solo en la prueba se dibuja el propio)
        at(s, 10, () -> {
            System.setProperty("hyroteams.autotest.selftag", "true");
            mc.gui.getChat().clearMessages(false);
            mc.player.setYRot(0);
            mc.player.setXRot(10);
            mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
        });
        at(s, 40, () -> shot(mc, "t06_nombre_cabeza"));
        at(s, 5, () -> {
            mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
            System.clearProperty("hyroteams.autotest.selftag");
        });
        // salir como líder pasa el liderazgo y disolver
        at(s, 10, () -> ClientTeams.send(TeamsLogic.DISBAND, ""));
        at(s, 30, () -> {
            check(team() == null, "Equipo disuelto");
            check(!ClientTeams.TAGS.containsKey(mc.player.getUUID()), "La etiqueta desaparece al quedarse sin equipo");
            REPORT.add(0, REPORT.stream().anyMatch(l -> l.startsWith("FALLO")) ? "RESULTADO: HAY FALLOS" : "RESULTADO: TODO BIEN");
            try { Files.write(mc.gameDirectory.toPath().resolve("hyroteams-autotest.txt"), REPORT, StandardCharsets.UTF_8); }
            catch (Exception e) { HyroTeams.LOGGER.error("[TeamsAutoTest] informe", e); }
        });
        at(s, 20, mc::stop);
        return s;
    }
}
