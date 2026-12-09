package com.hyrostudio.naves.dragon;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.SitWhenOrderedToGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtTargetGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * Dragón mascota: se adopta con 6 huesos y 2 manzanas de oro, sube hasta el nivel 13 comiendo lo que pide,
 * da efectos infinitos a su dueño mientras está cerca, se monta (2 jugadores) y vuela desde el nivel 2.
 */
public class DragonEntity extends TamableAnimal {
    // ---- ganchos del cliente (los pone el cliente; en el servidor no hacen nada)
    public static Consumer<DragonEntity> ABRIR_MENU = d -> {};
    public static BooleanSupplier SUBIR = () -> false;
    public static BooleanSupplier BAJAR = () -> false;

    private static final EntityDataAccessor<Integer> TIPO = SynchedEntityData.defineId(DragonEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> NIVEL = SynchedEntityData.defineId(DragonEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> XP = SynchedEntityData.defineId(DragonEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> HAMBRE = SynchedEntityData.defineId(DragonEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> GENERO = SynchedEntityData.defineId(DragonEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> PEDIDO = SynchedEntityData.defineId(DragonEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ENTREGADO = SynchedEntityData.defineId(DragonEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> MANZANAS = SynchedEntityData.defineId(DragonEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> HUESOS = SynchedEntityData.defineId(DragonEntity.class, EntityDataSerializers.INT);
    public static final int HUESOS_ADOPTAR = 6, MANZANAS_ADOPTAR = 2;
    private static final EntityDataAccessor<Boolean> PASAJEROS = SynchedEntityData.defineId(DragonEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<String> NOMBRE = SynchedEntityData.defineId(DragonEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> DUENO = SynchedEntityData.defineId(DragonEntity.class, EntityDataSerializers.STRING);

    public static final int HAMBRE_MAX = 100;
    private int alientoCd = 0, rugidoCd = 0, avisoHambre = 0;
    @Nullable private java.util.UUID adoptante = null;

    public DragonEntity(EntityType<? extends TamableAnimal> type, Level level) {
        super(type, level);
        this.xpReward = 0;
    }

    public static AttributeSupplier.Builder atributos() {
        return createMobAttributes()
                .add(Attributes.MAX_HEALTH, TipoDragon.vida(1))
                .add(Attributes.MOVEMENT_SPEED, TipoDragon.velocidad(1))
                .add(Attributes.ATTACK_DAMAGE, TipoDragon.danio(1))
                .add(Attributes.FOLLOW_RANGE, 32.0)
                .add(Attributes.STEP_HEIGHT, 1.1);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(TIPO, 0);
        b.define(NIVEL, 1);
        b.define(XP, 0);
        b.define(HAMBRE, HAMBRE_MAX);
        b.define(GENERO, 0);
        b.define(PEDIDO, 0);
        b.define(ENTREGADO, 0);
        b.define(MANZANAS, 0);
        b.define(HUESOS, 0);
        b.define(PASAJEROS, true);
        b.define(NOMBRE, "");
        b.define(DUENO, "");
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new FloatGoal(this));
        goalSelector.addGoal(2, new SitWhenOrderedToGoal(this));
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.2, true));
        goalSelector.addGoal(5, new FollowOwnerGoal(this, 1.15, 8.0F, 3.0F));
        goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8.0F));
        goalSelector.addGoal(9, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new OwnerHurtByTargetGoal(this));
        targetSelector.addGoal(2, new OwnerHurtTargetGoal(this));
        targetSelector.addGoal(3, new HurtByTargetGoal(this).setAlertOthers());
    }

    // ================================================================== datos
    public TipoDragon tipo() { return TipoDragon.de(entityData.get(TIPO)); }
    public int nivel() { return Mth.clamp(entityData.get(NIVEL), 1, TipoDragon.NIVEL_MAX); }
    public int xp() { return entityData.get(XP); }
    public int hambre() { return entityData.get(HAMBRE); }
    public boolean hembra() { return entityData.get(GENERO) == 1; }
    public int pedidoIndice() { return entityData.get(PEDIDO); }
    public int entregado() { return entityData.get(ENTREGADO); }
    public int manzanas() { return entityData.get(MANZANAS); }
    public int huesos() { return entityData.get(HUESOS); }
    private String progresoAdopcion() {
        return "§f" + huesos() + "/" + HUESOS_ADOPTAR + " huesos §7· §e" + manzanas() + "/" + MANZANAS_ADOPTAR + " manzanas de oro";
    }
    public boolean aceptaPasajeros() { return entityData.get(PASAJEROS); }
    public String duenoNombre() { return entityData.get(DUENO); }
    public String nombre() {
        String n = entityData.get(NOMBRE);
        return n.isEmpty() ? tipo().raza : n;
    }
    public boolean puedeMontar() { return isTame() && nivel() >= 2; }
    public boolean volando() { return !onGround() && (isVehicle() || isNoGravity()) && nivel() >= 2; }

    public void setTipo(TipoDragon t) { entityData.set(TIPO, t.ordinal()); actualizarNombre(); }

    // ---- pedidos de comida
    public record Pedido(Item item, int cantidad, int xp) {}

    public Pedido pedido() {
        int i = pedidoIndice();
        int ronda = i / 6;
        float m = 1F + ronda * 0.5F;
        Pedido base = switch (i % 6) {
            case 0 -> new Pedido(Items.APPLE, 16, 60);
            case 1 -> new Pedido(tipo().comida, 8, 60);
            case 2 -> new Pedido(Items.COOKED_BEEF, 8, 70);
            case 3 -> new Pedido(Items.GOLDEN_APPLE, 6, 80);
            case 4 -> new Pedido(tipo().comida, 12, 90);
            default -> new Pedido(Items.BREAD, 16, 90);
        };
        int cant = Math.min(64, Math.round(base.cantidad() * m));
        if (base.item() == Items.GOLDEN_APPLE) cant = Math.min(16, Math.round(6 + ronda * 2F));
        return new Pedido(base.item(), cant, Math.round(base.xp() * m));
    }

    // ================================================================== guardado
    @Override
    public void addAdditionalSaveData(CompoundTag t) {
        super.addAdditionalSaveData(t);
        t.putString("Tipo", tipo().id);
        t.putInt("Nivel", nivel());
        t.putInt("Xp", xp());
        t.putInt("Hambre", hambre());
        t.putInt("Genero", entityData.get(GENERO));
        t.putInt("Pedido", pedidoIndice());
        t.putInt("Entregado", entregado());
        t.putInt("Manzanas", manzanas());
        t.putInt("Huesos", huesos());
        t.putBoolean("Pasajeros", aceptaPasajeros());
        t.putString("Nombre", entityData.get(NOMBRE));
        t.putString("Dueno", duenoNombre());
        if (adoptante != null) t.putUUID("Adoptante", adoptante);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag t) {
        super.readAdditionalSaveData(t);
        TipoDragon tp = TipoDragon.porId(t.getString("Tipo"));
        entityData.set(TIPO, (tp == null ? TipoDragon.FUEGO : tp).ordinal());
        entityData.set(NIVEL, Mth.clamp(t.contains("Nivel") ? t.getInt("Nivel") : 1, 1, TipoDragon.NIVEL_MAX));
        entityData.set(XP, t.getInt("Xp"));
        entityData.set(HAMBRE, t.contains("Hambre") ? t.getInt("Hambre") : HAMBRE_MAX);
        entityData.set(GENERO, t.getInt("Genero"));
        entityData.set(PEDIDO, t.getInt("Pedido"));
        entityData.set(ENTREGADO, t.getInt("Entregado"));
        entityData.set(MANZANAS, t.getInt("Manzanas"));
        entityData.set(HUESOS, t.getInt("Huesos"));
        entityData.set(PASAJEROS, !t.contains("Pasajeros") || t.getBoolean("Pasajeros"));
        entityData.set(NOMBRE, t.getString("Nombre"));
        entityData.set(DUENO, t.getString("Dueno"));
        adoptante = t.hasUUID("Adoptante") ? t.getUUID("Adoptante") : null;
        aplicarNivel(false);
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance diff, MobSpawnType reason, @Nullable SpawnGroupData data) {
        SpawnGroupData r = super.finalizeSpawn(level, diff, reason, data);
        setAge(0);
        entityData.set(TIPO, random.nextInt(TipoDragon.values().length));
        entityData.set(GENERO, random.nextInt(2));
        entityData.set(NIVEL, random.nextFloat() < 0.02F ? 2 : 1);   // salvajes: nivel 1, muy raro nivel 2
        aplicarNivel(true);
        actualizarNombre();
        return r;
    }

    @Override public boolean isBaby() { return false; }
    @Override public boolean isFood(ItemStack stack) { return false; }
    @Nullable @Override public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob otro) { return null; }
    @Override public boolean removeWhenFarAway(double d) { return !isTame(); }
    @Override public boolean causeFallDamage(float dist, float mult, DamageSource src) { return false; }
    @Override public boolean fireImmune() { return tipo() == TipoDragon.FUEGO || super.fireImmune(); }

    // ================================================================== nivel y XP
    /** Ajusta vida, daño, velocidad y tamaño al nivel actual. */
    public void aplicarNivel(boolean curar) {
        int n = nivel();
        var vida = getAttribute(Attributes.MAX_HEALTH);
        if (vida != null) vida.setBaseValue(TipoDragon.vida(n));
        var d = getAttribute(Attributes.ATTACK_DAMAGE);
        if (d != null) d.setBaseValue(TipoDragon.danio(n));
        var v = getAttribute(Attributes.MOVEMENT_SPEED);
        if (v != null) v.setBaseValue(TipoDragon.velocidad(n));
        var s = getAttribute(Attributes.SCALE);
        if (s != null) s.setBaseValue(TipoDragon.ESCALA[n - 1]);
        if (curar) setHealth(getMaxHealth());
        else if (getHealth() > getMaxHealth()) setHealth(getMaxHealth());
        refreshDimensions();
    }

    public void setNivel(int n) {
        n = Mth.clamp(n, 1, TipoDragon.NIVEL_MAX);
        entityData.set(NIVEL, n);
        entityData.set(XP, Math.max(xp(), TipoDragon.XP_NIVEL[n - 1]));
        aplicarNivel(true);
        actualizarNombre();
        marcarMision();
    }

    public void ganarXp(int cant) {
        if (!isTame() || cant <= 0) return;
        entityData.set(XP, xp() + cant);
        int n = nivel();
        while (n < TipoDragon.NIVEL_MAX && xp() >= TipoDragon.XP_NIVEL[n]) n++;
        if (n > nivel()) evolucionar(n);
    }

    private void evolucionar(int n) {
        entityData.set(NIVEL, n);
        aplicarNivel(true);
        actualizarNombre();
        if (level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, getX(), getY() + getBbHeight() / 2, getZ(), 60, 0.8, 1.0, 0.8, 0.4);
            sl.sendParticles(tipo().particula, getX(), getY() + getBbHeight() / 2, getZ(), 40, 0.8, 0.8, 0.8, 0.05);
            sl.playSound(null, blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.NEUTRAL, 1F, 0.8F);
            sl.playSound(null, blockPosition(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.NEUTRAL, 0.5F, 1.4F);
        }
        if (getOwner() instanceof ServerPlayer p) {
            p.sendSystemMessage(Component.literal("§6§l✦ ¡" + nombre() + " evolucionó al nivel " + n + "! ✦"));
            String nueva = habilidadNueva(n);
            if (nueva != null) p.sendSystemMessage(Component.literal("§eNueva habilidad: §f" + nueva));
        }
        marcarMision();
    }

    public static String habilidadNueva(int n) {
        return switch (n) {
            case 2 -> "Montura para 2 jugadores y vuelo";
            case 3 -> "Aliento elemental";
            case 5 -> "Escamas duras (-20% de daño recibido)";
            case 7 -> "Aura potenciada (primer efecto nivel II)";
            case 10 -> "Rugido (debilita a quien ataque a su dueño)";
            case 11 -> "Aura máxima (los dos efectos nivel II)";
            case 13 -> "Forma legendaria (+30% de daño del aliento)";
            default -> null;
        };
    }

    /** Misión global del día 3: dragón a nivel 3 (la detecta hyromenus por esta etiqueta). */
    private void marcarMision() {
        if (nivel() >= 3 && getOwner() instanceof ServerPlayer p) p.addTag("dragon_nivel3");
    }

    private void actualizarNombre() {
        if (!isTame()) { setCustomName(null); setCustomNameVisible(false); return; }
        setCustomName(Component.literal(nombre()).withColor(tipo().color)
                .append(Component.literal(" §7Nv " + nivel())));
        setCustomNameVisible(true);
    }

    // ================================================================== interaccion
    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack st = player.getItemInHand(hand);
        boolean cliente = level().isClientSide;
        if (!isTame()) {
            boolean hueso = st.is(Items.BONE), manzana = st.is(Items.GOLDEN_APPLE);
            if ((!hueso && !manzana) || (hueso && huesos() >= HUESOS_ADOPTAR && (adoptante == null || adoptante.equals(player.getUUID())))
                    || (manzana && manzanas() >= MANZANAS_ADOPTAR && (adoptante == null || adoptante.equals(player.getUUID())))) {
                if (!cliente && hand == InteractionHand.MAIN_HAND)
                    player.sendSystemMessage(Component.literal("§6" + tipo().raza + " §7salvaje: para adoptarlo dale §f6 huesos §7y §e2 manzanas de oro§7. §8(" + progresoAdopcion() + "§8)"));
                return InteractionResult.sidedSuccess(cliente);
            }
            if (cliente) return InteractionResult.SUCCESS;
            ServerPlayer sp = (ServerPlayer) player;
            if (DragonState.get(sp.server).tieneDragon(sp.getUUID())) {
                sp.sendSystemMessage(Component.literal("§cYa tienes un dragón. Solo puedes tener uno."));
                return InteractionResult.CONSUME;
            }
            if (adoptante == null || !adoptante.equals(sp.getUUID())) {   // otro jugador empieza de cero
                adoptante = sp.getUUID();
                entityData.set(MANZANAS, 0);
                entityData.set(HUESOS, 0);
            }
            if (!sp.getAbilities().instabuild) st.shrink(1);
            if (hueso) entityData.set(HUESOS, huesos() + 1);
            else entityData.set(MANZANAS, manzanas() + 1);
            ((ServerLevel) level()).sendParticles(ParticleTypes.HEART, getX(), getY() + getBbHeight(), getZ(), 4, 0.4, 0.3, 0.4, 0);
            playSound(SoundEvents.GENERIC_EAT, 1F, 1.2F);
            if (huesos() >= HUESOS_ADOPTAR && manzanas() >= MANZANAS_ADOPTAR) adoptar(sp);
            else sp.sendSystemMessage(Component.literal("§6● §7Adopción: " + progresoAdopcion()));
            return InteractionResult.CONSUME;
        }
        boolean dueno = isOwnedBy(player);
        if (dueno && player.isShiftKeyDown()) {   // menu del dragon (solo el dueño)
            if (cliente) ABRIR_MENU.accept(this);
            return InteractionResult.sidedSuccess(cliente);
        }
        if (dueno && st.has(DataComponents.FOOD) && hambre() < HAMBRE_MAX) {   // comida en la mano: llena el hambre
            if (cliente) return InteractionResult.SUCCESS;
            var food = st.get(DataComponents.FOOD);
            entityData.set(HAMBRE, Math.min(HAMBRE_MAX, hambre() + Math.max(8, food.nutrition() * 4)));
            heal(2F + food.nutrition());
            if (!player.getAbilities().instabuild) st.shrink(1);
            playSound(SoundEvents.GENERIC_EAT, 1F, 0.8F);
            ((ServerLevel) level()).sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getY() + getBbHeight(), getZ(), 6, 0.5, 0.3, 0.5, 0);
            return InteractionResult.CONSUME;
        }
        if (dueno) {
            if (cliente) return InteractionResult.SUCCESS;
            if (isOrderedToSit() || nivel() < 2) {
                setOrderedToSit(!isOrderedToSit());
                jumping = false;
                navigation.stop();
                setTarget(null);
                player.sendSystemMessage(Component.literal(isOrderedToSit() ? "§7" + nombre() + " se sentó." : "§7" + nombre() + " te sigue."));
                return InteractionResult.CONSUME;
            }
            if (!isVehicle()) player.startRiding(this);
            return InteractionResult.CONSUME;
        }
        // otro jugador: subir de pasajero si el dueño va montado y lo permite
        if (cliente) return InteractionResult.SUCCESS;
        if (nivel() >= 2 && aceptaPasajeros() && getOwner() != null && getOwner().getVehicle() == this && getPassengers().size() < 2) {
            player.startRiding(this);
        } else {
            player.sendSystemMessage(Component.literal("§7Este dragón es de §f" + duenoNombre() + "§7."
                    + (nivel() >= 2 && aceptaPasajeros() ? " §8(Sube de pasajero cuando su dueño vaya montado)" : "")));
        }
        return InteractionResult.CONSUME;
    }

    private void adoptar(ServerPlayer p) {
        tame(p);
        setPersistenceRequired();
        setOrderedToSit(false);
        entityData.set(DUENO, p.getGameProfile().getName());
        entityData.set(HAMBRE, HAMBRE_MAX);
        entityData.set(MANZANAS, MANZANAS_ADOPTAR);
        entityData.set(HUESOS, HUESOS_ADOPTAR);
        adoptante = null;
        DragonState st = DragonState.get(p.server);
        st.registrar(p.getUUID(), getUUID());
        aplicarNivel(true);
        actualizarNombre();
        level().broadcastEntityEvent(this, (byte) 7);
        playSound(SoundEvents.ENDER_DRAGON_GROWL, 0.6F, 1.6F);
        p.sendSystemMessage(Component.literal("§6§l✦ ¡Adoptaste a un " + tipo().raza + "! ✦ §r§7(" + (hembra() ? "hembra" : "macho") + ")"));
        p.sendSystemMessage(Component.literal("§7Mientras estés a su lado tendrás §a" + tipo().efecto1Nombre + " §7y §a" + tipo().efecto2Nombre
                + "§7. §eShift + clic derecho §7abre su menú."));
        marcarMision();
    }

    /** Dar un dragon ya adoptado (comando de admin). */
    public void adoptarPor(ServerPlayer p) {
        adoptar(p);
    }

    /** Acciones que llegan desde el menu del dueño. */
    public void accion(ServerPlayer p, int accion, String texto) {
        if (!isOwnedBy(p)) return;
        switch (accion) {
            case 0 -> entregarPedido(p);
            case 1 -> {
                setOrderedToSit(!isOrderedToSit());
                navigation.stop();
                setTarget(null);
            }
            case 2 -> {
                entityData.set(PASAJEROS, !aceptaPasajeros());
                if (!aceptaPasajeros()) {
                    for (Entity e : List.copyOf(getPassengers())) if (e != p) e.stopRiding();
                }
            }
            case 3 -> {
                String n = texto == null ? "" : texto.replaceAll("[§\\p{Cntrl}]", "").trim();
                if (n.length() > 24) n = n.substring(0, 24);
                entityData.set(NOMBRE, n);
                actualizarNombre();
            }
            default -> {}
        }
    }

    private void entregarPedido(ServerPlayer p) {
        Pedido ped = pedido();
        int falta = ped.cantidad() - entregado();
        if (falta <= 0) return;
        int dado = 0;
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize() && dado < falta; i++) {
            ItemStack s = inv.getItem(i);
            if (!s.is(ped.item())) continue;
            int q = Math.min(s.getCount(), falta - dado);
            s.shrink(q);
            dado += q;
        }
        if (dado == 0) {
            p.sendSystemMessage(Component.literal("§cNo tienes " + ped.item().getDescription().getString() + " en el inventario."));
            return;
        }
        inv.setChanged();
        playSound(SoundEvents.GENERIC_EAT, 1F, 1F);
        entityData.set(HAMBRE, Math.min(HAMBRE_MAX, hambre() + dado * 2));
        if (entregado() + dado >= ped.cantidad()) {
            entityData.set(ENTREGADO, 0);
            entityData.set(PEDIDO, pedidoIndice() + 1);
            p.sendSystemMessage(Component.literal("§a✔ Pedido completado: §e+" + ped.xp() + " XP §7para " + nombre()));
            ((ServerLevel) level()).sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getY() + getBbHeight(), getZ(), 15, 0.6, 0.4, 0.6, 0);
            ganarXp(ped.xp());
        } else {
            entityData.set(ENTREGADO, entregado() + dado);
            p.sendSystemMessage(Component.literal("§7Entregaste §f" + dado + "§7. Faltan §f" + (ped.cantidad() - entregado())));
        }
    }

