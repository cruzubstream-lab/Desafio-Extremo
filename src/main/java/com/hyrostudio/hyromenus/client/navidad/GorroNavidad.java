package com.hyrostudio.hyromenus.client.navidad;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.resources.ResourceLocation;

/**
 * Gorro de Navidad (con pompon) y bufanda a rayas, hechos con cajas.
 * Sistema local: origen en el centro de la parte de arriba de la cabeza, Y hacia arriba,
 * la cara mira a -Z, unidades en bloques, w = ancho de la cabeza.
 */
public final class GorroNavidad {
    private GorroNavidad() {}

    public static final ResourceLocation TEXTURA = ResourceLocation.fromNamespaceAndPath("hyromenus", "textures/entity/navidad.png");

    /** {color del gorro, color del borde/pompon} */
    private static final int[][] GORROS = {
            {0xD42A2A, 0xF4F4F4},   // Santa
            {0x2E9E3E, 0xF4F4F4},   // elfo
            {0x2B6FD6, 0xEAF6FF},   // escarcha
            {0xB0122A, 0xFFD54A},   // rojo y dorado
    };
    /** rayas de la bufanda */
    private static final int[][] BUFANDAS = {
            {0xD42A2A, 0xF4F4F4},
            {0x2E9E3E, 0xD42A2A},
            {0x2B6FD6, 0xF4F4F4},
            {0xF2B21B, 0xC0242C},
    };

    public static int variante(java.util.UUID id) {
        return (int) ((id.getLeastSignificantBits() ^ id.getMostSignificantBits()) & 0x7fffffff) % GORROS.length;
    }

    public static void gorro(PoseStack.Pose p, VertexConsumer vc, int luz, int overlay, float w, int var) {
        int rojo = GORROS[var][0], blanco = GORROS[var][1];
        float h = w / 2F + 0.02F;
        // borde blanco
        caja(p, vc, -h - 0.02F, -0.05F, -h - 0.02F, h + 0.02F, w * 0.16F, h + 0.02F, blanco, luz, overlay);
        // cono que se dobla hacia atras
        float y = w * 0.16F;
        float[] tam = {0.94F, 0.74F, 0.54F, 0.36F};
        float[] dz = {0F, 0.06F, 0.2F, 0.38F};
        float[] alto = {0.24F, 0.22F, 0.18F, 0.14F};
        for (int i = 0; i < tam.length; i++) {
            float s = w * tam[i] / 2F, z = w * dz[i], a = w * alto[i];
            caja(p, vc, -s, y, z - s, s, y + a, z + s, rojo, luz, overlay);
            y += a * (i == 3 ? 0.6F : 0.85F);
        }
        // la punta cae hacia atras y el pompon
        float s = w * 0.12F, z = w * 0.62F;
        caja(p, vc, -s, y - w * 0.1F, z - s, s, y + s * 0.6F, z + s, rojo, luz, overlay);
        float pp = w * 0.13F;
        caja(p, vc, -pp, y - w * 0.22F - pp, z + w * 0.08F - pp, pp, y - w * 0.22F + pp, z + w * 0.08F + pp, blanco, luz, overlay);
    }

    /** Bufanda alrededor del cuello, debajo de la cabeza (altoCabeza hacia abajo desde el origen). */
    public static void bufanda(PoseStack.Pose p, VertexConsumer vc, int luz, int overlay, float w, float altoCabeza, int var) {
        int a = BUFANDAS[var][0], b = BUFANDAS[var][1];
        float y1 = -altoCabeza - w * 0.18F, y2 = -altoCabeza + w * 0.02F;
        float r = w * 0.42F, t = w * 0.09F;
        // anillo a rayas: 4 lados partidos en 3 trozos
        for (int i = 0; i < 3; i++) {
            float x1 = -r - t + i * (2 * r + 2 * t) / 3F, x2 = x1 + (2 * r + 2 * t) / 3F;
            int c = i % 2 == 0 ? a : b;
            caja(p, vc, x1, y1, -r - t, x2, y2, -r, c, luz, overlay);
            caja(p, vc, x1, y1, r, x2, y2, r + t, c, luz, overlay);
            caja(p, vc, -r - t, y1, x1, -r, y2, x2, c, luz, overlay);
            caja(p, vc, r, y1, x1, r + t, y2, x2, c, luz, overlay);
        }
        // punta que cuelga por delante
        float px = r * 0.35F;
        for (int i = 0; i < 4; i++) {
            float yy = y1 - i * w * 0.12F;
            caja(p, vc, px, yy - w * 0.12F, -r - t * 1.6F, px + w * 0.2F, yy, -r - t * 0.4F, i % 2 == 0 ? a : b, luz, overlay);
        }
        caja(p, vc, px, y1 - w * 0.56F, -r - t * 1.6F, px + w * 0.2F, y1 - w * 0.48F, -r - t * 0.4F, 0xF4F4F4, luz, overlay);
    }

    public static void caja(PoseStack.Pose p, VertexConsumer vc, float x1, float y1, float z1, float x2, float y2, float z2,
                            int rgb, int luz, int ov) {
        int r = (rgb >> 16) & 255, g = (rgb >> 8) & 255, b = rgb & 255;
        cara(p, vc, x1, y2, z1, x2, y2, z1, x2, y2, z2, x1, y2, z2, 0, 1, 0, r, g, b, 1.0F, luz, ov);
        cara(p, vc, x1, y1, z2, x2, y1, z2, x2, y1, z1, x1, y1, z1, 0, -1, 0, r, g, b, 0.55F, luz, ov);
        cara(p, vc, x1, y1, z1, x2, y1, z1, x2, y2, z1, x1, y2, z1, 0, 0, -1, r, g, b, 0.85F, luz, ov);
        cara(p, vc, x2, y1, z2, x1, y1, z2, x1, y2, z2, x2, y2, z2, 0, 0, 1, r, g, b, 0.8F, luz, ov);
        cara(p, vc, x1, y1, z2, x1, y1, z1, x1, y2, z1, x1, y2, z2, -1, 0, 0, r, g, b, 0.7F, luz, ov);
        cara(p, vc, x2, y1, z1, x2, y1, z2, x2, y2, z2, x2, y2, z1, 1, 0, 0, r, g, b, 0.7F, luz, ov);
    }

    private static void cara(PoseStack.Pose p, VertexConsumer vc,
                             float ax, float ay, float az, float bx, float by, float bz,
                             float cx, float cy, float cz, float dx, float dy, float dz,
                             float nx, float ny, float nz, int r, int g, int b, float sombra, int luz, int ov) {
        int rr = (int) (r * sombra), gg = (int) (g * sombra), bb = (int) (b * sombra);
        v(p, vc, ax, ay, az, 0, 1, nx, ny, nz, rr, gg, bb, luz, ov);
        v(p, vc, bx, by, bz, 1, 1, nx, ny, nz, rr, gg, bb, luz, ov);
        v(p, vc, cx, cy, cz, 1, 0, nx, ny, nz, rr, gg, bb, luz, ov);
        v(p, vc, dx, dy, dz, 0, 0, nx, ny, nz, rr, gg, bb, luz, ov);
    }

    private static void v(PoseStack.Pose p, VertexConsumer vc, float x, float y, float z, float u, float vv,
                          float nx, float ny, float nz, int r, int g, int b, int luz, int ov) {
        vc.addVertex(p, x, y, z).setColor(r, g, b, 255).setUv(u, vv).setOverlay(ov).setLight(luz).setNormal(p, nx, ny, nz);
    }
}
