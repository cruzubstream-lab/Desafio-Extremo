package hyro.desafio;

import org.bukkit.*;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.*;

/** Misiones diarias (principal + secundarias) y misiones relámpago de la ruleta celeste. */
public class Misiones implements Listener {

    public static class M {
        final String id, nombre, tipo, objetivo;
        final int cantidad;
        final boolean principal;
        final List<String> premio;
        final Material icono;
        M(String id, boolean principal, String nombre, String tipo, String objetivo, int cantidad, Material icono, String... premio) {
            this.id = id; this.principal = principal; this.nombre = nombre; this.tipo = tipo; this.objetivo = objetivo;
            this.cantidad = cantidad; this.icono = icono; this.premio = Arrays.asList(premio);
        }
    }

    private static class Gui implements InventoryHolder {
        Inventory inv;
        @Override public Inventory getInventory() { return inv; }
    }

    private final DesafioExtremo pl;
    private final LinkedHashMap<String, M> pool = new LinkedHashMap<>();
    // misión relámpago
    private M flash;
    private long flashFin;
    private BossBar flashBar;
    private final Map<UUID, Integer> flashProg = new HashMap<>();
    private final Set<UUID> flashHecho = new HashSet<>();

    public Misiones(DesafioExtremo pl) {
        this.pl = pl;
        // principales
        add(new M("p_shuten", true, "Derrota a Shuten-dōji", "MATAR_JEFE", "shuten", 1, Material.NETHERITE_AXE, "item:fragmento_kami:3", "pergamino", "mat:DIAMOND:5"));
        add(new M("p_tamamo", true, "Derrota a Tamamo-no-Mae", "MATAR_JEFE", "tamamo", 1, Material.BLAZE_POWDER, "item:fragmento_kami:3", "pergamino", "mat:DIAMOND:5"));
        add(new M("p_jorogumo", true, "Derrota a Jorōgumo", "MATAR_JEFE", "jorogumo", 1, Material.SPIDER_EYE, "item:fragmento_kami:3", "pergamino", "mat:DIAMOND:5"));
        add(new M("p_explorar", true, "Explora 2 mazmorras distintas", "VISITAR_MAZMORRA", null, 2, Material.COMPASS, "item:fragmento_kami:2", "mat:GOLDEN_APPLE:3"));
        add(new M("p_forjar", true, "Forja un objeto legendario", "CRAFTEAR_LEGENDARIO", null, 1, Material.ANVIL, "item:fragmento_kami:2", "pergamino", "pergamino"));
        add(new M("p_cazador", true, "Caza 40 yōkai", "MATAR_YOKAI", null, 40, Material.IRON_SWORD, "item:fragmento_kami:2", "pergamino", "mat:EXPERIENCE_BOTTLE:16"));
        add(new M("p_orochi", true, "Sobrevive y derrota a Yamata-no-Orochi", "MATAR_JEFE", "orochi", 1, Material.DRAGON_HEAD, "mat:TOTEM_OF_UNDYING:1"));
        // secundarias
        add(new M("s_oni", false, "Mata 10 Oni", "MATAR_YOKAI", "oni", 10, Material.BONE, "item:cuerno_oni:4", "mat:IRON_INGOT:8"));
        add(new M("s_tengu", false, "Mata 8 Tengu", "MATAR_YOKAI", "tengu", 8, Material.FEATHER, "item:pluma_tengu:4", "mat:ARROW:32"));
        add(new M("s_kappa", false, "Mata 6 Kappa", "MATAR_YOKAI", "kappa", 6, Material.TURTLE_SCUTE, "item:plato_kappa:3", "mat:GOLD_INGOT:8"));
        add(new M("s_yurei", false, "Mata 8 Yūrei", "MATAR_YOKAI", "yurei", 8, Material.GHAST_TEAR, "item:esencia_yurei:3", "item:ofuda:1"));
        add(new M("s_gaki", false, "Mata 8 Gaki", "MATAR_YOKAI", "gaki", 8, Material.BONE_MEAL, "item:hueso_gaki:4", "mat:COOKED_BEEF:16"));
        add(new M("s_aranas", false, "Mata 10 Hijas de Jorōgumo", "MATAR_YOKAI", "jorogumo_cria", 10, Material.STRING, "item:seda_maldita:4", "mat:LAPIS_LAZULI:16"));
        add(new M("s_diamantes", false, "Mina 8 diamantes", "MINAR", "DIAMOND_ORE", 8, Material.DIAMOND_ORE, "item:fragmento_kami:1", "mat:EXPERIENCE_BOTTLE:8"));
        add(new M("s_hierro", false, "Mina 24 menas de hierro", "MINAR", "IRON_ORE", 24, Material.IRON_ORE, "mat:IRON_BLOCK:2", "item:ofuda:1"));
        add(new M("s_oro", false, "Mina 16 menas de oro", "MINAR", "GOLD_ORE", 16, Material.GOLD_ORE, "mat:GOLDEN_APPLE:2"));
        add(new M("s_monstruos", false, "Mata 60 monstruos", "MATAR_MOB", null, 60, Material.ZOMBIE_HEAD, "mat:DIAMOND:2", "item:ofuda:2"));
        add(new M("s_infeccion", false, "Sobrevive a una infección de la superficie", "SOBREVIVIR_INFECCION", null, 1, Material.SCULK, "pergamino"));
        add(new M("s_pvp", false, "Derrota a un jugador", "MATAR_JUGADOR", null, 1, Material.PLAYER_HEAD, "item:fragmento_kami:1", "mat:GOLDEN_APPLE:2"));
        Bukkit.getPluginManager().registerEvents(this, pl);
        DesafioExtremo.timer(this::tickFlash, 20L, 20L);
    }

