package hyro.desafio;

import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.Sign;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.sign.Side;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.GZIPInputStream;

/**
 * Construye el spawn (diseño en estructuras/spawn.txt.gz) por partes para no dar lag,
 * y protege el spawn y las mazmorras.
 */
public class Estructuras implements Listener {

    private final DesafioExtremo pl;
    private boolean construyendo = false;

    public Estructuras(DesafioExtremo pl) {
        this.pl = pl;
        Bukkit.getPluginManager().registerEvents(this, pl);
    }

    public boolean construyendo() { return construyendo; }

    /** Punto central del spawn guardado (o null si aún no se construyó). */
    public Location centro() { return pl.data.spawnCentro; }

    // ------------------------------------------------------------------ construcción

    private interface Paso { void hacer(); }

    /** Elige una altura razonable (mediana del terreno) alrededor de x,z. */
    private int alturaMediana(World w, int cx, int cz, int r) {
        List<Integer> hs = new ArrayList<>();
        for (int x = -r; x <= r; x += 4)
            for (int z = -r; z <= r; z += 4) {
                if (x * x + z * z > r * r) continue;
                hs.add(w.getHighestBlockYAt(cx + x, cz + z, HeightMap.MOTION_BLOCKING_NO_LEAVES));
            }
        Collections.sort(hs);
        int h = hs.isEmpty() ? 64 : hs.get(hs.size() / 2);
        return Math.max(w.getSeaLevel() + 1, Math.min(h, 110));
    }

