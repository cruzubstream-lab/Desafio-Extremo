package hyro.desafio;

import org.bukkit.*;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.*;
import java.util.function.Consumer;

/** Menú principal /desafioextremo con todas las categorías del evento. */
public class Menu implements Listener, CommandExecutor {

    private static class Vista implements InventoryHolder {
        Inventory inv;
        final Map<Integer, Consumer<ClickType>> acciones = new HashMap<>();
        @Override public Inventory getInventory() { return inv; }
    }

    private final DesafioExtremo pl;

    public Menu(DesafioExtremo pl) {
        this.pl = pl;
        Bukkit.getPluginManager().registerEvents(this, pl);
    }

    @Override
    public boolean onCommand(CommandSender s, Command c, String l, String[] a) {
        if (s instanceof Player p) principal(p);
        else s.sendMessage("Solo jugadores.");
        return true;
    }

    // ------------------------------------------------------------------ utilidades

    private static ItemStack icono(Material m, String nombre, String... lore) {
        ItemStack it = new ItemStack(m);
        ItemMeta im = it.getItemMeta();
        im.setDisplayName(Fx.c(nombre));
        List<String> ls = new ArrayList<>();
        for (String x : lore) ls.add(Fx.c(x));
        im.setLore(ls);
        im.addItemFlags(ItemFlag.values());
        it.setItemMeta(im);
        return it;
    }

    private static ItemStack conLore(ItemStack base, String... extra) {
        ItemStack it = base.clone();
        ItemMeta im = it.getItemMeta();
        List<String> ls = im.hasLore() ? new ArrayList<>(im.getLore()) : new ArrayList<>();
        ls.add("");
        for (String x : extra) ls.add(Fx.c(x));
        im.setLore(ls);
        it.setItemMeta(im);
        return it;
    }

    private Vista nueva(int filas, String titulo) {
        Vista v = new Vista();
        v.inv = Bukkit.createInventory(v, filas * 9, Fx.c(titulo));
        ItemStack vidrio = icono(Material.BLACK_STAINED_GLASS_PANE, " ");
        for (int i = 0; i < v.inv.getSize(); i++) v.inv.setItem(i, vidrio);
        return v;
    }

    private void poner(Vista v, int slot, ItemStack it, Consumer<ClickType> accion) {
        v.inv.setItem(slot, it);
        if (accion != null) v.acciones.put(slot, accion);
    }

    private void volver(Vista v, Player p) {
        poner(v, v.inv.getSize() - 5, icono(Material.ARROW, "&7« Volver"), c -> principal(p));
    }

    private boolean admin(Player p) { return p.hasPermission("desafio.admin"); }

    private void dar(Player p, ItemStack it) {
        if (it == null) return;
        for (ItemStack sobra : p.getInventory().addItem(it).values()) p.getWorld().dropItem(p.getLocation(), sobra);
        p.playSound(p.getLocation(), Sound.ENTITY_ITEM_PICKUP, 1f, 1.2f);
    }

    private String onOff(boolean b) { return b ? "&a&lACTIVADO" : "&c&lDESACTIVADO"; }

    // ------------------------------------------------------------------ principal

