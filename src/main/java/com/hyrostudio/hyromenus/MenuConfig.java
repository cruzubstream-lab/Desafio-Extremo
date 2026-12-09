package com.hyrostudio.hyromenus;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.neoforged.fml.loading.FMLPaths;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * config/hyromenus.json (solo en el servidor): misiones, recetas y textos.
 * Solo los OP pueden cambiarlo desde el juego (/misiones ...) o editando el archivo + /hyromenus reload.
 */
public final class MenuConfig {
    private MenuConfig() {}

    static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static JsonObject root = new JsonObject();

    public static Path path() {
        return FMLPaths.CONFIGDIR.get().resolve("hyromenus.json");
    }

    public static synchronized String load() {
        Path file = path();
        try {
            if (!Files.exists(file)) {
                Files.createDirectories(file.getParent());
                Files.writeString(file, GSON.toJson(defaults()), StandardCharsets.UTF_8);
            }
            root = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
            // Una sola vez: quitar las 6 recetas de ejemplo que traían las primeras versiones
            if (!root.has("example_recipes_removed")) {
                for (String id : EXAMPLE_RECIPES) remove(recipes(), id);
                root.addProperty("example_recipes_removed", true);
                save();
            }
            // Una sola vez (1.2.0): se quitan TODAS las recetas, también las que puso un admin
            if (!root.has("all_recipes_removed")) {
                root.add("recipes", new JsonArray());
                root.addProperty("all_recipes_removed", true);
                save();
            }
            // Una sola vez: misiones diarias propias de cada dia del evento
            if (!root.has("misiones_por_dia_v2")) {       // v2: sin nada de netherita
                JsonArray ms = missions();
                for (int i = ms.size() - 1; i >= 0; i--) {
                    String id = ms.get(i).getAsJsonObject().has("id") ? ms.get(i).getAsJsonObject().get("id").getAsString() : "";
                    if (id.matches("dia[1-7]_.*")) ms.remove(i);
                }
                for (JsonElement e : misionesPorDia()) ms.add(e);
                root.addProperty("misiones_por_dia_v1", true);
                root.addProperty("misiones_por_dia_v2", true);
                save();
            }
            // Una sola vez: los premios de las misiones pasan a ser niveles de experiencia
            if (!root.has("premios_xp_v1")) {
                for (JsonElement e : missions()) {
                    JsonObject m = e.getAsJsonObject();
                    int dia = m.has("dia") ? m.get("dia").getAsInt() : 0;
                    m.add("rewards", premioXp(dia <= 0 ? 3 : 2 + (dia + 1) / 2));
                }
                root.addProperty("premios_xp_v1", true);
                save();
            }
            if (!root.has("misiones_corazon_v1")) {
                for (JsonElement e : misionesCorazon()) missions().add(e);
                root.addProperty("misiones_corazon_v1", true);
                save();
            }
            if (!root.has("misiones_extra_v1")) {
                for (JsonElement e : misionesExtra()) missions().add(e);
                root.addProperty("misiones_extra_v1", true);
                save();
            }
            String msg = missions().size() + " misiones y " + recipes().size() + " recetas cargadas.";
            HyroMenus.LOGGER.info("[HyroMenus] {}", msg);
            return msg;
        } catch (Exception e) {
            HyroMenus.LOGGER.error("[HyroMenus] Error leyendo {}", file, e);
            return "Error en hyromenus.json: " + e.getMessage();
        }
    }

    /** Ids de las recetas de ejemplo de la versión 1.0.0 (se borran automáticamente). */
    static final String[] EXAMPLE_RECIPES = {"notch", "silla", "etiqueta", "tridente", "totem", "experiencia"};

    public static boolean flag(String key, boolean def) {
        try { return root.has(key) ? root.get(key).getAsBoolean() : def; } catch (Exception e) { return def; }
    }

    public static void setFlag(String key, boolean value) { root.addProperty(key, value); }

    public static int number(String key, int def) {
        try { return root.has(key) ? root.get(key).getAsInt() : def; } catch (Exception e) { return def; }
    }

    public static void setNumber(String key, int value) { root.addProperty(key, value); }

