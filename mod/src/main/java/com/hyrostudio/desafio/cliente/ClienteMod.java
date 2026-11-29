package com.hyrostudio.desafio.cliente;

import com.hyrostudio.desafio.Criaturas;
import com.hyrostudio.desafio.DesafioMod;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Registro de modelos y renders (solo cliente). */
@EventBusSubscriber(modid = DesafioMod.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClienteMod {
    private ClienteMod() {}

    static ModelLayerLocation capa(String n) { return new ModelLayerLocation(DesafioMod.id(n), "main"); }

    public static final ModelLayerLocation ONI = capa("oni"), TENGU = capa("tengu"), KAPPA = capa("kappa"), YUREI = capa("yurei"),
            GAKI = capa("gaki"), JOROGUMO = capa("jorogumo"), TAMAMO = capa("tamamo"), OROCHI = capa("orochi");

    @SubscribeEvent
    public static void capas(EntityRenderersEvent.RegisterLayerDefinitions e) {
        e.registerLayerDefinition(ONI, Capas::oni);
        e.registerLayerDefinition(TENGU, Capas::tengu);
        e.registerLayerDefinition(KAPPA, Capas::kappa);
        e.registerLayerDefinition(YUREI, Capas::yurei);
        e.registerLayerDefinition(GAKI, Capas::gaki);
        e.registerLayerDefinition(JOROGUMO, Capas::jorogumo);
        e.registerLayerDefinition(TAMAMO, Capas::tamamo);
        e.registerLayerDefinition(OROCHI, Capas::orochi);
    }

    @SubscribeEvent
    public static void renders(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(Criaturas.ONI.get(), c -> new RenderCriatura<>(c, ONI, "oni", "oni", 1.0F, 0.6F, false));
        e.registerEntityRenderer(Criaturas.TENGU.get(), c -> new RenderCriatura<>(c, TENGU, "tengu", "tengu", 1.0F, 0.5F, false));
        e.registerEntityRenderer(Criaturas.KAPPA.get(), c -> new RenderCriatura<>(c, KAPPA, "kappa", "kappa", 1.0F, 0.5F, false));
        e.registerEntityRenderer(Criaturas.YUREI.get(), c -> new RenderCriatura<>(c, YUREI, "yurei", "yurei", 1.0F, 0.3F, true));
        e.registerEntityRenderer(Criaturas.GAKI.get(), c -> new RenderCriatura<>(c, GAKI, "gaki", "gaki", 1.0F, 0.5F, false));
        e.registerEntityRenderer(Criaturas.HIJA_JOROGUMO.get(), c -> new RenderCriatura<>(c, JOROGUMO, "jorogumo", "joro_cria", 0.6F, 1.0F, false));
        e.registerEntityRenderer(Criaturas.SHUTEN.get(), c -> new RenderCriatura<>(c, ONI, "oni", "shuten", 2.2F, 0.6F, false));
        e.registerEntityRenderer(Criaturas.TAMAMO.get(), c -> new RenderCriatura<>(c, TAMAMO, "tamamo", "tamamo", 1.8F, 0.8F, false));
        e.registerEntityRenderer(Criaturas.JOROGUMO.get(), c -> new RenderCriatura<>(c, JOROGUMO, "jorogumo", "jorogumo", 2.4F, 1.0F, false));
        e.registerEntityRenderer(Criaturas.OROCHI.get(), c -> new RenderCriatura<>(c, OROCHI, "orochi", "orochi", 2.6F, 1.5F, false));
    }
}
