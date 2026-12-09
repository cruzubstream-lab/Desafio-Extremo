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

    /** Las vidas doradas son las del sistema de vidas del menu G (Lives). */
    public static int vidasMax() {
        return com.hyrostudio.hyromenus.Lives.initial();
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
        s.globalId = "";
        s.proximaGlobalEn = ahora() + 5 * 60_000L;
        s.setDirty();
        DifficultyManager.iniciarDia(server);
        // PvP aleatorio ajustado a sesiones de 6 h (usa el PvP automatico del menu G)
        com.hyrostudio.hyromenus.MenuConfig.setNumber("pvp_on_min", EventoConfig.num("pvp_min_activo", 5));
        com.hyrostudio.hyromenus.MenuConfig.setNumber("pvp_on_max", EventoConfig.num("pvp_max_activo", 18));
        com.hyrostudio.hyromenus.MenuConfig.setNumber("pvp_off_min", EventoConfig.num("pvp_min_apagado", 15));
        com.hyrostudio.hyromenus.MenuConfig.setNumber("pvp_off_max", EventoConfig.num("pvp_max_apagado", 40));
        com.hyrostudio.hyromenus.Pvp.iniciarEvento(server, true);
        Bloqueos.actualizar(server);
        JsonObject info = EventoConfig.dia(dia);
        String titulo = info.has("titulo") ? info.get("titulo").getAsString() : "";
        String sub = info.has("subtitulo") ? info.get("subtitulo").getAsString() : titulo;
        String mensaje = info.has("mensaje") ? info.get("mensaje").getAsString() : "";
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            titulo(p, "§6§lDÍA " + dia, "§e" + sub, 100);
            p.playNotifySound(dia == 1 ? SoundEvents.UI_TOAST_CHALLENGE_COMPLETE : SoundEvents.RAID_HORN.value(), SoundSource.MASTER, 1F, 1F);
        }
        server.getPlayerList().broadcastSystemMessage(Component.literal("§6§l━━ DÍA " + dia + " · " + titulo + " ━━"
                + (mensaje.isEmpty() ? "" : "\n§f" + mensaje)), false);
        EventoSync.todos(server);
    }

    public static void desactivarDia(MinecraftServer server) {
        EventoState s = EventoState.get(server);
        int dia = s.diaActual;
        s.diaActual = 0;
        s.globalId = "";
        s.globalProgreso.clear();
        s.globalCompletada.clear();
        s.setDirty();
        quitarBarra();
        DifficultyManager.pararDia(server);
        com.hyrostudio.hyromenus.Pvp.iniciarEvento(server, false);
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
            tickGlobal(server, s);
        }
        if (server.getTickCount() % 40 == 0) EventoSync.todos(server);
    }

    // ------------------------------------------------------------------ PvP (lo maneja Pvp del menu G)

    public static void forzarPvp(MinecraftServer server, boolean on) {
        com.hyrostudio.hyromenus.Pvp.set(server, on, true);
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
        // mision por etiqueta (la pone otro mod, p. ej. "dragon_nivel3" al evolucionar el dragon a nivel 3)
        if ("etiqueta".equals(ServerLogic.str(g, "type", ""))) {
            String tag = ServerLogic.str(g, "target", "");
            for (ServerPlayer p : server.getPlayerList().getPlayers())
                if (p.getTags().contains(tag) && !s.globalCompletada.contains(p.getUUID())) sumar(p, "etiqueta", t -> true, 1);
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
        Component tarea = tarea(g).withStyle(net.minecraft.ChatFormatting.YELLOW);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 70, 15));
            p.connection.send(new ClientboundSetTitleTextPacket(Component.literal("§c§lNUEVA MISIÓN GLOBAL")));
            p.connection.send(new ClientboundSetSubtitleTextPacket(tarea));
            p.playNotifySound(SoundEvents.RAID_HORN.value(), SoundSource.MASTER, 0.8F, 1F);
        }
        server.getPlayerList().broadcastSystemMessage(Component.literal("§c§lNueva misión global: §f" + nombre + "\n")
                .append(tarea).append(Component.literal("  §7(" + ServerLogic.num(g, "minutos", 20) + " min)\n§aRecompensa: §f"))
                .append(premios(g)).append(Component.literal((g.has("corazon") && g.get("corazon").getAsBoolean() ? " §a+1 ❤" : "")
                        + "\n§cCastigo: §f-1 ❤ si no la completas")), false);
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

    private static final java.util.Map<String, String> TAGS = java.util.Map.of(
            "logs", "troncos", "wool", "lana", "planks", "tablones", "diamond_ores", "menas de diamante",
            "lapis_ores", "menas de lapislázuli", "redstone_ores", "menas de redstone", "iron_ores", "menas de hierro",
            "coal_ores", "menas de carbón", "gold_ores", "menas de oro", "copper_ores", "menas de cobre");

    /** Texto de la tarea. Los nombres van como traducibles: cada jugador los ve en su idioma (español). */
    static net.minecraft.network.chat.MutableComponent tarea(JsonObject g) {
        if (g.has("texto")) return Component.literal(g.get("texto").getAsString());
        String tipo = ServerLogic.str(g, "type", "");
        String verbo = switch (tipo) {
            case "kill" -> "Mata";
            case "mine" -> "Mina";
            case "craft" -> "Craftea";
            case "collect" -> "Entrega al guía";
            default -> tipo;
        };
        String obj = ServerLogic.str(g, "target", "");
        return Component.literal(verbo + " " + ServerLogic.num(g, "amount", 1) + " ")
                .append(obj.equals("*") ? Component.literal("mobs") : nombreObjetivo(obj));
    }

    static String textoTarea(JsonObject g) {
        return tarea(g).getString();
    }

    static Component nombreObjetivo(String id) {
        if (id.startsWith("#")) {
            String path = id.substring(id.indexOf(':') + 1);
            return Component.literal(TAGS.getOrDefault(path, path.replace('_', ' ')));
        }
        ResourceLocation rl = ResourceLocation.tryParse(id);
        if (rl == null) return Component.literal(id);
        var items = net.minecraft.core.registries.BuiltInRegistries.ITEM;
        if (items.containsKey(rl)) return new ItemStack(items.get(rl)).getHoverName();
        var ents = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE;
        if (ents.containsKey(rl)) return ents.get(rl).getDescription();
        var blocks = net.minecraft.core.registries.BuiltInRegistries.BLOCK;
        if (blocks.containsKey(rl)) return blocks.get(rl).getName();
        return Component.literal(rl.getPath().replace('_', ' '));
    }

    static net.minecraft.network.chat.MutableComponent premios(JsonObject g) {
        net.minecraft.network.chat.MutableComponent out = Component.empty();
        boolean primero = true;
        if (g.has("rewards")) {
            for (JsonElement el : g.getAsJsonArray("rewards")) {
                String xp = ServerLogic.textoPremio(el.getAsJsonObject());
                if (xp != null) {
                    if (!primero) out.append(", ");
                    out.append(xp);
                    primero = false;
                    continue;
                }
                ItemStack st = ServerLogic.stackOf(el.getAsJsonObject());
                if (st.isEmpty()) continue;
                if (!primero) out.append(", ");
                out.append(st.getCount() + "x ").append(st.getHoverName());
                primero = false;
            }
        }
        return primero ? Component.literal("-") : out;
    }

    static String textoPremios(JsonObject g) {
        return premios(g).getString();
    }

    private static void actualizarBarra(MinecraftServer server, EventoState s, JsonObject g) {
        if (true) return; // la tarjeta del HUD ya muestra la mision, el tiempo y el progreso de cada jugador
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
        if (g.has("rewards")) for (JsonElement el : g.getAsJsonArray("rewards")) ServerLogic.darPremio(p, el.getAsJsonObject());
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
            p.sendSystemMessage(Component.literal("§6[Guía] §fMisión actual: ").append(tarea(g).withStyle(net.minecraft.ChatFormatting.YELLOW)));
            return;
        }
        String t = ServerLogic.str(g, "target", "*");
        int cant = Math.max(1, ServerLogic.num(g, "amount", 1));
        int ya = s.globalProgreso.getOrDefault(p.getUUID(), 0);
        int tiene = ServerLogic.countMatching(p, st -> ServerLogic.matchItem(t, st));
        int dar = Math.min(tiene, cant - ya);
        if (dar <= 0) {
            p.sendSystemMessage(Component.literal("§6[Guía] §fTráeme §e" + (cant - ya) + " ").append(nombreObjetivo(t)).append("§f."));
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

    /** Al morir se recuperan los corazones perdidos por misiones globales (la vida dorada la quita Lives). */
    private static void onMuerte(ServerPlayer p) {
        EventoState s = EventoState.get(p.server);
        if (p.isCreative() || p.isSpectator()) return;
        if (s.corazones(p.getUUID()) != 0) {
            s.corazones.put(p.getUUID(), 0);
            s.setDirty();
        }
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.isEndConquered()) return;
        if (!com.hyrostudio.hyromenus.Lives.enabled() || com.hyrostudio.hyromenus.Lives.get(p) > 0 || p.hasPermissions(2)) return;
        // sin vidas doradas: 5 segundos de espectador y despues baneo
        p.setGameMode(GameType.SPECTATOR);
        titulo(p, "§4§lFIN DEL CAMINO", "§7Tu aventura ha llegado a su fin", 100);
        BANEOS.put(p.getUUID(), p.server.getTickCount() + 100);
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        EventoState s = EventoState.get(p.server);
        var vs = com.hyrostudio.hyromenus.VidasState.get(p.server);
        if (!vs.reinicio.containsKey(p.getUUID())) {
            // primera vez con el guardado nuevo: se respetan las vidas que ya tenia (no se rellenan)
            vs.reinicio.put(p.getUUID(), s.reinicio);
            vs.setDirty();
        } else if (vs.reinicio.get(p.getUUID()) != s.reinicio) {   // el evento se reinicio: vidas llenas (una sola vez)
            vs.reinicio.put(p.getUUID(), s.reinicio);
            vs.setDirty();
            if (!p.hasPermissions(2) || !p.isCreative()) {
                com.hyrostudio.hyromenus.Lives.set(p, com.hyrostudio.hyromenus.Lives.initial());
                if (p.isSpectator() && !p.hasPermissions(2)) p.setGameMode(GameType.SURVIVAL);
            }
        }
        if (s.eliminados.remove(p.getUUID())) {      // revivido por el staff mientras estaba baneado
            s.setDirty();
            com.hyrostudio.hyromenus.Lives.set(p, Math.max(1, com.hyrostudio.hyromenus.Lives.get(p)));
            if (p.isSpectator()) p.setGameMode(GameType.SURVIVAL);
        }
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

    /** Deja el evento como nuevo: sin dias activados, sin globales hechas, vidas llenas y corazones normales. */
    public static void reiniciar(MinecraftServer server) {
        desactivarDia(server);
        EventoState s = EventoState.get(server);
        s.diaActual = 0;
        s.diasActivados.clear();
        s.globalesHechas.clear();
        s.globalId = "";
        s.globalProgreso.clear();
        s.globalCompletada.clear();
        s.corazones.clear();
        s.eliminados.clear();
        s.reinicio++;
        s.setDirty();
        var vs = com.hyrostudio.hyromenus.VidasState.get(server);
        vs.vidas.clear();          // los desconectados vuelven a tener las vidas iniciales
        vs.setDirty();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            vs.reinicio.put(p.getUUID(), s.reinicio);
            com.hyrostudio.hyromenus.Lives.set(p, com.hyrostudio.hyromenus.Lives.initial());
            if (p.isSpectator() && !p.hasPermissions(2)) p.setGameMode(GameType.SURVIVAL);
        }
        Bloqueos.actualizar(server);
        EventoSync.todos(server);
    }

    // ------------------------------------------------------------------ salir en combate = muerte

    /** Jugadores en combate: hasta cuando (ms). Pegar o recibir un golpe de otro jugador da 10 s de combate. */
    private static final Map<UUID, Long> COMBATE = new HashMap<>();
    private static final long COMBATE_MS = 10_000L;

    /** Pone a un jugador en combate (lo usa el staff con /evento combate y la prueba automatica). */
    public static void marcarCombate(ServerPlayer p, int segundos) {
        COMBATE.put(p.getUUID(), ahora() + segundos * 1000L);
    }

    public static boolean enCombate(ServerPlayer p) {
        Long hasta = COMBATE.get(p.getUUID());
        return hasta != null && hasta > ahora();
    }

    @SubscribeEvent
    public static void onGolpeCombate(net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer victima) || e.getNewDamage() <= 0) return;
        if (!(e.getSource().getEntity() instanceof ServerPlayer atacante) || atacante == victima) return;
        long hasta = ahora() + COMBATE_MS;
        for (ServerPlayer p : new ServerPlayer[]{victima, atacante}) {
            if (p.isCreative() || p.isSpectator()) continue;
            if (!enCombate(p)) p.displayClientMessage(Component.literal("§c⚔ ¡En combate! §7Si te desconectas ahora, mueres."), false);
            COMBATE.put(p.getUUID(), hasta);
        }
    }

    /** Cuenta atras en la barra de accion. */
    @SubscribeEvent
    public static void onTickCombate(net.neoforged.neoforge.event.tick.PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 10 != 0) return;
        Long hasta = COMBATE.get(p.getUUID());
        if (hasta == null) return;
        long falta = hasta - ahora();
        if (falta <= 0) {
            COMBATE.remove(p.getUUID());
            p.displayClientMessage(Component.literal("§a✔ Fuera de combate"), true);
        } else {
            p.displayClientMessage(Component.literal("§c⚔ En combate: §f" + ((falta + 999) / 1000) + " s §7— no te desconectes"), true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onSalir(PlayerEvent.PlayerLoggedOutEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        boolean combate = enCombate(p);
        COMBATE.remove(p.getUUID());
        MinecraftServer server = p.server;
        if (!combate || !server.isRunning()) return;     // cierre del servidor: no cuenta
        if (p.isCreative() || p.isSpectator() || !p.isAlive() || BANEOS.containsKey(p.getUUID())) return;
        String nombre = p.getGameProfile().getName();
        // muerte de verdad: suelta sus cosas y Lives le quita 1 vida dorada
        p.hurt(p.damageSources().fellOutOfWorld(), Float.MAX_VALUE);
        if (p.isAlive()) p.kill();
        server.getPlayerList().broadcastSystemMessage(Component.literal("§4§l☠ " + nombre
                + " §cse desconectó en combate y murió §7(pierde 1 vida dorada)"), false);
    }

    /** Revivir: vuelve a jugar (desbaneado, en survival) con 1 sola vida dorada. */
    public static void revivir(MinecraftServer server, UUID id, String nombre) {
        revivir(server, id, nombre, null);
    }

    /** {@code por}: jugador que regaló su vida (null = el staff). */
    public static void revivir(MinecraftServer server, UUID id, String nombre, String por) {
        EventoState s = EventoState.get(server);
        s.corazones.put(id, 0);
        server.getPlayerList().getBans().remove(new com.mojang.authlib.GameProfile(id, nombre));
        var vs = com.hyrostudio.hyromenus.VidasState.get(server);
        vs.vidas.put(id, 1);
        vs.setDirty();
        ServerPlayer p = server.getPlayerList().getPlayer(id);
        if (p != null) {
            com.hyrostudio.hyromenus.Lives.set(p, 1);
            if (p.isSpectator()) p.setGameMode(GameType.SURVIVAL);
            p.sendSystemMessage(Component.literal("§6✦ " + (por == null ? "El staff te ha revivido" : por + " te dio una de sus vidas doradas")
                    + ". §7Vuelves con §61 vida dorada§7: ¡no la pierdas!"));
            s.eliminados.remove(id);
        } else {
            s.eliminados.add(id);   // al entrar: survival y 1 vida
        }
        s.setDirty();
        server.getPlayerList().broadcastSystemMessage(Component.literal("§6✦ " + nombre + " ha sido revivido"
                + (por == null ? "" : " por " + por + " §7(le regaló 1 vida dorada)") + " §7— vuelve con 1 vida dorada"), false);
    }


    // ------------------------------------------------------------------ utilidades

    static void titulo(ServerPlayer p, String t, String sub, int stay) {
        p.connection.send(new ClientboundSetTitlesAnimationPacket(10, stay, 15));
        p.connection.send(new ClientboundSetTitleTextPacket(Component.literal(t)));
        p.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal(sub)));
    }

}
