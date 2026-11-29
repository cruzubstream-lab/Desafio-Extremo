package hyro.desafio;

import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

/** Ítems legendarios japoneses con habilidades, materiales de yōkai y crafteos personalizados. */
public class Items implements Listener {

    public static class Def {
        public final String id, nombre;
        public final Material mat;
        public final int modelo;
        public final List<String> lore;
        public final boolean legendario;
        Def(String id, Material mat, int modelo, String nombre, boolean leg, String... lore) {
            this.id = id; this.mat = mat; this.modelo = modelo; this.nombre = nombre; this.legendario = leg;
            this.lore = Arrays.asList(lore);
        }
    }

    public final LinkedHashMap<String, Def> defs = new LinkedHashMap<>();
    /** receta -> ingredientes custom por posición (para validar) */
    private final Map<NamespacedKey, Map<Character, String>> recetas = new HashMap<>();
    private final Map<String, Long> cds = new HashMap<>();
    private final DesafioExtremo pl;
    private final NamespacedKey KEY;

    public Items(DesafioExtremo pl) {
        this.pl = pl;
        KEY = DesafioExtremo.key("item");
        registrar();
        if (!ModPuente.presente()) {
            try { recetas(); } catch (Throwable t) { pl.getLogger().warning("Recetas no registradas: " + t); }
        }
        Bukkit.getPluginManager().registerEvents(this, pl);
        DesafioExtremo.timer(this::pasivas, 20L, 20L);
    }

    private void d(String id, Material m, int modelo, String nombre, boolean leg, String... lore) {
        defs.put(id, new Def(id, m, modelo, nombre, leg, lore));
    }

