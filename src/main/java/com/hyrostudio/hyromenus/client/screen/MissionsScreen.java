package com.hyrostudio.hyromenus.client.screen;

import com.hyrostudio.hyromenus.ServerLogic;
import com.hyrostudio.hyromenus.client.ClientData;
import com.hyrostudio.hyromenus.client.ClientData.Mission;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;

public class MissionsScreen extends HyroScreen {
    public MissionsScreen(Screen parent) {
        super(Component.literal("Misiones"), parent);
    }

    @Override
    protected void init() {
        super.init();
        send(ServerLogic.ACTION_SYNC, "");
    }

    @Override protected int itemCount() { return vista().size(); }

    private static int dia(Mission m) {
        return m.raw() != null && m.raw().has("dia") ? m.raw().get("dia").getAsInt() : 0;
    }

    private static boolean deHoy(Mission m) {
        return m.raw() == null || !m.raw().has("hoy") || m.raw().get("hoy").getAsBoolean();
    }

    /** Orden: para reclamar, en curso, otros dias (solo staff), ya reclamadas. */
    private static java.util.List<Mission> vista() {
        java.util.List<Mission> l = new java.util.ArrayList<>(ClientData.MISSIONS);
        l.sort(java.util.Comparator.comparingInt(m -> {
            if (!deHoy(m)) return 3;
            if (m.claimed()) return 4;
            if (m.complete()) return 0;
            return com.hyrostudio.hyromenus.client.ClientEvento.fijada.equals(m.id()) ? 1 : 2;
        }));
        return l;
    }

    @Override protected String subtitle() {
        if (!ClientData.missionsEnabled) return "Las misiones están desactivadas por ahora";
        return ClientData.MISSIONS.isEmpty() ? "Todavía no hay misiones" : "Elige una misión";
    }

    @Override protected String footer() {
        return ClientData.op ? "Clic: reclamar · Mayús+clic: fijar en pantalla · Clic derecho: editar"
                : "Clic: reclamar · Mayús+clic: fijar en pantalla";
    }

    @Override protected String info() {
        if (ClientData.op) return "+ Crear nueva misión (OP)";
        long hoy = ClientData.MISSIONS.stream().filter(MissionsScreen::deHoy).count();
        long done = ClientData.MISSIONS.stream().filter(m -> deHoy(m) && m.claimed()).count();
        long listas = ClientData.MISSIONS.stream().filter(m -> deHoy(m) && m.complete() && !m.claimed()).count();
        return "Hechas: " + done + "/" + hoy + (listas > 0 ? "  ·  ¡" + listas + " para reclamar!" : "");
    }

    @Override protected boolean isInfoClickable() { return ClientData.op; }

    @Override protected void clickInfo() {
        minecraft.setScreen(new MissionEditorScreen(this, null));
    }

    public static String typeName(String type) {
        return switch (type) {
            case "craft" -> "Craftear";
            case "mine" -> "Minar";
            case "kill" -> "Matar";
            case "collect" -> "Conseguir";
            default -> type;
        };
    }

    public static String targetName(String target) {
        if (target.equals("*")) return "cualquiera";
        if (target.startsWith("#")) return target;
        ResourceLocation rl = ResourceLocation.tryParse(target);
        if (rl == null) return target;
        if (BuiltInRegistries.ITEM.containsKey(rl)) {
            return new ItemStack(BuiltInRegistries.ITEM.get(rl)).getHoverName().getString();
        }
        if (BuiltInRegistries.ENTITY_TYPE.containsKey(rl)) {
            return BuiltInRegistries.ENTITY_TYPE.get(rl).getDescription().getString();
        }
        if (BuiltInRegistries.BLOCK.containsKey(rl)) {
            return BuiltInRegistries.BLOCK.get(rl).getName().getString();
        }
        return target;
    }

