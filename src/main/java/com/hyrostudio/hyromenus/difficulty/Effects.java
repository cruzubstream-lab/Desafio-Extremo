package com.hyrostudio.hyromenus.difficulty;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import java.util.HashMap;
import java.util.Map;

/** Suma de los efectos de todos los cambios activos. */
public class Effects {
    public double mobHealth, mobDamage, mobSpeed, mobFollow;
    public double playerDamage, fallDamage, fireDamage, knockback, armor, xp;
    public double playerHearts, toolWear;
    public double oreLoss, dropLoss, foodPoison, extraSpawn, lightning, curse, hungerDrain, waterDamage;
    public boolean noRegen, noSleep, sunBurn, mobsFireproof, eternalNight, spiderPoison, zombieHunger, skeletonWither, mobFire;
    public final Map<String, Integer> playerEffects = new HashMap<>();
    public final Map<String, Integer> mobEffects = new HashMap<>();
    /** Tipos de mob transformados (mutaciones), p. ej. "minecraft:zombie". */
    public final java.util.Set<String> mutaciones = new java.util.HashSet<>();

    public static Effects compute(Iterable<Integer> active) {
        Effects e = new Effects();
        for (int n : active) {
            JsonObject change = DifficultyConfig.byNumber(n);
            if (change != null && change.has("effects")) e.add(change.getAsJsonObject("effects"));
        }
        return e;
    }

    private void add(JsonObject eff) {
        for (Map.Entry<String, JsonElement> en : eff.entrySet()) {
            String k = en.getKey();
            JsonElement v = en.getValue();
            if (v.isJsonObject()) {
                Map<String, Integer> target = k.equals("player_effects") ? playerEffects : k.equals("mob_effects") ? mobEffects : null;
                if (target == null) continue;
                for (Map.Entry<String, JsonElement> p : v.getAsJsonObject().entrySet()) {
                    target.merge(p.getKey(), p.getValue().getAsInt(), Math::max);
                }
                continue;
            }
            if (!v.isJsonPrimitive()) continue;
            JsonPrimitive prim = v.getAsJsonPrimitive();
            if (k.equals("mutacion") && prim.isString()) {
                for (String m : prim.getAsString().split(",")) {
                    String t = m.trim();
                    if (!t.isEmpty()) mutaciones.add(t.contains(":") ? t : "minecraft:" + t);
                }
                continue;
            }
            if (prim.isBoolean()) {
                boolean b = prim.getAsBoolean();
                switch (k) {
                    case "no_regen" -> noRegen |= b;
                    case "no_sleep" -> noSleep |= b;
                    case "sun_burn" -> sunBurn |= b;
                    case "mobs_fireproof" -> mobsFireproof |= b;
                    case "eternal_night" -> eternalNight |= b;
                    case "spider_poison" -> spiderPoison |= b;
                    case "zombie_hunger" -> zombieHunger |= b;
                    case "skeleton_wither" -> skeletonWither |= b;
                    case "mob_fire" -> mobFire |= b;
                    default -> {}
                }
            } else if (prim.isNumber()) {
                double d = prim.getAsDouble();
                switch (k) {
                    case "mob_health" -> mobHealth += d;
                    case "mob_damage" -> mobDamage += d;
                    case "mob_speed" -> mobSpeed += d;
                    case "mob_follow" -> mobFollow += d;
                    case "player_damage" -> playerDamage += d;
                    case "fall_damage" -> fallDamage += d;
                    case "fire_damage" -> fireDamage += d;
                    case "knockback" -> knockback += d;
                    case "armor" -> armor += d;
                    case "xp" -> xp += d;
                    case "player_hearts" -> playerHearts += d;
                    case "tool_wear" -> toolWear += d;
                    case "ore_loss" -> oreLoss += d;
                    case "drop_loss" -> dropLoss += d;
                    case "food_poison" -> foodPoison += d;
                    case "extra_spawn" -> extraSpawn += d;
                    case "lightning" -> lightning += d;
                    case "curse" -> curse += d;
                    case "hunger_drain" -> hungerDrain += d;
                    case "water_damage" -> waterDamage += d;
                    default -> {}
                }
            }
        }
    }
}
