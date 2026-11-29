package hyro.desafio;

import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.Lantern;
import org.bukkit.generator.ChunkGenerator;

import java.util.Random;

/** Mundos vacíos y construcciones (arenas, torii, linternas, mazmorras). */
public final class Construir {
    private Construir() {}

    public static class Vacio extends ChunkGenerator {
        @Override public boolean shouldGenerateNoise() { return false; }
        @Override public boolean shouldGenerateSurface() { return false; }
        @Override public boolean shouldGenerateCaves() { return false; }
        @Override public boolean shouldGenerateDecorations() { return false; }
        @Override public boolean shouldGenerateMobs() { return false; }
        @Override public boolean shouldGenerateStructures() { return false; }
        @Override public Location getFixedSpawnLocation(World world, Random random) {
            return new Location(world, 0.5, 101, 0.5);
        }
    }

    /** Crea (o carga) un mundo vacío. Si el servidor no lo permite, devuelve el mundo principal. */
    public static World mundoVacio(String nombre) {
        World w = Bukkit.getWorld(nombre);
        if (w != null) return w;
        try {
            WorldCreator wc = new WorldCreator(nombre);
            wc.generator(new Vacio());
            wc.type(WorldType.FLAT);
            wc.generateStructures(false);
            w = wc.createWorld();
            if (w != null) {
                w.setGameRule(GameRule.DO_MOB_SPAWNING, false);
                w.setGameRule(GameRule.DO_DAYLIGHT_CYCLE, false);
                w.setGameRule(GameRule.DO_WEATHER_CYCLE, false);
                w.setGameRule(GameRule.ANNOUNCE_ADVANCEMENTS, false);
                w.setGameRule(GameRule.KEEP_INVENTORY, true);
                w.setTime(nombre.contains("final") ? 18000 : 13000);
                w.setDifficulty(Difficulty.HARD);
                return w;
            }
        } catch (Throwable t) {
            DesafioExtremo.get().getLogger().warning("No se pudo crear el mundo " + nombre + " (" + t + "). Se usará el mundo principal en el cielo.");
        }
        return null;
    }

    public static void set(World w, int x, int y, int z, Material m) {
        w.getBlockAt(x, y, z).setType(m, false);
    }

    public static void set(World w, int x, int y, int z, BlockData d) {
        w.getBlockAt(x, y, z).setBlockData(d, false);
    }

    public static void caja(World w, int x1, int y1, int z1, int x2, int y2, int z2, Material m) {
        for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++)
            for (int y = Math.min(y1, y2); y <= Math.max(y1, y2); y++)
                for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++)
                    set(w, x, y, z, m);
    }

    /** Caja hueca (paredes, suelo y techo). */
    public static void cascaron(World w, int x1, int y1, int z1, int x2, int y2, int z2, Material pared, Material dentro) {
        caja(w, x1, y1, z1, x2, y2, z2, pared);
        if (dentro != null) caja(w, x1 + 1, y1 + 1, z1 + 1, x2 - 1, y2 - 1, z2 - 1, dentro);
    }

    public static void disco(World w, int cx, int y, int cz, int r, Material a, Material b) {
        for (int x = -r; x <= r; x++)
            for (int z = -r; z <= r; z++) {
                double d = Math.sqrt(x * x + z * z);
                if (d <= r + 0.3) {
                    Material m = (b != null && ((int) d) % 4 == 0) ? b : a;
                    set(w, cx + x, y, cz + z, m);
                }
            }
    }

    public static void anillo(World w, int cx, int y1, int y2, int cz, int r, Material m) {
        for (int x = -r - 1; x <= r + 1; x++)
            for (int z = -r - 1; z <= r + 1; z++) {
                double d = Math.sqrt(x * x + z * z);
                if (d > r - 0.5 && d <= r + 0.6)
                    for (int y = y1; y <= y2; y++) set(w, cx + x, y, cz + z, m);
            }
    }

    /** Puerta torii roja orientada en X. */
    public static void torii(World w, int x, int y, int z, boolean ejeX) {
        int[] o = {-3, 3};
        for (int off : o) {
            for (int h = 0; h < 6; h++) {
                if (ejeX) set(w, x + off, y + h, z, Material.RED_CONCRETE);
                else set(w, x, y + h, z + off, Material.RED_CONCRETE);
            }
        }
        for (int i = -4; i <= 4; i++) {
            if (ejeX) {
                set(w, x + i, y + 6, z, Material.BLACK_CONCRETE);
                if (Math.abs(i) <= 3) set(w, x + i, y + 4, z, Material.RED_CONCRETE);
            } else {
                set(w, x, y + 6, z + i, Material.BLACK_CONCRETE);
                if (Math.abs(i) <= 3) set(w, x, y + 4, z + i, Material.RED_CONCRETE);
            }
        }
        if (ejeX) { set(w, x - 5, y + 6, z, Material.DARK_OAK_SLAB); set(w, x + 5, y + 6, z, Material.DARK_OAK_SLAB); }
        else { set(w, x, y + 6, z - 5, Material.DARK_OAK_SLAB); set(w, x, y + 6, z + 5, Material.DARK_OAK_SLAB); }
    }

    /** Linterna de piedra japonesa (tōrō). */
    public static void toro(World w, int x, int y, int z, boolean alma) {
        set(w, x, y, z, Material.STONE_BRICK_WALL);
        set(w, x, y + 1, z, Material.STONE_BRICK_WALL);
        set(w, x, y + 2, z, Material.CHISELED_STONE_BRICKS);
        Material lm = alma ? Material.SOUL_LANTERN : Material.LANTERN;
        BlockData bd = Bukkit.createBlockData(lm);
        if (bd instanceof Lantern) ((Lantern) bd).setHanging(false);
        set(w, x, y + 3, z, bd);
        set(w, x, y + 4, z, Material.STONE_BRICK_SLAB);
    }

    /** Árbol de cerezo seco/maldito decorativo. */
    public static void cerezoMuerto(World w, int x, int y, int z, Random r) {
        int h = 4 + r.nextInt(3);
        for (int i = 0; i < h; i++) set(w, x, y + i, z, Material.CHERRY_LOG);
        for (int dx = -2; dx <= 2; dx++)
            for (int dz = -2; dz <= 2; dz++)
                for (int dy = 0; dy <= 1; dy++)
                    if (r.nextInt(3) > 0 && Math.abs(dx) + Math.abs(dz) < 4)
                        set(w, x + dx, y + h + dy, z + dz, r.nextBoolean() ? Material.CHERRY_LEAVES : Material.NETHER_WART_BLOCK);
    }

    public static Block bloque(Location l, BlockFace f) { return l.getBlock().getRelative(f); }
}
