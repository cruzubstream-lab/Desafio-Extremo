package com.hyrostudio.hyromenus;

import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

/**
 * HyroMenus - menu de Misiones, Intercambios y Recetas (tecla G).
 * Hecho para HyroStudio. NeoForge 1.21.1.
 */
@Mod(HyroMenus.MODID)
public class HyroMenus {
    public static final String MODID = "hyromenus";
    public static final Logger LOGGER = LogUtils.getLogger();

    public HyroMenus(IEventBus modBus, ModContainer container) {
        ModAttachments.ATTACHMENTS.register(modBus);
        ExtraHearts.ITEMS.register(modBus);
        com.hyrostudio.hyromenus.mobs.ModEfectos.EFECTOS.register(modBus);
        // La red se registra con @EventBusSubscriber en network.Network
        // Los eventos del servidor se registran con @EventBusSubscriber en ServerLogic
    }
}