    public void construirSpawn(Location donde, CommandSender quien) {
        if (construyendo) { Fx.msg(quien, "&cYa se está construyendo algo, espera."); return; }
        World w = donde.getWorld();
        int cx = donde.getBlockX(), cz = donde.getBlockZ();
        int cy = alturaMediana(w, cx, cz, 30);

        List<String> lineas = new ArrayList<>();
        try (InputStream in = pl.getResource("estructuras/spawn.txt.gz")) {
            if (in == null) { Fx.msg(quien, "&cNo encuentro el diseño del spawn dentro del plugin."); return; }
            BufferedReader br = new BufferedReader(new InputStreamReader(new GZIPInputStream(in), StandardCharsets.UTF_8));
            String l;
            while ((l = br.readLine()) != null) if (!l.isBlank()) lineas.add(l);
        } catch (Exception ex) {
            Fx.msg(quien, "&cError leyendo el diseño: " + ex.getMessage());
            return;
        }

        int radioLimpiar = 34, alto = 45, radioCimiento = 33, prof = 14;
        BlockData cimiento = Bukkit.createBlockData(Material.STONE);
        int[] spawn = {0, 1, 15, 180};
        Map<Integer, BlockData> paleta = new HashMap<>();
        List<int[]> bloques = new ArrayList<>();
        List<String> carteles = new ArrayList<>();
        for (String l : lineas) {
            String[] a = l.split(" ", 5);
            switch (a[0]) {
                case "LIMPIAR" -> { radioLimpiar = Integer.parseInt(a[1]); alto = Integer.parseInt(a[2]); }
                case "CIMIENTO" -> { radioCimiento = Integer.parseInt(a[1]); prof = Integer.parseInt(a[2]); cimiento = Bukkit.createBlockData(a[3]); }
                case "SPAWN" -> spawn = new int[]{Integer.parseInt(a[1]), Integer.parseInt(a[2]), Integer.parseInt(a[3]), Integer.parseInt(a[4])};
                case "P" -> {
                    String datos = l.substring(l.indexOf(' ', 2) + 1);
                    try { paleta.put(Integer.parseInt(a[1]), Bukkit.createBlockData(datos)); }
                    catch (Exception ex) { pl.getLogger().warning("Bloque no válido en el diseño: " + datos); }
                }
                case "B" -> bloques.add(new int[]{Integer.parseInt(a[1]), Integer.parseInt(a[2]), Integer.parseInt(a[3]), Integer.parseInt(a[4])});
                case "S" -> carteles.add(l);
                default -> {}
            }
        }

        // cola de trabajo
        List<Paso> pasos = new ArrayList<>();
        final int rl = radioLimpiar, al = alto, rc = radioCimiento, pf = prof;
        final BlockData cim = cimiento;
        final BlockData pasto = Bukkit.createBlockData(Material.GRASS_BLOCK);
        final BlockData aire = Bukkit.createBlockData(Material.AIR);
        for (int x = -rl; x <= rl; x++) {
            for (int z = -rl; z <= rl; z++) {
                double d = Math.sqrt(x * x + z * z);
                if (d > rl + 0.4) continue;
                final int fx = cx + x, fz = cz + z;
                final boolean dentro = d <= rc;
                pasos.add(() -> {
                    for (int y = 1; y <= al; y++) {
                        Block b = w.getBlockAt(fx, cy + y, fz);
                        if (!b.getType().isAir()) b.setBlockData(aire, false);
                    }
                    if (dentro) {
                        for (int y = 0; y >= -pf; y--) {
                            Block b = w.getBlockAt(fx, cy + y, fz);
                            Material m = b.getType();
                            if (y < 0 && m.isSolid() && !Tag.LEAVES.isTagged(m) && !Tag.LOGS.isTagged(m)) break;
                            b.setBlockData(y == 0 ? pasto : cim, false);
                        }
                    } else {
                        Block b = w.getBlockAt(fx, cy, fz);
                        if (!b.getType().isSolid() || Tag.LEAVES.isTagged(b.getType())) b.setBlockData(pasto, false);
                    }
                });
            }
        }
        for (int[] b : bloques) {
            BlockData bd = paleta.get(b[3]);
            if (bd == null) continue;
            pasos.add(() -> w.getBlockAt(cx + b[0], cy + b[1], cz + b[2]).setBlockData(bd, false));
        }
        for (String c : carteles) {
            String[] p = c.substring(2).split("\\|");
            String[] xyz = p[0].trim().split(" ");
            int x = Integer.parseInt(xyz[0]), y = Integer.parseInt(xyz[1]), z = Integer.parseInt(xyz[2]);
            pasos.add(() -> {
                Block b = w.getBlockAt(cx + x, cy + y, cz + z);
                if (b.getState() instanceof Sign sg) {
                    for (int i = 1; i < p.length && i <= 4; i++) sg.getSide(Side.FRONT).setLine(i - 1, p[i]);
                    sg.setWaxed(true);
                    sg.update(true, false);
                }
            });
        }
        final int[] sp = spawn;
        pasos.add(() -> {
            Location s = new Location(w, cx + sp[0] + 0.5, cy + sp[1], cz + sp[2] + 0.5, sp[3], 0);
            w.setSpawnLocation(s);
            w.setGameRule(GameRule.SPAWN_RADIUS, 0);
            pl.data.spawnCentro = new Location(w, cx, cy, cz);
            pl.data.save();
        });

        construyendo = true;
        int porTick = pl.getConfig().getInt("estructuras.bloques-por-tick", 400);
        int total = pasos.size();
        Fx.msg(quien, "&eConstruyendo el spawn en &fX:" + cx + " Y:" + cy + " Z:" + cz + "&e... (" + total + " pasos)");
        final int[] i = {0};
        final int[] ultimo = {-1};
        final org.bukkit.scheduler.BukkitTask[] tarea = new org.bukkit.scheduler.BukkitTask[1];
        tarea[0] = DesafioExtremo.timer(() -> {
            int fin = Math.min(total, i[0] + porTick);
            for (; i[0] < fin; i[0]++) {
                try { pasos.get(i[0]).hacer(); } catch (Throwable ignored) {}
            }
            int pct = (int) (100L * i[0] / Math.max(1, total));
            if (pct / 10 != ultimo[0]) {
                ultimo[0] = pct / 10;
                for (Player p : Bukkit.getOnlinePlayers()) if (p.hasPermission("desafio.admin")) Fx.actionbar(p, "&eConstruyendo spawn: &f" + pct + "%");
            }
            if (i[0] >= total) {
                tarea[0].cancel();
                construyendo = false;
                Fx.msg(quien, "&a¡Spawn construido! &7Usa &f/desafio spawn tp &7para verlo.");
            }
        }, 1L, 1L);
    }

    // ------------------------------------------------------------------ protección

    private boolean enSpawn(Location l, double radio) {
        Location c = centro();
        if (c == null || l.getWorld() == null || !l.getWorld().equals(c.getWorld())) return false;
        double dx = l.getX() - c.getX(), dz = l.getZ() - c.getZ();
        return dx * dx + dz * dz <= radio * radio;
    }

    public boolean enSpawn(Location l) { return enSpawn(l, pl.getConfig().getDouble("estructuras.radio-proteccion", 36)); }

    public boolean spawnSinPvp(Location l) {
        double r = pl.getConfig().getDouble("estructuras.radio-sin-pvp", 24);
        return r > 0 && enSpawn(l, r);
    }

