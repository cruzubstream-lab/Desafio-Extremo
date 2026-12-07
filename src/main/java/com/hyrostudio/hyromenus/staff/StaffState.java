package com.hyrostudio.hyromenus.staff;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Silencios, control del chat de voz y mensajes /helpop guardados en el mundo. */
public class StaffState extends SavedData {
    /** uuid -> fin del silencio en ms (-1 = permanente) */
    public final Map<UUID, Long> muteHasta = new HashMap<>();
    public final Map<UUID, String> muteRazon = new HashMap<>();
    public final Map<UUID, String> nombres = new HashMap<>();
    public boolean vozSoloStaff = false;
    /** Servidor cerrado: solo pueden entrar los OP. */
    public boolean cerrado = false;
    public final Set<UUID> vozPermitidos = new HashSet<>();
    public final Set<UUID> vozBloqueados = new HashSet<>();
    public final List<String> helpops = new ArrayList<>();

    public static StaffState get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(StaffState::new, StaffState::cargar, null), "hyromenus_staff");
    }

    public boolean silenciado(UUID id) {
        Long h = muteHasta.get(id);
        if (h == null) return false;
        if (h != -1 && h < System.currentTimeMillis()) {
            muteHasta.remove(id);
            muteRazon.remove(id);
            setDirty();
            return false;
        }
        return true;
    }

    private static Set<UUID> leerSet(ListTag l) {
        Set<UUID> s = new HashSet<>();
        for (Tag t : l) try { s.add(UUID.fromString(t.getAsString())); } catch (Exception ignored) {}
        return s;
    }

    private static ListTag lista(Iterable<?> s) {
        ListTag l = new ListTag();
        for (Object o : s) l.add(StringTag.valueOf(o.toString()));
        return l;
    }

    public static StaffState cargar(CompoundTag t, HolderLookup.Provider p) {
        StaffState s = new StaffState();
        CompoundTag m = t.getCompound("mutes");
        for (String k : m.getAllKeys()) {
            try {
                UUID id = UUID.fromString(k);
                CompoundTag e = m.getCompound(k);
                s.muteHasta.put(id, e.getLong("hasta"));
                s.muteRazon.put(id, e.getString("razon"));
            } catch (Exception ignored) {}
        }
        CompoundTag n = t.getCompound("nombres");
        for (String k : n.getAllKeys()) try { s.nombres.put(UUID.fromString(k), n.getString(k)); } catch (Exception ignored) {}
        s.vozSoloStaff = t.getBoolean("vozSoloStaff");
        s.cerrado = t.getBoolean("cerrado");
        s.vozPermitidos.addAll(leerSet(t.getList("vozPermitidos", Tag.TAG_STRING)));
        s.vozBloqueados.addAll(leerSet(t.getList("vozBloqueados", Tag.TAG_STRING)));
        for (Tag x : t.getList("helpops", Tag.TAG_STRING)) s.helpops.add(x.getAsString());
        return s;
    }

    @Override
    public CompoundTag save(CompoundTag t, HolderLookup.Provider p) {
        CompoundTag m = new CompoundTag();
        for (var e : muteHasta.entrySet()) {
            CompoundTag x = new CompoundTag();
            x.putLong("hasta", e.getValue());
            x.putString("razon", muteRazon.getOrDefault(e.getKey(), ""));
            m.put(e.getKey().toString(), x);
        }
        t.put("mutes", m);
        CompoundTag n = new CompoundTag();
        nombres.forEach((k, v) -> n.putString(k.toString(), v));
        t.put("nombres", n);
        t.putBoolean("vozSoloStaff", vozSoloStaff);
        t.putBoolean("cerrado", cerrado);
        t.put("vozPermitidos", lista(vozPermitidos));
        t.put("vozBloqueados", lista(vozBloqueados));
        t.put("helpops", lista(helpops));
        return t;
    }
}
