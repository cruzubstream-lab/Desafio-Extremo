package com.hyrostudio.naves;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

/**
 * Nave espacial. Fases: parada -> cuenta atras -> despegue -> espacio -> descenso -> parada.
 * El viaje cambia la nave y a los pasajeros de dimension: Tierra -> espacio -> Venus (y al reves).
 */
public class NaveEntity extends Entity {
    public static final int PARADA = 0, CUENTA = 1, DESPEGUE = 2, ESPACIO = 3, DESCENSO = 4;
    public static final int T_CUENTA = 200, T_DESPEGUE = 180, T_ESPACIO = 520;
    public static final int DEST_TIERRA = 0, DEST_VENUS = 1;
    public static final int COSTE_VUELO = 25;

    private static final EntityDataAccessor<Integer> FUEL = SynchedEntityData.defineId(NaveEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> FASE = SynchedEntityData.defineId(NaveEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> TICK = SynchedEntityData.defineId(NaveEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DEST = SynchedEntityData.defineId(NaveEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> SUELO = SynchedEntityData.defineId(NaveEntity.class, EntityDataSerializers.FLOAT);

    public final Tipo tipo;
    private UUID dueno;
    private BlockPos casa;      // donde despego en la Tierra (vuelve ahi)
    private BlockPos posVenus;  // donde aterrizo en Venus la ultima vez
    private final List<UUID> pendientes = new ArrayList<>();
    private int ticksPendientes;
    private boolean trasladando;

    public NaveEntity(EntityType<?> type, Level level, Tipo tipo) {
        super(type, level);
        this.tipo = tipo;
        this.blocksBuilding = true;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        b.define(FUEL, 50);
        b.define(FASE, PARADA);
        b.define(TICK, 0);
        b.define(DEST, DEST_VENUS);
        b.define(SUELO, 0F);
    }

    // ------------------------------------------------------------------ datos

    public int fuel() { return entityData.get(FUEL); }
    public void setFuel(int f) { entityData.set(FUEL, Mth.clamp(f, 0, 100)); }
    public int fase() { return entityData.get(FASE); }
    public int ptick() { return entityData.get(TICK); }
    public int destino() { return entityData.get(DEST); }
    public float suelo() { return entityData.get(SUELO); }
    public boolean volando() { return fase() != PARADA; }
    public boolean trasladando() { return trasladando; }
    public void setDueno(UUID u) { dueno = u; }

    private void setFase(int f) {
        entityData.set(FASE, f);
        entityData.set(TICK, 0);
    }

    // ------------------------------------------------------------------ pasajeros

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return getPassengers().size() < tipo.asientos();
    }

    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale) {
        return tipo.asiento(getPassengers().indexOf(passenger));
    }

    @Override
    public Entity getControllingPassenger() {
        return null;
    }

    @Override
    public boolean isPickable() {
        return !isRemoved();
    }

    @Override
    public boolean canBeCollidedWith() {
        return fase() == PARADA;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(7.0);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double d) {
        return d < 384 * 384;
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        boolean client = level().isClientSide;
        if (volando()) return InteractionResult.PASS;

        if (stack.is(NavesMod.COMBUSTIBLE.get())) {
            if (!client) {
                if (fuel() >= 100) {
                    player.displayClientMessage(Component.literal("§eEl tanque ya está lleno (100%)."), true);
                } else {
                    setFuel(fuel() + 25);
                    if (!player.getAbilities().instabuild) stack.shrink(1);
                    level().playSound(null, getX(), getY(), getZ(), SoundEvents.BUCKET_FILL_LAVA, SoundSource.NEUTRAL, 1F, 1F);
                    player.displayClientMessage(Component.literal("§aCombustible: " + fuel() + "%"), true);
                }
            }
            return InteractionResult.sidedSuccess(client);
        }

        if (player.isSecondaryUseActive()) {
            if (!client) recoger(player);
            return InteractionResult.sidedSuccess(client);
        }

        if (getPassengers().size() >= tipo.asientos()) {
            if (!client) player.displayClientMessage(Component.literal("§cLa nave está llena (" + tipo.asientos() + " personas)."), true);
            return InteractionResult.sidedSuccess(client);
        }
        if (!client) {
            player.startRiding(this);
            boolean piloto = getFirstPassenger() == player;
            player.displayClientMessage(Component.literal(piloto
                    ? "§bEres el piloto. Pulsa §fV§b para abrir el panel de vuelo."
                    : "§bTe subiste como pasajero (" + getPassengers().size() + "/" + tipo.asientos() + ")."), true);
        }
        return InteractionResult.sidedSuccess(client);
    }

    private void recoger(Player player) {
        if (!getPassengers().isEmpty()) {
            player.displayClientMessage(Component.literal("§cPrimero tienen que bajarse todos."), true);
            return;
        }
        if (dueno != null && !dueno.equals(player.getUUID()) && !player.hasPermissions(2)) {
            player.displayClientMessage(Component.literal("§cSolo el dueño puede guardar esta nave."), true);
            return;
        }
        ItemStack item = new ItemStack(NavesMod.item(tipo));
        CompoundTag tag = new CompoundTag();
        tag.putInt("Combustible", fuel());
        item.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        if (!player.getInventory().add(item)) player.drop(item, false);
        if (level().dimension() != Level.OVERWORLD) {
            player.displayClientMessage(Component.literal("§c⚠ Guardaste la nave fuera de la Tierra: aquí no se puede volver a colocar."), false);
        }
        discard();
    }

    // ------------------------------------------------------------------ despegue (lo pide el piloto)

    public void solicitarDespegue(ServerPlayer p) {
        if (getFirstPassenger() != p) {
            p.displayClientMessage(Component.literal("§cSolo el piloto (el primero que subió) puede despegar."), false);
            return;
        }
        if (volando()) return;
        ResourceKey<Level> aqui = level().dimension();
        int dest;
        if (aqui == Level.OVERWORLD) dest = DEST_VENUS;
        else if (aqui == NavesMod.VENUS) dest = DEST_TIERRA;
        else {
            p.displayClientMessage(Component.literal("§cNo se puede despegar desde aquí."), false);
            return;
        }
        if (dest == DEST_VENUS && Bloqueos.dimensionBloqueada(p.server, NavesMod.VENUS)) {
            p.displayClientMessage(Component.literal("§cVenus todavía está bloqueado. " + Bloqueos.motivo(p.server, NavesMod.VENUS)), false);
            return;
        }
        if (fuel() < COSTE_VUELO) {
            p.displayClientMessage(Component.literal("§cCombustible insuficiente: " + fuel() + "% (cada vuelo gasta " + COSTE_VUELO + "%)."), false);
            return;
        }
        if (aqui == Level.OVERWORLD && !sobrePlataforma()) {
            p.displayClientMessage(Component.literal("§cLa nave tiene que estar sobre una §fPlataforma de despegue§c."), false);
            return;
        }
        setFuel(fuel() - COSTE_VUELO);
        entityData.set(DEST, dest);
        if (aqui == Level.OVERWORLD) casa = blockPosition();
        setFase(CUENTA);
        for (ServerPlayer sp : jugadores()) {
            sp.displayClientMessage(Component.literal("§bSecuencia de despegue iniciada. Destino: §f"
                    + (dest == DEST_VENUS ? "Venus" : "la Tierra") + "§b. Combustible restante: §f" + fuel() + "%"), false);
        }
    }

    private boolean sobrePlataforma() {
        BlockPos b = blockPosition();
        int r = (int) Math.ceil(tipo.ancho / 2);
        for (int dx = -r; dx <= r; dx++)
            for (int dz = -r; dz <= r; dz++)
                for (int dy = -2; dy <= 0; dy++)
                    if (level().getBlockState(b.offset(dx, dy, dz)).is(NavesMod.PLATAFORMA.get())) return true;
        return false;
    }

    private List<ServerPlayer> jugadores() {
        List<ServerPlayer> out = new ArrayList<>();
        for (Entity e : getPassengers()) if (e instanceof ServerPlayer sp) out.add(sp);
        return out;
    }

    private void titulo(String t, String sub, int stay) {
        for (ServerPlayer sp : jugadores()) {
            sp.connection.send(new ClientboundSetTitlesAnimationPacket(0, stay, 8));
            sp.connection.send(new ClientboundSetTitleTextPacket(Component.literal(t)));
            sp.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal(sub)));
        }
    }

