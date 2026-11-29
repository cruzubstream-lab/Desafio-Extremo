package hyro.desafio;

import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerLoginEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;

public class DesafioExtremo extends JavaPlugin implements Listener {

    private static DesafioExtremo inst;
    public Data data;
    public Hud hud;
    public Vidas vidas;
    public Pvp pvp;
    public Ruleta ruleta;
    public Gulag gulag;
    public Final fin;
    public Yokai yokai;
    public Jefes jefes;
    public Mazmorras mazmorras;
    public Items items;
    public Encantos encantos;
    public Misiones misiones;
    public Dificultad dificultad;
    public Modelos modelos;
    public Equipos equipos;
    public Desbloqueos desbloqueos;
    public Estructuras estructuras;

    private long arranque;
    private int ultimoDia = -1;
    private boolean cerradoAvisado = false;
    private String reinicioHecho = "";

    public static DesafioExtremo get() { return inst; }

    public static NamespacedKey key(String k) { return new NamespacedKey(inst, k); }

    public static BukkitTask later(Runnable r, long ticks) {
        return Bukkit.getScheduler().runTaskLater(inst, r, Math.max(0, ticks));
    }

    public static BukkitTask timer(Runnable r, long delay, long period) {
        return Bukkit.getScheduler().runTaskTimer(inst, r, delay, period);
    }

    @Override
    public void onEnable() {
        inst = this;
        arranque = System.currentTimeMillis();
        saveDefaultConfig();
        data = new Data(getDataFolder());
        ModPuente.detectar(this);

        items = new Items(this);
        encantos = new Encantos(this);
        dificultad = new Dificultad(this);
        hud = new Hud(this);
        vidas = new Vidas(this);
        pvp = new Pvp(this);
        ruleta = new Ruleta(this);
        yokai = new Yokai(this);
        modelos = new Modelos(this);
        jefes = new Jefes(this);
        mazmorras = new Mazmorras(this);
        misiones = new Misiones(this);
        gulag = new Gulag(this);
        fin = new Final(this);
        equipos = new Equipos(this);
        desbloqueos = new Desbloqueos(this);
        estructuras = new Estructuras(this);
        Menu menu = new Menu(this);
        if (getCommand("desafioextremo") != null) getCommand("desafioextremo").setExecutor(menu);
        for (String c : new String[]{"team", "tc"}) {
            if (getCommand(c) != null) { getCommand(c).setExecutor(equipos); getCommand(c).setTabCompleter(equipos); }
        }

        Bukkit.getPluginManager().registerEvents(this, this);
        Comandos cmd = new Comandos(this);
        for (String c : new String[]{"desafio", "gulag", "ruleta", "misiones", "vidas"}) {
            if (getCommand(c) != null) {
                getCommand(c).setExecutor(cmd);
                getCommand(c).setTabCompleter(cmd);
            }
        }

        later(this::aplicarBorde, 40L);
        timer(this::cadaSegundo, 20L, 20L);
        timer(data::save, 20L * 60, 20L * 60);
        getLogger().info("Desafío Extremo cargado. Día del evento: " + dia());
    }

    @Override
    public void onDisable() {
        if (jefes != null) jefes.limpiar();
        if (gulag != null) gulag.detenerSeguro();
        if (hud != null) hud.limpiar();
        if (data != null) data.save();
    }

    // ------------------------------------------------------------------ tiempo

    public ZoneId zona() {
        return ZoneId.of(getConfig().getString("horario.zona", "America/New_York"));
    }

    public ZonedDateTime ahora() { return ZonedDateTime.now(zona()); }

    public LocalTime hora(String path, String def) {
        return LocalTime.parse(getConfig().getString(path, def));
    }

    public boolean abierto() {
        if (!getConfig().getBoolean("horario.activo", true)) return true;
        LocalTime t = ahora().toLocalTime();
        LocalTime a = hora("horario.abre", "14:00"), c = hora("horario.cierra", "20:00");
        return !t.isBefore(a) && t.isBefore(c);
    }

