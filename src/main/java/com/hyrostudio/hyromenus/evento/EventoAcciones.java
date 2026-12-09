package com.hyrostudio.hyromenus.evento;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.hyrostudio.hyromenus.HyroMenus;
import com.hyrostudio.hyromenus.ServerLogic;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.GameProfileArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Acciones que llegan desde los menus (calendario, panel de staff, bloqueos, globales) y comandos /calendario y /evento. */
@EventBusSubscriber(modid = HyroMenus.MODID)
public final class EventoAcciones {
    private EventoAcciones() {}

    public static final int ABRIR = 10, DIA_ON = 11, DIA_OFF = 12, GLOBAL_SIG = 13, GLOBAL_CANCEL = 14, PVP_ON = 15, PVP_OFF = 16,
            GUIA = 17, GLOBAL_GUARDAR = 18, GLOBAL_BORRAR = 19, BLOQ_GUARDAR = 20, BLOQ_BORRAR = 21, REVIVIR_TODOS = 22, DAR_VIDA = 23;

    public static void manejar(ServerPlayer p, int accion, String dato) {
        if (accion >= 30) {
            com.hyrostudio.hyromenus.staff.Staff.accion(p, accion, dato);
            return;
        }
        MinecraftServer server = p.server;
        if (accion == ABRIR) {
            if (!"calendario".equals(dato) && !"vidas".equals(dato) && !p.hasPermissions(2)) dato = "calendario";
            EventoSync.enviar(p, dato);
            return;
        }
        if (accion == DAR_VIDA) {
            darVida(p, dato);
            EventoSync.enviar(p, "vidas");
            return;
        }
        if (!p.hasPermissions(2)) {
            p.displayClientMessage(Component.literal("§cSolo el staff (OP) puede hacer eso."), true);
            return;
        }
        String volver = "staff";
        switch (accion) {
            case DIA_ON -> {
                try { EventoManager.activarDia(server, Integer.parseInt(dato)); } catch (NumberFormatException ignored) {}
            }
            case DIA_OFF -> EventoManager.desactivarDia(server);
            case GLOBAL_SIG -> globalSiguiente(p);
            case GLOBAL_CANCEL -> EventoManager.cancelarGlobal(server);
            case PVP_ON -> EventoManager.forzarPvp(server, true);
            case PVP_OFF -> EventoManager.forzarPvp(server, false);
            case GUIA -> {
                EventoManager.invocarGuia(p);
                p.displayClientMessage(Component.literal("§aGuía de misiones invocado aquí."), false);
            }
            case GLOBAL_GUARDAR -> { guardarGlobal(p, dato); volver = "globales"; }
            case GLOBAL_BORRAR -> { borrar(EventoConfig.globales(), "id", dato); volver = "globales"; }
            case BLOQ_GUARDAR -> { guardarBloqueo(dato); Bloqueos.actualizar(server); volver = "bloqueos"; }
            case BLOQ_BORRAR -> { borrar(EventoConfig.desbloqueos(), "id", dato); EventoConfig.guardar(); Bloqueos.actualizar(server); volver = "bloqueos"; }
            case REVIVIR_TODOS -> {
                EventoState s = EventoState.get(server);
                s.corazones.clear();
                s.setDirty();
                for (ServerPlayer t : server.getPlayerList().getPlayers()) {
                    com.hyrostudio.hyromenus.Lives.set(t, com.hyrostudio.hyromenus.Lives.initial());
                    if (t.isSpectator() && !t.hasPermissions(2)) t.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                }
                p.displayClientMessage(Component.literal("§aVidas y corazones de todos reiniciados."), false);
            }
            default -> {}
        }
        EventoSync.enviar(p, volver);
    }

