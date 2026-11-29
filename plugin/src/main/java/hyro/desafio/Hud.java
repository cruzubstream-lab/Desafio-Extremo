package hyro.desafio;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * HUD superior (como en la captura): vidas, brújula, coordenadas y estado del PvP.
 * Se hace con 4 barras de jefe por jugador. Con el paquete de recursos las barras quedan
 * invisibles y solo se ve el texto; los corazones usan un icono propio.
 * En el TAB se ven las vidas de cada jugador y debajo del nombre su vida (corazones).
 */
public class Hud {
    private final DesafioExtremo pl;
    private final Map<UUID, BossBar[]> bars = new HashMap<>();
    private static final String[] DIRS = {"N", "NE", "E", "SE", "S", "SO", "O", "NO"};

    public Hud(DesafioExtremo pl) {
        this.pl = pl;
        DesafioExtremo.timer(this::tick, 20L, 2L);
        DesafioExtremo.later(this::vidaScoreboard, 1L);
    }

    private void vidaScoreboard() {
        Scoreboard sb = Bukkit.getScoreboardManager().getMainScoreboard();
        // en el TAB solo se ven las vidas (nombre del jugador + "2 vidas"), sin números de vida
        Objective tab = sb.getObjective("de_vida_tab");
        if (tab != null) tab.unregister();
        Objective enTab = sb.getObjective(DisplaySlot.PLAYER_LIST);
        if (enTab != null) enTab.setDisplaySlot(null);
        Objective below = sb.getObjective("de_vida");
        if (below == null) below = sb.registerNewObjective("de_vida", "health", Fx.c("&c❤"));
        below.setDisplaySlot(DisplaySlot.BELOW_NAME);
        // el sidebar se deja vacío a propósito
        Objective side = sb.getObjective(DisplaySlot.SIDEBAR);
        if (side != null && pl.getConfig().getBoolean("hud.limpiar-sidebar", true)) side.setDisplaySlot(null);
    }

    public void mostrar(Player p) {
        if (!pl.getConfig().getBoolean("hud.activo", true)) return;
        quitar(p);
        BossBar[] b = new BossBar[4];
        for (int i = 0; i < 4; i++) {
            b[i] = Bukkit.createBossBar("", BarColor.WHITE, BarStyle.SOLID);
            b[i].setProgress(i == 1 ? 1.0 : 0.0);
            b[i].addPlayer(p);
        }
        bars.put(p.getUniqueId(), b);
        p.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
    }

    public void quitar(Player p) {
        BossBar[] b = bars.remove(p.getUniqueId());
        if (b != null) for (BossBar x : b) x.removeAll();
    }

    public void limpiar() {
        for (BossBar[] b : bars.values()) for (BossBar x : b) x.removeAll();
        bars.clear();
    }

    private int ciclo = 0;

    private void tick() {
        boolean tab = (ciclo++ % 10) == 0;
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (tab) p.setPlayerListName(nombreTab(p));
            BossBar[] b = bars.get(p.getUniqueId());
            if (b == null) { mostrar(p); continue; }
            set(b[0], vidasTxt(p));
            set(b[1], brujula(p.getLocation()));
            Location l = p.getLocation();
            String pvpTxt = pl.pvp.texto(p);
            set(b[2], Fx.c("&fX: " + l.getBlockX() + "  Y: " + l.getBlockY() + "  Z: " + l.getBlockZ()));
            String tiempo;
            if (pl.bypass(p) || (p.isOp() && pl.getConfig().getBoolean("horario.op-entran-siempre", true))) tiempo = "&e⏳ ∞";
            else if (!pl.data.iniciado || !pl.getConfig().getBoolean("tiempo-juego.activo", true)) tiempo = "&e⏳ " + pl.getConfig().getLong("tiempo-juego.horas-por-dia", 6) + "h";
            else {
                long r = pl.segundosRestantes(p);
                tiempo = (r < 600 ? "&c⏳ " : "&e⏳ ") + Fx.time(r);
            }
            set(b[3], pvpTxt + Fx.c("  &8|  " + tiempo));
        }
    }

    /** "(team mafia) juan1134 2 vidas" */
    public String nombreTab(Player p) {
        String pre = pl.equipos != null ? pl.equipos.prefijo(p.getUniqueId()) : "";
        String suf;
        if (pl.bypass(p)) suf = " &7[STAFF]";
        else if (pl.gulag.participa(p)) suf = " &4☠ gulag";
        else {
            Data.PJ pj = pl.data.get(p);
            if (pj.estado == Data.Estado.ELIMINADO) suf = " &8eliminado";
            else suf = " &c" + pj.vidas + (pj.vidas == 1 ? " vida" : " vidas");
        }
        return pre + Fx.c("&f" + p.getName() + suf);
    }

    private void set(BossBar b, String t) {
        if (!t.equals(b.getTitle())) b.setTitle(t);
    }

    private String vidasTxt(Player p) {
        boolean pack = pl.getConfig().getBoolean("paquete-recursos.activo", false) || ModPuente.presente();
        String lleno = pack ? "&f" : pl.getConfig().getString("hud.icono-vida", "&6&l❤");
        String vacio = pack ? "&f" : pl.getConfig().getString("hud.icono-vida-perdida", "&8&l❤");
        if (!pl.data.iniciado || pl.bypass(p)) {
            return Fx.c(pl.bypass(p) ? "&7[STAFF]" : "&4&lDESAFÍO EXTREMO");
        }
        Data.PJ pj = pl.data.get(p);
        if (pl.gulag.participa(p)) return Fx.c("&4&l☠ GULAG ☠");
        int max = Math.max(pl.getConfig().getInt("vidas.iniciales", 2), pj.vidas);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < max; i++) sb.append(i < pj.vidas ? lleno : vacio).append(' ');
        return Fx.c(sb.toString().trim());
    }

    /** Brújula de texto centrada en la dirección a la que mira el jugador. */
    public static String brujula(Location l) {
        double heading = ((l.getYaw() + 180) % 360 + 360) % 360; // 0 = norte, 90 = este
        int half = 14;
        StringBuilder sb = new StringBuilder();
        int skip = 0;
        for (int i = -half; i <= half; i++) {
            if (skip > 0) { skip--; continue; }
            double deg = ((heading + i * 5) % 360 + 360) % 360;
            int near = (int) Math.round(deg / 45.0) % 8;
            double diff = Math.abs(deg - near * 45.0);
            if (diff > 180) diff = 360 - diff;
            if (i == 0) {
                sb.append("&f&l|");
            } else if (diff < 2.5) {
                String d = DIRS[near];
                sb.append(near == 0 ? "&c&l" : "&f&l").append(d);
                skip = d.length() - 1;
            } else if (Math.round(deg) % 15 == 0 || diff < 2.5) {
                sb.append("&7·");
            } else {
                sb.append("&8 ");
            }
        }
        return Fx.c(sb.toString());
    }
}
