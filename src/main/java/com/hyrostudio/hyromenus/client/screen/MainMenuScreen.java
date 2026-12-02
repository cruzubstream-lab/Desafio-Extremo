package com.hyrostudio.hyromenus.client.screen;

import com.hyrostudio.hyromenus.ServerLogic;
import com.hyrostudio.hyromenus.client.ClientData;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import com.hyrostudio.hyromenus.HyroMenus;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/** Menu principal (tecla G): Misiones, Cambios de dificultad y Recetas. */
public class MainMenuScreen extends HyroScreen {
    private static final String[] NAMES = {"Misiones", "Cambios", "Recetas"};
    /** Iconos dibujados por HyroStudio (textures/gui/icon_*.png, 256x256). */
    private static final ResourceLocation[] ICONS = {
            ResourceLocation.fromNamespaceAndPath(HyroMenus.MODID, "textures/gui/icon_misiones.png"),
            ResourceLocation.fromNamespaceAndPath(HyroMenus.MODID, "textures/gui/icon_cambios.png"),
            ResourceLocation.fromNamespaceAndPath(HyroMenus.MODID, "textures/gui/icon_recetas.png")};

    public MainMenuScreen() {
        super(Component.literal("Menú"), null);
    }

    @Override
    protected void init() {
        super.init();
        send(ServerLogic.ACTION_SYNC, "");
    }

    @Override protected String titleText() { return ClientData.text("main_title", "Menú"); }
    @Override protected String subtitle() { return ClientData.text("main_subtitle", "Elige una categoría"); }
    @Override protected String footer() {
        return ClientData.op ? "Eres OP: puedes crear y editar misiones" : ClientData.text("main_footer", "Selecciona una categoría para abrirla");
    }
    @Override protected String info() {
        String name = minecraft != null && minecraft.player != null ? minecraft.player.getGameProfile().getName() : "";
        return "Jugador: " + name;
    }
    @Override protected int itemCount() { return 3; }
    @Override protected boolean paged() { return false; }

    @Override
    protected Rect cardRect(int slot) {
        return rect(COLS[slot][0], 260, COLS[slot][1], 820);
    }

    @Override
    protected Rect artRect(Rect r) {
        int x0 = r.x() + Math.round(r.w() * 0.08f), x1 = r.x() + Math.round(r.w() * 0.92f);
        int y0 = r.y() + Math.round(r.h() * 0.04f), y1 = r.y() + Math.round(r.h() * 0.80f);
        return new Rect(x0, y0, x1 - x0, y1 - y0);
    }

    @Override
    protected float labelScale(Rect r) {
        return Math.max(1f, Math.min(3f, r.w() * 0.10f / 9f));
    }

    @Override
    protected void drawLabel(GuiGraphics g, Rect r, String text, int color) {
        float s = labelScale(r);
        drawCentered(g, text, r.cx(), r.y() + Math.round(r.h() * 0.90f), s, color);
    }

    private String stat(int i) {
        if (!ClientData.loaded) return "";
        return switch (i) {
            case 0 -> {
                long ready = ClientData.MISSIONS.stream().filter(m -> m.complete() && !m.claimed()).count();
                long done = ClientData.MISSIONS.stream().filter(ClientData.Mission::claimed).count();
                yield ready > 0 ? "¡" + ready + " por reclamar!" : done + "/" + ClientData.MISSIONS.size() + " completadas";
            }
            case 1 -> ClientData.changesActive + " activos";
            default -> {
                long can = ClientData.RECIPES.stream().filter(ClientData.Recipe::affordable).count();
                yield can + " de " + ClientData.RECIPES.size() + " disponibles";
            }
        };
    }

    @Override
    protected void renderCard(GuiGraphics g, int i, Rect r, boolean hovered) {
        drawCardFrame(g, r, hovered ? C_CYAN : C_BORDER);
        Rect art = artRect(r);
        // icono: ocupa casi todo el panel; al pasar el raton crece un poco
        int size = Math.round(Math.min(art.w() * 0.94f, art.h() * 0.80f) * (hovered ? 1.04f : 1f));
        int ix = art.cx() - size / 2, iy = art.y() + Math.round(art.h() * 0.40f) - size / 2;
        RenderSystem.enableBlend();
        g.blit(ICONS[i], ix, iy, size, size, 0, 0, 256, 256, 256, 256);
        RenderSystem.disableBlend();
        String st = stat(i);
        int color = i == 0 && st.startsWith("¡") ? C_GREEN : i == 1 ? C_RED : C_SUB;
        float ss = Math.max(0.75f, Math.min(1.6f, art.w() / 130f));
        drawCentered(g, fit(st, (int) (art.w() / ss)), art.cx(), art.y() + art.h() - Math.round(art.h() * 0.1f), ss, color);
        drawLabel(g, r, NAMES[i], hovered ? C_CYAN : C_TEXT);
    }

    @Override
    protected void cardTooltip(int i, List<Component> lines) {
        switch (i) {
            case 0 -> lines.add(Component.literal("Completa misiones y gana recompensas"));
            case 1 -> {
                lines.add(Component.literal("§cCambios de dificultad activos"));
            }
            default -> lines.add(Component.literal("Craftea objetos especiales"));
        }
    }

    @Override
    protected void clickCard(int i, int button) {
        switch (i) {
            case 0 -> minecraft.setScreen(new MissionsScreen(this));
            case 1 -> minecraft.setScreen(new ChangesScreen(this));
            default -> minecraft.setScreen(new RecipesScreen(this));
        }
    }

    @Override
    public void onClose() {
        minecraft.setScreen(null);
    }
}
