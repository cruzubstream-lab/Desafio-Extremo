package com.hyrostudio.hyromenus.client.screen;

import com.hyrostudio.hyromenus.ServerLogic;
import com.hyrostudio.hyromenus.client.ClientData;
import com.hyrostudio.hyromenus.client.ClientData.Change;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;

/** Lista de los cambios de dificultad. Los que aun no salen se ven como "???" (los OP ven todo). */
public class ChangesScreen extends HyroScreen {
    public ChangesScreen(Screen parent) {
        super(Component.literal("Cambios"), parent);
    }

    @Override
    protected void init() {
        super.init();
        send(ServerLogic.ACTION_SYNC, "");
        // abrir en la pagina del ultimo cambio activo
        int last = -1;
        for (int i = 0; i < ClientData.CHANGES.size(); i++) if (ClientData.CHANGES.get(i).active()) last = i;
        if (last >= 0) scrollTo(last, true);
    }

    @Override protected int itemCount() { return ClientData.CHANGES.size(); }
    @Override protected String subtitle() { return ClientData.CHANGES.isEmpty() ? "Todavía no hay cambios activos" : "Cambios de dificultad"; }

    @Override protected String footer() {
        return ClientData.op
                ? "OP: /cambios auto on|off · /cambios siguiente · /cambios estado"
                : "Cada cambio se suma a los anteriores. ¡Sobrevive!";
    }

    @Override protected String info() {
        return "Activos: " + ClientData.changesActive
                + (ClientData.op ? "  ·  Hoy: " + ClientData.changesToday + "  ·  Auto: " + (ClientData.changesAuto ? "SÍ" : "NO") : "");
    }

    @Override
    protected void renderCard(GuiGraphics g, int index, Rect r, boolean hovered) {
        Change c = ClientData.CHANGES.get(index);
        int border = hovered ? C_CYAN : c.active() ? C_RED : C_BORDER;
        drawCardFrame(g, r, border);
        Rect art = artRect(r);
        float small = Math.max(0.6f, Math.min(1.3f, art.w() / 170f));
        if (ClientData.op) drawLeft(g, "#" + c.n(), art.x() + 4, art.y() + Math.round(6 * small), small, c.active() ? C_RED : C_GRAY, art.w() / 2);
        if (c.active()) drawLeft(g, "ACTIVO", art.x() + art.w() - Math.round(font.width("ACTIVO") * small) - 4,
                art.y() + Math.round(6 * small), small, C_RED, art.w());

        if (c.known()) {
            float size = art.h() * 0.42f;
            int iy = art.y() + Math.round(art.h() * 0.16f);
            drawItem(g, c.icon(), art.cx() - Math.round(size / 2), iy, size);
            int dy = iy + Math.round(size) + 3;
            drawWrappedFit(g, c.description(), art.cx(), dy, art.w() - 8, small,
                    c.active() ? C_SUB : C_GRAY, art.y() + art.h() - 2 - dy);
            drawLabel(g, r, c.name(), c.active() ? (hovered ? C_CYAN : C_TEXT) : C_GRAY);
        } else {
            drawCentered(g, "?", art.cx(), art.cy(), Math.max(2f, art.h() / 25f), C_GRAY);
            drawLabel(g, r, "???", C_GRAY);
        }
    }

    @Override
    protected void cardTooltip(int index, List<Component> lines) {
        Change c = ClientData.CHANGES.get(index);
        if (!c.known()) {
            lines.add(Component.literal("§8Cambio #" + c.n() + " — todavía no ha salido"));
            return;
        }
        lines.add(Component.literal((c.active() ? "§c§l" : "§7§l") + (ClientData.op ? "#" + c.n() + " " : "") + c.name()));
        lines.add(Component.literal("§7" + c.description()));
        lines.add(Component.literal(c.active() ? "§cActivo" : "§8Aún no activo (solo lo ves por ser OP)"));
        if (ClientData.op) lines.add(Component.literal(c.active() ? "§8Clic derecho: quitar" : "§8Clic derecho: activar ahora"));
    }

    @Override
    protected void clickCard(int index, int button) {
        Change c = ClientData.CHANGES.get(index);
        if (button == 1 && ClientData.op && minecraft.player != null) {
            minecraft.player.connection.sendCommand((c.active() ? "cambios quitar " : "cambios activar ") + c.n());
        }
    }
}