    @Override
    protected void renderCard(GuiGraphics g, int index, Rect r, boolean hovered) {
        Mission m = vista().get(index);
        boolean ready = m.complete() && !m.claimed();
        boolean pulse = (Util.getMillis() / 500) % 2 == 0;
        int border = hovered ? C_CYAN : m.claimed() ? C_GRAY : ready ? (pulse ? C_GREEN : C_BORDER) : C_BORDER;
        drawCardFrame(g, r, border);
        Rect art = artRect(r);

        float small = Math.max(0.6f, Math.min(1.3f, art.w() / 170f));
        // tipo (arriba a la izquierda)
        int d = dia(m);
        boolean fij = com.hyrostudio.hyromenus.client.ClientEvento.fijada.equals(m.id());
        drawLeft(g, (fij ? "★ " : "") + typeName(m.type()) + (d > 0 ? " · Día " + d : ""), art.x() + 4, art.y() + Math.round(6 * small), small,
                !deHoy(m) ? C_GRAY : d > 0 ? 0xFFFFC21A : C_CYAN, art.w() * 2 / 3);

        // recompensas (arriba a la derecha)
        float rs = Math.max(8f, art.h() * 0.2f);
        int rx = art.x() + art.w() - 3 - Math.round(rs);
        for (int i = Math.min(3, m.rewards().size()) - 1; i >= 0; i--) {
            drawItem(g, m.rewards().get(i), rx, art.y() + 3, rs);
            rx -= Math.round(rs) + 2;
        }

        // icono grande
        float size = art.h() * 0.36f;
        int iy = art.y() + Math.round(art.h() * 0.14f);
        drawItem(g, m.icon(), art.cx() - Math.round(size / 2), iy, size);

        // descripcion
        String desc = m.description().isEmpty()
                ? typeName(m.type()) + " " + m.amount() + "x " + targetName(m.target())
                : m.description();
        // barra de progreso
        int bw = Math.round(art.w() * 0.84f), bh = Math.max(6, Math.round(art.h() * 0.11f));
        int bx = art.cx() - bw / 2, by = art.y() + art.h() - bh - Math.max(2, art.h() / 20);
        int dy = iy + Math.round(size) + 2;
        drawWrappedFit(g, desc, art.cx(), dy, art.w() - 8, small, C_SUB, by - dy - 1);
        drawBox(g, new Rect(bx, by, bw, bh), C_BORDER_DARK, 0xFF0D1114);
        int fillW = Math.round((bw - 2) * Math.min(1f, m.progress() / (float) m.amount()));
        g.fill(bx + 1, by + 1, bx + 1 + fillW, by + bh - 1, m.complete() ? 0xFF2FBF5A : 0xFF1AA9B0);
        String prog = m.claimed() ? "✔ Completada" : ready ? "¡Reclamar!" : m.progress() + "/" + m.amount();
        float ps = Math.max(0.6f, Math.min(1.2f, (bh - 1) / 9f));
        drawCentered(g, prog, art.cx(), by + bh / 2 + 1, ps, C_TEXT);

        drawLabel(g, r, m.name(), m.claimed() || !deHoy(m) ? C_GRAY : ready ? C_GREEN : hovered ? C_CYAN : C_TEXT);
        if (!deHoy(m)) g.fill(r.x(), r.y(), r.x() + r.w(), r.y() + r.h(), 0x88000000);
    }

    @Override
    protected void cardTooltip(int index, List<Component> lines) {
        Mission m = vista().get(index);
        lines.add(Component.literal("§f§l" + m.name()));
        if (!m.description().isEmpty()) lines.add(Component.literal("§7" + m.description()));
        lines.add(Component.literal("§bObjetivo: §f" + typeName(m.type()) + " " + m.amount() + "x " + targetName(m.target())));
        lines.add(Component.literal("§bProgreso: §f" + m.progress() + "/" + m.amount()));
        if (m.type().equals("collect")) lines.add(Component.literal("§8(los objetos se entregan al reclamar)"));
        if (!m.rewards().isEmpty()) {
            lines.add(Component.literal("§6Recompensa:"));
            for (ItemStack s : m.rewards()) {
                if (s.getItem() != Items.AIR) lines.add(Component.literal("§e  " + (s.has(net.minecraft.core.component.DataComponents.CUSTOM_NAME) ? "" : s.getCount() + "x ") + s.getHoverName().getString()));
            }
        }
        if (m.repeatable()) lines.add(Component.literal("§dRepetible"));
        if (dia(m) > 0) lines.add(Component.literal(deHoy(m) ? "§6Misión especial del día " + dia(m) : "§8Es del día " + dia(m) + " (los jugadores no la ven hoy)"));
        lines.add(Component.literal(com.hyrostudio.hyromenus.client.ClientEvento.fijada.equals(m.id())
                ? "§bMayús+clic: quitar de la pantalla" : "§bMayús+clic: fijar en la pantalla"));
        if (m.claimed()) lines.add(Component.literal("§a✔ Ya reclamaste esta misión"));
        else if (m.complete()) lines.add(Component.literal("§a¡Haz clic para reclamar!"));
        if (ClientData.op) lines.add(Component.literal("§8Clic derecho: editar (OP)"));
    }

    @Override
    protected void clickCard(int index, int button) {
        Mission m = vista().get(index);
        if (button == 1 && ClientData.op) {
            minecraft.setScreen(new MissionEditorScreen(this, m));
            return;
        }
        if (hasShiftDown()) {
            com.hyrostudio.hyromenus.client.ClientEvento.fijada = com.hyrostudio.hyromenus.client.ClientEvento.fijada.equals(m.id()) ? "" : m.id();
            return;
        }
        if (!deHoy(m)) return;
        if (!m.claimed()) send(ServerLogic.ACTION_CLAIM, m.id());
    }
}
