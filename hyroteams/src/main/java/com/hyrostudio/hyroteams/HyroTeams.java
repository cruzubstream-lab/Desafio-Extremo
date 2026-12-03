package com.hyrostudio.hyroteams;

import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

/**
 * HyroTeams - equipos para Desafío Extremo (tecla J o /equipo).
 * El nombre del equipo sale sobre el nick como "(Team nombre) Jugador", NO en el TAB.
 */
@Mod(HyroTeams.MODID)
public class HyroTeams {
    public static final String MODID = "hyroteams";
    public static final Logger LOGGER = LogUtils.getLogger();

    public HyroTeams(IEventBus modBus, ModContainer container) {
        // red, eventos y comandos se registran con @EventBusSubscriber
    }
}
