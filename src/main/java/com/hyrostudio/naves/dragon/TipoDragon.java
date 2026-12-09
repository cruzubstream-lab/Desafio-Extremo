package com.hyrostudio.naves.dragon;

import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/** Los 7 dragones: raza, tipo, colores, comida favorita, efectos del aura y del aliento. */
public enum TipoDragon {
    FUEGO("fuego", "Dragón Ígneo", "Fuego", 0xFF5A2A, Items.COOKED_PORKCHOP, "Chuletas cocinadas",
            MobEffects.REGENERATION, "Regeneración", MobEffects.DAMAGE_RESISTANCE, "Resistencia",
            MobEffects.WEAKNESS, "quema y debilita", ParticleTypes.FLAME),
    HIELO("hielo", "Dragón Glacial", "Hielo", 0x7FD8FF, Items.COOKED_SALMON, "Salmón cocinado",
            MobEffects.MOVEMENT_SPEED, "Velocidad", MobEffects.FIRE_RESISTANCE, "Resistencia al fuego",
            MobEffects.MOVEMENT_SLOWDOWN, "congela (lentitud)", ParticleTypes.SNOWFLAKE),
    SOMBRA("sombra", "Dragón Sombrío", "Sombra", 0xB84AFF, Items.SPIDER_EYE, "Ojos de araña",
            MobEffects.NIGHT_VISION, "Visión nocturna", MobEffects.JUMP, "Salto mejorado",
            MobEffects.BLINDNESS, "ciega al enemigo", ParticleTypes.WITCH),
    TORMENTA("tormenta", "Dragón Tormenta", "Eléctrico", 0xF2C21A, Items.COOKED_CHICKEN, "Pollo cocinado",
            MobEffects.DAMAGE_BOOST, "Fuerza", MobEffects.DIG_SPEED, "Prisa",
            MobEffects.GLOWING, "electrocuta y marca", ParticleTypes.ELECTRIC_SPARK),
    TIERRA("tierra", "Dragón Terral", "Tierra", 0x6AA83A, Items.BAKED_POTATO, "Patatas asadas",
            MobEffects.HEALTH_BOOST, "Salud extra", MobEffects.LUCK, "Suerte",
            MobEffects.DIG_SLOWDOWN, "aplasta (fatiga)", ParticleTypes.COMPOSTER),
    AGUA("agua", "Dragón Acuático", "Agua", 0x2AD0FF, Items.COOKED_COD, "Bacalao cocinado",
            MobEffects.WATER_BREATHING, "Respiración acuática", MobEffects.DOLPHINS_GRACE, "Gracia del delfín",
            MobEffects.CONFUSION, "empapa y marea", ParticleTypes.SPLASH),
    LUZ("luz", "Dragón Celestial", "Luz", 0xFFE25A, Items.PUMPKIN_PIE, "Tarta de calabaza",
            MobEffects.HERO_OF_THE_VILLAGE, "Héroe de la aldea", MobEffects.DAMAGE_RESISTANCE, "Resistencia",
            MobEffects.LEVITATION, "eleva al enemigo", ParticleTypes.END_ROD);

    public final String id, raza, tipo, comidaNombre, efecto1Nombre, efecto2Nombre, alientoTexto;
    public final int color;
    public final Item comida;
    public final Holder<MobEffect> efecto1, efecto2, alientoEfecto;
    public final ParticleOptions particula;

    TipoDragon(String id, String raza, String tipo, int color, Item comida, String comidaNombre,
               Holder<MobEffect> e1, String n1, Holder<MobEffect> e2, String n2,
               Holder<MobEffect> aliento, String alientoTexto, ParticleOptions particula) {
        this.id = id; this.raza = raza; this.tipo = tipo; this.color = color; this.comida = comida;
        this.comidaNombre = comidaNombre; this.efecto1 = e1; this.efecto1Nombre = n1; this.efecto2 = e2;
        this.efecto2Nombre = n2; this.alientoEfecto = aliento; this.alientoTexto = alientoTexto; this.particula = particula;
    }

    public static TipoDragon de(int i) {
        TipoDragon[] v = values();
        return v[Math.floorMod(i, v.length)];
    }

    public static TipoDragon porId(String id) {
        for (TipoDragon t : values()) if (t.id.equalsIgnoreCase(id)) return t;
        return null;
    }

    // ------------------------------------------------------------------ progreso por nivel (1..13)
    public static final int NIVEL_MAX = 13;
    /** XP total necesaria para llegar a cada nivel. */
    public static final int[] XP_NIVEL = {0, 100, 250, 450, 700, 1000, 1400, 1900, 2500, 3200, 4000, 5000, 6200};
    public static final float[] ESCALA = {0.7F, 1.0F, 1.08F, 1.16F, 1.24F, 1.32F, 1.4F, 1.48F, 1.56F, 1.64F, 1.72F, 1.8F, 1.9F};

    public static double vida(int n) { return 20 + 8 * (n - 1); }
    public static double danio(int n) { return 3 + 1.1 * (n - 1); }
    public static double velocidad(int n) { return 0.28 + 0.004 * n; }
    public static float alientoDanio(int n) { return (3 + n * 0.8F) * (n >= 13 ? 1.3F : 1F); }
    /** Altura del lomo (bloques, a escala 1) segun el modelo de ese nivel. */
    public static float lomo(int n) { return (9.3F + 3F * (n - 1) / 12F) / 16F; }
    public static int radioAura(int n) { return 12 + n / 2; }
}
