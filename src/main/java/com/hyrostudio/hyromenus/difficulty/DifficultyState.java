package com.hyrostudio.hyromenus.difficulty;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Estado guardado en el mundo: cambios activos, modo automatico, contador del dia. */
public class DifficultyState extends SavedData {
    private static final String NAME = "hyromenus_cambios";

    public final List<Integer> active = new ArrayList<>();
    public boolean auto = false;
    public long nextAt = 0L;
    public String day = "";
    public int today = 0;

    public static DifficultyState get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(DifficultyState::new, DifficultyState::load, null), NAME);
    }

    public static DifficultyState load(CompoundTag tag, HolderLookup.Provider registries) {
        DifficultyState s = new DifficultyState();
        for (int n : tag.getIntArray("active")) s.active.add(n);
        s.auto = tag.getBoolean("auto");
        s.nextAt = tag.getLong("nextAt");
        s.day = tag.getString("day");
        s.today = tag.getInt("today");
        return s;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putIntArray("active", active.stream().mapToInt(Integer::intValue).toArray());
        tag.putBoolean("auto", auto);
        tag.putLong("nextAt", nextAt);
        tag.putString("day", day);
        tag.putInt("today", today);
        return tag;
    }

    @Override
    public String toString() {
        return Arrays.toString(active.toArray());
    }
}
