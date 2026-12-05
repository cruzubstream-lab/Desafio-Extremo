package com.hyrostudio.hyromenus.mobs;

import com.hyrostudio.hyromenus.HyroMenus;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Efecto "Ahogo": te quedas sin aire aunque estes fuera del agua. */
public final class ModEfectos {
    private ModEfectos() {}

    public static final DeferredRegister<MobEffect> EFECTOS = DeferredRegister.create(Registries.MOB_EFFECT, HyroMenus.MODID);

    public static final DeferredHolder<MobEffect, MobEffect> AHOGO = EFECTOS.register("ahogo", Ahogo::new);

    public static class Ahogo extends MobEffect {
        public Ahogo() {
            super(MobEffectCategory.HARMFUL, 0x2A6BFF);
        }

        @Override
        public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
            return true;
        }

        @Override
        public boolean applyEffectTick(LivingEntity e, int amplifier) {
            if (e.level().isClientSide) return true;
            if (e instanceof ServerPlayer p && (p.isCreative() || p.isSpectator())) return true;
            // fuera del agua el aire sube +4 por tick: aqui se vence esa subida
            int aire = e.getAirSupply();
            aire -= aire > 0 ? 10 : 5;
            if (aire <= -20) {
                aire = 0;
                e.hurt(e.damageSources().drown(), 2F + amplifier);
            }
            e.setAirSupply(aire);
            return true;
        }
    }
}