    private void sonido(SoundEvent s, float vol, float pitch) {
        level().playSound(null, getX(), getY(), getZ(), s, SoundSource.NEUTRAL, vol, pitch);
    }

    // ------------------------------------------------------------------ tick

    /** Velocidad vertical del despegue en el tick t (bloques/tick). */
    public static double velDespegue(float t) {
        float p = t / T_DESPEGUE;
        return 0.03 + p * p * 2.8;
    }

    @Override
    public void tick() {
        super.tick();
        boolean server = !level().isClientSide;
        int fase = fase();
        noPhysics = fase != PARADA;
        if (server) {
            tickPendientes();
            if (fase != PARADA) entityData.set(TICK, ptick() + 1);
        }
        int t = ptick();
        switch (fase) {
            case PARADA -> {
                if (server) {
                    // cae hasta apoyarse en el suelo
                    Vec3 v = getDeltaMovement();
                    setDeltaMovement(0, onGround() ? 0 : Math.max(-1.5, v.y - 0.06), 0);
                    move(MoverType.SELF, getDeltaMovement());
                }
            }
            case CUENTA -> {
                if (server) {
                    if (t % 20 == 0 && t < T_CUENTA) {
                        int s = (T_CUENTA - t) / 20;
                        titulo("§b§l" + s, "§7Despegue en " + s + "...", 25);
                        sonido(SoundEvents.EXPERIENCE_ORB_PICKUP, 1F, 0.5F + (10 - s) * 0.08F);
                    }
                    if (t == 120) sonido(SoundEvents.BEACON_ACTIVATE, 2F, 0.6F);
                    if (t >= T_CUENTA) {
                        setFase(DESPEGUE);
                        titulo("§6§l¡DESPEGUE!", "§7Agárrense fuerte", 40);
                        sonido(SoundEvents.DRAGON_FIREBALL_EXPLODE, 4F, 0.6F);
                        sonido(SoundEvents.FIREWORK_ROCKET_LAUNCH, 4F, 0.5F);
                        sonido(SoundEvents.ELYTRA_FLYING, 3F, 0.7F);
                    }
                }
            }
            case DESPEGUE -> {
                setPos(getX(), getY() + velDespegue(t), getZ());
                if (server && t % 30 == 0) sonido(SoundEvents.BLAZE_SHOOT, 3F, 0.5F);
                if (server && (t >= T_DESPEGUE || getY() > level().getMaxBuildHeight() + 60)) {
                    trasladar(NavesMod.ESPACIO, ESPACIO);
                    return;
                }
            }
            case ESPACIO -> {
                if (server && t == T_ESPACIO / 2 - 20) sonido(SoundEvents.BEACON_POWER_SELECT, 3F, 0.5F);
                if (server && t >= T_ESPACIO) {
                    trasladar(destino() == DEST_VENUS ? NavesMod.VENUS : Level.OVERWORLD, DESCENSO);
                    return;
                }
            }
            case DESCENSO -> {
                double dist = getY() - suelo();
                double v = Mth.clamp(dist * 0.035, 0.07, 2.2);
                if (dist <= v) {
                    setPos(getX(), suelo(), getZ());
                    if (server) aterrizar();
                } else {
                    setPos(getX(), getY() - v, getZ());
                }
                if (server && t % 40 == 0) sonido(SoundEvents.BLAZE_SHOOT, 2F, 0.4F);
            }
            default -> {}
        }
        if (!server) Efectos.tick(this, fase, t);
    }

