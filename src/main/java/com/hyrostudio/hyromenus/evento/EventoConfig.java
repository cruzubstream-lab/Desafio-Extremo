package com.hyrostudio.hyromenus.evento;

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

/**
 * config/hyromenus-evento.json: calendario de 7 dias, misiones globales (70), PvP aleatorio, vidas y desbloqueos por dia.
 * Todo editable desde el juego por los OP (menus) o a mano + /evento recargar.
 */
public final class EventoConfig {
    private EventoConfig() {}

    static final int VERSION = 7;

    /** Armas, armaduras y herramientas de netherita bloqueadas (dia 99 = nunca). Los lingotes si se pueden usar para otras cosas. */
    static final String[] LIBRES = {"ancient_debris", "netherite_scrap", "netherite_ingot", "netherite_block",
            "netherite_upgrade_smithing_template", "lodestone"};
    static final String[][] NETHERITA = {
            {"netherite_sword", "Espada de netherita"}, {"netherite_axe", "Hacha de netherita"},
            {"netherite_pickaxe", "Pico de netherita"}, {"netherite_shovel", "Pala de netherita"},
            {"netherite_hoe", "Azada de netherita"}, {"netherite_helmet", "Casco de netherita"},
            {"netherite_chestplate", "Pechera de netherita"}, {"netherite_leggings", "Grebas de netherita"},
            {"netherite_boots", "Botas de netherita"}};
    static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static JsonObject root = new JsonObject();

    public static Path path() {
        return FMLPaths.CONFIGDIR.get().resolve("hyromenus-evento.json");
    }

    public static synchronized String cargar() {
        try {
            Path f = path();
            if (!Files.exists(f)) {
                Files.createDirectories(f.getParent());
                Files.writeString(f, GSON.toJson(defaults()), StandardCharsets.UTF_8);
            }
            root = JsonParser.parseString(Files.readString(f, StandardCharsets.UTF_8)).getAsJsonObject();
            if (!root.has("version") || root.get("version").getAsInt() < VERSION) {   // misiones globales mas dificiles
                root.add("misiones_globales", defaults().getAsJsonArray("misiones_globales"));
                root.add("dias", defaults().getAsJsonArray("dias"));
                JsonArray bl = root.has("desbloqueos") ? root.getAsJsonArray("desbloqueos") : new JsonArray();
                java.util.Set<String> ya = new java.util.HashSet<>();
                for (var e : bl) ya.add(e.getAsJsonObject().get("id").getAsString());
                for (int i = bl.size() - 1; i >= 0; i--) {
                    String id = bl.get(i).getAsJsonObject().get("id").getAsString();
                    for (String l : LIBRES) if (id.equals("minecraft:" + l)) bl.remove(i);
                }
                for (String[] n : NETHERITA) if (!ya.contains("minecraft:" + n[0])) bl.add(desb("item", "minecraft:" + n[0], 99, n[1]));
                root.add("desbloqueos", bl);
                // sesiones de 6 horas (de 5 pm a 11 pm)
                root.addProperty("horas_sesion", 6);
                for (String k : new String[]{"pvp_min_activo", "pvp_max_activo", "pvp_min_apagado", "pvp_max_apagado"})
                    root.add(k, defaults().get(k));
                root.addProperty("version", VERSION);
                Files.writeString(f, GSON.toJson(root), StandardCharsets.UTF_8);
            }
            if (!root.has("premios_xp_v1")) {   // premios de las globales en niveles de experiencia
                for (var e : root.getAsJsonArray("misiones_globales")) {
                    JsonObject m = e.getAsJsonObject();
                    int dia = m.has("dia") ? m.get("dia").getAsInt() : 1;
                    m.add("rewards", com.hyrostudio.hyromenus.MenuConfig.premioXp(3 + (dia + 1) / 2));
                }
                root.addProperty("premios_xp_v1", true);
                Files.writeString(f, GSON.toJson(root), StandardCharsets.UTF_8);
            }
            if (!root.has("globales_v8")) {   // +5 min a todas y la del dragon del dia 3 (60 min)
                JsonArray gs = root.getAsJsonArray("misiones_globales");
                int pos = -1;
                for (int i = 0; i < gs.size(); i++) {
                    JsonObject m = gs.get(i).getAsJsonObject();
                    if (!m.has("type") || !"etiqueta".equals(m.get("type").getAsString()))
                        m.addProperty("minutos", (m.has("minutos") ? m.get("minutos").getAsInt() : 15) + 5);
                    if (pos < 0 && m.has("dia") && m.get("dia").getAsInt() == 3) pos = i;
                }
                JsonArray nuevo = new JsonArray();
                for (int i = 0; i < gs.size(); i++) {
                    if (i == pos) nuevo.add(misionDragon());
                    nuevo.add(gs.get(i));
                }
                if (pos < 0) nuevo.add(misionDragon());
                root.add("misiones_globales", nuevo);
                root.addProperty("globales_v8", true);
                Files.writeString(f, GSON.toJson(root), StandardCharsets.UTF_8);
            }
            if (!root.has("globales_v9")) {   // global del dia 3 para recuperar 1 vida dorada (35 min)
                JsonArray gs = root.getAsJsonArray("misiones_globales");
                int pos = -1;
                for (int i = 0; i < gs.size(); i++) {
                    if (gs.get(i).getAsJsonObject().has("id") && "g3_dragon_nivel3".equals(gs.get(i).getAsJsonObject().get("id").getAsString())) pos = i;
                }
                JsonArray nuevo = new JsonArray();
                for (int i = 0; i < gs.size(); i++) {
                    nuevo.add(gs.get(i));
                    if (i == pos) nuevo.add(misionCorazon());
                }
                if (pos < 0) nuevo.add(misionCorazon());
                root.add("misiones_globales", nuevo);
                root.addProperty("globales_v9", true);
                Files.writeString(f, GSON.toJson(root), StandardCharsets.UTF_8);
            }
            return globales().size() + " misiones globales y " + desbloqueos().size() + " desbloqueos cargados.";
        } catch (Exception e) {
            HyroMenus.LOGGER.error("[Evento] error en hyromenus-evento.json", e);
            return "Error en hyromenus-evento.json: " + e.getMessage();
        }
    }

