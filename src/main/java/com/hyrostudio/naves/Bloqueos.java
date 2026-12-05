package com.hyrostudio.naves;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;

/**
 * Bloqueos compartidos entre los mods del evento, guardados en el "command storage" del mundo
 * (desafio:bloqueos). Ejemplo: {dimensiones:{"desafionaves:venus":"Se desbloquea el día 4"}}.
 * Lo escribe el sistema del evento (calendario / menú de bloqueos); aquí solo se lee.
 */
public final class Bloqueos {
    private Bloqueos() {}

    public static final ResourceLocation STORAGE = ResourceLocation.fromNamespaceAndPath("desafio", "bloqueos");

    private static CompoundTag dims(MinecraftServer server) {
        CompoundTag root = server.getCommandStorage().get(STORAGE);
        return root.getCompound("dimensiones");
    }

    public static boolean dimensionBloqueada(MinecraftServer server, ResourceKey<Level> dim) {
        return dims(server).contains(dim.location().toString());
    }

    public static String motivo(MinecraftServer server, ResourceKey<Level> dim) {
        String m = dims(server).getString(dim.location().toString());
        return m.isEmpty() ? "" : m;
    }
}
