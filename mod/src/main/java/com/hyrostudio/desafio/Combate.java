package com.hyrostudio.desafio;

import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/** Pasivas de los objetos legendarios. */
public final class Combate {
    private Combate() {}

    private static boolean cuerpoACuerpo(DamageSource s) {
        return s.getEntity() instanceof LivingEntity && s.getDirectEntity() == s.getEntity()
                && !s.is(DamageTypes.THORNS) && !s.is(DamageTypeTags.IS_EXPLOSION);
    }

    @SubscribeEvent
    public static void alRecibir(LivingIncomingDamageEvent e) {
        DamageSource s = e.getSource();
        // Muramasa: furia con poca vida
        if (s.getEntity() instanceof Player p && cuerpoACuerpo(s) && p.getMainHandItem().is(Objetos.MURAMASA.get())
                && p.getHealth() < p.getMaxHealth() * 0.4F) {
            e.setAmount(e.getAmount() * 1.3F);
        }
        // Yata-no-Kagami: reflejo
        if (e.getEntity() instanceof Player v && cuerpoACuerpo(s) && s.getEntity() instanceof LivingEntity atk
                && (v.getMainHandItem().is(Objetos.KAGAMI.get()) || v.getOffhandItem().is(Objetos.KAGAMI.get()))) {
            boolean solar = v.getPersistentData().getLong("desafio_espejo") > v.level().getGameTime();
            float reflejo = e.getAmount() * (solar ? 1.0F : 0.25F);
            if (solar) e.setAmount(0);
            atk.hurt(v.damageSources().thorns(v), reflejo);
            if (v.level() instanceof ServerLevel sl)
                sl.sendParticles(ParticleTypes.END_ROD, v.getX(), v.getY(1.0), v.getZ(), 8, 0.4, 0.5, 0.4, 0.05);
        }
    }

    @SubscribeEvent
    public static void trasDaño(LivingDamageEvent.Post e) {
        DamageSource s = e.getSource();
        if (s.getEntity() instanceof Player p && cuerpoACuerpo(s) && p.getMainHandItem().is(Objetos.MURAMASA.get())) {
            p.heal(e.getNewDamage() * 0.15F);
            if (p.level() instanceof ServerLevel sl)
                sl.sendParticles(ParticleTypes.DAMAGE_INDICATOR, e.getEntity().getX(), e.getEntity().getY(0.5), e.getEntity().getZ(), 3, 0.2, 0.2, 0.2, 0.1);
        }
    }

    @SubscribeEvent
    public static void alCaer(LivingFallEvent e) {
        if (e.getEntity() instanceof Player p && p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.FEET).is(Objetos.GETA_TENGU.get())) {
            e.setCanceled(true);
        }
    }
}
