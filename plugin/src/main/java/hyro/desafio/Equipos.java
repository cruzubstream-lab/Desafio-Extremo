package hyro.desafio;

import org.bukkit.*;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

import java.io.File;
import java.io.IOException;
import java.util.*;

/**
 * Equipos de jugadores: /team create|invite|aceptar|kick|disband|salir|menu|chat|info|lista.
 * Máximo 5 miembros, 50 colores únicos, chat privado y etiqueta "(team nombre)" sobre el nick.
 */
public class Equipos implements Listener, CommandExecutor, TabCompleter {

    public static class Eq {
        String nombre;
        UUID lider;
        final List<UUID> miembros = new ArrayList<>();
        int color = -1;
    }

    /** 50 colores: nombre y hex. */
    public static final String[][] COLORES = {
            {"Rojo Oni", "#E02020"}, {"Carmesí", "#9B0D1E"}, {"Sangre", "#6E0000"}, {"Coral", "#FF6F61"}, {"Salmón", "#FA8072"},
            {"Naranja Fuego", "#FF7A00"}, {"Ámbar", "#FFB300"}, {"Mandarina", "#F28500"}, {"Cobre", "#B87333"}, {"Óxido", "#8B3A1A"},
            {"Oro", "#FFD700"}, {"Amarillo Sol", "#FFEA00"}, {"Limón", "#E6F24A"}, {"Mostaza", "#C9A227"}, {"Arena", "#D8C08A"},
            {"Lima", "#9DFF00"}, {"Verde Bambú", "#5DBB2F"}, {"Esmeralda", "#00C26A"}, {"Jade", "#00A86B"}, {"Bosque", "#1E5E2A"},
            {"Oliva", "#808000"}, {"Menta", "#7FFFD4"}, {"Turquesa", "#30D5C8"}, {"Cian", "#00E5FF"}, {"Verde Mar", "#20B2AA"},
            {"Celeste", "#87CEEB"}, {"Azul Cielo", "#4FA9FF"}, {"Azul Rey", "#2050E0"}, {"Zafiro", "#0F52BA"}, {"Marino", "#14213D"},
            {"Índigo", "#4B0082"}, {"Lavanda", "#B57EDC"}, {"Violeta", "#8F00FF"}, {"Púrpura", "#800080"}, {"Amatista", "#9966CC"},
            {"Magenta", "#FF00C8"}, {"Rosa Sakura", "#FFB7C5"}, {"Rosa Fuerte", "#FF2E88"}, {"Fucsia", "#C2185B"}, {"Ciruela", "#8E4585"},
            {"Blanco", "#FFFFFF"}, {"Plata", "#C0C0C0"}, {"Gris Ceniza", "#8A8A8A"}, {"Grafito", "#4A4A4A"}, {"Negro Tinta", "#1A1A1A"},
            {"Marrón", "#7B4A26"}, {"Chocolate", "#5C3317"}, {"Caramelo", "#C68E17"}, {"Hueso", "#E3DAC9"}, {"Neón Kitsune", "#39FF14"}};

    private static class Menu implements InventoryHolder {
        Inventory inv;
        @Override public Inventory getInventory() { return inv; }
    }

    private final DesafioExtremo pl;
    private final File file;
    private final Map<String, Eq> equipos = new LinkedHashMap<>();
    private final Map<UUID, String> deJugador = new HashMap<>();
    private final Map<UUID, String> invitaciones = new HashMap<>();
    private final Set<UUID> chatEquipo = new HashSet<>();
    public static final int MAX = 5;

    public Equipos(DesafioExtremo pl) {
        this.pl = pl;
        this.file = new File(pl.getDataFolder(), "equipos.yml");
        cargar();
        Bukkit.getPluginManager().registerEvents(this, pl);
        DesafioExtremo.later(() -> equipos.values().forEach(this::aplicarScoreboard), 2L);
    }

    // ------------------------------------------------------------------ datos

