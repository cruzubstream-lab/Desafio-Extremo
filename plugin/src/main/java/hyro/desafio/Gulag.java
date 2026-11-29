package hyro.desafio;

import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.player.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;

import java.time.LocalTime;
import java.util.*;

/**
 * Gulag único. Los jugadores que perdieron todas sus vidas vuelven ese día; pelean en grupos
 * todos-contra-todos y el último en pie de cada grupo regresa al Desafío. Quien pierde queda
 * eliminado para siempre. Los vivos pueden mirar con /gulag ver.
 */
public class Gulag implements Listener {

    public enum Fase { INACTIVO, LOBBY, EN_CURSO, TERMINADO }

    private final DesafioExtremo pl;
    private Fase fase = Fase.INACTIVO;
    private World w;
    private int baseY = 100;
    private int ox = 0, oz = 0;  // origen (si no hay mundo propio se usa el cielo del principal)

    private final Set<UUID> participantes = new LinkedHashSet<>();
    private final Set<UUID> peleando = new HashSet<>();
    private final Set<UUID> vivosRonda = new HashSet<>();
    private final Set<UUID> ganadores = new LinkedHashSet<>();
    private final Set<UUID> perdedores = new LinkedHashSet<>();
    private final Map<UUID, Location> espectadores = new HashMap<>();
    private final Map<UUID, GameMode> modoEsp = new HashMap<>();
    private final Set<Block> sueloPisado = new HashSet<>();
    private boolean pvp = false;
    private String modoRonda = "arena";
    private LivingEntity guardian;
    private BukkitTask rondaTask;
    private boolean rondaActiva = false;

    public Gulag(DesafioExtremo pl) {
        this.pl = pl;
        Bukkit.getPluginManager().registerEvents(this, pl);
        if (pl.data.gulagHecho) fase = Fase.TERMINADO;
    }

    public boolean enCurso() { return fase == Fase.LOBBY || fase == Fase.EN_CURSO; }
    public boolean aceptaMuertos() { return enCurso(); }
    public boolean pvpPermitido() { return pvp; }
    public Fase fase() { return fase; }

    public boolean participa(Player p) {
        return enCurso() && participantes.contains(p.getUniqueId());
    }

    // ------------------------------------------------------------------ mundo y arenas

    private void prepararMundo() {
        if (w != null) return;
        w = Construir.mundoVacio(pl.getConfig().getString("gulag.mundo", "desafio_gulag"));
        if (w == null) {
            w = Bukkit.getWorlds().get(0);
            ox = pl.getConfig().getInt("gulag.respaldo.x", 50000);
            oz = pl.getConfig().getInt("gulag.respaldo.z", 50000);
            baseY = 250;
        }
    }

    private Location lobby() { return new Location(w, ox + 0.5, baseY + 26, oz + 0.5); }
    private Location centroArena() { return new Location(w, ox + 0.5, baseY + 1, oz + 0.5); }
    private Location centroSuelo() { return new Location(w, ox + 100.5, baseY + 1, oz + 0.5); }

    public void construir() {
        prepararMundo();
        // ---- Dojo del Yomi (todos contra todos)
        int r = 15;
        Construir.caja(w, ox - r - 3, baseY - 2, oz - r - 3, ox + r + 3, baseY + 12, oz + r + 3, Material.AIR);
        Construir.disco(w, ox, baseY - 1, oz, r + 2, Material.BLACKSTONE, null);
        Construir.disco(w, ox, baseY, oz, r, Material.POLISHED_BLACKSTONE_BRICKS, Material.RED_NETHER_BRICKS);
        Construir.disco(w, ox, baseY, oz, 3, Material.CRYING_OBSIDIAN, null);
        Construir.anillo(w, ox, baseY + 1, baseY + 1, oz, r + 1, Material.CRIMSON_FENCE);
        Construir.anillo(w, ox, baseY + 1, baseY + 10, oz, r + 2, Material.BARRIER);
        Construir.disco(w, ox, baseY + 11, oz, r + 2, Material.BARRIER, null);
        Construir.torii(w, ox, baseY + 1, oz - r + 1, true);
        Construir.torii(w, ox, baseY + 1, oz + r - 1, true);
        Construir.torii(w, ox - r + 1, baseY + 1, oz, false);
        Construir.torii(w, ox + r - 1, baseY + 1, oz, false);
        int[][] lint = {{8, 8}, {-8, 8}, {8, -8}, {-8, -8}};
        for (int[] l : lint) Construir.toro(w, ox + l[0], baseY + 1, oz + l[1], true);
        // columnas de cobertura
        int[][] col = {{5, 0}, {-5, 0}, {0, 5}, {0, -5}};
        for (int[] c : col) for (int h = 1; h <= 3; h++) Construir.set(w, ox + c[0], baseY + h, oz + c[1], Material.STRIPPED_DARK_OAK_LOG);
        Construir.cerezoMuerto(w, ox + 11, baseY + 1, oz + 3, new Random(1));
        Construir.cerezoMuerto(w, ox - 11, baseY + 1, oz - 3, new Random(2));

        // ---- Sala de espera / mirador de cristal sobre el dojo
        int ly = baseY + 25;
        Construir.cascaron(w, ox - 6, ly - 1, oz - 6, ox + 6, ly + 5, oz + 6, Material.TINTED_GLASS, Material.AIR);
        Construir.caja(w, ox - 5, ly - 1, oz - 5, ox + 5, ly - 1, oz + 5, Material.GLASS);
        Construir.toro(w, ox - 5, ly, oz - 5, true);
        Construir.toro(w, ox + 5, ly, oz + 5, true);

        construirSuelo();
    }