    /** ¿El bloque está dentro de una mazmorra? */
    public boolean enMazmorra(Location l) {
        for (Location altar : pl.data.mazmorras.values()) {
            if (altar.getWorld() == null || !altar.getWorld().equals(l.getWorld())) continue;
            int x0 = altar.getBlockX(), bz = altar.getBlockZ(), y0 = altar.getBlockY();
            if (l.getBlockX() >= x0 - 13 && l.getBlockX() <= x0 + 13 && l.getBlockY() >= y0 - 2 && l.getBlockY() <= y0 + 16
                    && l.getBlockZ() >= bz - 10 && l.getBlockZ() <= bz + 36) return true;
        }
        return false;
    }

    private boolean protegido(Location l) { return enSpawn(l) || enMazmorra(l); }

    private boolean libre(Player p) { return p.hasPermission("desafio.admin") || p.isOp(); }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        if (libre(e.getPlayer()) || !protegido(e.getBlock().getLocation())) return;
        if (e.getBlock().getType() == Material.COBWEB && enMazmorra(e.getBlock().getLocation())) return;
        e.setCancelled(true);
        Fx.actionbar(e.getPlayer(), "&cZona protegida.");
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        if (libre(e.getPlayer()) || !protegido(e.getBlock().getLocation())) return;
        e.setCancelled(true);
        Fx.actionbar(e.getPlayer(), "&cZona protegida.");
    }

    @EventHandler(ignoreCancelled = true)
    public void onBucket(PlayerBucketEmptyEvent e) {
        if (!libre(e.getPlayer()) && protegido(e.getBlock().getLocation())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBucketFill(PlayerBucketFillEvent e) {
        if (!libre(e.getPlayer()) && protegido(e.getBlock().getLocation())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onExplode(EntityExplodeEvent e) { e.blockList().removeIf(b -> protegido(b.getLocation())); }

    @EventHandler(ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent e) { e.blockList().removeIf(b -> protegido(b.getLocation())); }

    @EventHandler(ignoreCancelled = true)
    public void onBurn(BlockBurnEvent e) { if (protegido(e.getBlock().getLocation())) e.setCancelled(true); }

    @EventHandler(ignoreCancelled = true)
    public void onSpread(BlockSpreadEvent e) {
        if (e.getSource().getType() == Material.FIRE && protegido(e.getBlock().getLocation())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onIgnite(BlockIgniteEvent e) {
        if (protegido(e.getBlock().getLocation()) && (e.getPlayer() == null || !libre(e.getPlayer()))) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onFlow(BlockFromToEvent e) {
        if (!protegido(e.getBlock().getLocation()) && protegido(e.getToBlock().getLocation())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onMobSpawn(CreatureSpawnEvent e) {
        if (e.getSpawnReason() == CreatureSpawnEvent.SpawnReason.NATURAL && e.getEntity() instanceof org.bukkit.entity.Monster
                && enSpawn(e.getLocation())) e.setCancelled(true);
    }

    // ------------------------------------------------------------------ sellos de las mazmorras

    /** Coloca el sello en la entrada de la mazmorra (está cerrada hasta su día). */
    public void sellar(String tipo) {
        Location altar = pl.data.mazmorras.get(tipo);
        if (altar == null || altar.getWorld() == null) return;
        int x0 = altar.getBlockX(), y0 = altar.getBlockY(), zPuerta = altar.getBlockZ() + 29;
        World w = altar.getWorld();
        for (int x = x0 - 1; x <= x0 + 1; x++)
            for (int y = y0; y <= y0 + 3; y++)
                w.getBlockAt(x, y, zPuerta).setType((x + y) % 2 == 0 ? Material.CRYING_OBSIDIAN : Material.CHISELED_POLISHED_BLACKSTONE, false);
        w.getBlockAt(x0, y0 + 4, zPuerta + 1).setType(Material.SOUL_LANTERN, false);
        pl.data.anunciados.add("sellada_" + tipo);
        pl.data.save();
    }

    public boolean sellada(String tipo) { return pl.data.anunciados.contains("sellada_" + tipo); }

    public void abrir(String tipo) {
        Location altar = pl.data.mazmorras.get(tipo);
        if (altar == null || altar.getWorld() == null) return;
        int x0 = altar.getBlockX(), y0 = altar.getBlockY(), zPuerta = altar.getBlockZ() + 29;
        World w = altar.getWorld();
        for (int x = x0 - 1; x <= x0 + 1; x++)
            for (int y = y0; y <= y0 + 3; y++) w.getBlockAt(x, y, zPuerta).setType(Material.AIR, false);
        Location p = new Location(w, x0 + 0.5, y0 + 1.5, zPuerta + 0.5);
        w.spawnParticle(Particle.SOUL_FIRE_FLAME, p, 120, 1, 1.5, 0.3, 0.05);
        w.strikeLightningEffect(p);
        pl.data.anunciados.remove("sellada_" + tipo);
        pl.data.save();
    }
}
