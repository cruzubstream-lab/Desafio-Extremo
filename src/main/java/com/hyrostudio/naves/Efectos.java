package com.hyrostudio.naves;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Particulas de motores, humo y salto espacial (solo se llama en el cliente). */
public final class Efectos {
    private Efectos() {}

    private static Vec3 local(NaveEntity n, double x, double y, double z) {
        return new Vec3(x, y, z).yRot(-n.getYRot() * ((float) Math.PI / 180F)).add(n.position());
    }

    private static void p(Level l, ParticleOptions o, Vec3 at, double dx, double dy, double dz) {
        l.addAlwaysVisibleParticle(o, true, at.x, at.y, at.z, dx, dy, dz);
    }

    public static void tick(NaveEntity n, int fase, int t) {
        Level l = n.level();
        RandomSource r = l.random;
        double w = n.tipo.ancho * 0.45;
        switch (fase) {
            case NaveEntity.PARADA -> {
                // motores al ralenti cuando hay alguien dentro: humo suave y alguna chispa
                if (!n.getPassengers().isEmpty() && l.getGameTime() % 4 == 0) {
                    for (double[] m : n.tipo.motores()) {
                        Vec3 at = local(n, m[0], m[1], m[2]);
                        p(l, ParticleTypes.SMOKE, at, 0, 0.02, 0);
                        if (r.nextInt(6) == 0) p(l, ParticleTypes.SOUL_FIRE_FLAME, at, 0, 0.01, 0);
                    }
                }
            }
            case NaveEntity.CUENTA -> {
                float k = t / (float) NaveEntity.T_CUENTA;
                for (int i = 0; i < 1 + k * 6; i++) {
                    Vec3 at = local(n, (r.nextDouble() - .5) * w * 2, 0.2, (r.nextDouble() - .5) * w * 2);
                    p(l, ParticleTypes.CAMPFIRE_COSY_SMOKE, at, (r.nextDouble() - .5) * .15, 0.02 + k * .05, (r.nextDouble() - .5) * .15);
                }
                if (k > 0.5F) motores(n, l, r, 0.3, false);
            }
            case NaveEntity.DESPEGUE -> {
                if (t < 25) {
                    for (int i = 0; i < 6; i++) {
                        Vec3 at = local(n, (r.nextDouble() - .5) * w * 3, 0.3, (r.nextDouble() - .5) * w * 3);
                        p(l, ParticleTypes.EXPLOSION, at, 0, 0, 0);
                        p(l, ParticleTypes.LARGE_SMOKE, at, (r.nextDouble() - .5) * .6, 0.05, (r.nextDouble() - .5) * .6);
                    }
                }
                for (int i = 0; i < 10; i++) {
                    Vec3 at = local(n, (r.nextDouble() - .5) * w, -0.2, (r.nextDouble() - .5) * w);
                    p(l, ParticleTypes.FLAME, at, (r.nextDouble() - .5) * .2, -0.6 - r.nextDouble(), (r.nextDouble() - .5) * .2);
                    p(l, ParticleTypes.LARGE_SMOKE, at, (r.nextDouble() - .5) * .3, -0.3, (r.nextDouble() - .5) * .3);
                }
                motores(n, l, r, 1.0, false);
            }
            case NaveEntity.ESPACIO -> {
                motores(n, l, r, 0.8, true);
                float p = t / (float) NaveEntity.T_ESPACIO;
                boolean salto = p > 0.42F && p < 0.58F;
                int estrellas = salto ? 40 : 6;
                for (int i = 0; i < estrellas; i++) {
                    Vec3 at = local(n, (r.nextDouble() - .5) * 60, (r.nextDouble() - .5) * 40, 40 + r.nextDouble() * 20);
                    Vec3 dir = new Vec3(0, 0, salto ? -6 : -1.2).yRot(-n.getYRot() * ((float) Math.PI / 180F));
                    p(l, ParticleTypes.END_ROD, at, dir.x, dir.y, dir.z);
                }
            }
            case NaveEntity.DESCENSO -> {
                double alto = n.getY() - n.suelo();
                for (int i = 0; i < 6; i++) {
                    Vec3 at = local(n, (r.nextDouble() - .5) * w, -0.2, (r.nextDouble() - .5) * w);
                    p(l, ParticleTypes.FLAME, at, (r.nextDouble() - .5) * .15, -0.5, (r.nextDouble() - .5) * .15);
                }
                if (alto > 60) { // entrada atmosferica: fuego alrededor del morro
                    for (int i = 0; i < 8; i++) {
                        Vec3 at = local(n, (r.nextDouble() - .5) * w * 2, -0.5, (r.nextDouble() - .5) * w * 2);
                        p(l, ParticleTypes.LAVA, at, 0, 0, 0);
                    }
                }
                if (alto < 14) {
                    for (int i = 0; i < 12; i++) {
                        double a = r.nextDouble() * Math.PI * 2;
                        Vec3 at = new Vec3(n.getX(), n.suelo() + 0.2, n.getZ());
                        p(l, ParticleTypes.CLOUD, at, Math.cos(a) * .5, 0.02, Math.sin(a) * .5);
                    }
                }
                motores(n, l, r, 0.4, false);
            }
            default -> {}
        }
    }

    private static void motores(NaveEntity n, Level l, RandomSource r, double fuerza, boolean azul) {
        for (double[] m : n.tipo.motores()) {
            Vec3 at = local(n, m[0], m[1], m[2]);
            Vec3 back = new Vec3(0, 0, -0.35 * fuerza).yRot(-n.getYRot() * ((float) Math.PI / 180F));
            for (int i = 0; i < 2; i++) {
                p(l, azul ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.FLAME, at,
                        back.x + (r.nextDouble() - .5) * .05, back.y + (r.nextDouble() - .5) * .05, back.z + (r.nextDouble() - .5) * .05);
            }
            if (!azul) p(l, ParticleTypes.SMOKE, at, back.x, back.y, back.z);
        }
    }
}
