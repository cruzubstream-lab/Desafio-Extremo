package com.hyrostudio.naves.cliente;

import com.hyrostudio.naves.NaveEntity;
import com.hyrostudio.naves.NavesMod;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class NaveRenderer extends EntityRenderer<NaveEntity> {
    public static final ResourceLocation BLANCO = NavesMod.id("textures/entity/panel.png");

    public NaveRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.shadowRadius = 0F; // sin sombra redonda: con shaders la sombra sale con la forma real de la nave
    }

    @Override
    public void render(NaveEntity nave, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
        ps.pushPose();
        ps.mulPose(Axis.YP.rotationDegrees(-yaw));
        int fase = nave.fase();
        float t = nave.ptick() + pt;
        float brillo = 0.55F;
        switch (fase) {
            case NaveEntity.CUENTA -> {
                float k = t / NaveEntity.T_CUENTA * 0.04F;
                ps.translate(Mth.sin(t * 2.1F) * k, Mth.sin(t * 3.3F) * k * 0.5F, Mth.cos(t * 1.7F) * k);
                brillo = 0.6F + t / NaveEntity.T_CUENTA * 0.6F;
            }
            case NaveEntity.DESPEGUE -> {
                float k = Math.max(0.01F, 0.05F - t / NaveEntity.T_DESPEGUE * 0.04F);
                ps.translate(Mth.sin(t * 2.7F) * k, 0, Mth.cos(t * 2.3F) * k);
                ps.mulPose(Axis.XP.rotationDegrees(Math.min(12F, t * 0.08F)));
                brillo = 1.3F;
            }
            case NaveEntity.ESPACIO -> {
                ps.translate(0, Mth.sin(t * 0.05F) * 0.15F, 0);
                ps.mulPose(Axis.ZP.rotationDegrees(Mth.sin(t * 0.03F) * 3F));
                ps.mulPose(Axis.XP.rotationDegrees(Mth.sin(t * 0.021F) * 2F));
                brillo = 1.2F + Mth.sin(t * 0.4F) * 0.1F;
            }
            case NaveEntity.DESCENSO -> {
                ps.translate(Mth.sin(t * 2.9F) * 0.02F, 0, Mth.cos(t * 2.5F) * 0.02F);
                ps.mulPose(Axis.XP.rotationDegrees(-Math.max(0F, 6F - t * 0.05F)));
                brillo = 1.1F;
            }
            default -> {}
        }
        int l = nave.level().dimension() == NavesMod.ESPACIO ? LightTexture.FULL_BRIGHT : light;
        ModeloVoxel m = ModeloVoxel.get(nave.tipo.modelo);
        var vc = buf.getBuffer(RenderType.entityCutoutNoCull(BLANCO));
        int ov = OverlayTexture.NO_OVERLAY;
        float vida = nave.tickCount + pt;
        boolean tripulada = !nave.getPassengers().isEmpty();
        m.render(ps.last(), vc, l, ov, brillo, 0);
        // tren de aterrizaje: se recoge al despegar y baja al aterrizar
        float tren = tren(nave, t);
        ps.pushPose();
        ps.translate(0, tren * 0.8F, 0);
        m.render(ps.last(), vc, l, ov, brillo, 5);
        ps.popPose();
        // radar / antena giratoria
        float[] pv = m.pivote(6);
        ps.pushPose();
        ps.translate(pv[0], pv[1], pv[2]);
        ps.mulPose(Axis.YP.rotationDegrees(vida * (fase == NaveEntity.PARADA ? 3F : 9F)));
        ps.translate(-pv[0], -pv[1], -pv[2]);
        m.render(ps.last(), vc, l, ov, 1.3F, 6);
        ps.popPose();
        // luces de posicion que parpadean
        boolean on = ((long) vida + nave.getId() * 7L) % 30 < 7;
        m.render(ps.last(), vc, l, ov, on ? 1.8F : 0.25F, 7);
        // motores: laten (al ralenti si hay tripulacion)
        float base = fase == NaveEntity.PARADA ? (tripulada ? 0.85F : 0.35F) : 1.4F;
        m.render(ps.last(), vc, l, ov, base * (1F + 0.22F * Mth.sin(vida * (fase == NaveEntity.PARADA ? 0.15F : 0.6F))), 8);
        ps.popPose();
        super.render(nave, yaw, pt, ps, buf, light);
    }

    /** 0 = tren bajado, 1 = recogido. */
    private static float tren(NaveEntity nave, float t) {
        return switch (nave.fase()) {
            case NaveEntity.DESPEGUE -> Mth.clamp((t - 20F) / 30F, 0F, 1F);
            case NaveEntity.ESPACIO -> 1F;
            case NaveEntity.DESCENSO -> Mth.clamp((float) (nave.getY() - nave.suelo()) / 25F, 0F, 1F);
            default -> 0F;
        };
    }

    @Override
    public boolean shouldRender(NaveEntity nave, Frustum frustum, double x, double y, double z) {
        return true;
    }

    @Override
    public ResourceLocation getTextureLocation(NaveEntity nave) {
        return BLANCO;
    }
}
