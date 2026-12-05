package com.hyrostudio.naves.venus;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Medusa ácida: flota, dispara fuego y escupe un chorro de ácido que te deja SIN AIRE. */
public class MedusaAcida extends Blaze {
    private int chorroCd = 60;

    public MedusaAcida(EntityType<? extends Blaze> type, Level level) {
        super(type, level);
        this.xpReward = 12;
    }

    public static AttributeSupplier.Builder atributos() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 26.0)
                .add(Attributes.ATTACK_DAMAGE, 6.0)
                .add(Attributes.MOVEMENT_SPEED, 0.23)
                .add(Attributes.FOLLOW_RANGE, 48.0);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!(level() instanceof ServerLevel sl)) return;
        if (chorroCd > 0) { chorroCd--; return; }
        LivingEntity t = getTarget();
        if (t == null || distanceTo(t) > 12 || !hasLineOfSight(t)) return;
        // HABILIDAD: chorro acido
        Vec3 a = getEyePosition(), b = t.getEyePosition();
        for (int i = 0; i <= 16; i++) {
            Vec3 p = a.lerp(b, i / 16.0);
            sl.sendParticles(ParticleTypes.ITEM_SLIME, p.x, p.y, p.z, 2, 0.05, 0.05, 0.05, 0.02);
            sl.sendParticles(ParticleTypes.DRIPPING_DRIPSTONE_LAVA, p.x, p.y, p.z, 1, 0.05, 0.05, 0.05, 0);
        }
        playSound(SoundEvents.LLAMA_SPIT, 1.4F, 0.6F);
        Habilidades.ahogar(t, 120);
        t.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 140, 0));
        t.hurt(damageSources().mobAttack(this), 3F);
        chorroCd = 140;
    }
}
