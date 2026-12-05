package com.hyrostudio.naves.cliente;

import net.minecraft.core.BlockPos;

import com.hyrostudio.naves.NaveEntity;
import com.hyrostudio.naves.NavesMod;
import com.hyrostudio.naves.red.DespegarPayload;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

/** Prueba automatica (solo con -Dhyromenus.autotest=true): viaje Tierra -> Venus -> Tierra con capturas. */
@EventBusSubscriber(modid = NavesMod.MODID, value = Dist.CLIENT)
public final class AutoTestNaves {
    private AutoTestNaves() {}

    private static final boolean ACTIVO = Boolean.getBoolean("hyromenus.autotest");
    private record Paso(String nombre, BooleanSupplier listo, int espera, Runnable accion) {}

    private static List<Paso> pasos;
    private static int indice = 0, ticks = 0, esperando = 0;
    private static final List<String> INFORME = new ArrayList<>();

    private static Minecraft mc() { return Minecraft.getInstance(); }
    private static void ok(String s) { INFORME.add("OK     " + s); NavesMod.LOGGER.info("[AutoTest] OK {}", s); }
    private static void fallo(String s) { INFORME.add("FALLO  " + s); NavesMod.LOGGER.error("[AutoTest] FALLO {}", s); }
    private static void check(boolean c, String s) { if (c) ok(s); else fallo(s); }
    private static void cmd(String c) { mc().player.connection.sendCommand(c); }
    private static void foto(String n) {
        Screenshot.grab(mc().gameDirectory, n + ".png", mc().getMainRenderTarget(), x -> {});
        ok("Captura " + n);
    }
    private static NaveEntity nave() { return mc().player.getVehicle() instanceof NaveEntity n ? n : null; }
    private static int fase() { NaveEntity n = nave(); return n == null ? -1 : n.fase(); }
    private static int tick() { NaveEntity n = nave(); return n == null ? -1 : n.ptick(); }
    private static boolean en(int f, int t) { return fase() == f && tick() >= t; }

    private static void paso(List<Paso> l, String nombre, BooleanSupplier listo, int espera, Runnable a) {
        l.add(new Paso(nombre, listo, espera, a));
    }

