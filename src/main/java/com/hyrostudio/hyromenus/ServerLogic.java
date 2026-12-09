package com.hyrostudio.hyromenus;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.hyrostudio.hyromenus.difficulty.DifficultyConfig;
import com.hyrostudio.hyromenus.difficulty.DifficultyManager;
import com.hyrostudio.hyromenus.difficulty.DifficultyState;
import com.hyrostudio.hyromenus.network.SyncPayload;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.LinkedHashMap;
import java.util.Set;
import java.util.Map;
import java.util.function.Predicate;

/** Toda la logica del lado servidor: progreso, reclamar, intercambiar, craftear, comandos. */
@EventBusSubscriber(modid = HyroMenus.MODID)
public final class ServerLogic {
    private ServerLogic() {}

    public static final int ACTION_SYNC = 0;
    public static final int ACTION_CLAIM = 1;
    public static final int ACTION_CRAFT = 3;
    public static final int ACTION_SAVE_MISSION = 4;
    public static final int ACTION_DELETE_MISSION = 5;
    /** Solo OP: id = "auto" (cambios automáticos), "missions" (misiones), "lives" (vidas) o "pvp" (PvP automático). */
    public static final int ACTION_TOGGLE = 6;
    /** Solo OP: borrar una receta. */
    public static final int ACTION_DELETE_RECIPE = 7;

    public static boolean missionsEnabled() { return MenuConfig.flag("missions_enabled", true); }

    // ------------------------------------------------------------------ eventos