    public void principal(Player p) {
        Vista v = nueva(6, "&4&l☯ DESAFÍO EXTREMO");
        Data.PJ pj = pl.data.get(p);
        boolean op = admin(p);
        String tiempo = (op && pl.getConfig().getBoolean("horario.op-entran-siempre", true)) ? "∞ (OP)" : Fx.time(pl.segundosRestantes(p));
        poner(v, 4, icono(Material.CLOCK, "&e&lMi estado",
                "&7Vidas: &c" + pj.vidas + " &8(" + pj.estado + ")",
                "&7Tiempo restante hoy: &e" + tiempo,
                "&7Día del evento: &f" + (pl.data.iniciado ? pl.dia() : "no iniciado"),
                "&7PvP: " + (pl.pvp.activo() ? "&cactivado" : "&adesactivado"),
                "&7Servidor: " + (pl.abierto() ? "&aabierto" : "&ccerrado") + " &8(2 PM - 8 PM)"), null);

        poner(v, 19, icono(Material.NETHERITE_SWORD, "&6&lArmas legendarias", "&7Kusanagi, Muramasa, Raijin...", "", op ? "&eClic: ver y obtener" : "&eClic: ver recetas"), c -> legendarios(p));
        poner(v, 20, icono(Material.AMETHYST_SHARD, "&d&lMateriales", "&7Drops de yōkai y jefes", "", op ? "&eClic: ver y obtener" : "&eClic: ver"), c -> materiales(p));
        poner(v, 21, icono(Material.PAPER, "&5&lPergaminos", "&7Encantamientos personalizados", "", "&eClic: ver"), c -> pergaminos(p));
        poner(v, 22, icono(Material.WRITABLE_BOOK, "&b&lMisiones", "&7Misiones del día", "", "&eClic: abrir"), c -> pl.misiones.abrir(p));
        poner(v, 23, icono(Material.WHITE_BANNER, "&f&lEquipos", "&7/team create, invite, menu...", "", "&eClic: elegir color del equipo"), c -> {
            p.closeInventory();
            p.performCommand("team menu");
        });
        poner(v, 24, icono(Material.KNOWLEDGE_BOOK, "&e&lRecetas", "&7Cómo craftear cada objeto", "", "&eClic: ver en el chat"), c -> {
            p.closeInventory();
            for (String r : pl.items.descripcionRecetas()) p.sendMessage(Fx.c(r));
            for (String r : pl.encantos.descripcionRecetas()) p.sendMessage(Fx.c(r));
        });
        poner(v, 25, icono(Material.COMPASS, "&a&lIr al spawn", "", "&eClic: teletransportarse"), c -> {
            p.closeInventory();
            if (op || !pl.data.iniciado) p.teleport(Bukkit.getWorlds().get(0).getSpawnLocation());
            else Fx.msg(p, "&cDurante el evento solo el staff puede teletransportarse.");
        });

        if (op) {
            poner(v, 37, icono(Material.ZOMBIE_HEAD, "&c&lYōkai", "&7Hacer aparecer yōkai", "", "&eClic: abrir"), c -> yokai(p));
            poner(v, 38, icono(Material.WITHER_SKELETON_SKULL, "&4&lJefes", "&7Shuten, Tamamo, Jorōgumo, Orochi", "", "&eClic: abrir"), c -> jefes(p));
            poner(v, 39, icono(Material.TARGET, "&6&lRuleta del Destino", "&7Automática: " + onOff(pl.ruleta.auto()), "", "&eClic: controlar"), c -> ruleta(p));
            poner(v, 40, icono(Material.IRON_SWORD, "&c&lPvP", "&7Ahora: " + (pl.pvp.activo() ? "&cactivado" : "&adesactivado"),
                    "&7Automático: " + onOff(pl.pvp.auto()), "", "&eClic: controlar"), c -> pvp(p));
            poner(v, 41, icono(Material.NETHER_STAR, "&e&lEvento", "&7Iniciar, día, gulag, final, mapa", "", "&eClic: controlar"), c -> evento(p));
            poner(v, 42, icono(Material.SKELETON_SKULL, "&6&lDificultad", "&7Modificadores activos: &f" + pl.data.modificadores.size(), "", "&eClic: controlar"), c -> dificultad(p));
            poner(v, 43, icono(Material.MOSSY_STONE_BRICKS, "&5&lMazmorras", "&7Ir, abrir o sellar", "", "&eClic: abrir"), c -> mazmorras(p));
        }
        p.openInventory(v.inv);
        p.playSound(p.getLocation(), Sound.BLOCK_ENDER_CHEST_OPEN, 0.6f, 1.4f);
    }

    // ------------------------------------------------------------------ objetos

    private void legendarios(Player p) {
        Vista v = nueva(4, "&6&lArmas legendarias");
        int slot = 10;
        for (Items.Def d : pl.items.defs.values()) {
            if (!d.legendario && !d.id.equals("ofuda")) continue;
            ItemStack it = pl.items.crear(d.id, 1);
            if (it == null) continue;
            poner(v, slot, admin(p) ? conLore(it, "&eClic: obtener") : it, admin(p) ? c -> dar(p, pl.items.crear(d.id, 1)) : null);
            slot += (slot % 9 == 7) ? 3 : 1;
        }
        volver(v, p);
        p.openInventory(v.inv);
    }

