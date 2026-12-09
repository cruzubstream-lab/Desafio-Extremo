package com.hyrostudio.hyromenus;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Vidas doradas guardadas en el MUNDO (no en el jugador). Asi no se pierden ni se regeneran aunque un
 * plugin de login (AuthMe, etc.) recargue los datos del jugador al poner /login.
 */
public class VidasState extends SavedData {
    public final Map<UUID, Integer> vidas = new HashMap<>();
    /** Ultimo /evento reiniciar que recibio cada jugador. */
    public final Map<UUID, Integer> reinicio = new HashMap<>();

    public static VidasState get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(VidasState::new, VidasState::cargar, null), "hyromenus_vidas");
    }

    public static VidasState cargar(CompoundTag t, HolderLookup.Provider p) {
        VidasState s = new VidasState();
        CompoundTag v = t.getCompound("vidas");
        for (String k : v.getAllKeys()) try { s.vidas.put(UUID.fromString(k), v.getInt(k)); } catch (Exception ignored) {}
        CompoundTag r = t.getCompound("reinicio");
        for (String k : r.getAllKeys()) try { s.reinicio.put(UUID.fromString(k), r.getInt(k)); } catch (Exception ignored) {}
        return s;
    }

    @Override
    public CompoundTag save(CompoundTag t, HolderLookup.Provider p) {
        CompoundTag v = new CompoundTag();
        vidas.forEach((k, n) -> v.putInt(k.toString(), n));
        t.put("vidas", v);
        CompoundTag r = new CompoundTag();
        reinicio.forEach((k, n) -> r.putInt(k.toString(), n));
        t.put("reinicio", r);
        return t;
    }
}