    private void registrar() {
        // ---------------- materiales (drops de yōkai y jefes)
        d("cuerno_oni", Material.BONE, 1001, "&cCuerno de Oni", false, "&7Arrancado a un demonio Oni.");
        d("pluma_tengu", Material.FEATHER, 1002, "&3Pluma de Tengu", false, "&7Ligera como el viento de la montaña.");
        d("plato_kappa", Material.TURTLE_SCUTE, 1003, "&2Plato de Kappa", false, "&7Aún conserva agua sagrada.");
        d("seda_maldita", Material.STRING, 1004, "&5Seda Maldita", false, "&7Tejida por las hijas de Jorōgumo.");
        d("esencia_yurei", Material.GHAST_TEAR, 1005, "&bEsencia de Yūrei", false, "&7Un lamento hecho materia.");
        d("hueso_gaki", Material.BONE_MEAL, 1006, "&6Polvo de Gaki", false, "&7El hambre eterna de los espíritus.");
        d("fragmento_kami", Material.AMETHYST_SHARD, 1007, "&e&lFragmento de Kami", false, "&7Un trozo del poder de los dioses.", "&8Lo sueltan los jefes y misiones.");
        d("corazon_shuten", Material.NETHER_STAR, 1008, "&4&lCorazón de Shuten-dōji", false, "&7Late todavía con furia demoníaca.");
        d("cola_kitsune", Material.BLAZE_POWDER, 1009, "&6&lCola de Tamamo-no-Mae", false, "&7Arde con fuego zorro.");
        d("ojo_jorogumo", Material.FERMENTED_SPIDER_EYE, 1010, "&5&lOjo de Jorōgumo", false, "&7Ve a través de las mentiras.");
        d("escama_orochi", Material.PRISMARINE_SHARD, 1011, "&2&lEscama de Orochi", false, "&7De la serpiente de ocho cabezas.");

        // ---------------- legendarios
        d("kusanagi", Material.NETHERITE_SWORD, 2001, "&b&lKusanagi-no-Tsurugi", true,
                "&7La espada de Susanoo, cortadora de hierba.", "",
                "&6Habilidad: &eTajo del Huracán &7(clic derecho)", "&7Te lanzas hacia delante cortando todo a tu paso.",
                "&8Espera: 25s");
        d("muramasa", Material.NETHERITE_SWORD, 2002, "&4&lKatana Muramasa", true,
                "&7Una hoja maldita sedienta de sangre.", "",
                "&6Pasiva: &eSed de Sangre", "&7Roba 15% del daño como vida.", "&7+30% de daño con menos de 40% de vida.");
        d("raijin", Material.MACE, 2003, "&e&lMartillo de Raijin", true,
                "&7El trueno del dios de las tormentas.", "",
                "&6Habilidad: &eJuicio del Trueno &7(clic derecho)", "&7Lanza un rayo donde miras (30 bloques).",
                "&8Espera: 20s");
        d("fujin", Material.PHANTOM_MEMBRANE, 2004, "&f&lAbanico de Fūjin", true,
                "&7El abanico del dios del viento.", "",
                "&6Habilidad: &eVendaval &7(clic derecho)", "&7Empuja a todos a tu alrededor y te eleva.",
                "&8Espera: 15s");
        d("kagami", Material.ECHO_SHARD, 2005, "&d&lYata-no-Kagami", true,
                "&7El espejo sagrado de Amaterasu.", "",
                "&6Pasiva: &eReflejo Divino &7(en la otra mano)", "&7Devuelve 25% del daño cuerpo a cuerpo.",
                "&6Habilidad: &eEspejo Solar &7(agacharse + clic derecho)", "&75s devolviendo el 100% del daño.", "&8Espera: 60s");
        d("magatama", Material.HEART_OF_THE_SEA, 2006, "&a&lYasakani-no-Magatama", true,
                "&7La joya curva de los emperadores.", "",
                "&6Habilidad: &eAliento de Vida &7(clic derecho)", "&7Cura 5 corazones y elimina efectos negativos.",
                "&8Espera: 90s");
        d("hachiman", Material.BOW, 2007, "&6&lArco de Hachiman", true,
                "&7El arco del dios de la guerra.", "",
                "&6Pasiva: &eLluvia de Flechas", "&7Dispara 3 flechas a la vez.", "&8Espera: 8s entre ráfagas");
        d("mascara_oni", Material.CARVED_PUMPKIN, 2008, "&c&lMáscara de Oni", true,
                "&7El rostro de un demonio.", "",
                "&6Pasiva: &eFuria del Oni", "&7Resistencia al fuego y Fuerza I siempre.", "&7De noche o en el Nether: Fuerza II.");
        d("geta_tengu", Material.NETHERITE_BOOTS, 2009, "&3&lGeta de Tengu", true,
                "&7Sandalias de los espíritus de la montaña.", "",
                "&6Pasiva: &eAlas de Tengu", "&7Salto II y sin daño por caída.");
        d("ofuda", Material.PAPER, 2010, "&e&lOfuda Protector", false,
                "&7Talismán de papel sagrado (un solo uso).", "", "&6Clic derecho: &eResistencia II por 30s");
        d("nodachi_susanoo", Material.NETHERITE_AXE, 2011, "&9&lHacha Tormenta de Susanoo", true,
                "&7La furia del mar y la tormenta.", "",
                "&6Habilidad: &eOla Divina &7(clic derecho)", "&7Golpea y aturde a todos en 5 bloques.", "&8Espera: 30s");
    }

    // ------------------------------------------------------------------ creación

    /** Material base de un objeto: el del mod si está instalado, si no el vanilla con modelo. */
    public Material material(String id) {
        if (ModPuente.presente()) {
            Material m = ModPuente.material(id.equals("nodachi_susanoo") ? "susanoo" : id);
            if (m != null) return m;
        }
        Def d = defs.get(id);
        return d == null ? null : d.mat;
    }