    private void materiales(Player p) {
        Vista v = nueva(4, "&d&lMateriales");
        int slot = 10;
        for (Items.Def d : pl.items.defs.values()) {
            if (d.legendario || d.id.equals("ofuda")) continue;
            ItemStack it = pl.items.crear(d.id, 1);
            if (it == null) continue;
            poner(v, slot, admin(p) ? conLore(it, "&eClic: 1   &eShift+clic: 16") : it,
                    admin(p) ? c -> dar(p, pl.items.crear(d.id, c.isShiftClick() ? 16 : 1)) : null);
            slot += (slot % 9 == 7) ? 3 : 1;
        }
        volver(v, p);
        p.openInventory(v.inv);
    }

    private void pergaminos(Player p) {
        Vista v = nueva(3, "&5&lPergaminos");
        int slot = 10;
        for (String id : pl.encantos.lista.keySet()) {
            ItemStack it = pl.encantos.pergamino(id, 1);
            poner(v, slot++, admin(p) ? conLore(it, "&eClic izq: nivel I   &eClic der: nivel II") : it,
                    admin(p) ? c -> dar(p, pl.encantos.pergamino(id, c.isRightClick() ? Math.min(2, pl.encantos.lista.get(id).max) : 1)) : null);
        }
        volver(v, p);
        p.openInventory(v.inv);
    }

    // ------------------------------------------------------------------ criaturas

    private void yokai(Player p) {
        Vista v = nueva(3, "&c&lYōkai");
        String[][] ys = {{"oni", "&c&lOni", "ZOMBIE_HEAD"}, {"tengu", "&3&lTengu", "FEATHER"}, {"kappa", "&2&lKappa", "TURTLE_SCUTE"},
                {"yurei", "&b&lYūrei", "GHAST_TEAR"}, {"gaki", "&6&lGaki", "BONE_MEAL"}, {"jorogumo_cria", "&5&lHija de Jorōgumo", "STRING"}};
        int slot = 10;
        for (String[] y : ys) {
            poner(v, slot++, icono(Material.valueOf(y[2]), y[1], "", "&eClic: aparece delante de ti", "&eShift+clic: 5"), c -> {
                int n = c.isShiftClick() ? 5 : 1;
                for (int i = 0; i < n; i++) pl.yokai.spawn(y[0], p.getLocation().add(p.getLocation().getDirection().setY(0).normalize().multiply(4)));
            });
        }
        poner(v, 17, icono(Material.GOLDEN_CARROT, "&6&lKitsune Dorado", "&7Mini evento de caza", "", "&eClic: aparece"), c -> pl.yokai.spawnKitsuneDorado(p.getLocation().add(3, 0, 3)));
        volver(v, p);
        p.openInventory(v.inv);
    }

    private void jefes(Player p) {
        Vista v = nueva(3, "&4&lJefes");
        String[][] js = {{"shuten", "NETHERITE_AXE"}, {"tamamo", "BLAZE_POWDER"}, {"jorogumo", "SPIDER_EYE"}, {"orochi", "DRAGON_HEAD"}};
        int slot = 10;
        for (String[] j : js) {
            poner(v, slot, icono(Material.valueOf(j[1]), Jefes.nombre(j[0]), "", "&eClic: aparece delante de ti"), c -> {
                p.closeInventory();
                pl.jefes.spawn(j[0], p.getLocation().add(p.getLocation().getDirection().setY(0).normalize().multiply(6)));
            });
            slot += 2;
        }
        volver(v, p);
        p.openInventory(v.inv);
    }

    // ------------------------------------------------------------------ ruleta y PvP

