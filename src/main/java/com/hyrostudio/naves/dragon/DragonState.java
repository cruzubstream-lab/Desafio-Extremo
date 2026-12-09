package com.hyrostudio.naves.dragon;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Quién tiene dragón (uno por jugador) y si los dragones salvajes aparecen solos. Se guarda en el mundo. */
public class DragonState extends SavedData {
    public final Map<UUID, UUID> duenos = new HashMap<>();
    public boolean aparicion = true;

    public static DragonState get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(DragonState::new, DragonState::cargar, null), "desafionaves_dragones");
    }

    public static DragonState cargar(CompoundTag t, HolderLookup.Provider p) {
        DragonState s = new DragonState();
        CompoundTag d = t.getCompound("duenos");
        for (String k : d.getAllKeys()) try { s.duenos.put(UUID.fromString(k), d.getUUID(k)); } catch (Exception ignored) {}
        s.aparicion = !t.contains("aparicion") || t.getBoolean("aparicion");
        return s;
    }

    @Override
    public CompoundTag save(CompoundTag t, HolderLookup.Provider p) {
        CompoundTag d = new CompoundTag();
        duenos.forEach((k, v) -> d.putUUID(k.toString(), v));
        t.put("duenos", d);
        t.putBoolean("aparicion", aparicion);
        return t;
    }

    public boolean tieneDragon(UUID jugador) { return duenos.containsKey(jugador); }
    public void registrar(UUID jugador, UUID dragon) { duenos.put(jugador, dragon); setDirty(); }
    public void quitar(UUID jugador) { if (duenos.remove(jugador) != null) setDirty(); }
}
