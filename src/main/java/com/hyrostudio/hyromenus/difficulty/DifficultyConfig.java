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

    /** Sube este numero cuando cambien los cambios por defecto: las configs viejas se regeneran. */
    private static final int VERSION = 6;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    public static int minMinutes = 20;
    public static int maxMinutes = 35;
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
            if (num(root, "version", 1) < VERSION) {
                // config antigua: se guarda una copia y se ponen los cambios nuevos (mas dificiles)
                Files.copy(file, file.resolveSibling("hyromenus-cambios.viejo.json"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                Files.writeString(file, GSON.toJson(defaults()), StandardCharsets.UTF_8);
                root = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
            }
            minMinutes = Math.max(1, num(root, "min_minutos", 20));
            maxMinutes = Math.max(minMinutes, num(root, "max_minutos", 35));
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
            else if (key.equals("mutacion")) eff.addProperty(key, (String) val);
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
        r.addProperty("version", VERSION);
        r.addProperty("min_minutos", 20);
        r.addProperty("max_minutos", 35);
        r.addProperty("max_por_dia", 10);
        r.addProperty("zona_horaria", "America/New_York");
        r.addProperty("orden_aleatorio", false);
        r.addProperty("solo_mobs_vanilla", true);
        r.addProperty("corazones_minimos", 3);

        JsonArray c = new JsonArray();
        // ---- Día 1
        c.add(ch("Despertar de los Oni", "Los monstruos tienen +50% de vida. Los zombis se transforman en Zombis Abisales (te ahogan 10 s) y las momias en Momias de Ceniza.", "minecraft:zombie_head", "mob_health", 0.5, "mutacion", "zombie,husk"));
        c.add(ch("Garras Afiladas", "Los monstruos hacen +40% de daño.", "minecraft:iron_sword", "mob_damage", 0.4));
        c.add(ch("Piel de Papel", "Recibes +25% de daño de todo.", "minecraft:paper", "player_damage", 0.25));
        c.add(ch("Caída Mortal", "El daño por caída se multiplica x2.5.", "minecraft:feather", "fall_damage", 1.5));
        c.add(ch("Veneno de Tsuchigumo", "Las arañas te envenenan y son más rápidas. Las arañas se transforman en Tsuchigumo (veneno fuerte y ceguera).", "minecraft:spider_eye", "spider_poison", true, "mob_speed", 0.05, "mutacion", "spider"));
        c.add(ch("Hambre del Gaki", "Pierdes hambre mucho más rápido.", "minecraft:rotten_flesh", "hunger_drain", 0.03));
        c.add(ch("Pasos Veloces", "Los monstruos son +15% más rápidos.", "minecraft:sugar", "mob_speed", 0.15));
        c.add(ch("Corazón Roto", "Pierdes 1 corazón máximo.", "minecraft:red_dye", "player_hearts", -1));
        c.add(ch("Ojos en la Oscuridad", "Los monstruos te detectan desde el doble de distancia.", "minecraft:ender_eye", "mob_follow", 1.0));
        c.add(ch("Herramientas Frágiles", "Tus herramientas se gastan el triple.", "minecraft:wooden_pickaxe", "tool_wear", 2));
        // ---- Día 2
        c.add(ch("Horda Creciente", "30% de probabilidad de que un monstruo aparezca acompañado.", "minecraft:zombie_spawn_egg", "extra_spawn", 0.3));
        c.add(ch("Mordida Hambrienta", "Los zombis te dan hambre y te prenden fuego. Los ahogados se vuelven Kappa (te ahogan) y los aldeanos zombi se vuelven Aldeanos Malditos.", "minecraft:rotten_flesh", "zombie_hunger", true, "mob_fire", true, "mutacion", "drowned,zombie_villager"));
        c.add(ch("Armadura Oxidada", "Tu armadura protege 20% menos.", "minecraft:chainmail_chestplate", "armor", -0.2));
        c.add(ch("Comida Maldita", "25% de probabilidad de que la comida te envenene.", "minecraft:poisonous_potato", "food_poison", 0.25));
        c.add(ch("Fuerza Yōkai", "Los monstruos tienen Fuerza I.", "minecraft:blaze_powder", "mob_effects", "minecraft:strength:0"));
        c.add(ch("Vientos Huracanados", "Recibes +75% de empuje.", "minecraft:wind_charge", "knockback", 0.75));
        c.add(ch("Sangre Fría", "Los monstruos tienen +50% de vida. Los esqueletos se transforman en Esqueletos Glaciales (te congelan).", "minecraft:skeleton_skull", "mob_health", 0.5, "mutacion", "skeleton,stray"));
        c.add(ch("Minas Malditas", "30% de probabilidad de que una mena no suelte nada.", "minecraft:iron_ore", "ore_loss", 0.3));
        c.add(ch("Flechas Marchitas", "Las flechas de esqueleto causan Wither.", "minecraft:tipped_arrow", "skeleton_wither", true, "mob_damage", 0.15));
        c.add(ch("Corazón Roto II", "Pierdes otro corazón máximo.", "minecraft:red_dye", "player_hearts", -1));
        // ---- Día 3
        c.add(ch("Sin Descanso", "Ya no puedes dormir.", "minecraft:red_bed", "no_sleep", true));
        c.add(ch("Llamas del Infierno", "El fuego y la lava hacen el triple de daño.", "minecraft:lava_bucket", "fire_damage", 2.0));
        c.add(ch("Monstruos Ignífugos", "Los monstruos ya no mueren con el sol. Los blazes se vuelven Blazes Solares y los cubos de magma, Magma Fundido.", "minecraft:magma_cream", "mobs_fireproof", true, "mutacion", "blaze,magma_cube"));
        c.add(ch("Garras Afiladas II", "Los monstruos hacen +40% de daño.", "minecraft:iron_sword", "mob_damage", 0.4));
        c.add(ch("Agua Ácida", "El agua te quema: 1 corazón cada 2 segundos.", "minecraft:water_bucket", "water_damage", 2.0));
        c.add(ch("Debilidad del Alma", "Tienes Debilidad I permanente.", "minecraft:fermented_spider_eye", "player_effects", "minecraft:weakness:0"));
        c.add(ch("Sabiduría Perdida", "Ganas 50% menos experiencia.", "minecraft:experience_bottle", "xp", -0.5));
        c.add(ch("Horda Creciente II", "+30% de probabilidad de monstruos acompañados.", "minecraft:zombie_spawn_egg", "extra_spawn", 0.3));
        c.add(ch("Tormenta de Raijin", "Caen rayos cerca de ti al azar. Los creepers se vuelven Radiactivos (nube tóxica al explotar).", "minecraft:lightning_rod", "lightning", 0.1, "mutacion", "creeper"));
        c.add(ch("Piel de Papel II", "Recibes +25% de daño de todo.", "minecraft:paper", "player_damage", 0.25));
        // ---- Día 4
        c.add(ch("Velocidad Kitsune", "Los monstruos son +20% más rápidos.", "minecraft:rabbit_foot", "mob_speed", 0.2));
        c.add(ch("Golpes Ardientes", "Los monstruos te prenden fuego y te hacen +20% de daño.", "minecraft:fire_charge", "mob_fire", true, "mob_damage", 0.2));
        c.add(ch("Maldición del Tengu", "Al azar sufres ceguera, náusea, oscuridad o lentitud. Los endermen se vuelven del Vacío (te teletransportan) y los phantoms, Pesadillas.", "minecraft:black_dye", "curse", 0.25, "mutacion", "enderman,phantom"));
        c.add(ch("Corazón Roto III", "Pierdes otro corazón máximo.", "minecraft:red_dye", "player_hearts", -1));
        c.add(ch("Fatiga del Minero", "Tienes Fatiga de minería I permanente.", "minecraft:stone_pickaxe", "player_effects", "minecraft:mining_fatigue:0"));
        c.add(ch("Tierra Maldita", "20% de probabilidad de que un bloque no suelte nada.", "minecraft:dirt", "drop_loss", 0.2));
        c.add(ch("Resistencia Yōkai", "Los monstruos tienen Resistencia I. Los saqueadores se vuelven Ronin Malditos y los vindicadores, Verdugos Oni.", "minecraft:shield", "mob_effects", "minecraft:resistance:0", "mutacion", "pillager,vindicator"));
        c.add(ch("Hambre del Gaki II", "El hambre te consume todavía más rápido.", "minecraft:rotten_flesh", "hunger_drain", 0.03));
        c.add(ch("Sangre Fría II", "Los monstruos tienen +60% de vida.", "minecraft:skeleton_skull", "mob_health", 0.6));
        c.add(ch("Sin Regeneración", "Ya no regeneras vida con la comida.", "minecraft:golden_apple", "no_regen", true));
        // ---- Día 5
        c.add(ch("Herramientas Frágiles II", "Tus herramientas se rompen muchísimo más rápido.", "minecraft:wooden_pickaxe", "tool_wear", 2));
        c.add(ch("Garras Afiladas III", "Los monstruos hacen +50% de daño.", "minecraft:iron_sword", "mob_damage", 0.5));
        c.add(ch("Armadura Oxidada II", "Tu armadura protege otro 20% menos.", "minecraft:chainmail_chestplate", "armor", -0.2));
        c.add(ch("Horda Creciente III", "+30% de probabilidad de monstruos acompañados.", "minecraft:zombie_spawn_egg", "extra_spawn", 0.3));
        c.add(ch("Caída Mortal II", "El daño por caída aumenta todavía más.", "minecraft:feather", "fall_damage", 1.5));
        c.add(ch("Comida Maldita II", "+30% de probabilidad de comida envenenada. Los slimes se vuelven Corrosivos (dañan tu armadura).", "minecraft:poisonous_potato", "food_poison", 0.3, "mutacion", "slime"));
        c.add(ch("Ojos del Oni", "Los monstruos te ven desde lejísimos y son más rápidos. Las arañas de cueva se vuelven Sombrías y las brujas, Yamauba (te hacen flotar).", "minecraft:ender_eye", "mob_follow", 1.0, "mob_speed", 0.1, "mutacion", "cave_spider,witch"));
        c.add(ch("Piel de Papel III", "Recibes +30% de daño de todo.", "minecraft:paper", "player_damage", 0.3));
        c.add(ch("Tormenta de Raijin II", "Caen muchos más rayos.", "minecraft:lightning_rod", "lightning", 0.15));
        c.add(ch("Corazón Roto IV", "Pierdes 2 corazones máximos.", "minecraft:red_dye", "player_hearts", -2));
        // ---- Día 6
        c.add(ch("Sol Maldito", "El sol te quema si no llevas casco.", "minecraft:sunflower", "sun_burn", true));
        c.add(ch("Fuerza Yōkai II", "Los monstruos tienen Fuerza II. Los piglins se transforman en Oni Infernales (te prenden fuego).", "minecraft:blaze_powder", "mob_effects", "minecraft:strength:1", "mutacion", "piglin,zombified_piglin,piglin_brute"));
        c.add(ch("Lentitud del Espíritu", "Tienes Lentitud I permanente.", "minecraft:cobweb", "player_effects", "minecraft:slowness:0"));
        c.add(ch("Sangre Fría III", "Los monstruos tienen +75% de vida.", "minecraft:skeleton_skull", "mob_health", 0.75));
        c.add(ch("Minas Malditas II", "+35% de probabilidad de menas vacías.", "minecraft:iron_ore", "ore_loss", 0.35));
        c.add(ch("Maldición del Tengu II", "Las maldiciones llegan mucho más seguido.", "minecraft:black_dye", "curse", 0.35));
        c.add(ch("Velocidad Kitsune II", "Los monstruos son +20% más rápidos.", "minecraft:rabbit_foot", "mob_speed", 0.2));
        c.add(ch("Garras Afiladas IV", "Los monstruos hacen +60% de daño.", "minecraft:iron_sword", "mob_damage", 0.6));
        c.add(ch("Sabiduría Perdida II", "Casi no ganas experiencia.", "minecraft:experience_bottle", "xp", -0.4));
        c.add(ch("Hambre del Gaki III", "El hambre te devora.", "minecraft:rotten_flesh", "hunger_drain", 0.05));
        // ---- Día 7
        c.add(ch("Resistencia Yōkai II", "Los monstruos tienen Resistencia II.", "minecraft:shield", "mob_effects", "minecraft:resistance:1"));
        c.add(ch("Corazón Roto V", "Pierdes 2 corazones máximos.", "minecraft:red_dye", "player_hearts", -2));
        c.add(ch("Horda Infinita", "Casi todos los monstruos aparecen en pareja.", "minecraft:zombie_spawn_egg", "extra_spawn", 0.4));
        c.add(ch("Piel de Papel IV", "Recibes +40% de daño de todo.", "minecraft:paper", "player_damage", 0.4));
        c.add(ch("Vientos Huracanados II", "Recibes el doble de empuje.", "minecraft:wind_charge", "knockback", 1.0));
        c.add(ch("Tierra Maldita II", "+25% de probabilidad de bloques vacíos.", "minecraft:dirt", "drop_loss", 0.25));
        c.add(ch("Armadura Oxidada III", "Tu armadura protege otro 25% menos.", "minecraft:chainmail_chestplate", "armor", -0.25));
        c.add(ch("Sangre Fría IV", "Los monstruos tienen el doble de vida.", "minecraft:wither_skeleton_skull", "mob_health", 1.0));
        c.add(ch("Garras Afiladas V", "Los monstruos hacen +75% de daño y tienen Fuerza III.", "minecraft:diamond_sword", "mob_damage", 0.75, "mob_effects", "minecraft:strength:2"));
        c.add(ch("Noche Eterna", "El sol no vuelve a salir.", "minecraft:clock", "eternal_night", true));
        // ---- 70 cambios BUENOS (salen 5 buenos y 5 malos al dia, alternados)
        c.add(bueno(ch("✦ Bendición de Amaterasu", "Prisa I para todos.", "minecraft:golden_pickaxe", "player_effects", "minecraft:haste:0")));
        c.add(bueno(ch("✦ Pies de Hermes", "Velocidad I para todos.", "minecraft:feather", "player_effects", "minecraft:speed:0")));
        c.add(bueno(ch("✦ Ojos de búho", "Visión nocturna para todos.", "minecraft:spider_eye", "player_effects", "minecraft:night_vision:0")));
        c.add(bueno(ch("✦ Suerte del gato dorado", "Suerte I: mejor botín al pescar y en cofres.", "minecraft:rabbit_foot", "player_effects", "minecraft:luck:0")));
        c.add(bueno(ch("✦ Saltos de grulla", "Salto mejorado I para todos.", "minecraft:slime_ball", "player_effects", "minecraft:jump_boost:0")));
        c.add(bueno(ch("✦ Piel de dragón", "Resistencia al fuego para todos.", "minecraft:magma_cream", "player_effects", "minecraft:fire_resistance:0")));
        c.add(bueno(ch("✦ Pulmones de kappa", "Respiración acuática para todos.", "minecraft:pufferfish", "player_effects", "minecraft:water_breathing:0")));
        c.add(bueno(ch("✦ Gracia del delfín", "Nadas mucho más rápido.", "minecraft:heart_of_the_sea", "player_effects", "minecraft:dolphins_grace:0")));
        c.add(bueno(ch("✦ Escudo del monje", "-15% de daño recibido.", "minecraft:shield", "player_damage", -0.15)));
        c.add(bueno(ch("✦ Caída de pluma", "-50% de daño por caída.", "minecraft:feather", "fall_damage", -0.5)));
        c.add(bueno(ch("✦ Llamas domadas", "-40% de daño por fuego.", "minecraft:blaze_powder", "fire_damage", -0.4)));
        c.add(bueno(ch("✦ Monstruos débiles", "Los monstruos tienen -20% de vida.", "minecraft:rotten_flesh", "mob_health", -0.2)));
        c.add(bueno(ch("✦ Garras romas", "Los monstruos hacen -20% de daño.", "minecraft:bone", "mob_damage", -0.2)));
        c.add(bueno(ch("✦ Monstruos lentos", "Los monstruos van un 15% más lentos.", "minecraft:cobweb", "mob_speed", -0.15)));
        c.add(bueno(ch("✦ Armadura bendita", "+20% de armadura para todos.", "minecraft:iron_chestplate", "armor", 0.2)));
        c.add(bueno(ch("✦ Corazón del samurái", "+1 corazón de vida máxima.", "minecraft:golden_apple", "player_hearts", 1)));
        c.add(bueno(ch("✦ Fuerza del oni amigo", "Fuerza I para todos.", "minecraft:iron_sword", "player_effects", "minecraft:strength:0")));
        c.add(bueno(ch("✦ Piel de piedra", "Resistencia I para todos.", "minecraft:stone", "player_effects", "minecraft:resistance:0")));
        c.add(bueno(ch("✦ Héroe de la aldea", "Los aldeanos te hacen descuentos.", "minecraft:emerald", "player_effects", "minecraft:hero_of_the_village:0")));
        c.add(bueno(ch("✦ Poder del conducto", "Respiras, ves y minas rápido bajo el agua.", "minecraft:conduit", "player_effects", "minecraft:conduit_power:0")));
        c.add(bueno(ch("✦ Viento del este", "Velocidad I y salto mejorado I.", "minecraft:phantom_membrane", "player_effects", "minecraft:speed:0", "player_effects", "minecraft:jump_boost:0")));
        c.add(bueno(ch("✦ Minero imperial", "Prisa I y visión nocturna.", "minecraft:iron_pickaxe", "player_effects", "minecraft:haste:0", "player_effects", "minecraft:night_vision:0")));
        c.add(bueno(ch("✦ Sangre de tortuga", "-10% de daño recibido y +10% de armadura.", "minecraft:turtle_helmet", "player_damage", -0.1, "armor", 0.1)));
        c.add(bueno(ch("✦ Sol de la mañana", "Los monstruos tienen -10% de vida y hacen -10% de daño.", "minecraft:sunflower", "mob_health", -0.1, "mob_damage", -0.1)));
        c.add(bueno(ch("✦ Bendición del bambú", "+1 corazón y -25% de daño por caída.", "minecraft:bamboo", "player_hearts", 1, "fall_damage", -0.25)));
        c.add(bueno(ch("✦ Paz del jardín zen", "Los monstruos van más lentos y pegan menos.", "minecraft:cherry_sapling", "mob_speed", -0.1, "mob_damage", -0.1)));
        c.add(bueno(ch("✦ Abrazo del fénix", "Resistencia al fuego y -20% de daño por fuego.", "minecraft:fire_charge", "player_effects", "minecraft:fire_resistance:0", "fire_damage", -0.2)));
        c.add(bueno(ch("✦ Guerrero del alba", "Fuerza I y +10% de armadura.", "minecraft:golden_sword", "player_effects", "minecraft:strength:0", "armor", 0.1)));
        c.add(bueno(ch("✦ Escamas de ryū", "+15% de armadura y resistencia al fuego.", "minecraft:turtle_scute", "armor", 0.15, "player_effects", "minecraft:fire_resistance:0")));
        c.add(bueno(ch("✦ Hijo del mar", "Respiración acuática y gracia del delfín.", "minecraft:nautilus_shell", "player_effects", "minecraft:water_breathing:0", "player_effects", "minecraft:dolphins_grace:0")));
        c.add(bueno(ch("✦ Luz de la luna llena", "Prisa I. -10% de daño recibido.", "minecraft:golden_pickaxe", "player_effects", "minecraft:haste:0", "player_damage", -0.1)));
        c.add(bueno(ch("✦ Té del maestro", "Velocidad I. +10% de armadura.", "minecraft:sugar", "player_effects", "minecraft:speed:0", "armor", 0.1)));
        c.add(bueno(ch("✦ Incienso sagrado", "Visión nocturna. +1 corazón de vida máxima.", "minecraft:golden_carrot", "player_effects", "minecraft:night_vision:0", "player_hearts", 1)));
        c.add(bueno(ch("✦ Amuleto omamori", "Suerte I. Monstruos pegan -10%.", "minecraft:rabbit_foot", "player_effects", "minecraft:luck:0", "mob_damage", -0.1)));
        c.add(bueno(ch("✦ Campanas del templo", "Salto mejorado I. Monstruos -10% más lentos.", "minecraft:slime_ball", "player_effects", "minecraft:jump_boost:0", "mob_speed", -0.1)));
        c.add(bueno(ch("✦ Lluvia de pétalos", "Resistencia I. Monstruos con -10% de vida.", "minecraft:iron_ingot", "player_effects", "minecraft:resistance:0", "mob_health", -0.1)));
        c.add(bueno(ch("✦ Espíritu del zorro", "Fuerza I. -30% de daño por caída.", "minecraft:blaze_rod", "player_effects", "minecraft:strength:0", "fall_damage", -0.3)));
        c.add(bueno(ch("✦ Canto de la grulla", "Resistencia al fuego. -10% de daño recibido.", "minecraft:magma_cream", "player_effects", "minecraft:fire_resistance:0", "player_damage", -0.1)));
        c.add(bueno(ch("✦ Sake bendito", "Respiración acuática. +10% de armadura.", "minecraft:pufferfish", "player_effects", "minecraft:water_breathing:0", "armor", 0.1)));
        c.add(bueno(ch("✦ Linterna de papel", "Héroe de la aldea. +1 corazón de vida máxima.", "minecraft:emerald", "player_effects", "minecraft:hero_of_the_village:0", "player_hearts", 1)));
        c.add(bueno(ch("✦ Rocío de la montaña", "Prisa I. Monstruos pegan -10%.", "minecraft:golden_pickaxe", "player_effects", "minecraft:haste:0", "mob_damage", -0.1)));
        c.add(bueno(ch("✦ Brisa de cerezos", "Velocidad I. Monstruos -10% más lentos.", "minecraft:sugar", "player_effects", "minecraft:speed:0", "mob_speed", -0.1)));
        c.add(bueno(ch("✦ Tambores taiko", "Visión nocturna. Monstruos con -10% de vida.", "minecraft:golden_carrot", "player_effects", "minecraft:night_vision:0", "mob_health", -0.1)));
        c.add(bueno(ch("✦ Sello del emperador", "Suerte I. -30% de daño por caída.", "minecraft:rabbit_foot", "player_effects", "minecraft:luck:0", "fall_damage", -0.3)));
        c.add(bueno(ch("✦ Kimono de seda", "Salto mejorado I. -10% de daño recibido.", "minecraft:slime_ball", "player_effects", "minecraft:jump_boost:0", "player_damage", -0.1)));
        c.add(bueno(ch("✦ Arroz de la cosecha", "Resistencia I. +10% de armadura.", "minecraft:iron_ingot", "player_effects", "minecraft:resistance:0", "armor", 0.1)));
        c.add(bueno(ch("✦ Agua del manantial", "Fuerza I. +1 corazón de vida máxima.", "minecraft:blaze_rod", "player_effects", "minecraft:strength:0", "player_hearts", 1)));
        c.add(bueno(ch("✦ Danza del león", "Resistencia al fuego. Monstruos pegan -10%.", "minecraft:magma_cream", "player_effects", "minecraft:fire_resistance:0", "mob_damage", -0.1)));
        c.add(bueno(ch("✦ Pluma del tengu", "Respiración acuática. Monstruos -10% más lentos.", "minecraft:pufferfish", "player_effects", "minecraft:water_breathing:0", "mob_speed", -0.1)));
        c.add(bueno(ch("✦ Flor de loto", "Héroe de la aldea. Monstruos con -10% de vida.", "minecraft:emerald", "player_effects", "minecraft:hero_of_the_village:0", "mob_health", -0.1)));
        c.add(bueno(ch("✦ Fuego del farol", "Prisa I. -30% de daño por caída.", "minecraft:golden_pickaxe", "player_effects", "minecraft:haste:0", "fall_damage", -0.3)));
        c.add(bueno(ch("✦ Abanico del viento", "Velocidad I. -10% de daño recibido.", "minecraft:sugar", "player_effects", "minecraft:speed:0", "player_damage", -0.1)));
        c.add(bueno(ch("✦ Perla del dragón", "Visión nocturna. +10% de armadura.", "minecraft:golden_carrot", "player_effects", "minecraft:night_vision:0", "armor", 0.1)));
        c.add(bueno(ch("✦ Katana pulida", "Suerte I. +1 corazón de vida máxima.", "minecraft:rabbit_foot", "player_effects", "minecraft:luck:0", "player_hearts", 1)));
        c.add(bueno(ch("✦ Raíz de jengibre", "Salto mejorado I. Monstruos pegan -10%.", "minecraft:slime_ball", "player_effects", "minecraft:jump_boost:0", "mob_damage", -0.1)));
        c.add(bueno(ch("✦ Luciérnagas del río", "Resistencia I. Monstruos -10% más lentos.", "minecraft:iron_ingot", "player_effects", "minecraft:resistance:0", "mob_speed", -0.1)));
        c.add(bueno(ch("✦ Escudo de bambú", "Fuerza I. Monstruos con -10% de vida.", "minecraft:blaze_rod", "player_effects", "minecraft:strength:0", "mob_health", -0.1)));
        c.add(bueno(ch("✦ Arco del cazador", "Resistencia al fuego. -30% de daño por caída.", "minecraft:magma_cream", "player_effects", "minecraft:fire_resistance:0", "fall_damage", -0.3)));
        c.add(bueno(ch("✦ Huella del monje", "Respiración acuática. -10% de daño recibido.", "minecraft:pufferfish", "player_effects", "minecraft:water_breathing:0", "player_damage", -0.1)));
        c.add(bueno(ch("✦ Estrella fugaz", "Héroe de la aldea. +10% de armadura.", "minecraft:emerald", "player_effects", "minecraft:hero_of_the_village:0", "armor", 0.1)));
        c.add(bueno(ch("✦ Jardín de piedras", "Prisa I. +1 corazón de vida máxima.", "minecraft:golden_pickaxe", "player_effects", "minecraft:haste:0", "player_hearts", 1)));
        c.add(bueno(ch("✦ Puente rojo", "Velocidad I. Monstruos pegan -10%.", "minecraft:sugar", "player_effects", "minecraft:speed:0", "mob_damage", -0.1)));
        c.add(bueno(ch("✦ Niebla del valle", "Visión nocturna. Monstruos -10% más lentos.", "minecraft:golden_carrot", "player_effects", "minecraft:night_vision:0", "mob_speed", -0.1)));
        c.add(bueno(ch("✦ Koi dorado", "Suerte I. Monstruos con -10% de vida.", "minecraft:rabbit_foot", "player_effects", "minecraft:luck:0", "mob_health", -0.1)));
        c.add(bueno(ch("✦ Origami mágico", "Salto mejorado I. -30% de daño por caída.", "minecraft:slime_ball", "player_effects", "minecraft:jump_boost:0", "fall_damage", -0.3)));
        c.add(bueno(ch("✦ Pergamino antiguo", "Resistencia I. -10% de daño recibido.", "minecraft:iron_ingot", "player_effects", "minecraft:resistance:0", "player_damage", -0.1)));
        c.add(bueno(ch("✦ Té de jazmín", "Fuerza I. +10% de armadura.", "minecraft:blaze_rod", "player_effects", "minecraft:strength:0", "armor", 0.1)));
        c.add(bueno(ch("✦ Montaña sagrada", "Resistencia al fuego. +1 corazón de vida máxima.", "minecraft:magma_cream", "player_effects", "minecraft:fire_resistance:0", "player_hearts", 1)));
        c.add(bueno(ch("✦ Faro del puerto", "Respiración acuática. Monstruos pegan -10%.", "minecraft:pufferfish", "player_effects", "minecraft:water_breathing:0", "mob_damage", -0.1)));
        c.add(bueno(ch("✦ Último amanecer", "Héroe de la aldea. Monstruos -10% más lentos.", "minecraft:emerald", "player_effects", "minecraft:hero_of_the_village:0", "mob_speed", -0.1)));
        r.add("cambios", c);
        return r;
    }

    private static JsonObject bueno(JsonObject o) {
        o.addProperty("bueno", true);
        return o;
    }

    public static boolean esBueno(JsonObject o) {
        return o.has("bueno") && o.get("bueno").getAsBoolean();
    }
}
