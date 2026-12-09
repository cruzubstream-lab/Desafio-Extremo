package com.hyrostudio.hyromenus.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.hyrostudio.hyromenus.client.screen.HyroScreen;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

/** Datos recibidos del servidor (solo cliente). */
public final class ClientData {
    private ClientData() {}

    public record Mission(String id, String name, String description, String type, String target, int amount,
                          int progress, boolean claimed, boolean repeatable, ItemStack icon, List<ItemStack> rewards,
                          JsonObject raw) {
        public boolean complete() { return progress >= amount; }
    }

    public record Change(int n, boolean active, String name, String description, ItemStack icon) {
        public boolean known() { return name != null; }
    }

    public record Recipe(String id, String name, List<ItemStack> grid, ItemStack result, boolean affordable) {}

    public static boolean loaded = false;
    public static boolean op = false;
    public static final List<Mission> MISSIONS = new ArrayList<>();
    public static final List<Change> CHANGES = new ArrayList<>();
    public static final List<Recipe> RECIPES = new ArrayList<>();
    public static int changesActive, changesTotal, changesToday, changesMaxPerDay;
    public static boolean changesAuto;
    public static boolean missionsEnabled = true, livesEnabled = true;
    /** Vidas (las manda LivesPayload; se ven arriba en el centro). */
    public static int lives = -1, livesMax = 3;

    /** PvP automático (lo manda PvpPayload). */
    public static boolean pvpOn = false, pvpAuto = false, pvpKnown = false;

    public static void receivePvp(boolean on, boolean auto) {
        pvpOn = on;
        pvpAuto = auto;
        pvpKnown = true;
    }

    public static void receiveLives(int l, int max, boolean enabled) {
        lives = l;
        livesMax = max;
        livesEnabled = enabled;
    }
    public static JsonObject texts = new JsonObject();
    public static String message = "";
    public static boolean messageOk = true;
    public static long messageTime = 0L;

    public static void receive(String json) {
        JsonObject root = JsonParser.parseString(json).getAsJsonObject();
        op = bool(root, "op");
        texts = root.has("texts") ? root.getAsJsonObject("texts") : new JsonObject();
        missionsEnabled = !root.has("missions_enabled") || bool(root, "missions_enabled");
        livesEnabled = !root.has("lives_enabled") || bool(root, "lives_enabled");
        if (root.has("pvp_auto")) { pvpAuto = bool(root, "pvp_auto"); pvpOn = bool(root, "pvp_on"); pvpKnown = true; }

        MISSIONS.clear();
        for (JsonElement e : arr(root, "missions")) {
            JsonObject m = e.getAsJsonObject();
            List<ItemStack> rewards = new ArrayList<>();
            for (JsonElement r : arr(m, "rewards")) rewards.add(stack(r.getAsJsonObject()));
            String target = str(m, "target", "");
            MISSIONS.add(new Mission(str(m, "id", ""), str(m, "name", "?"), str(m, "description", ""),
                    str(m, "type", ""), target, Math.max(1, num(m, "amount", 1)), num(m, "progress", 0),
                    bool(m, "claimed"), bool(m, "repeatable"), icon(str(m, "icon", ""), target), rewards, m));
        }

        CHANGES.clear();
        JsonObject ch = root.has("changes") ? root.getAsJsonObject("changes") : new JsonObject();
        for (JsonElement e : arr(ch, "list")) {
            JsonObject c = e.getAsJsonObject();
            boolean known = c.has("name");
            CHANGES.add(new Change(num(c, "n", 0), bool(c, "active"), known ? str(c, "name", "") : null,
                    str(c, "description", ""), known ? icon(str(c, "icon", ""), "") : new ItemStack(Items.BARRIER)));
        }
        changesActive = num(ch, "active", 0);
        changesTotal = num(ch, "total", 0);
        changesToday = num(ch, "today", 0);
        changesMaxPerDay = num(ch, "max_per_day", 10);
        changesAuto = bool(ch, "auto");

        RECIPES.clear();
        for (JsonElement e : arr(root, "recipes")) {
            JsonObject r = e.getAsJsonObject();
            List<ItemStack> grid = new ArrayList<>();
            for (JsonElement g : arr(r, "grid")) grid.add(g.isJsonNull() ? ItemStack.EMPTY : new ItemStack(item(g.getAsString())));
            while (grid.size() < 9) grid.add(ItemStack.EMPTY);
            ItemStack result = r.has("result") ? stack(r.getAsJsonObject("result")) : ItemStack.EMPTY;
            RECIPES.add(new Recipe(str(r, "id", ""), str(r, "name", "?"), grid, result, bool(r, "affordable")));
        }

        String msg = str(root, "message", "");
        if (!msg.isEmpty()) {
            message = msg;
            messageOk = bool(root, "ok");
            messageTime = Util.getMillis();
        }
        loaded = true;
        if (Minecraft.getInstance().screen instanceof HyroScreen screen) screen.onDataUpdated();
    }

    // ------------------------------------------------------------------ utilidades

    public static Item item(String id) {
        if (id == null || id.isEmpty()) return Items.AIR;
        ResourceLocation rl = ResourceLocation.tryParse(id);
        return rl == null ? Items.AIR : BuiltInRegistries.ITEM.get(rl);
    }

    public static ItemStack stack(JsonObject o) {
        if (o.has("vida")) {
            int n = Math.max(1, num(o, "vida", 1));
            ItemStack b = new ItemStack(Items.TOTEM_OF_UNDYING, n);
            b.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,
                    net.minecraft.network.chat.Component.literal("+" + n + (n == 1 ? " vida dorada" : " vidas doradas")).withStyle(net.minecraft.ChatFormatting.GOLD));
            return b;
        }
        if (o.has("xp")) {
            int n = Math.max(1, num(o, "xp", 1));
            ItemStack b = new ItemStack(Items.EXPERIENCE_BOTTLE, Math.min(64, n));
            b.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,
                    net.minecraft.network.chat.Component.literal(n + (n == 1 ? " nivel de XP" : " niveles de XP")).withStyle(net.minecraft.ChatFormatting.GREEN));
            return b;
        }
        Item it = item(str(o, "item", ""));
        return it == Items.AIR ? ItemStack.EMPTY : new ItemStack(it, Math.max(1, num(o, "count", 1)));
    }

    /** Icono: el indicado, o el objetivo, o su huevo de spawn (para mobs), o una barrera. */
    public static ItemStack icon(String icon, String target) {
        Item it = item(icon);
        if (it == Items.AIR) it = item(target);
        if (it == Items.AIR && !target.isEmpty() && !target.startsWith("#")) it = item(target + "_spawn_egg");
        if (it == Items.AIR) it = target.startsWith("#") ? Items.BOOK : Items.BARRIER;
        return new ItemStack(it);
    }

    static JsonArray arr(JsonObject o, String k) {
        return o.has(k) && o.get(k).isJsonArray() ? o.getAsJsonArray(k) : new JsonArray();
    }

    static String str(JsonObject o, String k, String def) {
        return o.has(k) && o.get(k).isJsonPrimitive() ? o.get(k).getAsString() : def;
    }

    static int num(JsonObject o, String k, int def) {
        try { return o.has(k) ? o.get(k).getAsInt() : def; } catch (Exception e) { return def; }
    }

    static boolean bool(JsonObject o, String k) {
        try { return o.has(k) && o.get(k).getAsBoolean(); } catch (Exception e) { return false; }
    }

    public static String text(String key, String def) {
        return str(texts, key, def);
    }
}
