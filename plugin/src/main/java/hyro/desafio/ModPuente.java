package hyro.desafio;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;

/**
 * Puente con el mod "desafioextremo" (NeoForge). En un servidor Youer con el mod instalado,
 * los objetos y criaturas del mod aparecen como Material / EntityType de Bukkit.
 * Si el mod no está, el plugin sigue funcionando con su sistema propio (objetos vanilla con modelo).
 */
public final class ModPuente {
    public static final String NS = "desafioextremo";
    private static final Map<String, Material> materiales = new HashMap<>();
    private static final Map<String, EntityType> entidades = new HashMap<>();
    private static boolean presente = false;

    private ModPuente() {}

    public static void detectar(DesafioExtremo pl) {
        materiales.clear();
        entidades.clear();
        for (Material m : Material.values()) {
            try {
                NamespacedKey k = m.getKey();
                if (NS.equals(k.getNamespace())) materiales.put(k.getKey(), m);
            } catch (Throwable ignored) {}
        }
        for (EntityType t : EntityType.values()) {
            try {
                NamespacedKey k = t.getKey();
                if (k != null && NS.equals(k.getNamespace())) entidades.put(k.getKey(), t);
            } catch (Throwable ignored) {}
        }
        String modo = pl.getConfig().getString("mod.modo", "auto").toLowerCase();
        presente = switch (modo) {
            case "si", "sí", "true" -> true;
            case "no", "false" -> false;
            default -> !materiales.isEmpty() || Bukkit.getPluginManager().getPlugin("desafioextremo") != null || entidades.size() > 0;
        };
        pl.getLogger().info(presente
                ? "Mod Desafío Extremo detectado: " + materiales.size() + " objetos y " + entidades.size() + " criaturas."
                : "Mod Desafío Extremo NO detectado: se usan los objetos y criaturas propios del plugin.");
    }

    public static boolean presente() { return presente; }

    public static Material material(String id) { return materiales.get(id); }

    public static EntityType entidad(String id) { return entidades.get(id); }

    public static ItemStack item(String id, int cant) {
        // el parser de ítems de Minecraft funciona con cualquier objeto registrado, también los del mod
        try {
            ItemStack it = Bukkit.getItemFactory().createItemStack(NS + ":" + id);
            if (it != null && !it.getType().isAir()) { it.setAmount(cant); return it; }
        } catch (Throwable ignored) {}
        Material m = materiales.get(id);
        if (m == null) return null;
        ItemStack it = new ItemStack(m, cant);
        return it.getType().isAir() ? null : it;
    }

    /** id del objeto del mod ("kusanagi") o null. */
    public static String idDe(ItemStack it) {
        if (it == null || !presente) return null;
        try {
            NamespacedKey k = it.getType().getKey();
            return NS.equals(k.getNamespace()) ? k.getKey() : null;
        } catch (Throwable t) {
            return null;
        }
    }

    /** id de la criatura del mod ("oni", "orochi"...) o null. */
    public static String tipo(Entity e) {
        try {
            NamespacedKey k = e.getType().getKey();
            if (k != null && NS.equals(k.getNamespace())) return k.getKey();
        } catch (Throwable ignored) {}
        return null;
    }

    /** Hace aparecer una criatura del mod. Devuelve la entidad (o null si no se pudo). */
    public static LivingEntity aparecer(String id, Location l) {
        World w = l.getWorld();
        if (w == null) return null;
        EntityType t = entidades.get(id);
        if (t != null) {
            try {
                Entity e = w.spawnEntity(l, t);
                if (e instanceof LivingEntity le) return le;
            } catch (Throwable ignored) {}
        }
        // respaldo: comando /summon
        String dim = w.getKey().toString();
        Bukkit.dispatchCommand(Bukkit.getConsoleSender(), String.format(java.util.Locale.ROOT,
                "execute in %s run summon %s:%s %.2f %.2f %.2f", dim, NS, id, l.getX(), l.getY(), l.getZ()));
        LivingEntity mejor = null;
        double d = 9;
        for (Entity e : w.getNearbyEntities(l, 3, 3, 3)) {
            if (e instanceof LivingEntity le && id.equals(tipo(e)) && e.getLocation().distanceSquared(l) < d) {
                d = e.getLocation().distanceSquared(l);
                mejor = le;
            }
        }
        return mejor;
    }

    /** ¿Hay alguna criatura viva de este tipo en el mundo? */
    public static boolean hayViva(World w, String id) {
        for (LivingEntity e : w.getLivingEntities()) if (id.equals(tipo(e)) && !e.isDead()) return true;
        return false;
    }
}
