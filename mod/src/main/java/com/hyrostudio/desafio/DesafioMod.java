package com.hyrostudio.desafio;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Desafío Extremo — mod de HyroStudio (NeoForge 1.21.1).
 * Objetos legendarios japoneses, materiales de yōkai, criaturas y jefes con modelos propios.
 * Las reglas del evento (vidas, gulag, ruleta, horario...) las lleva el plugin de Paper.
 */
@Mod(DesafioMod.MODID)
public class DesafioMod {
    public static final String MODID = "desafioextremo";

    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> PESTANA = TABS.register("desafio", () -> CreativeModeTab.builder()
            .title(Component.literal("Desafío Extremo"))
            .icon(() -> new ItemStack(Objetos.KUSANAGI.get()))
            .displayItems((params, out) -> Objetos.ITEMS.getEntries().forEach(i -> out.accept(i.get())))
            .build());

    public DesafioMod(IEventBus modBus, ModContainer container) {
        Objetos.MATERIALES_ARMADURA.register(modBus);
        Objetos.ITEMS.register(modBus);
        Criaturas.ENTIDADES.register(modBus);
        TABS.register(modBus);
        modBus.addListener(Criaturas::atributos);
        modBus.addListener(Criaturas::apariciones);
        NeoForge.EVENT_BUS.register(Combate.class);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }
}
