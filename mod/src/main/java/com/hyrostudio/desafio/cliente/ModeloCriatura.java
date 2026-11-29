package com.hyrostudio.desafio.cliente;

import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

/** Modelo genérico de las criaturas; la animación depende del tipo. */
public class ModeloCriatura<T extends Entity> extends HierarchicalModel<T> {
    private final ModelPart raiz;
    private final String tipo;
    private final Map<String, ModelPart> cache = new HashMap<>();

    public ModeloCriatura(ModelPart raiz, String tipo, Function<ResourceLocation, RenderType> render) {
        super(render);
        this.raiz = raiz;
        this.tipo = tipo;
    }

    @Override public ModelPart root() { return raiz; }

    private ModelPart p(String n) {
        return cache.computeIfAbsent(n, k -> raiz.getAllParts().filter(x -> x.hasChild(k)).findFirst().map(x -> x.getChild(k)).orElse(null));
    }

    private void rot(String n, float x, float y, float z) {
        ModelPart m = p(n);
        if (m != null) { m.xRot += x; m.yRot += y; m.zRot += z; }
    }

    @Override
    public void setupAnim(T e, float ls, float lsa, float age, float yaw, float pitch) {
        raiz.getAllParts().forEach(ModelPart::resetPose);
        float pierna = Mth.cos(ls * 0.6662F) * 1.2F * lsa;
        float golpe = attackTime > 0 ? Mth.sin(attackTime * Mth.PI) : 0;
        float cabY = yaw * Mth.DEG_TO_RAD, cabX = pitch * Mth.DEG_TO_RAD;
        switch (tipo) {
            case "oni", "tengu", "kappa", "gaki" -> {
                rot("cabeza", cabX, cabY, 0);
                rot("pierna_d", pierna, 0, 0);
                rot("pierna_i", -pierna, 0, 0);
                rot("brazo_d", -pierna * 0.8F - golpe * 1.9F, 0, 0);
                rot("brazo_i", pierna * 0.8F, 0, 0);
                rot("cuerpo", 0, 0, Mth.sin(age * 0.08F) * 0.02F);
                if (tipo.equals("tengu")) {
                    float ala = 0.35F + Mth.sin(age * 0.25F) * 0.25F;
                    rot("ala_d", 0, -ala, 0);
                    rot("ala_i", 0, ala, 0);
                }
                if (tipo.equals("gaki")) {
                    rot("brazo_d", 0, 0, Mth.sin(age * 0.1F) * 0.1F);
                    rot("brazo_i", 0, 0, -Mth.sin(age * 0.1F) * 0.1F);
                }
            }
            case "yurei" -> {
                float flota = Mth.sin(age * 0.1F) * 1.5F;
                ModelPart c = p("cuerpo"), h = p("cabeza");
                if (c != null) c.y -= flota + 2;
                if (h != null) { h.y -= flota + 2; h.xRot += cabX; h.yRot += cabY; }
                for (String b : new String[]{"brazo_d", "brazo_i"}) {
                    ModelPart m = p(b);
                    if (m != null) { m.y -= flota + 2; m.xRot += Mth.sin(age * 0.07F) * 0.08F - golpe; }
                }
            }
            case "jorogumo" -> {
                rot("cabeza", cabX * 0.5F, cabY, 0);
                rot("torso", 0, cabY * 0.3F, 0);
                rot("brazo_d", -golpe * 1.5F, 0, Mth.sin(age * 0.1F) * 0.05F);
                rot("brazo_i", -golpe * 1.5F, 0, -Mth.sin(age * 0.1F) * 0.05F);
                for (int k = 0; k < 4; k++) {
                    float paso = Mth.sin(ls * 0.9F + k * 1.6F) * 0.45F * lsa + Mth.sin(age * 0.05F + k) * 0.03F;
                    rot("pata_d" + k, 0, paso * 0.6F, paso);
                    rot("pata_i" + k, 0, paso * 0.6F, -paso);
                }
                rot("abdomen", Mth.sin(age * 0.06F) * 0.03F, 0, 0);
            }
            case "tamamo" -> {
                rot("cabeza", cabX, cabY, 0);
                rot("pata_dd", pierna, 0, 0); rot("pata_it", pierna, 0, 0);
                rot("pata_id", -pierna, 0, 0); rot("pata_dt", -pierna, 0, 0);
                for (int k = 0; k < 9; k++) {
                    float abanico = (-60 + k * 15) * Mth.DEG_TO_RAD;
                    rot("cola" + k, 0.55F + Mth.sin(age * 0.09F + k * 0.7F) * 0.18F + golpe * 0.3F,
                            abanico + Mth.sin(age * 0.11F + k) * 0.12F, 0);
                }
            }
            case "orochi" -> {
                for (int i = 0; i < 8; i++) {
                    float a = Mth.TWO_PI * i / 8F;
                    float ola = Mth.sin(age * 0.05F + i * 0.9F);
                    rot("cuello" + i + "_0", 0.38F + ola * 0.12F + golpe * 0.2F, -(a + Mth.HALF_PI) + Mth.sin(age * 0.03F + i) * 0.1F, 0);
                    rot("cuello" + i + "_1", 0.22F + Mth.sin(age * 0.06F + i) * 0.12F, 0, Mth.sin(age * 0.04F + i) * 0.08F);
                    rot("cuello" + i + "_2", 0.18F + Mth.sin(age * 0.07F + i * 1.3F) * 0.14F, 0, 0);
                    rot("cabeza" + i, -0.75F + cabX * 0.5F + Mth.sin(age * 0.08F + i) * 0.1F - golpe * 0.4F, 0, 0);
                    rot("mandibula" + i, 0.25F + Math.max(0, Mth.sin(age * 0.15F + i * 2.1F)) * 0.45F + golpe * 0.5F, 0, 0);
                }
            }
            default -> {}
        }
    }
}
