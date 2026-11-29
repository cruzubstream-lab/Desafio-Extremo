package hyro.desafio;

import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.AreaEffectCloud;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.PotionSplashEvent;
import org.bukkit.projectiles.ProjectileSource;

import java.util.concurrent.ThreadLocalRandom;

/** PvP automático: se activa y desactiva solo, con duraciones aleatorias. */
public class Pvp implements Listener {
    private final DesafioExtremo pl;
    private boolean activo = false;
    private boolean auto = false;     // PvP automático encendido
    private boolean manual = false;   // el staff lo fijó a mano (pausa el automático)
    private long cambiaEn = 0; // epoch ms

    public Pvp(DesafioExtremo pl) {
        this.pl = pl;
        Bukkit.getPluginManager().registerEvents(this, pl);
        DesafioExtremo.timer(this::tick, 40L, 20L);
        if (pl.data.iniciado) iniciar();
    }

    public void iniciar() {
        activo = false;
        auto = true;
        manual = false;
        programar();
    }

    public boolean activo() { return activo; }

    private void programar() {
        String base = activo ? "pvp.activo-minutos" : "pvp.inactivo-minutos";
        int min = pl.getConfig().getInt(base + ".min", activo ? 15 : 1);
        int max = pl.getConfig().getInt(base + ".max", activo ? 25 : 60);
        int mins = ThreadLocalRandom.current().nextInt(min, Math.max(min, max) + 1);
        cambiaEn = System.currentTimeMillis() + mins * 60_000L;
    }

    public boolean auto() { return auto && !manual; }

    public long segundosParaCambio() { return Math.max(0, (cambiaEn - System.currentTimeMillis()) / 1000); }

    /** Fija el PvP a mano (pausa el automático hasta que se reanude). */
    public void fijar(boolean on) {
        manual = true;
        if (activo != on) cambiar(on);
    }

    public void reanudarAuto() {
        auto = true;
        manual = false;
        programar();
    }

    public void detenerAuto() { auto = false; }

    private void tick() {
        if (!(pl.data.iniciado || auto) || manual || !auto || !pl.getConfig().getBoolean("pvp.automatico", true) || pl.fin.enCurso()) return;
        long left = cambiaEn - System.currentTimeMillis();
        if (activo && left <= 10_000 && left > 9_000) Fx.broadcast("&aEl PvP se desactiva en 10 segundos...");
        if (left <= 0) cambiar(!activo);
    }

    public void cambiar(boolean on) {
        activo = on;
        programar();
        if (on) {
            Fx.animate(Bukkit.getOnlinePlayers(), java.util.List.of(
                    new String[]{"&4⚔", ""}, new String[]{"&c&l⚔ PVP ⚔", ""},
                    new String[]{"&4&l⚔ PVP ACTIVADO ⚔", "&7Nadie está a salvo..."}), 4, 50);
            Fx.soundAll("pvp_on", Sound.ENTITY_ENDER_DRAGON_GROWL, 0.7f, 1.3f);
        } else {
            Fx.titleAll("&a&l☮ PVP DESACTIVADO", "&7Respira... por ahora", 5, 40, 10);
            Fx.soundAll("pvp_off", Sound.BLOCK_BEACON_DEACTIVATE, 1f, 1f);
        }
    }

    public String texto(Player p) {
        if (pl.gulag.participa(p)) return Fx.c("&4&lPVP GULAG");
        if (pl.fin.enCurso()) return Fx.c(pl.fin.pvpForzado() ? "&4&lPVP FINAL" : "&6&lJEFE FINAL");
        return Fx.c(activo ? "&c&lPVP Activado" : "&aPVP Desactivado");
    }

    private Player atacante(Entity d) {
        if (d instanceof Player) return (Player) d;
        if (d instanceof Projectile) {
            ProjectileSource s = ((Projectile) d).getShooter();
            if (s instanceof Player) return (Player) s;
        }
        if (d instanceof TNTPrimed && ((TNTPrimed) d).getSource() instanceof Player) return (Player) ((TNTPrimed) d).getSource();
        if (d instanceof AreaEffectCloud && ((AreaEffectCloud) d).getSource() instanceof Player) return (Player) ((AreaEffectCloud) d).getSource();
        return null;
    }

    public boolean permitido(Player victima) {
        if (pl.gulag.participa(victima)) return pl.gulag.pvpPermitido();
        if (pl.estructuras != null && pl.estructuras.spawnSinPvp(victima.getLocation()) && !pl.fin.enCurso()) return false;
        if (pl.fin.enCurso() && pl.fin.esParticipante(victima)) return pl.fin.pvpForzado();
        if (!pl.data.iniciado) return true;
        return activo;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent e) {
        if (!(e.getEntity() instanceof Player)) return;
        Player a = atacante(e.getDamager());
        if (a == null || a.equals(e.getEntity())) return;
        if (!permitido((Player) e.getEntity())) {
            e.setCancelled(true);
            Fx.actionbar(a, "&aEl PvP está desactivado ahora.");
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onSplash(PotionSplashEvent e) {
        if (!(e.getPotion().getShooter() instanceof Player)) return;
        for (org.bukkit.entity.LivingEntity le : e.getAffectedEntities()) {
            if (le instanceof Player && le != e.getPotion().getShooter() && !permitido((Player) le)) {
                boolean bad = e.getPotion().getEffects().stream().anyMatch(pe ->
                        pe.getType().equals(org.bukkit.potion.PotionEffectType.POISON)
                                || pe.getType().equals(org.bukkit.potion.PotionEffectType.INSTANT_DAMAGE)
                                || pe.getType().equals(org.bukkit.potion.PotionEffectType.WEAKNESS)
                                || pe.getType().equals(org.bukkit.potion.PotionEffectType.SLOWNESS));
                if (bad) e.setIntensity(le, 0);
            }
        }
    }
}
