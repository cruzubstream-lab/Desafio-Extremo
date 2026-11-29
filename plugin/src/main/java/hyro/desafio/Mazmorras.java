package hyro.desafio;

import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.Chest;
import org.bukkit.block.CreatureSpawner;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

/** Mazmorras personalizadas con jefe al fondo. */
public class Mazmorras {

    private final DesafioExtremo pl;
    private final Map<UUID, Set<String>> visitadas = new HashMap<>();

    public Mazmorras(DesafioExtremo pl) {
        this.pl = pl;
        DesafioExtremo.timer(this::tick, 40L, 20L);
    }

    public String nombre(String id) {
        return switch (id) {
            case "oni" -> "Templo de los Oni";
            case "kitsune" -> "Santuario del Zorro";
            case "arana" -> "Cueva de Seda";
            default -> id;
        };
    }

    private String jefe(String id) {
        return switch (id) {
            case "oni" -> "shuten";
            case "kitsune" -> "tamamo";
            case "arana" -> "jorogumo";
            default -> null;
        };
    }

    public static final List<String> TIPOS = List.of("oni", "kitsune", "arana");

    /** Genera una mazmorra en un punto aleatorio alrededor del spawn y devuelve su entrada. */
    public Location generarTipo(String t) {
        World w = Bukkit.getWorlds().get(0);
        Location s = w.getSpawnLocation();
        int min = pl.getConfig().getInt("mazmorras.distancia-min", 300);
        int max = pl.getConfig().getInt("mazmorras.distancia-max", 900);
        double ang = Math.PI * 2 * TIPOS.indexOf(t) / TIPOS.size() + ThreadLocalRandom.current().nextDouble(-0.5, 0.5);
        int d = ThreadLocalRandom.current().nextInt(min, max + 1);
        int x = s.getBlockX() + (int) (Math.cos(ang) * d), z = s.getBlockZ() + (int) (Math.sin(ang) * d);
        w.getChunkAt(x >> 4, z >> 4).load(true);
        int y = Math.max(w.getHighestBlockYAt(x, z), 62);
        Location l = new Location(w, x, y, z);
        generar(t, l);
        return l;
    }

    /** Coloca automáticamente las 3 mazmorras en el mundo principal. */
    public List<String> generarAuto() {
        World w = Bukkit.getWorlds().get(0);
        Location s = w.getSpawnLocation();
        int min = pl.getConfig().getInt("mazmorras.distancia-min", 300);
        int max = pl.getConfig().getInt("mazmorras.distancia-max", 900);
        List<String> out = new ArrayList<>();
        int i = 0;
        for (String t : TIPOS) {
            double ang = Math.PI * 2 * i++ / TIPOS.size() + ThreadLocalRandom.current().nextDouble(-0.4, 0.4);
            int d = ThreadLocalRandom.current().nextInt(min, max + 1);
            int x = s.getBlockX() + (int) (Math.cos(ang) * d), z = s.getBlockZ() + (int) (Math.sin(ang) * d);
            w.getChunkAt(x >> 4, z >> 4).load(true);
            int y = Math.max(w.getHighestBlockYAt(x, z), 62);
            Location l = new Location(w, x, y, z);
            generar(t, l);
            out.add(nombre(t) + " -> X:" + x + " Y:" + y + " Z:" + z);
        }
        return out;
    }

