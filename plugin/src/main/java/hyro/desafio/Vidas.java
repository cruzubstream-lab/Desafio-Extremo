package hyro.desafio;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;

import java.util.ArrayList;
import java.util.List;

/** Sistema de vidas: muertes, conservación de inventario, baneo y animación de muerte. */
public class Vidas implements Listener {
    private final DesafioExtremo pl;

    public Vidas(DesafioExtremo pl) {
        this.pl = pl;
        Bukkit.getPluginManager().registerEvents(this, pl);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDeath(PlayerDeathEvent e) {
        Player p = e.getEntity();
        if (!pl.data.iniciado || pl.bypass(p)) return;
        e.setDeathMessage(null);
        if (pl.gulag.participa(p)) return;          // el gulag gestiona sus propias muertes
        if (pl.fin.enCurso() && pl.fin.esParticipante(p)) {
            pl.fin.muere(p, e);
            return;
        }
        Player killer = p.getKiller();
        if (killer != null && !killer.equals(p)) {
            pl.data.get(killer).kills++;
            pl.misiones.progreso(killer, "MATAR_JUGADOR", null, 1);
        }

        Data.PJ pj = pl.data.get(p);
        pj.vidas = Math.max(0, pj.vidas - 1);
        Location loc = p.getLocation();
        if (loc.getWorld() != null) {
            loc.getWorld().strikeLightningEffect(loc);
            loc.getWorld().spawnParticle(Particle.SOUL, loc.clone().add(0, 1, 0), 60, 0.6, 1, 0.6, 0.05);
        }

        if (pj.vidas > 0) {
            // no pierde nada
            e.setKeepInventory(true);
            e.getDrops().clear();
            e.setKeepLevel(true);
            e.setDroppedExp(0);
            animacionMuerte(p.getName(), "&7Le queda" + (pj.vidas == 1 ? " &c1 vida" : "n &c" + pj.vidas + " vidas"), false);
        } else {
            // última vida: lo pierde todo
            e.setKeepInventory(false);
            e.setKeepLevel(false);
            boolean puedeGulag = !pl.data.gulagHecho && pl.getConfig().getBoolean("gulag.activo", true);
            pj.estado = puedeGulag ? Data.Estado.MUERTO : Data.Estado.ELIMINADO;
            animacionMuerte(p.getName(), puedeGulag ? "&cPerdió todas sus vidas · &4Irá al GULAG" : "&4&lELIMINADO DEL DESAFÍO", true);
            String msg = puedeGulag
                    ? pl.getConfig().getString("mensajes.muerto").replace("%dia%", String.valueOf(pl.getConfig().getInt("gulag.dia", 5)))
                    : pl.getConfig().getString("mensajes.eliminado");
            DesafioExtremo.later(() -> {
                if (p.isOnline()) p.kickPlayer(Fx.c(msg));
            }, 70L);
        }
        pl.data.save();
    }

    /** Animación + sonido que ven todos cuando alguien muere. */
    public void animacionMuerte(String nombre, String sub, boolean definitiva) {
        String color = definitiva ? "&4&l" : "&c&l";
        String texto = nombre.toUpperCase() + " HA MUERTO";
        List<String[]> frames = new ArrayList<>();
        frames.add(new String[]{"&4☠", ""});
        frames.add(new String[]{"&4&l☠", ""});
        for (String[] f : Fx.typewriter(color, texto, "")) frames.add(new String[]{"&4☠ " + f[0] + " &4☠", ""});
        frames.add(new String[]{"&f&l☠ " + texto + " ☠", sub});
        frames.add(new String[]{"&4&l☠ " + color + texto + " &4&l☠", sub});
        Fx.animate(Bukkit.getOnlinePlayers(), frames, 1, 60);
        Fx.soundAll(definitiva ? "muerte_final" : "muerte",
                definitiva ? Sound.ENTITY_WITHER_SPAWN : Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 0.8f, definitiva ? 0.7f : 1.2f);
        DesafioExtremo.later(() -> Fx.soundAll(null, Sound.BLOCK_BELL_RESONATE, 1f, 0.5f), 6L);
        Fx.broadcast("&4☠ &c" + nombre + " &7ha muerto. " + sub);
    }

    /** Devuelve a un jugador a la partida (gulag) con las vidas indicadas. */
    public void revivir(Data.PJ pj, int vidas) {
        pj.estado = Data.Estado.VIVO;
        pj.vidas = vidas;
        pj.revividoGulag = true;
        pl.data.save();
    }
}
