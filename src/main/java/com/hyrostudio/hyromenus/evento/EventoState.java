package com.hyrostudio.hyromenus.evento;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Estado del evento guardado en el mundo. */
public class EventoState extends SavedData {
    public int diaActual = 0;                          // 0 = ningun dia activo
    public int reinicio = 0;                           // sube con /evento reiniciar
    public final Set<Integer> diasActivados = new LinkedHashSet<>();
    public boolean pvp = false;
    public long pvpCambioEn = 0;                       // ms
    public long proximaGlobalEn = 0;                   // ms
    public final Set<String> globalesHechas = new HashSet<>();
    // mision global en curso
    public String globalId = "";
    public long globalFin = 0;                         // ms
    public final Map<UUID, Integer> globalProgreso = new HashMap<>();
    public final Set<UUID> globalCompletada = new HashSet<>();
    // vidas doradas y corazones
    public final Map<UUID, Integer> vidas = new HashMap<>();
    public final Map<UUID, Integer> corazones = new HashMap<>();   // +1 / -1 por mision global
    public final Set<UUID> eliminados = new HashSet<>();

    public static EventoState get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(EventoState::new, EventoState::cargar, null), "hyromenus_evento");
    }

    public int vidas(UUID id, int def) {
        return vidas.getOrDefault(id, def);
    }

    public int corazones(UUID id) {
        return corazones.getOrDefault(id, 0);
    }

    private static CompoundTag mapa(Map<UUID, Integer> m) {
        CompoundTag t = new CompoundTag();
        m.forEach((k, v) -> t.putInt(k.toString(), v));
        return t;
    }

    private static void leerMapa(CompoundTag t, Map<UUID, Integer> m) {
        for (String k : t.getAllKeys()) {
            try { m.put(UUID.fromString(k), t.getInt(k)); } catch (Exception ignored) {}
        }
    }

    private static ListTag lista(Set<?> s) {
        ListTag l = new ListTag();
        for (Object o : s) l.add(StringTag.valueOf(o.toString()));
        return l;
    }

    public static EventoState cargar(CompoundTag t, HolderLookup.Provider p) {
        EventoState s = new EventoState();
        s.diaActual = t.getInt("dia");
        s.reinicio = t.getInt("reinicio");
        for (int d : t.getIntArray("dias")) s.diasActivados.add(d);
        s.pvp = t.getBoolean("pvp");
        s.pvpCambioEn = t.getLong("pvpCambio");
        s.proximaGlobalEn = t.getLong("proxGlobal");
        for (Tag x : t.getList("hechas", Tag.TAG_STRING)) s.globalesHechas.add(x.getAsString());
        s.globalId = t.getString("global");
        s.globalFin = t.getLong("globalFin");
        leerMapa(t.getCompound("progreso"), s.globalProgreso);
        for (Tag x : t.getList("completada", Tag.TAG_STRING)) s.globalCompletada.add(UUID.fromString(x.getAsString()));
        leerMapa(t.getCompound("vidas"), s.vidas);
        leerMapa(t.getCompound("corazones"), s.corazones);
        for (Tag x : t.getList("eliminados", Tag.TAG_STRING)) s.eliminados.add(UUID.fromString(x.getAsString()));
        return s;
    }

    @Override
    public CompoundTag save(CompoundTag t, HolderLookup.Provider p) {
        t.putInt("dia", diaActual);
        t.putInt("reinicio", reinicio);
        t.putIntArray("dias", diasActivados.stream().mapToInt(Integer::intValue).toArray());
        t.putBoolean("pvp", pvp);
        t.putLong("pvpCambio", pvpCambioEn);
        t.putLong("proxGlobal", proximaGlobalEn);
        t.put("hechas", lista(globalesHechas));
        t.putString("global", globalId);
        t.putLong("globalFin", globalFin);
        t.put("progreso", mapa(globalProgreso));
        t.put("completada", lista(globalCompletada));
        t.put("vidas", mapa(vidas));
        t.put("corazones", mapa(corazones));
        t.put("eliminados", lista(eliminados));
        return t;
    }
}
