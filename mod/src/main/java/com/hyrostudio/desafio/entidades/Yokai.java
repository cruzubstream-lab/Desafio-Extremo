package com.hyrostudio.desafio.entidades;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Yōkai comunes. */
public final class Yokai {
    private Yokai() {}

    /** Base: monstruo cuerpo a cuerpo que persigue jugadores. */
    public abstract static class Base extends Monster {
        protected Base(EntityType<? extends Monster> t, Level l) { super(t, l); this.xpReward = 10; }

        @Override
        protected void registerGoals() {
            goalSelector.addGoal(0, new FloatGoal(this));
            goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, false));
            goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
            goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 10.0F));
            goalSelector.addGoal(6, new RandomLookAroundGoal(this));
            targetSelector.addGoal(1, new HurtByTargetGoal(this));
            targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        }

        protected void alGolpear(LivingEntity objetivo) {}

        @Override
        public boolean doHurtTarget(Entity e) {
            boolean ok = super.doHurtTarget(e);
            if (ok && e instanceof LivingEntity le) alGolpear(le);
            return ok;
        }
    }

    public static class Oni extends Base {
        public Oni(EntityType<? extends Monster> t, Level l) { super(t, l); }
        public static AttributeSupplier.Builder atributos() {
            return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 44).add(Attributes.ATTACK_DAMAGE, 8)
                    .add(Attributes.MOVEMENT_SPEED, 0.24).add(Attributes.ARMOR, 6).add(Attributes.KNOCKBACK_RESISTANCE, 0.6)
                    .add(Attributes.FOLLOW_RANGE, 32);
        }
        @Override protected void alGolpear(LivingEntity o) {
            o.setDeltaMovement(o.getDeltaMovement().add(0, 0.45, 0));
            o.hurtMarked = true;
        }
        @Override protected SoundEvent getAmbientSound() { return SoundEvents.RAVAGER_AMBIENT; }
        @Override protected SoundEvent getHurtSound(DamageSource s) { return SoundEvents.RAVAGER_HURT; }
        @Override protected SoundEvent getDeathSound() { return SoundEvents.RAVAGER_DEATH; }
        @Override public float getVoicePitch() { return 1.3F; }
    }

    public static class Tengu extends Base {
        public Tengu(EntityType<? extends Monster> t, Level l) { super(t, l); }
        public static AttributeSupplier.Builder atributos() {
            return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 30).add(Attributes.ATTACK_DAMAGE, 6)
                    .add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.FOLLOW_RANGE, 40);
        }
        @Override protected void registerGoals() {
            super.registerGoals();
            goalSelector.addGoal(1, new LeapAtTargetGoal(this, 0.6F));
        }
        @Override public boolean causeFallDamage(float d, float m, DamageSource s) { return false; }
        @Override protected SoundEvent getAmbientSound() { return SoundEvents.PARROT_AMBIENT; }
        @Override public float getVoicePitch() { return 0.6F; }
    }

    public static class Kappa extends Base {
        public Kappa(EntityType<? extends Monster> t, Level l) { super(t, l); }
        public static AttributeSupplier.Builder atributos() {
            return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 34).add(Attributes.ATTACK_DAMAGE, 6)
                    .add(Attributes.MOVEMENT_SPEED, 0.26).add(Attributes.ARMOR, 8);
        }
        @Override protected void alGolpear(LivingEntity o) { o.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1)); }
        @Override public void baseTick() { super.baseTick(); setAirSupply(getMaxAirSupply()); }
        @Override protected SoundEvent getAmbientSound() { return SoundEvents.TURTLE_AMBIENT_LAND; }
    }

    public static class Yurei extends Base {
        public Yurei(EntityType<? extends Monster> t, Level l) { super(t, l); }
        public static AttributeSupplier.Builder atributos() {
            return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 26).add(Attributes.ATTACK_DAMAGE, 5)
                    .add(Attributes.MOVEMENT_SPEED, 0.28).add(Attributes.FOLLOW_RANGE, 40);
        }
        @Override protected void alGolpear(LivingEntity o) { o.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 0)); }
        @Override public boolean causeFallDamage(float d, float m, DamageSource s) { return false; }
        @Override
        public void aiStep() {
            super.aiStep();
            if (!level().isClientSide && level() instanceof ServerLevel sl) {
                if (tickCount % 4 == 0) sl.sendParticles(ParticleTypes.SOUL, getX(), getY(0.5), getZ(), 1, 0.2, 0.4, 0.2, 0.01);
                LivingEntity t = getTarget();
                if (t != null && tickCount % 80 == 0 && distanceToSqr(t) > 25 && random.nextBoolean()) {
                    Vec3 detras = t.position().subtract(t.getLookAngle().multiply(2, 0, 2));
                    if (level().getBlockState(BlockPos.containing(detras)).isAir()) {
                        teleportTo(detras.x, t.getY(), detras.z);
                        playSound(SoundEvents.ENDERMAN_TELEPORT, 0.6F, 0.5F);
                    }
                }
            }
        }
        @Override protected SoundEvent getAmbientSound() { return SoundEvents.VEX_AMBIENT; }
    }

    public static class Gaki extends Base {
        public Gaki(EntityType<? extends Monster> t, Level l) { super(t, l); }
        public static AttributeSupplier.Builder atributos() {
            return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 26).add(Attributes.ATTACK_DAMAGE, 5)
                    .add(Attributes.MOVEMENT_SPEED, 0.33);
        }
        @Override protected void alGolpear(LivingEntity o) { o.addEffect(new MobEffectInstance(MobEffects.HUNGER, 160, 2)); }
        @Override protected SoundEvent getAmbientSound() { return SoundEvents.HUSK_AMBIENT; }
        @Override public float getVoicePitch() { return 0.7F; }
    }

    public static class HijaJorogumo extends Spider {
        public HijaJorogumo(EntityType<? extends Spider> t, Level l) { super(t, l); this.xpReward = 10; }
        public static AttributeSupplier.Builder atributos() {
            return Spider.createAttributes().add(Attributes.MAX_HEALTH, 28).add(Attributes.ATTACK_DAMAGE, 5).add(Attributes.MOVEMENT_SPEED, 0.32);
        }
        @Override
        public boolean doHurtTarget(Entity e) {
            boolean ok = super.doHurtTarget(e);
            if (ok && e instanceof LivingEntity le) {
                le.addEffect(new MobEffectInstance(MobEffects.POISON, 80, 0));
                if (random.nextInt(4) == 0 && level().getBlockState(le.blockPosition()).isAir())
                    level().setBlock(le.blockPosition(), Blocks.COBWEB.defaultBlockState(), 3);
            }
            return ok;
        }
    }
}