    private void add(M m) { pool.put(m.id, m); }

    /** Elige las misiones del día (1 principal + 3 secundarias), iguales para todos. */
    public void revisarDia(int dia) {
        if (dia <= 0 || pl.data.diaMisiones == dia) return;
        Random r = new Random(dia * 7919L + (pl.data.fechaInicio == null ? 0 : pl.data.fechaInicio.hashCode()));
        List<M> princ = new ArrayList<>(), sec = new ArrayList<>();
        for (M m : pool.values()) {
            if (m.id.equals("p_orochi")) continue;
            if (m.id.startsWith("s_infeccion") || m.id.equals("s_pvp")) { sec.add(m); continue; }
            (m.principal ? princ : sec).add(m);
        }
        Collections.shuffle(princ, r);
        Collections.shuffle(sec, r);
        List<String> hoy = new ArrayList<>();
        hoy.add(dia >= pl.getConfig().getInt("final.dia", 7) ? "p_orochi" : princ.get(0).id);
        for (int i = 0; i < 3 && i < sec.size(); i++) hoy.add(sec.get(i).id);
        pl.data.misionesHoy = hoy;
        pl.data.diaMisiones = dia;
        pl.data.save();
        Fx.broadcast("&b&lNUEVAS MISIONES DEL DÍA &7— usa &f/misiones");
    }

    private String clave(M m) { return "d" + pl.data.diaMisiones + "_" + m.id; }

    /** Avanza el progreso de un jugador para un tipo de acción. */
    public void progreso(Player p, String tipo, String objetivo, int n) {
        if (!pl.data.iniciado || pl.bypass(p)) return;
        Data.PJ pj = pl.data.get(p);
        for (String id : pl.data.misionesHoy) {
            M m = pool.get(id);
            if (m == null || !m.tipo.equals(tipo)) continue;
            if (m.objetivo != null && !m.objetivo.equals(objetivo)) continue;
            String k = clave(m);
            if (pj.completadas.contains(k)) continue;
            int v = pj.progreso.getOrDefault(k, 0) + n;
            pj.progreso.put(k, v);
            if (v >= m.cantidad) completar(p, m, k);
            else Fx.actionbar(p, (m.principal ? "&6" : "&b") + m.nombre + " &7" + v + "/" + m.cantidad);
        }
        // relámpago
        if (flash != null && flash.tipo.equals(tipo) && (flash.objetivo == null || flash.objetivo.equals(objetivo))
                && !flashHecho.contains(p.getUniqueId())) {
            int v = flashProg.merge(p.getUniqueId(), n, Integer::sum);
            if (v >= flash.cantidad) {
                flashHecho.add(p.getUniqueId());
                darPremios(p, flash.premio);
                Fx.broadcast("&b⚡ &f" + p.getName() + " &bcompletó la misión relámpago.");
                Fx.title(p, "&b&l⚡ MISIÓN RELÁMPAGO", "&fCompletada", 5, 40, 10);
                Fx.sound(p, "mision", Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1.4f);
            } else Fx.actionbar(p, "&b⚡ " + flash.nombre + " &7" + v + "/" + flash.cantidad);
        }
    }

