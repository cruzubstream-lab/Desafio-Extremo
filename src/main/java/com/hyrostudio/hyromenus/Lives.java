package com.hyrostudio.hyromenus;

import com.hyrostudio.hyromenus.network.LivesPayload;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.GameType;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Collection;

/**
 * Sistema de vidas (3 por defecto). Al morir se pierde una; con 0 vidas el jugador queda eliminado
 * (modo espectador). Los OP lo activan/desactivan desde el menú G o con /vidas on|off.
 * Las vidas se ven arriba en el centro de la pantalla (corazones dorados).
 */
@EventBusSubscriber(modid = HyroMenus.MODID)
public final class Lives {
    private Lives() {}

    public static boolean enabled() { return MenuConfig.flag("lives_enabled", true); }
    public static int initial() { return Math.max(1, Math.min(20, MenuConfig.number("lives_initial", 3))); }

    /** Las vidas se leen del mundo (VidasState); el dato del jugador es solo una copia. */
    public static int get(ServerPlayer p) {
        Integer w = VidasState.get(p.server).vidas.get(p.getUUID());
        if (w != null) return w;
        int v = p.getData(ModAttachments.LIVES);
        return v < 0 ? initial() : v;
    }

    private static void guardar(ServerPlayer p, int lives) {
        int n = Math.max(0, Math.min(99, lives));
        p.setData(ModAttachments.LIVES, n);
        VidasState vs = VidasState.get(p.server);
        vs.vidas.put(p.getUUID(), n);
        vs.setDirty();
    }

    public static void set(ServerPlayer p, int lives) {
        guardar(p, lives);
        sync(p);
    }

    public static void sync(ServerPlayer p) {
        PacketDistributor.sendToPlayer(p, new LivesPayload(get(p), Math.max(initial(), get(p)), enabled()));
    }