    @SubscribeEvent
    public static void onServerStarting(ServerStartingEvent event) {
        MenuConfig.load();
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("hyromenus")
                .requires(s -> s.hasPermission(2))
                .then(Commands.literal("reload").executes(c -> {
                    String msg = MenuConfig.load() + " " + DifficultyConfig.load();
                    DifficultyManager.recompute(c.getSource().getServer());
                    syncAll(c.getSource().getServer());
                    c.getSource().sendSuccess(() -> Component.literal("[HyroMenus] " + msg), true);
                    return 1;
                }))
                .then(Commands.literal("reset").then(Commands.argument("player", EntityArgument.player()).executes(c -> {
                    ServerPlayer target = EntityArgument.getPlayer(c, "player");
                    PlayerQuestData data = target.getData(ModAttachments.QUEST_DATA);
                    data.reset();
                    target.setData(ModAttachments.QUEST_DATA, data);
                    c.getSource().sendSuccess(() -> Component.literal("[HyroMenus] Progreso reiniciado para "
                            + target.getGameProfile().getName()), true);
                    return 1;
                }))));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onKill(LivingDeathEvent event) {
        if (event.getSource().getEntity() instanceof ServerPlayer player) {
            Entity victim = event.getEntity();
            addProgress(player, "kill", target -> matchEntity(target, victim), 1);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (event.getPlayer() instanceof ServerPlayer player && !player.isCreative()) {
            BlockState state = event.getState();
            addProgress(player, "mine", target -> isBlockTarget(target) && matchBlock(target, state), 1);
        }
    }

    /** "Minar" un item que no es bloque (ej. diamante): cuenta lo que suelta el bloque. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDrops(BlockDropsEvent event) {
        if (!(event.getBreaker() instanceof ServerPlayer player) || player.isCreative()) return;
        for (ItemEntity drop : event.getDrops()) {
            ItemStack s = drop.getItem();
            addProgress(player, "mine", target -> !isBlockTarget(target) && matchItem(target, s), s.getCount());
        }
    }

    @SubscribeEvent
    public static void onCraft(PlayerEvent.ItemCraftedEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ItemStack crafted = event.getCrafting();
            if (!crafted.isEmpty()) {
                addProgress(player, "craft", target -> matchItem(target, crafted), crafted.getCount());
            }
        }
    }

    /** Misiones con "dia" solo cuentan el dia del evento que toca (0 o sin dia = siempre). */
    public static boolean deHoy(ServerPlayer player, JsonObject m) {
        int dia = num(m, "dia", 0);
        return dia <= 0 || dia == com.hyrostudio.hyromenus.evento.EventoState.get(player.server).diaActual;
    }

    // ------------------------------------------------------------------ progreso

    private static void addProgress(ServerPlayer player, String type, Predicate<String> matches, int add) {
        if (!missionsEnabled()) return;
        PlayerQuestData data = player.getData(ModAttachments.QUEST_DATA);
        boolean changed = false;
        for (JsonElement e : MenuConfig.missions()) {
            JsonObject m = e.getAsJsonObject();
            if (!type.equals(str(m, "type", ""))) continue;
            if (!deHoy(player, m)) continue;
            String id = str(m, "id", "");
            if (data.isClaimed(id)) continue;
            if (!matches.test(str(m, "target", "*"))) continue;
            int amount = Math.max(1, num(m, "amount", 1));
            int cur = data.getProgress(id);
            if (cur >= amount) continue;
            int next = Math.min(amount, cur + add);
            data.setProgress(id, next);
            changed = true;
            if (next >= amount) {
                player.displayClientMessage(Component.literal("§b§l¡Misión completada! §r§f" + str(m, "name", id)
                        + " §7— pulsa §bG§7 para reclamar tu recompensa"), false);
            }
        }
        if (changed) {
            player.setData(ModAttachments.QUEST_DATA, data);
            PENDIENTES.add(player.getUUID());     // el HUD de la mision fijada se actualiza (max. 1 vez por segundo)
        }
    }

    private static final java.util.Set<java.util.UUID> PENDIENTES = new java.util.HashSet<>();

    @net.neoforged.bus.api.SubscribeEvent
    public static void enviarPendientes(net.neoforged.neoforge.event.tick.ServerTickEvent.Post e) {
        if (PENDIENTES.isEmpty() || e.getServer().getTickCount() % 20 != 0) return;
        for (java.util.UUID id : PENDIENTES) {
            ServerPlayer p = e.getServer().getPlayerList().getPlayer(id);
            if (p != null) sync(p, "", true);
        }
        PENDIENTES.clear();
    }

    // ------------------------------------------------------------------ acciones del cliente

    public static void handleAction(ServerPlayer player, int action, String id) {
        switch (action) {
            case ACTION_CLAIM -> claim(player, id);
            case ACTION_CRAFT -> craft(player, id);
            case ACTION_SAVE_MISSION -> saveMission(player, id);
            case ACTION_DELETE_MISSION -> deleteMission(player, id);
            case ACTION_TOGGLE -> toggle(player, id);
            case ACTION_DELETE_RECIPE -> deleteRecipe(player, id);
            default -> {
                if (action >= 10) com.hyrostudio.hyromenus.evento.EventoAcciones.manejar(player, action, id);
                else sync(player, "", true);
            }
        }
    }

    private static void claim(ServerPlayer player, String id) {
        JsonObject m = MenuConfig.find(MenuConfig.missions(), id);
        if (m == null) { sync(player, "Esa misión ya no existe.", false); return; }
        if (!missionsEnabled()) { sync(player, "Las misiones están desactivadas.", false); return; }
        if (!deHoy(player, m)) { sync(player, "Esa misión no es de hoy.", false); return; }
        PlayerQuestData data = player.getData(ModAttachments.QUEST_DATA);
        boolean repeatable = m.has("repeatable") && m.get("repeatable").getAsBoolean();
        if (data.isClaimed(id)) { sync(player, "Ya reclamaste esta misión.", false); return; }
        int amount = Math.max(1, num(m, "amount", 1));
        String target = str(m, "target", "*");
        boolean collect = "collect".equals(str(m, "type", ""));
        int progress = collect ? countMatching(player, s -> matchItem(target, s)) : data.getProgress(id);
        if (progress < amount) {
            sync(player, "Aún no completas la misión (" + Math.min(progress, amount) + "/" + amount + ").", false);
            return;
        }
        if (collect) removeMatching(player, s -> matchItem(target, s), amount);
        giveAll(player, m.has("rewards") ? m.getAsJsonArray("rewards") : new JsonArray());
        runCommands(player, m);
        if (repeatable) data.setProgress(id, 0); else data.setClaimed(id);
        player.setData(ModAttachments.QUEST_DATA, data);
        sync(player, "¡Recompensa de \"" + str(m, "name", id) + "\" entregada!", true);
    }

    private static void craft(ServerPlayer player, String id) {
        JsonObject r = MenuConfig.find(MenuConfig.recipes(), id);
        if (r == null) { sync(player, "Esa receta ya no existe.", false); return; }
        Map<Item, Integer> need = gridRequirements(r);
        if (!hasAll(player, need)) { sync(player, "Te faltan ingredientes.", false); return; }
        removeAll(player, need);
        if (r.has("result")) give(player, stackOf(r.getAsJsonObject("result")));
        runCommands(player, r);
        sync(player, "¡Crafteado: " + str(r, "name", id) + "!", true);
    }

    // ------------------------------------------------------------------ sincronizar con el cliente

    public static void sync(ServerPlayer player, String message, boolean ok) {
        PlayerQuestData data = player.getData(ModAttachments.QUEST_DATA);
        JsonObject out = new JsonObject();

        JsonArray missions = new JsonArray();
        for (JsonElement e : MenuConfig.missions()) {
            JsonObject m = e.getAsJsonObject().deepCopy();
            if (!deHoy(player, m) && !player.hasPermissions(2)) continue;
            m.addProperty("hoy", deHoy(player, m));
            String id = str(m, "id", "");
            int amount = Math.max(1, num(m, "amount", 1));
            String target = str(m, "target", "*");
            int progress = "collect".equals(str(m, "type", ""))
                    ? countMatching(player, s -> matchItem(target, s))
                    : data.getProgress(id);
            m.addProperty("progress", Math.min(progress, amount));
            m.addProperty("claimed", data.isClaimed(id));
            m.remove("commands");
            missions.add(m);
        }

        JsonArray recipes = new JsonArray();
        for (JsonElement e : MenuConfig.recipes()) {
            JsonObject r = e.getAsJsonObject().deepCopy();
            r.addProperty("affordable", hasAll(player, gridRequirements(r)));
            r.remove("commands");
            recipes.add(r);
        }

        out.add("missions", missions);
        out.add("changes", changesJson(player));
        out.addProperty("op", player.hasPermissions(2));
        out.add("recipes", recipes);
        out.add("texts", MenuConfig.texts());
        out.addProperty("missions_enabled", missionsEnabled());
        out.addProperty("lives_enabled", Lives.enabled());
        out.addProperty("lives", Lives.get(player));
        out.addProperty("pvp_auto", Pvp.auto());
        out.addProperty("pvp_on", Pvp.isOn());
        out.addProperty("message", message);
        out.addProperty("ok", ok);
        PacketDistributor.sendToPlayer(player, new SyncPayload(out.toString()));
    }

    // ------------------------------------------------------------------ editor de misiones (solo OP)

    private static final Set<String> TYPES = Set.of("craft", "mine", "kill", "collect");

    private static void saveMission(ServerPlayer player, String json) {
        if (!player.hasPermissions(2)) { sync(player, "Solo los OP pueden editar misiones.", false); return; }
        JsonObject in;
        try { in = com.google.gson.JsonParser.parseString(json).getAsJsonObject(); }
        catch (Exception e) { sync(player, "Datos de misión inválidos.", false); return; }

        String id = str(in, "id", "").toLowerCase().replaceAll("[^a-z0-9_]", "_");
        String name = str(in, "name", "").trim();
        String type = str(in, "type", "craft");
        String target = str(in, "target", "").trim();
        int amount = Math.max(1, Math.min(100000, num(in, "amount", 1)));
        if (name.isEmpty()) { sync(player, "Ponle un nombre a la misión.", false); return; }
        if (!TYPES.contains(type)) { sync(player, "Tipo de misión inválido.", false); return; }
        if (target.isEmpty()) { sync(player, "Elige el objetivo (item, bloque o mob).", false); return; }
        if (id.isEmpty() || id.equals("_")) id = name.toLowerCase().replaceAll("[^a-z0-9]+", "_");

        JsonArray rewards = new JsonArray();
        if (in.has("rewards") && in.get("rewards").isJsonArray()) {
            for (JsonElement e : in.getAsJsonArray("rewards")) {
                JsonObject r = e.getAsJsonObject();
                if (r.has("xp")) {
                    JsonObject x = new JsonObject();
                    x.addProperty("xp", Math.max(1, Math.min(30, num(r, "xp", 1))));
                    rewards.add(x);
                } else if (item(str(r, "item", "")) != Items.AIR) rewards.add(MenuConfig.stack(str(r, "item", ""), Math.max(1, num(r, "count", 1))));
            }
        }

        JsonArray missions = MenuConfig.missions();
        JsonObject old = MenuConfig.find(missions, id);
        JsonObject m = MenuConfig.newMission(id, name, str(in, "description", ""), type, target, amount,
                str(in, "icon", target.startsWith("#") ? "minecraft:book" : target), rewards,
                in.has("repeatable") && in.get("repeatable").getAsBoolean());
        if (old != null) {
            if (old.has("commands")) m.add("commands", old.get("commands"));
            for (int i = 0; i < missions.size(); i++) {
                if (missions.get(i) == old) { missions.set(i, m); break; }
            }
        } else {
            missions.add(m);
        }
        MenuConfig.save();
        syncAll(player.server);
        sync(player, "Misión \"" + name + "\" guardada.", true);
    }

    private static void deleteMission(ServerPlayer player, String id) {
        if (!player.hasPermissions(2)) { sync(player, "Solo los OP pueden editar misiones.", false); return; }
        if (MenuConfig.remove(MenuConfig.missions(), id)) {
            MenuConfig.save();
            syncAll(player.server);
            sync(player, "Misión borrada.", true);
        } else {
            sync(player, "No se encontró la misión.", false);
        }
    }

    // ------------------------------------------------------------------ interruptores del OP y borrar recetas

    private static void toggle(ServerPlayer player, String what) {
        if (!player.hasPermissions(2)) { sync(player, "Solo los admins pueden cambiar esto.", false); return; }
        MinecraftServer server = player.server;
        switch (what) {
            case "auto" -> {
                boolean on = !DifficultyState.get(server).auto;
                DifficultyManager.setAuto(server, on);
                sync(player, on ? "Cambios automáticos ACTIVADOS." : "Cambios automáticos DESACTIVADOS.", on);
            }
            case "missions" -> {
                boolean on = !missionsEnabled();
                MenuConfig.setFlag("missions_enabled", on);
                MenuConfig.save();
                server.getPlayerList().broadcastSystemMessage(Component.literal(on
                        ? "§a§lMisiones ACTIVADAS §7— pulsa §bG§7 para verlas" : "§c§lMisiones DESACTIVADAS"), false);
                syncAll(server);
            }
            case "lives" -> {
                boolean on = !Lives.enabled();
                Lives.setEnabled(server, on);
                server.getPlayerList().broadcastSystemMessage(Component.literal(on
                        ? "§6§l❤ Sistema de vidas ACTIVADO" : "§7Sistema de vidas desactivado"), false);
            }
            case "pvp" -> Pvp.setAuto(server, !Pvp.auto());
            default -> sync(player, "", true);
        }
    }

    private static void deleteRecipe(ServerPlayer player, String id) {
        if (!player.hasPermissions(2)) { sync(player, "Solo los admins pueden borrar recetas.", false); return; }
        if (MenuConfig.remove(MenuConfig.recipes(), id)) {
            MenuConfig.save();
            syncAll(player.server);
            sync(player, "Receta borrada.", true);
        } else {
            sync(player, "No se encontró la receta.", false);
        }
    }

    // ------------------------------------------------------------------ cambios de dificultad (para el menu)

    private static JsonObject changesJson(ServerPlayer player) {
        DifficultyState state = DifficultyState.get(player.server);
        boolean op = player.hasPermissions(2);
        JsonObject out = new JsonObject();
        JsonArray list = new JsonArray();
        for (JsonObject c : DifficultyConfig.CHANGES) {
            int n = c.get("n").getAsInt();
            boolean active = state.active.contains(n);
            if (!active && !op) continue; // los jugadores solo ven los activos (ni siquiera cuántos hay)
            JsonObject o = new JsonObject();
            o.addProperty("n", n);
            o.addProperty("active", active);
            if (active || op) { // los jugadores no ven los cambios que aún no salen
                o.addProperty("name", str(c, "name", "#" + n));
                o.addProperty("description", str(c, "description", ""));
                o.addProperty("icon", str(c, "icon", "minecraft:barrier"));
            }
            list.add(o);
        }
        out.add("list", list);
        out.addProperty("active", state.active.size());
        out.addProperty("total", op ? DifficultyConfig.CHANGES.size() : state.active.size());
        out.addProperty("today", state.today);
        out.addProperty("max_per_day", DifficultyConfig.maxPerDay);
        out.addProperty("auto", state.auto);
        return out;
    }

    public static void syncAll(MinecraftServer server) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) sync(p, "", true);
    }

    // ------------------------------------------------------------------ utilidades

    public static String str(JsonObject o, String k, String def) {
        return o.has(k) && o.get(k).isJsonPrimitive() ? o.get(k).getAsString() : def;
    }

    public static int num(JsonObject o, String k, int def) {
        try { return o.has(k) ? o.get(k).getAsInt() : def; } catch (Exception e) { return def; }
    }

    static Item item(String id) {
        if (id == null || id.isEmpty()) return Items.AIR;
        ResourceLocation rl = ResourceLocation.tryParse(id);
        return rl == null ? Items.AIR : BuiltInRegistries.ITEM.get(rl);
    }

    public static ItemStack stackOf(JsonObject o) {
        if (o.has("xp")) {   // premio de experiencia: se muestra como botella con el numero de niveles
            int n = Math.max(1, num(o, "xp", 1));
            ItemStack b = new ItemStack(Items.EXPERIENCE_BOTTLE, Math.min(64, n));
            b.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,
                    net.minecraft.network.chat.Component.literal(n + (n == 1 ? " nivel de XP" : " niveles de XP")).withStyle(net.minecraft.ChatFormatting.GREEN));
            return b;
        }
        Item it = item(str(o, "item", ""));
        return it == Items.AIR ? ItemStack.EMPTY : new ItemStack(it, Math.max(1, num(o, "count", 1)));
    }

    public static boolean matchEntity(String target, Entity e) {
        if ("*".equals(target)) return true;
        if (target.startsWith("#")) {
            ResourceLocation rl = ResourceLocation.tryParse(target.substring(1));
            return rl != null && e.getType().is(TagKey.create(Registries.ENTITY_TYPE, rl));
        }
        return BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString().equals(target);
    }

    public static boolean isBlockTarget(String target) {
        if ("*".equals(target) || target.startsWith("#")) return true;
        ResourceLocation rl = ResourceLocation.tryParse(target);
        return rl != null && BuiltInRegistries.BLOCK.containsKey(rl);
    }

    public static boolean matchBlock(String target, BlockState state) {
        if ("*".equals(target)) return true;
        if (target.startsWith("#")) {
            ResourceLocation rl = ResourceLocation.tryParse(target.substring(1));
            return rl != null && state.is(TagKey.create(Registries.BLOCK, rl));
        }
        return BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString().equals(target);
    }

    public static boolean matchItem(String target, ItemStack stack) {
        if (stack.isEmpty()) return false;
        if ("*".equals(target)) return true;
        if (target.startsWith("#")) {
            ResourceLocation rl = ResourceLocation.tryParse(target.substring(1));
            return rl != null && stack.is(TagKey.create(Registries.ITEM, rl));
        }
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().equals(target);
    }

    static Map<Item, Integer> requirements(JsonArray stacks) {
        Map<Item, Integer> map = new LinkedHashMap<>();
        for (JsonElement e : stacks) {
            JsonObject o = e.getAsJsonObject();
            Item it = item(str(o, "item", ""));
            if (it != Items.AIR) map.merge(it, Math.max(1, num(o, "count", 1)), Integer::sum);
        }
        return map;
    }

    static Map<Item, Integer> gridRequirements(JsonObject recipe) {
        Map<Item, Integer> map = new LinkedHashMap<>();
        if (recipe.has("grid")) {
            for (JsonElement e : recipe.getAsJsonArray("grid")) {
                Item it = e.isJsonNull() ? Items.AIR : item(e.getAsString());
                if (it != Items.AIR) map.merge(it, 1, Integer::sum);
            }
        }
        return map;
    }

    public static int countMatching(ServerPlayer player, Predicate<ItemStack> pred) {
        int n = 0;
        for (ItemStack s : player.getInventory().items) if (pred.test(s)) n += s.getCount();
        return n;
    }

    public static void removeMatching(ServerPlayer player, Predicate<ItemStack> pred, int amount) {
        int left = amount;
        for (ItemStack s : player.getInventory().items) {
            if (left <= 0) break;
            if (pred.test(s)) {
                int take = Math.min(left, s.getCount());
                s.shrink(take);
                left -= take;
            }
        }
        player.getInventory().setChanged();
        player.containerMenu.broadcastChanges();
    }

    static boolean hasAll(ServerPlayer player, Map<Item, Integer> need) {
        for (Map.Entry<Item, Integer> e : need.entrySet()) {
            Item it = e.getKey();
            if (countMatching(player, s -> s.is(it)) < e.getValue()) return false;
        }
        return true;
    }

    static void removeAll(ServerPlayer player, Map<Item, Integer> need) {
        for (Map.Entry<Item, Integer> e : need.entrySet()) {
            Item it = e.getKey();
            removeMatching(player, s -> s.is(it), e.getValue());
        }
    }

    static void giveAll(ServerPlayer player, JsonArray stacks) {
        for (JsonElement e : stacks) darPremio(player, e.getAsJsonObject());
    }

    /** Da un premio: niveles de experiencia ({"xp": n}) u objetos. */
    public static void darPremio(ServerPlayer player, JsonObject r) {
        if (r.has("vida")) {   // recuperar vidas doradas (hasta el máximo inicial)
            int n = Math.max(1, num(r, "vida", 1));
            int antes = Lives.get(player), max = Math.max(antes, Lives.initial());
            int ahora = Math.min(max, antes + n);
            if (ahora > antes) {
                Lives.set(player, ahora);
                player.sendSystemMessage(net.minecraft.network.chat.Component.literal("§6§l❤ ¡Recuperaste " + (ahora - antes)
                        + " vida dorada! §r§7Ahora tienes §6" + ahora + "§7."));
                player.playNotifySound(net.minecraft.sounds.SoundEvents.TOTEM_USE, net.minecraft.sounds.SoundSource.PLAYERS, 0.6F, 1.3F);
            } else {
                player.sendSystemMessage(net.minecraft.network.chat.Component.literal("§7Ya tienes todas tus vidas doradas (" + antes + "): §enivel extra de XP de consuelo."));
                player.giveExperienceLevels(3);
            }
            return;
        }
        if (r.has("xp")) {
            int n = Math.max(1, num(r, "xp", 1));
            player.giveExperienceLevels(n);
            player.playNotifySound(net.minecraft.sounds.SoundEvents.PLAYER_LEVELUP, net.minecraft.sounds.SoundSource.PLAYERS, 0.8F, 1.2F);
        } else {
            give(player, stackOf(r));
        }
    }

    /** Texto de un premio para el chat. */
    public static String textoPremio(JsonObject r) {
        if (r.has("vida")) {
            int n = Math.max(1, num(r, "vida", 1));
            return "+" + n + (n == 1 ? " vida dorada" : " vidas doradas");
        }
        if (r.has("xp")) {
            int n = Math.max(1, num(r, "xp", 1));
            return n + (n == 1 ? " nivel de XP" : " niveles de XP");
        }
        return null;
    }

    public static void give(ServerPlayer player, ItemStack stack) {
        int total = stack.getCount();
        int max = Math.max(1, stack.getMaxStackSize());
        while (total > 0) {
            ItemStack part = stack.copyWithCount(Math.min(max, total));
            total -= part.getCount();
            player.getInventory().add(part);
            if (!part.isEmpty()) player.drop(part, false); // inventario lleno: se suelta al suelo
        }
        player.containerMenu.broadcastChanges();
    }

    static void runCommands(ServerPlayer player, JsonObject o) {
        if (!o.has("commands") || !o.get("commands").isJsonArray()) return;
        MinecraftServer server = player.server;
        for (JsonElement e : o.getAsJsonArray("commands")) {
            String cmd = e.getAsString().replace("{player}", player.getGameProfile().getName());
            if (cmd.startsWith("/")) cmd = cmd.substring(1);
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), cmd);
        }
    }
}
