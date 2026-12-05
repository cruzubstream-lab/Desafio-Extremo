package com.hyrostudio.hyromenus.evento;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.hyrostudio.hyromenus.HyroMenus;
import com.hyrostudio.hyromenus.ServerLogic;
import com.hyrostudio.hyromenus.difficulty.DifficultyManager;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.UserBanListEntry;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * El evento de 7 dias: activar/desactivar dias, misiones globales con castigo (-1 corazon),
 * vidas doradas (al morir pierdes una; con 0: espectador 5 s y baneo), PvP aleatorio y aldeano guia.
 */
@EventBusSubscriber(modid = HyroMenus.MODID)
public final class EventoManager {
    private EventoManager() {}

    public static final String TAG_GUIA = "hyro_guia_misiones";
    private static final ResourceLocation MOD_CORAZONES = ResourceLocation.fromNamespaceAndPath(HyroMenus.MODID, "corazones_evento");
    private static final RandomSource RNG = RandomSource.create();
    private static final Map<UUID, Integer> BANEOS = new HashMap<>();
    private static ServerBossEvent barra;

    static long ahora() {
        return System.currentTimeMillis();
    }

    static long minutos(int min, int max) {
        return (min + (max > min ? RNG.nextInt(max - min + 1) : 0)) * 60_000L;
    }

    public static int vidasMax() {
        return Math.max(1, EventoConfig.num("vidas", 3));
    }

    // ================================================================== inicio

    @SubscribeEvent
    public static void onServerStarting(ServerStartingEvent e) {
        HyroMenus.LOGGER.info("[Evento] {}", EventoConfig.cargar());
        barra = null;
        BANEOS.clear();
        Bloqueos.actualizar(e.getServer());
    }

    // ================================================================== activar / desactivar dias

