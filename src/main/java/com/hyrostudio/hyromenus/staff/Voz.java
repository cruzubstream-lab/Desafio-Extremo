package com.hyrostudio.hyromenus.staff;

import com.hyrostudio.hyromenus.HyroMenus;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Control del chat de voz (Simple Voice Chat). Funciona con el plugin de Bukkit/Paper (en Youer)
 * por reflexion, y con la version mod de NeoForge (VozPluginMod).
 */
public final class Voz {
    private Voz() {}

    static MinecraftServer server;
    public static boolean conectado = false;
    public static String modo = "";

    /** ¿Puede hablar este jugador por el chat de voz? */
    public static boolean puedeHablar(UUID id) {
        if (server == null) return true;
        ServerPlayer p = server.getPlayerList().getPlayer(id);
        if (p != null && p.hasPermissions(2)) return true;
        StaffState s = StaffState.get(server);
        if (s.silenciado(id)) return false;
        if (s.vozBloqueados.contains(id)) return false;
        return !s.vozSoloStaff || s.vozPermitidos.contains(id);
    }

    private static long ultimoAviso = 0;

    static void avisar(UUID id) {
        if (server == null) return;
        long now = System.currentTimeMillis();
        if (now - ultimoAviso < 3000) return;
        ultimoAviso = now;
        server.execute(() -> {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p != null) p.displayClientMessage(net.minecraft.network.chat.Component.literal("§c✖ Tu micrófono está silenciado por el staff"), true);
        });
    }

    /** Engancha el plugin de Bukkit "voicechat" si existe (Youer/Mohist). */
    static void conectarBukkit(MinecraftServer srv) {
        server = srv;
        if (conectado) return;
        try {
            Class<?> bukkit = cargar("org.bukkit.Bukkit", Voz.class.getClassLoader());
            Object pm = bukkit.getMethod("getPluginManager").invoke(null);
            Object plugin = pm.getClass().getMethod("getPlugin", String.class).invoke(pm, "voicechat");
            if (plugin == null) {
                HyroMenus.LOGGER.info("[Voz] No hay plugin 'voicechat' de Bukkit");
                return;
            }
            ClassLoader cl = plugin.getClass().getClassLoader();
            Class<?> servicio = Class.forName("de.maxhenkel.voicechat.api.BukkitVoicechatService", true, cl);
            Class<?> pluginIf = Class.forName("de.maxhenkel.voicechat.api.VoicechatPlugin", true, cl);
            Class<?> micEvent = Class.forName("de.maxhenkel.voicechat.api.events.MicrophonePacketEvent", true, cl);
            Object sm = bukkit.getMethod("getServicesManager").invoke(null);
            Object svc = sm.getClass().getMethod("load", Class.class).invoke(sm, servicio);
            if (svc == null) {
                HyroMenus.LOGGER.warn("[Voz] El servicio de voicechat no esta disponible");
                return;
            }
            Consumer<Object> alHablar = ev -> {
                try {
                    Object con = ev.getClass().getMethod("getSenderConnection").invoke(ev);
                    if (con == null) return;
                    Object jugador = con.getClass().getMethod("getPlayer").invoke(con);
                    UUID id = (UUID) jugador.getClass().getMethod("getUuid").invoke(jugador);
                    if (!puedeHablar(id)) {
                        ev.getClass().getMethod("cancel").invoke(ev);
                        avisar(id);
                    }
                } catch (Throwable t) {
                    // nunca romper el chat de voz
                }
            };
            Object proxy = Proxy.newProxyInstance(cl, new Class<?>[]{pluginIf}, (o, m, a) -> {
                switch (m.getName()) {
                    case "getPluginId": return "hyromenus";
                    case "registerEvents": {
                        Object reg = a[0];
                        Method r = null;
                        for (Method x : reg.getClass().getMethods()) {
                            if (x.getName().equals("registerEvent") && x.getParameterCount() == 2) { r = x; break; }
                        }
                        if (r != null) {
                            r.setAccessible(true);
                            r.invoke(reg, micEvent, alHablar);
                        }
                        return null;
                    }
                    case "hashCode": return System.identityHashCode(o);
                    case "equals": return o == a[0];
                    case "toString": return "HyroMenusVoz";
                    default: return null;
                }
            });
            svc.getClass().getMethod("registerPlugin", pluginIf).invoke(svc, proxy);
            conectado = true;
            modo = "plugin";
            HyroMenus.LOGGER.info("[Voz] Control del chat de voz conectado al plugin de Simple Voice Chat");
        } catch (ClassNotFoundException e) {
            HyroMenus.LOGGER.info("[Voz] Servidor sin Bukkit: se usa la version mod de Simple Voice Chat si esta");
        } catch (Throwable t) {
            HyroMenus.LOGGER.warn("[Voz] No se pudo conectar con Simple Voice Chat: {}", t.toString());
        }
    }

    private static Class<?> cargar(String n, ClassLoader prefer) throws ClassNotFoundException {
        for (ClassLoader cl : new ClassLoader[]{prefer, Thread.currentThread().getContextClassLoader(), ClassLoader.getSystemClassLoader()}) {
            if (cl == null) continue;
            try { return Class.forName(n, true, cl); } catch (ClassNotFoundException ignored) {}
        }
        throw new ClassNotFoundException(n);
    }
}
