package com.hyrostudio.naves.venus;

import com.hyrostudio.naves.NavesMod;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.ai.attributes.Attributes;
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
        e.put(Venus.GOLEM.get(), GolemBasalto.atributos().build());
        e.put(Venus.AVE.get(), net.minecraft.world.entity.monster.Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 22.0).add(Attributes.ATTACK_DAMAGE, 5.0).add(Attributes.FLYING_SPEED, 0.6).build());
        e.put(Venus.GUSANO.get(), GusanoAzufre.atributos().build());
    }

    @SubscribeEvent
    public static void spawns(RegisterSpawnPlacementsEvent e) {
        for (var t : java.util.List.of(Venus.GOLEM.get(), Venus.GUSANO.get(), Venus.AVE.get())) {
            e.register(t, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    (type, lvl, reason, pos, rnd) -> lvl.getDifficulty() != net.minecraft.world.Difficulty.PEACEFUL,
                    RegisterSpawnPlacementsEvent.Operation.REPLACE);
        }
        e.register(Venus.ESCORPION.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Monster::checkAnyLightMonsterSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        e.register(Venus.MEDUSA.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Monster::checkAnyLightMonsterSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
    }
}
