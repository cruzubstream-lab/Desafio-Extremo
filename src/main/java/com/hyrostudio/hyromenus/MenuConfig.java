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
