package hyro.desafio;

import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerPortalEvent;
import org.bukkit.event.player.PlayerTeleportEvent;

import java.util.ArrayList;
import java.util.List;

/** Dimensiones y estructuras que se desbloquean con el paso de los días. */
public class Desbloqueos implements Listener {
    private final DesafioExtremo pl;

    public Desbloqueos(DesafioExtremo pl) {
        this.pl = pl;
        Bukkit.getPluginManager().registerEvents(this, pl);
    }

    public int diaNether() { return pl.getConfig().getInt("dimensiones.nether-dia", 3); }
    public boolean endActivo() { return pl.getConfig().getBoolean("dimensiones.end-activo", false); }

    public int diaMazmorra(String t) { return pl.getConfig().getInt("mazmorras.desbloqueo." + t, 1); }

    /** Se llama cada segundo: genera las estructuras del día y anuncia desbloqueos. */
    public void revisar(int dia) {
        if (!pl.data.iniciado || !pl.abierto()) return;
        int antes = pl.data.anunciados.size();
        if (dia >= diaNether() && pl.data.anunciados.add("nether")) {
            anunciar("&c&lEL NETHER", "&7El portal al inframundo se ha abierto", "&cEl &4&lNether &cse ha desbloqueado.");
        }
        for (String t : Mazmorras.TIPOS) {
            if (dia >= diaMazmorra(t) && pl.data.anunciados.add("mz_" + t)) {
                Location l;
                if (pl.data.mazmorras.containsKey(t)) {
                    pl.estructuras.abrir(t);
                    Location altar = pl.data.mazmorras.get(t);
                    l = altar.clone().add(0, 0, 29);
                } else {
                    l = pl.mazmorras.generarTipo(t);
                }
                anunciar("&5&l" + pl.mazmorras.nombre(t).toUpperCase(), "&7Una nueva estructura emergió de la tierra",
                        "&5Nueva estructura: &d&l" + pl.mazmorras.nombre(t) + "&5. Se dice que está cerca de &eX:"
                                + (l.getBlockX() / 50 * 50) + " Z:" + (l.getBlockZ() / 50 * 50) + "&5.");
            }
        }
        if (pl.data.anunciados.size() != antes) pl.data.save();
    }

    private void anunciar(String titulo, String sub, String chat) {
        List<String[]> f = new ArrayList<>();
        f.add(new String[]{"&8&l🔓", ""});
        f.add(new String[]{"&f&l🔓 DESBLOQUEADO", ""});
        f.add(new String[]{titulo, sub});
        Fx.animate(Bukkit.getOnlinePlayers(), f, 8, 70);
        Fx.soundAll("anuncio", Sound.BLOCK_END_PORTAL_FRAME_FILL, 1f, 0.7f);
        Fx.broadcast(chat);
    }

    private boolean bloqueado(Player p, World.Environment env) {
        if (pl.bypass(p) || !pl.data.iniciado) return false;
        if (env == World.Environment.THE_END) return !endActivo();
        if (env == World.Environment.NETHER) return pl.dia() < diaNether();
        return false;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPortal(PlayerPortalEvent e) {
        World.Environment destino = switch (e.getCause()) {
            case NETHER_PORTAL -> e.getFrom().getWorld().getEnvironment() == World.Environment.NETHER ? World.Environment.NORMAL : World.Environment.NETHER;
            case END_PORTAL, END_GATEWAY -> World.Environment.THE_END;
            default -> e.getTo() != null && e.getTo().getWorld() != null ? e.getTo().getWorld().getEnvironment() : World.Environment.NORMAL;
        };
        if (bloqueado(e.getPlayer(), destino)) {
            e.setCancelled(true);
            aviso(e.getPlayer(), destino);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onTp(PlayerTeleportEvent e) {
        if (e.getTo() == null || e.getTo().getWorld() == null) return;
        if (e.getCause() == PlayerTeleportEvent.TeleportCause.PLUGIN || e.getCause() == PlayerTeleportEvent.TeleportCause.COMMAND) return;
        if (bloqueado(e.getPlayer(), e.getTo().getWorld().getEnvironment())) {
            e.setCancelled(true);
            aviso(e.getPlayer(), e.getTo().getWorld().getEnvironment());
        }
    }

    @EventHandler
    public void onWorld(PlayerChangedWorldEvent e) {
        Player p = e.getPlayer();
        if (bloqueado(p, p.getWorld().getEnvironment())) {
            DesafioExtremo.later(() -> p.teleport(Bukkit.getWorlds().get(0).getSpawnLocation()), 1L);
            aviso(p, p.getWorld().getEnvironment());
        }
    }

    private void aviso(Player p, World.Environment env) {
        if (env == World.Environment.THE_END) Fx.title(p, "&5&l✖ EL END ESTÁ SELLADO", "&7Esta dimensión no forma parte del Desafío", 5, 50, 10);
        else Fx.title(p, "&c&l✖ NETHER BLOQUEADO", "&7Se abre el día &f" + diaNether(), 5, 50, 10);
        p.playSound(p.getLocation(), Sound.BLOCK_ANVIL_LAND, 0.6f, 0.5f);
    }
}