    private void cargar() {
        YamlConfiguration y = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection s = y.getConfigurationSection("equipos");
        if (s == null) return;
        for (String k : s.getKeys(false)) {
            ConfigurationSection e = s.getConfigurationSection(k);
            Eq eq = new Eq();
            eq.nombre = e.getString("nombre", k);
            eq.lider = UUID.fromString(e.getString("lider"));
            for (String m : e.getStringList("miembros")) eq.miembros.add(UUID.fromString(m));
            eq.color = e.getInt("color", -1);
            equipos.put(eq.nombre.toLowerCase(), eq);
            for (UUID m : eq.miembros) deJugador.put(m, eq.nombre.toLowerCase());
        }
    }

    private void guardar() {
        YamlConfiguration y = new YamlConfiguration();
        for (Eq eq : equipos.values()) {
            String b = "equipos." + eq.nombre.toLowerCase() + ".";
            y.set(b + "nombre", eq.nombre);
            y.set(b + "lider", eq.lider.toString());
            List<String> ms = new ArrayList<>();
            for (UUID m : eq.miembros) ms.add(m.toString());
            y.set(b + "miembros", ms);
            y.set(b + "color", eq.color);
        }
        try { y.save(file); } catch (IOException ex) { pl.getLogger().warning("No se pudo guardar equipos.yml"); }
    }

    public Eq de(UUID id) {
        String k = deJugador.get(id);
        return k == null ? null : equipos.get(k);
    }

    public String hex(Eq eq) { return eq.color >= 0 ? COLORES[eq.color][1] : "#AAAAAA"; }

    public static String colorHex(String hex) {
        return net.md_5.bungee.api.ChatColor.of(hex).toString();
    }

    /** Prefijo que se ve en el nick, el TAB y el chat: (team mafia) */
    public String prefijo(UUID id) {
        Eq eq = de(id);
        if (eq == null) return "";
        return colorHex(hex(eq)) + "(team " + eq.nombre.toLowerCase() + ") " + ChatColor.RESET;
    }

    // ------------------------------------------------------------------ scoreboard (nick)

    private ChatColor cercano(String hex) {
        int r = Integer.parseInt(hex.substring(1, 3), 16), g = Integer.parseInt(hex.substring(3, 5), 16), b = Integer.parseInt(hex.substring(5, 7), 16);
        int[][] base = {{0, 0, 0}, {0, 0, 170}, {0, 170, 0}, {0, 170, 170}, {170, 0, 0}, {170, 0, 170}, {255, 170, 0}, {170, 170, 170},
                {85, 85, 85}, {85, 85, 255}, {85, 255, 85}, {85, 255, 255}, {255, 85, 85}, {255, 85, 255}, {255, 255, 85}, {255, 255, 255}};
        ChatColor[] cc = {ChatColor.BLACK, ChatColor.DARK_BLUE, ChatColor.DARK_GREEN, ChatColor.DARK_AQUA, ChatColor.DARK_RED, ChatColor.DARK_PURPLE,
                ChatColor.GOLD, ChatColor.GRAY, ChatColor.DARK_GRAY, ChatColor.BLUE, ChatColor.GREEN, ChatColor.AQUA, ChatColor.RED,
                ChatColor.LIGHT_PURPLE, ChatColor.YELLOW, ChatColor.WHITE};
        int best = 0; long bd = Long.MAX_VALUE;
        for (int i = 0; i < base.length; i++) {
            long d = (long) (r - base[i][0]) * (r - base[i][0]) + (long) (g - base[i][1]) * (g - base[i][1]) + (long) (b - base[i][2]) * (b - base[i][2]);
            if (d < bd) { bd = d; best = i; }
        }
        return cc[best];
    }

    private String sbNombre(Eq eq) { return "de_" + eq.nombre.toLowerCase(); }

