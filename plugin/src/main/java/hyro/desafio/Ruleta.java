package hyro.desafio;

import org.bukkit.*;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

/** Ruleta automática de colores con animación y sonido. */
public class Ruleta {

    public enum Color {
        NARANJA("&6", "CAMBIO DE DIFICULTAD"),
        ROJO("&4", "SUPERFICIE INFECTADA"),
        CELESTE("&b", "MISIÓN"),
        VERDE("&a", "ANUNCIO IMPORTANTE"),
        ROSADO("&d", "MINI EVENTO");
        final String cc, nombre;
        Color(String cc, String nombre) { this.cc = cc; this.nombre = nombre; }
    }

    private final DesafioExtremo pl;
    private boolean auto = false;
    private long siguiente = 0;
    private boolean girando = false;
    private boolean infeccion = false;

    public Ruleta(DesafioExtremo pl) {
        this.pl = pl;
        auto = pl.getConfig().getBoolean("ruleta.auto-guardado", false);
        DesafioExtremo.timer(this::tick, 100L, 20L);
        if (pl.data.iniciado) iniciarAuto();
    }

    public void iniciarAuto() {
        auto = true;
        programar();
    }

    public void detenerAuto() { auto = false; }

    public boolean auto() { return auto; }

    public long segundosParaSiguiente() { return Math.max(0, (siguiente - System.currentTimeMillis()) / 1000); }

    private void programar() {
        int min = pl.getConfig().getInt("ruleta.intervalo-minutos.min", 35);
        int max = pl.getConfig().getInt("ruleta.intervalo-minutos.max", 70);
        siguiente = System.currentTimeMillis() + ThreadLocalRandom.current().nextInt(min, Math.max(min, max) + 1) * 60_000L;
    }

    private void tick() {
        if (!auto || !pl.data.iniciado || girando || infeccion) return;
        if (!pl.abierto() || pl.gulag.enCurso() || pl.fin.enCurso()) return;
        if (Bukkit.getOnlinePlayers().isEmpty()) return;
        if (System.currentTimeMillis() >= siguiente) {
            programar();
            girar(null);
        }
    }

    private Color elegir() {
        Map<Color, Integer> pesos = new EnumMap<>(Color.class);
        int total = 0;
        for (Color c : Color.values()) {
            int w = pl.getConfig().getInt("ruleta.probabilidad." + c.name().toLowerCase(), 20);
            pesos.put(c, w);
            total += w;
        }
        int r = ThreadLocalRandom.current().nextInt(Math.max(1, total));
        for (Map.Entry<Color, Integer> e : pesos.entrySet()) {
            r -= e.getValue();
            if (r < 0) return e.getKey();
        }
        return Color.VERDE;
    }

