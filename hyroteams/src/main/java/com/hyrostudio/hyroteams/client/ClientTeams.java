package com.hyrostudio.hyroteams.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.hyrostudio.hyroteams.HyroTeams;
import com.hyrostudio.hyroteams.network.ActionPayload;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.Util;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Datos de equipos en el cliente + tecla J + nombre sobre la cabeza (ver NameTags). */
public final class ClientTeams {
    private ClientTeams() {}

    public static final KeyMapping OPEN = new KeyMapping("key.hyroteams.open", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_J, "key.categories.hyroteams");

    public record Tag(String name, int rgb) {}

    /** uuid del jugador → su equipo (para el nombre sobre la cabeza) */
    public static final Map<UUID, Tag> TAGS = new HashMap<>();
    /** Estado del jugador local (su equipo, invitaciones, jugadores libres...) */
    public static JsonObject state = new JsonObject();
    public static boolean loaded = false;
    public static String message = "";
    public static boolean messageOk = true;
    public static long messageTime = 0;

    public static void receive(int kind, String json) {
        JsonObject o = JsonParser.parseString(json).getAsJsonObject();
        if (kind == 1) {
            TAGS.clear();
            for (Map.Entry<String, JsonElement> e : o.entrySet()) {
                JsonObject t = e.getValue().getAsJsonObject();
                try { TAGS.put(UUID.fromString(e.getKey()), new Tag(t.get("n").getAsString(), t.get("c").getAsInt())); }
                catch (Exception ignored) {}
            }
            return;
        }
        state = o;
        loaded = true;
        String msg = o.has("message") ? o.get("message").getAsString() : "";
        if (!msg.isEmpty()) {
            message = msg;
            messageOk = !o.has("ok") || o.get("ok").getAsBoolean();
            messageTime = Util.getMillis();
        }
        Minecraft mc = Minecraft.getInstance();
        if (o.has("open") && o.get("open").getAsBoolean() && !(mc.screen instanceof TeamsScreen)) mc.setScreen(new TeamsScreen());
        else if (mc.screen instanceof TeamsScreen s) s.onData();
    }

    public static void send(int action, String arg) {
        PacketDistributor.sendToServer(new ActionPayload(action, arg == null ? "" : arg));
    }

    /** "(Team nombre) " con el color del equipo + el nombre original. */
    public static Component label(UUID uuid, Component original) {
        Tag t = TAGS.get(uuid);
        if (t == null) return original;
        MutableComponent prefix = Component.literal("(Team " + t.name() + ") ")
                .withStyle(Style.EMPTY.withColor(TextColor.fromRgb(t.rgb())));
        return prefix.append(original);
    }

    @EventBusSubscriber(modid = HyroTeams.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class ModBus {
        @SubscribeEvent
        public static void keys(RegisterKeyMappingsEvent event) { event.register(OPEN); }
    }

    @EventBusSubscriber(modid = HyroTeams.MODID, value = Dist.CLIENT)
    public static final class GameBus {
        @SubscribeEvent
        public static void tick(ClientTickEvent.Post event) {
            Minecraft mc = Minecraft.getInstance();
            while (OPEN.consumeClick()) {
                if (mc.player != null && mc.screen == null) {
                    mc.setScreen(new TeamsScreen());
                    send(0, "");
                }
            }
        }

        /**
         * Sobre la cabeza: vida arriba, nick en el color del equipo y "<Team nombre>" con esmeralda abajo.
         * El TAB no se toca.
         */
        @SubscribeEvent
        public static void nameTag(RenderNameTagEvent event) {
            if (!(event.getEntity() instanceof Player p)) return;
            if (TAGS.containsKey(p.getUUID())) event.setContent(NameTags.coloredName(p, event.getOriginalContent()));
            if (NameTags.selfTest(p)) event.setCanRender(net.neoforged.neoforge.common.util.TriState.TRUE);
            if (NameTags.visible(p))
                NameTags.renderExtra(p, event.getPoseStack(), event.getMultiBufferSource(), event.getPackedLight(), event.getPartialTick());
        }

        @SubscribeEvent
        public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
            TAGS.clear();
            state = new JsonObject();
            loaded = false;
        }
    }
}