    private void aplicarScoreboard(Eq eq) {
        Scoreboard sb = Bukkit.getScoreboardManager().getMainScoreboard();
        Team t = sb.getTeam(sbNombre(eq));
        if (t == null) t = sb.registerNewTeam(sbNombre(eq));
        t.setPrefix(colorHex(hex(eq)) + "(team " + eq.nombre.toLowerCase() + ") ");
        t.setColor(ChatColor.WHITE);
        t.setAllowFriendlyFire(pl.getConfig().getBoolean("equipos.fuego-amigo", false));
        t.setCanSeeFriendlyInvisibles(true);
        for (UUID m : eq.miembros) {
            OfflinePlayer op = Bukkit.getOfflinePlayer(m);
            if (op.getName() != null && !t.hasEntry(op.getName())) t.addEntry(op.getName());
        }
        // quita entradas que ya no pertenecen
        for (String en : new HashSet<>(t.getEntries())) {
            boolean esta = false;
            for (UUID m : eq.miembros) if (en.equals(Bukkit.getOfflinePlayer(m).getName())) esta = true;
            if (!esta) t.removeEntry(en);
        }
    }

    private void quitarScoreboard(Eq eq) {
        Team t = Bukkit.getScoreboardManager().getMainScoreboard().getTeam(sbNombre(eq));
        if (t != null) t.unregister();
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Eq eq = de(e.getPlayer().getUniqueId());
        if (eq != null) aplicarScoreboard(eq);
        if (eq != null && eq.color < 0 && eq.lider.equals(e.getPlayer().getUniqueId()))
            Fx.msg(e.getPlayer(), "&7Tu equipo aún no tiene color. Usa &f/team menu&7.");
    }

