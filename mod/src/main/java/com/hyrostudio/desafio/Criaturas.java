package com.hyrostudio.desafio;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Criaturas del mod (yōkai y jefes). */
public final class Criaturas {
    private Criaturas() {}

    public static final DeferredRegister<EntityType<?>> ENTIDADES = DeferredRegister.create(Registries.ENTITY_TYPE, DesafioMod.MODID);

    public static void atributos(EntityAttributeCreationEvent e) {
    }
}
