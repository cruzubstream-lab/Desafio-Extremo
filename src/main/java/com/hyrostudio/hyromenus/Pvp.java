package com.hyrostudio.hyromenus;

import com.hyrostudio.hyromenus.network.PvpPayload;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.concurrent.ThreadLocalRandom;

/**
 * PvP automático: se activa durante un tiempo al azar (5-25 min por defecto) y luego se desactiva
 * otro tiempo al azar (0-60 min por defecto), y así todo el rato. Nadie sabe cuánto va a durar.
 * Los OP lo encienden/apagan desde el menú G (botón "PvP auto") o con /pvp.
 * Todo se guarda en config/hyromenus.json, así que sigue igual tras reiniciar el servidor.
 */
@EventBusSubscriber(modid = HyroMenus.MODID)
public final class Pvp {
    private Pvp() {}

    private static boolean loaded = false;
    private static boolean on = false;
    /** Segundos que quedan de la fase actual (solo cuenta con el modo automático encendido). */
    private static int left = 0;
    private static int ticks = 0;

    public static boolean auto() { return MenuConfig.flag("pvp_auto", true); }
    public static boolean isOn() { return on; }

    static int onMin() { return clamp(MenuConfig.number("pvp_on_min", 5)); }
    static int onMax() { return Math.max(onMin(), clamp(MenuConfig.number("pvp_on_max", 25))); }
    static int offMin() { return clamp(MenuConfig.number("pvp_off_min", 0)); }
    static int offMax() { return Math.max(offMin(), clamp(MenuConfig.number("pvp_off_max", 60))); }
    private static int clamp(int m) { return Math.max(0, Math.min(600, m)); }

    /** Duración al azar (en segundos) para la fase que empieza. */
    private static int randomSeconds(boolean forOn) {
        int min = (forOn ? onMin() : offMin()) * 60, max = (forOn ? onMax() : offMax()) * 60;
        return max <= min ? min : ThreadLocalRandom.current().nextInt(min, max + 1);
    }

    private static void load(MinecraftServer server) {
        if (loaded) return;
        loaded = true;
        on = MenuConfig.flag("pvp_on", false);
        left = MenuConfig.number("pvp_left", 0);
        if (auto() && left <= 0) left = randomSeconds(on);
        apply(server);
    }

    private static void save() {
        MenuConfig.setFlag("pvp_on", on);
        MenuConfig.setNumber("pvp_left", left);
        MenuConfig.save();
    }

    private static void apply(MinecraftServer server) {
        server.setPvpAllowed(on);
        syncAll(server);
    }

    // ------------------------------------------------------------------ cambiar de fase

    /** Pone el PvP en on/off ahora mismo, lo anuncia y (si está en automático) sortea cuánto dura. */
    public static void set(MinecraftServer server, boolean value, boolean announce) {
        on = value;
        left = randomSeconds(on);
        save();
        apply(server);
        if (!announce) return;
        if (on) broadcastTitle(server, "§c§l⚔ EL PVP SE HA ACTIVADO ⚔", "§7¡Cuidado con los demás jugadores!", SoundEvents.RAID_HORN.value());
        else broadcastTitle(server, "§a§l✔ EL PVP SE HA DESACTIVADO", "§7Por ahora estás a salvo", SoundEvents.BEACON_DEACTIVATE);
    }

    public static int segundosRestantes() { return auto() ? Math.max(0, left) : 0; }

    /** Lo usa el calendario: al empezar un dia arranca apagado y en automatico; al terminar se apaga. Sin mensajes extra. */
    public static void iniciarEvento(MinecraftServer server, boolean empezar) {
        MenuConfig.setFlag("pvp_auto", empezar);
        boolean estaba = on;
        on = false;
        left = randomSeconds(false);
        save();
        apply(server);
        if (!empezar && estaba) broadcastTitle(server, "§a§l✔ EL PVP SE HA DESACTIVADO", "§7Por ahora estás a salvo", SoundEvents.BEACON_DEACTIVATE);
        ServerLogic.syncAll(server);
    }

    public static void setAuto(MinecraftServer server, boolean value) {
        MenuConfig.setFlag("pvp_auto", value);
        if (value) left = randomSeconds(on);
        save();
        syncAll(server);
        // solo lo ve el staff: los jugadores solo ven "El PvP se ha activado / desactivado"
        for (ServerPlayer op : server.getPlayerList().getPlayers()) {
            if (op.hasPermissions(2)) op.sendSystemMessage(Component.literal(value
                    ? "§7[Staff] PvP automático encendido."
                    : "§7[Staff] PvP automático apagado. PvP ahora: " + (on ? "§cON" : "§aOFF")));
        }
        ServerLogic.syncAll(server);
    }

