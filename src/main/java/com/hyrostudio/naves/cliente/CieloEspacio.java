package com.hyrostudio.naves.cliente;

import com.hyrostudio.naves.NaveEntity;
import com.hyrostudio.naves.NavesMod;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** Cielo del espacio: estrellas, sol y el planeta (Tierra o Venus) visto desde la orbita. */
public class CieloEspacio extends DimensionSpecialEffects {
    public static final ResourceLocation TIERRA = NavesMod.id("textures/cielo/tierra.png");
    public static final ResourceLocation VENUS = NavesMod.id("textures/cielo/venus.png");
    private static final float R = 60F;
    private static final Vec3 SOL = new Vec3(0.55, 0.45, 0.70).normalize();

    private float[] estrellas;

    public CieloEspacio() {
        super(Float.NaN, false, SkyType.NONE, false, true);
    }

    @Override
    public Vec3 getBrightnessDependentFogColor(Vec3 color, float brightness) {
        return new Vec3(0.0, 0.0, 0.01);
    }

    @Override
    public boolean isFoggyAt(int x, int z) {
        return false;
    }

    /** Que planeta se ve y a que distancia, segun la fase del viaje. */
    private record Vista(ResourceLocation tex, float dist, float giro, float yaw) {}

    private static Vista vista(float pt) {
        Minecraft mc = Minecraft.getInstance();
        float giro = (mc.level == null ? 0 : (mc.level.getGameTime() + pt)) * 0.0006F;
        float yaw = mc.player != null && mc.player.getVehicle() != null ? mc.player.getVehicle().getYRot() : 0F;
        if (mc.player != null && mc.player.getVehicle() instanceof NaveEntity nave && nave.fase() == NaveEntity.ESPACIO) {
            float p = (nave.ptick() + pt) / NaveEntity.T_ESPACIO;
            boolean aVenus = nave.destino() == NaveEntity.DEST_VENUS;
            ResourceLocation origen = aVenus ? TIERRA : VENUS, destino = aVenus ? VENUS : TIERRA;
            if (p < 0.45F) return new Vista(origen, 4F + p / 0.45F * 46F, giro, yaw);
            if (p < 0.55F) return null;
            return new Vista(destino, 50F - (p - 0.55F) / 0.45F * 46F, giro, yaw);
        }
        return new Vista(TIERRA, 6F, giro, yaw);
    }

    @Override
    public boolean renderSky(ClientLevel level, int ticks, float partialTick, Matrix4f modelView, Camera camera,
                             Matrix4f projection, boolean isFoggy, Runnable setupFog) {
        PoseStack ps = new PoseStack();
        ps.mulPose(modelView);
        Matrix4f m = ps.last().pose();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        dibujarEstrellas(m);
        dibujarSol(m);
        Vista v = vista(partialTick);
        if (v != null) dibujarPlaneta(m, v);

        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        return true;
    }

    // ------------------------------------------------------------------ estrellas y sol

    private void dibujarEstrellas(Matrix4f m) {
        if (estrellas == null) {
            RandomSource r = RandomSource.create(4242L);
            estrellas = new float[2500 * 5];
            for (int i = 0; i < 2500; i++) {
                double x, y, z, d;
                do {
                    x = r.nextFloat() * 2 - 1; y = r.nextFloat() * 2 - 1; z = r.nextFloat() * 2 - 1;
                    d = x * x + y * y + z * z;
                } while (d < 0.01 || d > 1);
                d = Math.sqrt(d);
                estrellas[i * 5] = (float) (x / d * 100);
                estrellas[i * 5 + 1] = (float) (y / d * 100);
                estrellas[i * 5 + 2] = (float) (z / d * 100);
                estrellas[i * 5 + 3] = 0.12F + r.nextFloat() * 0.22F;
                estrellas[i * 5 + 4] = 0.45F + r.nextFloat() * 0.55F;
            }
        }
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (int i = 0; i < estrellas.length; i += 5) {
            float x = estrellas[i], y = estrellas[i + 1], z = estrellas[i + 2], s = estrellas[i + 3], a = estrellas[i + 4];
            Vec3 n = new Vec3(x, y, z).normalize();
            Vec3 u = Math.abs(n.y) < 0.9 ? n.cross(new Vec3(0, 1, 0)).normalize() : n.cross(new Vec3(1, 0, 0)).normalize();
            Vec3 w = n.cross(u).normalize();
            int b = (int) (255 * a);
            float tint = (i % 7 == 0) ? 0.8F : 1F;
            quadColor(bb, m, x, y, z, u.scale(s), w.scale(s), (int) (b * tint), (int) (b * (i % 5 == 0 ? 0.9F : 1F)), b, b);
        }
        dibujar(bb);
    }

