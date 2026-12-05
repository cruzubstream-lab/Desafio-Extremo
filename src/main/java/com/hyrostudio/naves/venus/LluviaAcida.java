package com.hyrostudio.naves.venus;

import com.hyrostudio.naves.NavesMod;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundGameEventPacket;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Lluvia ácida de Venus: llega cada 8-15 minutos y dura 2-4 minutos.
 * Quema a quien esté a cielo abierto sin el traje espacial completo.
 */
@EventBusSubscriber(modid = NavesMod.MODID)
public final class LluviaAcida {
    private LluviaAcida() {}

    private static final RandomSource RNG = RandomSource.create();
    private static boolean activa = false;
    private static int restante = 0;
    private static int siguiente = 20 * 60 * 6;

    public static boolean activa() {
        return activa;
    }

    public static boolean trajeCompleto(ServerPlayer p) {
        for (EquipmentSlot s : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            ItemStack it = p.getItemBySlot(s);
            if (!(it.getItem() instanceof ArmorItem a) || !a.getMaterial().is(Venus.TRAJE.getKey())) return false;
        }
        return true;
    }

    private static void empezar(MinecraftServer server, int ticks) {
        activa = true;
        restante = ticks;
        ServerLevel venus = server.getLevel(NavesMod.VENUS);
        if (venus == null) return;
        for (ServerPlayer p : venus.players()) {
            p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 60, 20));
            p.connection.send(new ClientboundSetTitleTextPacket(Component.literal("§2§l☢ LLUVIA ÁCIDA ☢")));
            p.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal("§aRefúgiate o ponte el traje espacial completo")));
        }
    }

    private static void terminar(MinecraftServer server) {
        activa = false;
        siguiente = 20 * 60 * (8 + RNG.nextInt(8));
        ServerLevel venus = server.getLevel(NavesMod.VENUS);
        if (venus == null) return;
        for (ServerPlayer p : venus.players()) {
            p.displayClientMessage(Component.literal("§aLa lluvia ácida terminó."), false);
        }
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post e) {
        MinecraftServer server = e.getServer();
        ServerLevel venus = server.getLevel(NavesMod.VENUS);
        if (venus == null) return;
        if (activa) {
            if (--restante <= 0) terminar(server);
        } else if (!venus.players().isEmpty() && --siguiente <= 0) {
            empezar(server, 20 * 60 * (2 + RNG.nextInt(3)));
        }
        if (server.getTickCount() % 40 != 0) return;
        for (ServerPlayer p : venus.players()) {
            // la lluvia se ve solo durante la lluvia acida (Venus no comparte el clima de la Tierra)
            if (activa) {
                p.connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.START_RAINING, 0F));
                p.connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.RAIN_LEVEL_CHANGE, 1F));
            } else {
                p.connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.STOP_RAINING, 0F));
                p.connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.RAIN_LEVEL_CHANGE, 0F));
            }
            if (!activa || p.isCreative() || p.isSpectator()) continue;
            BlockPos cabeza = BlockPos.containing(p.getX(), p.getEyeY(), p.getZ());
            if (!venus.canSeeSky(cabeza) || trajeCompleto(p)) continue;
            p.hurt(p.damageSources().magic(), 2.0F);
            p.addEffect(new MobEffectInstance(MobEffects.POISON, 60, 0));
            p.displayClientMessage(Component.literal("§2☢ ¡La lluvia ácida te quema! §7Usa el traje espacial completo o refúgiate."), true);
        }
    }

    @SubscribeEvent
    public static void comandos(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("lluviaacida").requires(s -> s.hasPermission(2))
                .then(Commands.literal("on").executes(c -> {
                    empezar(c.getSource().getServer(), 20 * 60 * 3);
                    c.getSource().sendSuccess(() -> Component.literal("§2Lluvia ácida activada en Venus (3 min)."), true);
                    return 1;
                }))
                .then(Commands.literal("off").executes(c -> {
                    terminar(c.getSource().getServer());
                    c.getSource().sendSuccess(() -> Component.literal("§aLluvia ácida desactivada."), true);
                    return 1;
                })));
    }
}