    public ItemStack crear(String id, int cant) {
        if (ModPuente.presente()) {
            ItemStack mod = ModPuente.item(id.equals("nodachi_susanoo") ? "susanoo" : id, cant);
            if (mod != null) return mod;
        }
        Def d = defs.get(id);
        if (d == null) return null;
        ItemStack it = new ItemStack(d.mat, cant);
        ItemMeta m = it.getItemMeta();
        m.setDisplayName(Fx.c(d.nombre));
        List<String> lore = new ArrayList<>();
        for (String l : d.lore) lore.add(Fx.c(l));
        if (d.legendario) { lore.add(""); lore.add(Fx.c("&6&l✦ LEGENDARIO ✦")); }
        m.setLore(lore);
        m.setCustomModelData(d.modelo);
        m.getPersistentDataContainer().set(KEY, PersistentDataType.STRING, id);
        if (d.legendario) {
            m.setUnbreakable(true);
            m.addItemFlags(ItemFlag.HIDE_UNBREAKABLE);
            m.addEnchant(Enchantment.UNBREAKING, 1, true);
            m.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        }
        switch (id) {
            case "kusanagi" -> { m.addEnchant(Enchantment.SHARPNESS, 5, true); m.removeItemFlags(ItemFlag.HIDE_ENCHANTS); }
            case "muramasa" -> { m.addEnchant(Enchantment.SHARPNESS, 4, true); m.addEnchant(Enchantment.FIRE_ASPECT, 1, true); m.removeItemFlags(ItemFlag.HIDE_ENCHANTS); }
            case "hachiman" -> { m.addEnchant(Enchantment.POWER, 4, true); m.addEnchant(Enchantment.INFINITY, 1, true); m.removeItemFlags(ItemFlag.HIDE_ENCHANTS); }
            case "mascara_oni" -> {
                m.addEnchant(Enchantment.PROTECTION, 4, true);
                m.removeItemFlags(ItemFlag.HIDE_ENCHANTS);
                m.addAttributeModifier(Attribute.GENERIC_ARMOR, new AttributeModifier(DesafioExtremo.key("mascara_armadura"), 3,
                        AttributeModifier.Operation.ADD_NUMBER, org.bukkit.inventory.EquipmentSlotGroup.HEAD));
                m.addAttributeModifier(Attribute.GENERIC_ARMOR_TOUGHNESS, new AttributeModifier(DesafioExtremo.key("mascara_dureza"), 3,
                        AttributeModifier.Operation.ADD_NUMBER, org.bukkit.inventory.EquipmentSlotGroup.HEAD));
            }
            case "geta_tengu" -> { m.addEnchant(Enchantment.PROTECTION, 3, true); m.addEnchant(Enchantment.FEATHER_FALLING, 4, true); m.removeItemFlags(ItemFlag.HIDE_ENCHANTS); }
            case "nodachi_susanoo" -> { m.addEnchant(Enchantment.SHARPNESS, 3, true); m.removeItemFlags(ItemFlag.HIDE_ENCHANTS); }
            case "raijin" -> { m.addEnchant(Enchantment.DENSITY, 3, true); m.removeItemFlags(ItemFlag.HIDE_ENCHANTS); }
            default -> {}
        }
        if (!d.legendario) m.setEnchantmentGlintOverride(id.equals("fragmento_kami") || id.startsWith("corazon") || id.startsWith("cola") || id.startsWith("ojo") || id.startsWith("escama"));
        it.setItemMeta(m);
        return it;
    }

    public String id(ItemStack it) {
        if (it == null) return null;
        String mod = ModPuente.idDe(it);
        if (mod != null) return mod.equals("susanoo") ? "nodachi_susanoo" : mod;
        if (!it.hasItemMeta()) return null;
        return it.getItemMeta().getPersistentDataContainer().get(KEY, PersistentDataType.STRING);
    }

    /** ¿Es este objeto del plugin (no del mod) con ese id? Las habilidades del mod las aplica el mod. */
    public boolean es(ItemStack it, String id) { return id.equals(id(it)) && ModPuente.idDe(it) == null; }

    public ItemStack botinAleatorio() {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        int x = r.nextInt(100);
        if (x < 4) return pl.encantos.pergaminoAleatorio();
        if (x < 9) return crear("fragmento_kami", 1);
        if (x < 15) return crear("ofuda", 1);
        if (x < 40) {
            String[] mats = {"cuerno_oni", "pluma_tengu", "plato_kappa", "seda_maldita", "esencia_yurei", "hueso_gaki"};
            return crear(mats[r.nextInt(mats.length)], 1 + r.nextInt(3));
        }
        Material[] v = {Material.IRON_INGOT, Material.GOLD_INGOT, Material.DIAMOND, Material.GOLDEN_APPLE, Material.EMERALD,
                Material.COOKED_BEEF, Material.ARROW, Material.EXPERIENCE_BOTTLE, Material.ENDER_PEARL};
        Material m = v[r.nextInt(v.length)];
        return new ItemStack(m, m == Material.DIAMOND || m == Material.GOLDEN_APPLE || m == Material.ENDER_PEARL ? 1 + r.nextInt(2) : 2 + r.nextInt(6));
    }

    // ------------------------------------------------------------------ recetas

