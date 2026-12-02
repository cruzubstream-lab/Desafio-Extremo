package com.hyrostudio.hyromenus.difficulty;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.hyrostudio.hyromenus.HyroMenus;
import net.neoforged.fml.loading.FMLPaths;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * config/hyromenus-cambios.json : los 70 cambios de dificultad y los tiempos del modo automatico.
 * Los efectos se ACUMULAN: cada cambio activado se suma a los anteriores.
 */
public final class DifficultyConfig {
    private DifficultyConfig() {}

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    public static int minMinutes = 20;
    public static int maxMinutes = 50;
    public static int maxPerDay = 10;
    public static String timezone = "America/New_York";
    public static boolean randomOrder = false;
    public static boolean vanillaMobsOnly = true;
    public static int minHearts = 3;
    public static final List<JsonObject> CHANGES = new ArrayList<>();

    public static Path path() {
        return FMLPaths.CONFIGDIR.get().resolve("hyromenus-cambios.json");
    }

    public static synchronized String load() {
        Path file = path();
        try {
            if (!Files.exists(file)) {
                Files.createDirectories(file.getParent());
                Files.writeString(file, GSON.toJson(defaults()), StandardCharsets.UTF_8);
            }
            JsonObject root = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
            minMinutes = Math.max(1, num(root, "min_minutos", 20));
            maxMinutes = Math.max(minMinutes, num(root, "max_minutos", 50));
            maxPerDay = Math.max(1, num(root, "max_por_dia", 10));
            timezone = root.has("zona_horaria") ? root.get("zona_horaria").getAsString() : "America/New_York";
            randomOrder = root.has("orden_aleatorio") && root.get("orden_aleatorio").getAsBoolean();
            vanillaMobsOnly = !root.has("solo_mobs_vanilla") || root.get("solo_mobs_vanilla").getAsBoolean();
            minHearts = Math.max(1, num(root, "corazones_minimos", 3));
            CHANGES.clear();
            if (root.has("cambios")) {
                for (JsonElement e : root.getAsJsonArray("cambios")) CHANGES.add(e.getAsJsonObject());
            }
            String msg = CHANGES.size() + " cambios de dificultad cargados.";
            HyroMenus.LOGGER.info("[HyroMenus] {}", msg);
            return msg;
        } catch (Exception e) {
            HyroMenus.LOGGER.error("[HyroMenus] Error leyendo {}", file, e);
            return "Error en hyromenus-cambios.json: " + e.getMessage();
        }
    }

    /** Busca un cambio por su numero (campo "n"). */
    public static JsonObject byNumber(int n) {
        for (JsonObject o : CHANGES) if (num(o, "n", -1) == n) return o;
        return null;
    }

    static int num(JsonObject o, String k, int def) {
        try { return o.has(k) ? o.get(k).getAsInt() : def; } catch (Exception e) { return def; }
    }

    // ------------------------------------------------------------------ los 70 cambios por defecto

    private static int counter = 0;

    private static JsonObject ch(String name, String desc, String icon, Object... kv) {
        JsonObject o = new JsonObject();
        o.addProperty("n", ++counter);
        o.addProperty("name", name);
        o.addProperty("description", desc);
        o.addProperty("icon", icon);
        JsonObject eff = new JsonObject();
        for (int i = 0; i < kv.length; i += 2) {
            String key = (String) kv[i];
            Object val = kv[i + 1];
            if (val instanceof Boolean b) eff.addProperty(key, b);
            else if (val instanceof Number num) eff.addProperty(key, num);
            else if (val instanceof String s) { // efecto de pocion "minecraft:weakness:0"
                int idx = s.lastIndexOf(':');
                JsonObject map = eff.has(key) ? eff.getAsJsonObject(key) : new JsonObject();
                map.addProperty(s.substring(0, idx), Integer.parseInt(s.substring(idx + 1)));
                eff.add(key, map);
            }
        }
        o.add("effects", eff);
        return o;
    }