    public static synchronized void save() {
        try {
            Files.writeString(path(), GSON.toJson(root), StandardCharsets.UTF_8);
        } catch (Exception e) {
            HyroMenus.LOGGER.error("[HyroMenus] No se pudo guardar hyromenus.json", e);
        }
    }

    public static JsonArray missions() { return array("missions"); }
    public static JsonArray recipes() { return array("recipes"); }

    public static JsonObject texts() {
        return root.has("texts") && root.get("texts").isJsonObject() ? root.getAsJsonObject("texts") : new JsonObject();
    }

    private static JsonArray array(String key) {
        if (!root.has(key) || !root.get(key).isJsonArray()) root.add(key, new JsonArray());
        return root.getAsJsonArray(key);
    }

    public static JsonObject find(JsonArray arr, String id) {
        for (JsonElement e : arr) {
            JsonObject o = e.getAsJsonObject();
            if (o.has("id") && o.get("id").getAsString().equals(id)) return o;
        }
        return null;
    }

    public static boolean remove(JsonArray arr, String id) {
        for (int i = 0; i < arr.size(); i++) {
            JsonObject o = arr.get(i).getAsJsonObject();
            if (o.has("id") && o.get("id").getAsString().equals(id)) {
                arr.remove(i);
                return true;
            }
        }
        return false;
    }

    public static List<String> ids(JsonArray arr) {
        List<String> out = new ArrayList<>();
        for (JsonElement e : arr) {
            JsonObject o = e.getAsJsonObject();
            if (o.has("id")) out.add(o.get("id").getAsString());
        }
        return out;
    }

    // ------------------------------------------------------------------ ejemplos

    static JsonObject stack(String item, int count) {
        JsonObject o = new JsonObject();
        o.addProperty("item", item);
        o.addProperty("count", count);
        return o;
    }

    private static JsonArray stacks(JsonObject... s) {
        JsonArray a = new JsonArray();
        for (JsonObject o : s) a.add(o);
        return a;
    }

    public static JsonObject newMission(String id, String name, String desc, String type, String target, int amount,
                                        String icon, JsonArray rewards, boolean repeatable) {
        JsonObject o = new JsonObject();
        o.addProperty("id", id);
        o.addProperty("name", name);
        o.addProperty("description", desc);
        o.addProperty("type", type);
        o.addProperty("target", target);
        o.addProperty("amount", amount);
        o.addProperty("icon", icon);
        o.add("rewards", rewards);
        o.add("commands", new JsonArray());
        o.addProperty("repeatable", repeatable);
        return o;
    }

    private static JsonObject recipe(String id, String name, String[] grid, JsonObject result) {
        JsonObject o = new JsonObject();
        o.addProperty("id", id);
        o.addProperty("name", name);
        JsonArray g = new JsonArray();
        for (String s : grid) g.add(s);
        o.add("grid", g);
        o.add("result", result);
        return o;
    }

    /** Premio: recuperar vidas doradas (+ unos niveles de XP). */
    public static JsonArray premioVida(int vidas, int xp) {
        JsonArray a = new JsonArray();
        JsonObject v = new JsonObject();
        v.addProperty("vida", vidas);
        a.add(v);
        if (xp > 0) {
            JsonObject x = new JsonObject();
            x.addProperty("xp", xp);
            a.add(x);
        }
        return a;
    }

    public static JsonArray premioXp(int niveles) {
        JsonArray a = new JsonArray();
        JsonObject x = new JsonObject();
        x.addProperty("xp", niveles);
        a.add(x);
        return a;
    }

