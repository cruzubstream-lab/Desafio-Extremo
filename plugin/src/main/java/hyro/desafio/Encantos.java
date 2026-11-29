package hyro.desafio;

import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Encantamientos personalizados. Se consiguen como "Pergaminos" y se aplican arrastrando el
 * pergamino sobre el objeto en el inventario.
 */
public class Encantos implements Listener {

    enum Tipo { ARMA, BOTAS, CASCO, PECHO, ARMADURA }

    static class E {
        final String id, nombre, desc;
        final Tipo tipo;
        final int max;
        E(String id, String nombre, Tipo t, int max, String desc) { this.id = id; this.nombre = nombre; this.tipo = t; this.max = max; this.desc = desc; }
    }

    final LinkedHashMap<String, E> lista = new LinkedHashMap<>();
    private final Map<NamespacedKey, Map<String, Integer>> recetas = new HashMap<>();
    private final DesafioExtremo pl;
    private final NamespacedKey PERG, NIV;
    private static final String MARCA = "§d✦ ";
    private static final String[] ROM = {"", "I", "II", "III", "IV", "V"};

    public Encantos(DesafioExtremo pl) {
        this.pl = pl;
        PERG = DesafioExtremo.key("pergamino");
        NIV = DesafioExtremo.key("pergamino_nivel");
        e("raijin", "Raijin", Tipo.ARMA, 3, "Probabilidad de invocar un rayo al golpear");
        e("kyuketsu", "Kyūketsu", Tipo.ARMA, 3, "Roba vida al golpear");
        e("kitsunebi", "Kitsunebi", Tipo.ARMA, 2, "Fuego zorro: quema y hace más daño a yōkai");
        e("ikari", "Ikari", Tipo.ARMA, 2, "Más daño cuando tienes poca vida");
        e("kaze", "Kaze", Tipo.BOTAS, 2, "Velocidad permanente");
        e("tetsu", "Tetsu", Tipo.ARMADURA, 3, "Reduce el daño recibido");
        e("kage", "Kage", Tipo.PECHO, 2, "Probabilidad de esquivar ataques");
        e("suijin", "Suijin", Tipo.CASCO, 1, "Respirar bajo el agua (incluso con la maldición)");
        Bukkit.getPluginManager().registerEvents(this, pl);
        if (!ModPuente.presente()) {
            try { recetas(); } catch (Throwable t) { pl.getLogger().warning("Recetas de pergaminos no registradas: " + t); }
        }
        DesafioExtremo.timer(this::pasivas, 40L, 40L);
    }

    private void e(String id, String n, Tipo t, int max, String d) { lista.put(id, new E(id, n, t, max, d)); }

    public ItemStack pergamino(String id, int nivel) {
        E e = lista.get(id);
        ItemStack it = new ItemStack(Material.PAPER);
        ItemMeta m = it.getItemMeta();
        m.setDisplayName(Fx.c("&d&lPergamino: " + e.nombre + " " + ROM[nivel]));
        m.setLore(List.of(Fx.c("&7" + e.desc), Fx.c("&7Sirve para: &f" + nombreTipo(e.tipo)), "",
                Fx.c("&eArrástralo sobre un objeto en tu"), Fx.c("&einventario para encantarlo.")));
        m.setCustomModelData(3000 + new ArrayList<>(lista.keySet()).indexOf(id));
        m.setEnchantmentGlintOverride(true);
        m.getPersistentDataContainer().set(PERG, PersistentDataType.STRING, id);
        m.getPersistentDataContainer().set(NIV, PersistentDataType.INTEGER, nivel);
        it.setItemMeta(m);
        return it;
    }

    public ItemStack pergaminoAleatorio() {
        List<String> ids = new ArrayList<>(lista.keySet());
        return pergamino(ids.get(ThreadLocalRandom.current().nextInt(ids.size())), 1);
    }

    private String nombreTipo(Tipo t) {
        return switch (t) {
            case ARMA -> "Espadas, hachas, tridentes y mazas";
            case BOTAS -> "Botas";
            case CASCO -> "Cascos";
            case PECHO -> "Pecheras";
            case ARMADURA -> "Cualquier pieza de armadura";
        };
    }

    private boolean sirve(Tipo t, Material m) {
        String n = m.name();
        boolean arma = n.endsWith("_SWORD") || n.endsWith("_AXE") || m == Material.TRIDENT || m == Material.MACE;
        return switch (t) {
            case ARMA -> arma;
            case BOTAS -> n.endsWith("_BOOTS");
            case CASCO -> n.endsWith("_HELMET");
            case PECHO -> n.endsWith("_CHESTPLATE");
            case ARMADURA -> n.endsWith("_BOOTS") || n.endsWith("_HELMET") || n.endsWith("_CHESTPLATE") || n.endsWith("_LEGGINGS");
        };
    }

