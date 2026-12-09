package com.hyrostudio.hyromenus.difficulty;

import com.google.gson.JsonObject;
import com.hyrostudio.hyromenus.HyroMenus;
import com.hyrostudio.hyromenus.ServerLogic;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.monster.ElderGuardian;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.entity.player.PlayerXpEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Cambios de dificultad: programador automatico (max N por dia real) + aplicacion de todos los efectos.
 * Comandos (solo OP): /cambios auto on|off, /cambios siguiente, /cambios activar <n>, /cambios quitar <n>,
 * /cambios reset, /cambios estado
 */
@EventBusSubscriber(modid = HyroMenus.MODID)
public final class DifficultyManager {
    private DifficultyManager() {}

    private static final RandomSource RNG = RandomSource.create();
    private static Effects effects = new Effects();
    private static boolean regenForced = false;
    private static boolean nightForced = false;
    private static final List<Runnable> PENDING = new ArrayList<>();

    private static final ResourceLocation MOD_HEALTH = rl("mob_health");
    private static final ResourceLocation MOD_SPEED = rl("mob_speed");
    private static final ResourceLocation MOD_FOLLOW = rl("mob_follow");
    private static final ResourceLocation MOD_HEARTS = rl("player_hearts");
    private static final ResourceLocation MOD_ARMOR = rl("player_armor");
    private static final String CLONE_TAG = "hyromenus_clone";

    private static ResourceLocation rl(String path) {
        return ResourceLocation.fromNamespaceAndPath(HyroMenus.MODID, path);
    }

    public static Effects effects() { return effects; }

    // ================================================================== ciclo de vida

    @SubscribeEvent
    public static void onServerStarting(ServerStartingEvent event) {
        DifficultyConfig.load();
        regenForced = false;
        nightForced = false;
        PENDING.clear();
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        MinecraftServer server = event.getServer();
        DifficultyState state = DifficultyState.get(server);
        // Al encender el servidor se programa desde cero (evita que salgan varios de golpe)
        if (state.auto) schedule(state);
        recompute(server);
    }

    /** Recalcula los efectos sumados y los aplica a todo lo que ya esta cargado. */
    public static void recompute(MinecraftServer server) {
        DifficultyState state = DifficultyState.get(server);
        effects = Effects.compute(state.active);

        if (effects.noRegen) {
            server.getGameRules().getRule(GameRules.RULE_NATURAL_REGENERATION).set(false, server);
            regenForced = true;
        } else if (regenForced) {
            server.getGameRules().getRule(GameRules.RULE_NATURAL_REGENERATION).set(true, server);
            regenForced = false;
        }
        if (effects.eternalNight) {
            server.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, server);
            server.overworld().setDayTime(18000L);
            nightForced = true;
        } else if (nightForced) {
            server.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(true, server);
            nightForced = false;
        }

