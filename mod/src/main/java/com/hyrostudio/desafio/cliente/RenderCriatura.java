package com.hyrostudio.desafio.cliente;

import com.hyrostudio.desafio.DesafioMod;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;

/** Render de cualquier criatura del mod: modelo, textura y escala. */
public class RenderCriatura<T extends Mob> extends MobRenderer<T, ModeloCriatura<T>> {
    private final ResourceLocation textura;
    private final float escala;
    private final boolean translucido;

    public RenderCriatura(EntityRendererProvider.Context ctx, ModelLayerLocation capa, String tipo, String textura,
                          float escala, float sombra, boolean translucido) {
        super(ctx, new ModeloCriatura<>(ctx.bakeLayer(capa), tipo, translucido ? RenderType::entityTranslucent : RenderType::entityCutoutNoCull), sombra * escala);
        this.textura = DesafioMod.id("textures/entity/" + textura + ".png");
        this.escala = escala;
        this.translucido = translucido;
    }

    @Override public ResourceLocation getTextureLocation(T e) { return textura; }

    @Override
    protected void scale(T e, PoseStack pose, float pt) {
        pose.scale(escala, escala, escala);
    }

    @Override
    protected RenderType getRenderType(T e, boolean visible, boolean translucent, boolean glowing) {
        if (translucido && visible) return RenderType.entityTranslucent(textura);
        return super.getRenderType(e, visible, translucent, glowing);
    }
}
