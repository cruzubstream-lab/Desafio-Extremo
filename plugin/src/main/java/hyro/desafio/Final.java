package hyro.desafio;

import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Firework;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.meta.FireworkMeta;

import java.time.LocalTime;
import java.util.*;

/** Día final: todos los vivos contra Yamata-no-Orochi y después, el último en pie gana. */
public class Final implements Listener {

    private final DesafioExtremo pl;
    private boolean enCurso = false;
    private boolean pvp = false;
    private World w;
    private int baseY = 100, ox = 0, oz = 0;
    private final Set<UUID> participantes = new LinkedHashSet<>();
    private final Set<UUID> caidos = new LinkedHashSet<>();
    private UUID ultimoCaido;

    public Final(DesafioExtremo pl) {
        this.pl = pl;
        Bukkit.getPluginManager().registerEvents(this, pl);
    }

    public boolean enCurso() { return enCurso; }
    public boolean pvpForzado() { return pvp; }
    public boolean esParticipante(Player p) { return participantes.contains(p.getUniqueId()) && !caidos.contains(p.getUniqueId()); }

    public void tickAuto(int dia, LocalTime t) {
        if (pl.data.finalHecho || enCurso || !pl.getConfig().getBoolean("final.automatico", true)) return;
        if (dia == pl.getConfig().getInt("final.dia", 7) && !t.isBefore(pl.hora("final.hora", "19:00"))) iniciar();
    }

    private Location centro() { return new Location(w, ox + 0.5, baseY + 1, oz + 0.5); }

    private void construir() {
        w = Construir.mundoVacio(pl.getConfig().getString("final.mundo", "desafio_final"));
        if (w == null) {
            w = Bukkit.getWorlds().get(0);
            ox = pl.getConfig().getInt("final.respaldo.x", -50000);
            oz = pl.getConfig().getInt("final.respaldo.z", -50000);
            baseY = 250;
        }
        int r = 32;
        Construir.caja(w, ox - r - 3, baseY - 3, oz - r - 3, ox + r + 3, baseY + 30, oz + r + 3, Material.AIR);
        Construir.disco(w, ox, baseY - 1, oz, r + 2, Material.BLACKSTONE, null);
        Construir.disco(w, ox, baseY, oz, r, Material.DEEPSLATE_TILES, Material.MUD_BRICKS);
        Construir.disco(w, ox, baseY, oz, 8, Material.CRYING_OBSIDIAN, Material.OBSIDIAN);
        Construir.anillo(w, ox, baseY + 1, baseY + 28, oz, r + 2, Material.BARRIER);
        Construir.disco(w, ox, baseY + 29, oz, r + 2, Material.BARRIER, null);
        // ocho "cabezas" de serpiente como estatuas alrededor
        for (int i = 0; i < 8; i++) {
            double a = Math.PI * 2 * i / 8;
            int x = ox + (int) Math.round(Math.cos(a) * (r - 3)), z = oz + (int) Math.round(Math.sin(a) * (r - 3));
            for (int h = 0; h < 6; h++) Construir.set(w, x, baseY + 1 + h, z, Material.GREEN_TERRACOTTA);
            Construir.set(w, x, baseY + 7, z, Material.MOSS_BLOCK);
            Construir.set(w, x, baseY + 8, z, Material.SOUL_LANTERN);
        }
        Construir.torii(w, ox, baseY + 1, oz + r - 6, true);
        Construir.torii(w, ox, baseY + 1, oz - r + 6, true);
        for (int[] c : new int[][]{{14, 14}, {-14, 14}, {14, -14}, {-14, -14}}) Construir.toro(w, ox + c[0], baseY + 1, oz + c[1], true);
        w.getWorldBorder().setCenter(ox + 0.5, oz + 0.5);
        w.getWorldBorder().setSize(r * 2 + 10);
    }

    public void iniciar() {
        if (enCurso) return;
        construir();
        enCurso = true;
        pvp = false;
        participantes.clear();
        caidos.clear();
        for (Player p : Bukkit.getOnlinePlayers()) llega(p);
        List<String[]> frames = new ArrayList<>(Fx.typewriter("&2&l", "YAMATA-NO-OROCHI", ""));
        frames.add(new String[]{"&a&lYAMATA-NO-OROCHI", "&7La serpiente de ocho cabezas despierta"});
        frames.add(new String[]{"&2&lYAMATA-NO-OROCHI", "&7Derrotadla juntos... y luego solo uno quedará"});
        Fx.animate(Bukkit.getOnlinePlayers(), frames, 3, 80);
        Fx.soundAll("final_inicio", Sound.ENTITY_ENDER_DRAGON_GROWL, 1f, 0.5f);
        Fx.broadcast("&2&lDÍA FINAL. &7Todos los supervivientes fueron llevados ante &2Yamata-no-Orochi&7. "
                + "El PvP está apagado hasta que caiga. Después, &cel último en pie gana&7.");
        DesafioExtremo.later(() -> {
            if (enCurso) pl.jefes.spawn("orochi", centro().add(0, 6, 0));
        }, 20L * pl.getConfig().getInt("final.segundos-antes-del-jefe", 30));
    }

    public void llega(Player p) {
        if (!enCurso || pl.bypass(p)) return;
        Data.PJ pj = pl.data.get(p);
        if (pj.estado != Data.Estado.VIVO) return;
        Random r = new Random();
        Location l = centro().add(r.nextInt(30) - 15, 0, r.nextInt(30) - 15);
        if (pvp || caidos.contains(p.getUniqueId())) {
            p.setGameMode(GameMode.SPECTATOR);
            p.teleport(centro().add(0, 10, 0));
            Fx.msg(p, "&7La batalla final ya está en su fase final. Estás como espectador.");
            return;
        }
        participantes.add(p.getUniqueId());
        p.setGameMode(GameMode.SURVIVAL);
        p.teleport(l);
        p.setHealth(p.getAttribute(Attribute.GENERIC_MAX_HEALTH).getValue());
        p.setFoodLevel(20);
    }