    /** Un jugador revive a otro dándole 1 de sus vidas doradas: el revivido vuelve con esa vida. */
    public static boolean darVida(ServerPlayer p, String nombre) {
        MinecraftServer server = p.server;
        if (nombre == null || nombre.isBlank() || nombre.equalsIgnoreCase(p.getGameProfile().getName())) return false;
        int mias = com.hyrostudio.hyromenus.Lives.get(p);
        if (mias < 2) {
            p.sendSystemMessage(Component.literal("§cNecesitas al menos 2 vidas doradas para regalar una (te quedarías sin ninguna)."));
            return false;
        }
        var perfil = server.getProfileCache() == null ? java.util.Optional.<com.mojang.authlib.GameProfile>empty() : server.getProfileCache().get(nombre);
        if (perfil.isEmpty()) {
            p.sendSystemMessage(Component.literal("§cNo conozco a ningún jugador llamado " + nombre + "."));
            return false;
        }
        java.util.UUID id = perfil.get().getId();
        ServerPlayer t = server.getPlayerList().getPlayer(id);
        var vs = com.hyrostudio.hyromenus.VidasState.get(server);
        int suyas = t != null ? com.hyrostudio.hyromenus.Lives.get(t) : vs.vidas.getOrDefault(id, 1);
        if (suyas > 0) {
            p.sendSystemMessage(Component.literal("§e" + perfil.get().getName() + " todavía está vivo: solo puedes revivir a jugadores eliminados."));
            return false;
        }
        com.hyrostudio.hyromenus.Lives.set(p, mias - 1);
        EventoManager.revivir(server, id, perfil.get().getName(), p.getGameProfile().getName());
        p.sendSystemMessage(Component.literal("§6✦ Le diste 1 vida dorada a " + perfil.get().getName() + ". §7Te quedan §6" + (mias - 1) + "§7."));
        return true;
    }

    static void globalSiguiente(ServerPlayer p) {
        EventoState s = EventoState.get(p.server);
        if (s.diaActual <= 0) p.displayClientMessage(Component.literal("§cPrimero activa un día."), false);
        else if (!s.globalId.isEmpty()) p.displayClientMessage(Component.literal("§eYa hay una misión global en curso."), false);
        else if (!EventoManager.iniciarSiguienteGlobal(p.server, s)) p.displayClientMessage(Component.literal("§eNo quedan misiones globales para este día."), false);
    }

    private static void borrar(JsonArray arr, String clave, String id) {
        for (int i = 0; i < arr.size(); i++) {
            if (ServerLogic.str(arr.get(i).getAsJsonObject(), clave, "").equals(id)) {
                arr.remove(i);
                break;
            }
        }
        EventoConfig.guardar();
    }

    private static void guardarGlobal(ServerPlayer p, String json) {
        JsonObject in;
        try { in = JsonParser.parseString(json).getAsJsonObject(); } catch (Exception e) { return; }
        String nombre = ServerLogic.str(in, "name", "").trim();
        if (nombre.isEmpty() || ServerLogic.str(in, "target", "").isBlank()) {
            p.displayClientMessage(Component.literal("§cFalta el nombre o el objetivo."), false);
            return;
        }
        String id = ServerLogic.str(in, "id", "");
        if (id.isEmpty()) id = "g" + ServerLogic.num(in, "dia", 0) + "_" + nombre.toLowerCase().replaceAll("[^a-z0-9]+", "_");
        in.addProperty("id", id);
        if (!in.has("minutos")) in.addProperty("minutos", 20);
        if (!in.has("corazon")) in.addProperty("corazon", true);
        JsonArray arr = EventoConfig.globales();
        boolean hecho = false;
        for (int i = 0; i < arr.size(); i++) {
            if (ServerLogic.str(arr.get(i).getAsJsonObject(), "id", "").equals(id)) {
                arr.set(i, in);
                hecho = true;
                break;
            }
        }
        if (!hecho) arr.add(in);
        EventoConfig.guardar();
        p.displayClientMessage(Component.literal("§aMisión global guardada: §f" + nombre), false);
    }

    private static void guardarBloqueo(String json) {
        JsonObject in;
        try { in = JsonParser.parseString(json).getAsJsonObject(); } catch (Exception e) { return; }
        String id = ServerLogic.str(in, "id", "");
        if (id.isEmpty()) return;
        JsonArray arr = EventoConfig.desbloqueos();
        for (JsonElement el : arr) {
            JsonObject o = el.getAsJsonObject();
            if (ServerLogic.str(o, "id", "").equals(id)) {
                o.addProperty("dia", ServerLogic.num(in, "dia", 99));
                EventoConfig.guardar();
                return;
            }
        }
        arr.add(in);
        EventoConfig.guardar();
    }

    // ------------------------------------------------------------------ comandos