    /** Arena "Suelo Maldito": las baldosas se desmoronan al pisarlas. */
    private void construirSuelo() {
        int cx = ox + 100, cz = oz;
        Construir.caja(w, cx - 14, baseY - 12, cz - 14, cx + 14, baseY + 10, cz + 14, Material.AIR);
        for (int capa = 0; capa < 2; capa++) {
            int y = baseY - capa * 7;
            for (int x = -10; x <= 10; x++)
                for (int z = -10; z <= 10; z++)
                    Construir.set(w, cx + x, y, cz + z, ((x + z) & 1) == 0 ? Material.RED_CONCRETE : Material.WHITE_CONCRETE);
        }
        Construir.anillo(w, cx, baseY - 10, baseY + 8, cz, 15, Material.BARRIER);
        Construir.torii(w, cx, baseY - 12, cz - 13, true);
    }

    // ------------------------------------------------------------------ flujo

    public void tickAuto(int dia, LocalTime t) {
        if (pl.data.gulagHecho || !pl.getConfig().getBoolean("gulag.activo", true)) return;
        if (!pl.getConfig().getBoolean("gulag.automatico", true)) return;
        if (dia != pl.getConfig().getInt("gulag.dia", 5)) return;
        if (fase == Fase.INACTIVO && !t.isBefore(pl.hora("gulag.hora-lobby", "14:00"))) abrirLobby();
        if (fase == Fase.LOBBY && !t.isBefore(pl.hora("gulag.hora-inicio", "14:30"))) iniciar();
    }

