package com.hyrostudio.hyromenus.client;

import com.hyrostudio.hyromenus.HyroMenus;
import com.hyrostudio.hyromenus.ServerLogic;
import com.hyrostudio.hyromenus.client.screen.ChangesScreen;
import com.hyrostudio.hyromenus.client.screen.HyroScreen;
import com.hyrostudio.hyromenus.client.screen.MainMenuScreen;
import com.hyrostudio.hyromenus.client.screen.MissionEditorScreen;
import com.hyrostudio.hyromenus.client.screen.MissionsScreen;
import com.hyrostudio.hyromenus.client.screen.RecipesScreen;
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
            check(ClientData.MISSIONS.size() == 7, "7 misiones de ejemplo (hay " + ClientData.MISSIONS.size() + ")");
            shot(mc, "02_misiones");
        });
        at(s, 10, () -> mc.setScreen(new ChangesScreen(new MainMenuScreen())));
        at(s, 60, () -> {
            check(ClientData.changesTotal == 70, "70 cambios configurados (OP ve " + ClientData.changesTotal + ")");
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
            check(count(mc, Items.BREAD) >= 16, "Recompensa recibida: " + count(mc, Items.BREAD) + " de pan");
            check(count(mc, Items.WHEAT) == 0, "El trigo se entregó (queda " + count(mc, Items.WHEAT) + ")");
        });
        // ---- receta
        at(s, 10, () -> {
            cmd(mc, "give @s gold_block 8");
            cmd(mc, "give @s apple 1");
        });
        at(s, 30, () -> HyroScreen.send(ServerLogic.ACTION_CRAFT, "notch"));
        at(s, 40, () -> {
            check(count(mc, Items.ENCHANTED_GOLDEN_APPLE) == 1, "Receta: manzana de Notch crafteada");
            check(count(mc, Items.GOLD_BLOCK) == 0, "Receta: se gastaron los bloques de oro");
            mc.setScreen(new RecipesScreen(new MainMenuScreen()));
        });
        at(s, 60, () -> shot(mc, "07_recetas"));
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
        // ---- sistema del evento: calendario, dia, global, PvP, panel de staff
        at(s, 10, () -> { mc.setScreen(null); cmd(mc, "calendario"); });
        at(s, 40, () -> {
            check(mc.screen instanceof com.hyrostudio.hyromenus.client.screen.CalendarioScreen, "/calendario abre el calendario");
            shot(mc, "11_calendario_sin_empezar");
            mc.setScreen(null);
            cmd(mc, "evento activar 1");
        });
        at(s, 30, () -> shot(mc, "12_dia_1_titulo"));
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
            shot(mc, "13_hud_global_y_pvp");
            cmd(mc, "calendario");
        });
        at(s, 40, () -> { shot(mc, "14_calendario_dia_1"); cmd(mc, "evento panel"); });
        at(s, 40, () -> {
            check(mc.screen instanceof com.hyrostudio.hyromenus.client.screen.StaffScreen, "Panel de staff abierto");
            shot(mc, "15_panel_staff");
            com.hyrostudio.hyromenus.client.screen.HyroScreen.send(com.hyrostudio.hyromenus.evento.EventoAcciones.ABRIR, "globales");
        });
        at(s, 40, () -> {
            check(ClientEvento.arr("globales").size() >= 70, "Misiones globales: " + ClientEvento.arr("globales").size());
            shot(mc, "16_globales");
            com.hyrostudio.hyromenus.client.screen.HyroScreen.send(com.hyrostudio.hyromenus.evento.EventoAcciones.ABRIR, "bloqueos");
        });
        at(s, 40, () -> {
            check(mc.screen instanceof com.hyrostudio.hyromenus.client.screen.BloqueosScreen && ClientEvento.arr("desbloqueos").size() > 0, "Menú de bloqueos");
            shot(mc, "17_bloqueos");
            mc.setScreen(new com.hyrostudio.hyromenus.client.screen.GlobalEditorScreen(null, null, 1));
        });
        at(s, 40, () -> {
            shot(mc, "18_editor_global");
            mc.setScreen(null);
            cmd(mc, "evento pvp off");
            cmd(mc, "evento global cancelar");
        });
        at(s, 40, () -> {
            check(!ClientEvento.bool("pvp"), "PvP desactivado");
            shot(mc, "19_pvp_off");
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
        at(s, 40, mc::stop);
        return s;
    }
}
