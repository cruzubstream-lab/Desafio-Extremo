package com.hyrostudio.hyromenus.client;

import com.hyrostudio.hyromenus.HyroMenus;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.CustomizeGuiOverlayEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/** Vidas arriba en el centro de la pantalla: corazones dorados (llenos = vidas que quedan). */
public final class LivesHud {
    private LivesHud() {}

    static final ResourceLocation FULL = ResourceLocation.fromNamespaceAndPath(HyroMenus.MODID, "textures/gui/heart_full.png");
    static final ResourceLocation EMPTY = ResourceLocation.fromNamespaceAndPath(HyroMenus.MODID, "textures/gui/heart_empty.png");
    static final int W = 13, H = 12, GAP = 3;

    /** Parte de abajo de las barras de jefe de este fotograma (para no taparlas). */
    private static int bossBottom = 0;

    @EventBusSubscriber(modid = HyroMenus.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class ModBus {
        @SubscribeEvent
        public static void layers(RegisterGuiLayersEvent event) {
            event.registerAbove(VanillaGuiLayers.BOSS_OVERLAY,
                    ResourceLocation.fromNamespaceAndPath(HyroMenus.MODID, "lives"), LivesHud::render);
        }
    }

    @EventBusSubscriber(modid = HyroMenus.MODID, value = Dist.CLIENT)
    public static final class GameBus {
        @SubscribeEvent
        public static void pre(RenderGuiEvent.Pre event) { bossBottom = 0; }

        @SubscribeEvent
        public static void boss(CustomizeGuiOverlayEvent.BossEventProgress event) {
            bossBottom = Math.max(bossBottom, event.getY() + event.getIncrement());
        }
    }

    public static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) return;
        int y = bossBottom > 0 ? bossBottom + 2 : 4;
        if (ClientData.livesEnabled && ClientData.lives >= 0) {
            int lives = ClientData.lives;
            int max = Math.max(lives, Math.max(1, ClientData.livesMax));
            int total = max * W + (max - 1) * GAP;
            int x = (g.guiWidth() - total) / 2;
            RenderSystem.enableBlend();
            for (int i = 0; i < max; i++) {
                g.blit(i < lives ? FULL : EMPTY, x + i * (W + GAP), y, 0, 0, W, H, W, H);
            }
            RenderSystem.disableBlend();
            y += H + 2;
        }
        // indicador del PvP justo debajo de los corazones (solo eso, sin brújula ni coordenadas)
        if (ClientData.pvpKnown && (ClientData.pvpAuto || ClientData.pvpOn)) {
            String text = ClientData.pvpOn ? "PvP Activado" : "PvP Desactivado";
            int color;
            if (ClientData.pvpOn) {
                // parpadeo suave en rojo
                float k = 0.75f + 0.25f * (float) Math.sin(net.minecraft.Util.getMillis() / 250.0);
                color = 0xFF000000 | (Math.round(255 * k) << 16) | (Math.round(70 * k) << 8) | Math.round(70 * k);
            } else color = 0xFF55FF55;
            g.drawCenteredString(mc.font, text, g.guiWidth() / 2, y, color);
        }
    }
}