    private static void broadcastTitle(MinecraftServer server, String title, String sub, SoundEvent sound) {
        server.getPlayerList().broadcastSystemMessage(Component.literal(title + " §r" + sub), false);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 50, 15));
            p.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal(sub)));
            p.connection.send(new ClientboundSetTitleTextPacket(Component.literal(title)));
            p.playNotifySound(sound, SoundSource.MASTER, 0.7f, 1f);
        }
    }

    // ------------------------------------------------------------------ eventos

    @SubscribeEvent
    public static void onStarted(ServerStartedEvent event) {
        loaded = false;
        load(event.getServer());
    }

    @SubscribeEvent
    public static void onTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        load(server);
        if (++ticks < 20) return;
        ticks = 0;
        if (server.isPvpAllowed() != on) server.setPvpAllowed(on);
        if (!auto()) return;
        left--;
        if (left <= 0) set(server, !on, true);
        else if (left % 30 == 0) save();
    }

    /** Con el PvP apagado, un jugador no puede hacer daño a otro (golpes, flechas, hechizos de mods...). */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onDamage(LivingIncomingDamageEvent event) {
        if (on || !(event.getEntity() instanceof ServerPlayer target)) return;
        if (event.getSource().getEntity() instanceof Player attacker && attacker != target) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) {
            load(p.server);
            sync(p);
        }
    }

    public static void sync(ServerPlayer p) {
        PacketDistributor.sendToPlayer(p, new PvpPayload(on, auto()));
    }

    public static void syncAll(MinecraftServer server) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) sync(p);
    }

    // ------------------------------------------------------------------ comandos

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("pvp")
                .executes(c -> {
                    c.getSource().sendSuccess(() -> Component.literal("§fPvP: " + (on ? "§c§lACTIVADO" : "§a§lDESACTIVADO")
                            + (auto() ? " §8(automático)" : " §8(manual)")), false);
                    return 1;
                })
                .then(Commands.literal("on").requires(s -> s.hasPermission(2)).executes(c -> manual(c.getSource(), true)))
                .then(Commands.literal("off").requires(s -> s.hasPermission(2)).executes(c -> manual(c.getSource(), false)))
                .then(Commands.literal("siguiente").requires(s -> s.hasPermission(2)).executes(c -> manual(c.getSource(), !on)))
                .then(Commands.literal("auto").requires(s -> s.hasPermission(2))
                        .then(Commands.literal("on").executes(c -> { setAuto(c.getSource().getServer(), true); return 1; }))
                        .then(Commands.literal("off").executes(c -> { setAuto(c.getSource().getServer(), false); return 1; })))
                .then(Commands.literal("estado").requires(s -> s.hasPermission(2)).executes(c -> {
                    c.getSource().sendSuccess(() -> Component.literal("§fPvP " + (on ? "§cON" : "§aOFF") + "§f, automático " + (auto() ? "§aON" : "§cOFF")
                            + (auto() ? "§f, cambia en §e" + (left / 60) + " min " + (left % 60) + " s" : "")
                            + "\n§7Encendido: " + onMin() + "-" + onMax() + " min · Apagado: " + offMin() + "-" + offMax() + " min"), false);
                    return 1;
                }))
                .then(Commands.literal("tiempos").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("on_min", IntegerArgumentType.integer(0, 600))
                                .then(Commands.argument("on_max", IntegerArgumentType.integer(0, 600))
                                        .then(Commands.argument("off_min", IntegerArgumentType.integer(0, 600))
                                                .then(Commands.argument("off_max", IntegerArgumentType.integer(0, 600)).executes(c -> {
                                                    MenuConfig.setNumber("pvp_on_min", IntegerArgumentType.getInteger(c, "on_min"));
                                                    MenuConfig.setNumber("pvp_on_max", IntegerArgumentType.getInteger(c, "on_max"));
                                                    MenuConfig.setNumber("pvp_off_min", IntegerArgumentType.getInteger(c, "off_min"));
                                                    MenuConfig.setNumber("pvp_off_max", IntegerArgumentType.getInteger(c, "off_max"));
                                                    MenuConfig.save();
                                                    c.getSource().sendSuccess(() -> Component.literal("§aTiempos del PvP: encendido " + onMin() + "-" + onMax()
                                                            + " min, apagado " + offMin() + "-" + offMax() + " min (se usan desde el próximo cambio)."), true);
                                                    return 1;
                                                })))))));
    }

    private static int manual(CommandSourceStack src, boolean value) {
        set(src.getServer(), value, true);
        src.sendSuccess(() -> Component.literal("§aPvP " + (value ? "activado" : "desactivado") + " ahora"
                + (auto() ? " §7(sigue en automático: cambiará solo en un tiempo al azar)" : "") + "."), true);
        return 1;
    }
}
