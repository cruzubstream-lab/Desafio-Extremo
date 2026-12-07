package com.hyrostudio.hyromenus.staff;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.hyrostudio.hyromenus.HyroMenus;
import com.hyrostudio.hyromenus.Lives;
import com.hyrostudio.hyromenus.Pvp;
import com.hyrostudio.hyromenus.difficulty.DifficultyState;
import com.hyrostudio.hyromenus.evento.EventoSync;
import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.tree.CommandNode;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.UserBanListEntry;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.CommandEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.ServerChatEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.lang.reflect.Field;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

/** Menu de staff (/staff, /staffdj, /dj), sanciones, chat de voz, troll, invsee, /helpop y comandos ocultos. */
@EventBusSubscriber(modid = HyroMenus.MODID)
public final class Staff {
    private Staff() {}

    // acciones del menu (llegan por ActionPayload; las de 10-29 son del evento)
    public static final int BAN = 30, MUTE = 31, UNBAN = 32, UNMUTE = 33, KICK = 34, INVSEE = 35, ENDERSEE = 36, IR = 37,
            TRAER = 38, TROLL = 39, VOZ_SOLO_STAFF = 40, VOZ_JUGADOR = 41, VIDA_MAS = 42, VIDA_MENOS = 43, COMANDO = 44,
            HELPOP_BORRAR = 45, PVP_AUTO = 46, CAMBIOS_AUTO = 47, CAMBIO_SIG = 48, CAMBIOS_RESET = 49, REVIVIR = 50, ABRIR_HUB = 51,
            CERRAR = 52;

    /** Comandos que ven y pueden usar los jugadores normales (el resto solo el staff). */
    static final Set<String> COMANDOS_JUGADOR = Set.of("helpop", "calendario", "vidas", "equipo", "equipos",
            "msg", "tell", "w", "list", "trigger", "staff", "staffdj", "dj");

    // ------------------------------------------------------------------ comandos

    @SubscribeEvent
    public static void comandos(RegisterCommandsEvent e) {
        CommandDispatcher<CommandSourceStack> d = e.getDispatcher();
        for (String n : new String[]{"staff", "staffdj", "dj"}) {
            d.register(Commands.literal(n).requires(s -> s.hasPermission(2)).executes(c -> {
                EventoSync.enviar(c.getSource().getPlayerOrException(), "staffhub");
                return 1;
            }));
        }
        d.register(Commands.literal("servidor").requires(s -> s.hasPermission(2))
                .then(Commands.literal("cerrar").executes(c -> { cerrar(c.getSource().getServer(), true); return 1; }))
                .then(Commands.literal("abrir").executes(c -> { cerrar(c.getSource().getServer(), false); return 1; })));
        d.register(Commands.literal("helpop")
                .then(Commands.argument("mensaje", StringArgumentType.greedyString()).executes(c -> {
                    helpop(c.getSource().getPlayerOrException(), StringArgumentType.getString(c, "mensaje"));
                    return 1;
                }))
                .executes(c -> {
                    c.getSource().sendFailure(Component.literal("Uso: /helpop <mensaje>   (ej: /helpop me quedé bugueado)"));
                    return 0;
                }));
    }

