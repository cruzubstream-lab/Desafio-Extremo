package com.hyrostudio.naves.cliente;

import com.hyrostudio.naves.dragon.DragonEntity;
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

/** Dragones voxel: 7 tipos x 13 niveles. Patas, cola, cabeza y alas animadas; alas abiertas al volar. */
public class DragonRenderer extends EntityRenderer<DragonEntity> {
    public DragonRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.shadowRadius = 0.6F;
    }

    @Override
    public void render(DragonEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
        ModeloVoxel m = ModeloVoxel.get("dragon_" + e.tipo().id + "_" + e.nivel());
        float s = e.getScale();
        this.shadowRadius = 0.6F * s;
        ps.pushPose();
        float cuerpo = Mth.rotLerp(pt, e.yBodyRotO, e.yBodyRot);
        ps.mulPose(Axis.YP.rotationDegrees(-cuerpo));
        float t = e.tickCount + pt;
        if (e.deathTime > 0) {
            float f = Math.min(1F, Mth.sqrt((e.deathTime + pt - 1F) / 20F * 1.6F));
            ps.mulPose(Axis.ZP.rotationDegrees(f * 90F));
        }
        ps.scale(s, s, s);
        boolean volando = e.volando();
        boolean sentado = e.isInSittingPose();
        if (volando) {
            ps.translate(0, Mth.sin(t * 0.12F) * 0.06F, 0);
            ps.mulPose(Axis.XP.rotationDegrees(Mth.clamp(e.getXRot(), -30F, 30F) * 0.6F));
        } else if (sentado) {
            ps.translate(0, -0.12F, 0);
            ps.mulPose(Axis.XP.rotationDegrees(-14F));
        }
        int overlay = OverlayTexture.pack(0, OverlayTexture.v(e.hurtTime > 0 || e.deathTime > 0));
        VertexConsumer vc = buf.getBuffer(RenderType.entityCutoutNoCull(MobVoxelRenderer.PIEL));
        float pos = e.walkAnimation.position(pt);
        float vel = Math.min(1F, e.walkAnimation.speed(pt));
        float brillo = 1F + Mth.sin(t * 0.15F) * 0.15F;

        m.render(ps.last(), vc, light, overlay, brillo, 0);
        // patas
        for (int g = 1; g <= 2; g++) {
            float fase = g == 1 ? 0F : Mth.PI;
            ps.pushPose();
            if (volando) {
                ps.translate(0, 0.05F, -0.04F);
            } else if (!sentado) {
                ps.translate(0, Math.max(0F, Mth.sin(pos * 1.2F + fase)) * 0.07F * vel, Mth.cos(pos * 1.2F + fase) * 0.09F * vel);
            }
            m.render(ps.last(), vc, light, overlay, brillo, g);
            ps.popPose();
        }
        // alas: plegadas y respirando; abiertas y aleteando al volar
        for (int g = 9; g <= 10; g++) {
            float[] p = m.pivote(g);
            float lado = g == 10 ? -1F : 1F;   // 10 = ala derecha (x+)
            float ang = volando ? 62F + Mth.sin(t * 0.42F) * 28F : 4F + Mth.sin(t * 0.06F) * 4F + vel * 6F;
            ps.pushPose();
            ps.translate(p[0], p[1], p[2]);
            ps.mulPose(Axis.ZP.rotationDegrees(lado * ang));
            if (volando) ps.mulPose(Axis.XP.rotationDegrees(-18F));
            ps.translate(-p[0], -p[1], -p[2]);
            m.render(ps.last(), vc, light, overlay, brillo, g);
            ps.popPose();
        }
        // cola
        {
            float[] p = m.pivote(3);
            ps.pushPose();
            ps.translate(p[0], p[1], p[2]);
            ps.mulPose(Axis.YP.rotationDegrees(Mth.sin(t * 0.1F) * 10F + Mth.sin(pos * 0.6F) * 6F * vel));
            ps.mulPose(Axis.XP.rotationDegrees(volando ? 8F : Mth.sin(t * 0.07F) * 4F));
            ps.translate(-p[0], -p[1], -p[2]);
            m.render(ps.last(), vc, light, overlay, brillo, 3);
            ps.popPose();
        }
        // cabeza y cuello (mira hacia donde mira el dragón; cabezazo al atacar)
        float[] hp = m.pivote(13);
        float cabezaY = Mth.clamp(Mth.wrapDegrees(Mth.rotLerp(pt, e.yHeadRotO, e.yHeadRot) - cuerpo), -40F, 40F);
        float cabezaX = Mth.clamp(Mth.lerp(pt, e.xRotO, e.getXRot()), -30F, 30F) * 0.6F
                + (e.swinging ? 25F * Mth.sin(e.getAttackAnim(pt) * Mth.PI) : 0F) + Mth.sin(t * 0.08F) * 1.5F;
        ps.pushPose();
        ps.translate(hp[0], hp[1], hp[2]);
        ps.mulPose(Axis.YP.rotationDegrees(-cabezaY));
        ps.mulPose(Axis.XP.rotationDegrees(cabezaX));
        ps.translate(-hp[0], -hp[1], -hp[2]);
        m.render(ps.last(), vc, light, overlay, brillo, 13);
        // gorro de Navidad (al final: pedir otro buffer cierra el del cuerpo)
        if (m.gorro != null && !e.isInvisible()) {
            ps.pushPose();
            ps.translate(m.gorro[0], m.gorro[1], m.gorro[2]);
            ps.mulPose(Axis.YP.rotationDegrees(180F));
            GorroNavidad.gorro(ps.last(), buf.getBuffer(RenderType.entityCutoutNoCull(GorroNavidad.TEXTURA)), light, overlay,
                    m.gorro[3], GorroNavidad.variante(e.getUUID()));
            ps.popPose();
        }
        ps.popPose();
        ps.popPose();
        super.render(e, yaw, pt, ps, buf, light);
    }

    @Override
    public ResourceLocation getTextureLocation(DragonEntity e) {
        return MobVoxelRenderer.PIEL;
    }
}
