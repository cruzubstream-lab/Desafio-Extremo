package com.hyrostudio.naves.cliente;

import com.hyrostudio.naves.NavesMod;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;

/** Render de los mobs de Venus con modelos voxel animados (patas, cola, tentaculos). */
public class MobVoxelRenderer<T extends Mob> extends EntityRenderer<T> {
    public static final ResourceLocation PIEL = NavesMod.id("textures/entity/piel.png");
    private final String modelo;
    private final float escala;
    private final boolean flota;

    public MobVoxelRenderer(EntityRendererProvider.Context ctx, String modelo, float escala, float sombra, boolean flota) {
        super(ctx);
        this.modelo = modelo;
        this.escala = escala;
        this.flota = flota;
        this.shadowRadius = sombra;
    }

    @Override
    public void render(T e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
        ModeloVoxel m = ModeloVoxel.get(modelo);
        ps.pushPose();
        float cuerpo = Mth.rotLerp(pt, e.yBodyRotO, e.yBodyRot);
        ps.mulPose(Axis.YP.rotationDegrees(-cuerpo));
        float t = e.tickCount + pt;
        if (e.deathTime > 0) {
            float f = Math.min(1F, Mth.sqrt((e.deathTime + pt - 1F) / 20F * 1.6F));
            ps.mulPose(Axis.ZP.rotationDegrees(f * 90F));
        }
        if (flota) ps.translate(0, Mth.sin(t * 0.08F) * 0.12F, 0);
        ps.scale(escala, escala, escala);
        int overlay = OverlayTexture.pack(0, OverlayTexture.v(e.hurtTime > 0 || e.deathTime > 0));
        VertexConsumer vc = buf.getBuffer(RenderType.entityCutoutNoCull(PIEL));
        float pos = e.walkAnimation.position(pt);
        float vel = Math.min(1F, e.walkAnimation.speed(pt));

        m.render(ps.last(), vc, light, overlay, 1F, 0);
        // patas: dos grupos en contrafase
        for (int g = 1; g <= 2; g++) {
            float fase = g == 1 ? 0F : Mth.PI;
            ps.pushPose();
            ps.translate(0, Math.max(0F, Mth.sin(pos * 1.4F + fase)) * 0.08F * vel, Mth.cos(pos * 1.4F + fase) * 0.1F * vel);
            m.render(ps.last(), vc, light, overlay, 1F, g);
            ps.popPose();
        }
        // alas (9 y 10): aleteo; brazos (11 y 12): balanceo al caminar
        for (int g = 9; g <= 12; g++) {
            float[] p = m.pivote(g);
            if (p == null) continue;
            ps.pushPose();
            ps.translate(p[0], p[1], p[2]);
            if (g <= 10) ps.mulPose(Axis.ZP.rotationDegrees((g == 9 ? 1 : -1) * Mth.sin(t * 0.45F) * 32F));
            else ps.mulPose(Axis.XP.rotationDegrees((g == 11 ? 1 : -1) * Mth.sin(pos * 1.1F) * 28F * vel
                    + (e.isAggressive() ? -20F : 0F) + (e.swinging ? -50F * Mth.sin(e.getAttackAnim(pt) * Mth.PI) : 0F)));
            ps.translate(-p[0], -p[1], -p[2]);
            m.render(ps.last(), vc, light, overlay, 1F, g);
            ps.popPose();
        }
        // cola (3) y tentaculos (4): balanceo desde el pivote
        for (int g = 3; g <= 4; g++) {
            float[] p = m.pivote(g);
            ps.pushPose();
            ps.translate(p[0], p[1], p[2]);
            if (g == 3) ps.mulPose(Axis.XP.rotationDegrees(Mth.sin(t * 0.12F) * 7F + (e.isAggressive() ? -12F : 0F)));
            else {
                ps.mulPose(Axis.XP.rotationDegrees(Mth.sin(t * 0.13F) * 8F));
                ps.mulPose(Axis.ZP.rotationDegrees(Mth.cos(t * 0.11F) * 8F));
            }
            ps.translate(-p[0], -p[1], -p[2]);
            m.render(ps.last(), vc, light, overlay, 1.0F + Mth.sin(t * 0.2F) * 0.15F, g);
            ps.popPose();
        }
        // (al final: pedir otro buffer cierra el del cuerpo)
        // gorro de Navidad en la cabeza
        if (m.gorro != null && !e.isInvisible()) {
            ps.pushPose();
            ps.translate(m.gorro[0], m.gorro[1], m.gorro[2]);
            ps.mulPose(Axis.YP.rotationDegrees(180F));
            int var = GorroNavidad.variante(e.getUUID());
            GorroNavidad.gorro(ps.last(), buf.getBuffer(RenderType.entityCutoutNoCull(GorroNavidad.TEXTURA)), light, overlay, m.gorro[3], var);
            ps.popPose();
        }
        ps.popPose();
        super.render(e, yaw, pt, ps, buf, light);
    }

    @Override
    public ResourceLocation getTextureLocation(T e) {
        return PIEL;
    }
}
