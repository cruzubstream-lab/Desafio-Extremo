package hyro.desafio;

import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;

import java.util.Collection;
import java.util.List;
import java.util.function.Function;

/** Utilidades de texto, títulos, sonidos y animaciones. */
public final class Fx {
    private Fx() {}

    public static String c(String s) {
        return s == null ? "" : ChatColor.translateAlternateColorCodes('&', s);
    }

    public static String prefix() {
        return c(DesafioExtremo.get().getConfig().getString("prefijo", "&4&l☯ DESAFÍO EXTREMO &8» &r"));
    }

    public static void msg(org.bukkit.command.CommandSender s, String m) {
        s.sendMessage(prefix() + c(m));
    }

    public static void broadcast(String m) {
        Bukkit.broadcastMessage(prefix() + c(m));
    }

    public static void title(Player p, String t, String sub, int in, int stay, int out) {
        p.sendTitle(c(t), c(sub), in, stay, out);
    }

    public static void titleAll(String t, String sub, int in, int stay, int out) {
        for (Player p : Bukkit.getOnlinePlayers()) title(p, t, sub, in, stay, out);
    }

    public static void actionbar(Player p, String m) {
        p.spigot().sendMessage(ChatMessageType.ACTION_BAR, TextComponent.fromLegacyText(c(m)));
    }

    /**
     * Reproduce un sonido "custom" del paquete de recursos (desafio:xxx) si está activado,
     * y si no, el sonido vanilla de respaldo.
     */
    public static void sound(Player p, String custom, Sound fallback, float vol, float pitch) {
        boolean pack = DesafioExtremo.get().getConfig().getBoolean("paquete-recursos.sonidos-custom", true);
        if (pack && custom != null) {
            p.playSound(p.getLocation(), "desafio:" + custom, SoundCategory.MASTER, vol, pitch);
        }
        if (!pack || DesafioExtremo.get().getConfig().getBoolean("paquete-recursos.sonidos-vanilla-extra", true)) {
            if (fallback != null) p.playSound(p.getLocation(), fallback, SoundCategory.MASTER, vol, pitch);
        }
    }

    public static void soundAll(String custom, Sound fallback, float vol, float pitch) {
        for (Player p : Bukkit.getOnlinePlayers()) sound(p, custom, fallback, vol, pitch);
    }

    public static void soundAt(Location l, Sound s, float v, float p) {
        if (l.getWorld() != null) l.getWorld().playSound(l, s, v, p);
    }

    /** Muestra una secuencia de títulos a un grupo de jugadores (1 frame por cada 'ticksPorFrame'). */
    public static void animate(Collection<? extends Player> who, List<String[]> frames, int ticksPorFrame, int stayLast) {
        for (int i = 0; i < frames.size(); i++) {
            final int idx = i;
            final boolean last = i == frames.size() - 1;
            DesafioExtremo.later(() -> {
                String[] f = frames.get(idx);
                for (Player p : who) {
                    if (p.isOnline()) title(p, f[0], f.length > 1 ? f[1] : "", 0, last ? stayLast : ticksPorFrame + 2, last ? 15 : 0);
                }
            }, (long) i * ticksPorFrame);
        }
    }

    /** Efecto "máquina de escribir" para un texto: devuelve frames. */
    public static List<String[]> typewriter(String color, String text, String sub) {
        List<String[]> out = new java.util.ArrayList<>();
        for (int i = 1; i <= text.length(); i++) {
            if (text.charAt(i - 1) == ' ') continue;
            out.add(new String[]{color + text.substring(0, i), sub});
        }
        return out;
    }

    public static String bar(double frac, int len, String full, String empty) {
        int f = (int) Math.round(Math.max(0, Math.min(1, frac)) * len);
        StringBuilder sb = new StringBuilder(full);
        for (int i = 0; i < len; i++) {
            if (i == f) sb.append(empty);
            sb.append('|');
        }
        return sb.toString();
    }

    public static String time(long secs) {
        long h = secs / 3600, m = (secs % 3600) / 60, s = secs % 60;
        if (h > 0) return h + "h " + m + "m";
        if (m > 0) return m + "m " + s + "s";
        return s + "s";
    }

    public static <T> String join(Collection<T> c, Function<T, String> f) {
        StringBuilder sb = new StringBuilder();
        for (T t : c) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(f.apply(t));
        }
        return sb.toString();
    }
}
