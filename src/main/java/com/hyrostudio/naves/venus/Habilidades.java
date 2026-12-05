package com.hyrostudio.naves.venus;

import com.hyrostudio.naves.NavesMod;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Habilidades especiales de los mobs de Venus (al golpear) y el efecto "sin aire". */
@EventBusSubscriber(modid = NavesMod.MODID)
public final class Habilidades {
    private Habilidades() {}

    private static final String AHOGO = "desafionaves_ahogo_hasta";

    /** Deja a la entidad sin aire durante unos ticks, aunque este fuera del agua. */
    public static void ahogar(LivingEntity e, int ticks) {
        e.getPersistentData().putLong(AHOGO, e.level().getGameTime() + ticks);
    }

    @SubscribeEvent
    public static void golpe(LivingDamageEvent.Post e) {
        LivingEntity v = e.getEntity();
        if (v.level().isClientSide || e.getNewDamage() <= 0) return;
        var src = e.getSource().getEntity();
        if (src instanceof Escorpion) {
            v.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 1));
            v.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 2));
        } else if (src instanceof GolemBasalto) {
            v.setDeltaMovement(v.getDeltaMovement().add(0, 0.95, 0));
            v.hurtMarked = true;
            v.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 200, 1));
            v.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 100, 0));
        } else if (src instanceof AveCeniza) {
            v.igniteForSeconds(4);
            v.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 50, 0));
        } else if (src instanceof GusanoAzufre) {
            v.addEffect(new MobEffectInstance(MobEffects.HUNGER, 160, 1));
            v.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 120, 0));
        }
    }

    @SubscribeEvent
    public static void tick(EntityTickEvent.Post e) {
        if (!(e.getEntity() instanceof LivingEntity v) || v.level().isClientSide) return;
        long hasta = v.getPersistentData().getLong(AHOGO);
        if (hasta == 0) return;
        if (v.level().getGameTime() >= hasta || !v.isAlive()) {
            v.getPersistentData().remove(AHOGO);
            return;
        }
        if (v instanceof ServerPlayer p && (p.isCreative() || p.isSpectator())) return;
        int aire = v.getAirSupply() - 9;            // vence la recuperacion normal (+4)
        if (aire <= -20) {
            aire = 0;
            v.hurt(v.damageSources().drown(), 2F);
        }
        v.setAirSupply(aire);
    }
}
