package com.hyrostudio.naves.cliente;

import com.hyrostudio.naves.NaveEntity;
import com.hyrostudio.naves.NavesMod;
import com.hyrostudio.naves.venus.Venus;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterDimensionSpecialEffectsEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import org.lwjgl.glfw.GLFW;

/** Registro de todo lo del cliente: render de naves, cielo del espacio, HUD, tecla del panel y camara. */
public final class ClienteNaves {
    private ClienteNaves() {}

    public static final KeyMapping PANEL = new KeyMapping("key.desafionaves.panel", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, "key.categories.desafionaves");

    private static CameraType camaraAntes = null;

    /** Multiplicador de la distancia de la camara en 3a persona (lo usa CameraMixin). */
    public static float factorZoom() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.player.getVehicle() instanceof NaveEntity nave && nave.volando()) {
            return switch (nave.tipo) {
                case GRANDE -> 4.2F;
                case MEDIANA -> 3.2F;
                case PEQUENA -> 2.3F;
            };
        }
        return 1F;
    }

    @EventBusSubscriber(modid = NavesMod.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class ModBus {
        @SubscribeEvent
        public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
            e.registerEntityRenderer(NavesMod.NAVE_PEQUENA.get(), NaveRenderer::new);
            e.registerEntityRenderer(NavesMod.NAVE_MEDIANA.get(), NaveRenderer::new);
            e.registerEntityRenderer(NavesMod.NAVE_GRANDE.get(), NaveRenderer::new);
            e.registerEntityRenderer(Venus.ESCORPION.get(), c -> new MobVoxelRenderer<>(c, "escorpion", 1.0F, 0.8F, false));
            e.registerEntityRenderer(Venus.MEDUSA.get(), c -> new MobVoxelRenderer<>(c, "medusa", 1.0F, 0.6F, true));
            e.registerEntityRenderer(Venus.GOLEM.get(), c -> new MobVoxelRenderer<>(c, "golem", 1.0F, 0F, false));
            e.registerEntityRenderer(Venus.AVE.get(), c -> new MobVoxelRenderer<>(c, "ave", 1.0F, 0F, true));
            e.registerEntityRenderer(Venus.GUSANO.get(), c -> new MobVoxelRenderer<>(c, "gusano", 1.0F, 0F, false));
            e.registerEntityRenderer(com.hyrostudio.naves.dragon.Dragones.DRAGON.get(), DragonRenderer::new);
        }

        @SubscribeEvent
        public static void setup(net.neoforged.fml.event.lifecycle.FMLClientSetupEvent e) {
            com.hyrostudio.naves.dragon.DragonEntity.ABRIR_MENU = DragonScreen::abrir;
            com.hyrostudio.naves.dragon.DragonEntity.SUBIR = () -> Minecraft.getInstance().options.keyJump.isDown();
            com.hyrostudio.naves.dragon.DragonEntity.BAJAR = () -> Minecraft.getInstance().options.keySprint.isDown();
        }

        @SubscribeEvent
        public static void cielos(RegisterDimensionSpecialEffectsEvent e) {
            e.register(NavesMod.id("espacio"), new CieloEspacio());
        }

        @SubscribeEvent
        public static void hud(RegisterGuiLayersEvent e) {
            e.registerAboveAll(NavesMod.id("hud_nave"), HudNave::render);
        }

        @SubscribeEvent
        public static void teclas(RegisterKeyMappingsEvent e) {
            e.register(PANEL);
        }
    }

    private static final java.util.Set<net.minecraft.resources.ResourceLocation> OCULTAR_EN_VUELO = java.util.Set.of(
            VanillaGuiLayers.HOTBAR, VanillaGuiLayers.PLAYER_HEALTH, VanillaGuiLayers.ARMOR_LEVEL, VanillaGuiLayers.FOOD_LEVEL,
            VanillaGuiLayers.AIR_LEVEL, VanillaGuiLayers.VEHICLE_HEALTH, VanillaGuiLayers.EXPERIENCE_BAR,
            VanillaGuiLayers.EXPERIENCE_LEVEL, VanillaGuiLayers.JUMP_METER, VanillaGuiLayers.SELECTED_ITEM_NAME,
            VanillaGuiLayers.CROSSHAIR, VanillaGuiLayers.EFFECTS);

    @EventBusSubscriber(modid = NavesMod.MODID, value = Dist.CLIENT)
    public static final class Juego {
        /** Durante el vuelo no se ve la barra de objetos, vida, hambre, experiencia ni la mira. */
        @SubscribeEvent
        public static void ocultarHud(RenderGuiLayerEvent.Pre e) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null && mc.player.getVehicle() instanceof NaveEntity nave && nave.volando()
                    && OCULTAR_EN_VUELO.contains(e.getName())) {
                e.setCanceled(true);
            }
        }

        @SubscribeEvent
        public static void tick(ClientTickEvent.Post e) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null) return;
            NaveEntity nave = mc.player.getVehicle() instanceof NaveEntity n ? n : null;
            while (PANEL.consumeClick()) {
                if (nave != null && mc.screen == null) mc.setScreen(new PanelNave(nave));
            }
            // gotas acidas verdes durante la lluvia de Venus
            if (mc.level.dimension() == NavesMod.VENUS && mc.level.isRaining() && !mc.isPaused()) {
                var r = mc.level.random;
                for (int i = 0; i < 8; i++) {
                    mc.level.addParticle(net.minecraft.core.particles.ParticleTypes.ITEM_SLIME,
                            mc.player.getX() + (r.nextDouble() - 0.5) * 20, mc.player.getY() + 6 + r.nextDouble() * 4,
                            mc.player.getZ() + (r.nextDouble() - 0.5) * 20, 0, -0.5, 0);
                }
            }
            // camara en tercera persona durante el vuelo (y se devuelve la de antes al aterrizar)
            boolean volando = nave != null && nave.volando();
            if (volando) {
                if (camaraAntes == null) camaraAntes = mc.options.getCameraType();
                if (mc.options.getCameraType() != CameraType.THIRD_PERSON_BACK) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            } else if (camaraAntes != null) {
                mc.options.setCameraType(camaraAntes);
                camaraAntes = null;
            }
        }
    }
}
