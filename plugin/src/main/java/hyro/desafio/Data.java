package hyro.desafio;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.*;

/** Estado persistente del evento y de cada jugador (data.yml). */
public class Data {

    public enum Estado { VIVO, MUERTO, ELIMINADO }

    public static class PJ {
        public final UUID id;
        public String nombre = "?";
        public int vidas;
        public Estado estado = Estado.VIVO;
        public long segundosHoy = 0;
        public int diaTiempo = 0;           // día del evento al que pertenecen los segundos
        public boolean revividoGulag = false;
        public boolean participo = false;   // entró al menos una vez
        public Map<String, Integer> progreso = new HashMap<>();   // misiones: id -> progreso
        public Set<String> completadas = new HashSet<>();
        public int kills = 0;

        PJ(UUID id) { this.id = id; }
    }

    private final File file;
    private YamlConfiguration y;
    public final Map<UUID, PJ> jugadores = new HashMap<>();

    // estado global
    public boolean iniciado = false;
    public String fechaInicio = null;       // yyyy-MM-dd (zona del evento)
    public boolean gulagHecho = false;
    public boolean finalHecho = false;
    public String ganador = null;
    public List<String> modificadores = new ArrayList<>();
    public List<String> anuncios = new ArrayList<>();
    public Map<String, Location> mazmorras = new LinkedHashMap<>();   // id -> altar del jefe
    public Map<String, Long> jefeCooldown = new HashMap<>();
    public int diaMisiones = 0;
    public List<String> misionesHoy = new ArrayList<>();
    public Set<String> anunciados = new HashSet<>();
    public Location spawnCentro = null;

    public Data(File folder) {
        this.file = new File(folder, "data.yml");
        load();
    }

    public void load() {
        y = YamlConfiguration.loadConfiguration(file);
        iniciado = y.getBoolean("evento.iniciado");
        fechaInicio = y.getString("evento.fecha-inicio");
        gulagHecho = y.getBoolean("evento.gulag-hecho");
        finalHecho = y.getBoolean("evento.final-hecho");
        ganador = y.getString("evento.ganador");
        modificadores = new ArrayList<>(y.getStringList("evento.modificadores"));
        anuncios = new ArrayList<>(y.getStringList("evento.anuncios"));
        diaMisiones = y.getInt("evento.dia-misiones");
        misionesHoy = new ArrayList<>(y.getStringList("evento.misiones-hoy"));
        anunciados = new HashSet<>(y.getStringList("evento.anunciados"));
        spawnCentro = readLoc(y.getConfigurationSection("spawn-centro"));
        ConfigurationSection mz = y.getConfigurationSection("mazmorras");
        if (mz != null) for (String k : mz.getKeys(false)) {
            Location l = readLoc(mz.getConfigurationSection(k));
            if (l != null) mazmorras.put(k, l);
        }
        ConfigurationSection js = y.getConfigurationSection("jugadores");
        if (js != null) for (String k : js.getKeys(false)) {
            ConfigurationSection s = js.getConfigurationSection(k);
            PJ p = new PJ(UUID.fromString(k));
            p.nombre = s.getString("nombre", "?");
            p.vidas = s.getInt("vidas");
            p.estado = Estado.valueOf(s.getString("estado", "VIVO"));
            p.segundosHoy = s.getLong("segundos-hoy");
            p.diaTiempo = s.getInt("dia-tiempo");
            p.revividoGulag = s.getBoolean("revivido-gulag");
            p.participo = s.getBoolean("participo");
            p.kills = s.getInt("kills");
            ConfigurationSection pr = s.getConfigurationSection("progreso");
            if (pr != null) for (String m : pr.getKeys(false)) p.progreso.put(m, pr.getInt(m));
            p.completadas.addAll(s.getStringList("completadas"));
            jugadores.put(p.id, p);
        }
    }

    public void save() {
        y = new YamlConfiguration();
        y.set("evento.iniciado", iniciado);
        y.set("evento.fecha-inicio", fechaInicio);
        y.set("evento.gulag-hecho", gulagHecho);
        y.set("evento.final-hecho", finalHecho);
        y.set("evento.ganador", ganador);
        y.set("evento.modificadores", modificadores);
        y.set("evento.anuncios", anuncios);
        y.set("evento.dia-misiones", diaMisiones);
        y.set("evento.misiones-hoy", misionesHoy);
        y.set("evento.anunciados", new ArrayList<>(anunciados));
        if (spawnCentro != null) writeLoc(y, "spawn-centro", spawnCentro);
        for (Map.Entry<String, Location> e : mazmorras.entrySet()) writeLoc(y, "mazmorras." + e.getKey(), e.getValue());
        for (PJ p : jugadores.values()) {
            String b = "jugadores." + p.id + ".";
            y.set(b + "nombre", p.nombre);
            y.set(b + "vidas", p.vidas);
            y.set(b + "estado", p.estado.name());
            y.set(b + "segundos-hoy", p.segundosHoy);
            y.set(b + "dia-tiempo", p.diaTiempo);
            y.set(b + "revivido-gulag", p.revividoGulag);
            y.set(b + "participo", p.participo);
            y.set(b + "kills", p.kills);
            for (Map.Entry<String, Integer> e : p.progreso.entrySet()) y.set(b + "progreso." + e.getKey(), e.getValue());
            y.set(b + "completadas", new ArrayList<>(p.completadas));
        }
        try {
            y.save(file);
        } catch (IOException ex) {
            DesafioExtremo.get().getLogger().warning("No se pudo guardar data.yml: " + ex.getMessage());
        }
    }

    public PJ get(UUID id) {
        return jugadores.computeIfAbsent(id, k -> {
            PJ p = new PJ(k);
            p.vidas = DesafioExtremo.get().getConfig().getInt("vidas.iniciales", 2);
            OfflinePlayer op = Bukkit.getOfflinePlayer(k);
            if (op.getName() != null) p.nombre = op.getName();
            return p;
        });
    }

    public PJ get(OfflinePlayer p) {
        PJ d = get(p.getUniqueId());
        if (p.getName() != null) d.nombre = p.getName();
        return d;
    }

    public List<PJ> conEstado(Estado e) {
        List<PJ> l = new ArrayList<>();
        for (PJ p : jugadores.values()) if (p.estado == e && p.participo) l.add(p);
        return l;
    }

    public static Location readLoc(ConfigurationSection s) {
        if (s == null) return null;
        World w = Bukkit.getWorld(s.getString("mundo", "world"));
        if (w == null) return null;
        return new Location(w, s.getDouble("x"), s.getDouble("y"), s.getDouble("z"));
    }

    public static void writeLoc(YamlConfiguration y, String path, Location l) {
        y.set(path + ".mundo", l.getWorld().getName());
        y.set(path + ".x", l.getX());
        y.set(path + ".y", l.getY());
        y.set(path + ".z", l.getZ());
    }
}
