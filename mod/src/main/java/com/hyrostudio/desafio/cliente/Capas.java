package com.hyrostudio.desafio.cliente;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;

/** GENERADO por herramientas/criaturas.py — no editar a mano. */
public final class Capas {
    private Capas() {}

    public static LayerDefinition oni() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_pierna_d = root.addOrReplaceChild("pierna_d", CubeListBuilder.create().texOffs(84, 24).addBox(-3F, 0F, -3F, 6F, 12F, 6F).texOffs(64, 76).addBox(-3F, 12F, -4F, 6F, 2F, 7F), PartPose.offset(-4F, 10F, 0F));
        PartDefinition p_pierna_i = root.addOrReplaceChild("pierna_i", CubeListBuilder.create().texOffs(0, 46).addBox(-3F, 0F, -3F, 6F, 12F, 6F).texOffs(90, 76).addBox(-3F, 12F, -4F, 6F, 2F, 7F), PartPose.offset(4F, 10F, 0F));
        PartDefinition p_cuerpo = root.addOrReplaceChild("cuerpo", CubeListBuilder.create().texOffs(48, 0).addBox(-8F, -16F, -4F, 16F, 13F, 9F).texOffs(24, 46).addBox(-9F, -3F, -5F, 18F, 7F, 11F).texOffs(22, 86).addBox(-7F, 4F, -6F, 1F, 5F, 1F).texOffs(26, 86).addBox(-3F, 4F, -6F, 1F, 5F, 1F).texOffs(30, 86).addBox(2F, 4F, -6F, 1F, 5F, 1F).texOffs(34, 86).addBox(6F, 4F, -6F, 1F, 5F, 1F).texOffs(0, 64).addBox(-9F, -3F, -5F, 18F, 1F, 11F).texOffs(44, 86).addBox(-6F, -15F, -5F, 12F, 2F, 1F), PartPose.offset(0F, 10F, 0F));
        PartDefinition p_cabeza = root.addOrReplaceChild("cabeza", CubeListBuilder.create().texOffs(44, 24).addBox(-5F, -10F, -5F, 10F, 10F, 10F).texOffs(38, 86).addBox(-1F, -6F, -6F, 2F, 3F, 1F).texOffs(82, 46).addBox(-6F, -12F, 3F, 12F, 11F, 3F).texOffs(58, 64).addBox(-6F, -12F, -4F, 12F, 2F, 10F).texOffs(116, 76).addBox(-5F, -17F, -1F, 2F, 5F, 2F).texOffs(0, 86).addBox(3F, -17F, -1F, 2F, 5F, 2F), PartPose.offset(0F, -6F, 0F));
        PartDefinition p_brazo_d = root.addOrReplaceChild("brazo_d", CubeListBuilder.create().texOffs(0, 0).addBox(-3F, -2F, -3F, 6F, 18F, 6F).texOffs(0, 76).addBox(-4F, 10F, -4F, 8F, 2F, 8F).texOffs(0, 24).addBox(-2F, 13F, -20F, 4F, 4F, 18F).texOffs(8, 86).addBox(-1F, 14F, -3F, 2F, 2F, 5F), PartPose.offset(-10F, -4F, 0F));
        PartDefinition p_brazo_i = root.addOrReplaceChild("brazo_i", CubeListBuilder.create().texOffs(24, 0).addBox(-3F, -2F, -3F, 6F, 18F, 6F).texOffs(32, 76).addBox(-4F, 10F, -4F, 8F, 2F, 8F), PartPose.offset(10F, -4F, 0F));
        return LayerDefinition.create(mesh, 128, 128);
    }

    public static LayerDefinition tengu() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_pierna_d = root.addOrReplaceChild("pierna_d", CubeListBuilder.create().texOffs(28, 18).addBox(-2F, 0F, -2F, 4F, 12F, 4F), PartPose.offset(-2F, 12F, 0F));
        PartDefinition p_pierna_i = root.addOrReplaceChild("pierna_i", CubeListBuilder.create().texOffs(44, 18).addBox(-2F, 0F, -2F, 4F, 12F, 4F), PartPose.offset(2F, 12F, 0F));
        PartDefinition p_cuerpo = root.addOrReplaceChild("cuerpo", CubeListBuilder.create().texOffs(0, 0).addBox(-5F, -12F, -3F, 10F, 12F, 6F).texOffs(32, 51).addBox(-3F, -10F, -4F, 2F, 2F, 1F).texOffs(38, 51).addBox(1F, -10F, -4F, 2F, 2F, 1F), PartPose.offset(0F, 12F, 0F));
        PartDefinition p_cabeza = root.addOrReplaceChild("cabeza", CubeListBuilder.create().texOffs(0, 35).addBox(-4F, -8F, -4F, 8F, 8F, 8F).texOffs(0, 51).addBox(-1F, -5F, -10F, 2F, 2F, 6F).texOffs(16, 51).addBox(-2F, -11F, -2F, 4F, 3F, 4F), PartPose.offset(0F, 0F, 0F));
        PartDefinition p_brazo_d = root.addOrReplaceChild("brazo_d", CubeListBuilder.create().texOffs(32, 35).addBox(-2F, -1F, -2F, 4F, 12F, 4F), PartPose.offset(-6F, 1F, 0F));
        PartDefinition p_ala_d = root.addOrReplaceChild("ala_d", CubeListBuilder.create().texOffs(32, 0).addBox(-13F, -2F, 0F, 13F, 16F, 1F), PartPose.offset(-2F, 2F, 3F));
        PartDefinition p_brazo_i = root.addOrReplaceChild("brazo_i", CubeListBuilder.create().texOffs(48, 35).addBox(-2F, -1F, -2F, 4F, 12F, 4F), PartPose.offset(6F, 1F, 0F));
        PartDefinition p_ala_i = root.addOrReplaceChild("ala_i", CubeListBuilder.create().texOffs(0, 18).addBox(0F, -2F, 0F, 13F, 16F, 1F), PartPose.offset(2F, 2F, 3F));
        return LayerDefinition.create(mesh, 64, 64);
    }

    public static LayerDefinition kappa() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_pierna_d = root.addOrReplaceChild("pierna_d", CubeListBuilder.create().texOffs(0, 42).addBox(-2F, 0F, -2F, 4F, 6F, 4F), PartPose.offset(-2F, 18F, 0F));
        PartDefinition p_pierna_i = root.addOrReplaceChild("pierna_i", CubeListBuilder.create().texOffs(16, 42).addBox(-2F, 0F, -2F, 4F, 6F, 4F), PartPose.offset(2F, 18F, 0F));
        PartDefinition p_cuerpo = root.addOrReplaceChild("cuerpo", CubeListBuilder.create().texOffs(0, 0).addBox(-5F, -10F, -3F, 10F, 10F, 6F).texOffs(0, 16).addBox(-6F, -11F, 3F, 12F, 10F, 4F).texOffs(32, 42).addBox(-4F, -9F, -4F, 8F, 8F, 1F), PartPose.offset(0F, 18F, 0F));
        PartDefinition p_cabeza = root.addOrReplaceChild("cabeza", CubeListBuilder.create().texOffs(32, 0).addBox(-4F, -7F, -4F, 8F, 7F, 8F).texOffs(0, 30).addBox(-5F, -6F, -5F, 10F, 2F, 10F).texOffs(0, 52).addBox(-3F, -8F, -3F, 6F, 1F, 6F).texOffs(24, 52).addBox(-2F, -3F, -7F, 4F, 2F, 3F), PartPose.offset(0F, 8F, 0F));
        PartDefinition p_brazo_d = root.addOrReplaceChild("brazo_d", CubeListBuilder.create().texOffs(40, 30).addBox(-1F, 0F, -2F, 3F, 8F, 3F), PartPose.offset(-6F, 9F, 0F));
        PartDefinition p_brazo_i = root.addOrReplaceChild("brazo_i", CubeListBuilder.create().texOffs(52, 30).addBox(-1F, 0F, -2F, 3F, 8F, 3F), PartPose.offset(6F, 9F, 0F));
        return LayerDefinition.create(mesh, 64, 64);
    }

    public static LayerDefinition yurei() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_cuerpo = root.addOrReplaceChild("cuerpo", CubeListBuilder.create().texOffs(24, 0).addBox(-5F, -18F, -3F, 10F, 16F, 6F).texOffs(68, 23).addBox(-4F, -2F, -2F, 8F, 5F, 4F), PartPose.offset(0F, 20F, 0F));
        PartDefinition p_cabeza = root.addOrReplaceChild("cabeza", CubeListBuilder.create().texOffs(68, 0).addBox(-4F, -8F, -4F, 8F, 8F, 8F).texOffs(0, 0).addBox(-5F, -9F, 3F, 10F, 21F, 2F).texOffs(28, 23).addBox(-5F, -9F, -5F, 10F, 1F, 10F).texOffs(56, 0).addBox(-5F, -8F, -5F, 2F, 16F, 1F).texOffs(62, 0).addBox(3F, -8F, -5F, 2F, 16F, 1F).texOffs(112, 23).addBox(-1F, -8F, -5F, 2F, 2F, 1F), PartPose.offset(0F, 2F, 0F));
        PartDefinition p_brazo_d = root.addOrReplaceChild("brazo_d", CubeListBuilder.create().texOffs(100, 0).addBox(-2F, -1F, -12F, 3F, 4F, 11F).texOffs(92, 23).addBox(-2F, 0F, -14F, 3F, 3F, 2F), PartPose.offset(-6F, 3F, 0F));
        PartDefinition p_brazo_i = root.addOrReplaceChild("brazo_i", CubeListBuilder.create().texOffs(0, 23).addBox(-2F, -1F, -12F, 3F, 4F, 11F).texOffs(102, 23).addBox(-2F, 0F, -14F, 3F, 3F, 2F), PartPose.offset(6F, 3F, 0F));
        return LayerDefinition.create(mesh, 128, 128);
    }

    public static LayerDefinition gaki() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_pierna_d = root.addOrReplaceChild("pierna_d", CubeListBuilder.create().texOffs(0, 34).addBox(-1F, 0F, -1F, 2F, 8F, 2F), PartPose.offset(-2F, 16F, 0F));
        PartDefinition p_pierna_i = root.addOrReplaceChild("pierna_i", CubeListBuilder.create().texOffs(8, 34).addBox(-1F, 0F, -1F, 2F, 8F, 2F), PartPose.offset(2F, 16F, 0F));
        PartDefinition p_cuerpo = root.addOrReplaceChild("cuerpo", CubeListBuilder.create().texOffs(16, 0).addBox(-5F, -8F, -5F, 10F, 8F, 8F).texOffs(32, 18).addBox(-4F, -14F, -3F, 8F, 6F, 6F), PartPose.offset(0F, 16F, 0F));
        PartDefinition p_cabeza = root.addOrReplaceChild("cabeza", CubeListBuilder.create().texOffs(0, 18).addBox(-4F, -6F, -8F, 8F, 8F, 8F).texOffs(16, 34).addBox(-4F, -7F, -7F, 8F, 1F, 6F), PartPose.offset(0F, 3F, -2F));
        PartDefinition p_brazo_d = root.addOrReplaceChild("brazo_d", CubeListBuilder.create().texOffs(0, 0).addBox(-1F, 0F, -1F, 2F, 16F, 2F), PartPose.offset(-5F, 3F, -1F));
        PartDefinition p_brazo_i = root.addOrReplaceChild("brazo_i", CubeListBuilder.create().texOffs(8, 0).addBox(-1F, 0F, -1F, 2F, 16F, 2F), PartPose.offset(5F, 3F, -1F));
        return LayerDefinition.create(mesh, 64, 64);
    }

    public static LayerDefinition jorogumo() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_abdomen = root.addOrReplaceChild("abdomen", CubeListBuilder.create().texOffs(0, 0).addBox(-8F, -10F, 0F, 16F, 14F, 18F), PartPose.offset(0F, 16F, 6F));
        PartDefinition p_cefalo = root.addOrReplaceChild("cefalo", CubeListBuilder.create().texOffs(68, 0).addBox(-6F, -4F, -6F, 12F, 7F, 12F), PartPose.offset(0F, 18F, 0F));
        PartDefinition p_torso = root.addOrReplaceChild("torso", CubeListBuilder.create().texOffs(20, 32).addBox(-4F, -12F, -3F, 8F, 12F, 6F).texOffs(0, 51).addBox(-5F, -6F, -4F, 10F, 2F, 8F), PartPose.offset(0F, 14F, -3F));
        PartDefinition p_cabeza = root.addOrReplaceChild("cabeza", CubeListBuilder.create().texOffs(80, 32).addBox(-3F, -6F, -3F, 6F, 6F, 6F).texOffs(0, 32).addBox(-4F, -7F, 3F, 8F, 17F, 2F).texOffs(0, 61).addBox(-4F, -7F, -4F, 8F, 1F, 8F).texOffs(48, 32).addBox(-4F, -6F, -4F, 1F, 6F, 7F).texOffs(64, 32).addBox(3F, -6F, -4F, 1F, 6F, 7F).texOffs(32, 61).addBox(-1F, -9F, -1F, 2F, 2F, 2F), PartPose.offset(0F, 2F, -3F));
        PartDefinition p_brazo_d = root.addOrReplaceChild("brazo_d", CubeListBuilder.create().texOffs(104, 32).addBox(-1F, 0F, -2F, 3F, 8F, 3F), PartPose.offset(-5F, 3F, -3F));
        PartDefinition p_brazo_i = root.addOrReplaceChild("brazo_i", CubeListBuilder.create().texOffs(116, 32).addBox(-1F, 0F, -2F, 3F, 8F, 3F), PartPose.offset(5F, 3F, -3F));
        PartDefinition p_pata_d0 = root.addOrReplaceChild("pata_d0", CubeListBuilder.create().texOffs(40, 61).addBox(-12F, -1F, -1F, 12F, 2F, 2F).texOffs(36, 51).addBox(-14F, -1F, -1F, 2F, 8F, 2F), PartPose.offset(-6F, 17F, -4F));
        PartDefinition p_pata_i0 = root.addOrReplaceChild("pata_i0", CubeListBuilder.create().texOffs(68, 61).addBox(0F, -1F, -1F, 12F, 2F, 2F).texOffs(44, 51).addBox(12F, -1F, -1F, 2F, 8F, 2F), PartPose.offset(6F, 17F, -4F));
        PartDefinition p_pata_d1 = root.addOrReplaceChild("pata_d1", CubeListBuilder.create().texOffs(96, 61).addBox(-12F, -1F, -1F, 12F, 2F, 2F).texOffs(52, 51).addBox(-14F, -1F, -1F, 2F, 8F, 2F), PartPose.offset(-6F, 17F, -1F));
        PartDefinition p_pata_i1 = root.addOrReplaceChild("pata_i1", CubeListBuilder.create().texOffs(0, 70).addBox(0F, -1F, -1F, 12F, 2F, 2F).texOffs(60, 51).addBox(12F, -1F, -1F, 2F, 8F, 2F), PartPose.offset(6F, 17F, -1F));
        PartDefinition p_pata_d2 = root.addOrReplaceChild("pata_d2", CubeListBuilder.create().texOffs(28, 70).addBox(-12F, -1F, -1F, 12F, 2F, 2F).texOffs(68, 51).addBox(-14F, -1F, -1F, 2F, 8F, 2F), PartPose.offset(-6F, 17F, 2F));
        PartDefinition p_pata_i2 = root.addOrReplaceChild("pata_i2", CubeListBuilder.create().texOffs(56, 70).addBox(0F, -1F, -1F, 12F, 2F, 2F).texOffs(76, 51).addBox(12F, -1F, -1F, 2F, 8F, 2F), PartPose.offset(6F, 17F, 2F));
        PartDefinition p_pata_d3 = root.addOrReplaceChild("pata_d3", CubeListBuilder.create().texOffs(84, 70).addBox(-12F, -1F, -1F, 12F, 2F, 2F).texOffs(84, 51).addBox(-14F, -1F, -1F, 2F, 8F, 2F), PartPose.offset(-6F, 17F, 5F));
        PartDefinition p_pata_i3 = root.addOrReplaceChild("pata_i3", CubeListBuilder.create().texOffs(0, 74).addBox(0F, -1F, -1F, 12F, 2F, 2F).texOffs(92, 51).addBox(12F, -1F, -1F, 2F, 8F, 2F), PartPose.offset(6F, 17F, 5F));
        return LayerDefinition.create(mesh, 128, 128);
    }

    public static LayerDefinition tamamo() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_cuerpo = root.addOrReplaceChild("cuerpo", CubeListBuilder.create().texOffs(0, 0).addBox(-5F, -5F, -10F, 10F, 9F, 22F), PartPose.offset(0F, 10F, 0F));
        PartDefinition p_pata_dd = root.addOrReplaceChild("pata_dd", CubeListBuilder.create().texOffs(0, 91).addBox(-2F, 0F, -2F, 4F, 10F, 4F), PartPose.offset(-3F, 14F, -7F));
        PartDefinition p_pata_id = root.addOrReplaceChild("pata_id", CubeListBuilder.create().texOffs(16, 91).addBox(-2F, 0F, -2F, 4F, 10F, 4F), PartPose.offset(3F, 14F, -7F));
        PartDefinition p_pata_dt = root.addOrReplaceChild("pata_dt", CubeListBuilder.create().texOffs(32, 91).addBox(-2F, 0F, -2F, 4F, 10F, 4F), PartPose.offset(-3F, 14F, 9F));
        PartDefinition p_pata_it = root.addOrReplaceChild("pata_it", CubeListBuilder.create().texOffs(48, 91).addBox(-2F, 0F, -2F, 4F, 10F, 4F), PartPose.offset(3F, 14F, 9F));
        PartDefinition p_cabeza = root.addOrReplaceChild("cabeza", CubeListBuilder.create().texOffs(80, 71).addBox(-5F, -5F, -8F, 10F, 9F, 9F).texOffs(64, 91).addBox(-2F, 0F, -13F, 4F, 4F, 5F).texOffs(112, 105).addBox(-5F, -10F, -4F, 3F, 5F, 2F).texOffs(0, 113).addBox(2F, -10F, -4F, 3F, 5F, 2F), PartPose.offset(0F, 7F, -10F));
        PartDefinition p_cola0 = root.addOrReplaceChild("cola0", CubeListBuilder.create().texOffs(64, 0).addBox(-2F, -2F, 0F, 4F, 4F, 16F).texOffs(82, 91).addBox(-2F, -2F, 16F, 4F, 4F, 4F), PartPose.offset(0F, 7F, 11F));
        PartDefinition p_cola1 = root.addOrReplaceChild("cola1", CubeListBuilder.create().texOffs(0, 31).addBox(-2F, -2F, 0F, 4F, 4F, 16F).texOffs(98, 91).addBox(-2F, -2F, 16F, 4F, 4F, 4F), PartPose.offset(0F, 7F, 11F));
        PartDefinition p_cola2 = root.addOrReplaceChild("cola2", CubeListBuilder.create().texOffs(40, 31).addBox(-2F, -2F, 0F, 4F, 4F, 16F).texOffs(0, 105).addBox(-2F, -2F, 16F, 4F, 4F, 4F), PartPose.offset(0F, 7F, 11F));
        PartDefinition p_cola3 = root.addOrReplaceChild("cola3", CubeListBuilder.create().texOffs(80, 31).addBox(-2F, -2F, 0F, 4F, 4F, 16F).texOffs(16, 105).addBox(-2F, -2F, 16F, 4F, 4F, 4F), PartPose.offset(0F, 7F, 11F));
        PartDefinition p_cola4 = root.addOrReplaceChild("cola4", CubeListBuilder.create().texOffs(0, 51).addBox(-2F, -2F, 0F, 4F, 4F, 16F).texOffs(32, 105).addBox(-2F, -2F, 16F, 4F, 4F, 4F), PartPose.offset(0F, 7F, 11F));
        PartDefinition p_cola5 = root.addOrReplaceChild("cola5", CubeListBuilder.create().texOffs(40, 51).addBox(-2F, -2F, 0F, 4F, 4F, 16F).texOffs(48, 105).addBox(-2F, -2F, 16F, 4F, 4F, 4F), PartPose.offset(0F, 7F, 11F));
        PartDefinition p_cola6 = root.addOrReplaceChild("cola6", CubeListBuilder.create().texOffs(80, 51).addBox(-2F, -2F, 0F, 4F, 4F, 16F).texOffs(64, 105).addBox(-2F, -2F, 16F, 4F, 4F, 4F), PartPose.offset(0F, 7F, 11F));
        PartDefinition p_cola7 = root.addOrReplaceChild("cola7", CubeListBuilder.create().texOffs(0, 71).addBox(-2F, -2F, 0F, 4F, 4F, 16F).texOffs(80, 105).addBox(-2F, -2F, 16F, 4F, 4F, 4F), PartPose.offset(0F, 7F, 11F));
        PartDefinition p_cola8 = root.addOrReplaceChild("cola8", CubeListBuilder.create().texOffs(40, 71).addBox(-2F, -2F, 0F, 4F, 4F, 16F).texOffs(96, 105).addBox(-2F, -2F, 16F, 4F, 4F, 4F), PartPose.offset(0F, 7F, 11F));
        return LayerDefinition.create(mesh, 128, 128);
    }

    public static LayerDefinition orochi() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_cuerpo = root.addOrReplaceChild("cuerpo", CubeListBuilder.create().texOffs(0, 0).addBox(-12F, -6F, -12F, 24F, 16F, 24F).texOffs(96, 0).addBox(-3F, 4F, 12F, 6F, 6F, 18F), PartPose.offset(0F, 14F, 0F));
        PartDefinition p_cuello0_0 = root.addOrReplaceChild("cuello0_0", CubeListBuilder.create().texOffs(228, 40).addBox(-3F, -11F, -3F, 6F, 11F, 6F), PartPose.offset(7F, 10F, 0F));
        PartDefinition p_cuello0_1 = p_cuello0_0.addOrReplaceChild("cuello0_1", CubeListBuilder.create().texOffs(0, 58).addBox(-3F, -11F, -3F, 6F, 11F, 6F), PartPose.offset(0F, -10F, 0F));
        PartDefinition p_cuello0_2 = p_cuello0_1.addOrReplaceChild("cuello0_2", CubeListBuilder.create().texOffs(24, 58).addBox(-3F, -11F, -3F, 6F, 11F, 6F), PartPose.offset(0F, -10F, 0F));
        PartDefinition p_cabeza0 = p_cuello0_2.addOrReplaceChild("cabeza0", CubeListBuilder.create().texOffs(144, 0).addBox(-4F, -7F, -9F, 8F, 7F, 11F).texOffs(72, 92).addBox(-3F, -5F, -15F, 6F, 4F, 6F).texOffs(24, 109).addBox(-4F, -10F, -2F, 2F, 3F, 5F).texOffs(38, 109).addBox(2F, -10F, -2F, 2F, 3F, 5F), PartPose.offset(0F, -10F, 0F));
        PartDefinition p_mandibula0 = p_cabeza0.addOrReplaceChild("mandibula0", CubeListBuilder.create().texOffs(52, 109).addBox(-3F, 0F, -6F, 6F, 2F, 6F), PartPose.offset(0F, -1F, -8F));
        PartDefinition p_cuello1_0 = root.addOrReplaceChild("cuello1_0", CubeListBuilder.create().texOffs(48, 58).addBox(-3F, -11F, -3F, 6F, 11F, 6F), PartPose.offset(5F, 10F, 5F));
        PartDefinition p_cuello1_1 = p_cuello1_0.addOrReplaceChild("cuello1_1", CubeListBuilder.create().texOffs(72, 58).addBox(-3F, -11F, -3F, 6F, 11F, 6F), PartPose.offset(0F, -10F, 0F));
        PartDefinition p_cuello1_2 = p_cuello1_1.addOrReplaceChild("cuello1_2", CubeListBuilder.create().texOffs(96, 58).addBox(-3F, -11F, -3F, 6F, 11F, 6F), PartPose.offset(0F, -10F, 0F));
        PartDefinition p_cabeza1 = p_cuello1_2.addOrReplaceChild("cabeza1", CubeListBuilder.create().texOffs(182, 0).addBox(-4F, -7F, -9F, 8F, 7F, 11F).texOffs(96, 92).addBox(-3F, -5F, -15F, 6F, 4F, 6F).texOffs(76, 109).addBox(-4F, -10F, -2F, 2F, 3F, 5F).texOffs(90, 109).addBox(2F, -10F, -2F, 2F, 3F, 5F), PartPose.offset(0F, -10F, 0F));
        PartDefinition p_mandibula1 = p_cabeza1.addOrReplaceChild("mandibula1", CubeListBuilder.create().texOffs(104, 109).addBox(-3F, 0F, -6F, 6F, 2F, 6F), PartPose.offset(0F, -1F, -8F));
        PartDefinition p_cuello2_0 = root.addOrReplaceChild("cuello2_0", CubeListBuilder.create().texOffs(120, 58).addBox(-3F, -11F, -3F, 6F, 11F, 6F), PartPose.offset(0F, 10F, 7F));
        PartDefinition p_cuello2_1 = p_cuello2_0.addOrReplaceChild("cuello2_1", CubeListBuilder.create().texOffs(144, 58).addBox(-3F, -11F, -3F, 6F, 11F, 6F), PartPose.offset(0F, -10F, 0F));
        PartDefinition p_cuello2_2 = p_cuello2_1.addOrReplaceChild("cuello2_2", CubeListBuilder.create().texOffs(168, 58).addBox(-3F, -11F, -3F, 6F, 11F, 6F), PartPose.offset(0F, -10F, 0F));
        PartDefinition p_cabeza2 = p_cuello2_2.addOrReplaceChild("cabeza2", CubeListBuilder.create().texOffs(0, 40).addBox(-4F, -7F, -9F, 8F, 7F, 11F).texOffs(120, 92).addBox(-3F, -5F, -15F, 6F, 4F, 6F).texOffs(128, 109).addBox(-4F, -10F, -2F, 2F, 3F, 5F).texOffs(142, 109).addBox(2F, -10F, -2F, 2F, 3F, 5F), PartPose.offset(0F, -10F, 0F));
        PartDefinition p_mandibula2 = p_cabeza2.addOrReplaceChild("mandibula2", CubeListBuilder.create().texOffs(156, 109).addBox(-3F, 0F, -6F, 6F, 2F, 6F), PartPose.offset(0F, -1F, -8F));
        PartDefinition p_cuello3_0 = root.addOrReplaceChild("cuello3_0", CubeListBuilder.create().texOffs(192, 58).addBox(-3F, -11F, -3F, 6F, 11F, 6F), PartPose.offset(-5F, 10F, 5F));
        PartDefinition p_cuello3_1 = p_cuello3_0.addOrReplaceChild("cuello3_1", CubeListBuilder.create().texOffs(216, 58).addBox(-3F, -11F, -3F, 6F, 11F, 6F), PartPose.offset(0F, -10F, 0F));
        PartDefinition p_cuello3_2 = p_cuello3_1.addOrReplaceChild("cuello3_2", CubeListBuilder.create().texOffs(0, 75).addBox(-3F, -11F, -3F, 6F, 11F, 6F), PartPose.offset(0F, -10F, 0F));
        PartDefinition p_cabeza3 = p_cuello3_2.addOrReplaceChild("cabeza3", CubeListBuilder.create().texOffs(38, 40).addBox(-4F, -7F, -9F, 8F, 7F, 11F).texOffs(144, 92).addBox(-3F, -5F, -15F, 6F, 4F, 6F).texOffs(180, 109).addBox(-4F, -10F, -2F, 2F, 3F, 5F).texOffs(194, 109).addBox(2F, -10F, -2F, 2F, 3F, 5F), PartPose.offset(0F, -10F, 0F));
        PartDefinition p_mandibula3 = p_cabeza3.addOrReplaceChild("mandibula3", CubeListBuilder.create().texOffs(208, 109).addBox(-3F, 0F, -6F, 6F, 2F, 6F), PartPose.offset(0F, -1F, -8F));
        PartDefinition p_cuello4_0 = root.addOrReplaceChild("cuello4_0", CubeListBuilder.create().texOffs(24, 75).addBox(-3F, -11F, -3F, 6F, 11F, 6F), PartPose.offset(-7F, 10F, 0F));
        PartDefinition p_cuello4_1 = p_cuello4_0.addOrReplaceChild("cuello4_1", CubeListBuilder.create().texOffs(48, 75).addBox(-3F, -11F, -3F, 6F, 11F, 6F), PartPose.offset(0F, -10F, 0F));
        PartDefinition p_cuello4_2 = p_cuello4_1.addOrReplaceChild("cuello4_2", CubeListBuilder.create().texOffs(72, 75).addBox(-3F, -11F, -3F, 6F, 11F, 6F), PartPose.offset(0F, -10F, 0F));
        PartDefinition p_cabeza4 = p_cuello4_2.addOrReplaceChild("cabeza4", CubeListBuilder.create().texOffs(76, 40).addBox(-4F, -7F, -9F, 8F, 7F, 11F).texOffs(168, 92).addBox(-3F, -5F, -15F, 6F, 4F, 6F).texOffs(232, 109).addBox(-4F, -10F, -2F, 2F, 3F, 5F).texOffs(0, 119).addBox(2F, -10F, -2F, 2F, 3F, 5F), PartPose.offset(0F, -10F, 0F));
        PartDefinition p_mandibula4 = p_cabeza4.addOrReplaceChild("mandibula4", CubeListBuilder.create().texOffs(14, 119).addBox(-3F, 0F, -6F, 6F, 2F, 6F), PartPose.offset(0F, -1F, -8F));
        PartDefinition p_cuello5_0 = root.addOrReplaceChild("cuello5_0", CubeListBuilder.create().texOffs(96, 75).addBox(-3F, -11F, -3F, 6F, 11F, 6F), PartPose.offset(-5F, 10F, -5F));
        PartDefinition p_cuello5_1 = p_cuello5_0.addOrReplaceChild("cuello5_1", CubeListBuilder.create().texOffs(120, 75).addBox(-3F, -11F, -3F, 6F, 11F, 6F), PartPose.offset(0F, -10F, 0F));
        PartDefinition p_cuello5_2 = p_cuello5_1.addOrReplaceChild("cuello5_2", CubeListBuilder.create().texOffs(144, 75).addBox(-3F, -11F, -3F, 6F, 11F, 6F), PartPose.offset(0F, -10F, 0F));
        PartDefinition p_cabeza5 = p_cuello5_2.addOrReplaceChild("cabeza5", CubeListBuilder.create().texOffs(114, 40).addBox(-4F, -7F, -9F, 8F, 7F, 11F).texOffs(192, 92).addBox(-3F, -5F, -15F, 6F, 4F, 6F).texOffs(38, 119).addBox(-4F, -10F, -2F, 2F, 3F, 5F).texOffs(52, 119).addBox(2F, -10F, -2F, 2F, 3F, 5F), PartPose.offset(0F, -10F, 0F));
        PartDefinition p_mandibula5 = p_cabeza5.addOrReplaceChild("mandibula5", CubeListBuilder.create().texOffs(66, 119).addBox(-3F, 0F, -6F, 6F, 2F, 6F), PartPose.offset(0F, -1F, -8F));
        PartDefinition p_cuello6_0 = root.addOrReplaceChild("cuello6_0", CubeListBuilder.create().texOffs(168, 75).addBox(-3F, -11F, -3F, 6F, 11F, 6F), PartPose.offset(0F, 10F, -7F));
        PartDefinition p_cuello6_1 = p_cuello6_0.addOrReplaceChild("cuello6_1", CubeListBuilder.create().texOffs(192, 75).addBox(-3F, -11F, -3F, 6F, 11F, 6F), PartPose.offset(0F, -10F, 0F));
        PartDefinition p_cuello6_2 = p_cuello6_1.addOrReplaceChild("cuello6_2", CubeListBuilder.create().texOffs(216, 75).addBox(-3F, -11F, -3F, 6F, 11F, 6F), PartPose.offset(0F, -10F, 0F));
        PartDefinition p_cabeza6 = p_cuello6_2.addOrReplaceChild("cabeza6", CubeListBuilder.create().texOffs(152, 40).addBox(-4F, -7F, -9F, 8F, 7F, 11F).texOffs(216, 92).addBox(-3F, -5F, -15F, 6F, 4F, 6F).texOffs(90, 119).addBox(-4F, -10F, -2F, 2F, 3F, 5F).texOffs(104, 119).addBox(2F, -10F, -2F, 2F, 3F, 5F), PartPose.offset(0F, -10F, 0F));
        PartDefinition p_mandibula6 = p_cabeza6.addOrReplaceChild("mandibula6", CubeListBuilder.create().texOffs(118, 119).addBox(-3F, 0F, -6F, 6F, 2F, 6F), PartPose.offset(0F, -1F, -8F));
        PartDefinition p_cuello7_0 = root.addOrReplaceChild("cuello7_0", CubeListBuilder.create().texOffs(0, 92).addBox(-3F, -11F, -3F, 6F, 11F, 6F), PartPose.offset(5F, 10F, -5F));
        PartDefinition p_cuello7_1 = p_cuello7_0.addOrReplaceChild("cuello7_1", CubeListBuilder.create().texOffs(24, 92).addBox(-3F, -11F, -3F, 6F, 11F, 6F), PartPose.offset(0F, -10F, 0F));
        PartDefinition p_cuello7_2 = p_cuello7_1.addOrReplaceChild("cuello7_2", CubeListBuilder.create().texOffs(48, 92).addBox(-3F, -11F, -3F, 6F, 11F, 6F), PartPose.offset(0F, -10F, 0F));
        PartDefinition p_cabeza7 = p_cuello7_2.addOrReplaceChild("cabeza7", CubeListBuilder.create().texOffs(190, 40).addBox(-4F, -7F, -9F, 8F, 7F, 11F).texOffs(0, 109).addBox(-3F, -5F, -15F, 6F, 4F, 6F).texOffs(142, 119).addBox(-4F, -10F, -2F, 2F, 3F, 5F).texOffs(156, 119).addBox(2F, -10F, -2F, 2F, 3F, 5F), PartPose.offset(0F, -10F, 0F));
        PartDefinition p_mandibula7 = p_cabeza7.addOrReplaceChild("mandibula7", CubeListBuilder.create().texOffs(170, 119).addBox(-3F, 0F, -6F, 6F, 2F, 6F), PartPose.offset(0F, -1F, -8F));
        return LayerDefinition.create(mesh, 256, 256);
    }
}