    private void ruleta(Player p) {
        Vista v = nueva(3, "&6&lRuleta del Destino");
        Object[][] cs = {{Ruleta.Color.NARANJA, Material.ORANGE_CONCRETE, "Cambio de dificultad"}, {Ruleta.Color.ROJO, Material.RED_CONCRETE, "Superficie infectada"},
                {Ruleta.Color.CELESTE, Material.LIGHT_BLUE_CONCRETE, "Misión relámpago"}, {Ruleta.Color.VERDE, Material.LIME_CONCRETE, "Anuncio importante"},
                {Ruleta.Color.ROSADO, Material.PINK_CONCRETE, "Mini evento"}};
        int slot = 10;
        for (Object[] c : cs) {
            Ruleta.Color col = (Ruleta.Color) c[0];
            poner(v, slot++, icono((Material) c[1], "&f&l" + col.name(), "&7" + c[2], "", "&eClic: girar y caer aquí"), k -> {
                p.closeInventory();
                pl.ruleta.girar(col);
            });
        }
        poner(v, 16, icono(Material.TARGET, "&6&lGirar al azar", "", "&eClic: girar ahora"), k -> { p.closeInventory(); pl.ruleta.girar(null); });
        poner(v, 4, icono(Material.REPEATER, "&e&lRuleta automática: " + onOff(pl.ruleta.auto()),
                pl.ruleta.auto() ? "&7Siguiente giro en: &f" + Fx.time(pl.ruleta.segundosParaSiguiente()) : "&7Gira sola cada 35-70 min",
                "&8(solo gira con el servidor abierto: 2 PM - 8 PM)", "", "&eClic: " + (pl.ruleta.auto() ? "apagar" : "encender")), k -> {
            if (pl.ruleta.auto()) pl.ruleta.detenerAuto(); else pl.ruleta.iniciarAuto();
            ruleta(p);
        });
        volver(v, p);
        p.openInventory(v.inv);
    }

    private void pvp(Player p) {
        Vista v = nueva(3, "&c&lPvP");
        poner(v, 4, icono(pl.pvp.activo() ? Material.REDSTONE_BLOCK : Material.EMERALD_BLOCK,
                "&f&lAhora: " + (pl.pvp.activo() ? "&c&lACTIVADO" : "&a&lDESACTIVADO"),
                "&7Automático: " + onOff(pl.pvp.auto()),
                pl.pvp.auto() ? "&7Próximo cambio en: &f" + Fx.time(pl.pvp.segundosParaCambio()) : "&7(el automático está pausado)"), null);
        poner(v, 11, icono(Material.REDSTONE_BLOCK, "&c&lActivar PvP ya", "&7Lo fija activado (pausa el automático)"), k -> { pl.pvp.fijar(true); pvp(p); });
        poner(v, 13, icono(Material.CLOCK, "&e&lPvP automático", "&7Se activa 15-25 min y se apaga 1-60 min, al azar", "", "&eClic: encender / reanudar"), k -> {
            pl.pvp.reanudarAuto();
            Fx.msg(p, "&aPvP automático encendido.");
            pvp(p);
        });
        poner(v, 15, icono(Material.EMERALD_BLOCK, "&a&lDesactivar PvP ya", "&7Lo fija desactivado (pausa el automático)"), k -> { pl.pvp.fijar(false); pvp(p); });
        volver(v, p);
        p.openInventory(v.inv);
    }

    // ------------------------------------------------------------------ evento

    private void evento(Player p) {
        Vista v = nueva(4, "&e&lEvento");
        poner(v, 4, icono(Material.NETHER_STAR, pl.data.iniciado ? "&a&lEvento en curso — Día " + pl.dia() : "&c&lEvento NO iniciado",
                "&7Vivos: &a" + pl.data.conEstado(Data.Estado.VIVO).size() + " &7Muertos: &c" + pl.data.conEstado(Data.Estado.MUERTO).size()
                        + " &7Eliminados: &8" + pl.data.conEstado(Data.Estado.ELIMINADO).size()), null);
        poner(v, 10, icono(Material.GRASS_BLOCK, "&a&lPreparar mapa", "&7Construye spawn, mazmorras selladas y gulag", "", "&eClic: construir"), k -> {
            p.closeInventory();
            p.performCommand("desafio preparar");
        });
        poner(v, 11, icono(Material.LIME_DYE, "&a&lIniciar evento", "&7Activa días, horario, 6 h, PvP auto, ruleta", "&cSolo una vez", "", "&eShift+clic: iniciar"), k -> {
            if (!k.isShiftClick()) { Fx.msg(p, "&eUsa Shift+clic para confirmar."); return; }
            p.closeInventory();
            p.performCommand("desafio iniciar");
        });
        poner(v, 12, icono(Material.SUNFLOWER, "&e&lDía +1", "&7Avanza el día del evento (pruebas)"), k -> { p.performCommand("desafio dia " + (Math.max(1, pl.dia()) + 1)); evento(p); });
        poner(v, 13, icono(Material.FIREWORK_STAR, "&e&lDía -1", "&7Retrocede el día del evento (pruebas)"), k -> { p.performCommand("desafio dia " + Math.max(1, pl.dia() - 1)); evento(p); });
        poner(v, 14, icono(Material.CHAIN, "&4&lAbrir gulag", "&7Los muertos pueden entrar"), k -> { p.closeInventory(); pl.gulag.abrirLobby(); });
        poner(v, 15, icono(Material.IRON_BARS, "&4&lEmpezar gulag", "&7Empiezan las rondas"), k -> { p.closeInventory(); pl.gulag.iniciar(); });
        poner(v, 16, icono(Material.DRAGON_HEAD, "&2&lBatalla final", "&7Todos contra Orochi", "", "&eShift+clic: empezar"), k -> {
            if (!k.isShiftClick()) { Fx.msg(p, "&eUsa Shift+clic para confirmar."); return; }
            p.closeInventory();
            pl.fin.iniciar();
        });
        poner(v, 19, icono(Material.COMPASS, "&a&lIr al spawn"), k -> { p.closeInventory(); p.teleport(Bukkit.getWorlds().get(0).getSpawnLocation()); });
        poner(v, 20, icono(Material.BELL, "&b&lEstado en el chat"), k -> { p.closeInventory(); p.performCommand("desafio estado"); });
        poner(v, 21, icono(Material.ENDER_EYE, "&d&lVer el gulag"), k -> { p.closeInventory(); pl.gulag.ver(p); });
        volver(v, p);
        p.openInventory(v.inv);
    }

