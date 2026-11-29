package hyro.desafio;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.command.CommandExecutor;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.*;

public class Comandos implements CommandExecutor, TabCompleter {
    private final DesafioExtremo pl;

    public Comandos(DesafioExtremo pl) { this.pl = pl; }

    private boolean staff(CommandSender s) {
        if (s.hasPermission("desafio.admin")) return true;
        Fx.msg(s, "&cNo tienes permiso.");
        return false;
    }

    @SuppressWarnings("deprecation")
    private OfflinePlayer jugador(String n) {
        Player p = Bukkit.getPlayerExact(n);
        return p != null ? p : Bukkit.getOfflinePlayer(n);
    }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] a) {
        switch (cmd.getName().toLowerCase()) {
            case "misiones" -> {
                if (s instanceof Player p) pl.misiones.abrir(p);
                return true;
            }
            case "vidas" -> {
                if (a.length > 0 && s.hasPermission("desafio.admin")) {
                    Data.PJ pj = pl.data.get(jugador(a[0]));
                    Fx.msg(s, "&f" + pj.nombre + "&7: vidas &c" + pj.vidas + " &7estado &f" + pj.estado);
                } else if (s instanceof Player p) {
                    Data.PJ pj = pl.data.get(p);
                    Fx.msg(s, "&7Vidas: &c" + pj.vidas + " &8| &7Tiempo restante hoy: &e" + Fx.time(pl.segundosRestantes(p)) + " &8| &7Día &f" + pl.dia());
                }
                return true;
            }
            case "gulag" -> { return gulag(s, a); }
            case "ruleta" -> { return ruleta(s, a); }
            default -> { return desafio(s, a); }
        }
    }

    private boolean gulag(CommandSender s, String[] a) {
        String sub = a.length > 0 ? a[0].toLowerCase() : "estado";
        switch (sub) {
            case "ver" -> { if (s instanceof Player p) pl.gulag.ver(p); }
            case "salir" -> { if (s instanceof Player p) pl.gulag.dejarDeVer(p); }
            case "abrir" -> { if (staff(s)) pl.gulag.abrirLobby(); }
            case "iniciar" -> { if (staff(s)) pl.gulag.iniciar(); }
            case "cancelar" -> { if (staff(s)) { pl.gulag.cancelar(); Fx.msg(s, "&eGulag cancelado."); } }
            case "construir" -> { if (staff(s)) { pl.gulag.construir(); Fx.msg(s, "&aArenas del gulag construidas."); } }
            default -> Fx.msg(s, pl.gulag.resumen());
        }
        return true;
    }

    private boolean ruleta(CommandSender s, String[] a) {
        if (!staff(s)) return true;
        String sub = a.length > 0 ? a[0].toLowerCase() : "estado";
        switch (sub) {
            case "girar" -> {
                Ruleta.Color c = null;
                if (a.length > 1) {
                    try { c = Ruleta.Color.valueOf(a[1].toUpperCase()); } catch (IllegalArgumentException ex) { Fx.msg(s, "&cColor: naranja, rojo, celeste, verde, rosado"); return true; }
                }
                if (!pl.ruleta.girar(c)) Fx.msg(s, "&cLa ruleta ya está girando.");
            }
            case "auto", "activar" -> {
                boolean on = a.length < 2 || a[1].equalsIgnoreCase("on");
                if (on) pl.ruleta.iniciarAuto(); else pl.ruleta.detenerAuto();
                Fx.msg(s, "&7Ruleta automática: " + (on ? "&aACTIVADA" : "&cDESACTIVADA"));
            }
            case "evento" -> pl.ruleta.miniEvento(a.length > 1 ? a[1].toLowerCase() : "lluvia");
            default -> Fx.msg(s, "&7Ruleta automática: " + (pl.ruleta.auto() ? "&aON &7(siguiente en &e" + Fx.time(pl.ruleta.segundosParaSiguiente()) + "&7)" : "&cOFF"));
        }
        return true;
    }

    private boolean desafio(CommandSender s, String[] a) {
        if (a.length == 0) {
            Fx.msg(s, "&7Día &f" + pl.dia() + " &8| &7Abierto: " + (pl.abierto() ? "&así" : "&cno") + " &8| &7PvP: " + (pl.pvp.activo() ? "&con" : "&aoff"));
            if (s.hasPermission("desafio.admin")) Fx.msg(s, "&7Usa &f/desafio ayuda &7para ver los comandos de staff.");
            return true;
        }
        if (!staff(s)) return true;
        String sub = a[0].toLowerCase();
        switch (sub) {
            case "ayuda" -> {
                for (String l : List.of(
                        "&e/desafio iniciar &7— Activa TODO (días, horario, tiempo de juego, PvP, ruleta). Solo una vez.",
                        "&e/desafio estado &7— Resumen del evento",
                        "&e/desafio preparar &7— Construye el SPAWN, las 3 mazmorras selladas y el gulag (antes de iniciar)",
                        "&e/desafio spawn <construir|aqui|tp> &7— Construye el spawn (en el spawn o donde estás) o ve a él",
                        "&e/desafio sello <abrir|cerrar> <oni|kitsune|arana> &7— Abre o sella una mazmorra",
                        "&e/desafio dia <n> &7— Fuerza el día actual del evento",
                        "&e/desafio pvp <on|off> &7— Cambia el PvP ahora",
                        "&e/desafio vidas <jugador> <n> &7| &erevivir <jugador> &7| &eeliminar <jugador>",
                        "&e/desafio tiempo <jugador> <minutos> &7— Devuelve minutos de juego",
                        "&e/desafio anuncio <texto> &7— Cola para la ruleta verde",
                        "&e/desafio mazmorra <auto|crear <oni|kitsune|arana>|lista>",
                        "&e/desafio jefe <shuten|tamamo|jorogumo|orochi> &7— Invoca un jefe aquí",
                        "&e/desafio item <id> [cantidad] &7| &epergamino <id> [nivel] &7| &eitems",
                        "&e/desafio dificultad <lista|añadir <id>|quitar <id>>",
                        "&e/desafio final <iniciar|cancelar> &7| &e/gulag <abrir|iniciar|cancelar|construir>",
                        "&e/ruleta <girar [color]|auto on/off|evento <tipo>>",
                        "&e/desafio recetas &7| &e/desafio recargar &7| &e/desafio guardar"))
                    s.sendMessage(Fx.c(l));
            }
            case "iniciar" -> {
                if (pl.data.iniciado) { Fx.msg(s, "&cEl evento ya fue iniciado (día " + pl.dia() + ")."); return true; }
                pl.iniciarEvento();
                Fx.msg(s, "&a¡Evento iniciado! &7Horario, tiempo de juego, PvP automático y ruleta quedaron activos.");
            }
            case "estado" -> {
                Fx.msg(s, "&7Iniciado: &f" + pl.data.iniciado + " &8| &7Día: &f" + pl.dia() + " &8| &7Hora evento: &f" + pl.ahora().toLocalTime().withNano(0));
                Fx.msg(s, "&7Vivos: &a" + pl.data.conEstado(Data.Estado.VIVO).size() + " &8| &7Muertos (gulag): &c" + pl.data.conEstado(Data.Estado.MUERTO).size()
                        + " &8| &7Eliminados: &8" + pl.data.conEstado(Data.Estado.ELIMINADO).size());
                Fx.msg(s, "&7Dificultad: &6" + (pl.data.modificadores.isEmpty() ? "ninguna" : String.join(", ", pl.data.modificadores)));
                Fx.msg(s, pl.gulag.resumen());
                Fx.msg(s, pl.fin.resumen());
            }
            case "preparar" -> {
                World w = Bukkit.getWorlds().get(0);
                pl.estructuras.construirSpawn(w.getSpawnLocation(), s);
                for (String t : Mazmorras.TIPOS) {
                    if (pl.data.mazmorras.containsKey(t)) continue;
                    Location l = pl.mazmorras.generarTipo(t);
                    pl.estructuras.sellar(t);
                    Fx.msg(s, "&aMazmorra sellada: &f" + pl.mazmorras.nombre(t) + " &7X:" + l.getBlockX() + " Y:" + l.getBlockY() + " Z:" + l.getBlockZ()
                            + " &8(se abre el día " + pl.desbloqueos.diaMazmorra(t) + ")");
                }
                pl.gulag.construir();
                Fx.msg(s, "&aArenas del gulag listas.");
            }
            case "spawn" -> {
                String op = a.length > 1 ? a[1].toLowerCase() : "tp";
                if (op.equals("construir")) pl.estructuras.construirSpawn(Bukkit.getWorlds().get(0).getSpawnLocation(), s);
                else if (op.equals("aqui") && s instanceof Player p) pl.estructuras.construirSpawn(p.getLocation(), s);
                else if (s instanceof Player p) p.teleport(Bukkit.getWorlds().get(0).getSpawnLocation());
            }
            case "sello" -> {
                if (a.length < 3) return false;
                if (a[1].equalsIgnoreCase("abrir")) pl.estructuras.abrir(a[2]); else pl.estructuras.sellar(a[2]);
                Fx.msg(s, "&7Sello de &f" + a[2] + "&7: " + (pl.estructuras.sellada(a[2]) ? "&ccerrado" : "&aabierto"));
            }
            case "dia" -> {
                if (a.length < 2) return false;
                int n = Integer.parseInt(a[1]);
                pl.data.iniciado = true;
                pl.data.fechaInicio = pl.ahora().toLocalDate().minusDays(n - 1L).toString();
                pl.data.save();
                pl.misiones.revisarDia(n);
                Fx.msg(s, "&aAhora es el día &f" + pl.dia());
            }
            case "pvp" -> pl.pvp.cambiar(a.length < 2 || a[1].equalsIgnoreCase("on"));
            case "vidas" -> {
                if (a.length < 3) return false;
                Data.PJ pj = pl.data.get(jugador(a[1]));
                pj.vidas = Integer.parseInt(a[2]);
                if (pj.vidas > 0 && pj.estado != Data.Estado.VIVO) pj.estado = Data.Estado.VIVO;
                pl.data.save();
                Fx.msg(s, "&f" + pj.nombre + " &7ahora tiene &c" + pj.vidas + " &7vidas.");
            }
            case "revivir" -> {
                if (a.length < 2) return false;
                Data.PJ pj = pl.data.get(jugador(a[1]));
                pl.vidas.revivir(pj, a.length > 2 ? Integer.parseInt(a[2]) : 1);
                Fx.msg(s, "&f" + pj.nombre + " &avuelve a estar vivo.");
            }
            case "eliminar" -> {
                if (a.length < 2) return false;
                OfflinePlayer op = jugador(a[1]);
                Data.PJ pj = pl.data.get(op);
                pj.estado = Data.Estado.ELIMINADO;
                pj.vidas = 0;
                pl.data.save();
                if (op.getPlayer() != null) op.getPlayer().kickPlayer(Fx.c(pl.getConfig().getString("mensajes.eliminado")));
                Fx.msg(s, "&f" + pj.nombre + " &cfue eliminado.");
            }
            case "tiempo" -> {
                if (a.length < 3) return false;
                Data.PJ pj = pl.data.get(jugador(a[1]));
                pj.segundosHoy = Math.max(0, pj.segundosHoy - Long.parseLong(a[2]) * 60);
                pl.data.save();
                Fx.msg(s, "&aSe devolvieron &f" + a[2] + " min &aa " + pj.nombre);
            }
            case "anuncio" -> {
                if (a.length < 2) return false;
                pl.data.anuncios.add(String.join(" ", Arrays.copyOfRange(a, 1, a.length)));
                pl.data.save();
                Fx.msg(s, "&aAnuncio en cola para la próxima ruleta verde (&f" + pl.data.anuncios.size() + "&a en cola).");
            }
            case "mazmorra" -> {
                String op = a.length > 1 ? a[1].toLowerCase() : "lista";
                if (op.equals("auto")) for (String l : pl.mazmorras.generarAuto()) Fx.msg(s, "&a" + l);
                else if (op.equals("crear") && a.length > 2 && s instanceof Player p) {
                    pl.mazmorras.generar(a[2].toLowerCase(), p.getLocation());
                    Fx.msg(s, "&aMazmorra &f" + pl.mazmorras.nombre(a[2].toLowerCase()) + " &acreada aquí.");
                } else pl.data.mazmorras.forEach((k, l) -> Fx.msg(s, "&f" + pl.mazmorras.nombre(k) + "&7: X:" + l.getBlockX() + " Y:" + l.getBlockY() + " Z:" + l.getBlockZ()));
            }
            case "jefe" -> {
                if (a.length > 1 && s instanceof Player p) pl.jefes.spawn(a[1].toLowerCase(), p.getLocation().add(p.getLocation().getDirection().setY(0).normalize().multiply(5)));
            }
            case "item" -> {
                if (a.length < 2 || !(s instanceof Player p)) return false;
                ItemStack it = pl.items.crear(a[1], a.length > 2 ? Integer.parseInt(a[2]) : 1);
                if (it == null) { Fx.msg(s, "&cNo existe. Usa /desafio items"); return true; }
                p.getInventory().addItem(it);
            }
            case "items" -> Fx.msg(s, "&7Ítems: &f" + String.join(", ", pl.items.defs.keySet()) + "\n&7Pergaminos: &f" + String.join(", ", pl.encantos.lista.keySet()));
            case "pergamino" -> {
                if (a.length < 2 || !(s instanceof Player p) || !pl.encantos.lista.containsKey(a[1])) return false;
                p.getInventory().addItem(pl.encantos.pergamino(a[1], a.length > 2 ? Integer.parseInt(a[2]) : 1));
            }
            case "dificultad" -> {
                String op = a.length > 1 ? a[1].toLowerCase() : "lista";
                if ((op.equals("añadir") || op.equals("anadir")) && a.length > 2 && Dificultad.MODS.containsKey(a[2])) {
                    if (!pl.data.modificadores.contains(a[2])) pl.data.modificadores.add(a[2]);
                } else if (op.equals("quitar") && a.length > 2) pl.data.modificadores.remove(a[2]);
                pl.data.save();
                Fx.msg(s, "&7Activos: &6" + pl.data.modificadores + " &8| &7Todos: &f" + Dificultad.MODS.keySet());
            }
            case "final" -> {
                if (a.length > 1 && a[1].equalsIgnoreCase("cancelar")) pl.fin.cancelar();
                else pl.fin.iniciar();
            }
            case "recetas" -> {
                for (String l : pl.items.descripcionRecetas()) s.sendMessage(Fx.c(l));
                for (String l : pl.encantos.descripcionRecetas()) s.sendMessage(Fx.c(l));
            }
            case "recargar" -> { pl.reloadConfig(); Fx.msg(s, "&aConfiguración recargada."); }
            case "guardar" -> { pl.data.save(); Fx.msg(s, "&aDatos guardados."); }
            default -> Fx.msg(s, "&cSubcomando desconocido. Usa /desafio ayuda");
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String label, String[] a) {
        List<String> op = new ArrayList<>();
        String n = cmd.getName().toLowerCase();
        if (n.equals("gulag") && a.length == 1) op = List.of("ver", "salir", "estado", "abrir", "iniciar", "cancelar", "construir");
        else if (n.equals("ruleta")) {
            if (a.length == 1) op = List.of("girar", "auto", "evento", "estado");
            else if (a.length == 2 && a[0].equalsIgnoreCase("girar")) op = List.of("naranja", "rojo", "celeste", "verde", "rosado");
            else if (a.length == 2 && a[0].equalsIgnoreCase("evento")) op = List.of("lluvia", "luna", "kitsune", "amaterasu", "oni");
            else if (a.length == 2) op = List.of("on", "off");
        } else if (n.equals("desafio") && s.hasPermission("desafio.admin")) {
            if (a.length == 1) op = List.of("ayuda", "iniciar", "estado", "preparar", "spawn", "sello", "dia", "pvp", "vidas", "revivir", "eliminar", "tiempo",
                    "anuncio", "mazmorra", "jefe", "item", "items", "pergamino", "dificultad", "final", "recetas", "recargar", "guardar");
            else if (a.length == 2) {
                switch (a[0].toLowerCase()) {
                    case "item" -> op = new ArrayList<>(pl.items.defs.keySet());
                    case "pergamino" -> op = new ArrayList<>(pl.encantos.lista.keySet());
                    case "jefe" -> op = List.of("shuten", "tamamo", "jorogumo", "orochi");
                    case "mazmorra" -> op = List.of("auto", "crear", "lista");
                    case "spawn" -> op = List.of("construir", "aqui", "tp");
                    case "sello" -> op = List.of("abrir", "cerrar");
                    case "dificultad" -> op = List.of("lista", "añadir", "quitar");
                    case "final" -> op = List.of("iniciar", "cancelar");
                    case "pvp" -> op = List.of("on", "off");
                    case "vidas", "revivir", "eliminar", "tiempo" -> { for (Player p : Bukkit.getOnlinePlayers()) op.add(p.getName()); }
                    default -> {}
                }
            } else if (a.length == 3 && a[0].equalsIgnoreCase("mazmorra")) op = Mazmorras.TIPOS;
            else if (a.length == 3 && a[0].equalsIgnoreCase("dificultad")) op = new ArrayList<>(Dificultad.MODS.keySet());
        }
        String last = a.length == 0 ? "" : a[a.length - 1].toLowerCase();
        List<String> out = new ArrayList<>();
        for (String o : op) if (o.toLowerCase().startsWith(last)) out.add(o);
        return out;
    }
}