    public static synchronized void guardar() {
        try {
            Files.writeString(path(), GSON.toJson(root), StandardCharsets.UTF_8);
        } catch (Exception e) {
            HyroMenus.LOGGER.error("[Evento] no se pudo guardar", e);
        }
    }

    public static JsonArray globales() { return arr("misiones_globales"); }
    public static JsonArray desbloqueos() { return arr("desbloqueos"); }
    public static JsonArray dias() { return arr("dias"); }

    private static JsonArray arr(String k) {
        if (!root.has(k) || !root.get(k).isJsonArray()) root.add(k, new JsonArray());
        return root.getAsJsonArray(k);
    }

    public static int num(String k, int def) {
        try { return root.has(k) ? root.get(k).getAsInt() : def; } catch (Exception e) { return def; }
    }

    public static JsonObject dia(int n) {
        for (JsonElement e : dias()) {
            JsonObject o = e.getAsJsonObject();
            if (o.has("dia") && o.get("dia").getAsInt() == n) return o;
        }
        return new JsonObject();
    }

    // ================================================================== valores por defecto

    private static JsonObject st(String item, int n) {
        JsonObject o = new JsonObject();
        o.addProperty("item", item);
        o.addProperty("count", n);
        return o;
    }

    /** Mision global del dia 3: adoptar un dragon y evolucionarlo a nivel 3 en 60 minutos. */
    static JsonObject misionDragon() {
        JsonObject o = new JsonObject();
        o.addProperty("id", "g3_dragon_nivel3");
        o.addProperty("name", "¡Adopta a tu dragón y evoluciónalo hasta el nivel 3!");
        o.addProperty("texto", "Adopta un dragón y súbelo a nivel 3");
        o.addProperty("type", "etiqueta");
        o.addProperty("target", "dragon_nivel3");
        o.addProperty("amount", 1);
        o.addProperty("icon", "desafionaves:huevo_dragon");
        o.addProperty("dia", 3);
        o.addProperty("minutos", 60);
        o.addProperty("corazon", true);
        o.add("rewards", com.hyrostudio.hyromenus.MenuConfig.premioXp(8));
        return o;
    }