    private static JsonObject defaults() {
        counter = 0;
        JsonObject r = new JsonObject();
        r.addProperty("_ayuda", "Los cambios se activan en orden (o aleatorio) cada min_minutos..max_minutos, "
                + "como maximo max_por_dia por dia real (zona_horaria). Los efectos se SUMAN. "
                + "Claves de efectos: mob_health, mob_damage, mob_speed, mob_follow (multiplicadores, 0.25 = +25%), "
                + "player_damage, fall_damage, fire_damage, knockback, armor (negativo = menos armadura), xp (negativo = menos XP), "
                + "player_hearts (corazones, negativo), tool_wear (desgaste extra), ore_loss, drop_loss, food_poison, extra_spawn (probabilidad 0-1), "
                + "lightning, curse (probabilidad por minuto), hunger_drain (agotamiento por segundo), water_damage (daño cada 2 s), "
                + "no_regen, no_sleep, sun_burn, mobs_fireproof, eternal_night, spider_poison, zombie_hunger, skeleton_wither, mob_fire (true/false), "
                + "player_effects y mob_effects ({\"minecraft:weakness\": 0} = efecto y nivel-1).");
        r.addProperty("min_minutos", 20);
        r.addProperty("max_minutos", 50);
        r.addProperty("max_por_dia", 10);
        r.addProperty("zona_horaria", "America/New_York");
        r.addProperty("orden_aleatorio", false);
        r.addProperty("solo_mobs_vanilla", true);
        r.addProperty("corazones_minimos", 3);

        JsonArray c = new JsonArray();
        // ---- Día 1
        c.add(ch("Despertar de los Oni", "Los monstruos tienen +25% de vida.", "minecraft:zombie_head", "mob_health", 0.25));
        c.add(ch("Garras Afiladas", "Los monstruos hacen +25% de daño.", "minecraft:iron_sword", "mob_damage", 0.25));
        c.add(ch("Piel de Papel", "Recibes +15% de daño de todo.", "minecraft:paper", "player_damage", 0.15));
        c.add(ch("Caída Mortal", "El daño por caída se duplica.", "minecraft:feather", "fall_damage", 1.0));
        c.add(ch("Veneno de Tsuchigumo", "Las arañas te envenenan al golpearte.", "minecraft:spider_eye", "spider_poison", true));
        c.add(ch("Hambre del Gaki", "Pierdes hambre más rápido.", "minecraft:rotten_flesh", "hunger_drain", 0.02));
        c.add(ch("Pasos Veloces", "Los monstruos son +10% más rápidos.", "minecraft:sugar", "mob_speed", 0.10));
        c.add(ch("Corazón Roto", "Pierdes 1 corazón máximo.", "minecraft:red_dye", "player_hearts", -1));
        c.add(ch("Ojos en la Oscuridad", "Los monstruos te detectan desde +50% de distancia.", "minecraft:ender_eye", "mob_follow", 0.5));
        c.add(ch("Herramientas Frágiles", "Tus herramientas se gastan el doble.", "minecraft:wooden_pickaxe", "tool_wear", 1));
        // ---- Día 2
        c.add(ch("Horda Creciente", "20% de probabilidad de que un monstruo aparezca acompañado.", "minecraft:zombie_spawn_egg", "extra_spawn", 0.2));
        c.add(ch("Mordida Hambrienta", "Los zombis te dan hambre al golpearte.", "minecraft:rotten_flesh", "zombie_hunger", true));
        c.add(ch("Armadura Oxidada", "Tu armadura protege 15% menos.", "minecraft:chainmail_chestplate", "armor", -0.15));
        c.add(ch("Comida Maldita", "15% de probabilidad de que la comida te envenene.", "minecraft:poisonous_potato", "food_poison", 0.15));
        c.add(ch("Fuerza Yōkai", "Los monstruos tienen Fuerza I.", "minecraft:blaze_powder", "mob_effects", "minecraft:strength:0"));
        c.add(ch("Vientos Huracanados", "Recibes +50% de empuje.", "minecraft:wind_charge", "knockback", 0.5));
        c.add(ch("Sangre Fría", "Los monstruos tienen +25% de vida.", "minecraft:skeleton_skull", "mob_health", 0.25));
        c.add(ch("Minas Malditas", "20% de probabilidad de que una mena no suelte nada.", "minecraft:iron_ore", "ore_loss", 0.2));
        c.add(ch("Flechas Marchitas", "Las flechas de esqueleto causan Wither.", "minecraft:tipped_arrow", "skeleton_wither", true));
        c.add(ch("Corazón Roto II", "Pierdes otro corazón máximo.", "minecraft:red_dye", "player_hearts", -1));
        // ---- Día 3
        c.add(ch("Sin Descanso", "Ya no puedes dormir.", "minecraft:red_bed", "no_sleep", true));
        c.add(ch("Llamas del Infierno", "El fuego y la lava hacen el doble de daño.", "minecraft:lava_bucket", "fire_damage", 1.0));
        c.add(ch("Monstruos Ignífugos", "Los monstruos ya no mueren con el sol.", "minecraft:magma_cream", "mobs_fireproof", true));
        c.add(ch("Garras Afiladas II", "Los monstruos hacen +25% de daño.", "minecraft:iron_sword", "mob_damage", 0.25));
        c.add(ch("Agua Ácida", "El agua te hace daño.", "minecraft:water_bucket", "water_damage", 1.0));
        c.add(ch("Debilidad del Alma", "Tienes Debilidad I permanente.", "minecraft:fermented_spider_eye", "player_effects", "minecraft:weakness:0"));
        c.add(ch("Sabiduría Perdida", "Ganas 50% menos experiencia.", "minecraft:experience_bottle", "xp", -0.5));
        c.add(ch("Horda Creciente II", "+20% de probabilidad de monstruos acompañados.", "minecraft:zombie_spawn_egg", "extra_spawn", 0.2));
        c.add(ch("Tormenta de Raijin", "Caen rayos cerca de ti al azar.", "minecraft:lightning_rod", "lightning", 0.05));
        c.add(ch("Piel de Papel II", "Recibes +15% de daño de todo.", "minecraft:paper", "player_damage", 0.15));
        // ---- Día 4
        c.add(ch("Velocidad Kitsune", "Los monstruos son +15% más rápidos.", "minecraft:rabbit_foot", "mob_speed", 0.15));
        c.add(ch("Golpes Ardientes", "Los monstruos te prenden fuego al golpearte.", "minecraft:fire_charge", "mob_fire", true));
        c.add(ch("Maldición del Tengu", "Al azar sufres ceguera, náusea u oscuridad.", "minecraft:black_dye", "curse", 0.1));
        c.add(ch("Corazón Roto III", "Pierdes otro corazón máximo.", "minecraft:red_dye", "player_hearts", -1));
        c.add(ch("Fatiga del Minero", "Tienes Fatiga de minería I permanente.", "minecraft:stone_pickaxe", "player_effects", "minecraft:mining_fatigue:0"));
        c.add(ch("Tierra Maldita", "15% de probabilidad de que un bloque no suelte nada.", "minecraft:dirt", "drop_loss", 0.15));
        c.add(ch("Resistencia Yōkai", "Los monstruos tienen Resistencia I.", "minecraft:shield", "mob_effects", "minecraft:resistance:0"));
        c.add(ch("Hambre del Gaki II", "Pierdes hambre todavía más rápido.", "minecraft:rotten_flesh", "hunger_drain", 0.02));
        c.add(ch("Sangre Fría II", "Los monstruos tienen +30% de vida.", "minecraft:skeleton_skull", "mob_health", 0.3));
        c.add(ch("Sin Regeneración", "Ya no regeneras vida con la comida.", "minecraft:golden_apple", "no_regen", true));
        // ---- Día 5
        c.add(ch("Herramientas Frágiles II", "Tus herramientas se gastan aún más.", "minecraft:wooden_pickaxe", "tool_wear", 1));
        c.add(ch("Garras Afiladas III", "Los monstruos hacen +30% de daño.", "minecraft:iron_sword", "mob_damage", 0.3));
        c.add(ch("Armadura Oxidada II", "Tu armadura protege otro 15% menos.", "minecraft:chainmail_chestplate", "armor", -0.15));
        c.add(ch("Horda Creciente III", "+20% de probabilidad de monstruos acompañados.", "minecraft:zombie_spawn_egg", "extra_spawn", 0.2));
        c.add(ch("Caída Mortal II", "El daño por caída aumenta otra vez.", "minecraft:feather", "fall_damage", 1.0));
        c.add(ch("Comida Maldita II", "+20% de probabilidad de comida envenenada.", "minecraft:poisonous_potato", "food_poison", 0.2));
        c.add(ch("Ojos del Oni", "Los monstruos te ven desde más lejos y son más rápidos.", "minecraft:ender_eye", "mob_follow", 0.5, "mob_speed", 0.05));
        c.add(ch("Piel de Papel III", "Recibes +20% de daño de todo.", "minecraft:paper", "player_damage", 0.2));
        c.add(ch("Tormenta de Raijin II", "Caen todavía más rayos.", "minecraft:lightning_rod", "lightning", 0.05));
        c.add(ch("Corazón Roto IV", "Pierdes otro corazón máximo.", "minecraft:red_dye", "player_hearts", -1));
        // ---- Día 6
        c.add(ch("Sol Maldito", "El sol te quema si no llevas casco.", "minecraft:sunflower", "sun_burn", true));
        c.add(ch("Fuerza Yōkai II", "Los monstruos tienen Fuerza II.", "minecraft:blaze_powder", "mob_effects", "minecraft:strength:1"));
        c.add(ch("Lentitud del Espíritu", "Tienes Lentitud I permanente.", "minecraft:cobweb", "player_effects", "minecraft:slowness:0"));
        c.add(ch("Sangre Fría III", "Los monstruos tienen +40% de vida.", "minecraft:skeleton_skull", "mob_health", 0.4));
        c.add(ch("Minas Malditas II", "+25% de probabilidad de menas vacías.", "minecraft:iron_ore", "ore_loss", 0.25));
        c.add(ch("Maldición del Tengu II", "Las maldiciones llegan más seguido.", "minecraft:black_dye", "curse", 0.15));
        c.add(ch("Velocidad Kitsune II", "Los monstruos son +15% más rápidos.", "minecraft:rabbit_foot", "mob_speed", 0.15));
        c.add(ch("Garras Afiladas IV", "Los monstruos hacen +40% de daño.", "minecraft:iron_sword", "mob_damage", 0.4));
        c.add(ch("Sabiduría Perdida II", "Ganas todavía menos experiencia.", "minecraft:experience_bottle", "xp", -0.3));
        c.add(ch("Hambre del Gaki III", "El hambre te consume.", "minecraft:rotten_flesh", "hunger_drain", 0.03));
        // ---- Día 7
        c.add(ch("Resistencia Yōkai II", "Los monstruos tienen Resistencia II.", "minecraft:shield", "mob_effects", "minecraft:resistance:1"));
        c.add(ch("Corazón Roto V", "Pierdes otro corazón máximo.", "minecraft:red_dye", "player_hearts", -1));
        c.add(ch("Horda Infinita", "+30% de probabilidad de monstruos acompañados.", "minecraft:zombie_spawn_egg", "extra_spawn", 0.3));
        c.add(ch("Piel de Papel IV", "Recibes +25% de daño de todo.", "minecraft:paper", "player_damage", 0.25));
        c.add(ch("Vientos Huracanados II", "Recibes todavía más empuje.", "minecraft:wind_charge", "knockback", 0.5));
        c.add(ch("Tierra Maldita II", "+15% de probabilidad de bloques vacíos.", "minecraft:dirt", "drop_loss", 0.15));
        c.add(ch("Armadura Oxidada III", "Tu armadura protege otro 20% menos.", "minecraft:chainmail_chestplate", "armor", -0.2));
        c.add(ch("Sangre Fría IV", "Los monstruos tienen +50% de vida.", "minecraft:wither_skeleton_skull", "mob_health", 0.5));
        c.add(ch("Garras Afiladas V", "Los monstruos hacen +50% de daño.", "minecraft:netherite_sword", "mob_damage", 0.5));
        c.add(ch("Noche Eterna", "El sol no vuelve a salir.", "minecraft:clock", "eternal_night", true));
        r.add("cambios", c);
        return r;
    }
}
