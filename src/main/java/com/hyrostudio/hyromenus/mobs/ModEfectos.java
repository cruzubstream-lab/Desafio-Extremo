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
            // Fuera del agua el aire sube +4 por tick: aqui baja 6 (neto -2/tick = las burbujas duran ~7 s).
            // Sin burbujas: medio corazon por segundo (no te mata de golpe).
            if (e.isEyeInFluid(net.minecraft.tags.FluidTags.WATER)) return true;   // en el agua manda el vanilla
            int aire = Math.max(0, e.getAirSupply() - 6);
            e.setAirSupply(aire);
            if (aire <= 0 && e.tickCount % 20 == 0) e.hurt(e.damageSources().drown(), 1F + amplifier);
            return true;
        }
    }
}