    public static void activarDia(MinecraftServer server, int dia) {
        EventoState s = EventoState.get(server);
        s.diaActual = dia;
        s.diasActivados.add(dia);
        s.pvp = false;
        s.pvpCambioEn = ahora() + minutos(EventoConfig.num("pvp_min_apagado", 15), EventoConfig.num("pvp_max_apagado", 40));
        s.globalId = "";
        s.proximaGlobalEn = ahora() + 5 * 60_000L;
        s.setDirty();
        DifficultyManager.iniciarDia(server);
        Bloqueos.actualizar(server);
        JsonObject info = EventoConfig.dia(dia);
        String titulo = info.has("titulo") ? info.get("titulo").getAsString() : "";
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            titulo(p, "§6§lDÍA " + dia, "§e" + titulo, 80);
            p.playNotifySound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.MASTER, 1F, 1F);
        }
        server.getPlayerList().broadcastSystemMessage(Component.literal("§6§l━━ DÍA " + dia + " ━━ §e" + titulo
                + "\n§7Empiezan las misiones globales, el PvP aleatorio y los cambios de dificultad. ¡Suerte!"), false);
        EventoSync.todos(server);
    }

    public static void desactivarDia(MinecraftServer server) {
        EventoState s = EventoState.get(server);
        int dia = s.diaActual;
        s.diaActual = 0;
        s.pvp = false;
        s.globalId = "";
        s.globalProgreso.clear();
        s.globalCompletada.clear();
        s.setDirty();
        quitarBarra();
        DifficultyManager.pararDia(server);
        if (dia > 0) server.getPlayerList().broadcastSystemMessage(Component.literal("§7El día " + dia + " terminó por hoy. ¡Hasta la próxima sesión!"), false);
        EventoSync.todos(server);
    }

    // ================================================================== tick

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post e) {
        MinecraftServer server = e.getServer();
        procesarBaneos(server);
        if (server.getTickCount() % 20 != 0) return;
        EventoState s = EventoState.get(server);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) aplicarCorazones(p, s);
        if (s.diaActual > 0) {
            tickPvp(server, s);
            tickGlobal(server, s);
        }
        if (server.getTickCount() % 40 == 0) EventoSync.todos(server);
    }

    // ------------------------------------------------------------------ PvP aleatorio

    private static void tickPvp(MinecraftServer server, EventoState s) {
        if (ahora() < s.pvpCambioEn) return;
        s.pvp = !s.pvp;
        s.pvpCambioEn = ahora() + (s.pvp
                ? minutos(EventoConfig.num("pvp_min_activo", 5), EventoConfig.num("pvp_max_activo", 18))
                : minutos(EventoConfig.num("pvp_min_apagado", 15), EventoConfig.num("pvp_max_apagado", 40)));
        s.setDirty();
        anunciarPvp(server, s.pvp);
    }

    public static void forzarPvp(MinecraftServer server, boolean on) {
        EventoState s = EventoState.get(server);
        s.pvp = on;
        s.pvpCambioEn = ahora() + (on ? minutos(EventoConfig.num("pvp_min_activo", 5), EventoConfig.num("pvp_max_activo", 18))
                : minutos(EventoConfig.num("pvp_min_apagado", 15), EventoConfig.num("pvp_max_apagado", 40)));
        s.setDirty();
        anunciarPvp(server, on);
    }

    private static void anunciarPvp(MinecraftServer server, boolean on) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (on) {
                titulo(p, "§c§l⚔ EL PVP SE HA ACTIVADO ⚔", "§7¡Cuidado con los demás jugadores!", 50);
                p.playNotifySound(SoundEvents.ENDER_DRAGON_GROWL, SoundSource.MASTER, 0.6F, 1.2F);
            } else {
                titulo(p, "§a§lEL PVP SE HA DESACTIVADO", "§7Por ahora estás a salvo", 40);
                p.playNotifySound(SoundEvents.PLAYER_LEVELUP, SoundSource.MASTER, 0.6F, 1.4F);
            }
        }
        server.getPlayerList().broadcastSystemMessage(Component.literal(on ? "§c§l⚔ El PvP se ha activado" : "§a§l✔ El PvP se ha desactivado"), false);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onDamage(LivingIncomingDamageEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer victima)) return;
        Entity atacante = e.getSource().getEntity();
        if (!(atacante instanceof ServerPlayer) || atacante == victima) return;
        EventoState s = EventoState.get(victima.server);
        if (s.diaActual > 0 && !s.pvp) {
            e.setCanceled(true);
            ((ServerPlayer) atacante).displayClientMessage(Component.literal("§7El PvP está desactivado ahora mismo."), true);
        }
    }

    // ------------------------------------------------------------------ misiones globales

    public static JsonObject globalActual(EventoState s) {
        if (s.globalId.isEmpty()) return null;
        return buscar(s.globalId);
    }

    static JsonObject buscar(String id) {
        for (JsonElement el : EventoConfig.globales()) {
            JsonObject o = el.getAsJsonObject();
            if (ServerLogic.str(o, "id", "").equals(id)) return o;
        }
        return null;
    }

    private static void tickGlobal(MinecraftServer server, EventoState s) {
        JsonObject g = globalActual(s);
        if (g == null) {
            if (!s.globalId.isEmpty()) { s.globalId = ""; s.setDirty(); }
            quitarBarra();
            if (ahora() >= s.proximaGlobalEn) iniciarSiguienteGlobal(server, s);
            return;
        }
        if (ahora() >= s.globalFin) {
            terminarGlobal(server, s, g);
            return;
        }
        actualizarBarra(server, s, g);
    }

    public static boolean iniciarSiguienteGlobal(MinecraftServer server, EventoState s) {
        JsonObject elegida = null;
        for (JsonElement el : EventoConfig.globales()) {
            JsonObject o = el.getAsJsonObject();
            int dia = ServerLogic.num(o, "dia", 0);
            if ((dia == s.diaActual || dia == 0) && !s.globalesHechas.contains(ServerLogic.str(o, "id", ""))) {
                elegida = o;
                break;
            }
        }
        if (elegida == null) {
            s.proximaGlobalEn = ahora() + 30 * 60_000L;
            s.setDirty();
            return false;
        }
        iniciarGlobal(server, s, elegida);
        return true;
    }

    public static void iniciarGlobal(MinecraftServer server, EventoState s, JsonObject g) {
        s.globalId = ServerLogic.str(g, "id", "");
        s.globalFin = ahora() + Math.max(1, ServerLogic.num(g, "minutos", 20)) * 60_000L;
        s.globalProgreso.clear();
        s.globalCompletada.clear();
        s.setDirty();
        String nombre = ServerLogic.str(g, "name", "Misión global");
        String tarea = textoTarea(g);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            titulo(p, "§c§lNUEVA MISIÓN GLOBAL", "§e" + tarea, 70);
            p.playNotifySound(SoundEvents.RAID_HORN.value(), SoundSource.MASTER, 0.8F, 1F);
        }
        server.getPlayerList().broadcastSystemMessage(Component.literal("§c§lNueva misión global: §f" + nombre
                + "\n§e" + tarea + "  §7(" + ServerLogic.num(g, "minutos", 20) + " min)"
                + "\n§aRecompensa: §f" + textoPremios(g) + (g.has("corazon") && g.get("corazon").getAsBoolean() ? " §a+1 ❤" : "")
                + "\n§cCastigo: §f-1 ❤ si no la completas"), false);
    }

    private static void terminarGlobal(MinecraftServer server, EventoState s, JsonObject g) {
        String nombre = ServerLogic.str(g, "name", "Misión global");
        int fallaron = 0;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p.isSpectator() || p.isCreative() || s.globalCompletada.contains(p.getUUID())) continue;
            s.corazones.put(p.getUUID(), Math.max(-9, s.corazones(p.getUUID()) - 1));
            fallaron++;
            titulo(p, "§4§lMISIÓN FALLIDA", "§cPierdes 1 corazón", 60);
            p.playNotifySound(SoundEvents.WITHER_HURT, SoundSource.MASTER, 0.8F, 0.8F);
        }
        server.getPlayerList().broadcastSystemMessage(Component.literal("§7La misión global §f" + nombre + "§7 terminó. Completaron: §a"
                + s.globalCompletada.size() + "§7 · Fallaron: §c" + fallaron), false);
        s.globalesHechas.add(s.globalId);
        s.globalId = "";
        s.globalProgreso.clear();
        s.globalCompletada.clear();
        int horas = Math.max(1, EventoConfig.num("horas_sesion", 6));
        int porDia = Math.max(1, EventoConfig.num("globales_por_dia", 10));
        long intervalo = horas * 3_600_000L / porDia;                       // ~36 min para 6 h y 10 misiones
        long duracion = Math.max(1, ServerLogic.num(g, "minutos", 20)) * 60_000L;
        long espera = Math.max(4 * 60_000L, intervalo - duracion) + (RNG.nextInt(5) - 2) * 60_000L;
        s.proximaGlobalEn = ahora() + espera;
        s.setDirty();
        quitarBarra();
    }

    public static void cancelarGlobal(MinecraftServer server) {
        EventoState s = EventoState.get(server);
        s.globalId = "";
        s.globalProgreso.clear();
        s.globalCompletada.clear();
        s.proximaGlobalEn = ahora() + 10 * 60_000L;
        s.setDirty();
        quitarBarra();
    }

    static String textoTarea(JsonObject g) {
        String tipo = ServerLogic.str(g, "type", "");
        String verbo = switch (tipo) {
            case "kill" -> "Mata";
            case "mine" -> "Mina";
            case "craft" -> "Craftea";
            case "collect" -> "Entrega al guía";
            default -> tipo;
        };
        String obj = ServerLogic.str(g, "target", "");
        if (obj.equals("*")) obj = "cualquier mob";
        else obj = nombreObjetivo(obj);
        return verbo + " " + ServerLogic.num(g, "amount", 1) + " " + obj;
    }

    static String nombreObjetivo(String id) {
        if (id.startsWith("#")) return id.substring(id.indexOf(':') + 1).replace('_', ' ');
        ResourceLocation rl = ResourceLocation.tryParse(id);
        if (rl == null) return id;
        var items = net.minecraft.core.registries.BuiltInRegistries.ITEM;
        if (items.containsKey(rl)) return new ItemStack(items.get(rl)).getHoverName().getString();
        var ents = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE;
        if (ents.containsKey(rl)) return ents.get(rl).getDescription().getString();
        var blocks = net.minecraft.core.registries.BuiltInRegistries.BLOCK;
        if (blocks.containsKey(rl)) return blocks.get(rl).getName().getString();
        return rl.getPath().replace('_', ' ');
    }

    static String textoPremios(JsonObject g) {
        List<String> out = new ArrayList<>();
        if (g.has("rewards")) {
            for (JsonElement el : g.getAsJsonArray("rewards")) {
                ItemStack st = ServerLogic.stackOf(el.getAsJsonObject());
                if (!st.isEmpty()) out.add(st.getCount() + "x " + st.getHoverName().getString());
            }
        }
        return out.isEmpty() ? "-" : String.join(", ", out);
    }

    private static void actualizarBarra(MinecraftServer server, EventoState s, JsonObject g) {
        if (barra == null) {
            barra = new ServerBossEvent(Component.literal(""), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);
        }
        long resto = Math.max(0, s.globalFin - ahora());
        long total = Math.max(1, ServerLogic.num(g, "minutos", 20)) * 60_000L;
        barra.setProgress(Math.max(0F, Math.min(1F, resto / (float) total)));
        String reloj = String.format("%d:%02d", resto / 60000, (resto / 1000) % 60);
        barra.setName(Component.literal("§c§lMISIÓN GLOBAL §f" + textoTarea(g) + "  §e" + reloj));
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (!barra.getPlayers().contains(p)) barra.addPlayer(p);
        }
    }

    private static void quitarBarra() {
        if (barra != null) {
            barra.removeAllPlayers();
            barra = null;
        }
    }

    // progreso de la mision global
    private static void sumar(ServerPlayer p, String tipo, Predicate<String> coincide, int n) {
        EventoState s = EventoState.get(p.server);
        JsonObject g = globalActual(s);
        if (g == null || !tipo.equals(ServerLogic.str(g, "type", "")) || s.globalCompletada.contains(p.getUUID())) return;
        if (!coincide.test(ServerLogic.str(g, "target", "*"))) return;
        int cant = Math.max(1, ServerLogic.num(g, "amount", 1));
        int v = Math.min(cant, s.globalProgreso.getOrDefault(p.getUUID(), 0) + n);
        s.globalProgreso.put(p.getUUID(), v);
        s.setDirty();
        if (v >= cant) completar(p, s, g);
        else p.displayClientMessage(Component.literal("§eMisión global: §f" + v + "/" + cant), true);
    }

    private static void completar(ServerPlayer p, EventoState s, JsonObject g) {
        s.globalCompletada.add(p.getUUID());
        if (g.has("rewards")) for (JsonElement el : g.getAsJsonArray("rewards")) ServerLogic.give(p, ServerLogic.stackOf(el.getAsJsonObject()));
        boolean corazon = !g.has("corazon") || g.get("corazon").getAsBoolean();
        if (corazon) s.corazones.put(p.getUUID(), Math.min(5, s.corazones(p.getUUID()) + 1));
        s.setDirty();
        titulo(p, "§a§lMISIÓN GLOBAL COMPLETADA", corazon ? "§a+1 corazón" : "§aRecompensa entregada", 60);
        p.playNotifySound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.MASTER, 1F, 1F);
        p.server.getPlayerList().broadcastSystemMessage(Component.literal("§a✔ §f" + p.getGameProfile().getName()
                + "§a completó la misión global."), false);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onKill(LivingDeathEvent e) {
        if (e.getEntity() instanceof ServerPlayer muerto) {
            onMuerte(muerto);
        }
        if (e.getSource().getEntity() instanceof ServerPlayer p && !(e.getEntity() instanceof ServerPlayer)) {
            Entity victima = e.getEntity();
            sumar(p, "kill", t -> ServerLogic.matchEntity(t, victima), 1);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBreak(BlockEvent.BreakEvent e) {
        if (e.getPlayer() instanceof ServerPlayer p && !p.isCreative()) {
            BlockState st = e.getState();
            sumar(p, "mine", t -> ServerLogic.isBlockTarget(t) && ServerLogic.matchBlock(t, st), 1);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDrops(BlockDropsEvent e) {
        if (!(e.getBreaker() instanceof ServerPlayer p) || p.isCreative()) return;
        for (ItemEntity drop : e.getDrops()) {
            ItemStack st = drop.getItem();
            sumar(p, "mine", t -> !ServerLogic.isBlockTarget(t) && ServerLogic.matchItem(t, st), st.getCount());
        }
    }

    @SubscribeEvent
    public static void onCraft(PlayerEvent.ItemCraftedEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && !e.getCrafting().isEmpty()) {
            ItemStack st = e.getCrafting();
            sumar(p, "craft", t -> ServerLogic.matchItem(t, st), st.getCount());
        }
    }

    // ------------------------------------------------------------------ aldeano guia

    public static void invocarGuia(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        Villager v = EntityType.VILLAGER.create(level);
        if (v == null) return;
        v.moveTo(p.getX(), p.getY(), p.getZ(), p.getYRot() + 180F, 0F);
        v.setVillagerData(v.getVillagerData().setType(VillagerType.TAIGA).setProfession(VillagerProfession.LIBRARIAN).setLevel(5));
        v.setCustomName(Component.literal("§6§lGuía de misiones"));
        v.setCustomNameVisible(true);
        v.setNoAi(true);
        v.setInvulnerable(true);
        v.setSilent(true);
        v.setPersistenceRequired();
        v.addTag(TAG_GUIA);
        level.addFreshEntity(v);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onInteract(PlayerInteractEvent.EntityInteract e) {
        if (!e.getTarget().getTags().contains(TAG_GUIA)) return;
        e.setCanceled(true);
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND) return;
        EventoState s = EventoState.get(p.server);
        JsonObject g = globalActual(s);
        if (g == null) {
            p.sendSystemMessage(Component.literal("§6[Guía] §fAhora no hay ninguna misión global. Vuelve pronto."));
            return;
        }
        if (s.globalCompletada.contains(p.getUUID())) {
            p.sendSystemMessage(Component.literal("§6[Guía] §aYa completaste esta misión global. ¡Bien hecho!"));
            return;
        }
        if (!"collect".equals(ServerLogic.str(g, "type", ""))) {
            p.sendSystemMessage(Component.literal("§6[Guía] §fMisión actual: §e" + textoTarea(g)));
            return;
        }
        String t = ServerLogic.str(g, "target", "*");
        int cant = Math.max(1, ServerLogic.num(g, "amount", 1));
        int ya = s.globalProgreso.getOrDefault(p.getUUID(), 0);
        int tiene = ServerLogic.countMatching(p, st -> ServerLogic.matchItem(t, st));
        int dar = Math.min(tiene, cant - ya);
        if (dar <= 0) {
            p.sendSystemMessage(Component.literal("§6[Guía] §fTráeme §e" + (cant - ya) + " " + nombreObjetivo(t) + "§f."));
            return;
        }
        ServerLogic.removeMatching(p, st -> ServerLogic.matchItem(t, st), dar);
        p.sendSystemMessage(Component.literal("§6[Guía] §fEntregaste §e" + dar + "§f. Llevas §e" + (ya + dar) + "/" + cant + "§f."));
        sumar(p, "collect", x -> true, dar);
    }

    // ------------------------------------------------------------------ corazones y vidas doradas

    private static void aplicarCorazones(ServerPlayer p, EventoState s) {
        AttributeInstance inst = p.getAttribute(Attributes.MAX_HEALTH);
        if (inst == null) return;
        double v = Math.max(-18, Math.min(10, s.corazones(p.getUUID()) * 2.0));
        AttributeModifier actual = inst.getModifier(MOD_CORAZONES);
        if (actual == null || actual.amount() != v) {
            inst.removeModifier(MOD_CORAZONES);
            if (v != 0) inst.addTransientModifier(new AttributeModifier(MOD_CORAZONES, v, AttributeModifier.Operation.ADD_VALUE));
            if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
        }
    }

    private static void onMuerte(ServerPlayer p) {
        EventoState s = EventoState.get(p.server);
        if (s.diasActivados.isEmpty() || p.isCreative() || p.isSpectator()) return;
        int vidas = s.vidas(p.getUUID(), vidasMax()) - 1;
        s.vidas.put(p.getUUID(), Math.max(0, vidas));
        s.corazones.put(p.getUUID(), 0);            // al morir recupera los corazones perdidos
        s.setDirty();
        if (vidas <= 0) {
            s.eliminados.add(p.getUUID());
            p.server.getPlayerList().broadcastSystemMessage(Component.literal("§4§l☠ " + p.getGameProfile().getName()
                    + " perdió su última vida dorada. Su aventura ha llegado a su fin."), false);
        } else {
            p.server.getPlayerList().broadcastSystemMessage(Component.literal("§6" + p.getGameProfile().getName()
                    + " §7perdió una vida dorada. Le quedan §6" + vidas + "§7."), false);
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.isEndConquered()) return;
        EventoState s = EventoState.get(p.server);
        if (!s.eliminados.contains(p.getUUID())) {
            if (!s.diasActivados.isEmpty()) {
                int v = s.vidas(p.getUUID(), vidasMax());
                titulo(p, "§6" + "❤".repeat(Math.max(0, v)) + "§8" + "❤".repeat(Math.max(0, vidasMax() - v)), "§7Te quedan " + v + " vidas doradas", 60);
            }
            return;
        }
        p.setGameMode(GameType.SPECTATOR);
        titulo(p, "§4§lFIN DEL CAMINO", "§7Tu aventura ha llegado a su fin", 100);
        BANEOS.put(p.getUUID(), p.server.getTickCount() + 100);   // 5 segundos de espectador
    }

    private static void procesarBaneos(MinecraftServer server) {
        if (BANEOS.isEmpty()) return;
        BANEOS.entrySet().removeIf(en -> {
            if (server.getTickCount() < en.getValue()) return false;
            ServerPlayer p = server.getPlayerList().getPlayer(en.getKey());
            if (p != null) {
                server.getPlayerList().getBans().add(new UserBanListEntry(p.getGameProfile(), null, "Desafío Extremo", null,
                        "Tu aventura ha llegado a su fin"));
                p.connection.disconnect(Component.literal("§6§lTu aventura ha llegado a su fin\n\n§7Gracias por jugar Desafío Extremo"));
            }
            return true;
        });
    }

    public static void revivir(MinecraftServer server, UUID id, String nombre) {
        EventoState s = EventoState.get(server);
        s.eliminados.remove(id);
        s.vidas.put(id, vidasMax());
        s.corazones.put(id, 0);
        s.setDirty();
        server.getPlayerList().getBans().remove(new com.mojang.authlib.GameProfile(id, nombre));
        ServerPlayer p = server.getPlayerList().getPlayer(id);
        if (p != null && p.isSpectator()) p.setGameMode(GameType.SURVIVAL);
    }

    // ------------------------------------------------------------------ utilidades

    static void titulo(ServerPlayer p, String t, String sub, int stay) {
        p.connection.send(new ClientboundSetTitlesAnimationPacket(10, stay, 15));
        p.connection.send(new ClientboundSetTitleTextPacket(Component.literal(t)));
        p.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal(sub)));
    }

}