    public static void syncAll(MinecraftServer server) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) sync(p);
    }

    // ------------------------------------------------------------------ eventos

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) {
            guardar(p, get(p));   // si el mundo no las tenia, se guardan ahi; si las tenia, mandan esas
            sync(p);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        if (event.isCanceled() || !(event.getEntity() instanceof ServerPlayer p) || !enabled()) return;
        if (p.isCreative() || p.isSpectator()) return;
        int left = Math.max(0, get(p) - 1);
        guardar(p, left);
        MinecraftServer server = p.server;
        String name = p.getGameProfile().getName();
        if (left > 0) {
            p.sendSystemMessage(Component.literal("§c§l❤ Perdiste una vida. §r§7Te quedan §6" + left + "§7 " + (left == 1 ? "vida" : "vidas") + "."));
        } else {
            server.getPlayerList().broadcastSystemMessage(Component.literal(
                    "§4§l☠ " + name + " perdió todas sus vidas y quedó eliminado."), false);
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || event.isEndConquered()) return;
        sync(p);
        if (!enabled()) return;
        int left = get(p);
        if (left <= 0) {
            p.setGameMode(GameType.SPECTATOR);
            title(p, "§4§l☠ ELIMINADO ☠", "§7Perdiste todas tus vidas");
            p.playNotifySound(SoundEvents.WITHER_DEATH, SoundSource.MASTER, 0.6f, 1f);
        } else {
            title(p, "§c" + "❤".repeat(left), "§7Te " + (left == 1 ? "queda " : "quedan ") + left + (left == 1 ? " vida" : " vidas"));
        }
    }

    static void title(ServerPlayer p, String t, String sub) {
        p.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal(sub)));
        p.connection.send(new ClientboundSetTitleTextPacket(Component.literal(t)));
    }

    // ------------------------------------------------------------------ comandos (solo OP)

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("vidas")
                .executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    c.getSource().sendSuccess(() -> Component.literal("§6Vidas: §f" + get(p)
                            + (enabled() ? "" : " §8(sistema de vidas desactivado)")), false);
                    return 1;
                })
                .then(Commands.literal("on").requires(s -> s.hasPermission(2)).executes(c -> toggle(c.getSource(), true)))
                .then(Commands.literal("off").requires(s -> s.hasPermission(2)).executes(c -> toggle(c.getSource(), false)))
                .then(Commands.literal("inicial").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("n", IntegerArgumentType.integer(1, 20)).executes(c -> {
                            int n = IntegerArgumentType.getInteger(c, "n");
                            MenuConfig.setNumber("lives_initial", n);
                            MenuConfig.save();
                            syncAll(c.getSource().getServer());
                            c.getSource().sendSuccess(() -> Component.literal("§aVidas iniciales: " + n), true);
                            return 1;
                        })))
                .then(Commands.literal("ver").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("jugador", EntityArgument.player()).executes(c -> {
                            ServerPlayer t = EntityArgument.getPlayer(c, "jugador");
                            c.getSource().sendSuccess(() -> Component.literal("§f" + t.getGameProfile().getName() + "§7: §6" + get(t) + " vidas"), false);
                            return 1;
                        })))
                .then(Commands.literal("poner").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("jugadores", EntityArgument.players())
                                .then(Commands.argument("n", IntegerArgumentType.integer(0, 99)).executes(c ->
                                        change(c.getSource(), EntityArgument.getPlayers(c, "jugadores"), IntegerArgumentType.getInteger(c, "n"), false)))))
                .then(Commands.literal("dar").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("jugadores", EntityArgument.players())
                                .executes(c -> change(c.getSource(), EntityArgument.getPlayers(c, "jugadores"), 1, true))
                                .then(Commands.argument("n", IntegerArgumentType.integer(1, 99)).executes(c ->
                                        change(c.getSource(), EntityArgument.getPlayers(c, "jugadores"), IntegerArgumentType.getInteger(c, "n"), true)))))
                .then(Commands.literal("quitar").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("jugadores", EntityArgument.players())
                                .executes(c -> change(c.getSource(), EntityArgument.getPlayers(c, "jugadores"), -1, true))
                                .then(Commands.argument("n", IntegerArgumentType.integer(1, 99)).executes(c ->
                                        change(c.getSource(), EntityArgument.getPlayers(c, "jugadores"), -IntegerArgumentType.getInteger(c, "n"), true)))))
                .then(Commands.literal("reset").requires(s -> s.hasPermission(2)).executes(c -> {
                    MinecraftServer server = c.getSource().getServer();
                    for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                        set(p, initial());
                        if (p.isSpectator() && !p.hasPermissions(2)) p.setGameMode(GameType.SURVIVAL);
                    }
                    c.getSource().sendSuccess(() -> Component.literal("§aTodos los jugadores conectados tienen " + initial() + " vidas."), true);
                    return 1;
                })));
    }

    private static int toggle(CommandSourceStack src, boolean on) {
        setEnabled(src.getServer(), on);
        src.sendSuccess(() -> Component.literal(on ? "§aSistema de vidas ACTIVADO." : "§cSistema de vidas DESACTIVADO."), true);
        return 1;
    }

    public static void setEnabled(MinecraftServer server, boolean on) {
        MenuConfig.setFlag("lives_enabled", on);
        MenuConfig.save();
        syncAll(server);
        ServerLogic.syncAll(server);
    }

    private static int change(CommandSourceStack src, Collection<ServerPlayer> players, int n, boolean relative) {
        for (ServerPlayer p : players) {
            int before = get(p);
            int now = relative ? before + n : n;
            set(p, now);
            if (get(p) > 0 && before <= 0 && p.isSpectator()) {
                p.setGameMode(GameType.SURVIVAL);
                p.teleportTo(p.server.overworld(), p.server.overworld().getSharedSpawnPos().getX() + 0.5,
                        p.server.overworld().getSharedSpawnPos().getY(), p.server.overworld().getSharedSpawnPos().getZ() + 0.5, 0, 0);
                title(p, "§a§l¡REVIVISTE!", "§7Tienes " + get(p) + (get(p) == 1 ? " vida" : " vidas"));
            }
            p.sendSystemMessage(Component.literal("§6Tus vidas ahora: §f" + get(p)).withStyle(ChatFormatting.GOLD));
        }
        src.sendSuccess(() -> Component.literal("§aVidas actualizadas (" + players.size() + " jugador(es))."), true);
        return players.size();
    }
}
