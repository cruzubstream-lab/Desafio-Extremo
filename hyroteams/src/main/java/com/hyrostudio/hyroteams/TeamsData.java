package com.hyrostudio.hyroteams;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Equipos guardados en el mundo (data/hyroteams.dat). */
public class TeamsData extends SavedData {
    private static final String NAME = "hyroteams";
    public static final int CHAT_LIMIT = 80;

    public static class Msg {
        public final String name, text;
        public final long time;
        public Msg(String name, long time, String text) { this.name = name; this.time = time; this.text = text; }
    }

    public static class Team {
        public int id;
        public String name;
        public int color;
        public UUID owner;
        public final List<UUID> members = new ArrayList<>();
        public final Map<UUID, String> names = new HashMap<>();
        public final List<Msg> chat = new ArrayList<>();
    }

    public final Map<Integer, Team> teams = new LinkedHashMap<>();
    /** jugador invitado → equipos que lo invitaron */
    public final Map<UUID, Set<Integer>> invites = new HashMap<>();
    public int nextId = 1;
    public int maxMembers = 5;

    public static TeamsData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(TeamsData::new, TeamsData::load, null), NAME);
    }

    public Team teamOf(UUID player) {
        for (Team t : teams.values()) if (t.members.contains(player)) return t;
        return null;
    }

    public Team byName(String name) {
        for (Team t : teams.values()) if (t.name.equalsIgnoreCase(name.trim())) return t;
        return null;
    }

    public Team colorOwner(int color) {
        for (Team t : teams.values()) if (t.color == color) return t;
        return null;
    }

    public Set<Integer> invitesOf(UUID player) {
        return invites.computeIfAbsent(player, k -> new HashSet<>());
    }

    public static TeamsData load(CompoundTag tag, HolderLookup.Provider registries) {
        TeamsData d = new TeamsData();
        d.nextId = Math.max(1, tag.getInt("nextId"));
        if (tag.contains("maxMembers")) d.maxMembers = tag.getInt("maxMembers");
        for (Tag e : tag.getList("teams", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) e;
            Team t = new Team();
            t.id = c.getInt("id");
            t.name = c.getString("name");
            t.color = c.getInt("color");
            t.owner = c.getUUID("owner");
            for (Tag m : c.getList("members", Tag.TAG_COMPOUND)) {
                CompoundTag mc = (CompoundTag) m;
                UUID u = mc.getUUID("uuid");
                t.members.add(u);
                t.names.put(u, mc.getString("name"));
            }
            for (Tag m : c.getList("chat", Tag.TAG_COMPOUND)) {
                CompoundTag mc = (CompoundTag) m;
                t.chat.add(new Msg(mc.getString("n"), mc.getLong("t"), mc.getString("m")));
            }
            d.teams.put(t.id, t);
            d.nextId = Math.max(d.nextId, t.id + 1);
        }
        for (Tag e : tag.getList("invites", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) e;
            Set<Integer> s = new HashSet<>();
            for (int id : c.getIntArray("teams")) if (d.teams.containsKey(id)) s.add(id);
            if (!s.isEmpty()) d.invites.put(c.getUUID("player"), s);
        }
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("nextId", nextId);
        tag.putInt("maxMembers", maxMembers);
        ListTag list = new ListTag();
        for (Team t : teams.values()) {
            CompoundTag c = new CompoundTag();
            c.putInt("id", t.id);
            c.putString("name", t.name);
            c.putInt("color", t.color);
            c.putUUID("owner", t.owner);
            ListTag ms = new ListTag();
            for (UUID u : t.members) {
                CompoundTag mc = new CompoundTag();
                mc.putUUID("uuid", u);
                mc.putString("name", t.names.getOrDefault(u, "?"));
                ms.add(mc);
            }
            c.put("members", ms);
            ListTag ch = new ListTag();
            for (Msg m : t.chat) {
                CompoundTag mc = new CompoundTag();
                mc.putString("n", m.name);
                mc.putLong("t", m.time);
                mc.putString("m", m.text);
                ch.add(mc);
            }
            c.put("chat", ch);
            list.add(c);
        }
        tag.put("teams", list);
        ListTag inv = new ListTag();
        for (Map.Entry<UUID, Set<Integer>> e : invites.entrySet()) {
            if (e.getValue().isEmpty()) continue;
            CompoundTag c = new CompoundTag();
            c.putUUID("player", e.getKey());
            c.putIntArray("teams", e.getValue().stream().mapToInt(Integer::intValue).toArray());
            inv.add(c);
        }
        tag.put("invites", inv);
        return tag;
    }
}