    /** Día del evento: 1..7 (0 si no ha iniciado). */
    public int dia() {
        if (!data.iniciado || data.fechaInicio == null) return 0;
        long d = ChronoUnit.DAYS.between(LocalDate.parse(data.fechaInicio), ahora().toLocalDate());
        return (int) d + 1;
    }

    public boolean bypass(Player p) {
        return p.hasPermission("desafio.staff");
    }

    /** Borde del mundo: radio en bloques desde el spawn (Nether proporcional 1:8). End sin borde especial. */
    public void aplicarBorde() {
        int radio = getConfig().getInt("mundo.radio-borde", 3000);
        if (radio <= 0) return;
        for (org.bukkit.World w : Bukkit.getWorlds()) {
            switch (w.getEnvironment()) {
                case NORMAL -> {
                    if (w.getName().startsWith("desafio_")) continue;
                    w.getWorldBorder().setCenter(w.getSpawnLocation().getX(), w.getSpawnLocation().getZ());
                    w.getWorldBorder().setSize(radio * 2.0);
                }
                case NETHER -> {
                    org.bukkit.Location s = Bukkit.getWorlds().get(0).getSpawnLocation();
                    w.getWorldBorder().setCenter(s.getX() / 8, s.getZ() / 8);
                    w.getWorldBorder().setSize(radio * 2.0 / 8);
                }
                default -> {}
            }
            w.getWorldBorder().setWarningDistance(25);
            w.getWorldBorder().setDamageAmount(1.0);
        }
    }

    public void iniciarEvento() {
        aplicarBorde();
        data.iniciado = true;
        if (data.fechaInicio == null) data.fechaInicio = ahora().toLocalDate().toString();
        for (Player p : Bukkit.getOnlinePlayers()) if (!bypass(p)) data.get(p).participo = true;
        data.save();
        pvp.iniciar();
        ruleta.iniciarAuto();
        misiones.revisarDia(dia());
        Fx.animate(Bukkit.getOnlinePlayers(), Fx.typewriter("&4&l", "DESAFÍO EXTREMO", "&7El fin de los dioses ha comenzado"), 2, 70);
        Fx.soundAll("inicio", org.bukkit.Sound.ENTITY_ENDER_DRAGON_GROWL, 1f, 0.6f);
        Fx.broadcast("&c¡El evento ha comenzado! &7Día &f1&7 de &f" + getConfig().getInt("evento.dias", 7) + "&7. Tienes &c" + getConfig().getInt("vidas.iniciales", 2) + " vidas&7.");
    }