    public void abrirLobby() {
        if (fase != Fase.INACTIVO) return;
        construir();
        fase = Fase.LOBBY;
        List<String[]> frames = new ArrayList<>();
        frames.add(new String[]{"&4☠", ""});
        frames.add(new String[]{"&4&l☠ G", ""});
        frames.add(new String[]{"&4&l☠ GU", ""});
        frames.add(new String[]{"&4&l☠ GUL", ""});
        frames.add(new String[]{"&4&l☠ GULA", ""});
        frames.add(new String[]{"&4&l☠ GULAG ☠", ""});
        frames.add(new String[]{"&c&l☠ GULAG ☠", "&7Los caídos tienen una última oportunidad"});
        frames.add(new String[]{"&4&l☠ GULAG ☠", "&7Los caídos tienen una última oportunidad"});
        Fx.animate(Bukkit.getOnlinePlayers(), frames, 3, 80);
        Fx.soundAll("gulag_abre", Sound.BLOCK_END_PORTAL_SPAWN, 1f, 0.6f);
        Fx.broadcast("&4&lEL GULAG SE HA ABIERTO. &7Los jugadores caídos pueden entrar ahora. Comienza a las &f"
                + pl.getConfig().getString("gulag.hora-inicio", "14:30") + "&7. Usa &f/gulag ver &7para mirar.");
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (pl.data.get(p).estado == Data.Estado.MUERTO && !pl.bypass(p)) llegaMuerto(p);
        }
    }

    public void llegaMuerto(Player p) {
        if (!aceptaMuertos()) {
            p.kickPlayer(Fx.c(pl.getConfig().getString("mensajes.muerto").replace("%dia%", String.valueOf(pl.getConfig().getInt("gulag.dia", 5)))));
            return;
        }
        if (w == null) construir();
        participantes.add(p.getUniqueId());
        prepararJugador(p, GameMode.ADVENTURE);
        p.teleport(lobby());
        Fx.animate(List.of(p), Fx.typewriter("&4&l", "BIENVENIDO AL GULAG", "&7Gana y vuelves. Pierde y desapareces."), 2, 60);
        Fx.sound(p, "gulag_llegada", Sound.AMBIENT_CAVE, 1f, 0.6f);
        if (fase == Fase.EN_CURSO) Fx.msg(p, "&7El gulag ya comenzó, entrarás en el siguiente grupo.");
    }

    private void prepararJugador(Player p, GameMode gm) {
        p.getInventory().clear();
        p.getActivePotionEffects().forEach(e -> p.removePotionEffect(e.getType()));
        p.setGameMode(gm);
        p.setHealth(p.getAttribute(Attribute.GENERIC_MAX_HEALTH).getValue());
        p.setFoodLevel(20);
        p.setSaturation(10);
        p.setFireTicks(0);
        p.setFallDistance(0);
    }

    public void iniciar() {
        if (fase == Fase.INACTIVO) abrirLobby();
        if (fase != Fase.LOBBY) return;
        fase = Fase.EN_CURSO;
        Fx.broadcast("&4&l¡EL GULAG COMIENZA!");
        Fx.soundAll("gulag_inicio", Sound.EVENT_RAID_HORN, 1f, 1f);
        DesafioExtremo.later(this::siguienteGrupo, 100L);
    }

    private List<Player> enEspera() {
        List<Player> l = new ArrayList<>();
        for (UUID id : participantes) {
            Player p = Bukkit.getPlayer(id);
            if (p != null && p.isOnline() && !ganadores.contains(id) && !perdedores.contains(id)) l.add(p);
        }
        return l;
    }

    private void siguienteGrupo() {
        if (fase != Fase.EN_CURSO) return;
        List<Player> espera = enEspera();
        if (espera.isEmpty()) { terminar(); return; }
        Collections.shuffle(espera);
        int tam = Math.max(2, pl.getConfig().getInt("gulag.tamano-grupo", 4));
        List<Player> grupo = new ArrayList<>(espera.subList(0, Math.min(tam, espera.size())));
        // evita dejar a uno solo para el final
        if (espera.size() - grupo.size() == 1) grupo.add(espera.get(grupo.size()));
        List<String> modos = pl.getConfig().getStringList("gulag.modos");
        if (modos.isEmpty()) modos = List.of("arena", "suelo");
        modoRonda = modos.get(new Random().nextInt(modos.size()));
        if (grupo.size() == 1) modoRonda = "arena";
        empezarRonda(grupo);
    }

    private void empezarRonda(List<Player> grupo) {
        rondaActiva = true;
        peleando.clear();
        vivosRonda.clear();
        sueloPisado.clear();
        if (modoRonda.equals("suelo")) construirSuelo();
        Location c = modoRonda.equals("suelo") ? centroSuelo() : centroArena();
        double rad = modoRonda.equals("suelo") ? 7 : 11;
        for (int i = 0; i < grupo.size(); i++) {
            Player p = grupo.get(i);
            double a = Math.PI * 2 * i / grupo.size();
            Location l = c.clone().add(Math.cos(a) * rad, 0, Math.sin(a) * rad);
            l.setDirection(c.toVector().subtract(l.toVector()));
            prepararJugador(p, GameMode.SURVIVAL);
            p.teleport(l);
            darKit(p);
            p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 100, 10, false, false, false));
            peleando.add(p.getUniqueId());
            vivosRonda.add(p.getUniqueId());
        }
        String nombreModo = modoRonda.equals("suelo") ? "SUELO MALDITO" : "DOJO DEL YOMI";
        String reglas = modoRonda.equals("suelo") ? "&7El suelo se desmorona. ¡No caigas!" : "&7Todos contra todos. Solo uno sobrevive.";
        List<Player> espect = espectadoresRonda();
        Fx.animate(espect, List.of(
                new String[]{"&4&l" + nombreModo, reglas},
                new String[]{"&c&l5", reglas}, new String[]{"&c&l4", reglas}, new String[]{"&6&l3", reglas},
                new String[]{"&e&l2", reglas}, new String[]{"&a&l1", reglas},
                new String[]{"&4&l⚔ ¡LUCHA! ⚔", "&7" + Fx.join(grupo, Player::getName)}), 20, 30);
        for (int i = 1; i <= 5; i++) {
            final int k = i;
            DesafioExtremo.later(() -> {
                for (Player p : espectadoresRonda()) Fx.sound(p, "gulag_cuenta", Sound.BLOCK_NOTE_BLOCK_BASEDRUM, 1f, 0.5f + k * 0.1f);
            }, 20L * k);
        }
        DesafioExtremo.later(() -> {
            pvp = true;
            for (Player p : espectadoresRonda()) Fx.sound(p, "gulag_lucha", Sound.ENTITY_WITHER_SHOOT, 1f, 0.8f);
            if (grupo.size() == 1) spawnGuardian();
        }, 120L);

        int limite = pl.getConfig().getInt("gulag.segundos-por-ronda", 240);
        final int[] s = {limite + 6};
        if (rondaTask != null) rondaTask.cancel();
        rondaTask = DesafioExtremo.timer(() -> {
            s[0]--;
            for (UUID id : peleando) {
                Player p = Bukkit.getPlayer(id);
                if (p != null) Fx.actionbar(p, "&4☠ &7Vivos: &c" + vivosRonda.size() + " &8| &7Tiempo: &e" + Fx.time(Math.max(0, s[0])));
            }
            if (modoRonda.equals("suelo") && pvp) tickSuelo();
            // jugadores desconectados = fuera
            for (UUID id : new ArrayList<>(vivosRonda)) {
                Player p = Bukkit.getPlayer(id);
                if (p == null || !p.isOnline()) fuera(id, null);
            }
            if (s[0] <= 0) tiempoAgotado();
        }, 20L, 20L);
    }

    private void tickSuelo() {
        for (UUID id : new ArrayList<>(vivosRonda)) {
            Player p = Bukkit.getPlayer(id);
            if (p == null) continue;
            if (p.getLocation().getY() < baseY - 10) { fuera(id, null); continue; }
            Block b = p.getLocation().clone().subtract(0, 0.2, 0).getBlock();
            if (b.getType() == Material.RED_CONCRETE || b.getType() == Material.WHITE_CONCRETE) {
                if (sueloPisado.add(b)) {
                    DesafioExtremo.later(() -> b.setType(Material.ORANGE_STAINED_GLASS, false), 4L);
                    DesafioExtremo.later(() -> b.setType(Material.AIR, false), 14L);
                }
            }
        }
    }

    @EventHandler
    public void onMove(PlayerMoveEvent e) {
        if (fase != Fase.EN_CURSO || !modoRonda.equals("suelo") || !pvp) return;
        Player p = e.getPlayer();
        if (!vivosRonda.contains(p.getUniqueId())) return;
        if (e.getTo() != null && e.getTo().getY() < baseY - 10) { fuera(p.getUniqueId(), null); return; }
        Block b = e.getTo() == null ? null : e.getTo().clone().subtract(0, 0.2, 0).getBlock();
        if (b != null && (b.getType() == Material.RED_CONCRETE || b.getType() == Material.WHITE_CONCRETE) && sueloPisado.add(b)) {
            DesafioExtremo.later(() -> b.setType(Material.ORANGE_STAINED_GLASS, false), 4L);
            DesafioExtremo.later(() -> b.setType(Material.AIR, false), 14L);
        }
    }

    private void darKit(Player p) {
        PlayerInventory inv = p.getInventory();
        if (modoRonda.equals("suelo")) {
            ItemStack palo = nombrado(Material.BAMBOO, "&dBambú del Viento", "&7Empuja a tus rivales al vacío");
            palo.addUnsafeEnchantment(Enchantment.KNOCKBACK, 2);
            inv.addItem(palo, new ItemStack(Material.SNOWBALL, 16));
        } else {
            inv.addItem(nombrado(Material.IRON_SWORD, "&cKatana del Condenado", "&7Última oportunidad"),
                    new ItemStack(Material.BOW), new ItemStack(Material.ARROW, 12),
                    new ItemStack(Material.GOLDEN_APPLE, 2), new ItemStack(Material.COOKED_BEEF, 8));
            inv.setHelmet(new ItemStack(Material.IRON_HELMET));
            inv.setChestplate(new ItemStack(Material.IRON_CHESTPLATE));
            inv.setLeggings(new ItemStack(Material.IRON_LEGGINGS));
            inv.setBoots(new ItemStack(Material.IRON_BOOTS));
            inv.setItemInOffHand(new ItemStack(Material.SHIELD));
        }
    }

    private static ItemStack nombrado(Material m, String n, String lore) {
        ItemStack i = new ItemStack(m);
        ItemMeta im = i.getItemMeta();
        im.setDisplayName(Fx.c(n));
        im.setLore(List.of(Fx.c(lore)));
        i.setItemMeta(im);
        return i;
    }

    private void spawnGuardian() {
        Location l = centroArena();
        Zombie z = w.spawn(l, Zombie.class, zz -> {
            zz.setCustomName(Fx.c("&4&lGuardián del Gulag"));
            zz.setCustomNameVisible(true);
            zz.setAdult();
            zz.setRemoveWhenFarAway(false);
            zz.getAttribute(Attribute.GENERIC_MAX_HEALTH).setBaseValue(50);
            zz.setHealth(50);
            zz.getAttribute(Attribute.GENERIC_ATTACK_DAMAGE).setBaseValue(6);
            zz.getEquipment().setItemInMainHand(new ItemStack(Material.IRON_AXE));
            zz.getEquipment().setHelmet(new ItemStack(Material.WITHER_SKELETON_SKULL));
            zz.getEquipment().setChestplate(new ItemStack(Material.IRON_CHESTPLATE));
            zz.getEquipment().setItemInMainHandDropChance(0);
            zz.getEquipment().setHelmetDropChance(0);
            zz.getEquipment().setChestplateDropChance(0);
        });
        guardian = z;
        Fx.broadcast("&7Solo hay un combatiente: deberá vencer al &4Guardián del Gulag&7.");
    }

    @EventHandler
    public void onGuardianDeath(EntityDeathEvent e) {
        if (guardian != null && e.getEntity().equals(guardian)) {
            e.getDrops().clear();
            guardian = null;
            if (vivosRonda.size() == 1) finRonda(vivosRonda.iterator().next());
        }
    }

    private void tiempoAgotado() {
        // gana quien tenga más vida
        UUID mejor = null;
        double hp = -1;
        for (UUID id : vivosRonda) {
            Player p = Bukkit.getPlayer(id);
            if (p != null && p.getHealth() > hp) { hp = p.getHealth(); mejor = id; }
        }
        if (guardian != null && mejor != null && guardian.getHealth() > hp) mejor = null;
        Fx.broadcast("&e¡Se acabó el tiempo de la ronda! &7Gana quien tenga más vida.");
        for (UUID id : new ArrayList<>(vivosRonda)) if (!id.equals(mejor)) fuera(id, null);
        if (mejor != null) finRonda(mejor);
        else finRonda(null);
    }

    /** Un jugador cae en la ronda. */
    private void fuera(UUID id, Player asesino) {
        if (!vivosRonda.remove(id)) return;
        perdedores.add(id);
        Player p = Bukkit.getPlayer(id);
        String nombre = p != null ? p.getName() : pl.data.get(id).nombre;
        if (p != null) {
            p.getWorld().strikeLightningEffect(p.getLocation());
            prepararJugador(p, GameMode.SPECTATOR);
            p.teleport(lobby());
            Fx.title(p, "&4&lHAS CAÍDO", "&7Quedas eliminado del Desafío Extremo", 5, 60, 10);
        }
        for (Player v : espectadoresRonda()) {
            Fx.title(v, "", "&4☠ &c" + nombre + " &7cayó en el gulag" + (asesino != null ? " &8(" + asesino.getName() + ")" : ""), 0, 40, 10);
            Fx.sound(v, "gulag_caida", Sound.ENTITY_WITHER_HURT, 0.6f, 0.8f);
        }
        if (vivosRonda.size() == 1 && guardian == null) finRonda(vivosRonda.iterator().next());
        else if (vivosRonda.isEmpty()) finRonda(null);
    }

    private void finRonda(UUID ganador) {
        if (rondaTask != null) { rondaTask.cancel(); rondaTask = null; }
        if (!rondaActiva) return;
        rondaActiva = false;
        pvp = false;
        if (guardian != null) { guardian.remove(); guardian = null; }
        if (ganador != null) {
            vivosRonda.remove(ganador);
            ganadores.add(ganador);
            Player g = Bukkit.getPlayer(ganador);
            String n = g != null ? g.getName() : pl.data.get(ganador).nombre;
            if (g != null) {
                prepararJugador(g, GameMode.ADVENTURE);
                g.teleport(lobby());
                g.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, g.getLocation().add(0, 1, 0), 80, 0.6, 1, 0.6, 0.3);
            }
            List<String[]> frames = new ArrayList<>();
            frames.add(new String[]{"&6&l✦", ""});
            frames.add(new String[]{"&e&l✦ " + n.toUpperCase() + " ✦", ""});
            frames.add(new String[]{"&6&l✦ " + n.toUpperCase() + " ✦", "&eSobrevivió al gulag y &lRENACE"});
            Fx.animate(Bukkit.getOnlinePlayers(), frames, 4, 60);
            Fx.soundAll("gulag_gana", Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
        }
        peleando.clear();
        DesafioExtremo.later(this::siguienteGrupo, 140L);
    }

    private void terminar() {
        fase = Fase.TERMINADO;
        pvp = false;
        pl.data.gulagHecho = true;
        int vidasRev = pl.getConfig().getInt("gulag.vidas-al-revivir", 1);
        World main = Bukkit.getWorlds().get(0);
        for (UUID id : ganadores) {
            Data.PJ pj = pl.data.get(id);
            pl.vidas.revivir(pj, vidasRev);
            Player p = Bukkit.getPlayer(id);
            if (p != null) {
                prepararJugador(p, GameMode.SURVIVAL);
                p.teleport(puntoRenacer(main));
                for (String s : pl.getConfig().getStringList("gulag.kit-renacer")) {
                    String[] a = s.split(":");
                    Material m = Material.matchMaterial(a[0]);
                    if (m != null) p.getInventory().addItem(new ItemStack(m, a.length > 1 ? Integer.parseInt(a[1]) : 1));
                }
                p.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 20 * 30, 4));
                Fx.title(p, "&6&lHAS RENACIDO", "&7Tienes &c" + vidasRev + " vida(s)&7. No la desperdicies.", 10, 80, 20);
            }
        }
        // perdedores y ausentes quedan eliminados
        for (Data.PJ pj : pl.data.jugadores.values()) {
            if (pj.estado == Data.Estado.MUERTO) {
                pj.estado = Data.Estado.ELIMINADO;
                Player p = Bukkit.getPlayer(pj.id);
                if (p != null && !pl.bypass(p)) {
                    DesafioExtremo.later(() -> p.kickPlayer(Fx.c(pl.getConfig().getString("mensajes.eliminado"))), 100L);
                }
            }
        }
        participantes.clear();
        pl.data.save();
        Fx.animate(Bukkit.getOnlinePlayers(), List.of(
                new String[]{"&4&l☠ GULAG ☠", ""},
                new String[]{"&8&l☠ GULAG CERRADO ☠", "&7" + ganadores.size() + " jugador(es) regresan al Desafío"}), 10, 80);
        Fx.soundAll("gulag_cierra", Sound.BLOCK_END_PORTAL_FRAME_FILL, 1f, 0.5f);
        // devuelve a los espectadores
        for (UUID id : new ArrayList<>(espectadores.keySet())) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) dejarDeVer(p);
        }
    }

    private Location puntoRenacer(World main) {
        Random r = new Random();
        int rad = pl.getConfig().getInt("gulag.radio-renacer", 500);
        Location s = main.getSpawnLocation();
        for (int i = 0; i < 20; i++) {
            int x = s.getBlockX() + r.nextInt(rad * 2) - rad, z = s.getBlockZ() + r.nextInt(rad * 2) - rad;
            int y = main.getHighestBlockYAt(x, z);
            Material top = main.getBlockAt(x, y, z).getType();
            if (top != Material.WATER && top != Material.LAVA) return new Location(main, x + 0.5, y + 1, z + 0.5);
        }
        return s;
    }

    /** Parada de emergencia (onDisable): no deja a nadie atrapado. */
    public void detenerSeguro() {
        if (guardian != null) guardian.remove();
        if (rondaTask != null) rondaTask.cancel();
    }

    public void cancelar() {
        detenerSeguro();
        fase = pl.data.gulagHecho ? Fase.TERMINADO : Fase.INACTIVO;
        pvp = false;
        for (UUID id : participantes) {
            Player p = Bukkit.getPlayer(id);
            if (p != null && !pl.bypass(p)) p.kickPlayer(Fx.c("&cEl gulag fue cancelado por el staff."));
        }
        participantes.clear();
        peleando.clear();
        vivosRonda.clear();
        ganadores.clear();
        perdedores.clear();
    }

    // ------------------------------------------------------------------ espectadores

    private List<Player> espectadoresRonda() {
        List<Player> l = new ArrayList<>();
        for (UUID id : participantes) { Player p = Bukkit.getPlayer(id); if (p != null) l.add(p); }
        for (UUID id : espectadores.keySet()) { Player p = Bukkit.getPlayer(id); if (p != null) l.add(p); }
        return l;
    }

    public void ver(Player p) {
        if (!enCurso()) { Fx.msg(p, "&cEl gulag no está activo."); return; }
        if (participantes.contains(p.getUniqueId())) return;
        espectadores.put(p.getUniqueId(), p.getLocation());
        modoEsp.put(p.getUniqueId(), p.getGameMode());
        p.setGameMode(GameMode.SPECTATOR);
        p.teleport(lobby());
        Fx.msg(p, "&7Estás mirando el gulag. Usa &f/gulag salir &7para volver.");
    }

    public void dejarDeVer(Player p) {
        Location l = espectadores.remove(p.getUniqueId());
        GameMode gm = modoEsp.remove(p.getUniqueId());
        if (l == null) return;
        p.teleport(l);
        p.setGameMode(gm != null ? gm : GameMode.SURVIVAL);
    }

    public boolean viendo(Player p) { return espectadores.containsKey(p.getUniqueId()); }

    // ------------------------------------------------------------------ protección

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDamage(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player p) || !participa(p)) return;
        if (!vivosRonda.contains(p.getUniqueId()) || !pvp) {
            e.setCancelled(true);
            return;
        }
        if (e.isCancelled()) return;
        if (e.getFinalDamage() >= p.getHealth()) {
            e.setCancelled(true);
            Player asesino = null;
            if (e instanceof EntityDamageByEntityEvent ed) {
                if (ed.getDamager() instanceof Player d) asesino = d;
                else if (ed.getDamager() instanceof Projectile pr && pr.getShooter() instanceof Player d) asesino = d;
            }
            fuera(p.getUniqueId(), asesino);
        }
    }

    @EventHandler
    public void onFood(FoodLevelChangeEvent e) {
        if (e.getEntity() instanceof Player p && participa(p) && !vivosRonda.contains(p.getUniqueId())) e.setCancelled(true);
    }

    @EventHandler
    public void onBreak(BlockBreakEvent e) {
        if ((participa(e.getPlayer()) || viendo(e.getPlayer())) && !pl.bypass(e.getPlayer())) e.setCancelled(true);
    }

    @EventHandler
    public void onPlace(BlockPlaceEvent e) {
        if ((participa(e.getPlayer()) || viendo(e.getPlayer())) && !pl.bypass(e.getPlayer())) e.setCancelled(true);
    }

    @EventHandler
    public void onDrop(PlayerDropItemEvent e) {
        if (participa(e.getPlayer())) e.setCancelled(true);
    }

    @EventHandler
    public void onCmd(PlayerCommandPreprocessEvent e) {
        Player p = e.getPlayer();
        if (participa(p) && !pl.bypass(p)) {
            String m = e.getMessage().toLowerCase();
            if (!m.startsWith("/gulag") && !m.startsWith("/vidas") && !m.startsWith("/msg") && !m.startsWith("/tell")) {
                e.setCancelled(true);
                Fx.msg(p, "&cNo puedes usar comandos en el gulag.");
            }
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        Player p = e.getPlayer();
        if (viendo(p)) dejarDeVer(p);
        if (vivosRonda.contains(p.getUniqueId())) fuera(p.getUniqueId(), null);
    }

    public String resumen() {
        return "&7Fase: &f" + fase + " &8| &7En espera: &f" + enEspera().size() + " &8| &7Ganadores: &a" + ganadores.size()
                + " &8| &7Eliminados: &c" + perdedores.size();
    }
}