    /**
     * forma: 3 strings; ingredientes: letra -> "mat:MATERIAL" o "id_custom".
     */
    private void receta(String id, String[] forma, Object... ing) {
        NamespacedKey k = DesafioExtremo.key("r_" + id);
        ShapedRecipe r = new ShapedRecipe(k, crear(id, 1));
        r.shape(forma);
        Map<Character, String> custom = new HashMap<>();
        for (int i = 0; i < ing.length; i += 2) {
            char c = (Character) ing[i];
            Object v = ing[i + 1];
            if (v instanceof Material) {
                r.setIngredient(c, (Material) v);
            } else {
                Def d = defs.get((String) v);
                r.setIngredient(c, d.mat);
                custom.put(c, d.id);
            }
        }
        recetas.put(k, custom);
        try {
            Bukkit.removeRecipe(k);
            Bukkit.addRecipe(r);
        } catch (Throwable t) {
            pl.getLogger().warning("No se pudo registrar la receta " + id + ": " + t);
        }
    }

    private void recetas() {
        receta("kusanagi", new String[]{" F ", "KSK", " E "}, 'F', "fragmento_kami", 'K', "fragmento_kami", 'S', Material.DIAMOND_SWORD, 'E', "corazon_shuten");
        receta("muramasa", new String[]{" Y ", "CSC", " F "}, 'Y', "esencia_yurei", 'C', "cuerno_oni", 'S', Material.DIAMOND_SWORD, 'F', "fragmento_kami");
        receta("raijin", new String[]{"FIF", " B ", " P "}, 'F', "fragmento_kami", 'I', Material.IRON_BLOCK, 'B', Material.BREEZE_ROD, 'P', "pluma_tengu");
        receta("fujin", new String[]{"PPP", "PFP", " S "}, 'P', "pluma_tengu", 'F', "fragmento_kami", 'S', Material.STICK);
        receta("kagami", new String[]{"GFG", "GSG", " K "}, 'G', Material.GOLD_BLOCK, 'F', "fragmento_kami", 'S', Material.ECHO_SHARD, 'K', "plato_kappa");
        receta("magatama", new String[]{"KEK", "EFE", "KEK"}, 'K', "plato_kappa", 'E', Material.EMERALD, 'F', "cola_kitsune");
        receta("hachiman", new String[]{"SPF", "S B", "SP "}, 'S', "seda_maldita", 'P', "pluma_tengu", 'F', "fragmento_kami", 'B', Material.BOW);
        receta("mascara_oni", new String[]{"CCC", "CHC", " F "}, 'C', "cuerno_oni", 'H', Material.DIAMOND_HELMET, 'F', "fragmento_kami");
        receta("geta_tengu", new String[]{"P P", "PBP", " F "}, 'P', "pluma_tengu", 'B', Material.DIAMOND_BOOTS, 'F', "fragmento_kami");
        receta("ofuda", new String[]{" G ", "GPG", " G "}, 'G', "hueso_gaki", 'P', Material.PAPER);
        receta("nodachi_susanoo", new String[]{"KOK", " A ", " F "}, 'K', "plato_kappa", 'O', "ojo_jorogumo", 'A', Material.DIAMOND_AXE, 'F', "fragmento_kami");
    }

