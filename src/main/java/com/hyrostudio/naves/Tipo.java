package com.hyrostudio.naves;

import net.minecraft.world.phys.Vec3;

/** Los 3 tamaños de nave. Medidas en bloques (los modelos usan voxels de 1/8). */
public enum Tipo {
    PEQUENA("pequena", "Nave pequeña", 4.0F, 2.2F,
            new double[][]{{0, 8, 6}},
            new double[][]{{0.5, 1.1, -2.9}, {-0.5, 1.1, -2.9}}),
    MEDIANA("mediana", "Nave mediana", 6.0F, 2.8F,
            new double[][]{{0, 11, 18}, {-3.5, 9, 4}, {3.5, 9, 4}},
            new double[][]{{0.75, 1.4, -4.1}, {-0.75, 1.4, -4.1}}),
    GRANDE("grande", "Nave grande", 8.0F, 4.6F,
            new double[][]{{0, 14, 26}, {-5, 12, 10}, {5, 12, 10}, {-5, 12, -4}, {5, 12, -4}},
            new double[][]{{2.4, 3.4, -5.9}, {-2.4, 3.4, -5.9}, {0, 2.0, -4.3}});

    public final String modelo, nombre;
    public final float ancho, alto;
    private final double[][] asientos, motores;

    Tipo(String modelo, String nombre, float ancho, float alto, double[][] asientos, double[][] motores) {
        this.modelo = modelo;
        this.nombre = nombre;
        this.ancho = ancho;
        this.alto = alto;
        this.asientos = asientos;
        this.motores = motores;
    }

    public int asientos() {
        return asientos.length;
    }

    /** Posicion local del asiento (bloques). La fila del json esta en voxels de 1/8. */
    public Vec3 asiento(int i) {
        double[] s = asientos[Math.max(0, Math.min(asientos.length - 1, i))];
        return new Vec3(s[0] / 8.0, s[1] / 8.0 - 0.6, s[2] / 8.0);
    }

    public double[][] motores() {
        return motores;
    }
}
