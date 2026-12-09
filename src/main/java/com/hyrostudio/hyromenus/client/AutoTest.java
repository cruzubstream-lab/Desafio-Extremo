package com.hyrostudio.hyromenus.client;

import com.google.gson.JsonObject;

import com.hyrostudio.hyromenus.HyroMenus;
import com.hyrostudio.hyromenus.ServerLogic;
import com.hyrostudio.hyromenus.client.screen.ChangesScreen;
import com.hyrostudio.hyromenus.client.screen.HyroScreen;
import com.hyrostudio.hyromenus.client.screen.MainMenuScreen;
import com.hyrostudio.hyromenus.client.screen.MissionEditorScreen;
import com.hyrostudio.hyromenus.client.screen.MissionsScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/**
 * Prueba automatica (solo si se arranca con -Dhyromenus.autotest=true, nunca en juego normal).
 * Abre los menus, saca capturas, crea/reclama misiones, craftea, mata un zombi, activa cambios
 * y escribe el resultado en hyromenus-autotest.txt.
 */
@EventBusSubscriber(modid = HyroMenus.MODID, value = Dist.CLIENT)
public final class AutoTest {
    private AutoTest() {}

    private static final boolean ENABLED = Boolean.getBoolean("hyromenus.autotest");
    private record Step(int at, Runnable action) {}