    /** 1 misión diaria por día que devuelve 1 vida dorada. */
    static JsonArray misionesCorazon() {
        JsonArray a = new JsonArray();
        String[][] m = {
                {"1", "kill", "minecraft:creeper", "15", "minecraft:creeper_spawn_egg", "Mata 15 creepers"},
                {"2", "mine", "minecraft:gold_ore", "16", "minecraft:raw_gold", "Mina 16 menas de oro"},
                {"3", "collect", "minecraft:golden_apple", "4", "minecraft:golden_apple", "Entrega 4 manzanas de oro"},
                {"4", "kill", "minecraft:enderman", "10", "minecraft:ender_pearl", "Mata 10 endermans"},
                {"5", "kill", "minecraft:blaze", "8", "minecraft:blaze_rod", "Mata 8 blazes"},
                {"6", "collect", "minecraft:diamond", "12", "minecraft:diamond", "Entrega 12 diamantes"},
                {"7", "kill", "minecraft:wither_skeleton", "6", "minecraft:wither_skeleton_skull", "Mata 6 esqueletos wither"}};
        for (String[] x : m) {
            int d = Integer.parseInt(x[0]);
            a.add(dia(newMission("dia" + d + "_corazon_dorado", "❤ Corazón dorado", x[5] + " y recupera 1 vida dorada", x[1], x[2],
                    Integer.parseInt(x[3]), x[4], premioVida(1, 2), false), d));
        }
        return a;
    }

    private static JsonObject dia(JsonObject m, int dia) {
        m.addProperty("dia", dia);
        return m;
    }