    private void dificultad(Player p) {
        Vista v = nueva(3, "&6&lDificultad");
        int slot = 9;
        for (Map.Entry<String, String[]> e : Dificultad.MODS.entrySet()) {
            boolean on = pl.data.modificadores.contains(e.getKey());
            poner(v, slot++, icono(on ? Material.REDSTONE_TORCH : Material.LEVER, (on ? "&c&l" : "&7") + e.getValue()[0],
                    "&8" + e.getValue()[1], "", on ? "&aActivo &7— clic: quitar" : "&7Inactivo — &eclic: activar"), k -> {
                if (on) pl.data.modificadores.remove(e.getKey()); else pl.data.modificadores.add(e.getKey());
                pl.data.save();
                dificultad(p);
            });
        }
        volver(v, p);
        p.openInventory(v.inv);
    }

    private void mazmorras(Player p) {
        Vista v = nueva(3, "&5&lMazmorras");
        int slot = 11;
        for (String t : Mazmorras.TIPOS) {
            Location altar = pl.data.mazmorras.get(t);
            boolean sellada = pl.estructuras.sellada(t);
            poner(v, slot, icono(altar == null ? Material.BARRIER : sellada ? Material.CRYING_OBSIDIAN : Material.MOSSY_STONE_BRICKS,
                    "&d&l" + pl.mazmorras.nombre(t),
                    altar == null ? "&7No construida (usa Preparar mapa)" : "&7X:" + altar.getBlockX() + " Y:" + altar.getBlockY() + " Z:" + altar.getBlockZ(),
                    "&7Estado: " + (altar == null ? "-" : sellada ? "&csellada" : "&aabierta") + " &8(día " + pl.desbloqueos.diaMazmorra(t) + ")",
                    "", "&eClic: ir a la entrada", "&eShift+clic: abrir / sellar"), k -> {
                if (altar == null) return;
                if (k.isShiftClick()) {
                    if (pl.estructuras.sellada(t)) pl.estructuras.abrir(t); else pl.estructuras.sellar(t);
                    mazmorras(p);
                } else {
                    p.closeInventory();
                    p.teleport(altar.clone().add(0.5, 1, 33));
                }
            });
            slot += 2;
        }
        volver(v, p);
        p.openInventory(v.inv);
    }

    // ------------------------------------------------------------------ eventos

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder() instanceof Vista v)) return;
        e.setCancelled(true);
        if (e.getClickedInventory() == null || !(e.getClickedInventory().getHolder() instanceof Vista)) return;
        Consumer<ClickType> a = v.acciones.get(e.getRawSlot());
        if (a != null && e.getWhoClicked() instanceof Player p) {
            p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, 0.5f, 1.2f);
            a.accept(e.getClick());
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getInventory().getHolder() instanceof Vista) e.setCancelled(true);
    }
}