    private static List<Step> steps;
    private static int tick = -1, index = 0, t = 0;
    private static final List<String> REPORT = new ArrayList<>();

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        if (!ENABLED) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        if (steps == null) steps = build(mc);
        tick++;
        while (index < steps.size() && tick >= steps.get(index).at()) {
            try {
                steps.get(index).action().run();
            } catch (Throwable e) {
                fail("Excepción en el paso " + index + ": " + e);
                HyroMenus.LOGGER.error("[AutoTest] paso {}", index, e);
            }
            index++;
        }
    }

    private static void at(List<Step> list, int delay, Runnable r) {
        t += delay;
        list.add(new Step(t, r));
    }

    private static void ok(String s) { REPORT.add("OK     " + s); HyroMenus.LOGGER.info("[AutoTest] OK {}", s); }
    private static void fail(String s) { REPORT.add("FALLO  " + s); HyroMenus.LOGGER.error("[AutoTest] FALLO {}", s); }
    private static void check(boolean cond, String s) { if (cond) ok(s); else fail(s); }

    private static void cmd(Minecraft mc, String c) { mc.player.connection.sendCommand(c); }

    private static void shot(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, name + ".png", mc.getMainRenderTarget(), c -> {});
        ok("Captura " + name);
    }

    private static int count(Minecraft mc, Item item) {
        int n = 0;
        for (ItemStack s : mc.player.getInventory().items) if (s.is(item)) n += s.getCount();
        return n;
    }

    private static ClientData.Mission mission(String id) {
        for (ClientData.Mission m : ClientData.MISSIONS) if (m.id().equals(id)) return m;
        return null;
    }

    private static List<Step> build(Minecraft mc) {
        List<Step> s = new ArrayList<>();
        t = 0;
        at(s, 100, () -> {
            cmd(mc, "gamemode survival");
            cmd(mc, "time set day");
            cmd(mc, "weather clear");
            cmd(mc, "cambios reset");
            cmd(mc, "clear");
            cmd(mc, "effect give @s resistance 600 4 true");
            cmd(mc, "effect give @s saturation 600 4 true");
        });
        // ---- menus vacios
        at(s, 40, () -> mc.setScreen(new MainMenuScreen()));
        at(s, 60, () -> {
            check(ClientData.loaded, "El servidor mandó los datos del menú");
            check(ClientData.op, "El jugador de prueba es OP");
            shot(mc, "01_menu_principal");
        });
        at(s, 10, () -> mc.setScreen(new MissionsScreen(new MainMenuScreen())));
        at(s, 60, () -> {
            check(ClientData.MISSIONS.size() == 63, "7 generales + 56 de los días (hay " + ClientData.MISSIONS.size() + ")");
            shot(mc, "02_misiones");
        });
        at(s, 10, () -> mc.setScreen(new ChangesScreen(new MainMenuScreen())));
        at(s, 60, () -> {
            check(ClientData.changesTotal == 140, "140 cambios configurados: 70 malos + 70 buenos (OP ve " + ClientData.changesTotal + ")");
            check(ClientData.changesActive == 0, "0 cambios activos al empezar");
            shot(mc, "03_cambios_sin_activar");
        });
        // ---- cambios de dificultad
        at(s, 10, () -> {
            mc.setScreen(null);
            cmd(mc, "cambios activar 1");
            cmd(mc, "cambios activar 8");
        });
        at(s, 30, () -> shot(mc, "04_aviso_en_pantalla"));
        at(s, 40, () -> {
            check(Math.abs(mc.player.getMaxHealth() - 18f) < 0.01f,
                    "Corazón Roto: vida máxima 18 (es " + mc.player.getMaxHealth() + ")");
            check(ClientData.changesActive == 2, "2 cambios activos (hay " + ClientData.changesActive + ")");
            mc.setScreen(new ChangesScreen(new MainMenuScreen()));
        });
        at(s, 60, () -> shot(mc, "05_cambios_activos"));
        // ---- editor de misiones (OP)
        at(s, 10, () -> mc.setScreen(new MissionEditorScreen(new MissionsScreen(new MainMenuScreen()), null)));
        at(s, 60, () -> shot(mc, "06_editor_mision"));
        at(s, 10, () -> {
            mc.setScreen(null);
            HyroScreen.send(ServerLogic.ACTION_SAVE_MISSION, "{\"name\":\"Pechera de Diamante\",\"description\":\"Craftea una pechera de diamante\","
                    + "\"type\":\"craft\",\"target\":\"minecraft:diamond_chestplate\",\"amount\":1,\"icon\":\"minecraft:diamond_chestplate\","
                    + "\"repeatable\":false,\"rewards\":[{\"item\":\"minecraft:iron_ingot\",\"count\":5}]}");
        });
        at(s, 40, () -> check(mission("pechera_de_diamante") != null, "Misión nueva creada por el OP desde el editor"));
        // ---- mision de conseguir + reclamar
        at(s, 10, () -> cmd(mc, "give @s wheat 32"));
        at(s, 30, () -> HyroScreen.send(ServerLogic.ACTION_SYNC, ""));
        at(s, 30, () -> {
            ClientData.Mission m = mission("granjero");
            check(m != null && m.progress() == 32, "Granjero: progreso 32/32 (" + (m == null ? "no existe" : m.progress()) + ")");
            HyroScreen.send(ServerLogic.ACTION_CLAIM, "granjero");
        });
        at(s, 40, () -> {
            check(mc.player.experienceLevel >= 3, "Recompensa recibida: " + mc.player.experienceLevel + " niveles de XP");
            check(count(mc, Items.WHEAT) == 0, "El trigo se entregó (queda " + count(mc, Items.WHEAT) + ")");
        });
        // ---- recetas: en la 1.2.0 se borran todas y la sección ya no sale en el menú
        at(s, 30, () -> {
            check(ClientData.RECIPES.isEmpty(), "Todas las recetas se borraron (quedan " + ClientData.RECIPES.size() + ")");
            HyroScreen.send(ServerLogic.ACTION_CRAFT, "prueba");
        });
        // ---- desplazamiento suave en la lista de misiones (8 misiones = 3 filas)
        at(s, 10, () -> {
            MissionsScreen ms = new MissionsScreen(new MainMenuScreen());
            mc.setScreen(ms);
        });
        at(s, 30, () -> {
            if (mc.screen instanceof MissionsScreen ms) {
                check(ms.debugMaxScroll() > 0, "La lista de misiones se puede desplazar (máx " + ms.debugMaxScroll() + ")");
                ms.mouseScrolled(ms.width / 2.0, ms.height / 2.0, 0, -40);
            }
        });
        at(s, 2, () -> {
            if (mc.screen instanceof MissionsScreen ms) {
                float sc = ms.debugScroll();
                check(sc >= 0 && sc <= ms.debugMaxScroll(), "La rueda baja con animación (a mitad de camino: " + Math.round(sc) + ")");
            }
            shot(mc, "07a_desplazando");
        });
        at(s, 40, () -> {
            if (mc.screen instanceof MissionsScreen ms)
                check(Math.abs(ms.debugScroll() - ms.debugMaxScroll()) < 1, "Llegó abajo del todo (" + Math.round(ms.debugScroll()) + ")");
            shot(mc, "07b_abajo");
        });
        // ---- matar un zombi
        at(s, 10, () -> {
            mc.setScreen(null);
            cmd(mc, "effect give @s strength 60 120 true");
            cmd(mc, "summon zombie ~1.5 ~ ~ {NoAI:1b}");
        });
        at(s, 40, () -> {
            List<Zombie> z = mc.level.getEntitiesOfClass(Zombie.class, mc.player.getBoundingBox().inflate(5));
            check(!z.isEmpty(), "Zombi de prueba apareció");
            if (!z.isEmpty()) mc.gameMode.attack(mc.player, z.get(0));
        });
        at(s, 40, () -> HyroScreen.send(ServerLogic.ACTION_SYNC, ""));
        at(s, 30, () -> {
            ClientData.Mission m = mission("cazador_zombies");
            check(m != null && m.progress() >= 1, "Matar: progreso del cazador de zombies (" + (m == null ? "no existe" : m.progress()) + "/10)");
            mc.setScreen(new MissionsScreen(new MainMenuScreen()));
        });
        at(s, 60, () -> shot(mc, "08_misiones_despues"));
        // ---- un cambio mas con el modo automatico y estado
        at(s, 10, () -> {
            mc.setScreen(null);
            cmd(mc, "cambios auto on");
            cmd(mc, "cambios siguiente");
        });
        at(s, 30, () -> shot(mc, "09_chat_y_titulo"));
        at(s, 30, () -> {
            check(ClientData.changesActive == 3, "Siguiente cambio activado (activos: " + ClientData.changesActive + ")");
            check(ClientData.changesAuto, "Modo automático encendido");
            mc.setScreen(new MainMenuScreen());
        });
        at(s, 60, () -> shot(mc, "10_menu_final"));
        // ---- vidas
        at(s, 10, () -> {
            mc.setScreen(null);
            check(ClientData.livesEnabled && ClientData.lives == 3, "Empieza con 3 vidas (tiene " + ClientData.lives + ")");
        });
        at(s, 20, () -> shot(mc, "11_vidas_hud"));
        at(s, 10, () -> cmd(mc, "kill"));
        at(s, 40, () -> { if (mc.player.isDeadOrDying()) mc.player.respawn(); });
        at(s, 60, () -> {
            mc.setScreen(null);
            check(ClientData.lives == 2, "Al morir pierde una vida (quedan " + ClientData.lives + ")");
        });
        at(s, 30, () -> shot(mc, "12_dos_vidas"));
        at(s, 10, () -> { cmd(mc, "vidas poner @s 1"); cmd(mc, "kill"); });
        at(s, 40, () -> { if (mc.player.isDeadOrDying()) mc.player.respawn(); });
        at(s, 60, () -> {
            mc.setScreen(null);
            check(ClientData.lives == 0, "Sin vidas (tiene " + ClientData.lives + ")");
            check(mc.player.isSpectator(), "Con 0 vidas queda eliminado (espectador)");
        });
        at(s, 30, () -> shot(mc, "13_eliminado"));
        at(s, 10, () -> cmd(mc, "vidas dar @s 3"));
        at(s, 40, () -> {
            check(ClientData.lives == 3 && !mc.player.isSpectator(), "Un admin lo revive con /vidas dar (vidas " + ClientData.lives + ")");
            cmd(mc, "gamemode survival");
        });
        // ---- interruptores de admin
        at(s, 10, () -> {
            HyroScreen.send(ServerLogic.ACTION_TOGGLE, "lives");
            HyroScreen.send(ServerLogic.ACTION_TOGGLE, "missions");
            HyroScreen.send(ServerLogic.ACTION_TOGGLE, "auto");
        });
        at(s, 40, () -> {
            check(!ClientData.livesEnabled, "Botón admin: vidas OFF");
            check(!ClientData.missionsEnabled, "Botón admin: misiones OFF");
            check(!ClientData.changesAuto, "Botón admin: cambios automáticos OFF");
            mc.setScreen(new MainMenuScreen());
        });
        at(s, 60, () -> shot(mc, "14_menu_admin_off"));
        at(s, 10, () -> {
            HyroScreen.send(ServerLogic.ACTION_TOGGLE, "lives");
            HyroScreen.send(ServerLogic.ACTION_TOGGLE, "missions");
            HyroScreen.send(ServerLogic.ACTION_TOGGLE, "auto");
        });
        at(s, 40, () -> {
            check(ClientData.livesEnabled && ClientData.missionsEnabled && ClientData.changesAuto, "Botones admin: todo ON otra vez");
            mc.setScreen(new MainMenuScreen());
        });
        at(s, 60, () -> shot(mc, "15_menu_admin_on"));
        // ---- Corazón Hardcore: comerlo da 1 corazón extra (+2 de vida)
        final long[] baseHealth = {20};
        at(s, 10, () -> {
            mc.setScreen(null);
            baseHealth[0] = Math.round(mc.player.getMaxHealth());
            cmd(mc, "gamemode survival");
            cmd(mc, "clear");
            cmd(mc, "give @s hyromenus:corazon_hardcore 2");
        });
        at(s, 20, () -> {
            mc.player.getInventory().selected = 0;
            check(mc.player.getMainHandItem().getItem() == com.hyrostudio.hyromenus.ExtraHearts.HARDCORE_HEART.get(), "Tengo el Corazón Hardcore en la mano");
            mc.options.keyUse.setDown(true);
        });
        at(s, 45, () -> mc.options.keyUse.setDown(false));
        at(s, 20, () -> {
            check(Math.round(mc.player.getMaxHealth()) == baseHealth[0] + 2, "Al comerlo: +1 corazón (" + baseHealth[0] + " → " + Math.round(mc.player.getMaxHealth()) + ")");
            check(mc.player.getMainHandItem().getCount() == 1, "Se gastó 1 corazón");
        });
        at(s, 10, () -> shot(mc, "19_corazon_extra"));
        at(s, 5, () -> cmd(mc, "corazones poner @s 0"));
        at(s, 20, () -> {
            check(Math.round(mc.player.getMaxHealth()) == baseHealth[0], "/corazones poner 0: vuelve a " + baseHealth[0]);
            cmd(mc, "clear");
        });
        // ---- PvP automático
        at(s, 10, () -> check(ClientData.pvpKnown && ClientData.pvpAuto, "PvP automático encendido por defecto"));
        at(s, 10, () -> cmd(mc, "pvp on"));
        at(s, 40, () -> {
            check(ClientData.pvpOn, "/pvp on: el PvP se activa");
            mc.setScreen(null);
        });
        at(s, 20, () -> shot(mc, "16_pvp_activado"));
        at(s, 10, () -> cmd(mc, "pvp siguiente"));
        at(s, 40, () -> check(!ClientData.pvpOn, "/pvp siguiente: el PvP se desactiva"));
        at(s, 20, () -> shot(mc, "17_pvp_desactivado"));
        at(s, 10, () -> HyroScreen.send(ServerLogic.ACTION_TOGGLE, "pvp"));
        at(s, 40, () -> {
            check(!ClientData.pvpAuto, "Botón admin: PvP automático OFF");
            mc.setScreen(new MainMenuScreen());
        });
        at(s, 60, () -> shot(mc, "18_menu_pvp_off"));
        at(s, 10, () -> HyroScreen.send(ServerLogic.ACTION_TOGGLE, "pvp"));
        at(s, 40, () -> check(ClientData.pvpAuto, "Botón admin: PvP automático ON otra vez"));
        // ---- sistema del evento: calendario, dia, global, PvP, panel de staff
        at(s, 10, () -> { mc.setScreen(null); cmd(mc, "calendario"); });
        at(s, 40, () -> {
            check(mc.screen instanceof com.hyrostudio.hyromenus.client.screen.CalendarioScreen, "/calendario abre el calendario");
            shot(mc, "e01_calendario_sin_empezar");
            mc.setScreen(null);
            cmd(mc, "evento activar 1");
        });
        at(s, 30, () -> shot(mc, "e02_dia_1_titulo"));
        at(s, 30, () -> {
            check(ClientEvento.num("dia", 0) == 1, "Día 1 activado (cliente ve día " + ClientEvento.num("dia", 0) + ")");
            cmd(mc, "evento global siguiente");
        });
        at(s, 60, () -> {
            check(ClientEvento.global() != null, "Misión global iniciada");
            cmd(mc, "evento pvp on");
        });
        at(s, 60, () -> {
            check(ClientEvento.bool("pvp"), "PvP activado");
            shot(mc, "e03_hud_global_y_pvp");
            cmd(mc, "calendario");
        });
        at(s, 40, () -> { shot(mc, "e04_calendario_dia_1"); cmd(mc, "evento panel"); });
        at(s, 40, () -> {
            check(mc.screen instanceof com.hyrostudio.hyromenus.client.screen.StaffHubScreen, "Panel de staff abierto");
            shot(mc, "e05_panel_staff");
            com.hyrostudio.hyromenus.client.screen.HyroScreen.send(com.hyrostudio.hyromenus.evento.EventoAcciones.ABRIR, "globales");
        });
        at(s, 40, () -> {
            check(ClientEvento.arr("globales").size() >= 70, "Misiones globales: " + ClientEvento.arr("globales").size());
            shot(mc, "e06_globales");
            com.hyrostudio.hyromenus.client.screen.HyroScreen.send(com.hyrostudio.hyromenus.evento.EventoAcciones.ABRIR, "bloqueos");
        });
        at(s, 40, () -> {
            check(mc.screen instanceof com.hyrostudio.hyromenus.client.screen.BloqueosScreen && ClientEvento.arr("desbloqueos").size() > 0, "Menú de bloqueos");
            shot(mc, "e07_bloqueos");
            mc.setScreen(new com.hyrostudio.hyromenus.client.screen.GlobalEditorScreen(null, null, 1));
        });
        at(s, 40, () -> {
            shot(mc, "e08_editor_global");
            mc.setScreen(null);
            cmd(mc, "evento pvp off");
            cmd(mc, "evento global cancelar");
        });
        at(s, 40, () -> {
            check(!ClientEvento.bool("pvp"), "PvP desactivado");
            shot(mc, "e09_pvp_off");
        });
        // ---- gorros de Navidad en todos los mobs y mutaciones
        at(s, 10, () -> {
            mc.setScreen(null);
            cmd(mc, "evento desactivar");
            cmd(mc, "time set 6000");
            cmd(mc, "weather clear");
            cmd(mc, "kill @e[type=!player]");
            cmd(mc, "tp @s ~ ~ ~ 180 0");
        });
        at(s, 20, () -> {
            String[] mobs = {"zombie", "skeleton", "creeper", "spider", "villager", "cow", "pig", "slime", "witch", "enderman"};
            for (int i = 0; i < mobs.length; i++) {
                int x = (i % 5) * 2 - 4, z = 5 + (i / 5) * 3;
                cmd(mc, "summon minecraft:" + mobs[i] + " ^" + x + " ^ ^" + z + " {NoAI:1b,PersistenceRequired:1b" + (mobs[i].equals("slime") ? ",Size:1" : "") + "}");
            }
        });
        at(s, 60, () -> shot(mc, "n01_gorros_navidad"));
        at(s, 10, () -> {
            cmd(mc, "kill @e[type=!player]");
            cmd(mc, "cambios activar 1");
        });
        at(s, 40, () -> {
            mc.setScreen(null);
            cmd(mc, "summon minecraft:zombie ^-1 ^ ^4 {NoAI:1b,PersistenceRequired:1b}");
            cmd(mc, "summon minecraft:husk ^1.5 ^ ^4 {NoAI:1b,PersistenceRequired:1b}");
        });
        at(s, 40, () -> {
            boolean mutado = false;
            for (var e : mc.level.entitiesForRendering()) {
                if (e instanceof net.minecraft.world.entity.monster.Zombie && com.hyrostudio.hyromenus.client.navidad.ClienteMobs.color(e.getId()) != 0) mutado = true;
            }
            check(mutado, "El zombi se transformó en Zombi Abisal");
            shot(mc, "n02_zombi_abisal");
            cmd(mc, "effect give @s hyromenus:ahogo 10");
        });
        at(s, 60, () -> {
            check(mc.player.getAirSupply() < mc.player.getMaxAirSupply(), "Ahogo: se queda sin aire fuera del agua (aire " + mc.player.getAirSupply() + ")");
            shot(mc, "n03_ahogo");
            cmd(mc, "effect clear @s");
            cmd(mc, "kill @e[type=!player]");
        });
        // ---- iconos al conectarse / desconectarse
        at(s, 10, () -> {
            cmd(mc, "tellraw @a {\"translate\":\"multiplayer.player.left\",\"with\":[\"Shadoune777\"],\"color\":\"yellow\"}");
        });
        at(s, 20, () -> {
            check(ChatConexiones.ultimo.contains(ChatConexiones.CALAVERA) && ChatConexiones.ultimo.contains("Shadoune777 se ha desconectado"),
                    "Mensaje de desconexión con calavera");
            cmd(mc, "tellraw @a {\"translate\":\"multiplayer.player.joined\",\"with\":[\"KendoMurft\"],\"color\":\"yellow\"}");
        });
        at(s, 20, () -> {
            check(ChatConexiones.ultimo.contains(ChatConexiones.CORAZON) && ChatConexiones.ultimo.contains("KendoMurft se ha conectado"),
                    "Mensaje de conexión con corazón hardcore");
            cmd(mc, "tellraw @a \"SoyPanxD se ha desconectado.\"");
        });
        at(s, 20, () -> {
            check(ChatConexiones.ultimo.contains(ChatConexiones.CALAVERA), "También funciona si un plugin manda el texto plano");
            mc.setScreen(new net.minecraft.client.gui.screens.ChatScreen(""));
        });
        at(s, 20, () -> {
            shot(mc, "c01_conexiones_chat");
            mc.setScreen(null);
        });
        // ---- netherita bloqueada del todo
        at(s, 10, () -> {
            cmd(mc, "gamemode survival");
            cmd(mc, "give @s minecraft:netherite_sword");
            cmd(mc, "give @s minecraft:netherite_ingot 3");
            cmd(mc, "give @s minecraft:ancient_debris 2");
        });
        at(s, 60, () -> {
            boolean espada = false, lingote = false, escombro = false;
            for (var st : mc.player.getInventory().items) {
                if (st.is(net.minecraft.world.item.Items.NETHERITE_SWORD)) espada = true;
                if (st.is(net.minecraft.world.item.Items.NETHERITE_INGOT)) lingote = true;
                if (st.is(net.minecraft.world.item.Items.ANCIENT_DEBRIS)) escombro = true;
            }
            check(!espada, "Armas/armaduras/herramientas de netherita prohibidas (la espada se quita)");
            check(lingote && escombro, "Lingotes y escombros de netherita SÍ se pueden tener");
            shot(mc, "x01_netherita_bloqueada");
        });
        // ---- misiones diarias por dia y mision fijada en pantalla
        at(s, 10, () -> {
            cmd(mc, "evento activar 1");
            ClientEvento.fijada = "dia1_cantero";
        });
        at(s, 40, () -> mc.setScreen(new com.hyrostudio.hyromenus.client.screen.MissionsScreen(null)));
        at(s, 40, () -> {
            boolean hay = ClientData.MISSIONS.stream().anyMatch(m -> m.id().equals("dia1_cantero") && m.raw().get("hoy").getAsBoolean());
            check(hay, "Misiones del día 1 disponibles hoy");
            boolean otro = ClientData.MISSIONS.stream().anyMatch(m -> m.id().equals("dia5_cazador_de_ghasts") && !m.raw().get("hoy").getAsBoolean());
            check(otro, "Misiones de otros días marcadas como 'otro día' (staff)");
            shot(mc, "m01_misiones_dia_1");
            mc.setScreen(null);
        });
        at(s, 40, () -> shot(mc, "m02_mision_fijada_hud"));
        at(s, 10, () -> cmd(mc, "evento desactivar"));
        // ---- menu de staff, /helpop, silencios, invsee y premios de XP
        at(s, 10, () -> {
            mc.setScreen(null);
            cmd(mc, "staffdj");
        });
        at(s, 40, () -> {
            check(mc.screen instanceof com.hyrostudio.hyromenus.client.screen.StaffHubScreen, "/staffdj abre el menú de staff");
            shot(mc, "s01_staff_evento");
        });
        String[] secs = {"PvP", "Misiones", "Cambios", "Vidas", "Jugadores", "Troll", "Sanciones", "Voz"};
        for (int i = 0; i < secs.length; i++) {
            int k = i + 1;
            String nom = secs[i];
            at(s, 15, () -> {
                com.hyrostudio.hyromenus.client.screen.StaffHubScreen.seccion = com.hyrostudio.hyromenus.client.screen.StaffHubScreen.indice(nom);
                if (mc.screen instanceof com.hyrostudio.hyromenus.client.screen.StaffHubScreen h) h.refrescar();
            });
            at(s, 15, () -> shot(mc, "s0" + (k + 1) + "_staff_" + nom.toLowerCase()));
        }
        at(s, 10, () -> {
            mc.setScreen(null);
            cmd(mc, "helpop Me quedé bugueado en una cueva");
        });
        at(s, 30, () -> {
            JsonObject o = new JsonObject();
            o.addProperty("jugador", "HyroTester");
            o.addProperty("razon", "Spam");
            o.addProperty("tiempo", "2h");
            com.hyrostudio.hyromenus.client.screen.HyroScreen.send(com.hyrostudio.hyromenus.staff.Staff.MUTE, o.toString());
        });
        at(s, 40, () -> {
            com.hyrostudio.hyromenus.client.screen.StaffHubScreen.seccion = com.hyrostudio.hyromenus.client.screen.StaffHubScreen.indice("Reportes");
            if (mc.screen instanceof com.hyrostudio.hyromenus.client.screen.StaffHubScreen h) h.refrescar();
        });
        at(s, 20, () -> {
            var st = ClientEvento.datos.getAsJsonObject("staff");
            check(st.getAsJsonArray("silenciados").toString().contains("HyroTester"), "Silenciar 2 h funciona");
            check(st.getAsJsonArray("helpops").toString().contains("bugueado"), "/helpop llega al staff");
            shot(mc, "s10_staff_reportes");
            com.hyrostudio.hyromenus.client.screen.HyroScreen.send(com.hyrostudio.hyromenus.staff.Staff.UNMUTE, "HyroTester");
        });
        at(s, 30, () -> {
            check(!ClientEvento.datos.getAsJsonObject("staff").getAsJsonArray("silenciados").toString().contains("HyroTester"), "Quitar silencio funciona");
            JsonObject o = new JsonObject();
            o.addProperty("jugador", "HyroTester");
            com.hyrostudio.hyromenus.client.screen.HyroScreen.send(com.hyrostudio.hyromenus.staff.Staff.INVSEE, o.toString());
        });
        at(s, 30, () -> {
            check(mc.screen != null && mc.screen.getTitle().getString().contains("Inventario de HyroTester"), "Invsee abre el inventario del jugador");
            shot(mc, "s11_invsee");
            mc.setScreen(null);
            boolean xp = false;
            for (var m : ClientData.MISSIONS) if (m.raw().has("rewards") && m.raw().getAsJsonArray("rewards").toString().contains("\"xp\"")) xp = true;
            check(xp, "Las misiones dan niveles de XP de premio");
        });
        // ---- revivir con 1 vida
        at(s, 10, () -> cmd(mc, "vidas poner HyroTester 0"));
        at(s, 20, () -> {
            JsonObject o = new JsonObject();
            o.addProperty("jugador", "HyroTester");
            com.hyrostudio.hyromenus.client.screen.HyroScreen.send(com.hyrostudio.hyromenus.staff.Staff.REVIVIR, o.toString());
        });
        at(s, 40, () -> {
            check(ClientEvento.num("vidas", -1) == 1, "Revivir deja al jugador con 1 vida dorada (tiene " + ClientEvento.num("vidas", -1) + ")");
            cmd(mc, "vidas poner HyroTester 3");
        });
        // ---- menu de vidas, mision del dragon (dia 3) y cambio bueno
        at(s, 10, () -> cmd(mc, "gamemode survival"));
        at(s, 20, () -> com.hyrostudio.hyromenus.client.screen.HyroScreen.send(com.hyrostudio.hyromenus.evento.EventoAcciones.ABRIR, "vidas"));
        at(s, 30, () -> {
            check(mc.screen instanceof com.hyrostudio.hyromenus.client.screen.VidasScreen && ClientEvento.arr("todos").size() > 0, "Menú de vidas con la lista de jugadores");
            shot(mc, "v01_vidas");
            mc.setScreen(null);
            cmd(mc, "gamemode creative");
            cmd(mc, "evento activar 3");
        });
        at(s, 30, () -> cmd(mc, "evento global siguiente"));
        at(s, 30, () -> {
            var gl = ClientEvento.global();
            check(gl != null && ClientEvento.texto(gl, "tarea").contains("dragón"), "La primera global del día 3 es la del dragón");
            check(gl != null && gl.get("segundos").getAsLong() > 3000, "La del dragón dura 60 minutos (" + (gl == null ? 0 : gl.get("segundos").getAsLong()) + " s)");
            shot(mc, "v02_mision_dragon");
            cmd(mc, "tag HyroTester add dragon_nivel3");
        });
        at(s, 40, () -> {
            var gl = ClientEvento.global();
            check(gl != null && gl.get("completada").getAsBoolean(), "Con el dragón a nivel 3 la misión se completa sola");
            cmd(mc, "tag HyroTester remove dragon_nivel3");
            cmd(mc, "evento global cancelar");
            cmd(mc, "cambios activar 71");
        });
        at(s, 30, () -> {
            shot(mc, "v03_cambio_bueno");
            cmd(mc, "evento desactivar");
        });
        // ---- servidor cerrado: solo OP
        at(s, 10, () -> cmd(mc, "servidor cerrar"));
        at(s, 20, () -> cmd(mc, "staff"));
        at(s, 30, () -> {
            check(mc.player != null && mc.getConnection() != null, "Con el servidor cerrado el OP sigue dentro");
            check(ClientEvento.datos.getAsJsonObject("staff").get("cerrado").getAsBoolean(), "Servidor marcado como CERRADO");
            com.hyrostudio.hyromenus.client.screen.StaffHubScreen.seccion = com.hyrostudio.hyromenus.client.screen.StaffHubScreen.indice("Servidor");
            if (mc.screen instanceof com.hyrostudio.hyromenus.client.screen.StaffHubScreen h) h.refrescar();
        });
        at(s, 15, () -> {
            shot(mc, "s12_servidor_cerrado");
            mc.setScreen(null);
            cmd(mc, "servidor abrir");
        });
        // ---- reiniciar evento y salir en PvP
        at(s, 10, () -> {
            cmd(mc, "evento activar 1");
            cmd(mc, "vidas poner HyroTester 1");
        });
        at(s, 30, () -> cmd(mc, "evento reiniciar confirmar"));
        at(s, 40, () -> {
            check(ClientEvento.num("dia", -1) == 0 && !ClientEvento.bool("eventoIniciado"), "/evento reiniciar deja el evento sin empezar");
            check(ClientEvento.num("vidas", 0) == ClientEvento.num("vidasMax", 3), "/evento reiniciar devuelve las vidas (" + ClientEvento.num("vidas", 0) + ")");
            cmd(mc, "gamemode survival");
            cmd(mc, "evento pvp on");
            cmd(mc, "evento combate HyroTester");   // al salir en combate debe morir (se revisa en el log del servidor)
        });
        at(s, 30, () -> {
            shot(mc, "c02_en_combate");
            cmd(mc, "evento combate HyroTester 900");   // sigue en combate hasta que el cliente se cierra
        });
        at(s, 10, () -> {
            long fails = REPORT.stream().filter(l -> l.startsWith("FALLO")).count();
            REPORT.add(0, fails == 0 ? "RESULTADO: TODO BIEN" : "RESULTADO: " + fails + " FALLO(S)");
            try {
                Files.write(mc.gameDirectory.toPath().resolve("hyromenus-autotest.txt"), REPORT, StandardCharsets.UTF_8);
            } catch (Exception e) {
                HyroMenus.LOGGER.error("[AutoTest] no se pudo escribir el informe", e);
            }
            mc.setScreen(null);
        });
        // si HyroTeams está instalado, sigue su prueba; si no, se cierra
        at(s, 40, () -> {
            if (net.neoforged.fml.ModList.get().isLoaded("hyroteams")) System.setProperty("hyroteams.autotest.go", "true");
            else mc.stop();
        });
        return s;
    }
}