    /** 4 misiones diarias propias de cada dia del evento (solo salen ese dia). */
    static JsonArray misionesPorDia() {
        JsonArray a = new JsonArray();
        a.add(dia(newMission("dia1_refugio_de_madera", "Refugio de madera", "Craftea 32 tablones de roble", "craft", "minecraft:oak_planks", 32, "minecraft:oak_planks", stacks(stack("minecraft:bread", 8)), false), 1));
        a.add(dia(newMission("dia1_primer_acero", "Primer acero", "Funde y craftea 2 picos de hierro", "craft", "minecraft:iron_pickaxe", 2, "minecraft:iron_pickaxe", stacks(stack("minecraft:iron_ingot", 6)), false), 1));
        a.add(dia(newMission("dia1_carnicero", "Carnicero", "Mata 12 vacas", "kill", "minecraft:cow", 12, "minecraft:cow_spawn_egg", stacks(stack("minecraft:cooked_beef", 16)), false), 1));
        a.add(dia(newMission("dia1_cantero", "Cantero", "Mina 128 piedras", "mine", "minecraft:stone", 128, "minecraft:stone", stacks(stack("minecraft:coal", 16)), false), 1));
        a.add(dia(newMission("dia2_la_forja_del_samurai", "La forja del samurái", "Craftea una pechera de hierro", "craft", "minecraft:iron_chestplate", 1, "minecraft:iron_chestplate", stacks(stack("minecraft:iron_ingot", 10), stack("minecraft:shield", 1)), false), 2));
        a.add(dia(newMission("dia2_minero_de_carbon", "Minero de carbón", "Mina 48 menas de carbón", "mine", "minecraft:coal_ore", 48, "minecraft:coal_ore", stacks(stack("minecraft:torch", 32)), false), 2));
        a.add(dia(newMission("dia2_plaga_de_aranas", "Plaga de arañas", "Mata 15 arañas", "kill", "minecraft:spider", 15, "minecraft:spider_spawn_egg", stacks(stack("minecraft:bow", 1), stack("minecraft:arrow", 32)), false), 2));
        a.add(dia(newMission("dia2_huerto", "Huerto", "Entrega 64 de trigo", "collect", "minecraft:wheat", 64, "minecraft:wheat", stacks(stack("minecraft:golden_carrot", 8)), false), 2));
        a.add(dia(newMission("dia3_bajo_la_montana", "Bajo la montaña", "Mina 24 menas de hierro de pizarra profunda", "mine", "minecraft:deepslate_iron_ore", 24, "minecraft:deepslate_iron_ore", stacks(stack("minecraft:iron_block", 2)), false), 3));
        a.add(dia(newMission("dia3_brillo_de_oro", "Brillo de oro", "Mina 16 menas de oro de pizarra profunda", "mine", "minecraft:deepslate_gold_ore", 16, "minecraft:deepslate_gold_ore", stacks(stack("minecraft:golden_apple", 2)), false), 3));
        a.add(dia(newMission("dia3_cazador_de_creepers", "Cazador de creepers", "Mata 15 creepers", "kill", "minecraft:creeper", 15, "minecraft:creeper_spawn_egg", stacks(stack("minecraft:tnt", 4)), false), 3));
        a.add(dia(newMission("dia3_armadura_completa", "Armadura completa", "Craftea unas botas de diamante", "craft", "minecraft:diamond_boots", 1, "minecraft:diamond_boots", stacks(stack("minecraft:diamond", 4)), false), 3));
        a.add(dia(newMission("dia4_hacia_las_estrellas", "Hacia las estrellas", "Entrega 32 lingotes de hierro (para tu nave)", "collect", "minecraft:iron_ingot", 32, "minecraft:iron_ingot", stacks(stack("minecraft:diamond", 3)), false), 4));
        a.add(dia(newMission("dia4_bibliotecario", "Bibliotecario", "Craftea 3 estanterías", "craft", "minecraft:bookshelf", 3, "minecraft:bookshelf", stacks(stack("minecraft:experience_bottle", 16)), false), 4));
        a.add(dia(newMission("dia4_silencio_en_la_noche", "Silencio en la noche", "Mata 20 zombis", "kill", "minecraft:zombie", 20, "minecraft:zombie_spawn_egg", stacks(stack("minecraft:iron_ingot", 12)), false), 4));
        a.add(dia(newMission("dia4_obsidiana", "Obsidiana", "Mina 14 de obsidiana", "mine", "minecraft:obsidian", 14, "minecraft:obsidian", stacks(stack("minecraft:flint_and_steel", 1), stack("minecraft:ender_pearl", 2)), false), 4));
        a.add(dia(newMission("dia5_puertas_del_infierno", "Puertas del infierno", "Mina 64 de netherrack", "mine", "minecraft:netherrack", 64, "minecraft:netherrack", stacks(stack("minecraft:fire_charge", 8)), false), 5));
        a.add(dia(newMission("dia5_varas_de_fuego", "Varas de fuego", "Entrega 8 varas de blaze", "collect", "minecraft:blaze_rod", 8, "minecraft:blaze_rod", stacks(stack("minecraft:brewing_stand", 1), stack("minecraft:nether_wart", 16)), false), 5));
        a.add(dia(newMission("dia5_oro_del_inframundo", "Oro del inframundo", "Mina 32 menas de oro del Nether", "mine", "minecraft:nether_gold_ore", 32, "minecraft:nether_gold_ore", stacks(stack("minecraft:golden_apple", 3)), false), 5));
        a.add(dia(newMission("dia5_cazador_de_ghasts", "Cazador de ghasts", "Mata 3 ghasts", "kill", "minecraft:ghast", 3, "minecraft:ghast_spawn_egg", stacks(stack("minecraft:diamond", 4)), false), 5));
        a.add(dia(newMission("dia6_cuarzo", "Cuarzo del Nether", "Mina 48 menas de cuarzo del Nether", "mine", "minecraft:nether_quartz_ore", 48, "minecraft:quartz", stacks(stack("minecraft:diamond", 3)), false), 6));
        a.add(dia(newMission("dia6_ojos_de_ender", "Ojos de ender", "Craftea 6 ojos de ender", "craft", "minecraft:ender_eye", 6, "minecraft:ender_eye", stacks(stack("minecraft:ender_pearl", 6)), false), 6));
        a.add(dia(newMission("dia6_esqueletos_marchitos", "Esqueletos marchitos", "Mata 10 esqueletos wither", "kill", "minecraft:wither_skeleton", 10, "minecraft:wither_skeleton_spawn_egg", stacks(stack("minecraft:diamond", 5)), false), 6));
        a.add(dia(newMission("dia6_encantador", "Encantador", "Craftea una mesa de encantamientos", "craft", "minecraft:enchanting_table", 1, "minecraft:enchanting_table", stacks(stack("minecraft:lapis_lazuli", 32)), false), 6));
        a.add(dia(newMission("dia7_manzanas_doradas", "Manzanas doradas", "Craftea 4 manzanas de oro", "craft", "minecraft:golden_apple", 4, "minecraft:golden_apple", stacks(stack("minecraft:totem_of_undying", 1)), false), 7));
        a.add(dia(newMission("dia7_exterminador", "Exterminador", "Mata 50 mobs de cualquier tipo", "kill", "*", 50, "minecraft:iron_sword", stacks(stack("minecraft:enchanted_golden_apple", 1)), false), 7));
        a.add(dia(newMission("dia7_endermen", "Endermen", "Mata 15 endermen", "kill", "minecraft:enderman", 15, "minecraft:enderman_spawn_egg", stacks(stack("minecraft:ender_eye", 4)), false), 7));
        a.add(dia(newMission("dia7_tesoro_final", "Tesoro final", "Entrega 16 diamantes", "collect", "minecraft:diamond", 16, "minecraft:diamond", stacks(stack("minecraft:enchanted_golden_apple", 1)), false), 7));
        return a;
    }

