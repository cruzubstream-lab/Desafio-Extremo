package com.hyrostudio.naves.venus;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.CaveSpider;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Escorpión de azufre: trepa, salta sobre su presa desde lejos y su aguijón envenena y paraliza. */
public class Escorpion extends CaveSpider {
    private int saltoCd = 0;

    public Escorpion(EntityType<? extends CaveSpider> type, Level level) {
        super(type, level);
        this.xpReward = 8;
    }

    public static AttributeSupplier.Builder atributos() {
        return Spider.createAttributes()
                .add(Attributes.MAX_HEALTH, 30.0)
                .add(Attributes.ATTACK_DAMAGE, 5.0)
                .add(Attributes.ARMOR, 4.0)
                .add(Attributes.MOVEMENT_SPEED, 0.32);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide) return;
        if (saltoCd > 0) saltoCd--;
        LivingEntity t = getTarget();
        // HABILIDAD: salto de emboscada
        if (t != null && saltoCd == 0 && onGround()) {
            double d = distanceTo(t);
            if (d > 3.5 && d < 9 && hasLineOfSight(t)) {
                Vec3 dir = t.position().subtract(position()).normalize();
                setDeltaMovement(dir.x * 1.15, 0.55, dir.z * 1.15);
                playSound(net.minecraft.sounds.SoundEvents.SPIDER_AMBIENT, 1F, 0.6F);
                saltoCd = 80;
            }
        }
    }
}
