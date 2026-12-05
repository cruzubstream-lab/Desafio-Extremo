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
        this.shadowRadius = 2.0F;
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
        ModeloVoxel.get(nave.tipo.modelo).render(ps.last(), buf.getBuffer(RenderType.entityCutoutNoCull(BLANCO)), l, OverlayTexture.NO_OVERLAY, brillo, -1);
        ps.popPose();
        super.render(nave, yaw, pt, ps, buf, light);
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
