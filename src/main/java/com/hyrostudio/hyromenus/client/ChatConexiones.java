package com.hyrostudio.hyromenus.client;

import com.hyrostudio.hyromenus.HyroMenus;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientChatReceivedEvent;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Mensajes de conexion con icono: corazon hardcore al entrar y calavera al salir.
 *   ♥ Jugador se ha conectado.      (verde)
 *   ☠ Jugador se ha desconectado.   (gris)
 */
@EventBusSubscriber(modid = HyroMenus.MODID, value = Dist.CLIENT)
public final class ChatConexiones {
    private ChatConexiones() {}

    private static final Style ICONOS = Style.EMPTY.withFont(ResourceLocation.fromNamespaceAndPath(HyroMenus.MODID, "iconos"))
            .withColor(ChatFormatting.WHITE);
    public static final String CORAZON = "", CALAVERA = "";

    /** Ultimo mensaje cambiado (para la prueba automatica). */
    public static String ultimo = "";

    // por si un plugin del servidor manda el mensaje como texto plano
    private static final Pattern ENTRA = Pattern.compile("^(?:\\[\\+\\]\\s*)?(\\S+) (?:joined the game|se ha unido a la partida|se ha conectado\\.?|ha entrado al juego\\.?)$");
    private static final Pattern SALE = Pattern.compile("^(?:\\[-\\]\\s*)?(\\S+) (?:left the game|ha abandonado la partida|abandonó la partida|se ha desconectado\\.?|ha salido del juego\\.?)$");

    @SubscribeEvent
    public static void alRecibir(ClientChatReceivedEvent.System e) {
        if (e.isOverlay()) return;
        Component m = e.getMessage();
        Boolean entra = null;
        Component nombre = null;
        if (m.getContents() instanceof TranslatableContents t) {
            String k = t.getKey();
            if (k.equals("multiplayer.player.joined") || k.equals("multiplayer.player.joined.renamed")) entra = true;
            else if (k.equals("multiplayer.player.left")) entra = false;
            if (entra != null && t.getArgs().length > 0) {
                Object a = t.getArgs()[0];
                nombre = a instanceof Component c ? c : Component.literal(String.valueOf(a));
            }
        }
        if (entra == null) {
            String txt = m.getString().trim();
            Matcher a = ENTRA.matcher(txt), b = SALE.matcher(txt);
            if (a.matches()) { entra = true; nombre = Component.literal(a.group(1)); }
            else if (b.matches()) { entra = false; nombre = Component.literal(b.group(1)); }
        }
        if (entra == null || nombre == null) return;
        // el icono va aparte: si el texto colgara del icono heredaria su fuente y saldrian cuadros
        Style texto = Style.EMPTY.withFont(Style.DEFAULT_FONT).withColor(entra ? ChatFormatting.GREEN : ChatFormatting.GRAY);
        MutableComponent nuevo = Component.empty()
                .append(Component.literal(entra ? CORAZON : CALAVERA).withStyle(ICONOS))
                .append(Component.literal(" ").withStyle(texto))
                .append(Component.literal(nombre.getString()).withStyle(texto))
                .append(Component.literal(entra ? " se ha conectado." : " se ha desconectado.").withStyle(texto));
        e.setMessage(nuevo);
        ultimo = nuevo.getString();
    }
}