    @SubscribeEvent
    public static void comandos(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("darvida")
                .then(Commands.argument("jugador", com.mojang.brigadier.arguments.StringArgumentType.word())
                        .suggests((c, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(
                                c.getSource().getServer().getPlayerList().getBans().getEntries().stream()
                                        .map(x -> x.getDisplayName().getString()).toList(), b))
                        .executes(c -> darVida(c.getSource().getPlayerOrException(),
                                com.mojang.brigadier.arguments.StringArgumentType.getString(c, "jugador")) ? 1 : 0)));
        e.getDispatcher().register(Commands.literal("calendario").executes(c -> {
            EventoSync.enviar(c.getSource().getPlayerOrException(), "calendario");
            return 1;
        }));
        e.getDispatcher().register(Commands.literal("evento").requires(s -> s.hasPermission(2))
                .then(Commands.literal("panel").executes(c -> {
                    EventoSync.enviar(c.getSource().getPlayerOrException(), "staff");
                    return 1;
                }))
                .then(Commands.literal("activar").then(Commands.argument("dia", IntegerArgumentType.integer(1, 7)).executes(c -> {
                    EventoManager.activarDia(c.getSource().getServer(), IntegerArgumentType.getInteger(c, "dia"));
                    return 1;
                })))
                .then(Commands.literal("desactivar").executes(c -> {
                    EventoManager.desactivarDia(c.getSource().getServer());
                    return 1;
                }))
                .then(Commands.literal("aldeano").executes(c -> {
                    EventoManager.invocarGuia(c.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("global")
                        .then(Commands.literal("siguiente").executes(c -> {
                            globalSiguiente(c.getSource().getPlayerOrException());
                            return 1;
                        }))
                        .then(Commands.literal("cancelar").executes(c -> {
                            EventoManager.cancelarGlobal(c.getSource().getServer());
                            return 1;
                        }))
                        .then(Commands.literal("editar").executes(c -> {
                            EventoSync.enviar(c.getSource().getPlayerOrException(), "globales");
                            return 1;
                        })))
                .then(Commands.literal("pvp")
                        .then(Commands.literal("on").executes(c -> { EventoManager.forzarPvp(c.getSource().getServer(), true); return 1; }))
                        .then(Commands.literal("off").executes(c -> { EventoManager.forzarPvp(c.getSource().getServer(), false); return 1; })))
                .then(Commands.literal("bloqueos").executes(c -> {
                    EventoSync.enviar(c.getSource().getPlayerOrException(), "bloqueos");
                    return 1;
                }))
                .then(Commands.literal("revivir").then(Commands.argument("jugador", GameProfileArgument.gameProfile()).executes(c -> {
                    for (var gp : GameProfileArgument.getGameProfiles(c, "jugador")) {
                        EventoManager.revivir(c.getSource().getServer(), gp.getId(), gp.getName());
                        c.getSource().sendSuccess(() -> Component.literal("§a" + gp.getName() + " revivido con 1 vida dorada (y desbaneado)."), true);
                    }
                    return 1;
                })))
                .then(Commands.literal("reiniciar").then(Commands.literal("confirmar").executes(c -> {
                    EventoManager.reiniciar(c.getSource().getServer());
                    c.getSource().sendSuccess(() -> Component.literal("§aEvento reiniciado: sin días activados, misiones globales de nuevo y vidas llenas para todos (también los desconectados al entrar)."), true);
                    return 1;
                })).executes(c -> {
                    c.getSource().sendSuccess(() -> Component.literal("§eEsto borra el progreso del evento (días, globales, vidas). Escribe §f/evento reiniciar confirmar§e para hacerlo."), false);
                    return 1;
                }))
                .then(Commands.literal("combate").then(Commands.argument("jugador", EntityArgument.player()).executes(c -> {
                    EventoManager.marcarCombate(EntityArgument.getPlayer(c, "jugador"), 10);
                    return 1;
                }).then(Commands.argument("segundos", IntegerArgumentType.integer(1, 3600)).executes(c -> {
                    EventoManager.marcarCombate(EntityArgument.getPlayer(c, "jugador"), IntegerArgumentType.getInteger(c, "segundos"));
                    return 1;
                }))))
                .then(Commands.literal("recargar").executes(c -> {
                    String m = EventoConfig.cargar();
                    Bloqueos.actualizar(c.getSource().getServer());
                    c.getSource().sendSuccess(() -> Component.literal("§a" + m), true);
                    return 1;
                })));
    }
}
