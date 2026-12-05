package com.hyrostudio.hyromenus.client.navidad;

import com.hyrostudio.hyromenus.HyroMenus;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Cliente: gorros de Navidad en todos los mobs y textura de las mutaciones. */
public final class ClienteMobs {
    private ClienteMobs() {}

    public static final ResourceLocation PATRON = ResourceLocation.fromNamespaceAndPath(HyroMenus.MODID, "textures/entity/mutacion.png");
    private static final Map<Integer, Integer> MUTADOS = new HashMap<>();
    static final Set<Integer> DIBUJADOS = new HashSet<>();

    public static boolean gorros() {
        return true;
    }

    public static void mutacion(int id, int color) {
        if (color == 0) MUTADOS.remove(id);
        else MUTADOS.put(id, color);
    }

    public static int color(int id) {
        return MUTADOS.getOrDefault(id, 0);
    }

    private static boolean conGorro(LivingEntity e) {
        return !(e instanceof Player) && !(e instanceof ArmorStand);
    }

    @EventBusSubscriber(modid = HyroMenus.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class ModBus {
        @SuppressWarnings({"unchecked", "rawtypes"})
        @SubscribeEvent
        public static void capas(EntityRenderersEvent.AddLayers e) {
            int n = 0;
            for (EntityType<?> t : e.getEntityTypes()) {
                if (t == EntityType.PLAYER || t == EntityType.ARMOR_STAND) continue;
                EntityRenderer<?> r = e.getRenderer(t);
                if (r instanceof LivingEntityRenderer lr) {
                    lr.addLayer(new CapaNavidad(lr));
                    n++;
                }
            }
            HyroMenus.LOGGER.info("[HyroMenus] Gorros de Navidad en {} tipos de mob", n);
        }
    }

    @EventBusSubscriber(modid = HyroMenus.MODID, value = Dist.CLIENT)
    public static final class GameBus {
        @SubscribeEvent
        public static void salir(ClientPlayerNetworkEvent.LoggingOut e) {
            MUTADOS.clear();
        }

        /** Mobs sin cabeza reconocible (arañas, slimes, creepers raros...): el gorro va encima, mirando a donde mira. */
        @SubscribeEvent
        public static void despues(RenderLivingEvent.Post<?, ?> e) {
            LivingEntity en = e.getEntity();
            if (DIBUJADOS.remove(en.getId())) return;
            if (!conGorro(en) || en.isInvisible() || !gorros()) return;
            PoseStack ps = e.getPoseStack();
            float pt = e.getPartialTick();
            float yaw = Mth.rotLerp(pt, en.yHeadRotO, en.yHeadRot);
            float w = Mth.clamp(en.getBbWidth() * 0.5F, 0.28F, 0.9F);
            float adelante = en instanceof net.minecraft.world.entity.monster.Spider ? en.getBbWidth() * 0.42F : 0F;
            ps.pushPose();
            ps.mulPose(Axis.YP.rotationDegrees(180F - yaw));
            ps.translate(0, en.getBbHeight() - 0.02F, -adelante);
            VertexConsumer vc = e.getMultiBufferSource().getBuffer(RenderType.entityCutoutNoCull(GorroNavidad.TEXTURA));
            int ov = OverlayTexture.pack(0, OverlayTexture.v(en.hurtTime > 0 || en.deathTime > 0));
            GorroNavidad.gorro(ps.last(), vc, e.getPackedLight(), ov, w, GorroNavidad.variante(en.getUUID()));
            ps.popPose();
        }
    }
}