    /** Construye la mazmorra 't' con la entrada en 'l'. */
    public void generar(String t, Location l) {
        World w = l.getWorld();
        int x0 = l.getBlockX(), y0 = l.getBlockY(), z0 = l.getBlockZ();
        Material pared, suelo, pilar, techo, detalle;
        switch (t) {
            case "oni" -> { pared = Material.RED_NETHER_BRICKS; suelo = Material.POLISHED_BLACKSTONE_BRICKS; pilar = Material.CRIMSON_STEM; techo = Material.NETHER_BRICKS; detalle = Material.MAGMA_BLOCK; }
            case "kitsune" -> { pared = Material.SMOOTH_QUARTZ; suelo = Material.CHERRY_PLANKS; pilar = Material.CHERRY_LOG; techo = Material.DEEPSLATE_TILES; detalle = Material.SOUL_SAND; }
            default -> { pared = Material.DEEPSLATE_BRICKS; suelo = Material.MOSSY_COBBLESTONE; pilar = Material.DARK_OAK_LOG; techo = Material.COBBLED_DEEPSLATE; detalle = Material.COBWEB; }
        }
        // Salón principal (21x8x21) hundido 1 bloque, y sala del jefe al norte (17x10x17)
        int hx = 10, hz = 10;
        // plataforma y limpieza
        Construir.caja(w, x0 - hx - 2, y0 - 1, z0 - hz - 2, x0 + hx + 2, y0 - 1, z0 + hz + 2, suelo);
        Construir.cascaron(w, x0 - hx, y0 - 1, z0 - hz, x0 + hx, y0 + 7, z0 + hz, pared, Material.AIR);
        Construir.caja(w, x0 - hx, y0 - 1, z0 - hz, x0 + hx, y0 - 1, z0 + hz, suelo);
        Construir.caja(w, x0 - hx, y0 + 7, z0 - hz, x0 + hx, y0 + 7, z0 + hz, techo);
        // tejado japonés escalonado
        for (int i = 1; i <= 4; i++)
            Construir.caja(w, x0 - hx - 2 + i * 2, y0 + 7 + i, z0 - hz - 2 + i * 2, x0 + hx + 2 - i * 2, y0 + 7 + i, z0 + hz + 2 - i * 2, techo);
        // puerta sur + torii
        Construir.caja(w, x0 - 1, y0, z0 + hz, x0 + 1, y0 + 3, z0 + hz, Material.AIR);
        Construir.torii(w, x0, y0, z0 + hz + 5, true);
        Construir.toro(w, x0 - 4, y0, z0 + hz + 3, false);
        Construir.toro(w, x0 + 4, y0, z0 + hz + 3, false);
        // pilares interiores y linternas
        for (int px : new int[]{-6, 6}) for (int pz : new int[]{-6, 0, 6})
            for (int h = 0; h < 7; h++) Construir.set(w, x0 + px, y0 + h, z0 + pz, pilar);
        for (int px : new int[]{-8, 8}) for (int pz : new int[]{-8, 8}) Construir.toro(w, x0 + px, y0, z0 + pz, t.equals("oni"));
        for (int i = -hx + 2; i <= hx - 2; i += 4) Construir.set(w, x0 + i, y0 - 1, z0, detalle == Material.COBWEB ? Material.MOSS_BLOCK : detalle);
        // spawners
        EntityType sp = switch (t) {
            case "oni" -> EntityType.ZOMBIE;
            case "kitsune" -> EntityType.SKELETON;
            default -> EntityType.SPIDER;
        };
        if (ModPuente.presente()) {
            EntityType m = ModPuente.entidad(t.equals("oni") ? "oni" : t.equals("kitsune") ? "yurei" : "hija_jorogumo");
            if (m != null) sp = m;
        }
        for (int[] c : new int[][]{{-4, -4}, {4, 4}}) {
            Block b = w.getBlockAt(x0 + c[0], y0, z0 + c[1]);
            b.setType(Material.SPAWNER);
            BlockState st = b.getState();
            if (st instanceof CreatureSpawner cs) {
                try { cs.setSpawnedType(sp); } catch (Throwable ex) { cs.setSpawnedType(EntityType.ZOMBIE); }
                cs.setDelay(100);
                cs.update();
            }
        }
        // cofres
        cofre(w.getBlockAt(x0 - hx + 1, y0, z0 - hz + 1), 6);
        cofre(w.getBlockAt(x0 + hx - 1, y0, z0 - hz + 1), 6);
        if (t.equals("arana")) {
            ThreadLocalRandom r = ThreadLocalRandom.current();
            for (int i = 0; i < 25; i++) {
                Block b = w.getBlockAt(x0 + r.nextInt(-hx + 1, hx), y0 + r.nextInt(3, 7), z0 + r.nextInt(-hz + 1, hz));
                if (b.getType() == Material.AIR) b.setType(Material.COBWEB);
            }
        }

        // pasillo y sala del jefe
        int bz = z0 - hz - 9;
        Construir.caja(w, x0 - 1, y0, z0 - hz, x0 + 1, y0 + 3, z0 - hz, Material.AIR);
        Construir.cascaron(w, x0 - 3, y0 - 1, z0 - hz - 1, x0 + 3, y0 + 5, z0 - hz, pared, Material.AIR);
        Construir.caja(w, x0 - 2, y0, z0 - hz - 1, x0 + 2, y0 + 4, z0 - hz, Material.AIR);
        int r = 8;
        Construir.cascaron(w, x0 - r, y0 - 1, bz - r, x0 + r, y0 + 10, bz + r, pared, Material.AIR);
        Construir.caja(w, x0 - r, y0 - 1, bz - r, x0 + r, y0 - 1, bz + r, Material.POLISHED_BLACKSTONE);
        Construir.disco(w, x0, y0 - 1, bz, 6, suelo, detalle == Material.COBWEB ? Material.MOSS_BLOCK : detalle);
        Construir.caja(w, x0 - 2, y0, bz + r, x0 + 2, y0 + 4, bz + r, Material.AIR);
        for (int[] c : new int[][]{{-6, -6}, {6, -6}, {-6, 6}, {6, 6}})
            for (int h = 0; h < 10; h++) Construir.set(w, x0 + c[0], y0 + h, bz + c[1], pilar);
        // altar
        Construir.set(w, x0, y0 - 1, bz, Material.CRYING_OBSIDIAN);
        Construir.set(w, x0, y0, bz - 6, Material.LODESTONE);
        Construir.set(w, x0, y0 + 1, bz - 6, Material.SOUL_LANTERN);
        cofre(w.getBlockAt(x0 - 7, y0, bz - 7), 10);
        cofre(w.getBlockAt(x0 + 7, y0, bz - 7), 10);

        pl.data.mazmorras.put(t, new Location(w, x0 + 0.5, y0, bz + 0.5));
        pl.data.save();
    }