    private void aterrizar() {
        setFase(PARADA);
        setDeltaMovement(Vec3.ZERO);
        sonido(SoundEvents.ANVIL_LAND, 1.5F, 0.5F);
        sonido(SoundEvents.BEACON_DEACTIVATE, 2F, 0.8F);
        boolean venus = level().dimension() == NavesMod.VENUS;
        if (venus) posVenus = blockPosition();
        titulo("§a§lATERRIZAJE COMPLETADO", venus ? "§6Bienvenidos a Venus" : "§bBienvenidos a la Tierra", 60);
        for (ServerPlayer sp : jugadores()) {
            sp.fallDistance = 0;
            sp.displayClientMessage(Component.literal("§7Combustible restante: §f" + fuel() + "%"
                    + (venus ? "  §8· Sin combustible (25%) no podrán volver." : "")), false);
        }
    }

    // ------------------------------------------------------------------ cambio de dimension

    private void trasladar(ResourceKey<Level> destino, int nuevaFase) {
        MinecraftServer server = level().getServer();
        ServerLevel dest = server == null ? null : server.getLevel(destino);
        if (dest == null) {
            NavesMod.LOGGER.error("[Naves] No existe la dimension {}", destino.location());
            setFase(PARADA);
            return;
        }
        double x, y, z;
        float suelo;
        if (nuevaFase == ESPACIO) {
            int slot = Math.floorMod(getId(), 40);
            x = slot * 3000 + 0.5;
            y = 128;
            z = 0.5;
            suelo = 0;
        } else {
            BlockPos p = puntoAterrizaje(dest);
            x = p.getX() + 0.5;
            z = p.getZ() + 0.5;
            suelo = p.getY();
            y = Math.min(suelo + 150, dest.getMaxBuildHeight() - 8);
        }
        List<ServerPlayer> riders = jugadores();
        NaveEntity n = NavesMod.tipoEntidad(tipo).create(dest);
        if (n == null) return;
        n.setFuel(fuel());
        n.dueno = dueno;
        n.casa = casa;
        n.posVenus = posVenus;
        n.entityData.set(DEST, destino());
        n.setFase(nuevaFase);
        n.entityData.set(SUELO, suelo);
        n.moveTo(x, y, z, getYRot(), 0);
        for (ServerPlayer p : riders) n.pendientes.add(p.getUUID());

        trasladando = true;
        ejectPassengers();
        dest.addFreshEntity(n);
        for (ServerPlayer p : riders) {
            p.teleportTo(dest, x, y + 1.0, z, p.getYRot(), p.getXRot());
            p.fallDistance = 0;
        }
        discard();
    }