    // ------------------------------------------------------------------ comandos

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] a) {
        if (!(s instanceof Player p)) { s.sendMessage("Solo jugadores."); return true; }
        if (cmd.getName().equalsIgnoreCase("tc")) {
            if (a.length == 0) alternarChat(p); else chat(p, String.join(" ", a));
            return true;
        }
        String sub = a.length > 0 ? a[0].toLowerCase() : "ayuda";
        Eq eq = de(p.getUniqueId());
        switch (sub) {
            case "create", "crear" -> {
                if (a.length < 2) { Fx.msg(p, "&cUso: /team create <nombre>"); return true; }
                if (eq != null) { Fx.msg(p, "&cYa estás en el equipo &f" + eq.nombre + "&c. Sal primero con /team salir."); return true; }
                String n = a[1];
                if (!n.matches("[A-Za-z0-9_]{2,14}")) { Fx.msg(p, "&cEl nombre debe tener 2-14 letras, números o _."); return true; }
                if (equipos.containsKey(n.toLowerCase())) { Fx.msg(p, "&cYa existe un equipo con ese nombre."); return true; }
                Eq nuevo = new Eq();
                nuevo.nombre = n;
                nuevo.lider = p.getUniqueId();
                nuevo.miembros.add(p.getUniqueId());
                equipos.put(n.toLowerCase(), nuevo);
                deJugador.put(p.getUniqueId(), n.toLowerCase());
                aplicarScoreboard(nuevo);
                guardar();
                Fx.title(p, "&6&lEQUIPO CREADO", "&f(team " + n.toLowerCase() + ")", 5, 40, 10);
                p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1.4f);
                Fx.msg(p, "&aEquipo &f" + n + " &acreado. Elige un color con &f/team menu &ae invita con &f/team invite <jugador>&a.");
                DesafioExtremo.later(() -> abrirMenu(p), 20L);
            }
            case "invite", "invitar" -> {
                if (eq == null || !eq.lider.equals(p.getUniqueId())) { Fx.msg(p, "&cSolo el líder de un equipo puede invitar."); return true; }
                if (a.length < 2) { Fx.msg(p, "&cUso: /team invite <jugador>"); return true; }
                Player t = Bukkit.getPlayerExact(a[1]);
                if (t == null) { Fx.msg(p, "&cEse jugador no está conectado."); return true; }
                if (t.equals(p)) return true;
                if (de(t.getUniqueId()) != null) { Fx.msg(p, "&cEse jugador ya tiene equipo."); return true; }
                if (eq.miembros.size() >= MAX) { Fx.msg(p, "&cTu equipo está lleno (máximo " + MAX + ")."); return true; }
                invitaciones.put(t.getUniqueId(), eq.nombre.toLowerCase());
                Fx.msg(p, "&aInvitaste a &f" + t.getName() + "&a.");
                Fx.msg(t, "&e" + p.getName() + " &7te invitó al equipo &f" + eq.nombre + "&7. Escribe &a/team aceptar &7para unirte.");
                Fx.title(t, "&eINVITACIÓN", "&7Equipo &f" + eq.nombre + " &7— /team aceptar", 5, 60, 10);
                t.playSound(t.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1f, 1.5f);
            }
            case "aceptar", "accept", "join", "unirse" -> {
                String k = invitaciones.remove(p.getUniqueId());
                Eq dest = k == null ? null : equipos.get(k);
                if (dest == null) { Fx.msg(p, "&cNo tienes invitaciones pendientes."); return true; }
                if (eq != null) { Fx.msg(p, "&cYa estás en un equipo."); return true; }
                if (dest.miembros.size() >= MAX) { Fx.msg(p, "&cEse equipo ya está lleno."); return true; }
                dest.miembros.add(p.getUniqueId());
                deJugador.put(p.getUniqueId(), k);
                aplicarScoreboard(dest);
                guardar();
                aviso(dest, "&a" + p.getName() + " &7se unió al equipo.");
            }
            case "kick", "expulsar" -> {
                if (eq == null || !eq.lider.equals(p.getUniqueId())) { Fx.msg(p, "&cSolo el líder puede expulsar."); return true; }
                if (a.length < 2) { Fx.msg(p, "&cUso: /team kick <jugador>"); return true; }
                UUID objetivo = null;
                for (UUID m : eq.miembros) if (a[1].equalsIgnoreCase(Bukkit.getOfflinePlayer(m).getName())) objetivo = m;
                if (objetivo == null || objetivo.equals(p.getUniqueId())) { Fx.msg(p, "&cEse jugador no está en tu equipo."); return true; }
                eq.miembros.remove(objetivo);
                deJugador.remove(objetivo);
                chatEquipo.remove(objetivo);
                aplicarScoreboard(eq);
                guardar();
                aviso(eq, "&c" + a[1] + " &7fue expulsado del equipo.");
                Player t = Bukkit.getPlayer(objetivo);
                if (t != null) Fx.msg(t, "&cFuiste expulsado del equipo &f" + eq.nombre + "&c.");
            }
            case "disband", "disolver" -> {
                if (eq == null || !eq.lider.equals(p.getUniqueId())) { Fx.msg(p, "&cSolo el líder puede disolver el equipo."); return true; }
                aviso(eq, "&cEl equipo &f" + eq.nombre + " &cfue disuelto.");
                disolver(eq);
            }
            case "salir", "leave" -> {
                if (eq == null) { Fx.msg(p, "&cNo estás en un equipo."); return true; }
                if (eq.lider.equals(p.getUniqueId())) {
                    if (eq.miembros.size() == 1) { disolver(eq); Fx.msg(p, "&7Equipo disuelto."); return true; }
                    eq.miembros.remove(p.getUniqueId());
                    eq.lider = eq.miembros.get(0);
                    aviso(eq, "&e" + Bukkit.getOfflinePlayer(eq.lider).getName() + " &7es el nuevo líder.");
                } else eq.miembros.remove(p.getUniqueId());
                deJugador.remove(p.getUniqueId());
                chatEquipo.remove(p.getUniqueId());
                aplicarScoreboard(eq);
                guardar();
                aviso(eq, "&7" + p.getName() + " salió del equipo.");
                Fx.msg(p, "&7Saliste del equipo.");
            }
            case "menu", "color" -> {
                if (eq == null) { Fx.msg(p, "&cNo estás en un equipo."); return true; }
                abrirMenu(p);
            }
            case "chat" -> {
                if (a.length > 1) chat(p, String.join(" ", Arrays.copyOfRange(a, 1, a.length)));
                else alternarChat(p);
            }
            case "info" -> {
                Eq x = a.length > 1 ? equipos.get(a[1].toLowerCase()) : eq;
                if (x == null) { Fx.msg(p, "&cEquipo no encontrado."); return true; }
                Fx.msg(p, colorHex(hex(x)) + "§l" + x.nombre + " &7(" + x.miembros.size() + "/" + MAX + ")");
                for (UUID m : x.miembros) {
                    Data.PJ pj = pl.data.get(m);
                    String est = pj.estado == Data.Estado.VIVO ? "&c" + pj.vidas + " vida(s)" : pj.estado == Data.Estado.MUERTO ? "&4☠ gulag" : "&8eliminado";
                    p.sendMessage(Fx.c(" &8- " + (m.equals(x.lider) ? "&6★ " : "&7") + pj.nombre + " &8| " + est));
                }
            }
            case "lista", "list" -> {
                if (equipos.isEmpty()) { Fx.msg(p, "&7No hay equipos todavía."); return true; }
                StringBuilder sb = new StringBuilder();
                for (Eq x : equipos.values()) sb.append(colorHex(hex(x))).append(x.nombre).append(" §7(").append(x.miembros.size()).append(") ");
                Fx.msg(p, sb.toString());
            }
            default -> {
                for (String l : List.of("&6&lEQUIPOS &7(máx. " + MAX + " jugadores)",
                        "&e/team create <nombre> &7— crear equipo", "&e/team invite <jugador> &7— invitar",
                        "&e/team aceptar &7— aceptar invitación", "&e/team kick <jugador> &7— expulsar",
                        "&e/team disband &7— disolver", "&e/team salir &7— salir del equipo",
                        "&e/team menu &7— elegir color", "&e/team chat &7— activar/desactivar chat privado (o /tc <mensaje>)",
                        "&e/team info [equipo] &7| &e/team lista"))
                    p.sendMessage(Fx.c(l));
            }
        }
        return true;
    }

    private void disolver(Eq eq) {
        for (UUID m : eq.miembros) { deJugador.remove(m); chatEquipo.remove(m); }
        invitaciones.values().removeIf(k -> k.equals(eq.nombre.toLowerCase()));
        equipos.remove(eq.nombre.toLowerCase());
        quitarScoreboard(eq);
        guardar();
    }

    private void aviso(Eq eq, String m) {
        for (UUID id : eq.miembros) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) p.sendMessage(Fx.c(colorHex(hex(eq)) + "[" + eq.nombre + "] &r" + m));
        }
    }

    // ------------------------------------------------------------------ chat privado

    private void alternarChat(Player p) {
        if (de(p.getUniqueId()) == null) { Fx.msg(p, "&cNo estás en un equipo."); return; }
        if (chatEquipo.remove(p.getUniqueId())) Fx.msg(p, "&7Chat: &fGLOBAL");
        else { chatEquipo.add(p.getUniqueId()); Fx.msg(p, "&7Chat: &aEQUIPO &8(tus mensajes solo los ve tu equipo)"); }
    }

    private void chat(Player p, String msg) {
        Eq eq = de(p.getUniqueId());
        if (eq == null) { Fx.msg(p, "&cNo estás en un equipo."); return; }
        String linea = colorHex(hex(eq)) + "§l[EQUIPO " + eq.nombre.toUpperCase() + "] §f" + p.getName() + "§7: §f" + msg;
        for (UUID id : eq.miembros) {
            Player m = Bukkit.getPlayer(id);
            if (m != null) { m.sendMessage(linea); m.playSound(m.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 0.5f, 1.8f); }
        }
        for (Player op : Bukkit.getOnlinePlayers()) if (op.hasPermission("desafio.admin") && de(op.getUniqueId()) != eq && pl.getConfig().getBoolean("equipos.staff-espia", false)) op.sendMessage("§8[espía] " + linea);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onChat(AsyncPlayerChatEvent e) {
        Player p = e.getPlayer();
        if (chatEquipo.contains(p.getUniqueId())) {
            e.setCancelled(true);
            String msg = e.getMessage();
            Bukkit.getScheduler().runTask(pl, () -> chat(p, msg));
            return;
        }
        e.setFormat(prefijo(p.getUniqueId()).replace("%", "%%") + "%1$s§7: §f%2$s");
    }

    // ------------------------------------------------------------------ menú de colores

    private int colorEnUso(int idx, Eq salvo) {
        for (Eq x : equipos.values()) if (x != salvo && x.color == idx) return 1;
        return 0;
    }

    private String dueñoColor(int idx) {
        for (Eq x : equipos.values()) if (x.color == idx) return x.nombre;
        return null;
    }

    public void abrirMenu(Player p) {
        Eq eq = de(p.getUniqueId());
        if (eq == null) return;
        Menu m = new Menu();
        Inventory inv = Bukkit.createInventory(m, 54, Fx.c("&8Color del equipo " + eq.nombre));
        m.inv = inv;
        for (int i = 0; i < COLORES.length; i++) {
            String n = COLORES[i][0], h = COLORES[i][1];
            String dueño = dueñoColor(i);
            ItemStack it;
            if (dueño != null && !dueño.equalsIgnoreCase(eq.nombre)) {
                it = new ItemStack(Material.BARRIER);
                var im = it.getItemMeta();
                im.setDisplayName(colorHex(h) + n + " §c(en uso)");
                im.setLore(List.of(Fx.c("&7Lo usa el equipo &f" + dueño), Fx.c("&cElige otro color.")));
                it.setItemMeta(im);
            } else {
                it = new ItemStack(Material.LEATHER_CHESTPLATE);
                LeatherArmorMeta lm = (LeatherArmorMeta) it.getItemMeta();
                lm.setColor(Color.fromRGB(Integer.parseInt(h.substring(1), 16)));
                lm.setDisplayName(colorHex(h) + "§l" + n + (eq.color == i ? " §a✔" : ""));
                lm.setLore(List.of(colorHex(h) + "(team " + eq.nombre.toLowerCase() + ") §f" + p.getName(), "",
                        Fx.c(eq.color == i ? "&aColor actual" : "&eClic para elegir")));
                lm.addItemFlags(ItemFlag.HIDE_DYE, ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ADDITIONAL_TOOLTIP);
                if (eq.color == i) lm.setEnchantmentGlintOverride(true);
                it.setItemMeta(lm);
            }
            inv.setItem(i, it);
        }
        p.openInventory(inv);
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder() instanceof Menu)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p)) return;
        int slot = e.getRawSlot();
        if (slot < 0 || slot >= COLORES.length) return;
        Eq eq = de(p.getUniqueId());
        if (eq == null) return;
        if (!eq.lider.equals(p.getUniqueId())) { Fx.msg(p, "&cSolo el líder puede cambiar el color."); return; }
        if (colorEnUso(slot, eq) > 0) {
            p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_NO, 1f, 1f);
            Fx.msg(p, "&cEse color ya lo usa otro equipo. Elige otro.");
            return;
        }
        eq.color = slot;
        aplicarScoreboard(eq);
        guardar();
        p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1.2f);
        aviso(eq, "&7Nuevo color: " + colorHex(COLORES[slot][1]) + "§l" + COLORES[slot][0]);
        abrirMenu(p);
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getInventory().getHolder() instanceof Menu) e.setCancelled(true);
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String label, String[] a) {
        List<String> op = new ArrayList<>();
        if (cmd.getName().equalsIgnoreCase("tc")) return op;
        if (a.length == 1) op = List.of("create", "invite", "aceptar", "kick", "disband", "salir", "menu", "chat", "info", "lista");
        else if (a.length == 2 && (a[0].equalsIgnoreCase("invite") || a[0].equalsIgnoreCase("kick")))
            for (Player p : Bukkit.getOnlinePlayers()) op.add(p.getName());
        else if (a.length == 2 && a[0].equalsIgnoreCase("info")) for (Eq x : equipos.values()) op.add(x.nombre);
        List<String> out = new ArrayList<>();
        String last = a.length == 0 ? "" : a[a.length - 1].toLowerCase();
        for (String o : op) if (o.toLowerCase().startsWith(last)) out.add(o);
        return out;
    }
}