    private void cofre(Block b, int items) {
        b.setType(Material.CHEST);
        if (b.getState() instanceof Chest c) {
            Inventory inv = c.getBlockInventory();
            ThreadLocalRandom r = ThreadLocalRandom.current();
            for (int i = 0; i < items; i++) inv.setItem(r.nextInt(inv.getSize()), pl.items.botinAleatorio());
        }
    }

    private void tick() {
        if (pl.data.mazmorras.isEmpty()) return;
        long cdMs = pl.getConfig().getLong("mazmorras.reaparicion-jefe-minutos", 20) * 60_000L;
        for (Map.Entry<String, Location> e : pl.data.mazmorras.entrySet()) {
            Location altar = e.getValue();
            if (altar.getWorld() == null) continue;
            String jefe = jefe(e.getKey());
            for (Player p : altar.getWorld().getPlayers()) {
                if (pl.bypass(p) && p.getGameMode() != GameMode.SURVIVAL) continue;
                double d2 = p.getLocation().distanceSquared(altar);
                if (d2 < 30 * 30) {
                    Set<String> v = visitadas.computeIfAbsent(p.getUniqueId(), k -> new HashSet<>());
                    if (v.add(e.getKey() + pl.dia())) {
                        Fx.title(p, "&5&l" + nombre(e.getKey()), "&7Algo antiguo duerme aquí...", 10, 50, 20);
                        Fx.sound(p, "mazmorra", Sound.AMBIENT_CAVE, 1f, 0.6f);
                        pl.misiones.progreso(p, "VISITAR_MAZMORRA", e.getKey(), 1);
                    }
                }
                if (d2 < 7 * 7 && jefe != null && !pl.jefes.vivo(jefe)) {
                    Long ult = pl.data.jefeCooldown.get(jefe);
                    if (ult == null || System.currentTimeMillis() - ult > cdMs) {
                        pl.data.jefeCooldown.put(jefe, System.currentTimeMillis() + 24L * 3600_000L); // bloquea hasta que muera
                        pl.jefes.spawn(jefe, altar.clone().add(0, 1, -3));
                    } else if (ult < System.currentTimeMillis()) {
                        long falta = (cdMs - (System.currentTimeMillis() - ult)) / 1000;
                        Fx.actionbar(p, "&7El jefe renacerá en &e" + Fx.time(falta));
                    }
                }
            }
        }
    }
}