    private void dibujarSol(Matrix4f m) {
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        Vec3 c = SOL.scale(90);
        Vec3 u = SOL.cross(new Vec3(0, 1, 0)).normalize();
        Vec3 w = SOL.cross(u).normalize();
        BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        quadColor(bb, m, (float) c.x, (float) c.y, (float) c.z, u.scale(16), w.scale(16), 255, 200, 120, 40);
        quadColor(bb, m, (float) c.x, (float) c.y, (float) c.z, u.scale(8), w.scale(8), 255, 230, 170, 110);
        quadColor(bb, m, (float) c.x, (float) c.y, (float) c.z, u.scale(3.2), w.scale(3.2), 255, 255, 240, 255);
        dibujar(bb);
        RenderSystem.defaultBlendFunc();
    }

    private static void quadColor(BufferBuilder bb, Matrix4f m, float x, float y, float z, Vec3 u, Vec3 w, int r, int g, int b, int a) {
        bb.addVertex(m, (float) (x - u.x - w.x), (float) (y - u.y - w.y), (float) (z - u.z - w.z)).setColor(r, g, b, a);
        bb.addVertex(m, (float) (x + u.x - w.x), (float) (y + u.y - w.y), (float) (z + u.z - w.z)).setColor(r, g, b, a);
        bb.addVertex(m, (float) (x + u.x + w.x), (float) (y + u.y + w.y), (float) (z + u.z + w.z)).setColor(r, g, b, a);
        bb.addVertex(m, (float) (x - u.x + w.x), (float) (y - u.y + w.y), (float) (z - u.z + w.z)).setColor(r, g, b, a);
    }

    private static void dibujar(BufferBuilder bb) {
        MeshData mesh = bb.build();
        if (mesh != null) BufferUploader.drawWithShader(mesh);
    }

    // ------------------------------------------------------------------ planeta

    private static final int LON = 72, LAT = 36;
    private static final float INCL = (float) Math.toRadians(23);

    /** Punto de la esfera (lat/lon en radianes) ya girado e inclinado, relativo al centro. */
    private static Vec3 punto(double lat, double lon, float radio, float giro) {
        double l = lon + giro;
        double x = Math.cos(lat) * Math.cos(l), y = Math.sin(lat), z = Math.cos(lat) * Math.sin(l);
        // inclinacion del eje (alrededor de X)
        double y2 = y * Math.cos(INCL) - z * Math.sin(INCL);
        double z2 = y * Math.sin(INCL) + z * Math.cos(INCL);
        return new Vec3(x * radio, y2 * radio, z2 * radio);
    }

    private static final java.util.Map<ResourceLocation, int[][]> COLORES = new java.util.HashMap<>();
    private static final int MW = 256, MH = 128;

    /** Colores del planeta leidos de la imagen (se pintan en los vertices; no depende de texturas). */
    private static int[][] colores(ResourceLocation tex) {
        return COLORES.computeIfAbsent(tex, t -> {
            int[][] c = new int[MH + 1][MW + 1];
            try {
                var res = Minecraft.getInstance().getResourceManager().getResource(t);
                if (res.isPresent()) {
                    try (var in = res.get().open(); com.mojang.blaze3d.platform.NativeImage img = com.mojang.blaze3d.platform.NativeImage.read(in)) {
                        for (int i = 0; i <= MH; i++) {
                            for (int j = 0; j <= MW; j++) {
                                int x = Math.min(img.getWidth() - 1, j * img.getWidth() / MW);
                                int y = Math.min(img.getHeight() - 1, i * img.getHeight() / MH);
                                int abgr = img.getPixelRGBA(x, y);
                                c[i][j] = ((abgr & 0xFF) << 16) | (abgr & 0xFF00) | ((abgr >> 16) & 0xFF);
                            }
                        }
                    }
                }
            } catch (Exception e) {
                NavesMod.LOGGER.error("[Naves] no se pudo leer {}", t, e);
            }
            return c;
        });
    }

