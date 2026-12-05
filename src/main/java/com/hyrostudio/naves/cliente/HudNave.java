package com.hyrostudio.naves.cliente;

import com.hyrostudio.naves.NaveEntity;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/** HUD de vuelo: altitud con regla, velocidad, fase del viaje y estado de la nave. */
public final class HudNave {
    private HudNave() {}

    private static final int CIAN = 0xFF62F3FF, CIAN_OSC = 0xFF2AA7B8, BLANCO = 0xFFFFFFFF, ROJO = 0xFFFF6464;

    public static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || !(mc.player.getVehicle() instanceof NaveEntity nave)) return;
        float pt = delta.getGameTimeDeltaPartialTick(true);
        Font f = mc.font;
        int w = g.guiWidth(), h = g.guiHeight();
        boolean piloto = nave.getFirstPassenger() == mc.player;

        // estado de la nave (abajo a la derecha)
        int fuel = nave.fuel();
        String linea1 = nave.tipo.nombre.toUpperCase() + "  ·  " + nave.getPassengers().size() + "/" + nave.tipo.asientos();
        int bx = w - 128, by = h - 58;
        g.fill(bx - 4, by - 4, w - 4, h - 26, 0x88000000);
        g.drawString(f, linea1, bx, by, CIAN, true);
        g.drawString(f, "COMBUSTIBLE " + fuel + "%", bx, by + 11, fuel >= 25 ? BLANCO : ROJO, true);
        g.fill(bx, by + 22, bx + 120, by + 25, 0xFF1A2A30);
        g.fill(bx, by + 22, bx + 120 * fuel / 100, by + 25, fuel >= 25 ? CIAN : ROJO);

        int fase = nave.fase();
        if (fase == NaveEntity.PARADA) {
            if (piloto) {
                String s = "[" + ClienteNaves.PANEL.getTranslatedKeyMessage().getString() + "] Panel de vuelo";
                g.drawCenteredString(f, s, w / 2, h - 72, CIAN);
            }
            return;
        }

        // regla de altitud (arriba)
        int alt = nave.altitudHud(pt);
        int rx1 = w / 2 - 110, rx2 = w / 2 + 110, ry = 46;
        g.drawCenteredString(f, "ALTITUD", w / 2, 6, CIAN);
        g.drawCenteredString(f, String.format("%,d m", alt).replace(',', '.'), w / 2, 17, BLANCO);
        g.fill(rx1, ry, rx2, ry + 1, CIAN);
        for (int i = 0; i <= 12; i++) {
            int x = rx1 + (rx2 - rx1) * i / 12;
            g.fill(x, ry - (i % 3 == 0 ? 5 : 2), x + 1, ry, CIAN);
            if (i % 3 == 0) {
                String lbl = String.valueOf(i * 1000);
                g.pose().pushPose();
                g.pose().translate(x - f.width(lbl) * 0.35F, ry - 13, 0);
                g.pose().scale(0.7F, 0.7F, 1F);
                g.drawString(f, lbl, 0, 0, CIAN_OSC, true);
                g.pose().popPose();
            }
        }
        int mx = rx1 + (int) ((rx2 - rx1) * Math.min(1F, alt / 12000F));
        g.drawCenteredString(f, "▲", mx, ry + 2, BLANCO);

        // velocidad (derecha)
        int vel = nave.velocidadHud(pt);
        g.drawString(f, "VELOCIDAD", w - 70, 6, CIAN, true);
        g.drawString(f, String.format("%,d", vel).replace(',', '.'), w - 70, 17, BLANCO, true);
        g.drawString(f, "m/s", w - 70, 28, CIAN_OSC, true);

        // fase (abajo al centro)
        String txt = textoFase(nave, pt);
        int ty = h - 66;
        g.fill(w / 2 - 100, ty + 11, w / 2 + 100, ty + 12, CIAN_OSC);
        g.drawCenteredString(f, txt, w / 2, ty, ((mc.level.getGameTime() / 10) % 2 == 0) ? CIAN : 0xFFB6FBFF);

        // destellos (salto y cambio de dimension)
        float t = nave.ptick() + pt;
        float alpha = 0;
        if (fase == NaveEntity.ESPACIO) {
            float p = t / NaveEntity.T_ESPACIO;
            if (t < 20) alpha = 1 - t / 20F;
            if (p > 0.43F && p < 0.57F) alpha = Math.max(alpha, 1 - Math.abs(p - 0.5F) / 0.07F);
        } else if (fase == NaveEntity.DESCENSO && t < 20) {
            alpha = 1 - t / 20F;
        }
        if (alpha > 0) g.fill(0, 0, w, h, ((int) (alpha * 220) << 24) | 0xFFFFFF);
    }

    private static String textoFase(NaveEntity nave, float pt) {
        float t = nave.ptick() + pt;
        String destino = nave.destino() == NaveEntity.DEST_VENUS ? "VENUS" : "LA TIERRA";
        return switch (nave.fase()) {
            case NaveEntity.CUENTA -> "SECUENCIA DE DESPEGUE  ·  T-" + Math.max(0, (int) Math.ceil((NaveEntity.T_CUENTA - t) / 20F));
            case NaveEntity.DESPEGUE -> "DESPEGUE  ·  EN CURSO";
            case NaveEntity.ESPACIO -> {
                float p = t / NaveEntity.T_ESPACIO;
                yield p < 0.25F ? "ÓRBITA  ·  ESTABILIZACIÓN EN CURSO"
                        : p < 0.43F ? "TRAYECTORIA A " + destino + "  ·  CALCULADA"
                        : p < 0.57F ? "SALTO ESPACIAL"
                        : "APROXIMACIÓN A " + destino;
            }
            case NaveEntity.DESCENSO -> (nave.getY() - nave.suelo()) > 60 ? "ENTRADA ATMOSFÉRICA" : "ATERRIZAJE  ·  EN CURSO";
            default -> "";
        };
    }
}
