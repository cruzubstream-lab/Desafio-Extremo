package com.hyrostudio.hyromenus.client.navidad;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.AgeableListModel;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HeadedModel;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.lang.reflect.Method;

/** Capa para todos los mobs: textura de mutacion (si esta mutado) + gorro y bufanda de Navidad en la cabeza. */
public class CapaNavidad<T extends LivingEntity, M extends EntityModel<T>> extends RenderLayer<T, M> {
    private static Method headParts;

    public CapaNavidad(RenderLayerParent<T, M> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack ps, MultiBufferSource buf, int luz, T e, float limb, float limbAmt, float pt, float age, float headYaw, float headPitch) {
        if (e.isInvisible()) return;
        M modelo = getParentModel();
        // 1) mutacion: el mismo modelo otra vez con venas brillantes del color de la mutacion
        int color = ClienteMobs.color(e.getId());
        if (color != 0) {
            float pulso = 0.65F + 0.35F * (float) Math.sin(age * 0.15F);
            int a = (int) (pulso * 255) << 24;
            VertexConsumer vc = buf.getBuffer(RenderType.entityTranslucentEmissive(ClienteMobs.PATRON));
            modelo.renderToBuffer(ps, vc, luz, OverlayTexture.NO_OVERLAY, a | (color & 0xFFFFFF));
        }
        if (!ClienteMobs.gorros()) return;
        // 2) gorro de Navidad pegado a la cabeza (sigue sus giros)
        ps.pushPose();
        float[] b = cabeza(modelo, ps);
        if (b == null) {
            ps.popPose();
            return;
        }
        float w = (b[3] - b[0]) / 16F, alto = (b[4] - b[1]) / 16F;
        ps.translate((b[0] + b[3]) / 32F, b[1] / 16F, (b[2] + b[5]) / 32F);
        ps.scale(1F, -1F, 1F);
        int var = GorroNavidad.variante(e.getUUID());
        VertexConsumer vc = buf.getBuffer(RenderType.entityCutoutNoCull(GorroNavidad.TEXTURA));
        int ov = OverlayTexture.pack(0, OverlayTexture.v(e.hurtTime > 0 || e.deathTime > 0));
        GorroNavidad.gorro(ps.last(), vc, luz, ov, w, var);
        if (!e.isBaby()) GorroNavidad.bufanda(ps.last(), vc, luz, ov, w, alto, var);
        ps.popPose();
        ClienteMobs.DIBUJADOS.add(e.getId());
    }

    /** Lleva la pose al espacio de la cabeza y devuelve sus limites en pixeles {minX,minY,minZ,maxX,maxY,maxZ}. */
    private static float[] cabeza(EntityModel<?> m, PoseStack ps) {
        ModelPart head = null;
        if (m instanceof HeadedModel hm) head = hm.getHead();
        else if (m instanceof AgeableListModel<?> am) {
            try {
                if (headParts == null) {
                    headParts = AgeableListModel.class.getDeclaredMethod("headParts");
                    headParts.setAccessible(true);
                }
                Iterable<?> it = (Iterable<?>) headParts.invoke(am);
                for (Object o : it) { head = (ModelPart) o; break; }
            } catch (Exception ignored) {}
        }
        if (head != null) {
            if (!head.visible) return null;
            float[] b = limites(head, "");
            if (b == null) return null;
            head.translateAndRotate(ps);
            return b;
        }
        if (m instanceof HierarchicalModel<?> hm) {
            ModelPart root = hm.root();
            final String[] ruta = {null};
            final Matrix4f[] mat = {null};
            final Matrix3f[] nor = {null};
            root.visit(new PoseStack(), (pose, path, idx, cube) -> {
                if (ruta[0] == null && (path.endsWith("/head") || path.equals("head"))) {
                    ruta[0] = path;
                    mat[0] = new Matrix4f(pose.pose());
                    nor[0] = new Matrix3f(pose.normal());
                }
            });
            if (ruta[0] == null) return null;
            float[] b = limites(root, ruta[0]);
            if (b == null) return null;
            ps.last().pose().mul(mat[0]);
            ps.last().normal().mul(nor[0]);
            return b;
        }
        return null;
    }

    private static float[] limites(ModelPart parte, String ruta) {
        float[] b = {Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
        boolean[] hay = {false};
        parte.visit(new PoseStack(), (pose, path, idx, cube) -> {
            if (!path.equals(ruta)) return;
            hay[0] = true;
            b[0] = Math.min(b[0], cube.minX); b[1] = Math.min(b[1], cube.minY); b[2] = Math.min(b[2], cube.minZ);
            b[3] = Math.max(b[3], cube.maxX); b[4] = Math.max(b[4], cube.maxY); b[5] = Math.max(b[5], cube.maxZ);
        });
        return hay[0] ? b : null;
    }
}