    private void cadaSegundo() {
        if (!data.iniciado) return;
        int d = dia();
        if (d != ultimoDia) {
            if (ultimoDia != -1) dificultad.anunciarDia(d);
            ultimoDia = d;
            misiones.revisarDia(d);
        }
        LocalTime t = ahora().toLocalTime();
        boolean open = abierto();

        // reinicio antes de abrir
        if (getConfig().getBoolean("horario.reiniciar-antes-de-abrir", false)) {
            LocalTime r = hora("horario.abre", "14:00").minusMinutes(getConfig().getInt("horario.minutos-reinicio-antes", 5));
            String hoy = ahora().toLocalDate().toString();
            if (!t.isBefore(r) && t.isBefore(r.plusMinutes(2)) && !hoy.equals(reinicioHecho)
                    && System.currentTimeMillis() - arranque > 10 * 60_000L) {
                reinicioHecho = hoy;
                Fx.broadcast("&eReiniciando el servidor para la sesión de hoy...");
                data.save();
                later(Bukkit::shutdown, 60L);
                return;
            }
        }

        boolean finalEnCurso = fin.enCurso() && getConfig().getBoolean("final.ignorar-cierre", true);
        if (!open && !finalEnCurso) {
            if (!cerradoAvisado) {
                cerradoAvisado = true;
                for (Player p : Bukkit.getOnlinePlayers()) {
                    if (!bypass(p) && !(p.isOp() && getConfig().getBoolean("horario.op-entran-siempre", true)))
                        p.kickPlayer(Fx.c(getConfig().getString("mensajes.cerrado")));
                }
                data.save();
            }
        } else {
            cerradoAvisado = false;
        }

        // aviso de cierre
        LocalTime c = hora("horario.cierra", "20:00");
        long faltan = ChronoUnit.SECONDS.between(t, c);
        if (open && (faltan == 600 || faltan == 300 || faltan == 60)) {
            Fx.broadcast("&eEl servidor cierra en &c" + (faltan / 60) + " minuto(s)&e.");
        }

        // tiempo de juego
        long max = getConfig().getLong("tiempo-juego.horas-por-dia", 6) * 3600L;
        boolean tiempoActivo = getConfig().getBoolean("tiempo-juego.activo", true);
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (bypass(p) || (p.isOp() && getConfig().getBoolean("horario.op-entran-siempre", true))) continue;
            Data.PJ pj = data.get(p);
            if (pj.diaTiempo != d) { pj.diaTiempo = d; pj.segundosHoy = 0; }
            if (gulag.participa(p) || fin.enCurso()) continue;
            pj.segundosHoy++;
            long rest = max - pj.segundosHoy;
            if (tiempoActivo) {
                if (rest == 600 || rest == 60) Fx.msg(p, "&eTe quedan &c" + Fx.time(rest) + "&e de juego hoy.");
                if (rest <= 0) p.kickPlayer(Fx.c(getConfig().getString("mensajes.sin-tiempo")));
            }
        }

        desbloqueos.revisar(d);
        gulag.tickAuto(d, t);
        fin.tickAuto(d, t);
    }

    public long segundosRestantes(Player p) {
        long max = getConfig().getLong("tiempo-juego.horas-por-dia", 6) * 3600L;
        Data.PJ pj = data.get(p);
        if (pj.diaTiempo != dia()) return max;
        return Math.max(0, max - pj.segundosHoy);
    }

    // ------------------------------------------------------------------ acceso

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onLogin(PlayerLoginEvent e) {
        Player p = e.getPlayer();
        if (!data.iniciado || bypass(p)) return;
        if (e.getResult() != PlayerLoginEvent.Result.ALLOWED) return;
        Data.PJ pj = data.get(p);
        String deny = null;
        boolean op = p.isOp() || p.hasPermission("desafio.entrar");
        if (op && getConfig().getBoolean("horario.op-entran-siempre", true)) return;   // OP: siempre pueden entrar
        if (pj.estado == Data.Estado.ELIMINADO) {
            deny = getConfig().getString("mensajes.eliminado");
        } else if (pj.estado == Data.Estado.MUERTO) {
            if (!gulag.aceptaMuertos()) {
                deny = getConfig().getString("mensajes.muerto").replace("%dia%", String.valueOf(getConfig().getInt("gulag.dia", 5)));
            }
        } else if (!abierto() && !(fin.enCurso() && getConfig().getBoolean("final.ignorar-cierre", true))) {
            deny = getConfig().getString("mensajes.cerrado");
        } else if (getConfig().getBoolean("tiempo-juego.activo", true) && segundosRestantes(p) <= 0 && !fin.enCurso()) {
            deny = getConfig().getString("mensajes.sin-tiempo");
        }
        if (deny != null) e.disallow(PlayerLoginEvent.Result.KICK_OTHER, Fx.c(deny));
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        hud.mostrar(p);
        if (!data.iniciado || bypass(p)) return;
        Data.PJ pj = data.get(p);
        pj.participo = true;
        if (pj.estado == Data.Estado.MUERTO) {
            later(() -> gulag.llegaMuerto(p), 10L);
        } else if (fin.enCurso()) {
            later(() -> fin.llega(p), 10L);
        } else {
            Fx.msg(p, "&7Vidas: &c" + pj.vidas + " &8| &7Tiempo restante hoy: &e" + Fx.time(segundosRestantes(p)));
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        hud.quitar(e.getPlayer());
    }
}