    /** Mision global del dia 3: recuperar 1 vida dorada (minimo 30 min para hacerla). */
    static JsonObject misionCorazon() {
        JsonObject o = new JsonObject();
        o.addProperty("id", "g3_corazon_dorado");
        o.addProperty("name", "❤ ¡Recupera 1 corazón dorado!");
        o.addProperty("texto", "Entrega 8 bloques de oro al Guía de misiones");
        o.addProperty("type", "collect");
        o.addProperty("target", "minecraft:gold_block");
        o.addProperty("amount", 8);
        o.addProperty("icon", "minecraft:totem_of_undying");
        o.addProperty("dia", 3);
        o.addProperty("minutos", 35);
        o.addProperty("corazon", false);
        o.add("rewards", com.hyrostudio.hyromenus.MenuConfig.premioVida(1, 3));
        return o;
    }

    private static JsonObject global(int dia, String nombre, String tipo, String objetivo, int cantidad, String icono, JsonObject... premios) {
        JsonObject o = new JsonObject();
        o.addProperty("id", "g" + dia + "_" + nombre.toLowerCase().replaceAll("[^a-z0-9]+", "_"));
        o.addProperty("name", nombre);
        o.addProperty("type", tipo);
        o.addProperty("target", objetivo);
        o.addProperty("amount", cantidad);
        o.addProperty("icon", icono);
        o.addProperty("dia", dia);
        o.addProperty("minutos", 20);
        o.addProperty("corazon", true);
        JsonArray r = new JsonArray();
        for (JsonObject p : premios) r.add(p);
        o.add("rewards", r);
        return o;
    }

    private static JsonObject desb(String tipo, String id, int dia, String nombre) {
        JsonObject o = new JsonObject();
        o.addProperty("tipo", tipo);
        o.addProperty("id", id);
        o.addProperty("dia", dia);
        o.addProperty("nombre", nombre);
        return o;
    }

    private static JsonObject diaInfo(int n, String titulo, String icono, String subtitulo, String mensaje) {
        JsonObject o = new JsonObject();
        o.addProperty("subtitulo", subtitulo);
        o.addProperty("mensaje", mensaje);
        o.addProperty("dia", n);
        o.addProperty("titulo", titulo);
        o.addProperty("icono", icono);
        return o;
    }