    private void completar(Player p, M m, String k) {
        Data.PJ pj = pl.data.get(p);
        pj.completadas.add(k);
        darPremios(p, m.premio);
        Fx.title(p, m.principal ? "&6&l✦ MISIÓN PRINCIPAL ✦" : "&b&lMISIÓN COMPLETADA", "&f" + m.nombre, 10, 60, 15);
        Fx.sound(p, "mision", Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
        if (m.principal) Fx.broadcast("&6" + p.getName() + " &ecompletó la misión principal: &f" + m.nombre);
        pl.data.save();
    }

    private void darPremios(Player p, List<String> premios) {
        for (String s : premios) {
            String[] a = s.split(":");
            ItemStack it = null;
            switch (a[0]) {
                case "item" -> it = pl.items.crear(a[1], Integer.parseInt(a[2]));
                case "mat" -> {
                    Material m = Material.matchMaterial(a[1]);
                    if (m != null) it = new ItemStack(m, Integer.parseInt(a[2]));
                }
                case "pergamino" -> it = pl.encantos.pergaminoAleatorio();
                default -> {}
            }
            if (it != null) {
                for (ItemStack sobra : p.getInventory().addItem(it).values()) p.getWorld().dropItem(p.getLocation(), sobra);
            }
        }
    }

    // ------------------------------------------------------------------ relámpago (ruleta celeste)

    public void misionRelampago() {
        List<M> opciones = new ArrayList<>();
        for (M m : pool.values()) if (!m.principal && !m.tipo.equals("SOBREVIVIR_INFECCION") && !m.tipo.equals("MATAR_JUGADOR")) opciones.add(m);
        M base = opciones.get(new Random().nextInt(opciones.size()));
        int cant = Math.max(1, base.cantidad / 2);
        flash = new M("flash", false, base.nombre.replaceAll("\\d+", String.valueOf(cant)), base.tipo, base.objetivo, cant, base.icono,
                "item:fragmento_kami:1", "pergamino");
        int min = pl.getConfig().getInt("ruleta.celeste.minutos", 15);
        flashFin = System.currentTimeMillis() + min * 60_000L;
        flashProg.clear();
        flashHecho.clear();
        if (flashBar != null) flashBar.removeAll();
        flashBar = Bukkit.createBossBar("", BarColor.BLUE, BarStyle.SOLID);
        for (Player p : Bukkit.getOnlinePlayers()) flashBar.addPlayer(p);
        Fx.titleAll("&b&l⚡ MISIÓN RELÁMPAGO", "&f" + flash.nombre + " &7(" + min + " min)", 10, 80, 20);
        Fx.broadcast("&b&lMISIÓN RELÁMPAGO: &f" + flash.nombre + " &7— tienes &f" + min + " minutos&7. Premio: Fragmento de Kami + Pergamino.");
        Fx.soundAll("mision_nueva", Sound.BLOCK_BEACON_ACTIVATE, 1f, 1.2f);
    }

    private void tickFlash() {
        if (flash == null) return;
        long left = flashFin - System.currentTimeMillis();
        if (left <= 0) {
            Fx.broadcast("&bLa misión relámpago terminó. &7Completada por &f" + flashHecho.size() + " &7jugador(es).");
            flash = null;
            if (flashBar != null) flashBar.removeAll();
            return;
        }
        for (Player p : Bukkit.getOnlinePlayers()) if (!flashBar.getPlayers().contains(p)) flashBar.addPlayer(p);
        flashBar.setTitle(Fx.c("&b⚡ " + flash.nombre + " &7— " + Fx.time(left / 1000)));
        flashBar.setProgress(Math.max(0, Math.min(1, left / (pl.getConfig().getInt("ruleta.celeste.minutos", 15) * 60_000.0))));
    }

    // ------------------------------------------------------------------ eventos

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        String n = e.getBlock().getType().name().replace("DEEPSLATE_", "");
        if (n.endsWith("_ORE")) progreso(e.getPlayer(), "MINAR", n, 1);
    }

