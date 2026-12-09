package com.hyrostudio.naves.dragon;

import com.hyrostudio.naves.NavesMod;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Arrays;
import java.util.UUID;

/** Registro de los dragones mascota, aparición alrededor de los jugadores y comandos /dragones. */
public final class Dragones {
    private Dragones() {}

    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, NavesMod.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(NavesMod.MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<DragonEntity>> DRAGON = ENTITIES.register("dragon",
            () -> EntityType.Builder.<DragonEntity>of(DragonEntity::new, MobCategory.CREATURE).sized(1.0F, 1.3F)
                    .clientTrackingRange(10).build("dragon"));

    public static final DeferredItem<Item> HUEVO = ITEMS.register("huevo_dragon",
            () -> new DeferredSpawnEggItem(DRAGON, 0xB82A1E, 0xF2C21A, new Item.Properties()));

    public static void registrar(IEventBus bus) {
        ENTITIES.register(bus);
        ITEMS.register(bus);
    }

    @EventBusSubscriber(modid = NavesMod.MODID, bus = EventBusSubscriber.Bus.MOD)
    public static final class ModBus {
        @SubscribeEvent
        public static void atributos(EntityAttributeCreationEvent e) {
            e.put(DRAGON.get(), DragonEntity.atributos().build());
        }
    }

    // ================================================================== utilidades
    public static DragonEntity buscar(MinecraftServer server, UUID dragon) {
        if (dragon == null) return null;
        for (ServerLevel l : server.getAllLevels()) {
            Entity e = l.getEntity(dragon);
            if (e instanceof DragonEntity d) return d;
        }
        return null;
    }

    public static DragonEntity deJugador(ServerPlayer p) {
        return buscar(p.server, DragonState.get(p.server).duenos.get(p.getUUID()));
    }

    /** Hace aparecer un dragón salvaje a 20-40 bloques del jugador. */
    public static DragonEntity soltarCerca(ServerPlayer p, TipoDragon tipo) {
        ServerLevel lvl = p.serverLevel();
        for (int intento = 0; intento < 12; intento++) {
            double ang = p.getRandom().nextDouble() * Math.PI * 2;
            int dist = 20 + p.getRandom().nextInt(21);
            int x = Mth.floor(p.getX() + Math.cos(ang) * dist), z = Mth.floor(p.getZ() + Math.sin(ang) * dist);
            BlockPos base = new BlockPos(x, 0, z);
            if (!lvl.isLoaded(base)) continue;
            int y = lvl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            BlockPos pos = new BlockPos(x, y, z);
            if (!lvl.getBlockState(pos.below()).getFluidState().isEmpty()) continue;
            DragonEntity d = DRAGON.get().create(lvl);
            if (d == null) return null;
            d.moveTo(x + 0.5, y, z + 0.5, p.getRandom().nextFloat() * 360F, 0);
            d.finalizeSpawn(lvl, lvl.getCurrentDifficultyAt(pos), MobSpawnType.EVENT, null);
            if (tipo != null) d.setTipo(tipo);
            lvl.addFreshEntity(d);
            return d;
        }
        return null;
    }

    // ================================================================== eventos del juego
    @EventBusSubscriber(modid = NavesMod.MODID)
    public static final class Juego {
        @SubscribeEvent
        public static void tick(ServerTickEvent.Post e) {
            MinecraftServer s = e.getServer();
            if (s.getTickCount() % (20 * 90) != 0) return;   // cada 90 segundos
            if (!DragonState.get(s).aparicion) return;
            ServerLevel ow = s.overworld();
            for (ServerPlayer p : ow.players()) {
                if (p.isSpectator()) continue;
                AABB caja = p.getBoundingBox().inflate(96, 64, 96);
                if (!ow.getEntitiesOfClass(DragonEntity.class, caja, d -> !d.isTame()).isEmpty()) continue;
                if (p.getRandom().nextFloat() < 0.6F) soltarCerca(p, null);
            }
        }

        @SubscribeEvent
        public static void muerte(LivingDeathEvent e) {
            if (e.getEntity().level().isClientSide) return;
            if (e.getSource().getEntity() instanceof DragonEntity d && d.isTame()) {
                d.ganarXp(e.getEntity() instanceof Enemy ? 6 : 3);
            } else if (e.getSource().getEntity() instanceof ServerPlayer p && e.getEntity() instanceof Enemy) {
                DragonEntity d = deJugador(p);
                if (d != null && d.level() == p.level() && d.distanceToSqr(p) < 24 * 24) d.ganarXp(2);
            }
        }

        @SubscribeEvent
        public static void comandos(RegisterCommandsEvent e) {
            var tipos = Arrays.stream(TipoDragon.values()).map(t -> t.id).toList();
            e.getDispatcher().register(Commands.literal("dragones").requires(s -> s.hasPermission(2))
                    .then(Commands.literal("soltar")
                            .executes(c -> soltar(c, null))
                            .then(Commands.argument("tipo", StringArgumentType.word())
                                    .suggests((c, b) -> SharedSuggestionProvider.suggest(tipos, b))
                                    .executes(c -> soltar(c, TipoDragon.porId(StringArgumentType.getString(c, "tipo"))))))
                    .then(Commands.literal("dar")
                            .then(Commands.argument("jugador", EntityArgument.player())
                                    .then(Commands.argument("tipo", StringArgumentType.word())
                                            .suggests((c, b) -> SharedSuggestionProvider.suggest(tipos, b))
                                            .executes(Dragones::dar))))
                    .then(Commands.literal("nivel")
                            .then(Commands.argument("jugador", EntityArgument.player())
                                    .then(Commands.argument("n", IntegerArgumentType.integer(1, TipoDragon.NIVEL_MAX))
                                            .executes(c -> {
                                                ServerPlayer p = EntityArgument.getPlayer(c, "jugador");
                                                DragonEntity d = deJugador(p);
                                                if (d == null) return error(c, "Ese jugador no tiene dragón cargado.");
                                                d.setNivel(IntegerArgumentType.getInteger(c, "n"));
                                                c.getSource().sendSuccess(() -> Component.literal("§aDragón de " + p.getGameProfile().getName() + " → nivel " + d.nivel()), true);
                                                return 1;
                                            }))))
                    .then(Commands.literal("info")
                            .then(Commands.argument("jugador", EntityArgument.player()).executes(c -> {
                                ServerPlayer p = EntityArgument.getPlayer(c, "jugador");
                                DragonEntity d = deJugador(p);
                                if (d == null) return error(c, DragonState.get(p.server).tieneDragon(p.getUUID())
                                        ? "Tiene dragón, pero no está cargado ahora mismo." : "No tiene dragón.");
                                c.getSource().sendSuccess(() -> Component.literal("§6" + d.nombre() + " §7(" + d.tipo().raza + ") nivel §f"
                                        + d.nivel() + " §7XP §f" + d.xp() + " §7hambre §f" + d.hambre() + " §7vida §f" + (int) d.getHealth()), false);
                                return 1;
                            })))
                    .then(Commands.literal("traer")
                            .then(Commands.argument("jugador", EntityArgument.player()).executes(c -> {
                                ServerPlayer p = EntityArgument.getPlayer(c, "jugador");
                                DragonEntity d = deJugador(p);
                                if (d == null) return error(c, "Ese jugador no tiene dragón cargado.");
                                d.ejectPassengers();
                                if (d.level() != p.level()) return error(c, "Su dragón está en otra dimensión.");
                                d.teleportTo(p.getX(), p.getY(), p.getZ());
                                c.getSource().sendSuccess(() -> Component.literal("§aDragón traído."), true);
                                return 1;
                            })))
                    .then(Commands.literal("quitar")
                            .then(Commands.argument("jugador", EntityArgument.player()).executes(c -> {
                                ServerPlayer p = EntityArgument.getPlayer(c, "jugador");
                                DragonEntity d = deJugador(p);
                                if (d != null) d.discard();
                                DragonState.get(p.server).quitar(p.getUUID());
                                p.removeTag("dragon_nivel3");
                                c.getSource().sendSuccess(() -> Component.literal("§e" + p.getGameProfile().getName() + " ya no tiene dragón (puede adoptar otro)."), true);
                                return 1;
                            })))
                    .then(Commands.literal("aparicion")
                            .then(Commands.literal("on").executes(c -> aparicion(c, true)))
                            .then(Commands.literal("off").executes(c -> aparicion(c, false)))));
        }
    }

    private static int error(CommandContext<CommandSourceStack> c, String m) {
        c.getSource().sendFailure(Component.literal(m));
        return 0;
    }

    private static int aparicion(CommandContext<CommandSourceStack> c, boolean on) {
        DragonState st = DragonState.get(c.getSource().getServer());
        st.aparicion = on;
        st.setDirty();
        c.getSource().sendSuccess(() -> Component.literal(on ? "§aLos dragones salvajes aparecen solos cerca de los jugadores."
                : "§eLos dragones salvajes ya no aparecen solos."), true);
        return 1;
    }

    private static int soltar(CommandContext<CommandSourceStack> c, TipoDragon tipo) {
        MinecraftServer s = c.getSource().getServer();
        int n = 0;
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            if (p.isSpectator() || DragonState.get(s).tieneDragon(p.getUUID())) continue;
            if (soltarCerca(p, tipo) != null) n++;
        }
        int total = n;
        c.getSource().sendSuccess(() -> Component.literal("§a" + total + " dragones salvajes soltados cerca de los jugadores sin dragón."), true);
        return total;
    }

    private static int dar(CommandContext<CommandSourceStack> c) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = EntityArgument.getPlayer(c, "jugador");
        TipoDragon t = TipoDragon.porId(StringArgumentType.getString(c, "tipo"));
        if (t == null) return error(c, "Tipo desconocido.");
        if (DragonState.get(p.server).tieneDragon(p.getUUID())) return error(c, "Ese jugador ya tiene dragón (usa /dragones quitar).");
        ServerLevel lvl = p.serverLevel();
        DragonEntity d = DRAGON.get().create(lvl);
        if (d == null) return 0;
        d.moveTo(p.getX() + 2, p.getY(), p.getZ(), p.getYRot(), 0);
        d.finalizeSpawn(lvl, lvl.getCurrentDifficultyAt(p.blockPosition()), MobSpawnType.COMMAND, null);
        d.setTipo(t);
        d.setNivel(1);
        lvl.addFreshEntity(d);
        d.adoptarPor(p);
        c.getSource().sendSuccess(() -> Component.literal("§a" + p.getGameProfile().getName() + " recibió un " + t.raza + "."), true);
        return 1;
    }
}