    private BlockPos puntoAterrizaje(ServerLevel dest) {
        if (dest.dimension() == Level.OVERWORLD) {
            if (casa != null) return casa;
            BlockPos s = dest.getSharedSpawnPos();
            dest.getChunk(s.getX() >> 4, s.getZ() >> 4);
            return new BlockPos(s.getX(), dest.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, s.getX(), s.getZ()), s.getZ());
        }
        if (posVenus != null) return posVenus;
        RandomSource r = RandomSource.create();
        for (int i = 0; i < 40; i++) {
            int x = i == 0 ? 8 : r.nextInt(500) - 250;
            int z = i == 0 ? 8 : r.nextInt(500) - 250;
            dest.getChunk(x >> 4, z >> 4);
            int h = dest.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
            BlockPos abajo = new BlockPos(x, h - 1, z);
            if (h > dest.getMinBuildHeight() + 4 && dest.getFluidState(abajo).isEmpty()) return new BlockPos(x, h, z);
        }
        // no hay tierra firme cerca: plataforma de basalto
        BlockPos base = new BlockPos(8, 100, 8);
        for (int dx = -5; dx <= 5; dx++)
            for (int dz = -5; dz <= 5; dz++)
                dest.setBlockAndUpdate(base.offset(dx, -1, dz), Blocks.SMOOTH_BASALT.defaultBlockState());
        return base;
    }

    private void tickPendientes() {
        if (pendientes.isEmpty()) return;
        ticksPendientes++;
        Iterator<UUID> it = pendientes.iterator();
        while (it.hasNext()) {
            Player p = level().getPlayerByUUID(it.next());
            if (p != null && !p.isPassenger() && p.distanceToSqr(this) < 96 * 96) {
                p.fallDistance = 0;
                if (p.startRiding(this, true)) it.remove();
            }
        }
        if (ticksPendientes > 300) pendientes.clear();
    }

    // ------------------------------------------------------------------ guardado

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.contains("Combustible")) setFuel(tag.getInt("Combustible"));
        int fase = tag.getInt("Fase");
        entityData.set(FASE, fase == CUENTA ? PARADA : fase);
        entityData.set(TICK, tag.getInt("TickFase"));
        if (tag.contains("Destino")) entityData.set(DEST, tag.getInt("Destino"));
        entityData.set(SUELO, tag.getFloat("Suelo"));
        if (tag.hasUUID("Dueno")) dueno = tag.getUUID("Dueno");
        if (tag.contains("Casa")) casa = BlockPos.of(tag.getLong("Casa"));
        if (tag.contains("PosVenus")) posVenus = BlockPos.of(tag.getLong("PosVenus"));
        if (fase == CUENTA && tag.contains("Combustible")) setFuel(fuel() + COSTE_VUELO);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("Combustible", fuel());
        tag.putInt("Fase", fase());
        tag.putInt("TickFase", ptick());
        tag.putInt("Destino", destino());
        tag.putFloat("Suelo", suelo());
        if (dueno != null) tag.putUUID("Dueno", dueno);
        if (casa != null) tag.putLong("Casa", casa.asLong());
        if (posVenus != null) tag.putLong("PosVenus", posVenus.asLong());
    }

    // ------------------------------------------------------------------ utilidades para el cliente (HUD)

    /** Altitud "de pantalla" en metros, para el HUD. */
    public int altitudHud(float pt) {
        float t = ptick() + pt;
        return switch (fase()) {
            case DESPEGUE -> (int) (2000 * Math.min(1, (t / T_DESPEGUE) * (t / T_DESPEGUE)));
            case ESPACIO -> {
                float p = t / T_ESPACIO;
                yield p < 0.45F ? (int) (2000 + 10000 * (p / 0.45F)) : 12000;
            }
            case DESCENSO -> (int) Math.max(0, (getY() - suelo()) * 80);
            default -> 0;
        };
    }

    public int velocidadHud(float pt) {
        float t = ptick() + pt;
        return switch (fase()) {
            case DESPEGUE -> (int) (velDespegue(t) * 20 * 9);
            case ESPACIO -> {
                float p = t / T_ESPACIO;
                yield p < 0.45F ? (int) (380 + 1200 * p) : p < 0.55F ? 29800 : (int) (900 - 600 * (p - 0.55F));
            }
            case DESCENSO -> (int) (Mth.clamp((getY() - suelo()) * 0.035, 0.07, 2.2) * 20 * 9);
            default -> 0;
        };
    }

}