    @EventHandler
    public void onKill(EntityDeathEvent e) {
        Player k = e.getEntity().getKiller();
        if (k != null && e.getEntity() instanceof Monster) progreso(k, "MATAR_MOB", null, 1);
    }

    // ------------------------------------------------------------------ GUI

    public void abrir(Player p) {
        Gui g = new Gui();
        Inventory inv = Bukkit.createInventory(g, 27, Fx.c("&8Misiones — Día " + pl.dia()));
        g.inv = inv;
        Data.PJ pj = pl.data.get(p);
        int slot = 10;
        for (String id : pl.data.misionesHoy) {
            M m = pool.get(id);
            if (m == null) continue;
            String k = clave(m);
            boolean hecha = pj.completadas.contains(k);
            int v = Math.min(m.cantidad, pj.progreso.getOrDefault(k, 0));
            ItemStack it = new ItemStack(hecha ? Material.LIME_DYE : m.icono);
            ItemMeta im = it.getItemMeta();
            im.setDisplayName(Fx.c((m.principal ? "&6&lPRINCIPAL: &e" : "&b&lSECUNDARIA: &f") + m.nombre));
            List<String> lore = new ArrayList<>();
            lore.add(Fx.c("&7Progreso: " + (hecha ? "&a✔ Completada" : "&f" + v + "/" + m.cantidad)));
            lore.add(Fx.c(Fx.bar(v / (double) m.cantidad, 20, "&a", "&8")));
            lore.add("");
            lore.add(Fx.c("&7Recompensa:"));
            for (String pr : m.premio) lore.add(Fx.c("&8- &f" + premioTxt(pr)));
            im.setLore(lore);
            it.setItemMeta(im);
            inv.setItem(slot, it);
            slot += m.principal ? 2 : 2;
        }
        if (flash != null) {
            ItemStack it = new ItemStack(Material.LIGHTNING_ROD);
            ItemMeta im = it.getItemMeta();
            im.setDisplayName(Fx.c("&b&l⚡ RELÁMPAGO: &f" + flash.nombre));
            int v = Math.min(flash.cantidad, flashProg.getOrDefault(p.getUniqueId(), 0));
            im.setLore(List.of(Fx.c("&7Progreso: " + (flashHecho.contains(p.getUniqueId()) ? "&a✔" : "&f" + v + "/" + flash.cantidad)),
                    Fx.c("&7Termina en: &e" + Fx.time((flashFin - System.currentTimeMillis()) / 1000))));
            it.setItemMeta(im);
            inv.setItem(22, it);
        }
        ItemStack info = new ItemStack(Material.CLOCK);
        ItemMeta im = info.getItemMeta();
        im.setDisplayName(Fx.c("&eTu estado"));
        im.setLore(List.of(Fx.c("&7Vidas: &c" + pj.vidas), Fx.c("&7Tiempo restante hoy: &e" + Fx.time(pl.segundosRestantes(p))),
                Fx.c("&7Bajas: &f" + pj.kills)));
        info.setItemMeta(im);
        inv.setItem(4, info);
        p.openInventory(inv);
    }

    private String premioTxt(String s) {
        String[] a = s.split(":");
        return switch (a[0]) {
            case "item" -> a[2] + "x " + org.bukkit.ChatColor.stripColor(Fx.c(pl.items.defs.get(a[1]).nombre));
            case "mat" -> a[2] + "x " + a[1].toLowerCase().replace('_', ' ');
            case "pergamino" -> "Pergamino de encantamiento aleatorio";
            default -> s;
        };
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (e.getInventory().getHolder() instanceof Gui) e.setCancelled(true);
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getInventory().getHolder() instanceof Gui) e.setCancelled(true);
    }
}