    private static List<Paso> construir() {
        List<Paso> l = new ArrayList<>();
        paso(l, "preparar", () -> true, 100, () -> {
            cmd("gamemode creative");
            cmd("time set 6000");
            cmd("gamerule doDaylightCycle false");
            cmd("weather clear");
            cmd("tp @s 0 -60 0 0 0");
        });
        paso(l, "plataforma", () -> true, 30, () -> {
            cmd("fill -6 -61 6 6 -61 18 desafionaves:plataforma");
            cmd("summon desafionaves:nave_grande 0 -60 12 {Combustible:100,Rotation:[180f,0f]}");
            cmd("summon desafionaves:nave_mediana -12 -60 14 {Rotation:[200f,0f]}");
            cmd("summon desafionaves:nave_pequena 11 -60 13 {Rotation:[160f,0f]}");
            cmd("tp @s 0 -57 -2 0 18");
        });
        paso(l, "foto naves", () -> true, 60, () -> foto("01_naves_en_la_plataforma"));
        paso(l, "foto lateral", () -> true, 10, () -> cmd("tp @s 14 -55 4 50 15"));
        paso(l, "foto lateral 2", () -> true, 40, () -> foto("02_naves_de_lado"));
        paso(l, "acercarse", () -> true, 10, () -> cmd("tp @s 0 -60 5 0 0"));
        paso(l, "subir", () -> true, 30, () -> {
            NaveEntity grande = null;
            for (NaveEntity n : mc().level.getEntitiesOfClass(NaveEntity.class, mc().player.getBoundingBox().inflate(20))) {
                if (n.tipo == com.hyrostudio.naves.Tipo.GRANDE) grande = n;
            }
            check(grande != null, "La nave grande existe");
            if (grande != null) mc().gameMode.interact(mc().player, grande, InteractionHand.MAIN_HAND);
        });
        paso(l, "panel", () -> true, 30, () -> {
            check(nave() != null, "El jugador se subió a la nave");
            if (nave() != null) {
                check(nave().fuel() == 100, "Combustible inicial 100% (es " + nave().fuel() + ")");
                mc().setScreen(new PanelNave(nave()));
            }
        });
        paso(l, "foto panel", () -> true, 40, () -> foto("03_panel_de_vuelo"));
        paso(l, "despegar", () -> true, 10, () -> {
            mc().setScreen(null);
            if (nave() != null) PacketDistributor.sendToServer(new DespegarPayload(nave().getId()));
        });
        paso(l, "cuenta", () -> en(NaveEntity.CUENTA, 120), 0, () -> {
            check(nave().fuel() == 75, "Se gastó el 25% al despegar (queda " + nave().fuel() + ")");
            check(mc().options.getCameraType() == CameraType.THIRD_PERSON_BACK, "Cámara en tercera persona durante el vuelo");
            foto("04_cuenta_atras");
        });
        paso(l, "despegue", () -> en(NaveEntity.DESPEGUE, 30), 0, () -> foto("05_despegue"));
        paso(l, "despegue alto", () -> en(NaveEntity.DESPEGUE, 150), 0, () -> foto("06_despegue_altura"));
        paso(l, "espacio tierra", () -> en(NaveEntity.ESPACIO, 80), 0, () -> {
            check(mc().level.dimension() == NavesMod.ESPACIO, "Llegó al espacio");
            foto("07_espacio_sobre_la_tierra");
        });
        paso(l, "espacio tierra 2", () -> en(NaveEntity.ESPACIO, 170), 0, () -> foto("08_alejandose_de_la_tierra"));
        paso(l, "salto", () -> en(NaveEntity.ESPACIO, 262), 0, () -> foto("09_salto_espacial"));
        paso(l, "venus espacio", () -> en(NaveEntity.ESPACIO, 400), 0, () -> foto("10_llegando_a_venus"));
        paso(l, "descenso", () -> en(NaveEntity.DESCENSO, 30), 0, () -> {
            check(mc().level.dimension() == NavesMod.VENUS, "Entró en Venus");
            foto("11_entrada_atmosferica");
        });
        paso(l, "aterrizaje", () -> fase() == NaveEntity.PARADA || (fase() == NaveEntity.DESCENSO && tick() > 600), 30, () -> {
            check(fase() == NaveEntity.PARADA, "Aterrizó en Venus");
        });
        paso(l, "camara", () -> true, 5, () -> check(mc().options.getCameraType() == CameraType.FIRST_PERSON, "La cámara volvió a primera persona"));
        paso(l, "foto venus", () -> true, 20, () -> {
            mc().options.setCameraType(CameraType.THIRD_PERSON_BACK);
            foto("12_nave_en_venus");
        });
        paso(l, "paisaje", () -> true, 10, () -> {
            mc().options.setCameraType(CameraType.FIRST_PERSON);
            mc().player.connection.sendCommand("tp @s ~ ~12 ~ 30 20");
        });
        paso(l, "foto paisaje", () -> true, 0, () -> {});
        paso(l, "foto paisaje 2", () -> true, 60, () -> foto("13_paisaje_de_venus"));
        paso(l, "mobs", () -> true, 10, () -> {
            cmd("lluviaacida on");
            cmd("summon desafionaves:escorpion_azufre ~3 ~ ~6 {NoAI:1b}");
            cmd("summon desafionaves:medusa_acida ~-3 ~2 ~7 {NoAI:1b}");
            cmd("summon desafionaves:golem_basalto ~-1 ~ ~10 {NoAI:1b,Rotation:[200f,0f]}");
            cmd("summon desafionaves:ave_ceniza ~-6 ~3 ~8 {NoAI:1b,Rotation:[210f,0f]}");
            cmd("summon desafionaves:gusano_azufre ~1 ~ ~4 {NoAI:1b,Rotation:[210f,0f]}");
            cmd("give @s desafionaves:espada_venusita");
        });
        paso(l, "foto mobs", () -> true, 80, () -> foto("13b_mobs_y_lluvia_acida"));
        paso(l, "fin lluvia", () -> true, 10, () -> {
            cmd("lluviaacida off");
            cmd("kill @e[type=desafionaves:escorpion_azufre]");
            cmd("kill @e[type=desafionaves:medusa_acida]");
            cmd("kill @e[type=desafionaves:golem_basalto]");
            cmd("kill @e[type=desafionaves:ave_ceniza]");
            cmd("kill @e[type=desafionaves:gusano_azufre]");
            cmd("place feature desafionaves:ruina_venus ~18 ~ ~4");
            cmd("place feature desafionaves:nave_estrellada ~-18 ~ ~6");
            cmd("place feature desafionaves:arbol_venus ~6 ~ ~-8");
        });
        paso(l, "ver ruina", () -> true, 40, () -> cmd("tp @s ~6 ~8 ~-10 60 20"));
        paso(l, "foto ruina", () -> true, 60, () -> foto("13c_ruina_venusiana"));
        paso(l, "ver nave rota", () -> true, 10, () -> cmd("tp @s ~-22 ~ ~ -60 25"));
        paso(l, "foto nave rota", () -> true, 60, () -> foto("13d_nave_estrellada"));
        paso(l, "volver a subir", () -> true, 10, () -> {
            for (NaveEntity x : mc().level.getEntitiesOfClass(NaveEntity.class, mc().player.getBoundingBox().inflate(40))) {
                cmd("tp @s " + x.getX() + " " + (x.getY() + 0.5) + " " + x.getZ());
            }
        });
        paso(l, "no colocar en venus", () -> true, 40, () -> {
            NaveEntity n = null;
            for (NaveEntity x : mc().level.getEntitiesOfClass(NaveEntity.class, mc().player.getBoundingBox().inflate(30))) n = x;
            if (n != null && nave() == null) mc().gameMode.interact(mc().player, n, InteractionHand.MAIN_HAND);
        });
        paso(l, "regreso", () -> true, 30, () -> {
            check(nave() != null, "Se volvió a subir en Venus");
            if (nave() != null) PacketDistributor.sendToServer(new DespegarPayload(nave().getId()));
        });
        paso(l, "regreso espacio", () -> en(NaveEntity.ESPACIO, 420), 0, () -> foto("14_regresando_a_la_tierra"));
        paso(l, "regreso aterrizaje", () -> fase() == NaveEntity.PARADA || (fase() == NaveEntity.DESCENSO && tick() > 600), 30, () -> {
            check(mc().level.dimension() == Level.OVERWORLD, "Volvió a la Tierra");
            check(nave() != null && nave().fuel() == 50, "Combustible al volver: 50% (es " + (nave() == null ? "?" : nave().fuel()) + ")");
            check(Math.abs(mc().player.getX()) < 6 && Math.abs(mc().player.getZ() - 12) < 6, "Aterrizó en su plataforma");
            mc().options.setCameraType(CameraType.THIRD_PERSON_BACK);
        });
        paso(l, "foto vuelta", () -> true, 20, () -> foto("15_de_vuelta_en_la_tierra"));
        // ---- estructuras japonesas
        String[][] est = {{"casa_leyenda", "40", "40"}, {"santuario", "80", "40"}, {"pagoda", "40", "90"}, {"templo_oni", "80", "90"}};
        paso(l, "salir de la nave", () -> true, 10, () -> {
            mc().options.setCameraType(CameraType.FIRST_PERSON);
            cmd("ride @s dismount");
            cmd("time set 6000");
            cmd("weather clear");
            for (String[] e : est) cmd("place feature desafionaves:" + e[0] + " " + e[1] + " " + (int) Math.floor(mc().player.getY()) + " " + e[2]);
        });
        for (String[] e : est) {
            int x = Integer.parseInt(e[1]), z = Integer.parseInt(e[2]);
            paso(l, "ver " + e[0], () -> true, 20, () -> cmd("tp @s " + (x + 14) + " " + ((int) mc().player.getY() + 10) + " " + (z + 16) + " 140 25"));
            paso(l, "foto " + e[0], () -> true, 70, () -> {
                boolean cofre = false;
                BlockPos c = new BlockPos(x, (int) mc().player.getY() - 10, z);
                for (BlockPos q : BlockPos.betweenClosed(c.offset(-12, -10, -12), c.offset(12, 20, 12))) {
                    if (mc().level.getBlockState(q).is(net.minecraft.world.level.block.Blocks.CHEST)) { cofre = true; break; }
                }
                check(cofre, "Estructura " + e[0] + " generada con cofre de botín");
                foto("16_" + e[0]);
            });
        }
        paso(l, "fin", () -> true, 10, () -> {
            long f = INFORME.stream().filter(x -> x.startsWith("FALLO")).count();
            INFORME.add(0, f == 0 ? "RESULTADO: TODO BIEN" : "RESULTADO: " + f + " FALLO(S)");
            try {
                Files.write(mc().gameDirectory.toPath().resolve("hyromenus-autotest.txt"), INFORME, StandardCharsets.UTF_8);
            } catch (Exception e) {
                NavesMod.LOGGER.error("no se pudo escribir el informe", e);
            }
        });
        paso(l, "salir", () -> true, 40, () -> mc().stop());
        return l;
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post e) {
        if (!ACTIVO || mc().player == null || mc().level == null) return;
        if (pasos == null) pasos = construir();
        ticks++;
        if (indice >= pasos.size()) return;
        Paso p = pasos.get(indice);
        if (esperando < p.espera()) { esperando++; return; }
        boolean listo;
        try { listo = p.listo().getAsBoolean(); } catch (Exception ex) { listo = false; }
        if (!listo) {
            if (ticks > 20 * 60 * 12) { // 12 minutos maximo en total
                fallo("Tiempo agotado esperando: " + p.nombre());
                indice = pasos.size() - 2;
            }
            return;
        }
        try {
            p.accion().run();
        } catch (Throwable ex) {
            fallo("Excepción en '" + p.nombre() + "': " + ex);
            NavesMod.LOGGER.error("[AutoTest]", ex);
        }
        indice++;
        esperando = 0;
    }
}