    private void dibujarPlaneta(Matrix4f m, Vista v) {
        double ry = Math.toRadians(v.yaw());
        Vec3 dir = new Vec3(-Math.sin(ry) * 0.85, -1.0, Math.cos(ry) * 0.85).normalize();
        Vec3 centro = dir.scale(R + v.dist());
        int[][] col = colores(v.tex());
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.defaultBlendFunc();
        BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (int i = 0; i < MH; i++) {
            double la1 = Math.PI / 2 - Math.PI * i / MH, la2 = Math.PI / 2 - Math.PI * (i + 1) / MH;
            for (int j = 0; j < MW; j++) {
                double lo1 = 2 * Math.PI * j / MW, lo2 = 2 * Math.PI * (j + 1) / MW;
                Vec3 a = punto(la1, lo1, R, v.giro()), b = punto(la2, lo1, R, v.giro()),
                        c = punto(la2, lo2, R, v.giro()), d = punto(la1, lo2, R, v.giro());
                Vec3 mid = a.add(c).scale(0.5);
                if (mid.normalize().dot(mid.add(centro).scale(-1).normalize()) < -0.02) continue;
                vc(bb, m, a, centro, col[i][j]);
                vc(bb, m, b, centro, col[i + 1][j]);
                vc(bb, m, c, centro, col[i + 1][j + 1]);
                vc(bb, m, d, centro, col[i][j + 1]);
            }
        }
        dibujar(bb);

        // atmosfera: halo azul (o amarillento en Venus) en el borde
        boolean venus = v.tex().equals(VENUS);
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        float ra = R * 1.035F;
        bb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (int i = 0; i < LAT; i++) {
            double la1 = Math.PI / 2 - Math.PI * i / LAT, la2 = Math.PI / 2 - Math.PI * (i + 1) / LAT;
            for (int j = 0; j < LON; j++) {
                double lo1 = 2 * Math.PI * j / LON, lo2 = 2 * Math.PI * (j + 1) / LON;
                Vec3[] q = {punto(la1, lo1, ra, 0), punto(la2, lo1, ra, 0), punto(la2, lo2, ra, 0), punto(la1, lo2, ra, 0)};
                Vec3 mid = q[0].add(q[2]).scale(0.5);
                if (mid.normalize().dot(mid.add(centro).scale(-1).normalize()) < -0.05) continue;
                for (Vec3 p : q) {
                    Vec3 n = p.normalize();
                    Vec3 pw = p.add(centro);
                    double borde = 1 - Math.max(0, n.dot(pw.scale(-1).normalize()));
                    double luz = 0.35 + 0.65 * Math.max(0, n.dot(SOL));
                    int a = (int) (Math.pow(borde, 3) * 230 * luz);
                    if (venus) bb.addVertex(m, (float) pw.x, (float) pw.y, (float) pw.z).setColor(255, 190, 110, a);
                    else bb.addVertex(m, (float) pw.x, (float) pw.y, (float) pw.z).setColor(90, 170, 255, a);
                }
            }
        }
        dibujar(bb);
        RenderSystem.defaultBlendFunc();
    }

    private static void vc(BufferBuilder bb, Matrix4f m, Vec3 p, Vec3 centro, int rgb) {
        Vec3 n = p.normalize();
        double luz = 0.10 + 0.95 * Math.max(0, n.dot(SOL));
        Vec3 w = p.add(centro);
        int r = (int) Math.min(255, ((rgb >> 16) & 255) * luz), g = (int) Math.min(255, ((rgb >> 8) & 255) * luz),
                b = (int) Math.min(255, (rgb & 255) * luz);
        bb.addVertex(m, (float) w.x, (float) w.y, (float) w.z).setColor(r, g, b, 255);
    }

    private static void vt(BufferBuilder bb, Matrix4f m, Vec3 p, Vec3 centro, float u, float v) {
        Vec3 n = p.normalize();
        double luz = 0.12 + 0.88 * Math.max(0, n.dot(SOL));
        int c = (int) (255 * Math.min(1, luz * 1.05));
        Vec3 w = p.add(centro);
        bb.addVertex(m, (float) w.x, (float) w.y, (float) w.z).setUv(u, v).setColor(c, c, c, 255);
    }
}
