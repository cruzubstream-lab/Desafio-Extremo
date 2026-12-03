package com.hyrostudio.hyroteams;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.hyrostudio.hyroteams.TeamsData.Msg;
import com.hyrostudio.hyroteams.TeamsData.Team;
import com.hyrostudio.hyroteams.network.JsonPayload;
import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Optional;
import java.util.UUID;

/** Lógica del servidor de HyroTeams: acciones del menú, comandos y sincronización. */
@EventBusSubscriber(modid = HyroTeams.MODID)
public final class TeamsLogic {
    private TeamsLogic() {}

    public static final int SYNC = 0, CREATE = 1, RENAME = 2, COLOR = 3, INVITE = 4, ACCEPT = 5, DECLINE = 6,
            LEAVE = 7, KICK = 8, DISBAND = 9, CHAT = 10;
    public static final int MAX_NAME = 20;

    // ------------------------------------------------------------------ eventos

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        TeamsData d = TeamsData.get(p.server);
        Team t = d.teamOf(p.getUUID());
        if (t != null && !p.getGameProfile().getName().equals(t.names.get(p.getUUID()))) {
            t.names.put(p.getUUID(), p.getGameProfile().getName()); // cambió de nick
            d.setDirty();
        }
        sendTags(p);
        refreshAll(p.server); // los demás ven que se conectó
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) {
            MinecraftServer server = p.server;
            server.execute(() -> refreshAll(server));
        }
    }

    // ------------------------------------------------------------------ acciones del menú

    public static void handle(ServerPlayer p, int action, String arg) {
        TeamsData d = TeamsData.get(p.server);
        Team mine = d.teamOf(p.getUUID());
        switch (action) {
            case CREATE -> {
                if (mine != null) { reply(p, "Ya estás en un equipo.", false); return; }
                String name; int color;
                try {
                    JsonObject o = JsonParser.parseString(arg).getAsJsonObject();
                    name = o.get("name").getAsString();
                    color = o.get("color").getAsInt();
                } catch (Exception e) { reply(p, "Datos inválidos.", false); return; }
                String err = checkName(d, name, null);
                if (err != null) { reply(p, err, false); return; }
                if (!TeamColors.valid(color)) { reply(p, "Elige un color.", false); return; }
                Team owner = d.colorOwner(color);
                if (owner != null) { reply(p, "Ese color ya lo usa el equipo " + owner.name + ". Elige otro.", false); return; }
                Team t = create(d, clean(name), color, p.getUUID(), p.getGameProfile().getName());
                d.invites.remove(p.getUUID());
                system(t, p.getGameProfile().getName() + " creó el equipo.");
                changed(p.server);
                reply(p, "¡Equipo \"" + t.name + "\" creado!", true);
            }
            case RENAME -> {
                if (!isOwner(p, mine)) { reply(p, "Solo el líder puede cambiar el nombre.", false); return; }
                String err = checkName(d, arg, mine);
                if (err != null) { reply(p, err, false); return; }
                mine.name = clean(arg);
                system(mine, "El equipo ahora se llama \"" + mine.name + "\".");
                changed(p.server);
                reply(p, "Nombre cambiado.", true);
            }
            case COLOR -> {
                if (!isOwner(p, mine)) { reply(p, "Solo el líder puede cambiar el color.", false); return; }
                int c;
                try { c = Integer.parseInt(arg.trim()); } catch (Exception e) { reply(p, "Color inválido.", false); return; }
                if (!TeamColors.valid(c)) { reply(p, "Color inválido.", false); return; }
                Team owner = d.colorOwner(c);
                if (owner != null && owner != mine) { reply(p, "Ese color ya lo usa el equipo " + owner.name + ". Elige otro.", false); return; }
                mine.color = c;
                changed(p.server);
                reply(p, "Color cambiado a " + TeamColors.name(c) + ".", true);
            }
            case INVITE -> {
                if (!isOwner(p, mine)) { reply(p, "Solo el líder puede invitar.", false); return; }
                ServerPlayer target = p.server.getPlayerList().getPlayerByName(arg.trim());
                if (target == null) { reply(p, "Ese jugador no está conectado.", false); return; }
                if (d.teamOf(target.getUUID()) != null) { reply(p, "Ese jugador ya tiene equipo.", false); return; }
                if (mine.members.size() >= d.maxMembers) { reply(p, "El equipo está lleno (máximo " + d.maxMembers + ").", false); return; }
                d.invitesOf(target.getUUID()).add(mine.id);
                d.setDirty();
                target.sendSystemMessage(label(mine).append(Component.literal(" §e" + p.getGameProfile().getName()
                        + " te invitó a su equipo. §7Pulsa §bJ§7 para aceptar.")));
                target.playNotifySound(SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.MASTER, 0.8f, 1.4f);
                sendState(target, "", true, false);
                reply(p, "Invitación enviada a " + target.getGameProfile().getName() + ".", true);
            }
            case ACCEPT -> {
                if (mine != null) { reply(p, "Ya estás en un equipo.", false); return; }
                int id;
                try { id = Integer.parseInt(arg.trim()); } catch (Exception e) { reply(p, "Invitación inválida.", false); return; }
                Team t = d.teams.get(id);
                if (t == null || !d.invitesOf(p.getUUID()).contains(id)) { reply(p, "Esa invitación ya no existe.", false); return; }
                if (t.members.size() >= d.maxMembers) { reply(p, "Ese equipo está lleno.", false); return; }
                t.members.add(p.getUUID());
                t.names.put(p.getUUID(), p.getGameProfile().getName());
                d.invites.remove(p.getUUID());
                system(t, p.getGameProfile().getName() + " se unió al equipo.");
                changed(p.server);
                reply(p, "¡Te uniste a " + t.name + "!", true);
            }
            case DECLINE -> {
                try { d.invitesOf(p.getUUID()).remove(Integer.parseInt(arg.trim())); } catch (Exception ignored) {}
                d.setDirty();
                reply(p, "Invitación rechazada.", true);
            }
            case LEAVE -> {
                if (mine == null) { reply(p, "No estás en ningún equipo.", false); return; }
                leave(d, mine, p.getUUID(), p.getGameProfile().getName());
                changed(p.server);
                reply(p, "Saliste del equipo.", true);
            }
            case KICK -> {
                if (!isOwner(p, mine)) { reply(p, "Solo el líder puede expulsar.", false); return; }
                UUID u;
                try { u = UUID.fromString(arg.trim()); } catch (Exception e) { reply(p, "Jugador inválido.", false); return; }
                if (u.equals(p.getUUID()) || !mine.members.contains(u)) { reply(p, "No puedes expulsar a ese jugador.", false); return; }
                String name = mine.names.getOrDefault(u, "?");
                mine.members.remove(u);
                mine.names.remove(u);
                system(mine, name + " fue expulsado.");
                ServerPlayer target = p.server.getPlayerList().getPlayer(u);
                if (target != null) target.sendSystemMessage(Component.literal("§cTe expulsaron del equipo " + mine.name + "."));
                changed(p.server);
                reply(p, name + " fue expulsado.", true);
            }
            case DISBAND -> {
                if (!isOwner(p, mine)) { reply(p, "Solo el líder puede disolver el equipo.", false); return; }
                disband(p.server, d, mine);
                reply(p, "Equipo disuelto.", true);
            }
            case CHAT -> {
                if (mine == null) { reply(p, "No estás en ningún equipo.", false); return; }
                String text = arg.replace('§', ' ').trim();
                if (text.isEmpty()) return;
                if (text.length() > 200) text = text.substring(0, 200);
                chat(p.server, mine, p.getGameProfile().getName(), text);
                d.setDirty();
                refresh(p.server, mine);
            }
            default -> sendState(p, "", true, false);
        }
    }

    // ------------------------------------------------------------------ operaciones

    static Team create(TeamsData d, String name, int color, UUID owner, String ownerName) {
        Team t = new Team();
        t.id = d.nextId++;
        t.name = name;
        t.color = color;
        t.owner = owner;
        t.members.add(owner);
        t.names.put(owner, ownerName);
        d.teams.put(t.id, t);
        d.setDirty();
        return t;
    }

    static void leave(TeamsData d, Team t, UUID u, String name) {
        t.members.remove(u);
        t.names.remove(u);
        if (t.members.isEmpty()) { d.teams.remove(t.id); d.setDirty(); return; }
        if (t.owner.equals(u)) {
            t.owner = t.members.get(0);
            system(t, name + " salió. Nuevo líder: " + t.names.getOrDefault(t.owner, "?") + ".");
        } else {
            system(t, name + " salió del equipo.");
        }
        d.setDirty();
    }

    static void disband(MinecraftServer server, TeamsData d, Team t) {
        for (UUID u : t.members) {
            ServerPlayer m = server.getPlayerList().getPlayer(u);
            if (m != null) m.sendSystemMessage(Component.literal("§cEl equipo " + t.name + " fue disuelto."));
        }
        d.teams.remove(t.id);
        for (var s : d.invites.values()) s.remove(t.id);
        d.setDirty();
        changed(server);
    }

    static void chat(MinecraftServer server, Team t, String from, String text) {
        t.chat.add(new Msg(from, System.currentTimeMillis(), text));
        while (t.chat.size() > TeamsData.CHAT_LIMIT) t.chat.remove(0);
        Component line = label(t).append(Component.literal(" §f" + from + "§7: §f" + text));
        for (UUID u : t.members) {
            ServerPlayer m = server.getPlayerList().getPlayer(u);
            if (m != null) m.sendSystemMessage(line);
        }
    }

    static void system(Team t, String text) {
        t.chat.add(new Msg("", System.currentTimeMillis(), text));
        while (t.chat.size() > TeamsData.CHAT_LIMIT) t.chat.remove(0);
    }

    static boolean isOwner(ServerPlayer p, Team t) { return t != null && t.owner.equals(p.getUUID()); }

    /** Quita códigos de color (§) y caracteres de control; deja cualquier letra, número o símbolo. */
    public static String clean(String raw) {
        StringBuilder sb = new StringBuilder();
        raw.codePoints().forEach(cp -> {
            if (cp == '§' || Character.isISOControl(cp)) return;
            sb.appendCodePoint(Character.isWhitespace(cp) ? ' ' : cp);
        });
        return sb.toString().replaceAll(" {2,}", " ").trim();
    }

    static String checkName(TeamsData d, String raw, Team self) {
        String n = clean(raw == null ? "" : raw);
        if (n.isEmpty()) return "Escribe un nombre para el equipo.";
        if (n.codePointCount(0, n.length()) > MAX_NAME) return "El nombre es muy largo (máximo " + MAX_NAME + " caracteres).";
        Team other = d.byName(n);
        if (other != null && other != self) return "Ya existe un equipo con ese nombre.";
        return null;
    }

    /** "(Team nombre)" con el color del equipo. */
    public static MutableComponent label(Team t) {
        return Component.literal("(Team " + t.name + ")").withStyle(Style.EMPTY.withColor(TextColor.fromRgb(TeamColors.rgb(t.color))));
    }

    // ------------------------------------------------------------------ sincronización

    static void reply(ServerPlayer p, String msg, boolean ok) { sendState(p, msg, ok, false); }

    /** Algo cambió en los equipos: etiquetas para todos + estado para todos. */
    static void changed(MinecraftServer server) {
        TeamsData.get(server).setDirty();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) sendTags(p);
        refreshAll(server);
    }

    static void refreshAll(MinecraftServer server) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) sendState(p, "", true, false);
    }

    static void refresh(MinecraftServer server, Team t) {
        for (UUID u : t.members) {
            ServerPlayer m = server.getPlayerList().getPlayer(u);
            if (m != null) sendState(m, "", true, false);
        }
    }

    public static void sendTags(ServerPlayer p) {
        TeamsData d = TeamsData.get(p.server);
        JsonObject tags = new JsonObject();
        for (Team t : d.teams.values()) {
            for (UUID u : t.members) {
                JsonObject o = new JsonObject();
                o.addProperty("n", t.name);
                o.addProperty("c", TeamColors.rgb(t.color));
                tags.add(u.toString(), o);
            }
        }
        PacketDistributor.sendToPlayer(p, new JsonPayload(1, tags.toString()));
    }

    public static void sendState(ServerPlayer p, String message, boolean ok, boolean open) {
        MinecraftServer server = p.server;
        TeamsData d = TeamsData.get(server);
        Team t = d.teamOf(p.getUUID());
        JsonObject out = new JsonObject();
        if (t != null) {
            JsonObject o = new JsonObject();
            o.addProperty("id", t.id);
            o.addProperty("name", t.name);
            o.addProperty("color", t.color);
            o.addProperty("owner", t.owner.toString());
            JsonArray ms = new JsonArray();
            for (UUID u : t.members) {
                JsonObject m = new JsonObject();
                m.addProperty("uuid", u.toString());
                m.addProperty("name", t.names.getOrDefault(u, "?"));
                m.addProperty("online", server.getPlayerList().getPlayer(u) != null);
                ms.add(m);
            }
            o.add("members", ms);
            JsonArray ch = new JsonArray();
            for (Msg m : t.chat) {
                JsonObject c = new JsonObject();
                c.addProperty("n", m.name);
                c.addProperty("t", m.time);
                c.addProperty("m", m.text);
                ch.add(c);
            }
            o.add("chat", ch);
            out.add("team", o);
        }
        JsonArray inv = new JsonArray();
        for (int id : d.invitesOf(p.getUUID())) {
            Team it = d.teams.get(id);
            if (it == null) continue;
            JsonObject o = new JsonObject();
            o.addProperty("id", it.id);
            o.addProperty("name", it.name);
            o.addProperty("color", it.color);
            o.addProperty("members", it.members.size());
            inv.add(o);
        }
        out.add("invites", inv);
        JsonArray online = new JsonArray();
        for (ServerPlayer o : server.getPlayerList().getPlayers()) {
            if (o == p || d.teamOf(o.getUUID()) != null) continue;
            JsonObject j = new JsonObject();
            j.addProperty("uuid", o.getUUID().toString());
            j.addProperty("name", o.getGameProfile().getName());
            j.addProperty("invited", t != null && d.invitesOf(o.getUUID()).contains(t.id));
            online.add(j);
        }
        out.add("free", online);
        JsonObject used = new JsonObject();
        for (Team u : d.teams.values()) used.addProperty(String.valueOf(u.color), u.name);
        out.add("used", used);
        out.addProperty("max", d.maxMembers);
        out.addProperty("message", message);
        out.addProperty("ok", ok);
        out.addProperty("open", open);
        PacketDistributor.sendToPlayer(p, new JsonPayload(0, out.toString()));
    }

    // ------------------------------------------------------------------ comandos

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("equipo")
                .executes(c -> { sendState(c.getSource().getPlayerOrException(), "", true, true); return 1; })
                .then(Commands.literal("chat").then(Commands.argument("mensaje", StringArgumentType.greedyString()).executes(c -> {
                    handle(c.getSource().getPlayerOrException(), CHAT, StringArgumentType.getString(c, "mensaje"));
                    return 1;
                }))));

        event.getDispatcher().register(Commands.literal("equipos").requires(s -> s.hasPermission(2))
                .then(Commands.literal("lista").executes(c -> {
                    TeamsData d = TeamsData.get(c.getSource().getServer());
                    if (d.teams.isEmpty()) c.getSource().sendSuccess(() -> Component.literal("§7No hay equipos."), false);
                    for (Team t : d.teams.values()) {
                        c.getSource().sendSuccess(() -> label(t).append(Component.literal(" §7" + t.members.size() + " miembro(s): §f"
                                + String.join(", ", t.members.stream().map(u -> t.names.getOrDefault(u, "?")).toList()))), false);
                    }
                    return 1;
                }))
                .then(Commands.literal("borrar").then(Commands.argument("equipo", StringArgumentType.greedyString()).executes(c -> {
                    TeamsData d = TeamsData.get(c.getSource().getServer());
                    Team t = d.byName(StringArgumentType.getString(c, "equipo"));
                    if (t == null) { c.getSource().sendFailure(Component.literal("No existe ese equipo.")); return 0; }
                    disband(c.getSource().getServer(), d, t);
                    c.getSource().sendSuccess(() -> Component.literal("§aEquipo " + t.name + " borrado."), true);
                    return 1;
                })))
                .then(Commands.literal("max").then(Commands.argument("n", IntegerArgumentType.integer(1, 50)).executes(c -> {
                    TeamsData d = TeamsData.get(c.getSource().getServer());
                    d.maxMembers = IntegerArgumentType.getInteger(c, "n");
                    d.setDirty();
                    c.getSource().sendSuccess(() -> Component.literal("§aMáximo de miembros por equipo: " + d.maxMembers), true);
                    return 1;
                })))
                // /equipos crear <jugador> <color 1-50> <nombre...>  (también para jugadores desconectados)
                .then(Commands.literal("crear").then(Commands.argument("jugador", StringArgumentType.word())
                        .then(Commands.argument("color", IntegerArgumentType.integer(1, TeamColors.count()))
                                .then(Commands.argument("nombre", StringArgumentType.greedyString()).executes(c -> {
                                    MinecraftServer server = c.getSource().getServer();
                                    TeamsData d = TeamsData.get(server);
                                    GameProfile gp = profile(server, StringArgumentType.getString(c, "jugador"));
                                    int color = IntegerArgumentType.getInteger(c, "color") - 1;
                                    String name = StringArgumentType.getString(c, "nombre");
                                    String err = d.teamOf(gp.getId()) != null ? "Ese jugador ya tiene equipo." : checkName(d, name, null);
                                    if (err == null && d.colorOwner(color) != null) err = "Ese color ya está en uso.";
                                    if (err != null) { c.getSource().sendFailure(Component.literal(err)); return 0; }
                                    Team t = create(d, clean(name), color, gp.getId(), gp.getName());
                                    changed(server);
                                    c.getSource().sendSuccess(() -> Component.literal("§aEquipo creado: ").append(label(t)), true);
                                    return 1;
                                })))))
                // /equipos agregar <jugador> <equipo...>
                .then(Commands.literal("agregar").then(Commands.argument("jugador", StringArgumentType.word())
                        .then(Commands.argument("equipo", StringArgumentType.greedyString()).executes(c -> {
                            MinecraftServer server = c.getSource().getServer();
                            TeamsData d = TeamsData.get(server);
                            Team t = d.byName(StringArgumentType.getString(c, "equipo"));
                            GameProfile gp = profile(server, StringArgumentType.getString(c, "jugador"));
                            if (t == null) { c.getSource().sendFailure(Component.literal("No existe ese equipo.")); return 0; }
                            if (d.teamOf(gp.getId()) != null) { c.getSource().sendFailure(Component.literal("Ese jugador ya tiene equipo.")); return 0; }
                            t.members.add(gp.getId());
                            t.names.put(gp.getId(), gp.getName());
                            d.invites.remove(gp.getId());
                            system(t, gp.getName() + " fue añadido por un admin.");
                            changed(server);
                            c.getSource().sendSuccess(() -> Component.literal("§a" + gp.getName() + " añadido a ").append(label(t)), true);
                            return 1;
                        }))))
                .then(Commands.literal("sacar").then(Commands.argument("jugador", StringArgumentType.word()).executes(c -> {
                    MinecraftServer server = c.getSource().getServer();
                    TeamsData d = TeamsData.get(server);
                    GameProfile gp = profile(server, StringArgumentType.getString(c, "jugador"));
                    Team t = d.teamOf(gp.getId());
                    if (t == null) { c.getSource().sendFailure(Component.literal("Ese jugador no tiene equipo.")); return 0; }
                    leave(d, t, gp.getId(), gp.getName());
                    changed(server);
                    c.getSource().sendSuccess(() -> Component.literal("§a" + gp.getName() + " ya no tiene equipo."), true);
                    return 1;
                }))));
    }

    /** Perfil por nombre: conectado, en la caché del servidor o, si no, el UUID offline. */
    static GameProfile profile(MinecraftServer server, String name) {
        ServerPlayer online = server.getPlayerList().getPlayerByName(name);
        if (online != null) return online.getGameProfile();
        if (server.getProfileCache() != null) {
            Optional<GameProfile> cached = server.getProfileCache().get(name);
            if (cached.isPresent()) return cached.get();
        }
        return new GameProfile(UUIDUtil.createOfflinePlayerUUID(name), name);
    }
}
