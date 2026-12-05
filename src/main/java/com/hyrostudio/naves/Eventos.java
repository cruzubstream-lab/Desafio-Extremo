package com.hyrostudio.naves;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Reglas de seguridad durante el vuelo y comandos de staff. */
@EventBusSubscriber(modid = NavesMod.MODID)
public final class Eventos {
    private Eventos() {}

    /** Ultima vez (tick del juego) que cada jugador iba en una nave volando: sin daño de caida al llegar. */
    private static final Map<UUID, Long> ULTIMO_VUELO = new HashMap<>();

    @SubscribeEvent
    public static void onMount(EntityMountEvent event) {
        if (event.isDismounting() && event.getEntityBeingMounted() instanceof NaveEntity nave
                && nave.volando() && !nave.trasladando() && !nave.isRemoved()) {
            if (event.getEntityMounting() instanceof ServerPlayer sp && sp.hasDisconnected()) return;
            if (!event.getEntityMounting().isAlive()) return;
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof Player p)) return;
        if (p.getVehicle() instanceof NaveEntity nave && nave.volando()) {
            event.setCanceled(true);
            return;
        }
        Long t = ULTIMO_VUELO.get(p.getUUID());
        if (t != null && p.level().getGameTime() - t < 200
                && (event.getSource().is(DamageTypeTags.IS_FALL) || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY))) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        if (p.getVehicle() instanceof NaveEntity nave && nave.volando()) {
            ULTIMO_VUELO.put(p.getUUID(), p.level().getGameTime());
            p.fallDistance = 0;
            return;
        }
        // nadie se queda atrapado en el espacio sin nave
        if (p.level().dimension() == NavesMod.ESPACIO && p.tickCount % 20 == 0) {
            Long t = ULTIMO_VUELO.get(p.getUUID());
            if (t == null || p.level().getGameTime() - t > 200) rescatar(p);
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && p.level().dimension() == NavesMod.ESPACIO
                && !(p.getVehicle() instanceof NaveEntity)) {
            rescatar(p);
        }
    }

    public static void rescatar(ServerPlayer p) {
        ServerLevel ow = p.server.overworld();
        BlockPos s = ow.getSharedSpawnPos();
        ow.getChunk(s.getX() >> 4, s.getZ() >> 4);
        int y = ow.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, s.getX(), s.getZ());
        p.teleportTo(ow, s.getX() + 0.5, y + 0.5, s.getZ() + 0.5, p.getYRot(), p.getXRot());
        p.fallDistance = 0;
        p.displayClientMessage(Component.literal("§eFuiste rescatado y llevado a la Tierra."), false);
    }

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("naves")
                .requires(s -> s.hasPermission(2))
                .then(Commands.literal("combustible").then(Commands.argument("porcentaje", IntegerArgumentType.integer(0, 100))
                        .executes(c -> {
                            ServerPlayer p = c.getSource().getPlayerOrException();
                            if (!(p.getVehicle() instanceof NaveEntity nave)) {
                                c.getSource().sendFailure(Component.literal("Súbete a una nave primero."));
                                return 0;
                            }
                            int v = IntegerArgumentType.getInteger(c, "porcentaje");
                            nave.setFuel(v);
                            c.getSource().sendSuccess(() -> Component.literal("§aCombustible de la nave: " + v + "%"), true);
                            return 1;
                        })))
                .then(Commands.literal("rescate").then(Commands.argument("jugadores", EntityArgument.players())
                        .executes(c -> {
                            int n = 0;
                            for (ServerPlayer p : EntityArgument.getPlayers(c, "jugadores")) {
                                p.stopRiding();
                                rescatar(p);
                                n++;
                            }
                            int total = n;
                            c.getSource().sendSuccess(() -> Component.literal("§aRescatados: " + total), true);
                            return total;
                        }))));
    }
}