    public int nivel(ItemStack it, String id) {
        if (it == null || !it.hasItemMeta()) return 0;
        Integer v = it.getItemMeta().getPersistentDataContainer().get(DesafioExtremo.key("enc_" + id), PersistentDataType.INTEGER);
        return v == null ? 0 : v;
    }

    private void aplicar(ItemStack it, String id, int nivel) {
        ItemMeta m = it.getItemMeta();
        m.getPersistentDataContainer().set(DesafioExtremo.key("enc_" + id), PersistentDataType.INTEGER, nivel);
        List<String> lore = m.hasLore() ? new ArrayList<>(m.getLore()) : new ArrayList<>();
        lore.removeIf(l -> l.startsWith(MARCA));
        List<String> nuevas = new ArrayList<>();
        for (E e : lista.values()) {
            Integer v = m.getPersistentDataContainer().get(DesafioExtremo.key("enc_" + e.id), PersistentDataType.INTEGER);
            if (v != null && v > 0) nuevas.add(MARCA + "§5" + e.nombre + " " + ROM[v]);
        }
        nuevas.addAll(lore);
        m.setLore(nuevas);
        m.setEnchantmentGlintOverride(true);
        it.setItemMeta(m);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onClick(InventoryClickEvent e) {
        ItemStack cursor = e.getCursor();
        ItemStack target = e.getCurrentItem();
        if (cursor == null || target == null || target.getType() == Material.AIR || !cursor.hasItemMeta()) return;
        String id = cursor.getItemMeta().getPersistentDataContainer().get(PERG, PersistentDataType.STRING);
        if (id == null || !(e.getWhoClicked() instanceof Player p)) return;
        E en = lista.get(id);
        if (en == null) return;
        e.setCancelled(true);
        if (!sirve(en.tipo, target.getType())) {
            Fx.msg(p, "&cEste pergamino solo sirve para: &f" + nombreTipo(en.tipo));
            return;
        }
        int lvl = cursor.getItemMeta().getPersistentDataContainer().getOrDefault(NIV, PersistentDataType.INTEGER, 1);
        int actual = nivel(target, id);
        int nuevo = actual >= lvl ? actual + 1 : lvl;
        if (nuevo > en.max) {
            Fx.msg(p, "&cEse objeto ya tiene &f" + en.nombre + " &cal máximo.");
            return;
        }
        aplicar(target, id, nuevo);
        cursor.setAmount(cursor.getAmount() - 1);
        e.getView().setCursor(cursor.getAmount() <= 0 ? null : cursor);
        p.playSound(p.getLocation(), Sound.BLOCK_ENCHANTMENT_TABLE_USE, 1f, 1f);
        p.getWorld().spawnParticle(Particle.ENCHANT, p.getLocation().add(0, 1.5, 0), 40, 0.5, 0.5, 0.5, 1);
        Fx.msg(p, "&dEncantaste tu objeto con &5" + en.nombre + " " + ROM[nuevo] + "&d.");
    }

    // ------------------------------------------------------------------ recetas de pergaminos

    private void recetas() {
        rec("raijin", Map.of("pluma_tengu", 2, "fragmento_kami", 1));
        rec("kyuketsu", Map.of("esencia_yurei", 3));
        rec("kitsunebi", Map.of("cuerno_oni", 2), Material.BLAZE_POWDER);
        rec("ikari", Map.of("cuerno_oni", 3));
        rec("kaze", Map.of("pluma_tengu", 3));
        rec("tetsu", Map.of("plato_kappa", 2), Material.IRON_BLOCK);
        rec("kage", Map.of("esencia_yurei", 2, "seda_maldita", 1));
        rec("suijin", Map.of("plato_kappa", 3));
    }

    private void rec(String id, Map<String, Integer> custom, Material... extra) {
        NamespacedKey k = DesafioExtremo.key("p_" + id);
        ShapelessRecipe r = new ShapelessRecipe(k, pergamino(id, 1));
        r.addIngredient(Material.PAPER);
        for (Map.Entry<String, Integer> en : custom.entrySet()) {
            Material m = pl.items.material(en.getKey());
            r.addIngredient(en.getValue(), m);
        }
        for (Material m : extra) r.addIngredient(m);
        recetas.put(k, custom);
        try {
            Bukkit.removeRecipe(k);
            Bukkit.addRecipe(r);
        } catch (Throwable t) {
            pl.getLogger().warning("No se pudo registrar la receta del pergamino " + id + ": " + t);
        }
    }

    public boolean esRecetaPergamino(Recipe r) {
        if (r instanceof Keyed k && k.getKey().getKey().startsWith("pergamino_")) return true;   // recetas del mod
        return r instanceof Keyed && recetas.containsKey(((Keyed) r).getKey());
    }

    public List<String> descripcionRecetas() {
        return List.of(
                "&dRaijin&7: Papel + 2 Plumas de Tengu + Fragmento de Kami",
                "&dKyūketsu&7: Papel + 3 Esencias de Yūrei",
                "&dKitsunebi&7: Papel + 2 Cuernos de Oni + Polvo de blaze",
                "&dIkari&7: Papel + 3 Cuernos de Oni",
                "&dKaze&7: Papel + 3 Plumas de Tengu",
                "&dTetsu&7: Papel + 2 Platos de Kappa + Bloque de hierro",
                "&dKage&7: Papel + 2 Esencias de Yūrei + Seda Maldita",
                "&dSuijin&7: Papel + 3 Platos de Kappa");
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPrepare(PrepareItemCraftEvent e) {
        Recipe r = e.getRecipe();
        if (!esRecetaPergamino(r)) return;
        Map<String, Integer> need = recetas.get(((Keyed) r).getKey());
        Map<String, Integer> have = new HashMap<>();
        for (ItemStack it : e.getInventory().getMatrix()) {
            String id = pl.items.id(it);
            if (id != null) have.merge(id, 1, Integer::sum);
            else if (it != null && it.hasItemMeta() && it.getItemMeta().getPersistentDataContainer().has(PERG, PersistentDataType.STRING)) {
                e.getInventory().setResult(null);
                return;
            }
        }
        if (!have.equals(need)) e.getInventory().setResult(null);
    }

    // ------------------------------------------------------------------ efectos

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent e) {
        if (e.getDamager() instanceof Player p && e.getEntity() instanceof LivingEntity v) {
            ItemStack arma = p.getInventory().getItemInMainHand();
            ThreadLocalRandom r = ThreadLocalRandom.current();
            int ra = nivel(arma, "raijin");
            if (ra > 0 && r.nextDouble() < 0.05 + 0.05 * ra) {
                v.getWorld().strikeLightningEffect(v.getLocation());
                e.setDamage(e.getDamage() + 4);
            }
            int ky = nivel(arma, "kyuketsu");
            if (ky > 0) {
                double max = p.getAttribute(Attribute.GENERIC_MAX_HEALTH).getValue();
                p.setHealth(Math.min(max, p.getHealth() + e.getDamage() * 0.06 * ky));
            }
            int ki = nivel(arma, "kitsunebi");
            if (ki > 0) {
                v.setFireTicks(60 * ki);
                v.getWorld().spawnParticle(Particle.SOUL_FIRE_FLAME, v.getLocation().add(0, 1, 0), 8, 0.3, 0.5, 0.3, 0.02);
                if (pl.yokai.esYokai(v)) e.setDamage(e.getDamage() + 3 * ki);
            }
            int ik = nivel(arma, "ikari");
            if (ik > 0) {
                double max = p.getAttribute(Attribute.GENERIC_MAX_HEALTH).getValue();
                if (p.getHealth() < max * 0.3) e.setDamage(e.getDamage() * (1 + 0.25 * ik));
            }
        }
        if (e.getEntity() instanceof Player v) {
            int kage = nivel(v.getInventory().getChestplate(), "kage");
            if (kage > 0 && ThreadLocalRandom.current().nextDouble() < 0.1 * kage) {
                e.setCancelled(true);
                v.getWorld().spawnParticle(Particle.LARGE_SMOKE, v.getLocation().add(0, 1, 0), 10, 0.3, 0.5, 0.3, 0.02);
                Fx.actionbar(v, "&8¡Esquivaste el ataque!");
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player v)) return;
        int tetsu = 0;
        for (ItemStack a : v.getInventory().getArmorContents()) tetsu += nivel(a, "tetsu");
        if (tetsu > 0) e.setDamage(e.getDamage() * Math.max(0.4, 1 - 0.04 * tetsu));
    }

    private void pasivas() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            int kaze = nivel(p.getInventory().getBoots(), "kaze");
            if (kaze > 0) p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 60, kaze - 1, true, false, true));
            if (nivel(p.getInventory().getHelmet(), "suijin") > 0)
                p.addPotionEffect(new PotionEffect(PotionEffectType.WATER_BREATHING, 60, 0, true, false, true));
        }
    }
}