    /** 3 misiones diarias mas para cada dia (premio en XP). */
    static JsonArray misionesExtra() {
        JsonArray a = new JsonArray();
        a.add(dia(newMission("dia1_pescador", "Pescador", "Pesca y entrega 10 bacalaos", "collect", "minecraft:cod", 10, "minecraft:cod", premioXp(3), false), 1));
        a.add(dia(newMission("dia1_antorchas", "Antorchas", "Craftea 64 antorchas", "craft", "minecraft:torch", 64, "minecraft:torch", premioXp(3), false), 1));
        a.add(dia(newMission("dia1_esqueletos", "Esqueletos", "Mata 10 esqueletos", "kill", "minecraft:skeleton", 10, "minecraft:skeleton_spawn_egg", premioXp(3), false), 1));
        a.add(dia(newMission("dia2_panadero", "Panadero", "Craftea 32 panes", "craft", "minecraft:bread", 32, "minecraft:bread", premioXp(3), false), 2));
        a.add(dia(newMission("dia2_lana", "Lana", "Entrega 32 de lana blanca", "collect", "minecraft:white_wool", 32, "minecraft:white_wool", premioXp(3), false), 2));
        a.add(dia(newMission("dia2_cobre", "Cobre", "Mina 32 menas de cobre", "mine", "minecraft:copper_ore", 32, "minecraft:raw_copper", premioXp(3), false), 2));
        a.add(dia(newMission("dia3_manzanas_para_el_dragon", "Manzanas para el dragón", "Entrega 16 manzanas", "collect", "minecraft:apple", 16, "minecraft:apple", premioXp(4), false), 3));
        a.add(dia(newMission("dia3_redstone", "Redstone", "Mina 24 menas de redstone", "mine", "minecraft:redstone_ore", 24, "minecraft:redstone", premioXp(4), false), 3));
        a.add(dia(newMission("dia3_zombis", "Zombis", "Mata 20 zombis", "kill", "minecraft:zombie", 20, "minecraft:zombie_spawn_egg", premioXp(4), false), 3));
        a.add(dia(newMission("dia4_cristal", "Cristal", "Craftea 32 bloques de cristal", "craft", "minecraft:glass", 32, "minecraft:glass", premioXp(4), false), 4));
        a.add(dia(newMission("dia4_brujas", "Brujas", "Mata 3 brujas", "kill", "minecraft:witch", 3, "minecraft:witch_spawn_egg", premioXp(4), false), 4));
        a.add(dia(newMission("dia4_lapislazuli", "Lapislázuli", "Mina 16 menas de lapislázuli", "mine", "minecraft:lapis_ore", 16, "minecraft:lapis_lazuli", premioXp(4), false), 4));
        a.add(dia(newMission("dia5_basalto", "Basalto", "Mina 64 de basalto", "mine", "minecraft:basalt", 64, "minecraft:basalt", premioXp(5), false), 5));
        a.add(dia(newMission("dia5_piglins", "Piglins", "Mata 10 piglins zombificados", "kill", "minecraft:zombified_piglin", 10, "minecraft:zombified_piglin_spawn_egg", premioXp(5), false), 5));
        a.add(dia(newMission("dia5_verrugas", "Verrugas", "Entrega 32 verrugas del Nether", "collect", "minecraft:nether_wart", 32, "minecraft:nether_wart", premioXp(5), false), 5));
        a.add(dia(newMission("dia6_pociones", "Pociones", "Craftea 4 soportes de pociones", "craft", "minecraft:brewing_stand", 4, "minecraft:brewing_stand", premioXp(5), false), 6));
        a.add(dia(newMission("dia6_magma", "Magma", "Mata 10 cubos de magma", "kill", "minecraft:magma_cube", 10, "minecraft:magma_cube_spawn_egg", premioXp(5), false), 6));
        a.add(dia(newMission("dia6_esmeraldas", "Esmeraldas", "Entrega 16 esmeraldas", "collect", "minecraft:emerald", 16, "minecraft:emerald", premioXp(5), false), 6));
        a.add(dia(newMission("dia7_aranas_de_cueva", "Arañas de cueva", "Mata 15 arañas de cueva", "kill", "minecraft:cave_spider", 15, "minecraft:cave_spider_spawn_egg", premioXp(6), false), 7));
        a.add(dia(newMission("dia7_diamantes_de_leyenda", "Diamantes de leyenda", "Mina 10 menas de diamante de pizarra profunda", "mine", "minecraft:deepslate_diamond_ore", 10, "minecraft:diamond", premioXp(6), false), 7));
        a.add(dia(newMission("dia7_banquete_final", "Banquete final", "Entrega 32 filetes cocinados", "collect", "minecraft:cooked_beef", 32, "minecraft:cooked_beef", premioXp(6), false), 7));
        return a;
    }

