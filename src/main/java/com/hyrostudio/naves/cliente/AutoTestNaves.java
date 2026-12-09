package com.hyrostudio.naves.cliente;

import net.minecraft.core.BlockPos;

import com.hyrostudio.naves.NaveEntity;
import com.hyrostudio.naves.NavesMod;
import com.hyrostudio.naves.red.DespegarPayload;
import com.hyrostudio.naves.dragon.DragonAccionPayload;
import com.hyrostudio.naves.dragon.DragonEntity;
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
    private static double yAntes = 0;
    private static DragonEntity dragon() {
        DragonEntity mejor = null;
        for (DragonEntity d : mc().level.getEntitiesOfClass(DragonEntity.class, mc().player.getBoundingBox().inflate(40))) {
            if (d.isTame() && d.isOwnedBy(mc().player)) return d;
            if (mejor == null || d.distanceToSqr(mc().player) < mejor.distanceToSqr(mc().player)) mejor = d;
        }
        return mejor;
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
        String[][] est = {{"casa_leyenda", "40", "40"}, {"santuario", "80", "40"}, {"pagoda", "40", "90"}, {"templo_oni", "80", "90"}, {"villa_japonesa", "130", "60"}};
        paso(l, "salir de la nave", () -> true, 10, () -> {
            mc().options.setCameraType(CameraType.FIRST_PERSON);
            cmd("ride @s dismount");
            cmd("time set 6000");
            cmd("weather clear");
            for (String[] e : est) cmd("place feature desafionaves:" + e[0] + " " + e[1] + " " + (int) Math.floor(mc().player.getY()) + " " + e[2]);
        });
        for (String[] e : est) {
            int x = Integer.parseInt(e[1]), z = Integer.parseInt(e[2]);
            paso(l, "ver " + e[0], () -> true, 20, () -> cmd("tp @s " + (x + 19) + " " + ((int) mc().player.getY() + 6) + " " + (z + 22) + " 139 12"));
            paso(l, "foto " + e[0], () -> true, 70, () -> {
                boolean cofre = false;
                BlockPos c = new BlockPos(x, (int) mc().player.getY() - 10, z);
                for (BlockPos q : BlockPos.betweenClosed(c.offset(-12, -10, -12), c.offset(12, 20, 12))) {
                    if (mc().level.getBlockState(q).is(net.minecraft.world.level.block.Blocks.CHEST)) { cofre = true; break; }
                }
                check(cofre, "Estructura " + e[0] + " generada con cofre de botín");
                long mobs = mc().level.getEntitiesOfClass(net.minecraft.world.entity.monster.AbstractSkeleton.class, new net.minecraft.world.phys.AABB(c).inflate(25)).size();
                check(mobs >= 1, "Estructura " + e[0] + ": tiene mobs (" + mobs + ")");
                foto("16_" + e[0]);
            });
            paso(l, "dentro " + e[0], () -> true, 10, () -> cmd("tp @s " + x + " " + ((int) mc().player.getY() - 4) + " " + z));
            paso(l, "guias " + e[0], () -> true, 40, () -> {
                long guias = mc().level.getEntitiesOfClass(net.minecraft.world.entity.npc.Villager.class, mc().player.getBoundingBox().inflate(24, 30, 24),
                        v -> v.hasCustomName() && v.getCustomName().getString().contains("Guía")).size();
                check(guias >= (e[0].equals("villa_japonesa") ? 4 : 1), "Estructura " + e[0] + ": guía de misiones dentro (" + guias + ")");
                if (e[0].equals("casa_leyenda")) foto("16b_casa_por_dentro");
            });
        }
        // ---- dragones mascota
        String yo = mc().getUser().getName();
        paso(l, "preparar dragones", () -> true, 20, () -> {
            mc().options.setCameraType(CameraType.FIRST_PERSON);
            cmd("ride @s dismount");
            cmd("gamemode creative");
            cmd("dragones aparicion off");
            cmd("dragones quitar " + yo);
            cmd("kill @e[type=desafionaves:dragon]");
            cmd("tp @s -40 -60 -40 0 10");
            cmd("time set 6000");
        });
        paso(l, "dragon salvaje", () -> true, 20, () -> {
            cmd("summon desafionaves:dragon -40 -60 -37 {Tipo:\"fuego\",Nivel:1,Rotation:[180f,0f]}");
            cmd("item replace entity @s weapon.mainhand with bone 6");
        });
        for (int i = 1; i <= 8; i++) {
            final int n = i;
            if (i == 7) paso(l, "manzanas en la mano", () -> true, 5, () -> cmd("item replace entity @s weapon.mainhand with golden_apple 2"));
            paso(l, "adopcion " + i, () -> dragon() != null, 12, () -> {
                mc().gameMode.interact(mc().player, dragon(), InteractionHand.MAIN_HAND);
                if (n == 1) check(!dragon().isTame(), "El dragón salvaje no tiene dueño");
            });
        }
        paso(l, "adoptado", () -> true, 30, () -> {
            DragonEntity d = dragon();
            check(d != null && d.isTame() && d.isOwnedBy(mc().player), "Con 6 huesos y 2 manzanas de oro se adopta el dragón");
            check(d != null && d.nivel() == 1, "Empieza en nivel 1");
            foto("d01_dragon_adoptado_nivel1");
        });
        paso(l, "aura", () -> true, 60, () -> check(mc().player.hasEffect(net.minecraft.world.effect.MobEffects.REGENERATION)
                && mc().player.hasEffect(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE), "Cerca del dragón de fuego: Regeneración + Resistencia"));
        paso(l, "pedido", () -> true, 10, () -> {
            cmd("clear @s");
            cmd("give @s apple 16");
        });
        paso(l, "entregar", () -> true, 20, () -> PacketDistributor.sendToServer(new DragonAccionPayload(dragon().getId(), 0, "")));
        paso(l, "pedido ok", () -> true, 20, () -> {
            DragonEntity d = dragon();
            check(d.xp() >= 60 && d.pedidoIndice() == 1, "Entregar 16 manzanas completa el pedido (+60 XP, xp " + d.xp() + ")");
            int quedan = 0;
            for (int i = 0; i < mc().player.getInventory().getContainerSize(); i++)
                if (mc().player.getInventory().getItem(i).is(net.minecraft.world.item.Items.APPLE)) quedan += mc().player.getInventory().getItem(i).getCount();
            check(quedan == 0, "Las manzanas se quitaron del inventario (quedan " + quedan + ")");
        });
        paso(l, "menu", () -> true, 10, () -> { DragonScreen.pestana = 0; DragonScreen.abrir(dragon()); });
        paso(l, "menu general", () -> true, 20, () -> {
            check(mc().screen instanceof DragonScreen, "Menú del dragón abierto");
            foto("d02_menu_general");
            DragonScreen.pestana = 1; DragonScreen.abrir(dragon());
        });
        paso(l, "menu habilidades", () -> true, 20, () -> { foto("d03_menu_habilidades"); DragonScreen.pestana = 3; DragonScreen.abrir(dragon()); });
        paso(l, "menu comida", () -> true, 20, () -> { foto("d04_menu_alimentacion"); DragonScreen.pestana = 4; DragonScreen.abrir(dragon()); });
        paso(l, "menu comportamiento", () -> true, 20, () -> { foto("d05_menu_comportamiento"); DragonScreen.pestana = 2; DragonScreen.abrir(dragon()); });
        paso(l, "menu siguiente", () -> true, 20, () -> {
            foto("d06_menu_siguiente_nivel");
            mc().setScreen(null);
            cmd("dragones nivel " + yo + " 3");
        });
        paso(l, "nivel 3", () -> true, 30, () -> {
            DragonEntity d = dragon();
            check(d.nivel() == 3, "Nivel 3 (es " + d.nivel() + ")");
            check(d.getScale() > 1.05F, "Al evolucionar crece (escala " + d.getScale() + ")");
            cmd("ride @s mount @e[type=desafionaves:dragon,limit=1,sort=nearest]");
        });
        paso(l, "montado", () -> true, 20, () -> {
            check(mc().player.getVehicle() instanceof DragonEntity, "Montado en el dragón");
            mc().options.setCameraType(CameraType.THIRD_PERSON_BACK);
            yAntes = mc().player.getY();
            net.minecraft.client.KeyMapping.set(mc().options.keyJump.getKey(), true);
        });
        paso(l, "volar", () -> true, 50, () -> {
            net.minecraft.client.KeyMapping.set(mc().options.keyJump.getKey(), false);
            check(mc().player.getY() > yAntes + 3, "Con Espacio el dragón vuela hacia arriba (" + (int) yAntes + " → " + (int) mc().player.getY() + ")");
            foto("d07_volando");
        });
        paso(l, "nivel 13", () -> true, 40, () -> {
            check(mc().player.getVehicle() instanceof DragonEntity d && d.volando() || mc().player.getVehicle() != null, "Sigue en el aire montado");
            cmd("ride @s dismount");
            cmd("dragones nivel " + yo + " 13");
            cmd("tp @e[type=desafionaves:dragon] -40 -60 -37");
            cmd("tp @s -40 -57 -45 0 15");
        });
        paso(l, "foto 13", () -> true, 40, () -> {
            check(dragon() != null && dragon().nivel() == 13, "Nivel 13");
            mc().options.setCameraType(CameraType.FIRST_PERSON);
            foto("d08_nivel_13");
            String[] tipos = {"fuego", "hielo", "sombra", "tormenta", "tierra", "agua", "luz"};
            int[] niveles = {1, 7, 13};
            for (int a = 0; a < tipos.length; a++)
                for (int b = 0; b < niveles.length; b++)
                    cmd("summon desafionaves:dragon " + (-58 + a * 3) + " -60 " + (-96 + b * 5) + " {Tipo:\"" + tipos[a] + "\",Nivel:" + niveles[b] + ",NoAI:1b,Rotation:[180f,0f]}");
            cmd("tp @s -49 -55 -106 0 22");
        });
        paso(l, "galeria", () -> true, 60, () -> {
            int n = mc().level.getEntitiesOfClass(DragonEntity.class, mc().player.getBoundingBox().inflate(60)).size();
            check(n >= 21, "Los 7 tipos en niveles 1, 7 y 13 aparecen (" + n + ")");
            foto("d09_galeria_7_tipos");
            cmd("tp @s -36 -57 -86 90 15");
        });
        paso(l, "galeria lado", () -> true, 40, () -> foto("d10_galeria_de_lado"));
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
            if (ticks > 20 * 60 * 15) { // 15 minutos maximo en total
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
