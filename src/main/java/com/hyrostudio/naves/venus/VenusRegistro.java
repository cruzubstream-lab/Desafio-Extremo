package com.hyrostudio.naves.venus;

import com.hyrostudio.naves.NavesMod;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;

@EventBusSubscriber(modid = NavesMod.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class VenusRegistro {
    private VenusRegistro() {}

    @SubscribeEvent
    public static void atributos(EntityAttributeCreationEvent e) {
        e.put(Venus.ESCORPION.get(), Escorpion.atributos().build());
        e.put(Venus.MEDUSA.get(), MedusaAcida.atributos().build());
    }

    @SubscribeEvent
    public static void spawns(RegisterSpawnPlacementsEvent e) {
        e.register(Venus.ESCORPION.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Monster::checkAnyLightMonsterSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        e.register(Venus.MEDUSA.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Monster::checkAnyLightMonsterSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
    }
}