    // ================================================================== daño
    @Override
    public boolean isInvulnerableTo(DamageSource src) {
        if (!isTame() && !src.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return true;   // salvajes: no se pueden matar
        return super.isInvulnerableTo(src);
    }

    @Override
    public boolean hurt(DamageSource src, float amount) {
        if (src.getEntity() != null && ((src.getEntity() instanceof LivingEntity l && getOwnerUUID() != null && l.getUUID().equals(getOwnerUUID())) || hasPassenger(src.getEntity()))) return false;
        if (nivel() >= 5) amount *= 0.8F;
        return super.hurt(src, amount);
    }

    @Override
    public boolean wantsToAttack(LivingEntity target, LivingEntity owner) {
        if (target instanceof DragonEntity d && d.isTame() && d.getOwner() == owner) return false;
        return target != owner && super.wantsToAttack(target, owner);
    }

    @Override
    public void die(DamageSource src) {
        if (!level().isClientSide && isTame() && getOwnerUUID() != null && level() instanceof ServerLevel sl) {
            DragonState.get(sl.getServer()).quitar(getOwnerUUID());
            if (getOwner() instanceof ServerPlayer p) p.sendSystemMessage(Component.literal("§4☠ Tu dragón " + nombre() + " murió."));
        }
        super.die(src);
    }

    // ================================================================== tick
    @Override
    public void tick() {
        super.tick();
        boolean montado = getControllingPassenger() instanceof Player;
        if (montado && nivel() >= 2) {
            if (!isNoGravity()) setNoGravity(true);
            fallDistance = 0;
        } else if (isNoGravity()) setNoGravity(false);
        if (level().isClientSide) return;
        if (alientoCd > 0) alientoCd--;
        if (rugidoCd > 0) rugidoCd--;
        if (!isTame()) return;
        if (tickCount % 600 == 0 && hambre() > 0) {
            entityData.set(HAMBRE, hambre() - 1);
            if (hambre() == 0 && getOwner() instanceof ServerPlayer p)
                p.sendSystemMessage(Component.literal("§c" + nombre() + " tiene hambre: sin comida no te da sus efectos. §7(Dale comida con clic derecho)"));
        }
        if (tickCount % 40 == 0) aura();
        LivingEntity t = getTarget();
        if (t != null && t.isAlive() && nivel() >= 3 && alientoCd <= 0 && distanceToSqr(t) < 14 * 14 && hasLineOfSight(t)) aliento(t);
        if (nivel() >= 10 && rugidoCd <= 0 && getOwner() instanceof ServerPlayer p && p.getLastHurtByMob() != null
                && p.tickCount - p.getLastHurtByMobTimestamp() < 10 && distanceToSqr(p) < 20 * 20) rugido(p);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        // planea al caer (desde el nivel 2) si nadie lo pilota
        if (!onGround() && nivel() >= 2 && !isVehicle() && getDeltaMovement().y < -0.08) {
            setDeltaMovement(getDeltaMovement().multiply(1, 0.6, 1));
        }
    }

    private void aura() {
        if (!(getOwner() instanceof ServerPlayer p) || !p.isAlive() || p.level() != level()) return;
        marcarMision();
        if (hambre() <= 0) return;
        int r = TipoDragon.radioAura(nivel());
        if (distanceToSqr(p) > r * r) return;
        TipoDragon tp = tipo();
        int a1 = nivel() >= 7 ? 1 : 0, a2 = nivel() >= 11 ? 1 : 0;
        p.addEffect(new MobEffectInstance(tp.efecto1, 100, a1, true, false, true));
        p.addEffect(new MobEffectInstance(tp.efecto2, 100, a2, true, false, true));
    }

    private void aliento(LivingEntity t) {
        alientoCd = 60;
        ServerLevel sl = (ServerLevel) level();
        Vec3 boca = position().add(Vec3.directionFromRotation(0, yBodyRot).scale(getBbWidth() * 0.9)).add(0, getBbHeight() * 0.75, 0);
        Vec3 fin = t.position().add(0, t.getBbHeight() / 2, 0);
        for (int i = 0; i <= 14; i++) {
            Vec3 q = boca.lerp(fin, i / 14.0);
            sl.sendParticles(tipo().particula, q.x, q.y, q.z, 3, 0.12, 0.12, 0.12, 0.01);
        }
        playSound(SoundEvents.ENDER_DRAGON_SHOOT, 0.8F, 1.3F);
        if (t.hurt(damageSources().mobAttack(this), TipoDragon.alientoDanio(nivel()))) {
            TipoDragon tp = tipo();
            if (tp == TipoDragon.FUEGO) t.igniteForSeconds(4);
            t.addEffect(new MobEffectInstance(tp.alientoEfecto, tp == TipoDragon.LUZ ? 30 : 80, 0), this);
        }
    }

    private void rugido(ServerPlayer p) {
        rugidoCd = 400;
        playSound(SoundEvents.ENDER_DRAGON_GROWL, 1F, 1F);
        for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(8),
                e -> e != p && e != this && e.isAlive() && (e instanceof Enemy || e == p.getLastHurtByMob()))) {
            e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 120, 0), this);
            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 120, 1), this);
        }
        ((ServerLevel) level()).sendParticles(ParticleTypes.SONIC_BOOM, getX(), getY() + getBbHeight() * 0.7, getZ(), 1, 0, 0, 0, 0);
    }

    // ================================================================== montura y vuelo
    @Override
    protected boolean canAddPassenger(Entity e) {
        return getPassengers().size() < 2;
    }

    @Nullable
    @Override
    public LivingEntity getControllingPassenger() {
        Entity f = getFirstPassenger();
        return f instanceof Player p && isOwnedBy(p) ? p : null;
    }

    @Override
    protected void removePassenger(Entity e) {
        super.removePassenger(e);
        if (level().isClientSide) return;
        if (!onGround() && e instanceof LivingEntity l) l.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 200, 0, false, false));
        if (e instanceof Player p && isOwnedBy(p)) {   // si baja el piloto, baja todo el mundo
            for (Entity o : List.copyOf(getPassengers())) o.stopRiding();
        }
    }

    @Override
    protected void positionRider(Entity e, Entity.MoveFunction f) {
        if (!hasPassenger(e)) return;
        int i = getPassengers().indexOf(e);
        float s = getScale();
        double z = (i <= 0 ? 0.12 : -0.5) * s;
        Vec3 off = new Vec3(0, TipoDragon.lomo(nivel()) * s, z).yRot(-yBodyRot * Mth.DEG_TO_RAD);
        Vec3 att = e.getVehicleAttachmentPoint(this);
        f.accept(e, getX() + off.x - att.x, getY() + off.y - att.y, getZ() + off.z - att.z);
    }

    @Override
    protected void tickRidden(Player p, Vec3 in) {
        super.tickRidden(p, in);
        setRot(p.getYRot(), p.getXRot() * 0.5F);
        yRotO = yBodyRot = yHeadRot = getYRot();
    }

    @Override
    protected Vec3 getRiddenInput(Player p, Vec3 in) {
        return new Vec3(p.xxa * 0.6F, 0, p.zza < 0 ? p.zza * 0.4F : p.zza);
    }

    @Override
    protected float getRiddenSpeed(Player p) {
        return (float) getAttributeValue(Attributes.MOVEMENT_SPEED) * 1.1F;
    }

    @Override
    public void travel(Vec3 in) {
        if (isAlive() && getControllingPassenger() instanceof Player p && nivel() >= 2) {
            boolean subir = SUBIR.getAsBoolean(), bajar = BAJAR.getAsBoolean();
            if (onGround() && !subir) {   // caminando
                setDeltaMovement(getDeltaMovement().add(0, -0.08, 0));
                super.travel(in);
                return;
            }
            double v = 0.45 + nivel() * 0.035;
            Vec3 delante = Vec3.directionFromRotation(p.getXRot(), p.getYRot()).scale(in.z * v);
            Vec3 lado = Vec3.directionFromRotation(0, p.getYRot() - 90F).scale(in.x * v);
            double vy = delante.y + (subir ? 0.4 : bajar ? -0.45 : (Math.abs(in.z) < 0.01 ? -0.015 : 0));
            Vec3 objetivo = new Vec3(delante.x + lado.x, vy, delante.z + lado.z);
            setDeltaMovement(getDeltaMovement().scale(0.55).add(objetivo.scale(0.45)));
            move(MoverType.SELF, getDeltaMovement());
            calculateEntityAnimation(false);
            return;
        }
        super.travel(in);
    }

    @Override
    public boolean onClimbable() { return false; }

}