    /** Al final de todo: oculta (y bloquea) los comandos que no son para jugadores normales. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void ocultarComandos(RegisterCommandsEvent e) {
        try {
            Field req = CommandNode.class.getDeclaredField("requirement");
            req.setAccessible(true);
            int n = 0;
            for (CommandNode<CommandSourceStack> hijo : e.getDispatcher().getRoot().getChildren()) {
                if (COMANDOS_JUGADOR.contains(hijo.getName())) continue;
                @SuppressWarnings("unchecked")
                Predicate<CommandSourceStack> antes = (Predicate<CommandSourceStack>) req.get(hijo);
                Predicate<CommandSourceStack> ahora = antes.and(s -> s.hasPermission(2));
                req.set(hijo, ahora);
                n++;
            }
            HyroMenus.LOGGER.info("[Staff] {} comandos ocultos para jugadores sin OP", n);
        } catch (Throwable t) {
            HyroMenus.LOGGER.warn("[Staff] No se pudieron ocultar los comandos: {}", t.toString());
        }
    }

    // ------------------------------------------------------------------ servidor cerrado (solo OP)

    static final Component MOTIVO_CERRADO = Component.literal("§c§lEL SERVIDOR ESTÁ CERRADO\n\n§7El staff está preparando el siguiente día\n§7del §6Desafío Extremo§7.\n\n§fVuelve cuando abra (5 PM).");

    public static void cerrar(MinecraftServer server, boolean cerrar) {
        StaffState s = StaffState.get(server);
        s.cerrado = cerrar;
        s.setDirty();
        if (cerrar) {
            int n = 0;
            for (ServerPlayer p : new ArrayList<>(server.getPlayerList().getPlayers())) {
                if (p.hasPermissions(2)) continue;
                p.connection.disconnect(MOTIVO_CERRADO);
                n++;
            }
            for (ServerPlayer op : server.getPlayerList().getPlayers())
                op.sendSystemMessage(Component.literal("§c Servidor CERRADO: solo puede entrar el staff (OP)." + (n > 0 ? " §7(" + n + " jugador(es) sacados)" : "")));
        } else {
            server.getPlayerList().broadcastSystemMessage(Component.literal("§a Servidor ABIERTO: ya pueden entrar los jugadores de la whitelist."), false);
        }
        HyroMenus.LOGGER.info("[Staff] Servidor {}", cerrar ? "CERRADO (solo OP)" : "ABIERTO");
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void entrarCerrado(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.hasPermissions(2)) return;
        if (StaffState.get(p.server).cerrado) p.connection.disconnect(MOTIVO_CERRADO);
    }

    // ------------------------------------------------------------------ helpop

    private static final Map<UUID, Long> HELPOP_CD = new HashMap<>();

    static void helpop(ServerPlayer p, String texto) {
        long now = System.currentTimeMillis();
        Long ult = HELPOP_CD.get(p.getUUID());
        if (ult != null && now - ult < 20_000 && !p.hasPermissions(2)) {
            p.sendSystemMessage(Component.literal("§cEspera " + (20 - (now - ult) / 1000) + " s para mandar otro /helpop."));
            return;
        }
        HELPOP_CD.put(p.getUUID(), now);
        String nombre = p.getGameProfile().getName();
        String hora = new SimpleDateFormat("HH:mm").format(new Date());
        StaffState s = StaffState.get(p.server);
        s.helpops.add(0, hora + " · " + nombre + ": " + texto);
        while (s.helpops.size() > 30) s.helpops.remove(s.helpops.size() - 1);
        s.setDirty();
        Component msg = Component.literal("§c§l[HelpOp] §e" + nombre + " §8» §f" + texto + " ")
                .append(Component.literal("§b[Ir]").withStyle(Style.EMPTY
                        .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/tp @s " + nombre))
                        .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal("Teletransportarte a " + nombre)))));
        int avisados = 0;
        for (ServerPlayer op : p.server.getPlayerList().getPlayers()) {
            if (!op.hasPermissions(2)) continue;
            op.sendSystemMessage(msg);
            op.playNotifySound(SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.MASTER, 1F, 1.6F);
            avisados++;
        }
        HyroMenus.LOGGER.info("[HelpOp] {}: {}", nombre, texto);
        p.sendSystemMessage(Component.literal(avisados > 0
                ? "§a✔ Tu mensaje llegó al staff (" + avisados + " conectado" + (avisados == 1 ? "" : "s") + "). Te ayudarán pronto."
                : "§e✔ Mensaje guardado. Ahora no hay staff conectado; lo verán al entrar."));
    }

    @SubscribeEvent
    public static void alEntrar(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        StaffState s = StaffState.get(p.server);
        s.nombres.put(p.getUUID(), p.getGameProfile().getName());
        s.setDirty();
        if (p.hasPermissions(2) && !s.helpops.isEmpty())
            p.sendSystemMessage(Component.literal("§c[HelpOp] §7Hay " + s.helpops.size() + " mensaje(s) de jugadores. Míralos en /staff → Reportes."));
    }

    // ------------------------------------------------------------------ silencios

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void chat(ServerChatEvent e) {
        ServerPlayer p = e.getPlayer();
        StaffState s = StaffState.get(p.server);
        if (!s.silenciado(p.getUUID())) return;
        e.setCanceled(true);
        p.sendSystemMessage(Component.literal("§c✖ Estás silenciado: §f" + s.muteRazon.getOrDefault(p.getUUID(), "")
                + " §7(" + falta(s.muteHasta.get(p.getUUID())) + ")"));
    }

    @SubscribeEvent
    public static void comandoSilenciado(CommandEvent e) {
        var src = e.getParseResults().getContext().getSource();
        if (!(src.getEntity() instanceof ServerPlayer p)) return;
        String cmd = e.getParseResults().getReader().getString().trim();
        if (cmd.startsWith("/")) cmd = cmd.substring(1);
        String raiz = cmd.split(" ")[0].toLowerCase(Locale.ROOT);
        if (!Set.of("msg", "tell", "w", "me", "teammsg", "tm", "say").contains(raiz) && !(raiz.equals("equipo") && cmd.contains(" chat"))) return;
        StaffState s = StaffState.get(p.server);
        if (s.silenciado(p.getUUID())) {
            e.setCanceled(true);
            p.sendSystemMessage(Component.literal("§c✖ Estás silenciado y no puedes mandar mensajes."));
        }
    }

    static String falta(Long hasta) {
        if (hasta == null) return "";
        if (hasta == -1) return "permanente";
        long m = Math.max(0, (hasta - System.currentTimeMillis()) / 60000);
        if (m >= 1440) return "quedan " + (m / 1440) + " d " + (m % 1440) / 60 + " h";
        if (m >= 60) return "quedan " + (m / 60) + " h " + (m % 60) + " min";
        return "quedan " + Math.max(1, m) + " min";
    }

    /** "perm", "30m", "4h", "2d" -> milisegundos (-1 = permanente, 0 = invalido). */
    static long duracion(String t) {
        t = t.trim().toLowerCase(Locale.ROOT).replace(" ", "");
        if (t.isEmpty() || t.startsWith("perm")) return -1;
        try {
            char u = t.charAt(t.length() - 1);
            long n = Long.parseLong(Character.isDigit(u) ? t : t.substring(0, t.length() - 1));
            return switch (Character.isDigit(u) ? 'h' : u) {
                case 'm' -> n * 60_000L;
                case 'h' -> n * 3_600_000L;
                case 'd' -> n * 86_400_000L;
                default -> 0;
            };
        } catch (Exception e) {
            return 0;
        }
    }

