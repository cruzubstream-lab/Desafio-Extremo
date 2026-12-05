package com.hyrostudio.naves.cliente;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.hyrostudio.naves.NavesMod;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.server.packs.resources.Resource;

import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Modelo voxel generico (naves y mobs): cajas de color leidas de assets/desafionaves/modelos/NOMBRE.json.
 * Cada caja puede pertenecer a un grupo (patas, cola...) que se anima por separado.
 */
public final class ModeloVoxel {
    public record Caja(float x1, float y1, float z1, float x2, float y2, float z2, int r, int g, int b, boolean luz, int grupo) {}

    public final List<Caja> cajas = new ArrayList<>();
    public final Map<Integer, float[]> pivotes = new HashMap<>();
    /** Donde va el gorro de Navidad: x, y, z (bloques) y ancho de la cabeza. Null = sin gorro. */
    public float[] gorro = null;

    private static final Map<String, ModeloVoxel> CACHE = new HashMap<>();

    public static ModeloVoxel get(String nombre) {
        return CACHE.computeIfAbsent(nombre, ModeloVoxel::cargar);
    }

    private static ModeloVoxel cargar(String nombre) {
        ModeloVoxel m = new ModeloVoxel();
        try {
            Optional<Resource> res = Minecraft.getInstance().getResourceManager().getResource(NavesMod.id("modelos/" + nombre + ".json"));
            if (res.isEmpty()) return m;
            try (Reader r = res.get().openAsReader()) {
                JsonObject root = JsonParser.parseReader(r).getAsJsonObject();
                float v = root.get("voxel").getAsFloat();
                for (JsonElement e : root.getAsJsonArray("boxes")) {
                    JsonArray a = e.getAsJsonArray();
                    int rgb = Integer.parseInt(a.get(6).getAsString().substring(1), 16);
                    int grupo = a.size() > 8 ? a.get(8).getAsInt() : 0;
                    m.cajas.add(new Caja(a.get(0).getAsFloat() * v, a.get(1).getAsFloat() * v, a.get(2).getAsFloat() * v,
                            a.get(3).getAsFloat() * v, a.get(4).getAsFloat() * v, a.get(5).getAsFloat() * v,
                            (rgb >> 16) & 255, (rgb >> 8) & 255, rgb & 255, a.get(7).getAsInt() != 0, grupo));
                }
                if (root.has("pivots")) {
                    for (Map.Entry<String, JsonElement> p : root.getAsJsonObject("pivots").entrySet()) {
                        JsonArray a = p.getValue().getAsJsonArray();
                        if (p.getKey().equals("gorro")) {
                            m.gorro = new float[]{a.get(0).getAsFloat() * v, a.get(1).getAsFloat() * v, a.get(2).getAsFloat() * v, a.get(3).getAsFloat() * v};
                            continue;
                        }
                        if (!p.getKey().chars().allMatch(Character::isDigit)) continue;
                        m.pivotes.put(Integer.parseInt(p.getKey()),
                                new float[]{a.get(0).getAsFloat() * v, a.get(1).getAsFloat() * v, a.get(2).getAsFloat() * v});
                    }
                }
            }
        } catch (Exception ex) {
            NavesMod.LOGGER.error("[Naves] No se pudo leer el modelo {}", nombre, ex);
        }
        return m;
    }

    public float[] pivote(int grupo) {
        return pivotes.getOrDefault(grupo, new float[]{0, 0, 0});
    }

    /** Dibuja solo las cajas de un grupo (grupo < 0 = todas). */
    public void render(PoseStack.Pose pose, VertexConsumer vc, int luz, int overlay, float brillo, int grupo) {
        for (Caja c : cajas) {
            if (grupo >= 0 && c.grupo() != grupo) continue;
            int l = c.luz() ? LightTexture.FULL_BRIGHT : luz;
            int r = c.r(), g = c.g(), b = c.b();
            if (c.luz()) {
                r = Math.min(255, (int) (r * brillo));
                g = Math.min(255, (int) (g * brillo));
                b = Math.min(255, (int) (b * brillo));
            }
            caja(pose, vc, c, r, g, b, l, overlay);
        }
    }

    private static void caja(PoseStack.Pose p, VertexConsumer vc, Caja c, int r, int g, int b, int l, int o) {
        float x1 = c.x1(), y1 = c.y1(), z1 = c.z1(), x2 = c.x2(), y2 = c.y2(), z2 = c.z2();
        quad(p, vc, x1, y2, z1, x1, y2, z2, x2, y2, z2, x2, y2, z1, 0, 1, 0, r, g, b, l, o);
        quad(p, vc, x1, y1, z1, x2, y1, z1, x2, y1, z2, x1, y1, z2, 0, -1, 0, r, g, b, l, o);
        quad(p, vc, x1, y1, z2, x2, y1, z2, x2, y2, z2, x1, y2, z2, 0, 0, 1, r, g, b, l, o);
        quad(p, vc, x2, y1, z1, x1, y1, z1, x1, y2, z1, x2, y2, z1, 0, 0, -1, r, g, b, l, o);
        quad(p, vc, x2, y1, z2, x2, y1, z1, x2, y2, z1, x2, y2, z2, 1, 0, 0, r, g, b, l, o);
        quad(p, vc, x1, y1, z1, x1, y1, z2, x1, y2, z2, x1, y2, z1, -1, 0, 0, r, g, b, l, o);
    }

    private static void quad(PoseStack.Pose p, VertexConsumer vc,
                             float ax, float ay, float az, float bx, float by, float bz,
                             float cx, float cy, float cz, float dx, float dy, float dz,
                             float nx, float ny, float nz, int r, int g, int b, int l, int o) {
        v(p, vc, ax, ay, az, 0, 0, nx, ny, nz, r, g, b, l, o);
        v(p, vc, bx, by, bz, 0, 1, nx, ny, nz, r, g, b, l, o);
        v(p, vc, cx, cy, cz, 1, 1, nx, ny, nz, r, g, b, l, o);
        v(p, vc, dx, dy, dz, 1, 0, nx, ny, nz, r, g, b, l, o);
    }

    private static void v(PoseStack.Pose p, VertexConsumer vc, float x, float y, float z, float u, float vv,
                          float nx, float ny, float nz, int r, int g, int b, int l, int o) {
        vc.addVertex(p, x, y, z).setColor(r, g, b, 255).setUv(u, vv).setOverlay(o).setLight(l).setNormal(p, nx, ny, nz);
    }
}