    private static JsonObject defaults() {
        JsonObject r = new JsonObject();
        r.addProperty("_ayuda",
                "Tipos de mision: kill (matar entidad), mine (romper bloque), collect (entregar items, se quitan al reclamar), craft (craftear item). "
                        + "target admite un id (minecraft:zombie), una etiqueta (#minecraft:logs) o * para cualquiera. "
                        + "commands se ejecutan como consola; {player} = nombre del jugador. "
                        + "En recipes, grid son 9 casillas (fila por fila); usa \"\" para casilla vacía.");

        JsonObject texts = new JsonObject();
        texts.addProperty("main_title", "Menú");
        texts.addProperty("main_subtitle", "Elige una categoría");
        texts.addProperty("main_footer", "Selecciona una categoría para abrirla");
        r.add("texts", texts);

        JsonArray m = new JsonArray();
        m.add(newMission("cazador_zombies", "Cazador de Zombies", "Mata 10 zombies", "kill", "minecraft:zombie", 10,
                "minecraft:iron_sword", stacks(stack("minecraft:iron_ingot", 8)), false));
        m.add(newMission("esqueletos", "Huesos Rotos", "Mata 15 esqueletos", "kill", "minecraft:skeleton", 15,
                "minecraft:bow", stacks(stack("minecraft:arrow", 32), stack("minecraft:bone_block", 4)), false));
        m.add(newMission("minero", "Minero Experto", "Mina 3 menas de diamante de pizarra profunda", "mine", "minecraft:deepslate_diamond_ore", 3,
                "minecraft:diamond_pickaxe", stacks(stack("minecraft:emerald", 5)), false));
        m.add(newMission("lenador", "Leñador", "Tala 64 troncos de roble", "mine", "minecraft:oak_log", 64,
                "minecraft:iron_axe", stacks(stack("minecraft:golden_apple", 1)), false));
        m.add(newMission("granjero", "Granjero", "Entrega 32 de trigo", "collect", "minecraft:wheat", 32,
                "minecraft:wheat", stacks(stack("minecraft:bread", 16)), true));
        m.add(newMission("artesano", "Artesano", "Craftea 32 antorchas", "craft", "minecraft:torch", 32,
                "minecraft:torch", stacks(stack("minecraft:experience_bottle", 8)), false));
        m.add(newMission("creepers", "Anti-Explosiones", "Mata 5 creepers", "kill", "minecraft:creeper", 5,
                "minecraft:tnt", stacks(stack("minecraft:diamond", 2)), false));
        r.add("missions", m);

        JsonArray c = new JsonArray();
        String G = "minecraft:gold_block", A = "minecraft:apple", L = "minecraft:leather", I = "minecraft:iron_ingot",
                S = "minecraft:string", P = "minecraft:paper", PR = "minecraft:prismarine_shard", ST = "minecraft:stick",
                E = "minecraft:emerald", B = "minecraft:glass_bottle", LA = "minecraft:lapis_lazuli";
        r.add("recipes", c); // sin recetas de ejemplo: el OP crea las suyas
        return r;
    }
}