    static JsonObject defaults() {
        JsonObject r = new JsonObject();
        r.addProperty("_ayuda", "Calendario de 7 días. Al activar un día (menú /calendario → Panel de staff) empiezan solas sus misiones "
                + "globales, el PvP aleatorio y los 10 cambios de dificultad, calculado para sesiones de 'horas_sesion' horas. "
                + "Misión global fallada = -1 corazón. Morir = recuperas los corazones pero pierdes 1 vida dorada (3 en total). "
                + "Desbloqueos: tipo dimension/item, se abren solos al llegar a su 'dia' (99 = nunca).");
        r.addProperty("version", VERSION);
        r.addProperty("horas_sesion", 6);
        r.addProperty("vidas", 3);
        r.addProperty("globales_por_dia", 10);
        r.addProperty("pvp_min_activo", 5);
        r.addProperty("pvp_max_activo", 18);
        r.addProperty("pvp_min_apagado", 15);
        r.addProperty("pvp_max_apagado", 40);

        JsonArray d = new JsonArray();
        d.add(diaInfo(1, "El despertar", "minecraft:oak_log", "La aventura del Desafío Extremo ha comenzado",
                "¡Bienvenidos al Desafío Extremo! Durante 7 días la antigua leyenda del fin del mundo pondrá a prueba a todos. "
                        + "Cuida tus 3 vidas doradas, cumple las misiones y sobrevive. Que comience la aventura."));
        d.add(diaInfo(2, "La forja", "minecraft:iron_pickaxe", "El hierro decidirá quién sobrevive",
                "Las montañas rugen y los kami exigen acero. Quien no forje sus armas hoy, no verá el próximo amanecer."));
        d.add(diaInfo(3, "La armadura", "minecraft:diamond_chestplate", "Los oni despiertan bajo tierra",
                "Las profundidades tiemblan. Solo los guerreros con armadura resistirán lo que se avecina."));
        d.add(diaInfo(4, "Viaje a Venus", "desafionaves:nave_grande", "Las estrellas se abren ante ustedes",
                "Una puerta hacia el cielo se ha abierto. Venus espera a los valientes... y castiga a los descuidados."));
        d.add(diaInfo(5, "Las puertas del infierno", "minecraft:netherrack", "El fuego del inframundo os llama",
                "El Nether ha despertado. Las llamas devoran a los débiles; solo los más fuertes volverán."));
        d.add(diaInfo(6, "La caza de los oni", "minecraft:ender_eye", "Los demonios caminan entre ustedes",
                "Los oni ya no se esconden. Cazad o sed cazados: hoy no hay lugar seguro."));
        d.add(diaInfo(7, "El juicio final", "minecraft:diamond_sword", "Solo una leyenda quedará en pie",
                "Ha llegado el último día. Todo lo vivido os ha traído hasta aquí. Que la leyenda decida vuestro destino."));
        r.add("dias", d);

        JsonArray b = new JsonArray();
        b.add(desb("dimension", "desafionaves:venus", 4, "Venus"));
        b.add(desb("dimension", "minecraft:the_nether", 5, "El Nether"));
        b.add(desb("dimension", "minecraft:the_end", 99, "El End"));
        b.add(desb("item", "desafionaves:nave_pequena", 4, "Nave pequeña"));
        b.add(desb("item", "desafionaves:nave_mediana", 4, "Nave mediana"));
        b.add(desb("item", "desafionaves:nave_grande", 4, "Nave grande"));
        b.add(desb("item", "desafionaves:plataforma", 4, "Plataforma de despegue"));
        b.add(desb("item", "desafionaves:combustible", 4, "Bidón de combustible"));
        for (String[] n : NETHERITA) b.add(desb("item", "minecraft:" + n[0], 99, n[1]));
        r.add("desbloqueos", b);

        JsonArray g = new JsonArray();
        String D = "minecraft:";
        // ---- Dia 1
        g.add(global(1, "Leñadores del alba", "mine", D + "oak_log", 96, D + "oak_log", st(D + "bread", 8)));
        g.add(global(1, "Primeras herramientas", "craft", D + "iron_pickaxe", 4, D + "iron_pickaxe", st(D + "iron_ingot", 3)));
        g.add(global(1, "Cazadores de zombis", "kill", D + "zombie", 15, D + "rotten_flesh", st(D + "cooked_beef", 6)));
        g.add(global(1, "Carbón para la noche", "mine", D + "coal_ore", 36, D + "coal", st(D + "torch", 32)));
        g.add(global(1, "Trigo para el pueblo", "collect", D + "wheat", 48, D + "wheat", st(D + "bread", 10)));
        g.add(global(1, "Huesos malditos", "kill", D + "skeleton", 18, D + "bone", st(D + "arrow", 24)));
        g.add(global(1, "Refugio de piedra", "mine", D + "stone", 192, D + "cobblestone", st(D + "iron_ingot", 4)));
        g.add(global(1, "Lana del templo", "collect", D + "white_wool", 24, D + "white_wool", st(D + "white_bed", 1)));
        g.add(global(1, "Arañas en la oscuridad", "kill", D + "spider", 18, D + "string", st(D + "bow", 1)));
        g.add(global(1, "El primer horno", "craft", D + "blast_furnace", 4, D + "blast_furnace", st(D + "coal", 16)));
        // ---- Dia 2
        g.add(global(2, "Hierro del dragón", "mine", D + "iron_ore", 48, D + "raw_iron", st(D + "iron_ingot", 8)));
        g.add(global(2, "Escudos de guerra", "craft", D + "shield", 6, D + "shield", st(D + "golden_apple", 1)));
        g.add(global(2, "Creepers silenciosos", "kill", D + "creeper", 15, D + "gunpowder", st(D + "tnt", 2)));
        g.add(global(2, "Cuero de los antiguos", "collect", D + "leather", 30, D + "leather", st(D + "saddle", 1)));
        g.add(global(2, "Mineros del cobre", "mine", D + "copper_ore", 60, D + "raw_copper", st(D + "lantern", 4)));
        g.add(global(2, "Brujas del pantano", "kill", D + "witch", 4, D + "glass_bottle", st(D + "potion", 2)));
        g.add(global(2, "Flechas sagradas", "craft", D + "arrow", 192, D + "arrow", st(D + "crossbow", 1)));
        g.add(global(2, "Oro de los kami", "mine", D + "gold_ore", 30, D + "raw_gold", st(D + "golden_carrot", 8)));
        g.add(global(2, "Zombis ahogados", "kill", D + "drowned", 12, D + "trident", st(D + "experience_bottle", 8)));
        g.add(global(2, "Pescadores de Kappa", "collect", D + "cod", 36, D + "cod", st(D + "fishing_rod", 1)));
        // ---- Dia 3
        g.add(global(3, "Diamantes del Oni", "mine", D + "deepslate_diamond_ore", 8, D + "diamond", st(D + "diamond", 2)));
        g.add(global(3, "Armadura del samurái", "craft", D + "diamond_chestplate", 2, D + "diamond_chestplate", st(D + "iron_helmet", 1)));
        g.add(global(3, "Endermen errantes", "kill", D + "enderman", 6, D + "ender_pearl", st(D + "ender_pearl", 2)));
        g.add(global(3, "Lapislázuli místico", "mine", D + "lapis_ore", 24, D + "lapis_lazuli", st(D + "enchanting_table", 1)));
        g.add(global(3, "Ofrenda de manzanas", "collect", D + "apple", 18, D + "apple", st(D + "golden_apple", 2)));
        g.add(global(3, "Asalto de saqueadores", "kill", D + "pillager", 6, D + "crossbow", st(D + "emerald", 6)));
        g.add(global(3, "Libros prohibidos", "craft", D + "bookshelf", 12, D + "bookshelf", st(D + "experience_bottle", 12)));
        g.add(global(3, "Redstone del templo", "mine", D + "redstone_ore", 30, D + "redstone", st(D + "redstone_block", 2)));
        g.add(global(3, "Cazadores de slimes", "kill", D + "slime", 18, D + "slime_ball", st(D + "lead", 2)));
        g.add(global(3, "Escaleras al cielo", "craft", D + "anvil", 4, D + "anvil", st(D + "iron_ingot", 6)));
        // ---- Dia 4 (Venus)
        g.add(global(4, "Rumbo a Venus", "craft", "desafionaves:combustible", 12, "desafionaves:combustible", st("desafionaves:combustible", 2)));
        g.add(global(4, "Venusita brillante", "mine", "desafionaves:mena_venusita", 18, "desafionaves:venusita", st(D + "diamond", 3)));
        g.add(global(4, "Escorpiones de azufre", "kill", "desafionaves:escorpion_azufre", 15, "desafionaves:huevo_escorpion", st("desafionaves:venusita", 4)));
        g.add(global(4, "Medusas del cielo naranja", "kill", "desafionaves:medusa_acida", 6, "desafionaves:huevo_medusa", st("desafionaves:pistola_plasma", 1)));
        g.add(global(4, "Frutas de fuego", "collect", "desafionaves:fruta_ignea", 18, "desafionaves:fruta_ignea", st(D + "golden_apple", 2)));
        g.add(global(4, "Madera de otro mundo", "mine", "desafionaves:tronco_venus", 72, "desafionaves:tronco_venus", st("desafionaves:lampara_venus", 4)));
        g.add(global(4, "Traje completo", "craft", "desafionaves:casco_espacial", 2, "desafionaves:casco_espacial", st("desafionaves:venusita", 6)));
        g.add(global(4, "Plataformas de lanzamiento", "craft", "desafionaves:plataforma", 24, "desafionaves:plataforma", st(D + "iron_block", 2)));
        g.add(global(4, "Zombis del desierto", "kill", D + "husk", 24, D + "sand", st(D + "experience_bottle", 10)));
        g.add(global(4, "Esmeraldas del mercader", "collect", D + "emerald", 30, D + "emerald", st(D + "diamond", 2)));
        // ---- Dia 5 (Nether)
        g.add(global(5, "Puerta al infierno", "mine", D + "obsidian", 30, D + "obsidian", st(D + "flint_and_steel", 1)));
        g.add(global(5, "Varas de blaze", "kill", D + "blaze", 8, D + "blaze_rod", st(D + "blaze_rod", 3)));
        g.add(global(5, "Cuarzo del Nether", "mine", D + "nether_quartz_ore", 72, D + "quartz", st(D + "experience_bottle", 12)));
        g.add(global(5, "Lágrimas de ghast", "collect", D + "ghast_tear", 4, D + "ghast_tear", st(D + "golden_apple", 3)));
        g.add(global(5, "Esqueletos marchitos", "kill", D + "wither_skeleton", 6, D + "wither_skeleton_skull", st(D + "diamond", 4)));
        g.add(global(5, "Verrugas malditas", "collect", D + "nether_wart", 48, D + "nether_wart", st(D + "brewing_stand", 1)));
        g.add(global(5, "Piglins hostiles", "kill", D + "piglin", 18, D + "gold_ingot", st(D + "gold_block", 2)));
        g.add(global(5, "Pociones de guerra", "craft", D + "brewing_stand", 4, D + "brewing_stand", st(D + "blaze_powder", 8)));
        g.add(global(5, "Hongos carmesí", "mine", D + "crimson_stem", 72, D + "crimson_stem", st(D + "shroomlight", 6)));
        g.add(global(5, "Cubos de magma", "kill", D + "magma_cube", 18, D + "magma_cream", st(D + "fire_charge", 8)));
        // ---- Dia 6
        g.add(global(6, "Ojos del oni", "craft", D + "ender_eye", 12, D + "ender_eye", st(D + "ender_pearl", 4)));
        g.add(global(6, "Caza de endermen", "kill", D + "enderman", 16, D + "ender_pearl", st(D + "diamond", 4)));
        g.add(global(6, "Fortaleza de diamante", "craft", D + "diamond_leggings", 4, D + "diamond_leggings", st(D + "diamond_helmet", 1)));
        g.add(global(6, "Bloques de esmeralda", "collect", D + "emerald_block", 4, D + "emerald_block", st(D + "totem_of_undying", 1)));
        g.add(global(6, "Guardianes del mar", "kill", D + "guardian", 8, D + "prismarine_shard", st(D + "trident", 1)));
        g.add(global(6, "Minería profunda", "mine", D + "deepslate_diamond_ore", 16, D + "deepslate_diamond_ore", st(D + "diamond_block", 1)));
        g.add(global(6, "Ravager furioso", "kill", D + "ravager", 4, D + "saddle", st(D + "totem_of_undying", 1)));
        g.add(global(6, "Manzanas doradas", "craft", D + "golden_apple", 8, D + "golden_apple", st(D + "enchanted_golden_apple", 1)));
        g.add(global(6, "Phantoms nocturnos", "kill", D + "phantom", 8, D + "phantom_membrane", st(D + "elytra", 1)));
        g.add(global(6, "Arsenal de flechas", "collect", D + "arrow", 256, D + "spectral_arrow", st(D + "spectral_arrow", 32)));
        // ---- Dia 7
        g.add(global(7, "El último refugio", "craft", D + "beacon", 1, D + "beacon", st(D + "diamond", 4)));
        g.add(global(7, "Exterminio", "kill", D + "creeper", 40, D + "creeper_head", st(D + "diamond_block", 2)));
        g.add(global(7, "Corazón del Wither", "kill", D + "wither_skeleton", 16, D + "wither_skeleton_skull", st(D + "nether_star", 1)));
        g.add(global(7, "Tesoro final", "collect", D + "diamond", 32, D + "diamond", st(D + "enchanted_golden_apple", 2)));
        g.add(global(7, "Venusita legendaria", "collect", "desafionaves:venusita", 72, "desafionaves:bloque_venusita", st("desafionaves:espada_venusita", 1)));
        g.add(global(7, "Escuadrón oni", "kill", D + "vindicator", 8, D + "iron_axe", st(D + "totem_of_undying", 1)));
        g.add(global(7, "Muralla eterna", "mine", D + "deepslate", 256, D + "cobbled_deepslate", st(D + "experience_bottle", 24)));
        g.add(global(7, "Ofrenda dorada", "collect", D + "gold_block", 8, D + "gold_block", st(D + "enchanted_golden_apple", 1)));
        g.add(global(7, "Sombras del End", "kill", D + "enderman", 24, D + "ender_eye", st(D + "dragon_breath", 4)));
        g.add(global(7, "La leyenda", "craft", D + "diamond_sword", 8, D + "diamond_sword", st(D + "enchanted_golden_apple", 1)));
        JsonArray g2 = new JsonArray();
        boolean puesto = false;
        for (var e : g) {
            if (!puesto && e.getAsJsonObject().get("dia").getAsInt() == 3) { g2.add(misionDragon()); puesto = true; }
            g2.add(e);
        }
        r.add("misiones_globales", g2);
        r.addProperty("globales_v8", true);
        return r;
    }
}
