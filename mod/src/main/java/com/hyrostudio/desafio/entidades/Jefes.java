package com.hyrostudio.desafio.entidades;

import com.hyrostudio.desafio.Criaturas;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.SmallFireball;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Jefes con barra de vida, habilidades y fase de furia. */
public final class Jefes {
    private Jefes() {}

    public abstract static class Base extends Monster {
        protected final ServerBossEvent barra;
        private boolean furia = false;
        private final List<long[]> telarañas = new ArrayList<>(); // x, y, z, tickFin

        protected Base(EntityType<? extends Monster> t, Level l, BossEvent.BossBarColor color) {
            super(t, l);
            this.xpReward = 500;
            this.barra = new ServerBossEvent(getDisplayName(), color, BossEvent.BossBarOverlay.NOTCHED_10);
            this.barra.setDarkenScreen(true);
            setPersistenceRequired();
        }

        @Override
        protected void registerGoals() {
            goalSelector.addGoal(0, new FloatGoal(this));
            goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.1, true));
            goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.7));
            goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 24.0F));
            targetSelector.addGoal(1, new HurtByTargetGoal(this));
            targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, false));
        }

        @Override public boolean removeWhenFarAway(double d) { return false; }
        @Override public boolean causeFallDamage(float d, float m, DamageSource s) { return false; }
        @Override public void baseTick() { super.baseTick(); setAirSupply(getMaxAirSupply()); }
        @Override protected boolean canRide(Entity e) { return false; }

        @Override public void startSeenByPlayer(ServerPlayer p) { super.startSeenByPlayer(p); barra.addPlayer(p); }
        @Override public void stopSeenByPlayer(ServerPlayer p) { super.stopSeenByPlayer(p); barra.removePlayer(p); }

        @Override
        public void setCustomName(Component c) {
            super.setCustomName(c);
            barra.setName(getDisplayName());
        }

        protected List<Player> cerca(double r) {
            return level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(r), p -> p.isAlive() && !p.isSpectator() && !p.isCreative());
        }

        protected ServerLevel sl() { return (ServerLevel) level(); }

        @Override
        protected void customServerAiStep() {
            super.customServerAiStep();
            barra.setProgress(getHealth() / getMaxHealth());
            if (!furia && getHealth() < getMaxHealth() * 0.5F) {
                furia = true;
                addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, -1, 1));
                addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, -1, 0));
                playSound(SoundEvents.RAVAGER_ROAR, 3F, 0.5F);
                for (Player p : cerca(40)) p.displayClientMessage(getDisplayName().copy().append(Component.literal(" entra en FURIA").withStyle(ChatFormatting.RED, ChatFormatting.BOLD)), true);
            }
            long t = level().getGameTime();
            telarañas.removeIf(w -> {
                if (w[3] > t) return false;
                BlockPos bp = new BlockPos((int) w[0], (int) w[1], (int) w[2]);
                if (level().getBlockState(bp).is(Blocks.COBWEB)) level().removeBlock(bp, false);
                return true;
            });
            if (tickCount % (furia ? 50 : 70) == 0) {
                List<Player> ps = cerca(30);
                if (!ps.isEmpty()) habilidad(ps, ps.get(random.nextInt(ps.size())));
            }
        }

        protected abstract void habilidad(List<Player> ps, Player objetivo);

        // ---------------- habilidades compartidas
        protected void golpeSuelo(double radio, float daño) {
            sl().sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 0.5, getZ(), 14, radio / 2, 0.2, radio / 2, 0);
            playSound(SoundEvents.GENERIC_EXPLODE.value(), 2F, 0.6F);
            for (Player p : cerca(radio)) {
                p.hurt(damageSources().mobAttack(this), daño);
                Vec3 v = p.position().subtract(position()).multiply(1, 0, 1);
                if (v.lengthSqr() < 0.01) v = new Vec3(1, 0, 0);
                v = v.normalize().scale(1.3);
                p.setDeltaMovement(v.x, 0.8, v.z);
                p.hurtMarked = true;
            }
        }

        protected void invocar(EntityType<? extends Mob> tipo, int n) {
            for (int i = 0; i < n; i++) {
                Mob m = tipo.create(level());
                if (m == null) continue;
                m.moveTo(getX() + random.nextInt(9) - 4, getY() + 0.5, getZ() + random.nextInt(9) - 4, random.nextFloat() * 360, 0);
                level().addFreshEntity(m);
            }
            sl().sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 1, getZ(), 50, 2, 1, 2, 0.02);
        }

        protected void bolasFuego(List<Player> ps) {
            for (Player p : ps) {
                Vec3 desde = getEyePosition();
                Vec3 dir = p.getEyePosition().subtract(desde).normalize();
                SmallFireball f = new SmallFireball(level(), this, dir.scale(0.8));
                f.setPos(desde.add(dir.scale(1.5)));
                level().addFreshEntity(f);
            }
            playSound(SoundEvents.BLAZE_SHOOT, 2F, 0.7F);
        }

        protected void telaraña(Player p) {
            BlockPos b = p.blockPosition();
            for (BlockPos x : new BlockPos[]{b, b.above()}) {
                if (level().getBlockState(x).isAir()) {
                    level().setBlock(x, Blocks.COBWEB.defaultBlockState(), 3);
                    telarañas.add(new long[]{x.getX(), x.getY(), x.getZ(), level().getGameTime() + 80});
                }
            }
        }

        protected void nubeVeneno(Vec3 pos, float radio, int nivel) {
            AreaEffectCloud c = new AreaEffectCloud(level(), pos.x, pos.y, pos.z);
            c.setRadius(radio);
            c.setDuration(120);
            c.setWaitTime(10);
            c.addEffect(new MobEffectInstance(MobEffects.POISON, 100, nivel));
            c.setOwner(this);
            level().addFreshEntity(c);
        }

        @Override
        public boolean hurt(DamageSource s, float a) {
            if (s.is(net.minecraft.tags.DamageTypeTags.IS_DROWNING) || s.is(net.minecraft.world.damagesource.DamageTypes.IN_WALL)) return false;
            return super.hurt(s, a);
        }
    }

    // ================================================================== Shuten-dōji
    public static class Shuten extends Base {
        public Shuten(EntityType<? extends Monster> t, Level l) { super(t, l, BossEvent.BossBarColor.RED); }
        public static AttributeSupplier.Builder atributos() {
            return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 600).add(Attributes.ATTACK_DAMAGE, 16)
                    .add(Attributes.MOVEMENT_SPEED, 0.27).add(Attributes.ARMOR, 12).add(Attributes.ARMOR_TOUGHNESS, 6)
                    .add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.FOLLOW_RANGE, 48).add(Attributes.ATTACK_KNOCKBACK, 2);
        }
        @Override protected void habilidad(List<Player> ps, Player o) {
            switch (random.nextInt(3)) {
                case 0 -> golpeSuelo(8, 10);
                case 1 -> invocar(Criaturas.ONI.get(), 3);
                default -> {
                    Vec3 v = o.position().subtract(position()).normalize().scale(2.0);
                    setDeltaMovement(v.x, 0.35, v.z);
                    hurtMarked = true;
                    playSound(SoundEvents.RAVAGER_ROAR, 2F, 1F);
                }
            }
        }
        @Override protected SoundEvent getAmbientSound() { return SoundEvents.RAVAGER_AMBIENT; }
        @Override protected SoundEvent getHurtSound(DamageSource s) { return SoundEvents.RAVAGER_HURT; }
        @Override protected SoundEvent getDeathSound() { return SoundEvents.RAVAGER_DEATH; }
        @Override public float getVoicePitch() { return 0.6F; }
    }

    // ================================================================== Tamamo-no-Mae
    public static class Tamamo extends Base {
        public Tamamo(EntityType<? extends Monster> t, Level l) { super(t, l, BossEvent.BossBarColor.YELLOW); }
        public static AttributeSupplier.Builder atributos() {
            return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 480).add(Attributes.ATTACK_DAMAGE, 12)
                    .add(Attributes.MOVEMENT_SPEED, 0.36).add(Attributes.ARMOR, 8).add(Attributes.FOLLOW_RANGE, 48)
                    .add(Attributes.KNOCKBACK_RESISTANCE, 0.8);
        }
        @Override protected void habilidad(List<Player> ps, Player o) {
            switch (random.nextInt(3)) {
                case 0 -> bolasFuego(ps);
                case 1 -> {
                    Vec3 dest = o.position().add(random.nextInt(9) - 4, 0, random.nextInt(9) - 4);
                    if (level().getBlockState(BlockPos.containing(dest)).isAir()) {
                        sl().sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY(1), getZ(), 80, 0.6, 1, 0.6, 0.05);
                        teleportTo(dest.x, dest.y, dest.z);
                        playSound(SoundEvents.FOX_SCREECH, 3F, 0.5F);
                    }
                }
                default -> {
                    for (Player p : ps) {
                        p.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 140, 0));
                        p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0));
                    }
                    playSound(SoundEvents.EVOKER_PREPARE_SUMMON, 2F, 0.8F);
                }
            }
        }
        @Override protected SoundEvent getAmbientSound() { return SoundEvents.FOX_AGGRO; }
        @Override protected SoundEvent getHurtSound(DamageSource s) { return SoundEvents.FOX_HURT; }
        @Override protected SoundEvent getDeathSound() { return SoundEvents.FOX_DEATH; }
        @Override public float getVoicePitch() { return 0.5F; }
    }

    // ================================================================== Jorōgumo
    public static class Jorogumo extends Base {
        public Jorogumo(EntityType<? extends Monster> t, Level l) { super(t, l, BossEvent.BossBarColor.PURPLE); }
        public static AttributeSupplier.Builder atributos() {
            return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 540).add(Attributes.ATTACK_DAMAGE, 13)
                    .add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.ARMOR, 10).add(Attributes.FOLLOW_RANGE, 48)
                    .add(Attributes.KNOCKBACK_RESISTANCE, 1);
        }
        @Override protected void habilidad(List<Player> ps, Player o) {
            switch (random.nextInt(3)) {
                case 0 -> { ps.forEach(this::telaraña); playSound(SoundEvents.SPIDER_AMBIENT, 2F, 0.4F); }
                case 1 -> invocar(Criaturas.HIJA_JOROGUMO.get(), 4);
                default -> { nubeVeneno(o.position(), 3.5F, 1); playSound(SoundEvents.SPIDER_HURT, 2F, 0.4F); }
            }
        }
        @Override public boolean doHurtTarget(Entity e) {
            boolean ok = super.doHurtTarget(e);
            if (ok && e instanceof LivingEntity le) le.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 1));
            return ok;
        }
        @Override protected SoundEvent getAmbientSound() { return SoundEvents.SPIDER_AMBIENT; }
        @Override protected SoundEvent getHurtSound(DamageSource s) { return SoundEvents.SPIDER_HURT; }
        @Override protected SoundEvent getDeathSound() { return SoundEvents.SPIDER_DEATH; }
        @Override public float getVoicePitch() { return 0.4F; }
    }

    // ================================================================== Yamata-no-Orochi (jefe final)
    public static class Orochi extends Base {
        /** La pelea dura ~1 hora: la vida no puede bajar más rápido que esta línea de tiempo. */
        public static final int TICKS_DURACION = 60 * 60 * 20;
        public static final int TICKS_DERRUMBE = 70 * 60 * 20;
        private int vivoTicks = 0;
        private final boolean[] fases = new boolean[3];

        public Orochi(EntityType<? extends Monster> t, Level l) { super(t, l, BossEvent.BossBarColor.GREEN); }
        public static AttributeSupplier.Builder atributos() {
            return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 1024).add(Attributes.ATTACK_DAMAGE, 20)
                    .add(Attributes.MOVEMENT_SPEED, 0.22).add(Attributes.ARMOR, 16).add(Attributes.ARMOR_TOUGHNESS, 8)
                    .add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.FOLLOW_RANGE, 64).add(Attributes.ATTACK_KNOCKBACK, 2.5);
        }

        public float piso() {
            if (vivoTicks >= TICKS_DURACION) return 0;
            return Math.max(1, getMaxHealth() * (1 - vivoTicks / (float) TICKS_DURACION));
        }

        @Override
        public boolean hurt(DamageSource s, float a) {
            float piso = piso();
            if (piso > 0 && !s.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
                if (getHealth() <= piso) {
                    if (level() instanceof ServerLevel sl) sl.sendParticles(ParticleTypes.ENCHANTED_HIT, getX(), getY(2), getZ(), 10, 1, 1, 1, 0.1);
                    return false;
                }
                a = Math.min(a, getHealth() - piso);
            }
            return super.hurt(s, a);
        }

        @Override
        protected void customServerAiStep() {
            super.customServerAiStep();
            vivoTicks++;
            int restante = Math.max(0, TICKS_DURACION - vivoTicks) / 20;
            barra.setName(getDisplayName().copy().append(Component.literal(restante > 0
                    ? "  ⏳ " + (restante / 60) + ":" + String.format("%02d", restante % 60) : "  ¡VULNERABLE!").withStyle(restante > 0 ? ChatFormatting.YELLOW : ChatFormatting.RED)));
            if (vivoTicks >= TICKS_DERRUMBE) kill();
            float frac = getHealth() / getMaxHealth();
            float[] umbrales = {0.75F, 0.5F, 0.25F};
            for (int i = 0; i < 3; i++) {
                if (!fases[i] && frac < umbrales[i]) {
                    fases[i] = true;
                    invocar(Criaturas.ONI.get(), 2);
                    invocar(Criaturas.YUREI.get(), 2);
                    playSound(SoundEvents.ENDER_DRAGON_GROWL, 4F, 0.5F);
                }
            }
        }

        @Override protected void habilidad(List<Player> ps, Player o) {
            switch (random.nextInt(4)) {
                case 0 -> {
                    for (Player p : ps) {
                        if (!random.nextBoolean()) continue;
                        LightningBolt b = EntityType.LIGHTNING_BOLT.create(level());
                        if (b != null) { b.moveTo(p.position()); level().addFreshEntity(b); }
                    }
                }
                case 1 -> { for (Player p : ps) nubeVeneno(p.position(), 3F, 1); playSound(SoundEvents.ENDER_DRAGON_SHOOT, 3F, 0.5F); }
                case 2 -> golpeSuelo(11, 12);
                default -> bolasFuego(ps);
            }
        }

        @Override public void addAdditionalSaveData(CompoundTag t) { super.addAdditionalSaveData(t); t.putInt("DesafioVivo", vivoTicks); }
        @Override public void readAdditionalSaveData(CompoundTag t) { super.readAdditionalSaveData(t); vivoTicks = t.getInt("DesafioVivo"); }
        @Override protected SoundEvent getAmbientSound() { return SoundEvents.ENDER_DRAGON_AMBIENT; }
        @Override protected SoundEvent getHurtSound(DamageSource s) { return SoundEvents.ENDER_DRAGON_HURT; }
        @Override protected SoundEvent getDeathSound() { return SoundEvents.ENDER_DRAGON_DEATH; }
        @Override public float getVoicePitch() { return 0.6F; }
    }
}