    /** Lista las recetas en texto, para /desafio recetas. */
    public List<String> descripcionRecetas() {
        return List.of(
                "&b&lKusanagi&7: Espada de diamante + 3 Fragmentos de Kami + Corazón de Shuten-dōji",
                "&4&lMuramasa&7: Espada de diamante + Esencia de Yūrei + 2 Cuernos de Oni + Fragmento de Kami",
                "&e&lMartillo de Raijin&7: Bloque de hierro + 2 Fragmentos de Kami + Vara de brisa + Pluma de Tengu",
                "&f&lAbanico de Fūjin&7: 7 Plumas de Tengu + Fragmento de Kami + Palo",
                "&d&lYata-no-Kagami&7: Fragmento de eco + 4 Bloques de oro + Fragmento de Kami + Plato de Kappa",
                "&a&lMagatama&7: 4 Platos de Kappa + 4 Esmeraldas + Cola de Tamamo-no-Mae",
                "&6&lArco de Hachiman&7: Arco + 3 Sedas Malditas + 2 Plumas de Tengu + Fragmento de Kami",
                "&c&lMáscara de Oni&7: Casco de diamante + 5 Cuernos de Oni + Fragmento de Kami",
                "&3&lGeta de Tengu&7: Botas de diamante + 4 Plumas de Tengu + Fragmento de Kami",
                "&9&lHacha de Susanoo&7: Hacha de diamante + 2 Platos de Kappa + Ojo de Jorōgumo + Fragmento de Kami",
                "&e&lOfuda&7: Papel + 4 Polvos de Gaki",
                "&7(Mira la forma exacta en el libro de recetas del juego)");
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPrepare(PrepareItemCraftEvent e) {
        if (ModPuente.presente()) return;   // con el mod, las recetas son del mod
        Recipe r = e.getRecipe();
        CraftingInventory inv = e.getInventory();
        NamespacedKey k = (r instanceof Keyed) ? ((Keyed) r).getKey() : null;
        Map<Character, String> custom = k != null ? recetas.get(k) : null;
        if (custom == null) {
            // ingredientes custom no se usan en recetas normales
            for (ItemStack it : inv.getMatrix()) {
                if (id(it) != null && !(r instanceof Keyed && ((Keyed) r).getKey().getNamespace().equals(pl.getName().toLowerCase()))) {
                    if (pl.encantos != null && pl.encantos.esRecetaPergamino(r)) return;
                    inv.setResult(null);
                    return;
                }
            }
            return;
        }
        ShapedRecipe sr = (ShapedRecipe) r;
        if (!coincide(sr, inv.getMatrix(), custom)) inv.setResult(null);
    }

    private boolean coincide(ShapedRecipe sr, ItemStack[] matrix, Map<Character, String> custom) {
        String[] shape = sr.getShape();
        int h = shape.length, wdt = shape[0].length();
        int size = matrix.length == 9 ? 3 : 2;
        for (int oy = 0; oy <= size - h; oy++)
            for (int ox = 0; ox <= size - wdt; ox++) {
                boolean ok = true;
                for (int y = 0; y < size && ok; y++)
                    for (int x = 0; x < size && ok; x++) {
                        ItemStack it = matrix[y * size + x];
                        int sy = y - oy, sx = x - ox;
                        char c = (sy >= 0 && sy < h && sx >= 0 && sx < wdt) ? shape[sy].charAt(sx) : ' ';
                        String need = custom.get(c);
                        String have = id(it);
                        if (need != null) ok = need.equals(have);
                        else if (have != null && it != null && it.getType() != Material.AIR) ok = false;
                    }
                if (ok) return true;
            }
        return false;
    }

    @EventHandler
    public void onCraft(CraftItemEvent e) {
        String id = id(e.getCurrentItem());
        if (id == null || !(e.getWhoClicked() instanceof Player p)) return;
        Def d = defs.get(id);
        if (d != null && d.legendario) {
            Fx.broadcast("&6✦ &e" + p.getName() + " &6ha forjado &r" + Fx.c(d.nombre) + "&6 ✦");
            Fx.soundAll("legendario", Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1.2f);
            pl.misiones.progreso(p, "CRAFTEAR_LEGENDARIO", id, 1);
        }
    }

    // ------------------------------------------------------------------ habilidades

    private boolean cd(Player p, String id, int segundos) {
        String k = p.getUniqueId() + id;
        long now = System.currentTimeMillis();
        Long fin = cds.get(k);
        if (fin != null && fin > now) {
            Fx.actionbar(p, "&cEspera &f" + ((fin - now) / 1000 + 1) + "s &cpara usar esto.");
            return false;
        }
        cds.put(k, now + segundos * 1000L);
        return true;
    }

    private boolean listo(Player p, String id) {
        Long fin = cds.get(p.getUniqueId() + id);
        return fin == null || fin <= System.currentTimeMillis();
    }

    private final Set<UUID> espejo = new HashSet<>();

    @EventHandler(priority = EventPriority.HIGH)
    public void onUse(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        Player p = e.getPlayer();
        ItemStack it = e.getItem();
        String id = id(it);
        if (id == null || ModPuente.idDe(it) != null) return;   // los objetos del mod usan sus propias habilidades
        switch (id) {
            case "kusanagi" -> {
                if (!cd(p, id, 25)) return;
                Vector dir = p.getLocation().getDirection().setY(0).normalize();
                p.setVelocity(dir.clone().multiply(2.2).setY(0.25));
                p.getWorld().playSound(p.getLocation(), Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1f, 0.6f);
                Fx.sound(p, "kusanagi", Sound.ITEM_TRIDENT_RIPTIDE_3, 1f, 1f);
                for (int t = 1; t <= 8; t++) {
                    DesafioExtremo.later(() -> {
                        p.getWorld().spawnParticle(Particle.SWEEP_ATTACK, p.getLocation().add(0, 1, 0), 3, 0.5, 0.3, 0.5, 0);
                        p.getWorld().spawnParticle(Particle.CLOUD, p.getLocation(), 6, 0.3, 0.1, 0.3, 0.02);
                        for (Entity en : p.getNearbyEntities(2.2, 2, 2.2)) {
                            if (en instanceof LivingEntity le && en != p && !le.hasMetadata("tajo" + p.getUniqueId())) {
                                if (le instanceof Player v && !pl.pvp.permitido(v)) continue;
                                le.damage(10, p);
                                le.setMetadata("tajo" + p.getUniqueId(), new org.bukkit.metadata.FixedMetadataValue(pl, true));
                                DesafioExtremo.later(() -> le.removeMetadata("tajo" + p.getUniqueId(), pl), 20L);
                            }
                        }
                    }, t * 2L);
                }
                e.setCancelled(true);
            }
            case "raijin" -> {
                if (!cd(p, id, 20)) return;
                RayTraceResult rt = p.getWorld().rayTrace(p.getEyeLocation(), p.getEyeLocation().getDirection(), 30,
                        FluidCollisionMode.NEVER, true, 0.5, en -> en != p && en instanceof LivingEntity);
                Location l = rt == null ? p.getEyeLocation().add(p.getEyeLocation().getDirection().multiply(30)) : rt.getHitPosition().toLocation(p.getWorld());
                p.getWorld().strikeLightningEffect(l);
                for (Entity en : p.getWorld().getNearbyEntities(l, 3, 3, 3)) {
                    if (en instanceof LivingEntity le && en != p) {
                        if (le instanceof Player v && !pl.pvp.permitido(v)) continue;
                        le.damage(8, p);
                        le.setFireTicks(60);
                    }
                }
                Fx.sound(p, "raijin", Sound.ENTITY_LIGHTNING_BOLT_IMPACT, 1f, 1f);
                e.setCancelled(true);
            }
            case "fujin" -> {
                if (!cd(p, id, 15)) return;
                p.setVelocity(p.getVelocity().setY(1.3));
                p.getWorld().spawnParticle(Particle.GUST, p.getLocation(), 6, 2, 0.5, 2, 0);
                p.getWorld().playSound(p.getLocation(), Sound.ENTITY_BREEZE_WIND_BURST, 1f, 0.8f);
                for (Entity en : p.getNearbyEntities(6, 4, 6)) {
                    if (!(en instanceof LivingEntity) || en == p) continue;
                    if (en instanceof Player v && !pl.pvp.permitido(v)) continue;
                    Vector v = en.getLocation().toVector().subtract(p.getLocation().toVector()).normalize().multiply(2.0).setY(0.7);
                    en.setVelocity(v);
                }
                p.setFallDistance(0);
                e.setCancelled(true);
            }
            case "kagami" -> {
                if (!p.isSneaking()) return;
                if (!cd(p, id, 60)) return;
                espejo.add(p.getUniqueId());
                p.getWorld().playSound(p.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 1f, 1.5f);
                Fx.actionbar(p, "&d&l✦ Espejo Solar activo (5s)");
                DesafioExtremo.later(() -> espejo.remove(p.getUniqueId()), 100L);
            }
            case "magatama" -> {
                if (!cd(p, id, 90)) return;
                double max = p.getAttribute(Attribute.GENERIC_MAX_HEALTH).getValue();
                p.setHealth(Math.min(max, p.getHealth() + 10));
                for (PotionEffectType t : new PotionEffectType[]{PotionEffectType.POISON, PotionEffectType.WITHER, PotionEffectType.WEAKNESS,
                        PotionEffectType.SLOWNESS, PotionEffectType.BLINDNESS, PotionEffectType.DARKNESS, PotionEffectType.HUNGER, PotionEffectType.NAUSEA})
                    p.removePotionEffect(t);
                p.getWorld().spawnParticle(Particle.HEART, p.getLocation().add(0, 2, 0), 12, 0.6, 0.4, 0.6, 0);
                Fx.sound(p, "magatama", Sound.BLOCK_BEACON_POWER_SELECT, 1f, 1.6f);
                e.setCancelled(true);
            }
            case "ofuda" -> {
                p.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 600, 1));
                it.setAmount(it.getAmount() - 1);
                p.getWorld().spawnParticle(Particle.ENCHANT, p.getLocation().add(0, 1, 0), 40, 0.5, 1, 0.5, 0.5);
                p.getWorld().playSound(p.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, 1f, 0.8f);
                e.setCancelled(true);
            }
            case "nodachi_susanoo" -> {
                if (!cd(p, id, 30)) return;
                p.getWorld().spawnParticle(Particle.SPLASH, p.getLocation(), 200, 3, 0.5, 3, 0.5);
                p.getWorld().spawnParticle(Particle.BUBBLE_POP, p.getLocation(), 100, 3, 0.5, 3, 0.1);
                p.getWorld().playSound(p.getLocation(), Sound.ENTITY_GENERIC_SPLASH, 1.5f, 0.5f);
                for (Entity en : p.getNearbyEntities(5, 3, 5)) {
                    if (!(en instanceof LivingEntity le) || en == p) continue;
                    if (le instanceof Player v && !pl.pvp.permitido(v)) continue;
                    le.damage(7, p);
                    le.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 60, 3));
                    le.setVelocity(new Vector(0, 0.6, 0));
                }
                e.setCancelled(true);
            }
            default -> {}
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent e) {
        // Muramasa: robo de vida y furia
        if (e.getDamager() instanceof Player p) {
            ItemStack mano = p.getInventory().getItemInMainHand();
            if (es(mano, "muramasa")) {
                double max = p.getAttribute(Attribute.GENERIC_MAX_HEALTH).getValue();
                if (p.getHealth() < max * 0.4) e.setDamage(e.getDamage() * 1.3);
                p.setHealth(Math.min(max, p.getHealth() + e.getDamage() * 0.15));
                p.getWorld().spawnParticle(Particle.DAMAGE_INDICATOR, e.getEntity().getLocation().add(0, 1, 0), 3);
            }
        }
        // Kagami: reflejo
        if (e.getEntity() instanceof Player v && e.getDamager() instanceof LivingEntity atk) {
            boolean lleva = es(v.getInventory().getItemInOffHand(), "kagami") || es(v.getInventory().getItemInMainHand(), "kagami");
            if (lleva) {
                double frac = espejo.contains(v.getUniqueId()) ? 1.0 : 0.25;
                double dmg = e.getDamage() * frac;
                if (espejo.contains(v.getUniqueId())) e.setDamage(0);
                DesafioExtremo.later(() -> { if (!atk.isDead()) atk.damage(dmg); }, 1L);
                v.getWorld().spawnParticle(Particle.END_ROD, v.getLocation().add(0, 1, 0), 6, 0.4, 0.5, 0.4, 0.05);
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onShoot(EntityShootBowEvent e) {
        if (!(e.getEntity() instanceof Player p) || !es(e.getBow(), "hachiman")) return;
        if (!listo(p, "hachiman")) return;
        cds.put(p.getUniqueId() + "hachiman", System.currentTimeMillis() + 8000);
        if (!(e.getProjectile() instanceof Arrow base)) return;
        for (int s : new int[]{-1, 1}) {
            Vector v = base.getVelocity().clone().rotateAroundY(Math.toRadians(8 * s));
            Arrow a = p.launchProjectile(Arrow.class, v);
            a.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
            a.setCritical(base.isCritical());
            a.setDamage(base.getDamage());
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onFall(EntityDamageEvent e) {
        if (e.getCause() == EntityDamageEvent.DamageCause.FALL && e.getEntity() instanceof Player p
                && es(p.getInventory().getBoots(), "geta_tengu")) e.setCancelled(true);
    }

    private void pasivas() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            PlayerInventory inv = p.getInventory();
            if (es(inv.getHelmet(), "mascara_oni")) {
                long t = p.getWorld().getTime();
                boolean noche = t > 13000 && t < 23000 || p.getWorld().getEnvironment() != World.Environment.NORMAL;
                p.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 80, noche ? 1 : 0, true, false, true));
                p.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE, 80, 0, true, false, true));
            }
            if (es(inv.getBoots(), "geta_tengu")) p.addPotionEffect(new PotionEffect(PotionEffectType.JUMP_BOOST, 60, 1, true, false, true));
        }
    }

    @SuppressWarnings("unused")
    private static void noUsado(LeatherArmorMeta m, AttributeModifier a) {}
}
