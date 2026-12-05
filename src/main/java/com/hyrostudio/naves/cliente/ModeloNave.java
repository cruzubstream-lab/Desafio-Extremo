package com.hyrostudio.naves.cliente;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.hyrostudio.naves.NavesMod;
import com.hyrostudio.naves.Tipo;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.server.packs.resources.Resource;

import java.io.Reader;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Modelo voxel de una nave: lista de cajas de color leidas de assets/desafionaves/modelos/*.json */
public final class ModeloNave {
    private ModeloNave() {}

    public record Caja(float x1, float y1, float z1, float x2, float y2, float z2, int r, int g, int b, boolean luz) {}

    private static final Map<Tipo, List<Caja>> CACHE = new EnumMap<>(Tipo.class);

    public static void limpiar() {
        CACHE.clear();
    }

    public static List<Caja> get(Tipo tipo) {
        return CACHE.computeIfAbsent(tipo, ModeloNave::cargar);
    }

    private static List<Caja> cargar(Tipo tipo) {
        List<Caja> out = new ArrayList<>();
        try {
            Optional<Resource> res = Minecraft.getInstance().getResourceManager()
                    .getResource(NavesMod.id("modelos/" + tipo.modelo + ".json"));
            if (res.isEmpty()) return out;
            try (Reader r = res.get().openAsReader()) {
                JsonObject root = JsonParser.parseReader(r).getAsJsonObject();
                float v = root.get("voxel").getAsFloat();
                for (JsonElement e : root.getAsJsonArray("boxes")) {
                    JsonArray a = e.getAsJsonArray();
                    String c = a.get(6).getAsString();
                    int rgb = Integer.parseInt(c.substring(1), 16);
                    out.add(new Caja(a.get(0).getAsFloat() * v, a.get(1).getAsFloat() * v, a.get(2).getAsFloat() * v,
                            a.get(3).getAsFloat() * v, a.get(4).getAsFloat() * v, a.get(5).getAsFloat() * v,
                            (rgb >> 16) & 255, (rgb >> 8) & 255, rgb & 255, a.get(7).getAsInt() != 0));
                }
            }
        } catch (Exception ex) {
            NavesMod.LOGGER.error("[Naves] No se pudo leer el modelo {}", tipo.modelo, ex);
        }
        return out;
    }

    /** Dibuja todas las cajas. brillo: multiplicador de las partes luminosas (motores). */
    public static void render(Tipo tipo, PoseStack.Pose pose, VertexConsumer vc, int luz, float brillo) {
        for (Caja c : get(tipo)) {
            int l = c.luz() ? LightTexture.FULL_BRIGHT : luz;
            int r = c.r(), g = c.g(), b = c.b();
            if (c.luz()) {
                r = Math.min(255, (int) (r * brillo));
                g = Math.min(255, (int) (g * brillo));
                b = Math.min(255, (int) (b * brillo));
            }
            caja(pose, vc, c.x1(), c.y1(), c.z1(), c.x2(), c.y2(), c.z2(), r, g, b, l);
        }
    }

    private static void caja(PoseStack.Pose p, VertexConsumer vc, float x1, float y1, float z1, float x2, float y2, float z2,
                             int r, int g, int b, int l) {
        // arriba
        quad(p, vc, x1, y2, z1, x1, y2, z2, x2, y2, z2, x2, y2, z1, 0, 1, 0, r, g, b, l);
        // abajo
        quad(p, vc, x1, y1, z1, x2, y1, z1, x2, y1, z2, x1, y1, z2, 0, -1, 0, r, g, b, l);
        // delante (+z)
        quad(p, vc, x1, y1, z2, x2, y1, z2, x2, y2, z2, x1, y2, z2, 0, 0, 1, r, g, b, l);
        // detras (-z)
        quad(p, vc, x2, y1, z1, x1, y1, z1, x1, y2, z1, x2, y2, z1, 0, 0, -1, r, g, b, l);
        // derecha (+x)
        quad(p, vc, x2, y1, z2, x2, y1, z1, x2, y2, z1, x2, y2, z2, 1, 0, 0, r, g, b, l);
        // izquierda (-x)
        quad(p, vc, x1, y1, z1, x1, y1, z2, x1, y2, z2, x1, y2, z1, -1, 0, 0, r, g, b, l);
    }

    private static void quad(PoseStack.Pose p, VertexConsumer vc,
                             float ax, float ay, float az, float bx, float by, float bz,
                             float cx, float cy, float cz, float dx, float dy, float dz,
                             float nx, float ny, float nz, int r, int g, int b, int l) {
        v(p, vc, ax, ay, az, 0, 0, nx, ny, nz, r, g, b, l);
        v(p, vc, bx, by, bz, 0, 1, nx, ny, nz, r, g, b, l);
        v(p, vc, cx, cy, cz, 1, 1, nx, ny, nz, r, g, b, l);
        v(p, vc, dx, dy, dz, 1, 0, nx, ny, nz, r, g, b, l);
    }

    private static void v(PoseStack.Pose p, VertexConsumer vc, float x, float y, float z, float u, float vv,
                          float nx, float ny, float nz, int r, int g, int b, int l) {
        vc.addVertex(p, x, y, z).setColor(r, g, b, 255).setUv(u, vv).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(l).setNormal(p, nx, ny, nz);
    }
}