        for (ServerLevel level : server.getAllLevels()) {
            for (Entity e : level.getAllEntities()) {
                if (e instanceof Mob mob && isAffectedMob(mob)) applyMob(mob, false);
            }
        }
        for (ServerPlayer p : server.getPlayerList().getPlayers()) applyPlayerAttributes(p);
    }

    // ================================================================== programador automatico

    /** Lo llama el calendario: al activar un dia empiezan los 10 cambios automaticos de ese dia. */
    public static void iniciarDia(MinecraftServer server) {
        DifficultyState state = DifficultyState.get(server);
        state.auto = true;
        state.day = today();
        state.today = 0;
        schedule(state);
        state.setDirty();
        ServerLogic.syncAll(server);
    }

    public static void pararDia(MinecraftServer server) {
        DifficultyState state = DifficultyState.get(server);
        state.auto = false;
        state.setDirty();
        ServerLogic.syncAll(server);
    }

    private static void schedule(DifficultyState state) {
        int min = DifficultyConfig.minMinutes, max = DifficultyConfig.maxMinutes;
        int minutes = min + (max > min ? RNG.nextInt(max - min + 1) : 0);
        state.nextAt = System.currentTimeMillis() + minutes * 60_000L;
        state.setDirty();
    }

    private static String today() {
        ZoneId zone;
        try { zone = ZoneId.of(DifficultyConfig.timezone); } catch (Exception e) { zone = ZoneId.systemDefault(); }
        return LocalDate.now(zone).toString();
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (!PENDING.isEmpty()) {
            List<Runnable> copy = new ArrayList<>(PENDING);
            PENDING.clear();
            copy.forEach(Runnable::run);
        }
        if (server.getTickCount() % 20 != 0) return;

        if (effects.eternalNight) {
            ServerLevel ow = server.overworld();
            long t = ow.getDayTime() % 24000L;
            if (t < 13000L || t > 23000L) ow.setDayTime(ow.getDayTime() - t + 18000L);
        }

        DifficultyState state = DifficultyState.get(server);
        if (!state.auto) return;
        String day = today();
        if (!day.equals(state.day)) {
            state.day = day;
            state.today = 0;
            state.setDirty();
        }
        if (state.nextAt <= 0) { schedule(state); return; }
        long now = System.currentTimeMillis();
        if (now < state.nextAt) return;

        if (state.today >= DifficultyConfig.maxPerDay) {
            state.nextAt = now + 10 * 60_000L; // ya salieron los del dia; se revisa de nuevo mas tarde
            state.setDirty();
            return;
        }
        Integer next = pickNext(state);
        if (next == null) {
            state.auto = false;
            state.setDirty();
            server.getPlayerList().broadcastSystemMessage(Component.literal(
                    "§4§l☠ ¡Ya están activos TODOS los cambios de dificultad! ☠"), false);
            return;
        }
        activate(server, next, true);
        schedule(state);
    }

    private static Integer pickNext(DifficultyState state) {
        // alternados: 1º malo, 2º bueno, 3º malo... (5 malos y 5 buenos al dia)
        boolean quiereBueno = state.today % 2 == 1;
        List<Integer> remaining = new ArrayList<>(), otros = new ArrayList<>();
        for (JsonObject c : DifficultyConfig.CHANGES) {
            int n = c.get("n").getAsInt();
            if (state.active.contains(n)) continue;
            (DifficultyConfig.esBueno(c) == quiereBueno ? remaining : otros).add(n);
        }
        if (remaining.isEmpty()) remaining = otros;
        if (remaining.isEmpty()) return null;
        return DifficultyConfig.randomOrder ? remaining.get(RNG.nextInt(remaining.size())) : remaining.get(0);
    }

    public static boolean activate(MinecraftServer server, int n, boolean countToday) {
        JsonObject change = DifficultyConfig.byNumber(n);
        DifficultyState state = DifficultyState.get(server);
        if (change == null || state.active.contains(n)) return false;
        state.active.add(n);
        String day = today();
        if (!day.equals(state.day)) { state.day = day; state.today = 0; }
        if (countToday) state.today++;
        state.setDirty();
        recompute(server);
        announce(server, change, state);
        ServerLogic.syncAll(server);
        return true;
    }

    private static void announce(MinecraftServer server, JsonObject change, DifficultyState state) {
        String name = change.get("name").getAsString();
        String desc = change.has("description") ? change.get("description").getAsString() : "";
        if (DifficultyConfig.esBueno(change)) {
            server.getPlayerList().broadcastSystemMessage(Component.literal(
                    "§8§m                                        §r\n"
                            + "§a§l✦ NUEVO CAMBIO BUENO ✦\n"
                            + "§2§l" + name + "\n"
                            + "§7" + desc + "\n"
                            + "§8§m                                        "), false);
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 60, 20));
                p.connection.send(new ClientboundSetTitleTextPacket(Component.literal("§a" + name)));
                p.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal("§7" + desc)));
                p.playNotifySound(SoundEvents.PLAYER_LEVELUP, SoundSource.MASTER, 0.8F, 1.2F);
            }
            return;
        }
        server.getPlayerList().broadcastSystemMessage(Component.literal(
                "§8§m                                        §r\n"
                        + "§4§l⚠ NUEVO CAMBIO DE DIFICULTAD ⚠\n"
                        + "§c§l" + name + "\n"
                        + "§7" + desc + "\n"
                        + "§8§m                                        "), false);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 60, 20));
            p.connection.send(new ClientboundSetTitleTextPacket(Component.literal("§4⚠ " + name + " ⚠")));
            p.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal("§7" + desc)));
            p.playNotifySound(SoundEvents.WITHER_SPAWN, SoundSource.MASTER, 0.6F, 0.8F);
        }
    }

    // ================================================================== mobs

    private static boolean isAffectedMob(Mob mob) {
        if (!(mob instanceof Enemy)) return false;
        if (DifficultyConfig.vanillaMobsOnly
                && !"minecraft".equals(BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).getNamespace())) return false;
        return true;
    }

    private static void setModifier(LivingEntity e, Holder<Attribute> attr, ResourceLocation id, double amount,
                                    AttributeModifier.Operation op) {
        AttributeInstance inst = e.getAttribute(attr);
        if (inst == null) return;
        inst.removeModifier(id);
        if (amount != 0) inst.addTransientModifier(new AttributeModifier(id, amount, op));
    }

    private static Holder<MobEffect> effect(String id) {
        ResourceLocation loc = ResourceLocation.tryParse(id);
        if (loc == null) return null;
        return BuiltInRegistries.MOB_EFFECT.getHolder(ResourceKey.create(Registries.MOB_EFFECT, loc)).orElse(null);
    }

    private static void applyMob(Mob mob, boolean fresh) {
        Effects fx = effects;
        setModifier(mob, Attributes.MAX_HEALTH, MOD_HEALTH, Math.max(-0.7, fx.mobHealth), AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        setModifier(mob, Attributes.MOVEMENT_SPEED, MOD_SPEED, Math.max(-0.5, fx.mobSpeed), AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        setModifier(mob, Attributes.FOLLOW_RANGE, MOD_FOLLOW, fx.mobFollow, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        if (fresh) mob.setHealth(mob.getMaxHealth());
        for (Map.Entry<String, Integer> en : fx.mobEffects.entrySet()) {
            Holder<MobEffect> h = effect(en.getKey());
            if (h != null) mob.addEffect(new MobEffectInstance(h, MobEffectInstance.INFINITE_DURATION, en.getValue(), false, false));
        }
        if (fx.mobsFireproof) {
            mob.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, MobEffectInstance.INFINITE_DURATION, 0, false, false));
        }
        com.hyrostudio.hyromenus.mobs.Mutaciones.aplicar(mob, fx.mutaciones, fresh);
    }

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()) return;
        Entity entity = event.getEntity();
        if (entity instanceof ServerPlayer player) {
            applyPlayerAttributes(player);
            return;
        }
        if (!(entity instanceof Mob mob) || !isAffectedMob(mob)) return;
        applyMob(mob, !event.loadedFromDisk());

        // Hordas: probabilidad de que aparezca un monstruo extra
        if (!event.loadedFromDisk() && effects.extraSpawn > 0 && mob instanceof Monster
                && !(mob instanceof WitherBoss) && !(mob instanceof Warden) && !(mob instanceof ElderGuardian)
                && !mob.getTags().contains(CLONE_TAG) && !mob.hasCustomName()
                && RNG.nextDouble() < Math.min(0.9, effects.extraSpawn)
                && event.getLevel() instanceof ServerLevel level && PENDING.size() < 64) {
            EntityType<?> type = mob.getType();
            Vec3 pos = mob.position();
            PENDING.add(() -> {
                Entity clone = type.create(level);
                if (clone == null) return;
                clone.addTag(CLONE_TAG);
                clone.moveTo(pos.x + RNG.nextDouble() - 0.5, pos.y, pos.z + RNG.nextDouble() - 0.5, RNG.nextFloat() * 360F, 0F);
                level.addFreshEntity(clone);
            });
        }
    }

    // ================================================================== jugadores

    private static boolean exempt(ServerPlayer p) {
        return p.isCreative() || p.isSpectator();
    }

    private static void applyPlayerAttributes(ServerPlayer p) {
        Effects fx = effects;
        double minHp = DifficultyConfig.minHearts * 2.0;
        double heartsHp = Math.max(fx.playerHearts * 2.0, minHp - 20.0);
        setModifier(p, Attributes.MAX_HEALTH, MOD_HEARTS, Math.min(10.0, heartsHp), AttributeModifier.Operation.ADD_VALUE);
        setModifier(p, Attributes.ARMOR, MOD_ARMOR, Math.max(-0.9, Math.min(1.0, fx.armor)), AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || exempt(p) || !p.isAlive()) return;
        Effects fx = effects;
        int tick = p.tickCount;

        if (fx.hungerDrain > 0) p.causeFoodExhaustion((float) (fx.hungerDrain / 20.0));
        if (tick % 20 != 0) return;

        applyPlayerAttributes(p);
        for (Map.Entry<String, Integer> en : fx.playerEffects.entrySet()) {
            Holder<MobEffect> h = effect(en.getKey());
            if (h != null) p.addEffect(new MobEffectInstance(h, 260, en.getValue(), true, false, true));
        }

        if (fx.noSleep && p.isSleeping()) {
            p.stopSleepInBed(true, true);
            p.displayClientMessage(Component.literal("§cLos espíritus no te dejan dormir..."), true);
        }

        if (fx.waterDamage > 0 && tick % 40 == 0 && p.isInWater()) {
            p.hurt(p.damageSources().magic(), (float) fx.waterDamage);
        }

        Level level = p.level();
        if (fx.sunBurn && level.dimension() == Level.OVERWORLD && level.isDay() && !level.isRaining()
                && p.getItemBySlot(EquipmentSlot.HEAD).isEmpty() && !p.isInWaterOrRain()
                && level.canSeeSky(BlockPos.containing(p.getX(), p.getEyeY(), p.getZ()))) {
            p.igniteForSeconds(4F);
        }

        if (fx.curse > 0 && RNG.nextDouble() < fx.curse / 60.0) {
            switch (RNG.nextInt(4)) {
                case 0 -> p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 120, 0));
                case 1 -> p.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 200, 0));
                case 2 -> p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 200, 0));
                default -> p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 120, 1));
            }
            p.displayClientMessage(Component.literal("§5Una maldición del Tengu cae sobre ti..."), true);
        }

        if (fx.lightning > 0 && level instanceof ServerLevel sl && level.dimension() == Level.OVERWORLD
                && RNG.nextDouble() < fx.lightning / 60.0) {
            BlockPos around = p.blockPosition().offset(RNG.nextInt(17) - 8, 0, RNG.nextInt(17) - 8);
            BlockPos top = sl.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, around);
            LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(sl);
            if (bolt != null) {
                bolt.moveTo(Vec3.atBottomCenterOf(top));
                sl.addFreshEntity(bolt);
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || exempt(p)) return;
        Effects fx = effects;
        DamageSource src = event.getSource();
        double mult = 1.0 + Math.max(-0.7, fx.playerDamage);
        if (src.is(DamageTypeTags.IS_FALL)) mult *= 1.0 + Math.max(-0.9, fx.fallDamage);
        if (src.is(DamageTypeTags.IS_FIRE)) mult *= 1.0 + Math.max(-0.9, fx.fireDamage);

        Entity attacker = src.getEntity();
        if (attacker instanceof Mob mob && isAffectedMob(mob)) {
            mult *= 1.0 + Math.max(-0.7, fx.mobDamage);
            if (fx.spiderPoison && attacker instanceof Spider) p.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 0));
            if (fx.zombieHunger && attacker instanceof Zombie) p.addEffect(new MobEffectInstance(MobEffects.HUNGER, 200, 1));
            if (fx.skeletonWither && attacker instanceof AbstractSkeleton && src.getDirectEntity() instanceof AbstractArrow) {
                p.addEffect(new MobEffectInstance(MobEffects.WITHER, 100, 0));
            }
            if (fx.mobFire && src.getDirectEntity() == attacker) p.igniteForSeconds(3F);
        }
        event.setAmount((float) (event.getAmount() * mult));
    }

    @SubscribeEvent
    public static void onKnockback(LivingKnockBackEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && !exempt(p) && effects.knockback > 0) {
            event.setStrength((float) (event.getStrength() * (1.0 + effects.knockback)));
        }
    }

    @SubscribeEvent
    public static void onXp(PlayerXpEvent.XpChange event) {
        if (effects.xp >= 0 || event.getAmount() <= 0) return;
        double scaled = event.getAmount() * Math.max(0.0, 1.0 + effects.xp);
        int whole = (int) Math.floor(scaled);
        if (RNG.nextDouble() < scaled - whole) whole++;
        event.setAmount(whole);
    }

    @SubscribeEvent
    public static void onEat(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || exempt(p) || effects.foodPoison <= 0) return;
        ItemStack used = event.getItem();
        if (used.get(DataComponents.FOOD) != null && RNG.nextDouble() < effects.foodPoison) {
            p.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 0));
            p.addEffect(new MobEffectInstance(MobEffects.HUNGER, 300, 1));
            p.displayClientMessage(Component.literal("§2La comida estaba maldita..."), true);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (event.getPlayer() instanceof ServerPlayer p && !exempt(p) && effects.toolWear >= 1) {
            ItemStack tool = p.getMainHandItem();
            if (tool.isDamageableItem()) tool.hurtAndBreak((int) effects.toolWear, p, EquipmentSlot.MAINHAND);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onDrops(BlockDropsEvent event) {
        if (!(event.getBreaker() instanceof ServerPlayer p) || exempt(p)) return;
        double chance = effects.dropLoss;
        if (event.getState().is(Tags.Blocks.ORES)) chance += effects.oreLoss;
        if (chance > 0 && RNG.nextDouble() < Math.min(0.95, chance)) {
            event.getDrops().clear();
            p.displayClientMessage(Component.literal("§8El bloque se deshizo en polvo..."), true);
        }
    }

    // ================================================================== comandos /cambios

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("cambios")
                .requires(s -> s.hasPermission(2))
                .then(Commands.literal("auto")
                        .then(Commands.literal("on").executes(c -> setAuto(c.getSource(), true)))
                        .then(Commands.literal("off").executes(c -> setAuto(c.getSource(), false))))
                .then(Commands.literal("siguiente").executes(c -> {
                    MinecraftServer server = c.getSource().getServer();
                    Integer next = pickNext(DifficultyState.get(server));
                    if (next == null) { c.getSource().sendFailure(Component.literal("Ya están todos activos.")); return 0; }
                    activate(server, next, true);
                    DifficultyState state = DifficultyState.get(server);
                    if (state.auto) schedule(state);
                    return 1;
                }))
                .then(Commands.literal("activar").then(Commands.argument("numero", IntegerArgumentType.integer(1)).executes(c -> {
                    int n = IntegerArgumentType.getInteger(c, "numero");
                    if (!activate(c.getSource().getServer(), n, true)) {
                        c.getSource().sendFailure(Component.literal("No existe o ya está activo el cambio #" + n));
                        return 0;
                    }
                    return 1;
                })))
                .then(Commands.literal("quitar").then(Commands.argument("numero", IntegerArgumentType.integer(1)).executes(c -> {
                    int n = IntegerArgumentType.getInteger(c, "numero");
                    MinecraftServer server = c.getSource().getServer();
                    DifficultyState state = DifficultyState.get(server);
                    if (!state.active.remove(Integer.valueOf(n))) {
                        c.getSource().sendFailure(Component.literal("El cambio #" + n + " no está activo."));
                        return 0;
                    }
                    state.setDirty();
                    recompute(server);
                    ServerLogic.syncAll(server);
                    c.getSource().sendSuccess(() -> Component.literal("§eCambio #" + n + " desactivado."), true);
                    return 1;
                })))
                .then(Commands.literal("reset").executes(c -> {
                    MinecraftServer server = c.getSource().getServer();
                    DifficultyState state = DifficultyState.get(server);
                    state.active.clear();
                    state.today = 0;
                    state.setDirty();
                    server.getGameRules().getRule(GameRules.RULE_NATURAL_REGENERATION).set(true, server);
                    server.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(true, server);
                    recompute(server);
                    ServerLogic.syncAll(server);
                    c.getSource().sendSuccess(() -> Component.literal("§eTodos los cambios de dificultad fueron quitados."), true);
                    return 1;
                }))
                .then(Commands.literal("estado").executes(c -> status(c.getSource()))));
    }

    private static int setAuto(CommandSourceStack src, boolean on) {
        MinecraftServer server = src.getServer();
        setAuto(server, on);
        DifficultyState state = DifficultyState.get(server);
        src.sendSuccess(() -> Component.literal(on
                ? "§aCambios automáticos ACTIVADOS. Próximo en " + minutesLeft(state) + " min."
                : "§cCambios automáticos DESACTIVADOS."), true);
        return 1;
    }

    /** También lo usa el botón de admin del menú G. */
    public static void setAuto(MinecraftServer server, boolean on) {
        DifficultyState state = DifficultyState.get(server);
        state.auto = on;
        if (on) schedule(state);
        state.setDirty();
        ServerLogic.syncAll(server);
    }

    private static long minutesLeft(DifficultyState state) {
        return Math.max(0, (state.nextAt - System.currentTimeMillis()) / 60_000L);
    }

    private static int status(CommandSourceStack src) {
        DifficultyState state = DifficultyState.get(src.getServer());
        String next = state.auto
                ? (state.today >= DifficultyConfig.maxPerDay ? "mañana (límite diario alcanzado)" : "en " + minutesLeft(state) + " min")
                : "—";
        src.sendSuccess(() -> Component.literal("§6§lCambios de dificultad\n"
                + "§7Activos: §f" + state.active.size() + "/" + DifficultyConfig.CHANGES.size() + "\n"
                + "§7Hoy: §f" + state.today + "/" + DifficultyConfig.maxPerDay + "\n"
                + "§7Automático: " + (state.auto ? "§aSÍ" : "§cNO") + "\n"
                + "§7Próximo: §f" + next).withStyle(ChatFormatting.RESET), false);
        return 1;
    }
}