    /** Gira la ruleta. Si forzado != null cae en ese color. */
    public boolean girar(Color forzado) {
        if (girando) return false;
        girando = true;
        Color res = forzado != null ? forzado : elegir();
        Color[] cs = Color.values();
        // pasos con desaceleración
        int pasos = 26 + res.ordinal();
        long t = 0;
        for (int i = 0; i <= pasos; i++) {
            final int idx = i;
            final boolean ultimo = i == pasos;
            DesafioExtremo.later(() -> {
                Color sel = cs[idx % cs.length];
                StringBuilder sb = new StringBuilder();
                for (Color c : cs) {
                    sb.append(c == sel ? c.cc + "&l[■]" : c.cc + " ■ ").append(' ');
                }
                for (Player p : Bukkit.getOnlinePlayers()) {
                    Fx.title(p, sb.toString().trim(), "&7&o⚙ La Ruleta del Destino gira...", 0, ultimo ? 30 : 10, 0);
                    Fx.sound(p, "ruleta_tick", Sound.BLOCK_NOTE_BLOCK_HAT, 0.8f, 0.8f + (idx % cs.length) * 0.15f);
                }
            }, t);
            t += 1 + (long) (i * i / 60.0);  // cada vez más lento
        }
        final long fin = t + 12;
        DesafioExtremo.later(() -> {
            List<String[]> frames = new ArrayList<>();
            frames.add(new String[]{res.cc + "&l■■■", ""});
            frames.add(new String[]{res.cc + "&l■■■■■■■", ""});
            frames.add(new String[]{"&f&l" + res.name(), ""});
            frames.add(new String[]{res.cc + "&l" + res.name(), res.cc + res.nombre});
            Fx.animate(Bukkit.getOnlinePlayers(), frames, 3, 40);
            Fx.soundAll("ruleta_" + res.name().toLowerCase(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
            for (Player p : Bukkit.getOnlinePlayers()) {
                p.getWorld().spawnParticle(Particle.FIREWORK, p.getLocation().add(0, 2, 0), 30, 0.6, 0.6, 0.6, 0.1);
            }
        }, fin);
        DesafioExtremo.later(() -> {
            girando = false;
            aplicar(res);
        }, fin + 60);
        return true;
    }

    private void aplicar(Color c) {
        switch (c) {
            case NARANJA -> {
                String id = pl.dificultad.activarAleatorio();
                if (id == null) { miniEvento(); return; }
                String[] t = Dificultad.MODS.get(id);
                Fx.titleAll("&6&l⚠ " + t[0].toUpperCase(), "&e&o" + t[1], 10, 80, 20);
                Fx.broadcast("&6&lCAMBIO DE DIFICULTAD: &e" + t[0] + " &7(" + t[1] + ")");
                Fx.soundAll("dificultad", Sound.ENTITY_ELDER_GUARDIAN_CURSE, 1f, 0.8f);
            }
            case ROJO -> infeccion();
            case CELESTE -> pl.misiones.misionRelampago();
            case VERDE -> anuncio();
            case ROSADO -> miniEvento();
        }
    }

    // ------------------------------------------------------------------ VERDE

    private void anuncio() {
        String txt;
        if (!pl.data.anuncios.isEmpty()) {
            txt = pl.data.anuncios.remove(0);
            pl.data.save();
        } else {
            List<String> l = new ArrayList<>(pl.getConfig().getStringList("ruleta.anuncios-por-defecto"));
            // pista de mazmorras
            for (Map.Entry<String, Location> e : pl.data.mazmorras.entrySet()) {
                Location loc = e.getValue();
                l.add("&7Se rumorea que la mazmorra &f" + pl.mazmorras.nombre(e.getKey()) + " &7está cerca de &eX:"
                        + (loc.getBlockX() / 100 * 100) + " Z:" + (loc.getBlockZ() / 100 * 100));
            }
            txt = l.isEmpty() ? "&7Los dioses observan en silencio..." : l.get(ThreadLocalRandom.current().nextInt(l.size()));
        }
        Fx.titleAll("&a&l📜 ANUNCIO", txt, 10, 100, 20);
        Fx.broadcast("&a&lANUNCIO: &f" + txt);
        Fx.soundAll("anuncio", Sound.BLOCK_BELL_USE, 1f, 1f);
    }

    // ------------------------------------------------------------------ ROJO

    public void infeccion() {
        if (infeccion) return;
        infeccion = true;
        int capa = pl.getConfig().getInt("ruleta.rojo.capa", -15);
        int aviso = pl.getConfig().getInt("ruleta.rojo.segundos-aviso", 45);
        int dur = pl.getConfig().getInt("ruleta.rojo.segundos-duracion", 30);
        List<String> mundos = pl.getConfig().getStringList("ruleta.rojo.mundos");
        Fx.titleAll("&4&l⚠ ATENCIÓN HUMANOS ⚠", "&cLa superficie está infectada. ¡Bajen a la capa " + capa + "!", 5, 100, 10);
        Fx.broadcast("&4&lATENCIÓN HUMANOS: &calgo está infectado... &4la superficie&c. Bajen hasta la capa &f" + capa
                + "&c o quien esté por encima &4morirá&c. Tienen &f" + aviso + " segundos&c.");
        BossBar bar = Bukkit.createBossBar(Fx.c("&4&l☣ INFECCIÓN EN " + aviso + "s ☣"), BarColor.RED, BarStyle.SEGMENTED_20);
        for (Player p : Bukkit.getOnlinePlayers()) bar.addPlayer(p);
        final int[] s = {aviso};
        final Set<UUID> afectados = new HashSet<>();
        final org.bukkit.scheduler.BukkitTask[] task = new org.bukkit.scheduler.BukkitTask[1];
        task[0] = DesafioExtremo.timer(() -> {
            for (Player p : Bukkit.getOnlinePlayers()) if (!bar.getPlayers().contains(p)) bar.addPlayer(p);
            if (s[0] > 0) {
                bar.setTitle(Fx.c("&4&l☣ LA INFECCIÓN LLEGA EN " + s[0] + "s ☣ &7(baja a Y " + capa + ")"));
                bar.setProgress(Math.max(0, Math.min(1, s[0] / (double) aviso)));
                if (s[0] <= 10 || s[0] % 5 == 0) Fx.soundAll("alarma", Sound.BLOCK_NOTE_BLOCK_BIT, 1f, s[0] <= 10 ? 1.6f : 0.6f);
                if (s[0] <= 5) Fx.titleAll("&4&l" + s[0], "&c¡BAJEN YA!", 0, 25, 0);
            } else if (s[0] > -dur) {
                int quedan = dur + s[0];
                bar.setTitle(Fx.c("&4&l☣ SUPERFICIE INFECTADA ☣ &c" + quedan + "s"));
                bar.setProgress(Math.max(0, Math.min(1, quedan / (double) dur)));
                if (s[0] == 0) {
                    Fx.titleAll("&4&l☣ INFECCIÓN ☣", "&cQuien esté arriba de la capa " + capa + " morirá", 0, 40, 10);
                    Fx.soundAll("infeccion", Sound.ENTITY_WITHER_SPAWN, 0.8f, 0.5f);
                }
                for (Player p : Bukkit.getOnlinePlayers()) {
                    if (pl.bypass(p) || pl.gulag.participa(p) || p.getGameMode() == GameMode.SPECTATOR || p.getGameMode() == GameMode.CREATIVE) continue;
                    if (!mundos.isEmpty() && !mundos.contains(p.getWorld().getName())) continue;
                    afectados.add(p.getUniqueId());
                    p.getWorld().spawnParticle(Particle.SCULK_SOUL, p.getLocation().add(0, 1, 0), 10, 1, 1, 1, 0.02);
                    if (p.getLocation().getY() > capa && !p.isDead()) {
                        p.getWorld().spawnParticle(Particle.DAMAGE_INDICATOR, p.getLocation().add(0, 1, 0), 10);
                        p.setHealth(0);
                    }
                }
            } else {
                bar.removeAll();
                infeccion = false;
                Fx.titleAll("&a&l✔ LA INFECCIÓN SE DISIPA", "&7Los supervivientes pueden volver a la superficie", 5, 60, 10);
                Fx.soundAll("infeccion_fin", Sound.BLOCK_BEACON_POWER_SELECT, 1f, 1f);
                for (Player p : Bukkit.getOnlinePlayers()) {
                    if (afectados.contains(p.getUniqueId()) && !p.isDead()) pl.misiones.progreso(p, "SOBREVIVIR_INFECCION", null, 1);
                }
                task[0].cancel();
            }
            s[0]--;
        }, 20L, 20L);
    }

    // ------------------------------------------------------------------ ROSADO

    public void miniEvento() {
        List<String> tipos = new ArrayList<>(List.of("lluvia", "luna", "kitsune", "amaterasu", "oni"));
        String t = tipos.get(ThreadLocalRandom.current().nextInt(tipos.size()));
        miniEvento(t);
    }

    public void miniEvento(String t) {
        Fx.soundAll("mini_evento", Sound.ENTITY_PLAYER_LEVELUP, 1f, 0.6f);
        switch (t) {
            case "lluvia" -> {
                Fx.titleAll("&d&l✦ LLUVIA DE RELIQUIAS ✦", "&fLos dioses arrojan tesoros del cielo", 10, 70, 20);
                final int[] n = {0};
                final org.bukkit.scheduler.BukkitTask[] task = new org.bukkit.scheduler.BukkitTask[1];
                task[0] = DesafioExtremo.timer(() -> {
                    if (++n[0] > 30) { task[0].cancel(); return; }
                    for (Player p : vivos()) {
                        Location l = p.getLocation().add(ThreadLocalRandom.current().nextInt(-12, 13), 25, ThreadLocalRandom.current().nextInt(-12, 13));
                        Item it = p.getWorld().dropItem(l, pl.items.botinAleatorio());
                        it.setGlowing(true);
                        p.getWorld().spawnParticle(Particle.END_ROD, l, 5, 0.2, 0.2, 0.2, 0.01);
                    }
                }, 0L, 40L);
            }
            case "luna" -> {
                Fx.titleAll("&4&l☾ LUNA DE SANGRE ☾", "&cLos yōkai salen en masa durante 3 minutos", 10, 70, 20);
                World w = Bukkit.getWorlds().get(0);
                w.setTime(18000);
                final int[] n = {0};
                final org.bukkit.scheduler.BukkitTask[] task = new org.bukkit.scheduler.BukkitTask[1];
                task[0] = DesafioExtremo.timer(() -> {
                    if (++n[0] > 18) { task[0].cancel(); Fx.broadcast("&7La Luna de Sangre se oculta."); return; }
                    for (Player p : vivos()) {
                        if (p.getWorld().getEnvironment() != World.Environment.NORMAL) continue;
                        for (int i = 0; i < 2; i++) pl.yokai.spawnAleatorio(cerca(p, 8, 16));
                    }
                }, 0L, 200L);
            }
            case "kitsune" -> {
                Fx.titleAll("&6&l🦊 CAZA DEL KITSUNE DORADO", "&eUn zorro sagrado apareció. ¡Quien lo cace gana un tesoro!", 10, 80, 20);
                List<Player> v = vivos();
                if (v.isEmpty()) return;
                Player p = v.get(ThreadLocalRandom.current().nextInt(v.size()));
                Location l = cerca(p, 30, 60);
                pl.yokai.spawnKitsuneDorado(l);
                Fx.broadcast("&6El Kitsune Dorado fue visto cerca de &e" + p.getName() + "&6 (X:" + l.getBlockX() + " Z:" + l.getBlockZ() + ")");
            }
            case "amaterasu" -> {
                Fx.titleAll("&e&l☀ BENDICIÓN DE AMATERASU", "&fFuerza y regeneración por 2 minutos", 10, 70, 20);
                for (Player p : vivos()) {
                    p.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 20 * 120, 0));
                    p.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 20 * 120, 0));
                    p.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, p.getLocation().add(0, 1, 0), 40, 0.5, 1, 0.5, 0.2);
                }
            }
            case "oni" -> {
                Fx.titleAll("&c&l👹 INVASIÓN ONI 👹", "&7Hordas de Oni marchan hacia vosotros", 10, 70, 20);
                for (Player p : vivos()) {
                    if (p.getWorld().getEnvironment() == World.Environment.THE_END) continue;
                    for (int i = 0; i < 3; i++) pl.yokai.spawn("oni", cerca(p, 10, 18));
                }
            }
            default -> {}
        }
    }

    public List<Player> vivos() {
        List<Player> l = new ArrayList<>();
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (pl.bypass(p) || pl.gulag.participa(p) || p.getGameMode() == GameMode.SPECTATOR) continue;
            l.add(p);
        }
        return l;
    }

    public static Location cerca(Player p, int min, int max) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        double ang = r.nextDouble(Math.PI * 2);
        double d = r.nextDouble(min, max);
        Location l = p.getLocation().clone().add(new Vector(Math.cos(ang) * d, 0, Math.sin(ang) * d));
        World w = p.getWorld();
        if (w.getEnvironment() == World.Environment.NORMAL && p.getLocation().getY() > 50) {
            l.setY(w.getHighestBlockYAt(l) + 1);
        } else {
            l.setY(p.getLocation().getY());
            for (int i = 0; i < 6 && !l.getBlock().isPassable(); i++) l.add(0, 1, 0);
        }
        return l;
    }

    @SuppressWarnings("unused")
    private static ItemStack nada() { return null; }
}