    // ------------------------------------------------------------------ acciones del menu

    public static void accion(ServerPlayer staff, int accion, String dato) {
        if (!staff.hasPermissions(2)) return;
        MinecraftServer server = staff.server;
        JsonObject o;
        try { o = dato.startsWith("{") ? JsonParser.parseString(dato).getAsJsonObject() : new JsonObject(); } catch (Exception e) { o = new JsonObject(); }
        String nombre = o.has("jugador") ? o.get("jugador").getAsString() : dato;
        ServerPlayer t = server.getPlayerList().getPlayerByName(nombre);
        StaffState s = StaffState.get(server);
        String razon = o.has("razon") ? o.get("razon").getAsString() : "";
        String dur = o.has("tiempo") ? o.get("tiempo").getAsString() : "perm";
        boolean volver = true;
        switch (accion) {
            case BAN -> {
                long ms = duracion(dur);
                if (ms == 0) { staff.sendSystemMessage(Component.literal("§cTiempo no válido. Usa por ejemplo 30m, 4h, 2d o perm.")); break; }
                GameProfile gp = t != null ? t.getGameProfile() : server.getProfileCache().get(nombre).orElse(null);
                if (gp == null) { staff.sendSystemMessage(Component.literal("§cNo conozco a " + nombre + ".")); break; }
                Date hasta = ms == -1 ? null : new Date(System.currentTimeMillis() + ms);
                server.getPlayerList().getBans().add(new UserBanListEntry(gp, new Date(), staff.getGameProfile().getName(), hasta, razon));
                if (t != null) t.connection.disconnect(Component.literal("§c§lHas sido baneado\n\n§fMotivo: §e" + razon
                        + "\n§fDuración: §e" + (hasta == null ? "permanente" : "hasta el " + new SimpleDateFormat("dd/MM HH:mm").format(hasta))));
                server.getPlayerList().broadcastSystemMessage(Component.literal("§4⚠ " + gp.getName() + " fue baneado §7(" + razon
                        + ", " + (hasta == null ? "permanente" : textoTiempo(ms)) + ")"), false);
            }
            case MUTE -> {
                long ms = duracion(dur);
                if (ms == 0) { staff.sendSystemMessage(Component.literal("§cTiempo no válido. Usa por ejemplo 30m, 4h, 2d o perm.")); break; }
                UUID id = t != null ? t.getUUID() : server.getProfileCache().get(nombre).map(GameProfile::getId).orElse(null);
                if (id == null) { staff.sendSystemMessage(Component.literal("§cNo conozco a " + nombre + ".")); break; }
                s.muteHasta.put(id, ms == -1 ? -1 : System.currentTimeMillis() + ms);
                s.muteRazon.put(id, razon);
                s.nombres.put(id, nombre);
                s.setDirty();
                if (t != null) t.sendSystemMessage(Component.literal("§c✖ Has sido silenciado (chat y voz): §f" + razon + " §7(" + (ms == -1 ? "permanente" : textoTiempo(ms)) + ")"));
                staff.sendSystemMessage(Component.literal("§a" + nombre + " silenciado (" + (ms == -1 ? "permanente" : textoTiempo(ms)) + ")."));
            }
            case UNBAN -> {
                for (UserBanListEntry b : new ArrayList<>(server.getPlayerList().getBans().getEntries())) {
                    GameProfile gp = perfil(b);
                    if (gp != null && gp.getName() != null && gp.getName().equalsIgnoreCase(nombre)) server.getPlayerList().getBans().remove(gp);
                }
                staff.sendSystemMessage(Component.literal("§a" + nombre + " desbaneado."));
            }
            case UNMUTE -> {
                UUID id = null;
                for (var e : s.nombres.entrySet()) if (e.getValue().equalsIgnoreCase(nombre)) id = e.getKey();
                if (id != null) { s.muteHasta.remove(id); s.muteRazon.remove(id); s.setDirty(); }
                if (t != null) t.sendSystemMessage(Component.literal("§a♪ Ya puedes hablar otra vez."));
                staff.sendSystemMessage(Component.literal("§a" + nombre + " ya no está silenciado."));
            }
            case KICK -> {
                if (t != null) t.connection.disconnect(Component.literal("§cExpulsado por el staff\n§f" + (razon.isEmpty() ? "" : "Motivo: " + razon)));
            }
            case INVSEE -> {
                if (t == null) break;
                InvSee inv = new InvSee(t);
                staff.openMenu(new SimpleMenuProvider((id, pinv, pl) -> new ChestMenu(net.minecraft.world.inventory.MenuType.GENERIC_9x5, id, pinv, inv, 5),
                        Component.literal("Inventario de " + t.getGameProfile().getName())));
                volver = false;
            }
            case ENDERSEE -> {
                if (t == null) break;
                staff.openMenu(new SimpleMenuProvider((id, pinv, pl) -> ChestMenu.threeRows(id, pinv, t.getEnderChestInventory()),
                        Component.literal("Cofre de ender de " + t.getGameProfile().getName())));
                volver = false;
            }
            case IR -> { if (t != null) staff.teleportTo(t.serverLevel(), t.getX(), t.getY(), t.getZ(), t.getYRot(), t.getXRot()); volver = false; }
            case TRAER -> { if (t != null) t.teleportTo(staff.serverLevel(), staff.getX(), staff.getY(), staff.getZ(), t.getYRot(), t.getXRot()); }
            case TROLL -> { if (t != null) troll(staff, t, o.has("tipo") ? o.get("tipo").getAsString() : ""); }
            case VOZ_SOLO_STAFF -> {
                s.vozSoloStaff = !s.vozSoloStaff;
                s.setDirty();
                server.getPlayerList().broadcastSystemMessage(Component.literal(s.vozSoloStaff
                        ? "§6✖ El chat de voz queda solo para el staff (podéis escuchar)."
                        : "§a♪ El chat de voz vuelve a estar abierto para todos."), false);
            }
            case VOZ_JUGADOR -> {
                UUID id = t != null ? t.getUUID() : null;
                if (id == null) break;
                boolean puede = Voz.puedeHablar(id);
                if (puede) { s.vozPermitidos.remove(id); s.vozBloqueados.add(id); }
                else { s.vozBloqueados.remove(id); if (s.vozSoloStaff) s.vozPermitidos.add(id); }
                s.setDirty();
                t.displayClientMessage(Component.literal(puede ? "§c✖ El staff te quitó el micrófono" : "§a♪ El staff te dio el micrófono"), true);
            }
            case VIDA_MAS, VIDA_MENOS -> {
                if (t == null) break;
                Lives.set(t, Math.max(0, Lives.get(t) + (accion == VIDA_MAS ? 1 : -1)));
            }
            case REVIVIR -> {
                if (t != null) {
                    Lives.set(t, Lives.initial());
                    if (t.isSpectator()) t.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                } else ejecutar(staff, "evento revivir " + nombre);
            }
            case COMANDO -> ejecutar(staff, dato);
            case HELPOP_BORRAR -> { s.helpops.clear(); s.setDirty(); }
            case CERRAR -> cerrar(server, !s.cerrado);
            case PVP_AUTO -> Pvp.setAuto(server, !Pvp.auto());
            case CAMBIOS_AUTO -> com.hyrostudio.hyromenus.difficulty.DifficultyManager.setAuto(server, !DifficultyState.get(server).auto);
            case CAMBIO_SIG -> ejecutar(staff, "cambios siguiente");
            case CAMBIOS_RESET -> ejecutar(staff, "cambios reset");
            default -> {}
        }
        if (volver) EventoSync.enviar(staff, "staffhub");
    }

