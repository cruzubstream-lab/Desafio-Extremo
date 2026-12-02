package com.hyrostudio.hyromenus;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Progreso de un jugador: contador por mision y misiones ya reclamadas. */
public class PlayerQuestData {
    public static final Codec<PlayerQuestData> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("progress", Map.of()).forGetter((PlayerQuestData d) -> d.progress),
            Codec.STRING.listOf().optionalFieldOf("claimed", List.of()).forGetter((PlayerQuestData d) -> (List<String>) new ArrayList<>(d.claimed))
    ).apply(i, PlayerQuestData::new));

    private final Map<String, Integer> progress;
    private final Set<String> claimed;

    public PlayerQuestData() {
        this(Map.of(), List.of());
    }

    public PlayerQuestData(Map<String, Integer> progress, List<String> claimed) {
        this.progress = new HashMap<>(progress);
        this.claimed = new HashSet<>(claimed);
    }

    public int getProgress(String id) {
        return progress.getOrDefault(id, 0);
    }

    public void setProgress(String id, int value) {
        progress.put(id, value);
    }

    public boolean isClaimed(String id) {
        return claimed.contains(id);
    }

    public void setClaimed(String id) {
        claimed.add(id);
    }

    public void reset() {
        progress.clear();
        claimed.clear();
    }
}
