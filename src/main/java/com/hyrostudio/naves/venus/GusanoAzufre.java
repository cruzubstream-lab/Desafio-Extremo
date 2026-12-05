package com.hyrostudio.naves.venus;

import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.Silverfish;
import net.minecraft.world.level.Level;

/** Gusano de azufre: va en manada, su mordida da hambre y debilidad y al morir revienta en una nube tóxica. */
public class GusanoAzufre extends Silverfish {
    public GusanoAzufre(EntityType<? extends Silverfish> type, Level level) {
        super(type, level);
        this.xpReward = 5;
    }

    public static AttributeSupplier.Builder atributos() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 14.0)
                .add(Attributes.ATTACK_DAMAGE, 3.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3);
    }

    @Override
    public void die(net.minecraft.world.damagesource.DamageSource src) {
        super.die(src);
        if (level().isClientSide) return;
        // HABILIDAD: nube toxica al morir
        AreaEffectCloud nube = new AreaEffectCloud(level(), getX(), getY(), getZ());
        nube.setRadius(2.6F);
        nube.setRadiusOnUse(-0.3F);
        nube.setWaitTime(5);
        nube.setDuration(100);
        nube.setRadiusPerTick(-nube.getRadius() / nube.getDuration());
        nube.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 1));
        nube.setPotionContents(new net.minecraft.world.item.alchemy.PotionContents(java.util.Optional.empty(),
                java.util.Optional.of(0xC8E632), java.util.List.of(new MobEffectInstance(MobEffects.POISON, 100, 1))));
        level().addFreshEntity(nube);
    }
}