    static void ejecutar(ServerPlayer p, String cmd) {
        p.server.getCommands().performPrefixedCommand(p.createCommandSourceStack(), cmd.startsWith("/") ? cmd.substring(1) : cmd);
    }

    static String textoTiempo(long ms) {
        long m = ms / 60000;
        if (m >= 1440 && m % 1440 == 0) return (m / 1440) + (m == 1440 ? " día" : " días");
        if (m >= 60 && m % 60 == 0) return (m / 60) + (m == 60 ? " hora" : " horas");
        return m + " min";
    }

    static GameProfile perfil(UserBanListEntry b) {
        try {
            Field f = net.minecraft.server.players.StoredUserEntry.class.getDeclaredField("user");
            f.setAccessible(true);
            return (GameProfile) f.get(b);
        } catch (Exception e) {
            return null;
        }
    }

    // ------------------------------------------------------------------ troll

    private static final Map<UUID, Integer> GIRANDO = new HashMap<>();

    static void troll(ServerPlayer staff, ServerPlayer t, String tipo) {
        switch (tipo) {
            case "lanzar" -> {
                t.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 200, 0));
                t.setDeltaMovement(t.getDeltaMovement().add(0, 2.4, 0));
                t.hurtMarked = true;
            }
            case "rayo" -> {
                LightningBolt b = EntityType.LIGHTNING_BOLT.create(t.serverLevel());
                if (b != null) {
                    b.moveTo(t.getX(), t.getY(), t.getZ());
                    b.setVisualOnly(true);
                    t.serverLevel().addFreshEntity(b);
                }
            }
            case "creeper" -> t.playNotifySound(SoundEvents.CREEPER_PRIMED, SoundSource.HOSTILE, 1.5F, 1F);
            case "girar" -> GIRANDO.put(t.getUUID(), 60);
            case "congelar" -> {
                t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 120, 10));
                t.addEffect(new MobEffectInstance(MobEffects.JUMP, 120, 128));
                t.setTicksFrozen(t.getTicksRequiredToFreeze() + 100);
            }
            case "mareo" -> {
                t.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 220, 0));
                t.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 60, 0));
            }
            case "baneo" -> {
                titulo(t, "§4§lHAS SIDO BANEADO", "§7Motivo: ser demasiado bueno", 60);
                t.playNotifySound(SoundEvents.ANVIL_LAND, SoundSource.MASTER, 1F, 0.5F);
                ESPERA.put(t.getUUID(), 70);
            }
            case "soltar" -> {
                ItemStack mano = t.getMainHandItem();
                if (!mano.isEmpty()) {
                    t.drop(mano.copy(), true);
                    mano.setCount(0);
                }
            }
            case "telarana" -> {
                var pos = t.blockPosition();
                if (t.level().getBlockState(pos).isAir()) t.level().setBlockAndUpdate(pos, Blocks.COBWEB.defaultBlockState());
            }
            case "gallinas" -> {
                for (int i = 0; i < 8; i++) {
                    var c = EntityType.CHICKEN.create(t.serverLevel());
                    if (c == null) continue;
                    c.moveTo(t.getX() + (t.getRandom().nextDouble() - 0.5) * 3, t.getY() + 4 + i * 0.5, t.getZ() + (t.getRandom().nextDouble() - 0.5) * 3);
                    t.serverLevel().addFreshEntity(c);
                }
            }
            default -> {}
        }
        staff.displayClientMessage(Component.literal("§d☠ Troll aplicado a " + t.getGameProfile().getName()), true);
    }

    private static final Map<UUID, Integer> ESPERA = new HashMap<>();

    static void titulo(ServerPlayer p, String t, String sub, int dur) {
        p.connection.send(new ClientboundSetTitlesAnimationPacket(5, dur, 10));
        p.connection.send(new ClientboundSetTitleTextPacket(Component.literal(t)));
        p.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal(sub)));
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post e) {
        MinecraftServer server = e.getServer();
        if (!GIRANDO.isEmpty()) {
            for (var it = GIRANDO.entrySet().iterator(); it.hasNext(); ) {
                var en = it.next();
                ServerPlayer p = server.getPlayerList().getPlayer(en.getKey());
                if (p == null || en.getValue() <= 0) { it.remove(); continue; }
                p.connection.teleport(p.getX(), p.getY(), p.getZ(), p.getYRot() + 30F, p.getXRot());
                en.setValue(en.getValue() - 1);
            }
        }
        if (!ESPERA.isEmpty()) {
            for (var it = ESPERA.entrySet().iterator(); it.hasNext(); ) {
                var en = it.next();
                en.setValue(en.getValue() - 1);
                if (en.getValue() > 0) continue;
                ServerPlayer p = server.getPlayerList().getPlayer(en.getKey());
                if (p != null) titulo(p, "§a§l¡ES BROMA!", "§7Saludos del staff :)", 50);
                it.remove();
            }
        }
    }

    // ------------------------------------------------------------------ mesa de encantamientos

    @SubscribeEvent
    public static void mesaEncantar(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.isCreative()) return;
        if (!e.getLevel().getBlockState(e.getPos()).is(Blocks.ENCHANTING_TABLE)) return;
        e.setCanceled(true);
        p.displayClientMessage(Component.literal("§5La mesa de encantamientos está desactivada. §7Consigue encantamientos con aldeanos o libros de mazmorras."), true);
    }

    @SubscribeEvent
    public static void iniciado(ServerStartedEvent e) {
        Voz.server = e.getServer();
        Voz.conectarBukkit(e.getServer());
    }

    // ------------------------------------------------------------------ datos para el menu

    public static JsonObject datos(MinecraftServer server) {
        StaffState s = StaffState.get(server);
        JsonObject o = new JsonObject();
        JsonArray js = new JsonArray();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            JsonObject j = new JsonObject();
            j.addProperty("n", p.getGameProfile().getName());
            j.addProperty("vidas", Lives.get(p));
            j.addProperty("op", p.hasPermissions(2));
            j.addProperty("mute", s.silenciado(p.getUUID()));
            j.addProperty("voz", Voz.puedeHablar(p.getUUID()));
            j.addProperty("espectador", p.isSpectator());
            js.add(j);
        }
        o.add("jugadores", js);
        JsonArray bans = new JsonArray();
        for (UserBanListEntry b : server.getPlayerList().getBans().getEntries()) {
            GameProfile gp = perfil(b);
            if (gp == null || gp.getName() == null) continue;
            JsonObject j = new JsonObject();
            j.addProperty("n", gp.getName());
            j.addProperty("razon", b.getReason() == null ? "" : b.getReason());
            j.addProperty("hasta", b.getExpires() == null ? "permanente" : "hasta " + new SimpleDateFormat("dd/MM HH:mm").format(b.getExpires()));
            bans.add(j);
        }
        o.add("baneos", bans);
        JsonArray mutes = new JsonArray();
        for (UUID id : new ArrayList<>(s.muteHasta.keySet())) {
            if (!s.silenciado(id)) continue;
            JsonObject j = new JsonObject();
            j.addProperty("n", s.nombres.getOrDefault(id, id.toString().substring(0, 8)));
            j.addProperty("razon", s.muteRazon.getOrDefault(id, ""));
            j.addProperty("hasta", falta(s.muteHasta.get(id)));
            mutes.add(j);
        }
        o.add("silenciados", mutes);
        JsonArray hp = new JsonArray();
        s.helpops.forEach(hp::add);
        o.add("helpops", hp);
        o.addProperty("vozSoloStaff", s.vozSoloStaff);
        o.addProperty("cerrado", s.cerrado);
        o.addProperty("vozConectado", Voz.conectado);
        o.addProperty("pvp", Pvp.isOn());
        o.addProperty("pvpAuto", Pvp.auto());
        o.addProperty("cambiosAuto", DifficultyState.get(server).auto);
        o.addProperty("cambiosActivos", DifficultyState.get(server).active.size());
        return o;
    }
}