    public void orochiMuere() {
        if (!enCurso) return;
        pvp = true;
        List<String[]> frames = new ArrayList<>();
        frames.add(new String[]{"&2&lOROCHI HA CAÍDO", ""});
        frames.add(new String[]{"&4&l⚔", ""});
        frames.add(new String[]{"&4&l⚔ PVP ⚔", ""});
        frames.add(new String[]{"&4&l⚔ ÚLTIMO EN PIE ⚔", "&cAhora todos contra todos. Solo uno ganará."});
        Fx.animate(Bukkit.getOnlinePlayers(), frames, 15, 80);
        Fx.soundAll("final_pvp", Sound.EVENT_RAID_HORN, 1f, 0.8f);
        int seg = pl.getConfig().getInt("final.segundos-cierre-borde", 300);
        DesafioExtremo.later(() -> {
            if (enCurso) {
                w.getWorldBorder().setSize(10, seg);
                Fx.broadcast("&cEl borde de la arena empieza a cerrarse...");
            }
        }, 20L * 30);
        revisarGanador();
    }

    public void muere(Player p, PlayerDeathEvent e) {
        caidos.add(p.getUniqueId());
        ultimoCaido = p.getUniqueId();
        Data.PJ pj = pl.data.get(p);
        pj.vidas = 0;
        pj.estado = Data.Estado.ELIMINADO;
        e.setKeepInventory(false);
        pl.vidas.animacionMuerte(p.getName(), "&4Eliminado en la batalla final", true);
        DesafioExtremo.later(this::revisarGanador, 5L);
        pl.data.save();
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent e) {
        if (enCurso && caidos.contains(e.getPlayer().getUniqueId())) {
            e.setRespawnLocation(centro().add(0, 10, 0));
            DesafioExtremo.later(() -> e.getPlayer().setGameMode(GameMode.SPECTATOR), 2L);
        }
    }

    private void revisarGanador() {
        if (!enCurso) return;
        List<Player> vivos = new ArrayList<>();
        for (UUID id : participantes) {
            if (caidos.contains(id)) continue;
            Player p = Bukkit.getPlayer(id);
            if (p != null && p.isOnline() && !p.isDead()) vivos.add(p);
        }
        if (vivos.size() == 1 && pvp) ganar(vivos.get(0).getName(), vivos.get(0));
        else if (vivos.isEmpty() && !participantes.isEmpty()) {
            String n = ultimoCaido != null ? pl.data.get(ultimoCaido).nombre : "Nadie";
            ganar(n, null);
        }
    }

    private void ganar(String nombre, Player p) {
        enCurso = false;
        pvp = false;
        pl.data.finalHecho = true;
        pl.data.ganador = nombre;
        pl.data.save();
        List<String[]> frames = new ArrayList<>();
        frames.add(new String[]{"&6&l♛", ""});
        for (String[] f : Fx.typewriter("&e&l", nombre.toUpperCase(), "")) frames.add(new String[]{"&6&l♛ " + f[0] + " &6&l♛", ""});
        frames.add(new String[]{"&6&l♛ " + nombre.toUpperCase() + " ♛", "&e&lGANADOR DEL DESAFÍO EXTREMO"});
        frames.add(new String[]{"&f&l♛ " + nombre.toUpperCase() + " ♛", "&e&lGANADOR DEL DESAFÍO EXTREMO"});
        frames.add(new String[]{"&6&l♛ " + nombre.toUpperCase() + " ♛", "&e&lGANADOR DEL DESAFÍO EXTREMO"});
        Fx.animate(Bukkit.getOnlinePlayers(), frames, 3, 160);
        Fx.soundAll("victoria", Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
        DesafioExtremo.later(() -> Fx.soundAll(null, Sound.ENTITY_FIREWORK_ROCKET_TWINKLE, 1f, 1f), 20L);
        Fx.broadcast("&6&l♛ " + nombre + " &e&les el GANADOR del Desafío Extremo ♛");
        if (p != null) {
            for (int i = 0; i < 10; i++) {
                DesafioExtremo.later(() -> {
                    Firework fw = p.getWorld().spawn(p.getLocation().add(0, 1, 0), Firework.class);
                    FireworkMeta fm = fw.getFireworkMeta();
                    fm.addEffect(FireworkEffect.builder().with(FireworkEffect.Type.BALL_LARGE).withColor(Color.RED, Color.YELLOW).withFade(Color.WHITE).trail(true).build());
                    fm.setPower(1);
                    fw.setFireworkMeta(fm);
                }, i * 10L);
            }
        }
        if (w != null) w.getWorldBorder().setSize(200);
    }

    public void cancelar() {
        enCurso = false;
        pvp = false;
        if (w != null) w.getWorldBorder().setSize(200);
    }

    public String resumen() {
        int vivos = 0;
        for (UUID id : participantes) if (!caidos.contains(id)) vivos++;
        return "&7Final: " + (enCurso ? "&aen curso" : "&7inactivo") + " &8| &7PvP: " + (pvp ? "&con" : "&aoff")
                + " &8| &7Vivos: &f" + vivos + (pl.data.ganador != null ? " &8| &6Ganador: " + pl.data.ganador : "");
    }
}
